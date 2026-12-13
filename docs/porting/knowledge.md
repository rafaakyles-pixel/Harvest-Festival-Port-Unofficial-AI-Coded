# Conhecimento e interfaces — contratos vigentes

Consultar para o pacote `harvestfestival.knowledge` / `harvestfestival.knowledge.client` (`CalendarBlock`, `CalendarBlockItem`, `CalendarScreen` e escolha de aniversário pelo jogador).

## Bloco, item e tela do calendário — fatia 38

### Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/`:
- `knowledge/block/BlockCalendar.java`, `knowledge/HFKnowledge.java` e `knowledge/item/ItemBook.java` (`Book.CALENDAR`): bloco direcional de parede com caixas por face (`NORTH`/`SOUTH`/`EAST`/`WEST`), sem colisão física (`getCollisionBoundingBox == NULL_AABB`), dureza `0.2F`, som `SoundType.CLOTH`, suporte sólido na face oposta e proibição de vizinho horizontal `Material.CACTUS`, abertura da `GuiCalendar` ao interagir sem agachar (`!isSneaking()`) tanto no bloco quanto ao usar `Book.CALENDAR` na mão, e inclusão em `addToBlacklist`.
- `knowledge/gui/calendar/GuiCalendar.java`, `button/ButtonDate.java`, `ButtonNext.java`, `ButtonPrevious.java`, `api/calendar/Weekday.java`, `api/calendar/Festival.java` e `api/npc/NPC.java`: grade 30 dias em colunas `SUN..SAT`, `6` linhas apenas quando o dia 1 cai em sábado (`5` nos demais), botões Anterior/Próximo (`v=39`/`v=22`, `u=220/232/244`, ocultando Anterior em `Spring Year 1`), destaque do dia atual (`u=10, v=54, 26×26`), e exibição de festivais não ocultos + aniversários de NPCs com `RelationStatus.MET`.
- `player/stats/StatsServer.java`, `core/handlers/SyncHandler.java` e `player/packet/PacketSyncBirthday.java`: no original não havia escolha manual na `GuiCalendar`; `StatsServer.setBirthday` gravava a data do primeiro login uma única vez apenas se `birthday == null`.

### Decisões do responsável (07/12/2026)

1. **Escolha única de aniversário:** permitida pela `CalendarScreen` somente enquanto `PlayerBirthday.get(player).isEmpty()` (fiel ao `if (birthday == null)` de `StatsServer.setBirthday`); redefinição e limpeza continuam restritas ao comando administrativo `/hf birthday`.
2. **Fluxo de seleção na tela:** clicar sobre um dia (`1..30`) seleciona a data pendente e habilita o botão explícito `"Definir Aniversário"` abaixo da grade para envio da confirmação, evitando cliques acidentais durante a navegação entre estações.
3. **Filtro de aniversários de NPCs:** exibir apenas aniversários de NPCs já conhecidos pelo jogador (`RelationStatus.MET` em `PlayerRelationships`), omitindo automaticamente NPCs não encontrados e entradas técnicas sem `MET` (como `harvestfestival:npc/test_example`).
4. **Uso do item `harvestfestival:calendar`:** posicionar `CalendarBlock` em faces horizontais sólidas (`useOn`) e também abrir `CalendarScreen` ao usar o item no ar sem agachar (`use`), fiel ao `ItemBook(Book.CALENDAR)`.

### Conteúdo, recursos, rede e regras puras

- **Registro (`KnowledgeContent`):** bloco `harvestfestival:calendar` (`CalendarBlock`, `SoundType.WOOL`, `strength(0.2F)`, `noCollision()`, `noOcclusion()`, `PushReaction.DESTROY`), item `harvestfestival:calendar` (`CalendarBlockItem` com `Item.Properties::useBlockDescriptionPrefix`), tags `harvestfestival:calendars` (bloco/item), `harvestfestival:calendar_invalid_neighbors` (`minecraft:cactus`) e inclusão de `#harvestfestival:calendars` em `data/harvestfestival/tags/item/gifts/blacklist.json`. Destino criativo em `CreativeTabs.TOOLS_AND_BLOCKS` (após `blue_feather`).
- **Recursos e proveniência visual:** texturas originais copiadas integralmente de `reference/original-1.12.2/` (licença MIT, `Snownee/Harvest-Festival` branch `1.12.2-0.6.X`):
  - `textures/blocks/calendar.png` (`16×16`) → `src/main/resources/assets/harvestfestival/textures/block/calendar.png`
  - `textures/items/calendar.png` (`16×16`) → `src/main/resources/assets/harvestfestival/textures/item/calendar.png`
  - `textures/gui/calendar.png` (`256×256`) → `src/main/resources/assets/harvestfestival/textures/gui/calendar.png`
  - `models/block/calendar.json` preserva a geometria de 8 caixas do original; `blockstates/calendar.json` aplica rotação horária 26.2 (`south=0`, `west=90`, `north=180`, `east=270`); loot table em `data/harvestfestival/loot_table/blocks/calendar.json` e traduções completas em `en_us.json` / `pt_br.json`.
- **Snapshot, grade e escolha de aniversário:**
  - `CalendarSnapshot.capture(ServerPlayer)` reúne `WorldCalendar.get(server)`, `PlayerBirthday.get(player)`, `FestivalRegistry.INSTANCE.all()` e `NpcBirthdays.INSTANCE.all()` filtrados por `RelationStatus.MET`, enviado via `OpenCalendarPayload` (`playToClient` em `KnowledgeNetwork`).
  - `CalendarGridModel` centraliza a navegação `SeasonView` (`Spring Year 1` bloqueia recuo), cálculo de linhas (`5` ou `6`), índices de coluna (`SUNDAY=0..SATURDAY=6`), destaque `isToday` por `(season, year, day)` e agregação ordenada de marcadores (`PLAYER_BIRTHDAY`, `FESTIVAL`, `NPC_BIRTHDAY`).
  - `ChooseBirthdayPayload` (`playToServer`) envia `(seasonOrdinal, day)` para `CalendarBirthdaySelection.handleServer`, que valida faixa (`0..3`, `1..30`), exige `sender == target` (`ServerPlayer`), grava uma única vez em `PlayerBirthday.BIRTHDAY` via `PlayerBirthday.trySetOnceOn` e reenvia `OpenCalendarPayload` para atualizar a tela aberta.
- **`CalendarScreen` (`harvestfestival.knowledge.client`):** renderiza o tabuleiro com `calendar.png`, títulos `Season - Year N`, cabeçalhos `SUN..SAT` / `DOM..SÁB`, moldura dourada do dia atual, ícones representativos (`16×16` alternados a cada `60` ticks) + pontos indicadores coloridos para múltiplos eventos, tooltips detalhados por dia e botão/rodapé do aniversário.

### Divergências intencionais registradas

1. Item e bloco unificados no registro moderno `harvestfestival:calendar` (`CalendarBlock` + `CalendarBlockItem`), substituindo `ItemBook` com metadado numérico (`Book.CALENDAR`).
2. `CalendarBlock.getStateForPlacement` exige clique em face horizontal válida (`clickedFace.getAxis().isHorizontal()`), mantendo a restrição de colocação na parede do `ItemBook.onItemUse` original.
3. Proibição de vizinho horizontal `Material.CACTUS` convertida para a tag data-driven `harvestfestival:calendar_invalid_neighbors` (com fallback para `Blocks.CACTUS`), e atualização de suporte feita via `updateShape` retornando `Blocks.AIR`.
4. Escolha manual e única do aniversário do jogador na `CalendarScreen` (aprovada pelo responsável) em vez da atribuição automática da data do primeiro login em `StatsServer.setBirthday`, reutilizando `PlayerBirthday.BIRTHDAY` e `/hf birthday`.
5. `CalendarSnapshot` lê diretamente a data real em `FestivalRegistry` sem o deslocamento `+1` dia usado na `GuiCalendar` 1.12.2 (que existia apenas para compensar o offset `-1` de cartas em `CalendarAPI`), e usa itens vanilla representativos no calendário visual enquanto itens de animais/culinária não existem.

### APIs verificadas e validação

- **Fontes exatas verificadas (`minecraft-patched-26.2.0.93-sources.jar` / `neoforge-26.2.0.93-sources.jar`):** `HorizontalDirectionalBlock`, `BlockItem`, `BlockBehaviour.Properties` (`noCollision`, `noOcclusion`, `pushReaction`), `Item.Properties.useBlockDescriptionPrefix`, `Screen.extractRenderState`, `AbstractButton`, `Button`, `NarrationElementOutput`, `GuiGraphicsExtractor` (`blit`, `text`, `centeredText`, `item`, `fill`, `outline`, `setTooltipForNextFrame`, `setComponentTooltipForNextFrame`), `RenderPipelines.GUI_TEXTURED`, `RegisterPayloadHandlersEvent` (`playToClient`/`playToServer`), `ClientPacketDistributor` e `PacketDistributor`.
- **Validação automatizada (`.\gradlew.bat build test --rerun`):** **3 testes novos** em `CalendarKnowledgeTest` (grade `1..30`, navegação, `isToday` e agregação com filtro `MET` + codec/despacho de `OpenCalendarPayload`; codec, autorização, validação `0..3`/`1..30`, regra de definição única e persistência NBT comprimido de `ChooseBirthdayPayload`/`CalendarBirthdaySelection`/`PlayerBirthday`; dimensões `ImageIO` das 3 texturas, JSONs de blockstate/modelos/item/loot/tags, formas do `CalendarBlock` e traduções `en_us`/`pt_br`) e `CreativeTabsTest` atualizado para `33` itens visíveis distintos. Suíte total executada com **481 testes**, 0 falhas/erros/ignorados.
- **Limitações:** `runClient`, inspeção visual da tela em mundo real, quebra/colocação física no mundo e dedicado/multiplayer não foram executados pelo agente; permanecem para validação manual.
