# Editor de mapa portátil

Execute `EditorMapa\EditorMapa.exe`. O pacote contém o runtime Java necessário e não exige uma instalação separada do Java.

## Usar o editor

- **+ NOVA SALA** e **APAGAR SALA** criam e removem salas.
- Selecione uma sala para editar o título, o texto, o formato (retangular ou octogonal), a largura e a altura em metros, e se ela aparece no mapa do jogador.
- Arraste as salas para posicioná-las na grade de 1 metro: as paredes se alinham às bordas dos quadrados, sem ficar atravessadas no meio deles. Use a aba **Conexões** para ligar salas e ajustar individualmente a grossura dos corredores (0,5 a 10 m).
- Na aba **Botões**, crie ações por sala para mostrar texto, mover entre salas conectadas, adicionar/remover itens, iniciar combate contra Gosma branca ou Knight Latex, ou testar perícia/chance. Testes de perícia usam 1d20 + a perícia escolhida; configure dificuldade e narrativas de sucesso e falha. Testes de chance permitem escolher uma probabilidade de sucesso de 0% a 100%. Também é possível configurar custo de energia, exigir item, valor mínimo de perícia ou progresso da campanha, e aplicar efeitos de HP, energia, infecção ou passagem de dias. Requisitos são cumulativos; depois de validados, o custo é cobrado ao tentar a ação. Os efeitos só são aplicados ao concluir a ação; em uma falha de teste, custo e uso são consumidos, mas os efeitos não. Cada botão pode ter usos ilimitados (0) ou um limite configurado.
- Para bloquear uma entrada até obter um item: selecione **Mover**, escolha o destino, preencha **Item obrigatório** e a quantidade, e escreva a recusa em **Texto em caso de falha**. Sem o item, o botão mostra essa mensagem e não move o jogador; com o item, executa o texto de sucesso. O item é verificado, mas não consumido.
- Na aba **Ações do jogo**, selecione uma das opções originais da campanha da sala escolhida para alterar o rótulo, ocultá-la ou editar a narrativa exibida na cena. O editor mostra a narrativa original como referência; use **RESTAURAR NARRATIVA ORIGINAL** para voltar ao texto dinâmico do jogo. Rolagens, custos, itens e resultados continuam registrados no histórico, e os callbacks e requisitos originais são preservados.
- Na aba **Itens**, consulte os itens existentes no jogo e selecione um para preencher rapidamente a ação de inventário do botão selecionado. O campo de item também aceita nomes personalizados.
- Na aba **Loot**, edite as tabelas das caixas existentes ou crie tabelas personalizadas. Cada item aceita raridade, peso relativo e quantidade mínima/máxima; as regras da tabela controlam custos, buscas seguintes, usos, quantidade de itens, chances por raridade e testes. Tabelas originais não podem ser apagadas. Para criar uma caixa em uma sala, adicione um botão na aba **Botões**, escolha **Abrir caixa de loot** e selecione a tabela. O custo e o limite definidos no botão substituem os da tabela quando preenchidos; os demais valores da tabela são herdados. O teste configurado na tabela usa 1d20 + perícia escolhida contra a dificuldade.
- **SALVAR NO JOGO** grava o mapa em `save\mapa-rpg.json`.
- **LOCALIZAR JOGO...** permite escolher a pasta que contém `RPG.jar` ou `RPG.exe` se o editor tiver sido movido para outro local.
- **ABRIR JSON...** e **SALVAR ARQUIVO...** permitem trabalhar com cópias do mapa.

Se houver um mapa antigo em outra pasta `save`, o editor pode abri-lo como origem; use **SALVAR NO JOGO** para gravá-lo na pasta de save correta, sem alterar o arquivo de origem.

Reinicie o RPG depois de salvar para carregar as alterações. Conexões envolvendo salas adicionadas criam opções de entrada e saída; as conexões entre as seis salas originais continuam respeitando a navegação e a progressão da campanha. Salas personalizadas aparecem no mapa do jogador depois de visitadas. Os usos limitados de botões e as salas personalizadas descobertas são salvos junto com a campanha.

O formato atual é `changed-rpg-map`, versão `11`. Mapas exportados pelo antigo `editor-mapa.html` (versão `1`) e mapas das versões `2` a `10` continuam compatíveis; larguras de corredor, botões, opções de teste, requisitos, efeitos, chance e tabelas de loot recebem valores padrão ao importar mapas antigos. Mensagens pós-clique de mapas v7 são preservadas separadas dos novos overrides de narrativa.
