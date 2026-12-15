# Brasfoot Save Editor BF26

> 🙏 **Projeto derivado do programa original:** este editor é baseado no [**Brasfoot Save Editor** de **leonifrazao**](https://github.com/leonifrazao/brasfoot-save-editor) ([releases do original](https://github.com/leonifrazao/brasfoot-save-editor/releases)), usando a base **v1.3.1** dele. O acréscimo deste projeto é o caminho BF26 (save `.sav`), a aba de edição BF26 e as funções inspiradas no Trapaceador. Todo o crédito pela base é do autor original.

Editor de saves do Brasfoot para computador, com dois caminhos de leitura:

- **Save `.s22`** do Brasfoot 22/23 e do Real Brasfoot 2026 (formato Kryo, classes `best.*` carregadas do `.exe`/`.jar` do jogo selecionado pelo usuário).
- **Save `.sav` do BF26** (`brasfoot26.exe`): arquivo GZIP com serialização Java, classe raiz `GameData`. Este caminho foi adicionado neste projeto, com classes espelho geradas a partir dos descritores do próprio save.

> ⚠️ **Teste sempre numa cópia do save.** O editor grava em cópia nova com backup e se recusa a gravar por cima do arquivo original, mas save editado é save editado: abra a cópia no jogo e confirme antes de continuar a carreira nela.

## O que ele faz

### Caminho BF26 (`.sav`)

- Abre o save `.sav`, descomprime e lê a carreira: ano, técnico, time do jogador, caixa, times e jogadores.
- Aba **BF26** com resumo da carreira, busca de times por nome, tabela de times e elenco do time selecionado lado a lado.
- Edição de **caixa**, **dinheiro do time**, **overall** do jogador (1–99) e **idade** (14–60).
- Funções inspiradas no antigo Super Hack Trapaceador (Brasfoot 2011):
  - **Busca de jogadores com filtros**: nome, posição, idade mínima/máxima, overall mínimo e opção "só meu time".
  - **Comprar forçado**: transfere o jogador selecionado para o seu time sem descontar dinheiro.
  - **Transferir para qualquer time** (v1.1.0-bf26): o jogador selecionado na busca ou no elenco vai para **qualquer time do save**, escolhido num seletor filtrável por nome, sem descontar dinheiro de ninguém — com a mesma limpeza do comprar forçado (empréstimo, lista de transferência, titular/banco e cargos do time de origem). Destino igual à origem é recusado com aviso. Ideia na linha do **Super Hack Trapaceador / Grinder** (transferência livre), a pedido do usuário.
  - **Presets de um clique**: Overall 99, Curar contusão e Tirar suspensão.
  - **Edição em lote** no elenco: overall de todos, idade de todos, curar elenco e tirar suspensão do elenco.
- **Salvar cópia** com backup; gravar por cima do save original é recusado com aviso.

### Caminho clássico (`.s22`)

- Abre saves `.s22` locais do Brasfoot 22/23 e do Real Brasfoot 2026, carregando as classes do `.exe`/`.jar` da sua instalação.
- Edição de times, jogadores, técnicos, ligas, países e calendário, com revisão de alterações, desfazer/refazer e gravação com backup ou em cópia.
- Modo Live Editor para trabalhar com a carreira aberta no jogo. **Só funciona no caminho clássico `.s22`**; o BF26 é executável nativo e não aparece no Live — para ele, use o modo Normal abrindo o `.sav`.

## Como baixar

Baixe a versão mais recente na página de **Releases** deste repositório:

- `brasfoot-save-editor-bf26.exe` — Windows.
- `brasfoot-save-editor-bf26.jar` — multiplataforma, execute com `java -jar brasfoot-save-editor-bf26.jar`.

**Requisito: Java 17** instalado no computador.

## Como usar (BF26)

1. Baixe o programa em Releases e abra no modo **Normal**.
2. Em **Selecionar Brasfoot**, escolha o `brasfoot26.exe`, a pasta do jogo BF26 ou o zip do pacote. O editor avisa **"BF26 reconhecido"** e vai para a aba BF26. (Também dá para abrir o `.sav` direto, sem selecionar o jogo.)
3. Clique em **Abrir save** e escolha o arquivo `.sav` da sua carreira BF26.
4. A aba **BF26** abre com o resumo e o seu time selecionado.
5. Faça as alterações (para transferir: selecione o jogador, filtre e escolha o time de destino na linha **Destino:** e clique em **Transferir para...**) e clique em **Salvar cópia…**.
6. Abra a cópia editada no jogo e confirme que está tudo certo antes de jogar nela.

## Como compilar

Requisitos: Java 17 e Maven.

```bash
mvn verify
```

O gerador das classes espelho do BF26 fica em `tools/bf26/generate_mirror.py`. Se um save de outra versão do BF26 não abrir, regenere as classes espelho a partir desse save e recompile.

## Documentação

- [`docs/documentacao_editor_bf26.txt`](docs/documentacao_editor_bf26.txt) — como o caminho BF26 lê, mapeia e grava o save, com os testes de ida e volta.
- [`docs/documentacao_trapaceador_2011.txt`](docs/documentacao_trapaceador_2011.txt) — análise do Super Hack Trapaceador 2011 e das ideias aproveitadas.
- [`docs/field-mapping.md`](docs/field-mapping.md) — mapeamento de campos do save `.s22`.
- [`CHANGELOG.md`](CHANGELOG.md) — histórico de versões.

## O jogo (BF26)

O BF26 é o jogo do canal **Brasfootonny**. Vídeo oficial: [**Brasfoot 2026 (PC) Baixar**](https://www.youtube.com/watch?v=tEdxxYQId9s).

Links para baixar o jogo, da descrição do vídeo do canal dele:

- [Instalador 64 bits v1.23](https://modsfire.com/38t909RJVYb1i8w)
- [Jogo em zip](https://modsfire.com/2yr59PpFH5XfzD0)
- [Patch de 224 ligas](https://modsfire.com/m2I4R7o17HRgQ4L)

Este editor é um projeto de fã, sem afiliação com o Brasfootonny nem com o jogo. Os links acima são do canal dele; este repositório não inclui arquivos do jogo.

## Créditos

Este projeto é derivado do [**Brasfoot Save Editor** original, de **leonifrazao**](https://github.com/leonifrazao/brasfoot-save-editor), editor de saves `.s22` do Brasfoot. A base utilizada aqui é a **v1.3.1** do programa original — veja o [repositório do original](https://github.com/leonifrazao/brasfoot-save-editor) e as [releases do original](https://github.com/leonifrazao/brasfoot-save-editor/releases).

O que foi adicionado neste projeto: o caminho BF26 (save `.sav`), a aba de edição BF26 e as funções inspiradas no Super Hack Trapaceador. Todo o resto — o editor `.s22`, o Live Editor e a interface — vem do trabalho do autor original, a quem vão os créditos.

O jogo Brasfoot e o BF26 pertencem aos seus respectivos autores; este repositório não inclui arquivos do jogo nem saves.

## Licença

GNU Affero General Public License v3.0 — veja [`LICENSE`](LICENSE), mantida do projeto original.
