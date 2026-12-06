# Cidades (`town`) — base persistente por dimensão e âncoras (fatia 29)

## Estado e recorte implementado

- **Fatia 29 (implementada em 06/12/2026):** base mínima persistente de cidades em `harvestfestival.town` (`TownAnchor`, `Town`, `TownSavedData`, `TownCommands`) com centro da cidade e mapa nomeado de âncoras de localização (posição e direção horizontal) por dimensão, além dos comandos `/hf town`.
- **Fora de escopo:** pacote `harvestfestival.buildings` (`ItemBlueprint`, prévia, colocação automática de blocos/estruturas, `BuildingRegistry` e `EntityAIBuild`), lojas (`shops`, fatia 30), quests (31), festivais (32) e casamento (33).

## Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/` (sem execução do jogo original):

| Fonte | Comportamento comprovado / consequência |
| --- | --- |
| `town/TownHelper.java`, `town/tracker/TownTracker.java` | Busca da cidade mais próxima a uma posição dentro do alcance configurado (`TOWN_DISTANCE = 256.0D`, `HFNPCs.configure`). |
| `town/data/TownData.java`, `town/data/TownDataServer.java` | Cada cidade possui `UUID`, `townCentre` (`BlockPos`) e resolve `BuildingLocation` para coordenadas reais no mundo; cidades pertencem à dimensão onde foram criadas. |
| `town/BuildingLocations.java` | Nomes canônicos das localizações nomeadas usadas nas rotinas dos NPCs (ex.: `carpenter.door`, `park.centre`, `pond.pier`, `jenni`, `katlin`). |

## Arquitetura, formato persistido e APIs verificadas (MC 26.2 / NeoForge 26.2.0.93)

- **Persistência por dimensão (`TownSavedData`):** estende `SavedData` com `SavedDataType("harvestfestival:towns", TownSavedData::new, CODEC)` em `ServerLevel.getDataStorage().computeIfAbsent(TYPE)`. Cada entrada `Town` armazena `id` (`UUIDUtil.STRING_CODEC`), `center` (`BlockPos.CODEC`) e `anchors` (`Codec.unboundedMap(Codec.STRING, TownAnchor.CODEC)`). `TownAnchor` guarda `pos` (`BlockPos`) e `facing` (`Direction.CODEC`, normalizado para eixos horizontais com fallback `Direction.NORTH`).
- **Consultas e normalização (`Town` / `TownSavedData`):**
  - `Town.DEFAULT_RANGE = 256.0D`; `Town.normalizeLocation(String)` remove espaços externos, converte para minúsculas (`Locale.ROOT`) e rejeita strings vazias ou com espaços internos.
  - `TownSavedData.get(ServerLevel)` obtém o armazenamento da dimensão; `findClosest(BlockPos)` retorna a cidade de menor distância quadrática ao centro dentro de `range()`.
  - `createTown`, `getOrCreateTown`, `setCenter`, `setAnchor` e `removeAnchor` marcam `setDirty()`.
- **Comandos administrativos (`/hf town`, nível `LEVEL_GAMEMASTERS`):**
  - `/hf town create [<pos>]` (cria cidade se não houver outra no alcance de 256 blocos), `/hf town info`, `/hf town list`.
  - `/hf town anchor set <location> [<pos>] [<facing>]` (usa posição/rotação do executor quando omitidos; aceita `north|south|east|west`), `/hf town anchor remove <location>` e `/hf town anchor list`.
  - Chaves de feedback em `commands.harvestfestival.town.*` em `en_us.json` e `pt_br.json`.
- **APIs verificadas nos fontes 26.2 / NeoForge 26.2.0.93:** `SavedData`, `SavedDataType`, `ServerLevel#getDataStorage`, `SavedDataStorage#computeIfAbsent`, `UUIDUtil.STRING_CODEC`, `BlockPos.CODEC`, `Direction.CODEC`, `Direction#fromYRot`, `Direction$Axis#isHorizontal`, `BlockPosArgument.blockPos`/`getBlockPos`, `StringArgumentType.word`.

## Divergências registradas em relação ao original

1. Âncoras de localização nomeadas são armazenadas diretamente em cada `Town` (`Map<String, TownAnchor>`) e definidas via `/hf town anchor set` para testes e uso até que `harvestfestival.buildings` seja portado, em vez de derivar coordenadas dinamicamente a partir de `TownBuilding` + rotação de estrutura.
2. Persistência via `SavedData` + `Codec` por `ServerLevel` (`harvestfestival:towns`), sem tracker separado cliente/servidor ou sincronização automática de cidades para o cliente nesta fatia.
3. Sem associação automática de cidade no spawn de `HfNpcEntity` nem respawn diário de habitantes pelo `NewDayEvent` da cidade nesta fatia.

## Validação e limitações

- **Automatizada:** `TownSavedDataTest` (3 testes novos: round-trip `CODEC` em `NbtOps`/`JsonOps`, busca por proximidade/limite de 256 blocos/desempate e mutações/normalização/remoção de âncoras) executados na suíte total via `.\gradlew.bat build test --rerun` (416 testes, 0 falhas/erros/ignorados).
- **Limitações:** `runClient`, servidor dedicado, execução real dos comandos `/hf town` no jogo e salvamento/reabertura de mundo não foram executados pelo agente; permanecem para validação manual.
