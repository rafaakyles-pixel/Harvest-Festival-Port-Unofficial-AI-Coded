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
- **12 nós de minério (`OreBlock` / `OreNodeType`):** `ore_rock` (nível `1`), `ore_copper` (`1`), `ore_silver` (`2`), `ore_gold` (`3`), `ore_mystril` (`4`), `ore_gem` (`1`), `ore_emerald` (`4`), `ore_diamond` (`4`), `ore_ruby` (`3`), `ore_amethyst` (`1`), `ore_topaz` (`2`), `ore_jade` (`3`).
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
- Notas `mining`, `hammer` e `axe` possuem gatilhos práticos além das futuras lojas/missões (`49-D`).

### Assets MIT, APIs 26.2 e validação
- **60 texturas PNG `16×16` MIT** copiadas byte-a-byte (19 itens + 41 blocos), validadas por `ImageIO` e SHA-256 em `MiningBaseTest`. Zero arquivos órfãos em `src/main/resources/`.
- **APIs 26.2 verificadas:** `BlockBehaviour.Properties.{strength,noLootTable,isValidSpawn,pushReaction}`, `Block.{canHarvestBlock,canEntityDestroy,playerDestroy,onPlace,affectNeighborsAfterRemoval,updateShape}`, `Item.Properties.useBlockDescriptionPrefix`, `multipart` blockstate, `minecraft:item/generated` + `items/*.json`.
- **Limitação:** `runClient` e validação visual/em jogo não executados pelo agente; pendente roteiro manual.
- **Validação automatizada (`.\gradlew.bat build test --rerun`):** `5` testes novos em `MiningBaseTest` + atualizações em `ArchitectureBoundaryTest` (`7`), `CreativeTabsTest` (`2`), `StatsBookTest` (`6`) e `NotesKnowledgeTest` (`6`); total aguardado e verificado no fim da suíte: **125 suítes / 638 testes, 0 falhas, 0 erros, 0 ignorados**.

## Checklist do que fica para as próximas fatias
- **Fatia `49-B` (Dimensão e Progressão):** dimensão `harvestfestival:mine`, `ChunkGenerator`/andares/bioma, `BlockPortal`, `BlockLadder`, `BlockElevator` (somente manual com `ELEVATOR_CABLE` após `adamantite`), `ItemMiningTool` (`ESCAPE_ROPE`/`ELEVATOR_CABLE`), `MiningDaily`, loot tables `gems.json`/`junk.json` com condições por andar/estação/obtido e comando `/hf mine`.
- **Fatia `49-C` (Criaturas Sombrias):** `EntityDarkCow`, `EntityDarkSheep`, `EntityDarkChicken`, `EntityDarkChick`, spawners/drops sombrios e integração de spawn por andar.
- **Fatia `49-D` (Integração de Vila e Comércio):** `miner.json` (loja do Brandon), `iron_sprinkler`, `requires_obtained`, missões `meet_brandon`/`sell_ores` e gatilhos comerciais das notas `mining`/`hammer`/`axe`/`elevator`.
- **Fatia `50-A/B` (Tiers Finais e Serviços):** Ferreiro (upgrade/reparo), Padre (bênção), tiers `cursed`/`blessed`/`mythic` e notas/renders correspondentes.
