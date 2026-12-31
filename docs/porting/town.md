# Cidades (`town`) — base persistente por dimensão, âncoras, habitantes e edifícios (fatias 29, 35 e 41-A)

## Estado e recorte implementado

- **Fatia 29 (aprovada em 06/12/2026):** base mínima persistente de cidades em `harvestfestival.town` (`TownAnchor`, `Town`, `TownSavedData`, `TownCommands`) com centro da cidade e mapa nomeado de âncoras de localização (posição e direção horizontal) por dimensão, além dos comandos `/hf town`.
- **Fatia 35 (aprovada em 06/12/2026):** suporte persistente a `inhabitants` (`Map<Identifier, Optional<UUID>>` via `Town.InhabitantEntry`) em `Town` / `TownSavedData` (`registerInhabitant`, `markInhabitantDead`, `removeInhabitant`, preservando habitantes ao editar centro/âncoras), integrado ao vínculo `TownId` e respawn diário em [NPCs](npcs.md).
- **Fatia 41-A (implementada em 20/12/2026):** suporte persistente retrocompatível a `buildings` (`List<TownBuildingRecord>`: `building_id`, `origin`, `rotation`, `built`) em `Town` / `TownSavedData` (`addBuilding`, `setBuildingBuilt`, `removeBuilding`, `hasBuilding`, `hasBuiltBuilding`, `isBuildingInProgress`, `building`, `buildings`), preservado em edições de centro/âncoras/habitantes e consumido por `harvestfestival.buildings` ([Construções](buildings.md)).
- **Fatia 42 (implementada em 21/12/2026):** adicionado `TownSavedData.ensureInhabitant(UUID, Identifier)` (registra slot vazio apenas se ausente, sem sobrescrever UUID vivo) para suportar vinculação automática de âncoras e spawn de habitantes a partir de `harvestfestival.buildings` (`BuildingPlacer.bindAnchorsAndInhabitants`).
- **Fatia 44-B (23/12/2026):** `Town.builtBuildingsCount()` exposto para validar `min_buildings` em desbloqueios de construção.
- **Demolição (Fatia 43):** `TownSavedData.removeBuilding(UUID, Identifier, BlockPos)` implementado e consumido por `harvestfestival.buildings` / `harvestfestival.shops` ([Construções](buildings.md), [Lojas](shops.md)).
- **Coleta Diária Sazonal (Fatia 47-B):** `harvestfestival.gathering` consome `TownSavedData.get(level).all()` (centro e lista de `buildings`) e persiste as localizações de coleta por `townId` em `GatheringSavedData` (`harvestfestival:gathering`), preservando `harvestfestival.town` sem dependência reversa sobre `gathering` ([Coleta](gathering.md)).
- **Vínculo vila ↔ mina (Fatia 49-B1):** `TownSavedData` persiste `mine_ids` opcional e retrocompatível (`MineIdEntry(UUID townId, int mineId)` em `0..31999`, `MAX_MINE_ID = 32000`), atribuindo automaticamente o menor ID livre em `createTown` e expondo `findMineId`, `findTownIdByMineId`, `findTownByMineId`, `getOrAssignMineId` e `getMineIdForBuilding(pos, buildingId)` para `harvestfestival.mining` ([Mineração](mining.md)).
- **Cartas da cidade (Fatia 51-A):** `TownSavedData` persiste `town_letters` opcional e retrocompatível (`TownLetterEntry(UUID townId, Identifier letterId, int days)`), mantendo o record `Town` inalterado e expondo `getLetters`, `hasLetters`, `addLetter`, `removeLetter`, `clearLetters` e `updateLetters` para `harvestfestival.knowledge` ([Conhecimento](knowledge.md)).
- **Pedidos diários do quadro (Fatia 51-B):** `TownSavedData` persiste `daily_quests` opcional e retrocompatível (`TownDailyQuestEntry(UUID townId, TownDailyQuestData data)` com `offered`, `active` e `last_completed_day`), mantendo o record `Town` inalterado e expondo `getDailyQuestData`, `setDailyQuestData` e `clearDailyQuestData` para `harvestfestival.quests` via `QuestWorldBridge` ([Missões](quests.md)).
- **Festivais por cidade (Fatia 52-A):** `TownSavedData` persiste `town_festivals` opcional e retrocompatível (`TownFestivalEntry(UUID townId, TownFestivalData data)` com `active`, `days_remaining`, `scheduled`, `scheduled_days` e `completed_today`), expondo `getFestivalData`, `setFestivalData`, `scheduleFestival`, `markFestivalCompletedToday` e `clearFestivalData`. `TownFestivalData.advanceDay(todayDay, newYearsEveId)` espelha `TownDataServer.java:203-206, 272-289`, mantendo `new_years_eve` ativo na madrugada do dia `1` da Primavera salvo se concluído ou substituído por festival agendado (`new_years`).

## Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/` (sem execução do jogo original):

| Fonte | Comportamento comprovado / consequência |
| --- | --- |
| `town/TownHelper.java`, `town/tracker/TownTracker.java` | Busca da cidade mais próxima a uma posição dentro do alcance configurado (`TOWN_DISTANCE = 256.0D`, `HFNPCs.configure`). |
| `town/data/TownData.java`, `town/data/TownDataServer.java` | Cada cidade possui `UUID`, `townCentre` (`BlockPos`) e resolve `BuildingLocation` para coordenadas reais no mundo; cidades pertencem à dimensão onde foram criadas. |
| `town/BuildingLocations.java` | Nomes canônicos das localizações nomeadas usadas nas rotinas dos NPCs (ex.: `carpenter.door`, `park.centre`, `pond.pier`, `jenni`, `katlin`). |

## Arquitetura, formato persistido e APIs verificadas (MC 26.2 / NeoForge 26.2.0.93)

- **Persistência por dimensão (`TownSavedData`):** estende `SavedData` com `SavedDataType("harvestfestival:towns", TownSavedData::new, CODEC)` em `ServerLevel.getDataStorage().computeIfAbsent(TYPE)`. Cada entrada `Town` armazena `id` (`UUIDUtil.STRING_CODEC`), `center` (`BlockPos.CODEC`), `anchors` (`Codec.unboundedMap(Codec.STRING, TownAnchor.CODEC)`), `inhabitants` opcional (`Town.InhabitantEntry.CODEC.listOf()`, onde `entity_uuid` é opcional para manter o registro de habitante morto/desaparecido) e `buildings` opcional (`TownBuildingRecord.CODEC.listOf()`, contendo `building_id`, `origin`, `rotation` e `built`). `TownAnchor` guarda `pos` (`BlockPos`) e `facing` (`Direction.CODEC`, normalizado para eixos horizontais com fallback `Direction.NORTH`). Saves anteriores sem `inhabitants` ou `buildings` decodificam com coleções vazias.
- **Consultas e normalização (`Town` / `TownSavedData`):**
  - `Town.DEFAULT_RANGE = 256.0D`; `Town.normalizeLocation(String)` remove espaços externos, converte para minúsculas (`Locale.ROOT`) e rejeita strings vazias ou com espaços internos.
  - `TownSavedData.get(ServerLevel)` obtém o armazenamento da dimensão; `findClosest(BlockPos)` retorna a cidade de menor distância quadrática ao centro dentro de `range()`.
  - `Town.hasInhabitant(Identifier)` e `Town.inhabitantUuid(Identifier)` consultam habitantes; `registerInhabitant`, `markInhabitantDead` (com validação de `expectedEntityUuid`) e `removeInhabitant` atualizam `TownSavedData` marcando `setDirty()`.
  - `Town.hasBuilding(Identifier)`, `hasBuiltBuilding`, `isBuildingInProgress`, `building` e `buildings` consultam edifícios; `addBuilding`, `setBuildingBuilt` e `removeBuilding` atualizam `TownSavedData` marcando `setDirty()`. Todas as mutações preservam os demais campos de `Town`.
  - `createTown`, `getOrCreateTown`, `setCenter`, `setAnchor` e `removeAnchor` marcam `setDirty()`.
- **Comandos administrativos (`/hf town`, nível `LEVEL_GAMEMASTERS`):**
  - `/hf town create [<pos>]` (cria cidade se não houver outra no alcance de 256 blocos), `/hf town info`, `/hf town list`.
  - `/hf town anchor set <location> [<pos>] [<facing>]` (usa posição/rotação do executor quando omitidos; aceita `north|south|east|west`), `/hf town anchor remove <location>` e `/hf town anchor list`.
  - Chaves de feedback em `commands.harvestfestival.town.*` em `en_us.json` e `pt_br.json`.
- **APIs verificadas nos fontes 26.2 / NeoForge 26.2.0.93:** `SavedData`, `SavedDataType`, `ServerLevel#getDataStorage`, `SavedDataStorage#computeIfAbsent`, `UUIDUtil.STRING_CODEC`, `BlockPos.CODEC`, `Direction.CODEC`, `Direction#fromYRot`, `Direction$Axis#isHorizontal`, `BlockPosArgument.blockPos`/`getBlockPos`, `StringArgumentType.word`.

## Divergências registradas em relação ao original

1. Âncoras de localização nomeadas são armazenadas diretamente em cada `Town` (`Map<String, TownAnchor>`) e definidas via `/hf town anchor set` para testes e uso até que `harvestfestival.buildings` seja portado, em vez de derivar coordenadas dinamicamente a partir de `TownBuilding` + rotação de estrutura.
2. Persistência via `SavedData` + `Codec` por `ServerLevel` (`harvestfestival:towns`), sem tracker separado cliente/servidor ou sincronização automática de cidades para o cliente.
3. Habitantes persistidos no campo opcional `inhabitants` de `Town` (incluindo registros sem `entity_uuid` após morte) em vez de derivar a lista a partir de `TownBuilding.getInhabitants()`; saves anteriores da fatia 29 sem o campo continuam compatíveis.

## Validação e limitações

- **Automatizada:** `TownSavedDataTest` (6 testes ao todo; ampliado na fatia 42 para `ensureInhabitant` e na 49-B1 para `mine_ids` retrocompatível e `getMineIdForBuilding`) executados na suíte total.
- **Limitações:** `runClient`, servidor dedicado, execução real dos comandos `/hf town` no jogo e salvamento/reabertura de mundo não foram executados pelo agente; permanecem para validação manual.
