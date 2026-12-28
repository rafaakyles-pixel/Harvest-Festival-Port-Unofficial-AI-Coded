# Mineração (`harvestfestival.mining`) — contrato vigente

Sistema de mineração restaurado no núcleo por decisão do responsável em **27/12/2026**, substituindo o plano anterior `harvestfestival.minerals` (minérios no Overworld). A dimensão de mineração modernizada, os animais sombrios (`EntityDark*`), lojas/missões e serviços do Ferreiro/Padre entram em fatias subsequentes (`49-B`, `49-C`, `49-D`, `50`).

## Fatia 49-A — Base, Nós, Catálogo e Notas (28/12/2026)

### Referência 1.12.2 consultada (leitura estática)
- `reference/original-1.12.2/src/main/java/joshie/harvest/mining/HFMining.java` (registros de blocos/itens, indestrutibilidade de `DIRT`, `DIRT_DECORATIVE` `0.5F`, blacklist e preços vanilla `diamond=100`, `emerald=80`)
- `mining/item/ItemMaterial.java` (`16–20`: valores de venda; `50–51`: nome verde de `MYTHIC`)
- `mining/block/BlockOre.java` (`36`: `COPPER_AABB`; `39–40`: 12 variantes `Ore`; `59–67`: dureza relativa apenas por `ItemHammer`; `86–107`: níveis `1..4`; `109–122`: rolls de drop; `174`: `pink_diamond` `1/512`; `202–207`: cesta + `obtained`)
- `mining/block/BlockStone.java` (`42–50`: 8 variantes; `75–100`: `REAL`/`LADDER_HOLE` indestrutíveis vs `DECORATIVE_*` `4.0F`/`14.0F`; `113–122`: sussurro em `LADDER_HOLE`; `150–155`: tooltip cosmético)
- `mining/block/BlockDirt.java` (`36–49`, `105–151`: lógica `cornerStyle` para `ne`/`nw`/`se`/`sw` + tooltip cosmético)
- `core/base/block/BlockHFSmashable.java` (`46`: colisão elevada para animais)
- `npcs/gift/init/HFGiftsMining.java` (categorias `junk`, `mineral`, `gem`, `money`), `core/HFTab.java` (`36–41`: ícone `adamantite`), `knowledge/HFNotes.java` (`48–50`, `86–89`), `knowledge/gui/stats/CollectionHelper.java`, `lang/en_US.lang` / `pt_BR.lang`

### Pacote e fronteiras (DAG)
- `harvestfestival.mining` (zero mixins, zero ciclos no DAG; depende apenas de `core`).
- `ArchitectureBoundaryTest` atualizado: `harvestfestival.minerals` substituído por `harvestfestival.mining` (+ `.client`, `.command` reservados).
- Hooks desacoplados em `MiningContent` (`ObtainedListener` e `MiningNoteListener`), ligados na raiz `HarvestFestival` a `PlayerTracking.markObtained` e `PlayerTracking.learnNote(player, MiningContent.MINING_NOTE_ID)`.
- Contratos mínimos em `core`: `HfTags.{ORES, MATERIALS, UPGRADE_COPPER..UPGRADE_MYTHIC}` e `SmashableContract.Smashable.onSmashedDrops` (default), encaminhado por `SmashingArea.Target.dropSmashed` (default) em `tools`.

### Conteúdo registrado (41 entradas na 5ª aba criativa `harvestfestival:mining`)
- **19 materiais exclusivos HF (`MiningMaterialItem`):** `junk_ore` (`1G`), `silver` (`20G`), `mystril` (`40G`), `mythic_stone` (`20000G`, nome **verde** `ChatFormatting.GREEN`), `adamantite` (`50G`), `agate` (`62G`), `alexandrite` (`10000G`), `fluorite` (`20G`), `moon_stone` (`25G`), `orichalc` (`50G`), `peridot` (`35G`), `pink_diamond` (`10000G`), `ruby` (`70G`), `sand_rose` (`30G`), `topaz` (`65G`), `jade` (`75G`), `coin_copper` (`10G`), `coin_silver` (`100G`), `coin_gold` (`1000G`).
- **Reaproveitamento vanilla (sem duplicar itens):** `copper` → `minecraft:copper_ingot` (`15G`), `gold` → `minecraft:gold_ingot` (`25G`), `amethyst` → `minecraft:amethyst_shard` (`60G`), `diamond` (`100G`), `emerald` (`80G`).
- **12 nós de minério (`OreBlock` / `OreRockBlock` / `OreNodeType`):** `ore_rock` (nível `1`), `ore_copper` (`1`), `ore_silver` (`2`), `ore_gold` (`3`), `ore_mystril` (`4`), `ore_gem` (`1`), `ore_emerald` (`4`), `ore_diamond` (`4`), `ore_ruby` (`3`), `ore_amethyst` (`1`), `ore_topaz` (`2`), `ore_jade` (`3`).
  - **Hitboxes escalonadas (Opção B, decisão de 28/12/2026):** `VoxelShape` pré-computada de 2–3 degraus (`Shapes.or(...).optimize()`) alinhada à silhueta 3D de cada nó (`silver`/`mystril` `8.5 px`, `gem`/`ruby` `9.5 px`, `emerald`/`gold` `10.5 px`, `copper` `12.5 px`, `jade` `13.5 px`, `diamond` `14.5 px`, `amethyst`/`topaz` `16.0 px`). `OreRockBlock` adiciona `IntegerProperty("variant", 0, 4)` determinística por posição (`variant=0→rock0/5 15px`, `1→rock1 11px`, `2→rock2/6 9px`, `3→rock3/7 9px`, `4→rock4 6px`). Colisão igual à shape (permitindo *step-up* natural em pedras `≤ 9.5 px`), preservando `ANIMAL_COLLISION_SHAPE` para `Animal`. As 6 rochas de campo em `FieldResources` (`stone_*`/`boulder_*`) seguem o mesmo padrão (`2.0/3.0/4.5/4.0/6.0/9.5 px`).
  - `requiredSmashTier = toolLevel - 1` (`0=BASIC .. 3=GOLD`, alinhado a `ItemTool.getHarvestLevel`).
  - Quebráveis **somente** por Martelo HF utilizável com tier >= mínimo (`destroyProgressFor`: `((tier + 2) - toolLevel) * 0.025F`; mão/picareta vanilla/machado/martelo quebrado = `0.0F`).
  - `ore_diamond` sorteia `pink_diamond` em `1/512` (`OreBlock.PINK_DIAMOND_CHANCE`).
  - **Ordem crítica em `OreBlock.deliverDrops`:** notifica `obtained` **antes** de `BasketContract.tryAutoStore`, garantindo desbloqueio no Livro de Estatísticas mesmo quando a Cesta absorve 100% do drop, e dispara o aprendizado da nota `harvestfestival:mining`.
  - Fallback simples na 49-A: `ore_rock` → `1× junk_ore`; `ore_gem` → 1 gema uniforme entre `[agate, amethyst_shard, fluorite, peridot, ruby, topaz, moon_stone, sand_rose, jade]` (substituídos pelas loot tables por andar na `49-B`).
- **8 blocos de parede (`MineStoneBlock`):** `mine_stone` (indestrutível, 6 variantes ponderadas `30:1:1:1:1:1`), 6 `mine_stone_decorative_{blank,purple,silver,green,blue,red}` (`strength 4.0F / 14.0F`, `CosmeticBlockItem`, loot próprio) e `mine_ladder_hole` (indestrutível, sussurro itálico ao clicar direito sem item).
- **2 blocos de piso (`MineDirtBlock`):** `mine_dirt` (indestrutível) e `mine_dirt_decorative` (`0.5F`, `CosmeticBlockItem`, loot próprio), usando `multipart` com 4 propriedades `ne`/`nw`/`se`/`sw` (`blank`, `inner`, `vertical`, `horizontal`, `outer`), recalculando cantos ortogonais em `updateShape` e diagonais em `onPlace`/`affectNeighborsAfterRemoval`.

### Tags, preços, coleção e notas
- **24 preços JSON** (`data/harvestfestival/shipping_prices/items/{harvestfestival,minecraft}/*.json`): 19 materiais HF + 5 vanilla.
- **Tags de item:** `#c:ingots/silver`, 12 `#c:gems/*` + `#c:gems`, `#harvestfestival:ores`, `#harvestfestival:materials` (24 itens), `#harvestfestival:upgrade_materials/{copper,silver,gold,mystril,mythic}` e atualização de `gifts/{junk,mineral,gem,money,blacklist}` (todos os 22 blocos na blacklist).
- **Tags de bloco:** `smashable/hammer` (+12 nós), `weed_soils` (+2 pisos), `mineable/pickaxe` e `needs_iron_tool` (+6 paredes decorativas), `mineable/shovel` (+piso decorativo), `minecraft:wither_immune` e `minecraft:dragon_immune` (12 nós + `mine_stone` + `mine_ladder_hole` + `mine_dirt`).
- **Coleção `data/harvestfestival/stats_collections/mining.json`:** `id: harvestfestival:mining`, ícone `harvestfestival:adamantite`, `item_tags: ["#harvestfestival:materials"]`; `shipping.json` atualizado com `exclude_tags: ["#harvestfestival:materials"]`.
- **3 notas em `data/harvestfestival/notes/`:** `hammer`, `axe` e `mining` (`category: activities`, não secretas, textos `en_us`/`pt_br` fiéis à dimensão de mina). Gatilhos práticos: `HammerItem.mineBlock`/`SmashingArea.performJumpSmash` (`hammer`), `AxeItem.mineBlock`/`TreeTasks`/`SmashingArea.performJumpSmash` (`axe`), e `OreBlock.deliverDrops` (`mining`).

### Divergências intencionais registradas
- Achatamento em IDs próprios (19 itens + 12 nós + 8 pedras + 2 pisos) em vez de metadados numéricos do 1.12.2.
- Reaproveitamento direto de itens vanilla (`copper_ingot`, `gold_ingot`, `amethyst_shard`, `diamond`, `emerald`) no lugar de duplicar minérios/gemas HF.
- `MineDirtBlock` implementado com `multipart` nativo 26.2 + refresh diagonal em vez de `BakedDirt` com overlays aleatórios (`overlays/*.png` não copiados).
- `jade` incluído em `gifts/gem` (no original `HFGiftsMining` omitia `JADE` por descuido, embora seja gema de `BlockOre` e `ItemMaterial`).
- Paredes decorativas exibem sufixo de cor (`(Roxa)`, `(Prata)`, etc.) para diferenciação no inventário/aba criativa.
- `ore_rock` e `ore_gem` usam fallback simples até as loot tables por andar entrarem na `49-B`.
- Hitboxes escalonadas de 2–3 caixas (`OreNodeType`, `OreRockBlock` com `variant=0..4` e 6 rochas em `FieldResources`) no lugar da `COPPER_AABB` fixa única (`0.1..0.9 × 0..0.8`) e das caixas retas originais.
- Notas `mining`, `hammer` e `axe` possuem gatilhos práticos além das futuras lojas/missões (`49-D`).

### Assets MIT, APIs 26.2 e validação
- **60 texturas PNG `16×16` MIT** copiadas byte-a-byte (19 itens + 41 blocos), validadas por `ImageIO` e SHA-256 em `MiningBaseTest`. Zero arquivos órfãos em `src/main/resources/`.
- **APIs 26.2 verificadas:** `BlockBehaviour.Properties.{strength,noLootTable,isValidSpawn,pushReaction}`, `Block.{canHarvestBlock,canEntityDestroy,playerDestroy,onPlace,affectNeighborsAfterRemoval,updateShape}`, `Item.Properties.useBlockDescriptionPrefix`, `multipart` blockstate, `minecraft:item/generated` + `items/*.json`.
- **Limitação:** `runClient` e validação visual/em jogo não executados pelo agente; pendente roteiro manual.
- **Validação automatizada (`.\gradlew.bat build test --rerun`):** `5` testes novos em `MiningBaseTest` + atualizações em `ArchitectureBoundaryTest` (`7`), `CreativeTabsTest` (`2`), `StatsBookTest` (`6`) e `NotesKnowledgeTest` (`6`); total aguardado e verificado no fim da suíte: **125 suítes / 638 testes, 0 falhas, 0 erros, 0 ignorados**.

## Fatia 49-B1 — Dimensão da Mina, Portais, Escadas, Corda de Escape e `/hf mine` (28/12/2026)

### Referência 1.12.2 consultada (leitura estática)
- `mining/HFMining.java` (`147–207`: pesos sazonais de nós/ervas), `mining/MiningHelper.java`, `mining/MiningRegistry.java`
- `mining/gen/{MiningProvider,MiningChunk,MineManager}.java`
- `mining/block/{BlockPortal,BlockLadder,BlockStone}.java` (`BlockStone:105–124`: abrir `LADDER_HOLE` com escada da mina)
- `mining/item/ItemMiningTool.java` (`ESCAPE_ROPE`), `mining/command/HFCommandMine.java`
- `town/tracker/TownTrackerServer.java` (`65–189`: `mineId` em `0..31999` e retorno via `mine.front`), `core/helpers/EntityHelper.java`
- Recursos: `buildings/mining_hill.json`, `blockstates/{portal,ladder}.json`, `models/block/{portal,ladder}.json`, `textures/blocks/mine/portal_*.png`, `textures/models/ladder.png`, `textures/items/escape_rope.png`, `lang/{en_US,pt_BR}.lang`

### Fronteiras (DAG) e persistência
- `ArchitectureBoundaryTest` e `docs/DEPENDENCIES.md` atualizados: `mining → {"core", "calendar", "tools", "town"}` (zero mixins, zero ciclos; sem acoplar `mining` a `player`, `npcs`, `gathering`, `buildings` ou `crops`).
- Pacote `harvestfestival.mining.command` ativado com `MineCommands` (`/hf mine [player] <mineId>`, `0..31999`, OP nível 2) e `harvestfestival.mining.client` ativado com `MiningClient`, `MinePortalPipelines`, `MinePortalRenderState` e `MinePortalRenderer`.
- Hooks em `MiningContent`: `setNpcEntityCheck` (ligado a `HfNpcEntity` na raiz) e `setMineEntryHook` (reservado para o acampamento do Brandon na `49-D`).
- `MineSavedData` (`SavedDataType("harvestfestival:mine")`, thread-safe) persiste `portals` (`(mineId, floor) -> BlockPos`) e `generated_miners`, com cache por `ServerLevel` limpo em `LevelEvent.Unload` e `ServerStoppedEvent`.
- `TownSavedData` ganhou campo opcional retrocompatível `mine_ids` (`0..31999`), mapeando `townId ↔ mineId` (detalhes em [Cidades](town.md)).

### Dimensão, geração e tabela data-driven
- Dimensão `harvestfestival:mine` em JSON (`data/harvestfestival/{dimension_type,worldgen/biome,dimension}/mine.json`): `min_y: 0`, `height: 256`, `logical_height: 256`, `has_skylight: false`, `has_ceiling: true`, `has_fixed_time: true`, `skybox: "none"`, `ambient_light: 0.06` (`#141418`, escura sem ficar breu absoluto), sem cama (explode), `respawn_anchor_works: false` e `spawners`/`features` vazios.
- `MineMath`: `FLOOR_HEIGHT = 6`, `MAX_FLOORS = 42`, `CHUNK_BOUNDARY = 10`, patamares `0/43/85/127`, 29 `HOLE_FLOORS` fixos + `1/4` acima de `127`, `getOreChance` por estação e múltiplos `17/13/11/7` (`-5/-3/-2/-1`), retorno e yaw para as 4 rotações.
- `MineOreRegistry` (`SimplePreparableReloadListener`, `data/harvestfestival/mining/ores/{standard,winter}.json`): pesos exatos de `HFMining.java:147–207`, incluindo `harvestfestival:weed` (`40.0`) em Spring/Summer/Autumn resolvido pelo registro de blocos e `OreRockBlock.stateForVariant(variantForPos(pos))` determinístico.
- `MineLayoutGenerator` (puro/thread-safe, `Random` local) + `MineChunkGenerator` (cache por instância `ConcurrentHashMap`, limpo em `ServerStoppedEvent`): colunas `10×10` chunks × `42` andares, posição do portal `1×2` pré-calculada no `FloorLayout` (`portalX/portalZ/portalAxisX`), commit direto por `LevelChunkSection` + `chunk.setBlockEntity(new MinePortalBlockEntity(...))` (exigido no `ProtoChunk`), conexões `MineDirtBlock` em pós-passada e teto fechado `251..255`. `MineTeleporter.preloadChunks` pré-carrega apenas até **5 chunks** (chunk do portal + 4 vizinhos cardeais), `findSafeMineSpawn` usa fallback `distance = 1` e transições exibem `Andar %s` (`harvestfestival.mine.format`) na action bar.
- **2 bugs do original corrigidos:** `MiningChunk.java:244` (`x - 1 >= 16` → `x - 1 >= 0` em `isZLineAir`) e `MineManager.java:172` (salvar `toCheck`, não `ret` nulo, em `MineTeleporter.resolveMinePortalCenter`).

### Portais, escadas, `escape_rope` e `mining_hill.json`
- **Portal `1×2` estilo Portal do End (decisão aprovada em 28/12/2026):** `MinePortalBlock` (`harvestfestival:mine_portal`, `implements EntityBlock, Portal`) + `MinePortalBlockEntity`: indestrutível, **6 estados** (`kind = overworld | exit | internal` × `axis = x | z`), colisão **`Shapes.empty()`** (atravessável caminhando), shape recuada `2 px`, `RenderShape.INVISIBLE`, luz `15` somente em `EXIT`, cooldown (`100` interno, `150` living, `20` outros), ignora `ItemEntity` e NPCs (`HfNpcEntity`). Separa `canEntityUsePortal` (checa cooldown em `entityInside`) de `isEligiblePortalEntity` (usado em `getPortalDestination`, pois `Entity.handlePortal()` no MC 26.2 chama `setPortalCooldown()` imediatamente antes).
- **Renderização e shader próprio (`harvestfestival.mining.client`):** `MinePortalPipelines` reutiliza `RenderPipelines.END_PORTAL_SNIPPET` + `end_sky.png`/`end_portal.png` com fragment shader `assets/harvestfestival/shaders/core/rendertype_mine_portal.fsh` em 3 modos (`MINE_PORTAL_MODE = 0` Overworld ultra-escuro carvão/abismo, `1` interno abissal escuro, `2` saída branco brilhante evocando luz da superfície).
- `data/harvestfestival/buildings/mining_hill.json` (`1048` blocos): `[1, 0..1, 10]` como `harvestfestival:mine_portal` (`kind=overworld, axis=z`), laterais `[1, 0..1, 9/11]` e fundo `[0, 0..1, 10]` em `minecraft:stone` comum (editáveis pelo jogador). As 18 texturas `portal_*.png` e 19 modelos legados `3×2` foram removidos (zero arquivos órfãos).
- `MineLadderBlock`: `mine_ladder` (indestrutível, oculta) e `mine_ladder_decorative` (`1.0F`, visível no criativo como `Escada da Mina` / `Mine Ladder`, `#minecraft:climbable`, `#minecraft:mineable/axe`). Não estende `LadderBlock` vanilla para não soltar na mina sem parede.
- `MineStoneBlock` (`mine_ladder_hole`): clique direito com escada da mina consome `1` (exceto criativo) e substitui por `mine_ladder` copiando o `facing` da escada abaixo; sem escada mantém o sussurro itálico.
- `EscapeRopeItem` (`harvestfestival:escape_rope`): dentro da mina teleporta de volta ao Overworld e consome `1` (exceto criativo); fora retorna `PASS`.
- Aba criativa `mining`: **43 entradas** (`+mine_ladder_decorative`, `+escape_rope`; `mine_portal` e `mine_ladder` ocultos).
- Tags: `data/minecraft/tags/block/climbable.json`, `mineable/axe.json`, `wither_immune.json`, `dragon_immune.json` e `gifts/blacklist.json`.
- **62 texturas PNG `16×16` MIT** no total da mina (`60` da 49-A + `ladder.png` e `escape_rope.png` da 49-B1), validadas por `ImageIO` e SHA-256.

### Divergências intencionais registradas (49-B1)
- Dimensão, bioma e tabela de nós/ervas declarados em JSON data-driven (`dimension_type`, `worldgen/biome`, `dimension`, `mining/ores/*.json`) em vez de registro Java/hardcoded do 1.12.2.
- **Portal `1×2` estilo Portal do End (decisão do responsável em 28/12/2026):** substitui o portal `3×2` de 36 variantes por vão vertical `1×2` atravessável (`Shapes.empty()`) com moldura de pedra editável, shader próprio em 3 modos (Overworld ultra-escuro, interno abissal, saída branco brilhante luz `15`) e remoção das 18 texturas/19 modelos legados.
- `MinePortalBlock` implementa a interface moderna `EntityBlock, Portal` + `TeleportTransition` em vez de `HFTeleporter` / reflexão em `invulnerableDimensionChange`.
- `MineLayoutGenerator` é puro/thread-safe com cache por instância limpo em `ServerStoppedEvent`, sem campos `static` globais vazando entre mundos.
- Correção dos 2 bugs conhecidos do original (`isZLineAir: x - 1 >= 0` e `scanForPortalCenter` salvando `toCheck`).
- `MineLadderBlock` é `Block` independente (não `LadderBlock` vanilla) para permitir escadas soltas geradas pela mina sem exigir bloco de suporte atrás.
- `MineOreRegistry` resolve `harvestfestival:weed` via `BuiltInRegistries.BLOCK` sem acoplar `mining` a `crops` ou `gathering`.
- Retorno ao Overworld inclui fallback seguro (`origin + offset` se âncora `mine.front` ausente, `town.center()` se sem `mining_hill`, spawn do Overworld se sem cidade) e elevação vertical se obstruído.

### APIs MC 26.2 / NeoForge 26.2.0.93 verificadas e validação
- `DimensionType`, `LevelStem`, `FixedBiomeSource`, `ChunkGenerator` (`applyBiomeDecoration`, `buildSurface`, `fillFromNoise`, `NoiseColumn`), `Portal` / `TeleportTransition`, `Entity.setAsInsidePortal` / `isOnPortalCooldown` / `setPortalCooldown` / `teleport`, `Block.useItemOn` / `entityInside` / `getEntityInsideCollisionShape` / `isLadder`, `WorldGenRegion.getLevel()`, `LevelEvent.{Load,Unload}`.
- **Limitação:** `runClient` e validação visual/em jogo não executados pelo agente; pendente roteiro manual.
- **Validação automatizada (`.\gradlew.bat build test --rerun`):** `+6` novos testes em `MiningDimensionTest` e `+1` em `TownSavedDataTest` + atualizações em `ArchitectureBoundaryTest`, `CreativeTabsTest` e `BuildingRegistryAndTemplateTest`; total: **126 suítes / 645 testes, 0 falhas, 0 erros, 0 ignorados**.

## Fatia 49-B2 — Regeneração Diária, Loot por Andar (`gems`/`junk`), Elevador Manual e Nota `elevator` (28/12/2026)

### Referência 1.12.2 consultada (leitura estática)
- `mining/gen/MiningDaily.java` (`1–90`), `mining/MiningHelper.java` (`64–70`, `167–184`, `248–253`)
- `mining/block/BlockOre.java` (`124–207`) e `mining/loot/{FloorCondition,From,Between,Between100,EndsIn,Exact,MultipleOf,Obtained,Seasonal}.java`
- `mining/block/BlockElevator.java`, `mining/tile/TileElevator.java`, `mining/item/ItemBlockElevator.java`, `mining/item/ItemMiningTool.java` (`38–186`), `mining/TeleportPlayer.java`
- `knowledge/HFNotes.java` (`60`, `98`)
- Recursos: `loot_tables/gameplay/mining/{gems,junk}.json`, `blockstates/elevator.json`, `models/block/elevator.json`, `textures/items/elevator_cable.png` (`16×16`), `textures/models/{elevator,elevator_internal}.png` (`32×32`), `lang/en_US.lang` (`707–723`, `2502–2503`)

### Fronteiras (DAG) e hooks desacoplados
- Mantido `mining → {"core", "calendar", "tools", "town"}` sem mixins e sem novas arestas no DAG.
- Novos hooks em `MiningContent` (ligados em `HarvestFestival`): `ObtainedCheck` (`PlayerTracking::hasObtained` para condição `obtained`) e `ElevatorNoteListener` (`PlayerTracking.learnNote(..., ELEVATOR_NOTE_ID)`).
- `SmashableContract.Smashable` (`core`) ganhou overload default contextual `smashDrops(ServerLevel, ServerPlayer, BlockPos, BlockState, int, RandomSource)`; `SmashingArea.Target` (`tools`) ganhou `computeSmashDrops` default e passou a acionar `dropSmashed` mesmo com lista vazia (para emitir partículas quando `set_count 0..1` rolar `0`).

### Regeneração diária (`MiningDaily`)
- `MineSavedData` estendido de forma retrocompatível com `chunk_regen_days` (`ChunkRegenEntry(chunk_key, last_day)`), preenchido na geração em `MineChunkGenerator.buildSurface` para evitar limpeza redundante no primeiro load.
- Sem force-load: `NewDayEvent` regenera chunks carregados da mina; `ChunkEvent.Load` apenas enfileira para processamento em `ServerTickEvent.Post` quando o chunk estiver `FULL`, regenerando somente se `lastDay < currentDay` (idempotente no mesmo dia).
- Remove todos os `OreBlock` (todas as 5 variantes de `OreRockBlock` + 11 demais nós) e `harvestfestival:weed` em `y = loopY + 1` (`0..246`, passo `6`), preservando portais, escadas, elevadores, tochas e blocos do jogador; repopula somente `air` sobre `mine_dirt` via `MineMath.getOreChance` + `MineOreRegistry` (variante determinística de `OreRockBlock`).

### 8 condições de loot e tabelas `gems.json` / `junk.json`
- Registrados diretamente como `MapCodec<? extends LootItemCondition>` em `Registries.LOOT_CONDITION_TYPE` (`MineLootConditions`): `from`, `between`, `between100`, `ends`, `exact` (aceita int único, array em `value` ou array em `values`), `multiple` (`of` + `reverse` opcional), `obtained` (retorna `false` com segurança para item não registrado) e `season`.
- `data/harvestfestival/loot_table/gameplay/mining/gems.json` (`type: minecraft:command`, `rolls: 5`, 13 entradas com `set_count 0..1`, reaproveitando `minecraft:amethyst_shard`, `minecraft:diamond`, `minecraft:emerald`) e `junk.json` (`rolls: 3`, 13 entradas incluindo as 7 faixas de `mythic_stone` condicionadas às 5 ferramentas `*_blessed` — sem `fishing_rod_blessed`, descartada do núcleo).
- **Nota de escopo (`50-A`):** as 6 entradas `*_cursed` de `junk.json` ficam omitidas em `49-B2` (porque `LootItem` no MC 26.2 falha ao carregar itens não registrados) e serão reativadas quando as ferramentas `cursed`/`blessed`/`mythic` entrarem na `50-A`.
- `OreBlock` removeu o fallback da 49-A: `ore_rock` → `junk.json` e `ore_gem` → `gems.json` com contexto real (`ORIGIN`, `THIS_ENTITY`, `luck`) tanto em `playerDestroy` quanto no *jump-smash* (`SmashingArea`), preservando `obtained` antes da Cesta e notas `mining` (inclusive em rolagem `0`).

### Elevador manual (`mine_elevator`, `elevator_cable`) e nota `elevator`
- **Apenas manual** (decisão de 27/12/2026; sem checkpoints automáticos).
- `MineElevatorBlock` (`harvestfestival:mine_elevator`): 2 blocos de altura (`part=bottom/top`, `facing=north/east/south/west`), indestrutível, imune a Wither/Dragon, colisão `Shapes.empty()`, modelo `elevator.json` com 2 texturas MIT `32×32` (`elevator.png`, `elevator_internal.png`) e modelo vazio próprio `elevator_top.json` com partícula do elevador (sem referência legada a `fridge_top`).
- `MineElevatorBlockItem` (`stacksTo(1)`, tooltip AQUA): só coloca em `harvestfestival:mine`, em face horizontal de `mine_stone` com `mine_stone` acima e `mine_dirt` em algum vizinho horizontal abaixo; instala `bottom`, `top`, `minecraft:dark_oak_log` em `pos.above(2)` e `minecraft:oak_wall_sign` em `pos.above(2).relative(facing)` com `"Elevador para"` / `"LUGAR NENHUM"`.
- `ElevatorCableItem` (textura MIT `16×16`, tooltip AQUA): agachar + clique direito limpa seleção; valida `!= self`, mesmo `mineId`, `floor1 != floor2`, custo `Σ (1 + f / 42)` para `f ∈ [min..max-1]`, consome cabos (exceto criativo), vincula bidirecionalmente (`MineElevatorBlockEntity.linkBidirectionally`, carregando chunks pontualmente e desvinculando eventual par anterior + resetando placas). Quebrar qualquer metade remove a outra e desvincula o gêmeo via `preRemoveSideEffects`.
- `MineElevatorManager`: contagem regressiva no servidor (`clamp(5 * |floor1 - floor2|, 60, 600)` ticks, avisos a cada `20` ticks, cancela ao sair, limpa em logout/troca de dimensão/`ServerStoppedEvent`), teleporte para `twin.relative(targetFacing)` com yaw `targetFacing.toYRot()` + `elevator.done` + `Andar %s`.
- Nota `data/harvestfestival/notes/elevator.json` (`category: activities`, ícone `harvestfestival:mine_elevator`, não secreta, `en_us`/`pt_br`), disparada ao posicionar ou vincular elevador (gatilho comercial entra na `49-D`).
- Aba criativa `mining`: **45 entradas** (`+mine_elevator`, `+elevator_cable`). Tags: `wither_immune`, `dragon_immune` e `gifts/blacklist`. Total de texturas MIT da mina: **65 PNGs** (`62` anteriores + `3` novas validadas por `ImageIO` e SHA-256).

### Divergências intencionais registradas (49-B2)
- `MineLootConditions` registra `MapCodec<? extends LootItemCondition>` diretamente em `Registries.LOOT_CONDITION_TYPE` (MC 26.2 não possui `LootItemConditionType`).
- `ExactFloorCondition` aceita tanto `"value": int`, `"value": [int...]` quanto `"values": [int...]`.
- As 6 entradas `*_cursed` de `junk.json` foram omitidas temporariamente até a `50-A`; `mythic_stone` exige as 5 ferramentas `*_blessed` (sem `fishing_rod_blessed`, pois pesca foi descartada).
- `elevator_top.json` é modelo vazio próprio com partícula `harvestfestival:block/elevator` (substituindo `harvestfestival:fridge_top` do original).
- `MiningDaily` adia o processamento de `ChunkEvent.Load` para `ServerTickEvent.Post` quando o chunk está `FULL`, evitando escrita insegura durante leitura de disco.
- `MineElevatorManager` gerencia seleção e contagem em mapas centrais limpos por logout/troca de dimensão/`ServerStoppedEvent`, sem listeners por jogador no event bus.

### APIs MC 26.2 / NeoForge 26.2.0.93 verificadas e validação
- `Registries.LOOT_CONDITION_TYPE` (`MapCodec<? extends LootItemCondition>`), `LootParams`/`LootContextParamSets.COMMAND`, `ReloadableServerRegistries.Holder.getLootTable`, `ChunkPos.pack(int, int)`, `SignBlockEntity.updateText(UnaryOperator<SignText>, boolean)`, `BlockEntity.preRemoveSideEffects`, `ServerPlayer.teleportTo(..., Set<Relative>, float, float, boolean)`.
- **Limitação:** `runClient` e validação visual/em jogo não executados pelo agente; pendente roteiro manual.
- **Validação automatizada (`.\gradlew.bat build test --rerun`):** `+5` novos testes em `MiningLoopAndElevatorTest` + atualizações em `CropTestSupport`, `CreativeTabsTest`, `NotesKnowledgeTest` e `MiningBaseTest`; total: **127 suítes / 650 testes, 0 falhas, 0 erros, 0 ignorados**.

## Checklist do que fica para as próximas fatias
- **Fatia `49-C` (Criaturas Sombrias):** `EntityDarkCow`, `EntityDarkSheep`, `EntityDarkChicken`, `EntityDarkChick`, spawners/drops sombrios e integração de spawn por andar.
- **Fatia `49-D` (Integração de Vila e Comércio):** `miner.json` (loja do Brandon), acampamento inicial do Brandon (via `MiningContent.setMineEntryHook`, `chests/miner.json`, placa), `iron_sprinkler`, `requires_obtained`, missões `meet_brandon`/`sell_ores` e gatilhos comerciais das notas `mining`/`hammer`/`axe`/`elevator`.
- **Fatia `50-A/B` (Tiers Finais e Serviços):** Ferreiro (upgrade/reparo), Padre (bênção), tiers `cursed`/`blessed`/`mythic` (reativando as 6 entradas `*_cursed` em `junk.json`) e notas/renders correspondentes.
