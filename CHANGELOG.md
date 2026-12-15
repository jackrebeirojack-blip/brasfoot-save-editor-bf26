# Changelog

## 1.1.0-bf26 — Transferir jogador para qualquer time

- Novo na aba **BF26**: **Transferir para...** — o jogador selecionado na busca ou no elenco vai para **qualquer time do save**, escolhido num seletor filtrável por nome/arquivo, mostrando "Jogador: Origem -> Destino". Sem descontar dinheiro (caixa, origem e destino intactos) e com a mesma limpeza do comprar forçado: sai do elenco de origem, entra no de destino, limpa empréstimo/lista de transferência/titular/banco e os cargos do time de origem. Destino igual à origem é recusado com aviso.
- O botão rápido **Comprar forçado p/ meu time** continua igual (atalho com destino no seu time).
- Ideia na linha do Super Hack Trapaceador / Grinder (transferência livre), a pedido do usuário.
- Testes: 2 testes automatizados novos (serviço e tela) e teste em cópia de save real transferindo jogador para um terceiro time, com gravação e releitura conferidas e dinheiros intactos.
- Salvar em cópia com backup e recusar o original: mantido. Live Editor continua só para o caminho clássico `.s22`; requer Java 17.

## 1.0.1-bf26 — Correção do "Selecionar Brasfoot" no modo Normal

- "Selecionar Brasfoot" agora aceita arquivo **e pasta**: o `brasfoot26.exe` solto (mesmo renomeado), a pasta do jogo BF26, a pasta pai com `BF26/` dentro e o zip do pacote são reconhecidos como BF26, sem exigir classes `best.*`.
- Ao reconhecer o BF26, o editor mostra aviso claro, identifica a sessão e vai para a aba **BF26**, orientando abrir o save `.sav`.
- Arquivo que não é nenhum dos dois jogos mostra erro claro explicando o que selecionar, em vez de simplesmente não abrir.
- Live Editor avisa que é só para o Brasfoot antigo (`.s22`) e que o BF26 usa o modo Normal; tentar conectar com o BF26 selecionado mostra esse aviso.
- Caminho clássico `.s22` mantido intacto.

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
