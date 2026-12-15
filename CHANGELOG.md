# Changelog

## 1.0.0-bf26 — Editor BF26 com funções do Trapaceador

- Aba **BF26** completa: resumo da carreira, busca de times, tabela de times e elenco lado a lado.
- Edição de caixa, dinheiro do time, overall (1–99) e idade (14–60).
- Funções inspiradas no Super Hack Trapaceador 2011:
  - Busca de jogadores com filtros (nome, posição, idade, overall mínimo, só meu time).
  - Comprar forçado para o seu time, sem descontar dinheiro.
  - Presets de um clique: Overall 99, Curar contusão, Tirar suspensão.
  - Edição em lote no elenco.
- Salvar em cópia nova com backup; gravar por cima do original é recusado.
- Programa gerado em `.exe` (Windows) e `.jar`, requer Java 17.
- Testes automatizados e teste de ida e volta em cópia de save real: leitura, edição, gravação e releitura conferidas.

## 0.2.0-bf26 — Leitura e gravação do save BF26

- Reconhecimento do jogo BF26 e do save `.sav` (GZIP + serialização Java, classe raiz `GameData`).
- Classes espelho geradas a partir dos descritores do save (`tools/bf26/generate_mirror.py`).
- Leitura de ano, técnico, caixa, times e jogadores; gravação em cópia com backup.
- Seletor de arquivo aceita `.s22` e `.sav`; caminho clássico `.s22` mantido intacto.

## Base — brasfoot-save-editor original

- Editor de saves `.s22` do Brasfoot 22/23 e do Real Brasfoot 2026 (Kryo, classes `best.*`).
- Edição de times, jogadores, técnicos, ligas, países e calendário.
- Modo Live Editor.
