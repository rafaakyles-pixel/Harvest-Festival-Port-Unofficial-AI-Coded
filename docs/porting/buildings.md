# Construções (`buildings`) — templates modernos, validação, fundação, `TownBuildingService` e piloto `carpenter` (Fatia 41-A)

## Estado e recorte implementado

- **Fatia 41-A (abertura do Marco 3 — aprovada em 20/12/2026; aceite global informado pelo responsável, sem atribuir cobertura individual não informada):** base do pacote aprovado `harvestfestival.buildings` (sem `.client`, `.command` ou novos mixins), carregador data-driven `BuildingRegistry`, edifício piloto `carpenter` convertido para Minecraft 26.2, validação pura de terreno (`BuildingPlacementValidator` + `BuildingPlacementError`), geração de fundação automática (`BuildingFoundation`), ponte Nível 2 `TownBuildingService`, item `harvestfestival:blueprint` (`BlueprintItem` com data component `harvestfestival:building_id`), textura original `blueprint.png`, inclusão na blacklist de presentes e comando administrativo `/hf building list|place`.
- **Fora de escopo (fatias futuras):** prévia 3D fantasma e avisos visuais na tela/mundo (`harvestfestival.buildings.client` — **41-B**), `EntityAIBuild` e vinculação automática de âncoras / spawn de NPCs (**42**), compra/venda de blueprints e demolição em lojas (**43**), demais 13 edifícios (`supermarket` na **41-B**; 12 restantes na **44-A/B**) e `BuildingFestival`.

## Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/` e `resources/assets/harvestfestival/` (sem execução do jogo original):

| Fonte | Comportamento comprovado / consequência |
| --- | --- |
| `buildings/HFBuildings.java` | `CARPENTER` usa `offset(3, -1, 8)`, habitantes `CARPENTER` (`yulif`) e `FLOWER_GIRL` (`jade`), `tickTime = 15L`, `BLUEPRINTS` com blacklist de presentes. |
| `buildings/BuildingRegistry.java`, `api/buildings/Building.java` | Registro de templates por ID de edifício, `canHaveMultiple` padrão `false`, requisitos e `offsetY` padrão `-1`. |
| `buildings/BuildingError.java`, `buildings/item/ItemBlueprint.java` | Erros estruturados (`DIMENSION`, `DISTANCE`, `PERMISSION`, `BUILDING`), item de pilha única (`maxStackSize = 1`) e nome formatado `harvestfestival.structures.blueprint`. |
| `buildings/BuildingHelper.java`, `buildings/BuildingStage.java` | Rotações de 90° (`Rotation`), colocação por estágios (`BUILD` antes de `DECORATE`). |
| `buildings/placeable/Placeable.java`, `placeable/blocks/*` | Transformação posicional via `Rotation`, porta de 2 blocos de altura (`PlaceableDouble`), vaso aleatório de 13 plantas (`PlaceableFlowerPot`), placa de 4 linhas (`PlaceableSign`), baú com `lootTable` (`PlaceableChest`). |
| `assets/harvestfestival/buildings/carpenter.json` | 385 entradas originais: 376 blocos/ar (`X=[0..8], Y=[0..8], Z=[0..6]`), 4 âncoras (`carpenter.downstairs`, `carpenter.door`, `carpenter.entrance`, `jade`), 4 `ItemFrame` e 1 `Painting` (`Wasteland`). |
| `town/BuildingLocations.java` | Nomes canônicos das âncoras da carpintaria (`carpenter.door`, `carpenter.entrance`, `carpenter.downstairs`, `jade`). |
| `textures/items/blueprint.png` | Textura original MIT reutilizada em `assets/harvestfestival/textures/item/blueprint.png`. |

## Arquitetura, formato JSON e APIs verificadas (MC 26.2 / NeoForge 26.2.0.93)

- **Pacote e DAG:** `harvestfestival.buildings` respeita `core, calendar, economy, player, town, npcs` (atualmente consome apenas `core` e `town`), sem ciclos e com classes internas `package-private` (`DefaultTownBuildingService`, `TownBuildingServiceHolder`, `ServerLevelTerrainView`).
- **Formatos data-driven (`data/harvestfestival/buildings/*.json`):**
  - `BuildingStage`: enum `StringRepresentable` (`build`, `decorate`).
  - `BuildingTemplate`: `blocks` (`pos`, `state` via `BlockState.CODEC`, `stage`, `sign_lines`, `loot_table`, `random_flower_pot`), `anchors` (`name` normalizado, `pos`, `facing`, `npc` opcional) e `entities` (`kind`: `item_frame`/`painting`, `pos`, `facing`, `item`, `rotation` `0..7`, `painting_variant`). Rejeita lista vazia, posições duplicadas e nomes de âncora duplicados.
  - `BuildingDefinition`: `id`, `name_key`, `tooltip_key`, `offset_x`/`offset_y`/`offset_z`, `default_facing`, `can_have_multiple`, `tick_time`, `inhabitants`, `requirements`, `entrance_anchor` (validado no template), `foundation_block` (padrão `minecraft:cobblestone`), `max_foundation_depth` (`0..128`, padrão `64`) e `template`.
  - `BuildingRegistry`: `SimplePreparableReloadListener` registrado em `AddServerReloadListenersEvent` (`harvestfestival:buildings`), recarregável via `/reload`, com leitura determinística e descarte seguro de JSON inválido/duplicado.
  - `carpenter.json`: 377 blocos únicos (`9×9×7`, incluindo metade superior explícita da porta em `[7, 2, 3]`, `10` colunas de pilar), 4 âncoras e 5 entidades decorativas.
- **Validação e fundação (`BuildingPlacementValidator`, `BuildingFoundation`, `BuildingTerrainView`):**
  - Erros estruturados `BuildingPlacementError`: `UNKNOWN_BUILDING`, `WRONG_DIMENSION`, `OUT_OF_WORLD_BOUNDS`, `UNLOADED_CHUNK`, `TOWN_DISTANCE_CONFLICT`, `BUILDING_IN_PROGRESS`, `OVERLAPS_EXISTING_BUILDING`, `PROTECTED_OBSTRUCTION` (tag `#harvestfestival:building_protected` ou `destroySpeed < 0`), `LATERAL_OBSTRUCTION` (bloco sólido invadindo acima do piso, `y > minY()`) e `UNEVEN_TERRAIN` (pilar sem suporte sólido dentro de `maxFoundationDepth`).
  - Desnível descendente em encosta/montanha é **liberado**: `BuildingFoundation.compute` gera uma **plataforma rasa de 1 bloco** sob as células do piso em balanço e **pilares verticais** apenas nos cantos/contrafortes e apoios intermediários de bordas retas (`L >= 5`), descendo até o primeiro suporte sólido ou bloco protegido (respeitando `maxFoundationDepth = 64` e usando `foundationBlock`). Em terreno plano, gera `0` blocos.
- **Ponte Nível 2 `TownBuildingService`:** interface pública substituível (`get`, `defaultService`, `register`, `reset`) expondo `getDefinition`, `allDefinitions`, `validatePlacement`, `placeInstant`, `getTownBuildings` e `hasBuilding`. `DefaultTownBuildingService.placeInstant` valida, aplica fundação, coloca blocos (`BUILD` → `DECORATE` com `Block.UPDATE_CLIENTS`), aplica texto de placa/loot de baú/vaso aleatório, cria `ItemFrame`/`Painting` e registra `TownBuildingRecord` (`built = true`) em `TownSavedData` (criando cidade se necessário).
- **Item `harvestfestival:blueprint`:** pilha máxima `1`, data component persistido e sincronizado `harvestfestival:building_id` (`Identifier.CODEC` / `Identifier.STREAM_CODEC`), nome/tooltip dinâmicos, destino em `CreativeTabs.TOOLS_AND_BLOCKS` (`35` itens visíveis) e entrada em `data/harvestfestival/tags/item/gifts/blacklist.json`.
- **Comandos (`/hf building`, `LEVEL_GAMEMASTERS`):** `list` e `place <id> [<pos>] [<rotation>]` (rotações `0|90|180|270` e nomes canônicos).
- **APIs verificadas nos fontes/jars 26.2 / NeoForge 26.2.0.93:** `Rotation`, `BlockPos#rotate(Rotation)`, `BlockState.CODEC`, `BlockState#rotate(Rotation)`, `BoundingBox#intersects`, `SignBlockEntity#updateText`, `SignText#setMessage`, `RandomizableContainerBlockEntity#setLootTable`/`setLootTableSeed`, `ItemFrame(Level, BlockPos, Direction)`, `Painting(Level, BlockPos, Direction, Holder<PaintingVariant>)`, `EnumProperty<Direction>`, `IdentifierArgument`, `SimplePreparableReloadListener`.

## Divergências registradas em relação ao original

1. Substituição de `CodeGeneratorBuildings` + metadados numéricos 1.12.2 + reflexão por `BuildingDefinition`/`BuildingTemplate` com `BlockState.CODEC` e `SimplePreparableReloadListener` (`data/harvestfestival/buildings/*.json`), eliminando acoplamento legado e permitindo recarga via `/reload`.
2. Porta de 2 blocos de altura (`oak_door`, única porta) representada por duas entradas explícitas (`lower` e `upper`) no JSON em vez de `PlaceableDouble` com `getStateFromMeta` em pós-colocação.
3. Geração automática de fundação/base em plataforma rasa de 1 bloco + pilares verticais até o próximo bloco sólido (`BuildingFoundation`, padrão `max_foundation_depth = 64`), liberando colocação em encosta/montanha com bloqueio de obstruções laterais acima do piso (`LATERAL_OBSTRUCTION`) e protegidas por tag (`#harvestfestival:building_protected`), conforme adaptação survival aprovada em 06/12/2026 e refinamento confirmado em 20/12/2026.
4. `BlueprintItem` usa data component `harvestfestival:building_id` em vez de metadados numéricos ou NBT manual.
5. Adição de `TownBuildingService` (ponte Nível 2) e `/hf building list|place` para colocação instantânea autoritativa nesta fatia, sem prévia 3D (41-B) nem vínculo de âncoras/spawn de NPCs (42).

## Validação e limitações

- **Automatizada (`.\gradlew.bat build test --rerun`):** **541 testes efetivamente executados em 100 suítes**, 0 falhas, 0 erros, 0 ignorados (`BuildingRegistryAndTemplateTest`: 4, `BuildingValidationAndFoundationTest`: 3, `TownSavedDataTest`: 5 / +1 novo, `CreativeTabsTest`: 2, `ArchitectureBoundaryTest`: 7).
- **Limitações:** `runClient`, execução real de `/hf building place|list`, aparência da carpintaria/placa/baús/vaso/quadros/pintura em mundo, salvamento/reabertura real e servidor dedicado/multiplayer não foram executados pelo agente; aceite global da Fatia 41-A informado pelo responsável em 20/12/2026, sem atribuir resultados individuais adicionais.
