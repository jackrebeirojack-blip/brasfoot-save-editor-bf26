#!/usr/bin/env python3
"""Gera classes espelho do BF26 a partir dos descritores de um save .sav.

O save do BF26 e GZIP contendo serializacao Java (classe raiz GameData).
Este script le o fluxo de serializacao sem desserializar objetos: ele
percorre o protocolo, extrai nome/serialVersionUID/campos de cada classe
e gera fontes Java com os mesmos nomes e tipos, para o editor conseguir
desserializar com ObjectInputStream.

Uso: generate_mirror.py <save.sav> <diretorio-de-saida-das-fontes>
"""
import gzip, struct, sys, os
sys.setrecursionlimit(100000)

save_path, out_dir = sys.argv[1], sys.argv[2]
raw = open(save_path, 'rb').read()
data = gzip.decompress(raw) if raw[:2] == b'\x1f\x8b' else raw
pos = 0
handles = {}
next_handle = 0x7E0000
descs = {}
enum_consts = {}
PRIM = {'B': 1, 'C': 2, 'D': 8, 'F': 4, 'I': 4, 'J': 8, 'S': 2, 'Z': 1}

def new_handle(val):
    global next_handle
    handles[next_handle] = val
    next_handle += 1

def u1():
    global pos; v = data[pos]; pos += 1; return v
def u2():
    global pos; v = struct.unpack_from('>H', data, pos)[0]; pos += 2; return v
def i4():
    global pos; v = struct.unpack_from('>i', data, pos)[0]; pos += 4; return v
def i8():
    global pos; v = struct.unpack_from('>q', data, pos)[0]; pos += 8; return v
def utf():
    global pos; n = u2(); s = data[pos:pos + n].decode('utf-8'); pos += n; return s
def skip(n):
    global pos; pos += n

def read_string_obj():
    tc = u1()
    if tc == 0x74:
        s = utf(); new_handle(('str', s)); return s
    if tc == 0x7C:
        skip(i8()); new_handle(('str', '<long>')); return '<long>'
    if tc == 0x71:
        return handles[i4()][1]
    if tc == 0x70:
        return None
    raise Exception(f'esperava string tc={tc:#x} em {pos - 1}')

def read_classdesc():
    tc = u1()
    if tc == 0x70:
        return None
    if tc == 0x71:
        return handles[i4()][1]
    if tc == 0x7D:  # proxy
        desc = {'name': '<proxy>', 'suid': 0, 'flags': 0, 'fields': [], 'super': None}
        new_handle(('desc', desc))
        desc['interfaces'] = [utf() for _ in range(i4())]
        read_annotation()
        sup = read_classdesc()
        desc['_super_desc'] = sup
        desc['super'] = sup['name'] if sup else None
        return desc
    assert tc == 0x72, f'esperava classdesc tc={tc:#x} em {pos - 1}'
    name = utf(); suid = i8()
    desc = {'name': name, 'suid': suid, 'flags': 0, 'fields': [], 'super': None}
    new_handle(('desc', desc))
    desc['flags'] = u1()
    fields = []
    for _ in range(u2()):
        code = chr(u1()); fname = utf()
        ftype = read_string_obj() if code in 'L[' else code
        fields.append({'name': fname, 'type': ftype})
    desc['fields'] = fields
    read_annotation()
    sup = read_classdesc()
    desc['_super_desc'] = sup
    desc['super'] = sup['name'] if sup else None
    descs.setdefault(name, desc)
    return desc

def read_annotation():
    while data[pos] != 0x78:
        read_content()
    u1()

def hierarchy(desc):
    chain, d = [], desc
    while d is not None:
        chain.append(d); d = d.get('_super_desc')
    return reversed(chain)

def read_classdata(desc):
    for d in hierarchy(desc):
        flags = d['flags']
        if flags & 0x04:  # externalizable
            read_annotation(); continue
        if not (flags & 0x02):
            continue
        for f in d['fields']:
            t = f['type']
            if len(t) == 1 and t in PRIM:
                skip(PRIM[t])
            else:
                read_content()
        if flags & 0x01:  # writeMethod
            read_annotation()

def read_content():
    global next_handle
    tc = u1()
    if tc == 0x70:
        return None
    if tc == 0x71:
        i4(); return None
    if tc == 0x74:
        s = utf(); new_handle(('str', s)); return s
    if tc == 0x7C:
        skip(i8()); new_handle(('str', '<long>')); return None
    if tc == 0x73:
        desc = read_classdesc(); new_handle(('obj', desc['name'] if desc else None))
        if desc: read_classdata(desc)
        return desc
    if tc == 0x75:
        desc = read_classdesc(); new_handle(('arr', desc['name'] if desc else None))
        n = i4(); name = desc['name'] if desc else ''
        comp = name[1:] if name.startswith('[') else ''
        if len(comp) == 1 and comp in PRIM:
            skip(PRIM[comp] * n)
        else:
            for _ in range(n): read_content()
        return desc
    if tc == 0x76:
        desc = read_classdesc(); new_handle(('class', desc['name'] if desc else None)); return desc
    if tc == 0x7E:
        desc = read_classdesc(); new_handle(('enum', desc['name'] if desc else None))
        const = read_string_obj()
        if desc: enum_consts.setdefault(desc['name'], set()).add(const)
        return desc
    if tc == 0x77:
        skip(u1()); return None
    if tc == 0x7A:
        skip(i4()); return None
    if tc == 0x79:
        handles.clear(); next_handle = 0x7E0000; return None
    raise Exception(f'tc desconhecido {tc:#x} em {pos - 1}')

assert data[:2] == b'\xac\xed', 'nao e serializacao Java'
pos = 4
root = read_content()
assert pos == len(data), f'sobraram {len(data) - pos} bytes'
print(f'raiz={root["name"]} classes={len(descs)} bytes={len(data)}')

# --- geracao das fontes espelho ---
PRIM_JAVA = {'B': 'byte', 'C': 'char', 'D': 'double', 'F': 'float',
             'I': 'int', 'J': 'long', 'S': 'short', 'Z': 'boolean'}

def java_type(t):
    if t in PRIM_JAVA:
        return PRIM_JAVA[t]
    if t.startswith('['):
        return java_type(t[1:]) + '[]'
    if t.startswith('L') and t.endswith(';'):
        return t[1:-1].replace('/', '.').replace('$', '.')
    raise Exception('tipo nao suportado: ' + t)

game = {n: d for n, d in descs.items()
        if not n.startswith('java.') and not n.startswith('[')}
# tipos de campo do jogo sem descritor neste save (valor nulo): stub
missing = set()
for d in game.values():
    for f in d['fields']:
        t = f['type']
        while t.startswith('['):
            t = t[1:]
        if t.startswith('L') and t.endswith(';'):
            c = t[1:-1].replace('/', '.')
            if c not in descs and not c.startswith('java.'):
                missing.add(c)

def class_body(name, desc, indent):
    pad = ' ' * indent
    simple = name.split('$')[-1].split('.')[-1]
    lines = []
    if desc['flags'] & 0x10:  # enum
        consts = sorted(enum_consts.get(name, []))
        lines.append(f'{pad}public enum {simple} {{')
        lines.append(f'{pad}    ' + ', '.join(consts) + ';')
        for f in desc['fields']:
            lines.append(f'{pad}    public {java_type(f["type"])} {f["name"]};')
        lines.append(f'{pad}}}')
        return lines
    lines.append(f'{pad}public {"static " if "$" in name else ""}class {simple} '
                 f'implements java.io.Serializable {{')
    lines.append(f'{pad}    private static final long serialVersionUID = {desc["suid"]}L;')
    for f in desc['fields']:
        lines.append(f'{pad}    public {java_type(f["type"])} {f["name"]};')
    # classes internas aninhadas
    for inner_name, inner_desc in sorted(game.items()):
        if inner_name.startswith(name + '$') and '$' not in inner_name[len(name) + 1:]:
            lines.append('')
            lines.extend(class_body(inner_name, inner_desc, indent + 4))
    lines.append(f'{pad}}}')
    return lines

os.makedirs(out_dir, exist_ok=True)
written = []
for name, desc in sorted(game.items()):
    if '$' in name:
        continue  # vai aninhada na classe externa
    pkg = name.rsplit('.', 1)[0] if '.' in name else None
    simple = name.split('.')[-1]
    header = ['// Classe espelho do BF26 gerada dos descritores do save (.sav).',
              '// Nao editar a mao: regenerar com tools/bf26/generate_mirror.py.']
    if pkg:
        header.append(f'package {pkg};')
    body = class_body(name, desc, 0)
    path = os.path.join(out_dir, *(pkg.split('.') if pkg else []), simple + '.java')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'w', encoding='utf-8').write('\n'.join(header + [''] + body) + '\n')
    written.append(path)

for name in sorted(missing):
    pkg = name.rsplit('.', 1)[0] if '.' in name else None
    simple = name.split('.')[-1]
    header = ['// Stub BF26: tipo de campo sem descritor neste save (valor nulo).',
              '// Campos e serialVersionUID NAO confirmados; se um save tiver',
              '// objeto desta classe, regenerar as classes espelho a partir dele.']
    if pkg:
        header.append(f'package {pkg};')
    body = [f'public class {simple} implements java.io.Serializable {{',
            '    private static final long serialVersionUID = 1L;',
            '}']
    path = os.path.join(out_dir, *(pkg.split('.') if pkg else []), simple + '.java')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'w', encoding='utf-8').write('\n'.join(header + [''] + body) + '\n')
    written.append(path)

total_fields = sum(len(d['fields']) for d in game.values())
print(f'classes do jogo={len(game)} campos={total_fields} stubs={sorted(missing)} arquivos={len(written)}')
for p in written:
    print(' ', p)
