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
  - `textures/gui/calendar.png` (`256×256`): removida na Fatia `53-A` (`UI.0.1.4`) após confirmação de zero consumidores ativos.
  - `models/block/calendar.json` preserva a geometria de 8 caixas do original; `blockstates/calendar.json` aplica rotação horária 26.2 (`south=0`, `west=90`, `north=180`, `east=270`); loot table em `data/harvestfestival/loot_table/blocks/calendar.json` e traduções completas em `en_us.json` / `pt_br.json`.
- **Snapshot, grade e escolha de aniversário:**
  - `CalendarSnapshot.capture(ServerPlayer)` reúne `WorldCalendar.get(server)`, `PlayerBirthday.get(player)`, `FestivalRegistry.INSTANCE.all()` e `NpcBirthdays.INSTANCE.all()` filtrados por `RelationStatus.MET`, enviado via `OpenCalendarPayload` (`playToClient` em `KnowledgeNetwork`).
  - `CalendarGridModel` centraliza a navegação `SeasonView` (`Spring Year 1` bloqueia recuo), cálculo de linhas (`5` ou `6`), índices de coluna (`SUNDAY=0..SATURDAY=6`), destaque `isToday` por `(season, year, day)` e agregação ordenada de marcadores (`PLAYER_BIRTHDAY`, `FESTIVAL`, `NPC_BIRTHDAY`).
  - `ChooseBirthdayPayload` (`playToServer`) envia `(seasonOrdinal, day)` para `CalendarBirthdaySelection.handleServer`, que valida faixa (`0..3`, `1..30`), exige `sender == target` (`ServerPlayer`), grava uma única vez em `PlayerBirthday.BIRTHDAY` via `PlayerBirthday.trySetOnceOn` e reenvia `OpenCalendarPayload` para atualizar a tela aberta.
- **`CalendarScreen` (`harvestfestival.knowledge.client` — fechada e aceita em `UI.0.1.4` / Fatia 53-A em 30/12/2026):** usa sprites modulares `nine_slice` em `textures/gui/sprites/calendar/` com painel `348×204` (`+26px` em meses de `6` semanas, células `24×24`), decoração sazonal nos 4 cantos (`corner_*`), guirlanda superior (`edge_top`) e acentos da pílula (`pill_accent_*`) compostos em `1:1`, botão fechar `X`, placa `title_plaque`, `season_pill`, hover `day_slot_event_*`, painel lateral *"Eventos do Mês"* rolável com `CalendarGridModel.marqueeOffset` e botões `btn_wood*` para confirmação única de aniversário.
- **Paginação e higiene de sprites — Fatia `53-A` (`UI.0.1.4`, 30/12/2026):**
  - `CalendarGridModel` estendido (sem quebrar API anterior) com `MAX_ROWS_PER_PAGE = 6`, `pageCount`, `pageForDay`, `initialPage`, `buildPage`, `slicePage`, `GridPage` (`isPaginated`, `visibleRows`, `hasPrevious`, `hasNext`) e sobrecarga `collectSeasonEvents(List<DayCell>)`.
  - Critério estritamente pelo número de linhas da grade (`totalRows > 6`), preservando integralmente o layout visual sem controles de página quando `totalRows <= 6` (incl. `days_per_season == 30`, `31..36`, e `37` quando dia 1 < sábado). Em estações paginadas, mantém sempre `6` linhas visíveis + barra de paginação (`+18px` em `panelHeight`, `calendarBoxH` e `sidebarH`) com `arrow_left`/`arrow_right`/`arrow_right_disabled` (corrigido), indicador `Days/Dias %1$s–%2$s (%3$s/%4$s)` ou `Day/Dia %1$s (%2$s/%3$s)` e 4 novas chaves `en_us`/`pt_br` (`page.previous`, `page.next`, `page_indicator`, `page_indicator_single`).
  - Navegação por botões, roda do mouse (sobre a grade troca página; sobre a lista lateral rola eventos sem vazar para a grade) e teclado (`PageUp`/`PageDown`), parando nas extremidades. Abre na página do dia atual na estação vigente e na página `0` nas demais; trocar estação recalcula a página; trocar página preserva `pendingSelection` de aniversário e `sidebarScrollOffset`.
  - Lista lateral exibe **todos** os eventos da estação; clicar em um evento salta para a página correspondente e destaca a célula com contorno dourado (`0xFFD99B26`) até interação posterior. Números de 4 dígitos (`1000..3000`) recebem escala proporcional via `graphics.pose()` para caber em `24×24` sem corte.
  - **Higiene de sprites (zero órfãos em `textures/gui/sprites/calendar/`):** removidos `textures/gui/calendar.png` (e constante `CALENDAR_TEXTURE`) e os 12 `seasons/{spring,summer,autumn,winter}/edge_{left,right,bottom}.png` (sem `.mcmeta`); movidos `badges/badge_fish.png`, `icons/icon_fish.png` e `icons/icon_sun.png` (sem consumidor ativo) para `ui-staging/calendar_parts/unused/`, restando exatamente **77 PNGs ativos**.
  - **Divergências registradas (53-A):** paginação em blocos de 6 linhas com barra fixa e salto pela lista lateral (ausente no 1.12.2, que era fixo em 30 dias); escala automática de rótulos de 4 dígitos; uso de `arrow_right_disabled` na seta direita inativa.
  - **Validação (`.\gradlew.bat build test --rerun`):** `CalendarKnowledgeTest` com **5 testes** (novo `paginationCoversAllDaysPreservesWeekdaysAndLinksSidebarEvents` cobrindo `days_per_season` em `30/31/36/37/60/90/300/3000` nas 7 colunas iniciais, cobertura exata sem lacunas/duplicatas, `initialPage`, salto por lista lateral, ausência de órfãos no diretório de sprites e paridade `en_us`/`pt_br` de todas as chaves `harvestfestival.calendar.*`) e `ArchitectureBoundaryTest` (`7/7`). Suíte total: **137 suítes / 704 testes executados, 0 falhas, 0 erros, 0 ignorados**. `runClient` não executado pelo agente.
- **Extensões puras anteriores em `CalendarGridModel`:** `EventSlotStyle`, `SeasonEvent`, `slotStyleFor`, `badgeNameFor`, `iconNameFor`, `primaryMarker`, `hasTooltip`, `collectSeasonEvents` e `marqueeOffset` (mantendo integralmente a API pública da Fatia 38).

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

---

## Livro de estatísticas extensível por tags — Fatia 39-A

### Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/`:
- `knowledge/item/ItemBook.java` (`Book.STATISTICS`): item único não empilhável que abre `GuiStats` ao usar sem agachar (`!isSneaking()`) e integra `gifts/blacklist`.
- `knowledge/gui/stats/GuiStats.java` e `core/base/gui/GuiBaseBook.java`: livro de duas páginas (`154×202` por página, `308×202` total) usando `book_cooking_left.png` (`u=102, v=0`), `book_cooking_right.png` (`u=0, v=0`), abas laterais esquerdas (`26×32` em `u=26`), abas direitas (`26×32` em `u=0`), botões de paginação (`15×10`, `v=224+state*11`) e ícones de `icons.png` (`0,16` para coleções, `16,16` para relações) + `Items.FEATHER` para missões.
- `knowledge/gui/stats/CollectionHelper.java`, `collection/page/PageCollection.java`, `PageShipping.java`, `collection/button/ButtonSearch.java` e `ButtonShipped.java`: grade `7×8` por página (`112` itens por abertura), busca por nome, `@modid` e operadores numéricos (`=`, `<=`, `<`, `>=`, `>`) ocultando itens não obtidos durante busca ativa (`hasObtainedStack`), exibindo nome + valor em `G` no tooltip quando obtido.
- `knowledge/gui/stats/relations/page/PageNPC.java` e `relations/button/ButtonRelationsNPC.java`: `14` NPCs por abertura (`7` por página), nome mascarado como `"???????"` quando sem `RelationStatus.MET`, `10` corações (`hearts = relationship / 50000 * 10`) e indicadores de `TALKED`/`GIFTED`.
- `knowledge/gui/stats/quests/page/PageQuests.java`, `quests/button/ButtonQuest.java` e `ButtonQuestNull.java`: `12` missões ativas por abertura (`6` por página), título em negrito, ícone, descrição quebrada e mensagem `"No Active Quests!"` quando vazio.

### Conteúdo, dados, rede e modelo puro

- **Item e recursos (`KnowledgeContent`, `CreativeTabs`):**
  - `harvestfestival:stats_book` (`StatsBookItem`, `stacksTo(1)`): abre `StatsBookScreen` ao usar no ar sem agachar (`KnowledgeNetwork.sendOpenStatsBook`); adicionado em `CreativeTabs.TOOLS_AND_BLOCKS` após `calendar` (`34` itens visíveis) e em `data/harvestfestival/tags/item/gifts/blacklist.json`.
  - Texturas originais MIT copiadas de `reference/original-1.12.2/`:
    - `textures/items/book_knowledge.png` (`16×16`) → `src/main/resources/assets/harvestfestival/textures/item/stats_book.png`
    - `textures/gui/book_cooking_left.png` (`256×256`) → `src/main/resources/assets/harvestfestival/textures/gui/book_cooking_left.png`
    - `textures/gui/book_cooking_right.png` (`256×256`) → `src/main/resources/assets/harvestfestival/textures/gui/book_cooking_right.png`
    - `textures/gui/icons.png` (`256×256`) → `src/main/resources/assets/harvestfestival/textures/gui/icons.png`
  - Definição 26.2 em `assets/harvestfestival/items/stats_book.json`, modelo em `assets/harvestfestival/models/item/stats_book.json` e traduções em `en_us.json` / `pt_br.json`.
- **Categorias extensíveis por tags (`StatsCollectionCategory`, `StatsCollectionRegistry`):**
  - Datapack recarregável em `data/harvestfestival/stats_collections/*.json` (`AddServerReloadListenersEvent`, ordenação por `(order, id)`), com categoria padrão `data/harvestfestival/stats_collections/shipping.json` (`include_priced_items: true`, ícone `harvestfestival:strawberry`).
  - Cada categoria suporta `id`, `title_key` opcional, `icon`, `order`, `include_priced_items` (consulta `ShippingValueService.get().getSellValue`), `item_tags` e `exclude_tags` (aceitando `ns:path` ou `#ns:path`), sem categorias hardcoded de culinária/pesca/mina.
- **Snapshot, rede e modelo puro:**
  - `StatsBookSnapshot` (`CollectionCategorySnapshot`/`CollectionItemEntry`, `NpcRelationEntry`, `ActiveQuestEntry`) agrega `StatsCollectionRegistry` + `BuiltInRegistries.ITEM` + `ShippingValueService` + `PlayerTracking`, `NpcRegistry` + `PlayerRelationships`, e `PlayerQuests` + `QuestRegistry` (ícone do item de entrega literal/tag ou `minecraft:feather` fallback).
  - `OpenStatsBookPayload` (`harvestfestival:open_stats_book`, `playToClient` em `KnowledgeNetwork`) envia o snapshot completo ao jogador titular.
  - `StatsBookModel` concentra a paginação pura (`COLLECTION_PAGE_SIZE = 112`, `RELATIONS_PAGE_SIZE = 14`, `QUESTS_PAGE_SIZE = 12` com clamp de página), busca (`filterCollection`/`matchesSearch` com operadores `=`, `<=`, `<`, `>=`, `>`, `@modid`, substring e ocultação de não-obtidos durante busca), resumo (`collectionSummary`) e mascaramento `UNKNOWN_NPC_TEXT` (`"???????"`).
- **`StatsBookScreen` (`harvestfestival.knowledge.client`) e `KnowledgeClient`:**
  - Renderiza o livro duplo com 3 abas principais à esquerda (Coleções, Relações, Missões), sub-abas de categorias à direita (até 4 visíveis), `EditBox` sem borda sobre o campo de busca, sprites de coração vanilla (`hud/heart/container` + `hud/heart/full`), badges compactos (`TALKED`, `GIFTED`, `MARRIED`) e tooltips detalhados.

### Divergências intencionais registradas

1. Item separado `harvestfestival:stats_book` em registro moderno no lugar de metadado numérico em `ItemBook` (`Book.STATISTICS`), mantendo `stacksTo(1)` e blacklist de presentes.
2. Categorias de coleções orientadas a datapacks/tags (`data/harvestfestival/stats_collections/*.json`) com fallback padrão para itens precificados em `ShippingValueService`, eliminando o acoplamento a `CollectionHelper` hardcoded de pesca/culinária/mineração descartados do núcleo.
3. Dados agregados em snapshot autoritativo servidor → cliente (`OpenStatsBookPayload`) no momento da abertura, em vez de consultar repositórios globais somente no cliente.
4. Na aba de coleções, exibe contagem `Shipped: N` além do status obtido/valor unitário, e aplica camada escurecida sobre o ícone do item não obtido (`nextStratum` + `fill`) em vez de tint OpenGL legado; na aba de relações, inclui o indicador adicional `MARRIED` já portado na Fatia 33 e badges compactos `T`/`G`/`♥` em lugar dos ícones `ItemNPCTool`.
5. Aba de Notas (`PageNotes`/`PageTown`) e aba de Animais (`PageAnimals`) omitidas nesta fatia conforme escopo (reservadas para 39-B e 48).

### APIs verificadas e validação

- **Fontes exatas verificadas (`minecraft-patched-26.2.0.93-sources.jar`):** `StreamCodec.composite` (até 12 campos), `EditBox` (`setBordered`, `setResponder`, `setHint`, `setMaxLength`, `setTextColor`, `setTextShadow`), `AbstractWidget.visible`/`active`, `GuiGraphicsExtractor` (`nextStratum`, `blitSprite`, `item`, `fill`, `outline`, `setComponentTooltipForNextFrame`).
- **Validação automatizada (`.\gradlew.bat build test --rerun`):** **5 testes novos** em `StatsBookTest` (coleções extensíveis por tags/`exclude_tags`, carga JSON com descarte de inválido, operadores de busca com ocultação de não-obtidos, resumo e paginação `112`; relações com mascaramento de não-conhecidos, corações `0..10`, status `MET`/`TALKED`/`GIFTED`/`MARRIED` e paginação `14`; missões ativas/estado vazio e paginação `12`; round-trip `STREAM_CODEC` e despacho de `OpenStatsBookPayload`; dimensões `ImageIO` das 4 texturas, JSONs de item/modelo/`shipping.json`/blacklist e traduções `en_us`/`pt_br`), além de atualização em `CreativeTabsTest` (`34` itens visíveis) e `CropTestSupport.bindItems()` para `STATS_BOOK`, e passagem integral de `ArchitectureBoundaryTest`. Suíte total efetivamente executada: **507 testes**, 0 falhas, 0 erros, 0 ignorados.
- **Limitações:** `runClient`, abertura física do livro em sessão de jogo, inspeção visual da tela e comportamento em servidor dedicado/multiplayer não foram executados pelo agente; permanecem para validação manual.

---

## Notas e guia inicial no Livro de Estatísticas — Fatia 39-B

### Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/` e `lang/en_US.lang`:
- `knowledge/HFNotes.java`, `api/knowledge/Note.java` e `Category.java`: notas associadas a `Category` (`FARMING`, `ACTIVITIES`, `TOWNSHIP`, `OTHER` comentada), com ícone padrão papel em `icons.png` (`u=0/16/32, v=32`), `ItemStack` ou coordenada de textura GUI (`TREES` em `icons.png`, `0, 64`), flag `isSecret` e chaves `<ns>.note.<path>.title`/`.description`.
- `knowledge/gui/stats/notes/page/PageNotes.java`, `PageTown.java`, `PageFarming.java`, `PageActivities.java`, `PageOther.java` e `button/ButtonNote*.java`: ocultam notas secretas não aprendidas (`note.isSecret() && !learntNotes.contains(...)`), exibem grade `7×8` na página esquerda (`ButtonNote` com estado bloqueado/desbloqueado, marca `"NEW"` quando não lida e som suprimido quando bloqueada), paginação de texto na página direita (`ButtonNoteNext`/`ButtonNotePrevious` em `273, 172` e `173, 172`) e marcação via `PacketMarkRead`.
- `player/tracking/Tracking.java`, `TrackingServer.java`, `TrackingClient.java`, `player/packet/PacketMarkRead.java`, `core/handlers/GuiHandler.java` (linhas 70/118), `quests/player/meetings/QuestMeetJade.java`, `QuestMeetJenni.java`, `QuestMeetGoddess.java`, `npcs/packet/PacketGift.java` e `shops/HFShops.java` (`setNote`): aprendizado ao abrir loja (`SHOPPING`), concluir `QuestMeetJade` (`CROP_FARMING`, `SICKLE`), concluir `QuestMeetJenni` (`SUPERMARKET`), comprar sementes de árvore (`TREES`) e comprar caixa de remessas (`SHIPPING`), além de mensagem colorida no chat (`note.learnt` amarelo / `note.discovered` ciano).

### Conteúdo, dados, persistência, gatilhos e UI

- **Notas data-driven (`NoteCategory`, `NoteIcon`, `NoteDefinition`, `NoteRegistry`):**
  - Carregamento recarregável via `/reload` em `data/*/notes/*.json` (`AddServerReloadListenersEvent`, ordenação `(order, id)`), com descarte seguro de entradas inválidas/duplicadas.
  - **8 notas** populadas em `data/harvestfestival/notes/` correspondentes aos sistemas já portados: `blueprints` (Fatia 45), `goddess` (Fatia 45), `farming` (`minecraft:carrot`), `sickle` (`harvestfestival:sickle`), `trees` (`icons.png` `0, 64`), `shops` (`PAPER`), `shipping` (`harvestfestival:shipping_box`) e `supermarket` (`harvestfestival:cucumber_seeds`), com textos originais em `en_us.json` e traduções completas em `pt_br.json`.
- **Persistência em `TrackingData` / `PlayerTracking` (`harvestfestival.player`):**
  - Escolhido estender `TrackingData` com campos opcionais compatíveis `learned_notes` e `read_notes` (construtor retrocompatível de 2 argumentos e invariante `readNotes ⊆ learnedNotes`) em vez de criar um novo attachment em `knowledge`. Motivo: preserva o desenho original de `Tracking` junto a `obtained`/`shipped`, reutiliza `copyOnDeath()` + `OwnerAttachmentSync` sem um 6º attachment e permite que `quests` e `shops` ensinem notas diretamente via `PlayerTracking` respeitando o DAG (`knowledge` continua consumidor de topo; nenhum sistema importa `knowledge`). Notificações no chat passam por `PlayerTracking.NoteLearnedListener` conectado na composição raiz em `HarvestFestival` a `NoteDefinition::notifyLearned`.
- **Gatilhos declarativos, gatilhos práticos em mundo e entrega do livro:**
  - Adicionado campo opcional `notes` em `QuestDefinition.Reward` (`QuestActions.grantRewards` / `grantNoteRewards`) e em `ShopListing` (`ShopTransactions.handlePurchase` / `recordPurchasedNotes`): `meet_jade.json` (12ª missão, requer `meet_yulif`, ferramentas iniciais + `3× turnip_seeds` + `farming`/`sickle`), `meet_jenni.json` (`supermarket`), as 5 sementes de árvore em `general.json` (`trees`) e `shipping_box` em `carpenter.json` (`shipping`), além de `ShopTransactions.handleOpenShop` ensinando `harvestfestival:shops`.
  - Adicionados gatilhos práticos em mundo para aprendizado direto ao executar ações equivalentes mesmo fora da trilha de NPCs/lojas: `ToolActions.useArea` (quando `changes > 0`) e `CropSeedItem.addPlantedListener` (em `HarvestFestival`) ensinam `harvestfestival:farming`; `SickleItem.mineBlock` (alvos de `SickleArea`) ensina `harvestfestival:sickle`; `TreeSeedItem.addPlantedListener` (em `HarvestFestival`) ensina `harvestfestival:trees`; e `PlayerShipping.addDepositListener` / `addShippedListener` (em `HarvestFestival`) ensinam `harvestfestival:shipping`.
  - Entrega do `stats_book` pela Deusa (`PacketGift`/`QuestMeetGoddess`) adiada para a Fatia 45 conforme escopo.
- **Snapshot, rede, modelo puro e `StatsBookScreen`:**
  - `StatsBookSnapshot` ampliado com `List<NoteEntry> notes` (`NoteEntry.STREAM_CODEC` de 8 campos) e `List<ActiveQuestEntry> completedQuests` (5 campos em `StatsBookSnapshot.STREAM_CODEC`, mantendo construtores legados de 3 e 4 argumentos), omitindo notas secretas ainda não aprendidas em `buildNotes`, populando missões concluídas reais via `buildCompletedQuests` (filtrando `QuestDefinition::realQuest` com `dialogues().completeKey()`, omitindo apresentações `meet_*` com `"real_quest": false`) e oferecendo `withNoteMarkedRead`.
  - `MarkNoteReadPayload` (`harvestfestival:mark_note_read`, `playToServer` em `KnowledgeNetwork`) e `NoteReadSelection.handleServer`/`tryMarkReadOn` validam que o jogador já aprendeu a nota antes de gravar leitura (recusando notas não aprendidas).
  - `StatsBookModel` (`MainTab.NOTES`, `QuestSubTab { ACTIVE, COMPLETED }`, `NOTES_GRID_PAGE_SIZE = 56`, `NOTE_TEXT_LINES_PER_PAGE = 14`, `LOCKED_NOTE_TITLE = "???"`, `isPriceRevealed(CollectionItemEntry)` exigindo `shippedCount > 0 && sellValue > 0` inclusive nos operadores numéricos de busca, e `selectQuests(snapshot, QuestSubTab)`) e `StatsBookScreen` renderizam a 4ª aba esquerda (`icons.png` `0,32`), sub-abas de Notas à direita (`icons.png`), grade `7×8` com destaque para não lidas e leitor paginado (`173, 172` / `273, 172`), sub-aba direita de `Missões` (`Ativas`/`Concluídas`), ocultação do valor de venda (`Valor de Venda: ???`) enquanto o item não tiver sido enviado ao menos uma vez, e paleta de alto contraste sem sombra sobre o pergaminho dentro das margens seguras (`LEFT_PAGE_X = 20..142`, `RIGHT_PAGE_X = 164..288`, `HEADER_Y = 14`, `CONTENT_Y = 26`, `FOOTER_Y = 173`, recorte por largura real de texto estilizado via `clipStyledToWidth`).

### Divergências intencionais registradas

1. Definições de notas, categorias e ícones em JSON recarregável (`data/harvestfestival/notes/*.json`) e recompensas de notas em JSON de missões/lojas (`notes`), substituindo `HFNotes`/`Note` estáticos e hooks Java espalhados.
2. `supermarket.json` utiliza `harvestfestival:cucumber_seeds` como ícone e `TOWNSHIP` usa ícone de `icons.png` (`16, 0`) enquanto `HFBuildings.SUPERMARKET` / `CARPENTER` não existem no port; `NoteRenderUpgrading`/`Repairing`/`CursedTools` e notas de sistemas futuros ficam fora desta fatia.
3. `meet_jade.json` adaptada ao motor declarativo atual (`talk`, requerendo `meet_yulif`, entregando enxada/regador/foice/`3× turnip_seeds` + notas `farming`/`sickle`), deixando o tutorial multi-etapa de diálogo e entregas repetíveis de flores para a Fatia 45.
4. Entrega inicial do `stats_book` pela Deusa mantida fora desta fatia (adiada para a Fatia 45).
5. Paginação da grade de notas corrigida para passos consistentes de `56` itens (`7×8`) por página esquerda, em vez de `list.size() / 112` do `PageNotes.java` original, e texto do leitor ajustado para `14` linhas por página respeitando a área útil do pergaminho.
6. Melhorias aprovadas pós-teste da 39-B em relação ao comportamento original: aprendizado adicional das notas por ações práticas em mundo (`arar/regar`, `foice`, plantio de sementes/árvores, depósito/remessa), sub-aba `Concluídas` na aba `Missões`, ocultação do preço de venda na aba `Coleções` até o primeiro envio (`shippedCount > 0`), e paleta/margens de alto contraste sem sombra no livro para evitar baixa legibilidade e corte de texto.

### APIs verificadas e validação

- **Fontes exatas verificadas (`minecraft-patched-26.2.0.93-merged.jar`):** `AbstractWidget.playDownSound(SoundManager)`, `TextColor.fromLegacyFormat(ChatFormatting)`, `Codec.either`, `StreamCodec.composite` (8 campos em `NoteEntry` e 5 em `StatsBookSnapshot`).
- **Validação automatizada (`.\gradlew.bat build test --rerun`):** na entrega inicial (512 totais) + revisão pós-teste (**515 testes**) + filtro `real_quest` nas concluídas (**520 testes efetivamente executados em 94 suítes**, 0 falhas, 0 erros, 0 ignorados): **6 testes** em `NotesKnowledgeTest` (carga/validação dos 6 JSONs reais + rejeição isolada de inválidos/duplicados; gatilhos declarativos de missão/loja e formatação normal/secreta; modelo puro da aba Notas com `14` linhas/página; `MarkNoteReadPayload`/`NoteReadSelection` com recusa de nota não aprendida + `OpenStatsBookPayload` round-trip; traduções `en_us`/`pt_br` para notas, UI e `meet_jade`; gatilhos práticos de ferramentas e depósito em caixa de remessas), **5 testes** atualizados em `StatsBookTest` (incluindo `isPriceRevealed` / ocultação em busca numérica até envio, reflexo imediato de `ShippingPrices.setWorldOverrides` na categoria `shipping`, `buildCompletedQuests` filtrando `realQuest == false`, `selectQuests`, `OpenStatsBookPayload` com `completedQuests` e novas chaves de tradução), além de ampliações em `PlayerTrackingTest` (incl. NBT legado sem `learned_notes`/`read_notes` e `copyOnDeath`), `OwnerAttachmentSyncTest`, `QuestRegistryTest` (`12` missões e verificação `realQuest` por `meet_*` vs reais), `ShopRegistryTest`, `WorldShippingPricesTest` (`2` testes em `harvestfestival.shipping`) e `ArchitectureBoundaryTest` (`7` testes).
- **Limitações:** `runClient`, inspeção visual da aba Notas e fluxo completo em mundo vivo/multiplayer não foram executados pelo agente; permanecem para validação manual.

---

## Tooltips de valor de remessa e tela de configuração — Fatia 40-B

- **Tooltip de valor de remessa (`ItemTooltipModel`, `KnowledgeClient`):**
  - `ItemTooltipModel.formatShippingValue(long sellValue, long shippedCount)` aplica a mesma política de revelação de `StatsBookModel.isPriceRevealed`: oculta itens sem preço (`sellValue <= 0`), exibe `Remessa: ???` (`tooltip.harvestfestival.shipping.value_hidden`) antes do primeiro envio (`shippedCount <= 0`) e exibe `Remessa: XG` (`tooltip.harvestfestival.shipping.value`) em dourado após enviado ao menos uma vez (`shippedCount > 0`).
  - `KnowledgeClient.registerTooltips` (`RegisterTooltipAppendersEvent` / `TooltipLocation.POST_CUSTOM`, cliente-only) consulta `ShippingPriceSync.clientPrice(stack)`, `PlayerTracking.getShippedCount(player, stack.getItem())` e `HfClientConfig.showShippingValueTooltips()`.
- **Tela nativa de configuração (`ConfigScreenRegistration`):**
  - `ConfigScreenRegistration` (`@Mod(value = HfCore.MOD_ID, dist = Dist.CLIENT)` em `harvestfestival.knowledge.client`) registra `IConfigScreenFactory` → `ConfigurationScreen::new` para expor as seções `hud`, `tools`, `dialogue` e `tooltips` de `HfClientConfig` diretamente no menu Mods do NeoForge.
- **APIs verificadas nos fontes 26.2 / NeoForge 26.2.0.93:** `IConfigScreenFactory`, `ConfigurationScreen`, `ModContainer.registerExtensionPoint`, `RegisterTooltipAppendersEvent` (`TooltipLocation.POST_CUSTOM`).
- **Validação (`.\gradlew.bat build test --rerun`):** `2` testes novos em `ItemTooltipsTest` (revelação/ocultação de remessa, codecs `CropTooltipSync.Snapshot`/`ShippingPriceSync.Snapshot` e chaves `en_us`/`pt_br`), além de `HfClientConfigTest` e `ArchitectureBoundaryTest`, integrados aos `533` testes totais em `98` suítes sem falhas; `runClient` e inspeção visual da tela de configuração não executados pelo agente.

---

## `PageAnimals` e Notas de Animais — Fatia 48-C (27/12/2026)

- **Sub-aba `Animais` dentro de `Relações` (`StatsBookSnapshot`, `StatsBookModel`, `StatsBookScreen`):**
  - `StatsBookSnapshot` estendido com 6º campo `List<AnimalRelationEntry> animals` (mantendo construtores retrocompatíveis de 3, 4 e 5 argumentos; `withNoteMarkedRead` preserva `animals`), capturado em `ANIMAL_SCAN_RADIUS = 128.0D` para animais vivos e gerenciados (`AnimalContent.isManaged`, cobrindo HF e vanilla domesticados via `ranch_tag`), ordenado deterministicamente por `(species, customName lowercase, entityId)`.
  - `StatsBookModel.RelationsSubTab { NPCS, ANIMALS }`, `ANIMAL_MAX_HEARTS = 10` e `animalDisplayName`.
  - `StatsBookScreen` adiciona botões laterais `RelationsSubTabButton` (`NPCs` / `Animais`), paginação `14`/abertura (`7`/página), ícones `*_spawner`, `10` corações, badges compactos sem sobreposição (`F` alimentado, `♥` carinho, `T` petisco, `C` escovado para gado, `!` doente, `★` prenha) e tooltip completo (filhote, etiqueta do rancho, `X / 10 (N / 27.000)`, tamanho máximo desbloqueado, checklist diário, progresso de petiscos, produção e alertas de doença/gestação).
- **5 novas notas de animais (`data/harvestfestival/notes/`):** `care_cows`, `care_sheep`, `care_chickens`, `care_happiness` e `care_stress` (categoria `farming`, não secretas; `care_happiness`/`care_stress` usam o ícone padrão `NoteIcon.PAPER` omitindo `"icon"`), totalizando **13 notas** ativas no port. Aprendidas tanto na compra nas lojas `barn`/`poultry` quanto via `AnimalEvents.learnCareNotes` (domesticação, invocação, carinho ou desmonte de ave).
- **Validação (`.\gradlew.bat build test --rerun`):** **124 suítes / 633 testes executados, 0 falhas, 0 erros, 0 ignorados** (`NotesKnowledgeTest`: 13 notas e gatilhos de loja; `StatsBookTest`: +1 teste completo de `AnimalRelationEntry`, paginação, codec e paridade `en_us`/`pt_br`). `runClient` e inspeção visual da aba `Animais` não executados pelo agente.

---

## Coleção `mining` e notas de atividades — Fatias 49-A / 49-B2 (28/12/2026)

- **Coleção `data/harvestfestival/stats_collections/mining.json`:** `id: harvestfestival:mining`, ícone `harvestfestival:adamantite`, `order: 1`, `include_priced_items: false`, `item_tags: ["#harvestfestival:materials"]`. `shipping.json` passou a declarar `"exclude_tags": ["#harvestfestival:materials"]`, separando materiais de mineração da aba de remessas gerais (fiel a `CollectionHelper` / `PageShipping`).
- **4 notas de atividades (`data/harvestfestival/notes/`, categoria `activities`, não secretas):** `hammer` (ícone `harvestfestival:hammer`, `order: 10`), `axe` (ícone `harvestfestival:axe`, `order: 20`), `mining` (ícone `harvestfestival:ore_copper`, `order: 30`) e `elevator` (ícone `harvestfestival:mine_elevator`, `order: 40` — Fatia `49-B2`), totalizando **17 notas** antes da 50-B. Gatilhos práticos: `HammerItem.mineBlock`/`SmashingArea.performJumpSmash` (`hammer`), `AxeItem.mineBlock`/`TreeTasks`/`SmashingArea.performJumpSmash` (`axe`), `OreBlock.deliverDrops`/`playerDestroy`/`onSmashedDrops` via `MiningContent.notifyMiningNote` (`mining`) e `MineElevatorBlockItem.useOn`/`ElevatorCableItem.useOn` via `MiningContent.notifyElevatorNote` (`elevator`; gatilho comercial entra na `49-D`).

---

## Notas visuais de ferramentas (`upgrading`, `repairing`, `secret_cursed`) — Fatia 50-B (30/12/2026)

- **3 novas notas (`data/harvestfestival/notes/`, total **20 notas** ativas):**
  - `upgrading` (`township`, ícone GUI `icons.png` `0,48`, `order: 40`, aprendida em `meet_daniel`);
  - `repairing` (`township`, ícone `minecraft:anvil`, `order: 50`, aprendida em `meet_daniel`);
  - `secret_cursed` (`activities`, `secret: true`, ícone `harvestfestival:sickle_cursed`, `order: 50`, aprendida em `daniel_cursed_notes`).
- **`NoteVisualModel` (`harvestfestival.knowledge`) e `NoteVisualRenderer` (`harvestfestival.knowledge.client`):**
  - Integrado em `StatsBookScreen.renderNotes` na página `0` da nota selecionada.
  - Exibe tabela de upgrade (`5` linhas, `basic→copper .. blessed→mythic`), tabela de reparo (`6` linhas, `basic .. mythic`) ciclando nas `5` famílias HF (sem `fishing_rod`) a cada `2s` com moeda de `gui_elements.png` (`244,0`), seta de `book_cooking_left.png` (`0,235`), contagens de material e tooltips; e fileira das `5` ferramentas amaldiçoadas (sem `fishing_rod_cursed`).
- **Validação (`.\gradlew.bat build test --rerun`):** `NotesKnowledgeTest` atualizado (`20` notas + `NoteVisualModel` + gatilhos `meet_daniel`/`daniel_cursed_notes`); suíte total: **131 suítes / 671 testes, 0 falhas, 0 erros, 0 ignorados**. `runClient` e inspeção visual das 3 notas não executados pelo agente.

---

## Caixa de Correio (`mailbox`) e Sistema de Cartas (`letters`) — Fatia 51-A (30/12/2026)

- **Evidência consultada no original (leitura):** `api/core/Letter.java`, `core/block/BlockStorage.java` (seção `MAILBOX`, `MAILBOX_*_AABB`), `core/item/ItemBlockStorage.java`, `core/tile/TileMailbox.java`, `core/render/SpecialRendererMailbox.java`, `knowledge/letter/{LetterData,LetterDataServer,LetterHelper,LetterFestival}.java`, `knowledge/gui/letter/{GuiLetter,GuiButtonAccept,GuiButtonReject}.java`, `calendar/HFFestivals.java` (`setLetter`), `shops/HFShops.java` (`Storage.MAILBOX`), `knowledge/HFNotes.java` (`MAILBOX`), `models/block/mailbox.json`, `textures/{models/mailbox1.png,models/mailbox2.png,gui/letter.png,items/mail.png}` e `lang/en_US.lang`.
- **Bloco, item e BE (`KnowledgeContent`, `MailboxBlock`, `MailboxBlockItem`, `MailboxBlockEntity`):**
  - `harvestfestival:mailbox` (`strength(1.5F)`, `SoundType.WOOD`, `noOcclusion()`, `#minecraft:mineable/axe`, `stacksTo(1)`, em `CreativeTabs.TOOLS_AND_BLOCKS` após `stats_book` e em `gifts/blacklist.json`).
  - `canPlaceOnFence`: exige agachar (`isShiftKeyDown()`), face **horizontal** e bloco em `#minecraft:fences`; `MailboxBlock` preserva as 4 `VoxelShape`s exatas de `BlockStorage.MAILBOX_*_AABB` e abre a carta de maior prioridade ao interagir sem agachar (ou envia overlay `harvestfestival.mailbox.empty` se vazia).
  - Assets MIT copiados integralmente (SHA-256 verificado): `mailbox1.png`/`mailbox2.png` → `textures/block/`, `mail.png` → `textures/item/`, `letter.png` → `textures/gui/`; `models/block/mailbox.json`, `blockstates/mailbox.json` (`north=0, east=90, south=180, west=270`), `items/mailbox.json` e `loot_table/blocks/mailbox.json`.
- **Motor data-driven (`LetterPriority`, `LetterDefinition`, `LetterRegistry`, `LetterData`, `PlayerLetters`, `LetterService`):**
  - Carrega `data/*/letters/*.json` recarregável via `/reload` (`id`, `text_key` opcional padrão `<ns>.letter.<path>`, `priority` `highest..lowest`, `town_letter`, `rejectable`, `expiry_days >= 0` escalado por `days_per_season`, e `festival` `{id, season}`).
  - **8 cartas de convite de festival** populadas (`new_years`, `new_years_eve`, `cooking`, `chicken`, `cow`, `sheep`, `harvest`, `starry_night`), todas `town_letter: true`, `rejectable: true`, com traduções `en_us`/`pt_br` e nomes padronizados dos NPCs.
  - Cartas pessoais persistidas no attachment `harvestfestival:letters` (`copyOnDeath()`, `OwnerAttachmentSync`); cartas da cidade em `TownSavedData` (`town_letters`, retrocompatível). `NewDayEvent` avança dias e expira por `expiry_days` escalado ou mudança de estação.
  - Aceite/rejeição autoritativos (`LetterActionPayload` C→S) validam registro, rejeitabilidade e presença efetiva, removem a carta e disparam `LetterAcceptListener`/`LetterRejectListener` (prontos para Fatia 52).
- **Cliente (`MailboxClientState`, `MailboxBlockEntityRenderer`, `LetterScreen`):**
  - `MailboxBlockEntityRenderer` exibe `mail.png` flutuante (billboard) somente quando o jogador local possui cartas pessoais ou da cidade mais próxima (`SyncTownMailboxPayload` atualizado no login/respawn/dimensão, em mutações da cidade e a cada `20` ticks quando muda).
  - `LetterScreen` renderiza sobre `letter.png` (`176×200`) com botões Aceitar (`u=0`) e Rejeitar (`u=20`, apenas se `rejectable`).
- **Loja, 21ª nota e comando:** `carpenter.json` vende `mailbox` (`0G` + `4× #minecraft:logs`, nota `harvestfestival:mailbox`); `notes/mailbox.json` (`township`, `order: 25`, não secreta); `/hf letter [player] send <id> | list | clear` (`LEVEL_GAMEMASTERS`, `LetterCommands`).
- **Divergências registradas:** (1) `mailbox1.png`/`mailbox2.png` movidas de `textures/models/` para `textures/block/` para o atlas do MC 26.2; (2) aviso discreto em overlay quando a caixa está vazia em vez de silêncio; (3) `expiry_days` escalado proporcionalmente por `days_per_season` com arredondamento (em vez de divisão inteira truncada `(expiry/30)*DAYS_PER_SEASON`); (4) `text_key` padrão `<ns>.letter.<path>` (sem substituir `_` por `.`); (5) indicador visual usa apenas `mail.png` flutuante com leve oscilação em vez do par `speech`+`mail`; (6) `SyncTownMailboxPayload` sincroniza presença booleana de cartas da cidade mais próxima em vez da lista completa de cartas no cliente; (7) hook desacoplado de aceite pronto para Fatia 52 (sem iniciar festivais ainda).
- **Validação (`.\gradlew.bat build test --rerun`):** **132 suítes / 679 testes executados, 0 falhas, 0 erros, 0 ignorados** (`MailboxAndLettersTest` 6 novos; `OwnerAttachmentSyncTest` +1; `TownSavedDataTest` +1; `NotesKnowledgeTest` 21 notas; `ShopRegistryTest` 34 listagens; `ShopTransactionsTest` 19/20; `CreativeTabsTest` 49 itens; `ArchitectureBoundaryTest` 7/7). `runClient` e validação visual/multiplayer não executados pelo agente. **Aceita pelo responsável em 30/12/2026;** atualização da aparência visual da `mailbox` adiada para a **Fase 4 / polimento**.

---

## Ciclo de vida de festivais por cidade e 8 notas — Fatia 52-A (30/12/2026)

- **`FestivalLifecycleManager` (`harvestfestival.knowledge`):**
  - Registra `LetterService.addAcceptListener(FestivalLifecycleManager::onLetterAccepted)`: ao aceitar uma carta com `festival`, ensina a nota correspondente (`def.note()`) e agenda o festival na cidade (`TownSavedData.scheduleFestival`) com mensagem `harvestfestival.festival.scheduled`.
  - Registra `NewDayEvent` com **`EventPriority.LOW`** (após `LetterService.onNewDay` em `NORMAL`) para que a carta `new_years` entregue em Winter 30 (`season: spring`) não seja imediatamente expirada na mesma virada.
  - Em cada cidade: avança `TownFestivalData`, realiza swap de overlay por cidade via `BuildingFestivalGrounds.swapTownFestivalOverlay` (quando sem override global), anuncia o início do festival e entrega a carta-convite da véspera apenas se `festivals` + `requires_building` estiverem construídos e `playable == true` (sincronizando presença via `LetterService.syncTownMailboxForLevel`, tornado `public static`).
- **8 novas notas de festivais (`data/harvestfestival/notes/festival_*.json`, categoria `township`, não secretas, `order: 20..27`):** `festival_new_years`, `festival_cooking`, `festival_chicken`, `festival_cow`, `festival_harvest`, `festival_sheep`, `festival_starry_night` e `festival_new_years_eve` — elevando o total para **29 notas** ativas (`NotesKnowledgeTest` atualizado).
- **Validação (`.\gradlew.bat build test --rerun`):** **135 suítes / 695 testes executados, 0 falhas, 0 erros, 0 ignorados** (`FestivalLifecycleAndSocialTest` 6 novos, `NotesKnowledgeTest` 29 notas). `runClient` e teste manual não executados pelo agente.
