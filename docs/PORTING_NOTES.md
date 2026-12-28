# Notas de portabilidade

Referência técnica de entrada. Leia a cada tarefa; consulte somente os contratos pertinentes abaixo.
Histórico não faz parte da leitura inicial. Regras de manutenção na seção 9 de `AGENTS.md`.

## Escopo e alvo

- Original: `reference/original-1.12.2/`, branch `1.12.2-0.6.X`, somente leitura; conteúdo até 0.6.x (com exceção aprovada do casamento/Pena Azul na Fatia 33).
- TODOs e vestígios não constituem compromisso de implementação; ambiguidades exigem consulta ao responsável.
- Minecraft 26.2 / NeoForge 26.2.0.93; ModDevGradle 2.0.148, Gradle 9.2.1, toolchain Java 25.
- Identidade: **modernização idiomática para Minecraft 26.2 / NeoForge tem prioridade explícita acima de port literal 1:1** — preservar o gameplay percebido quando coerente, mas preferir soluções modernas, limpas e estáveis (ex.: `multipart`, `DataComponents`, sync explícito, tags e `particle` sem atlas com alfa/feno) em vez de reproduzir limitações do 1.12.2.
- Mod único `harvestfestival`, versão técnica `0.1.0-dev`. Fase, pacotes aprovados e pendências reais: [STATUS](STATUS.md).
- Não há migração de saves 1.12.2.
- Grafo e sequência executiva em [DEPENDENCIES](DEPENDENCIES.md): Marco 4 concluído (`46-A`, `46-B`, `46-C`) → `47-A` aceita → `47-B` aceita → `48-A` aceita → `48-B` aceita → `48-C` entregue (27/12/2026) → `49-A` aceita (28/12/2026) → `49-B1` aceita (28/12/2026) → **`49-B2` aceita (28/12/2026)** → `49-C/D` (Animais Sombrios, Vila) → `50-A/B` (Tiers finais + Ferreiro/Padre) → `51-A/B/C` (Correio/Quadro/Avanços) → `52-A/B/C` (Festivais) → `53` (UI geral; `UI.0.x` pausada até lá) → Fase 4 → Pós-port (módulos isolados + Pedra-Mãe/Geodos).

## Consulta por sistema

Leia apenas o contrato do sistema alterado ou consumido antes de editar código. Não há tabela global acumulativa nem diário de fatias neste arquivo.

| Quando consultar | Contrato vigente |
| --- | --- |
| Constantes (`HfCore.MOD_ID`), tags/contratos (`HfTags` incl. `GREENHOUSE_GLASS`, `AXES`/`HAMMERS`/`SMASHABLE_*`/`HAMMER_MINEABLE_STONE`, `NATURE_*`/`GATHERING_SPAWN_SOIL`, `ANIMAL_FOOD_*`/`ANIMAL_EDIBLE_GRASS`/`DOMESTICATABLE_*`, `SoilContract`, `SickleContract`, `SmashableContract`, `GoddessContract`, `BasketContract`, `SizeableSize`/`SizeableContract`), `OwnerAttachmentSync`, `HfClientConfig` (5 seções), pontes `SeasonService`/`EconomyService`/`ShippingValueService` e `ArchitectureBoundaryTest` | [Núcleo e fronteiras](porting/core.md) |
| Produtos `Sizeable` (`egg`, `milk`, `wool`), 3 entidades HF + modelos 3D MIT, `ranch_tag`, `AnimalStats`, ferramentas/petiscos, 4 blocos com partículas exatas (`BlockContentBreakParticle`), gestação/incubação, IA, aves na cabeça, ciclo diário 3 fases, Cesta na tosquia e lojas `barn`/`poultry` | [Animais](porting/animais.md) |
| Flores HF, 5 `BlockNature` (`matsutake`, `bamboo`, `mint`, `chamomile`, `lavender`), Coleta Diária Sazonal data-driven (`GatheringRegistry`/`GatheringSavedData`/`GatheringDaily`), `goddess_water`, som `goddess_spawn`, ritual do vaso e invocação fiel da Deusa (`harvestfestival.gathering`) | [Coleta e Deusa](porting/gathering.md) |
| `harvestfestival.mining` (+ `.command`, `.client`): base 49-A + dimensão `harvestfestival:mine`, `ChunkGenerator`, `MineSavedData`, `MineOreRegistry` JSON, portal `1×2` estilo End (shader 3 modos), `mine_ladder`/`mine_ladder_decorative`, `escape_rope`, `/hf mine`, `MiningDaily`, 8 condições de loot + `gems`/`junk`, elevador manual (`mine_elevator`/`elevator_cable`), 65 PNGs MIT e checklist `49-C/D` | [Mineração](porting/mining.md) |
| `harvestfestival:calendar`, `CalendarScreen`, `harvestfestival:stats_book`, `StatsBookScreen` (incl. `PageAnimals`), coleções `shipping`/`mining` por tags e 17 notas | [Conhecimento e interfaces](porting/knowledge.md) |
| 19 NPCs, diálogos, presentes, rotinas (`NpcSchedule`), IA/dano/respawn, casamento, `chat_theme`, `NpcDialogueCamera` e `GoddessSummoner` | [NPCs](porting/npcs.md) |
| Motor de missões (`QuestRegistry`, `PlayerQuests`, `QuestEngine`, `QuestActions`, `QuestCommands`, 12 missões reais, `trade_limit`/`rare_item`/`seasons`/`requires_not_quests`) | [Missões](porting/quests.md) |
| Lojas e comércio (`ShopRegistry`, `ShopHours`, `ShopStockData`, `ShopTransactions`, `OfferKind.ENTITY`/`EntityPurchaseHandler`, `NpcShopScreen`, 6 lojas incl. `barn` 15 e `poultry` 9, travas de ano/edifício/missão) | [Lojas](porting/shops.md) |
| Cidades por dimensão (`TownSavedData`), âncoras, habitantes, edifícios (`TownBuildingRecord`) e `/hf town` | [Cidades](porting/town.md) |
| 14 templates data-driven, 9 `festival_overlays`, validação, fundação automática, prévia 3D, `BuildingBuilderGoal`, demolição e `/hf building` | [Construções](porting/buildings.md) |
| Ouro (`harvestfestival.economy`), relacionamentos (`MARRIED`, `GIFTED`, `BIRTHDAY_GIFT`, `CHRISTMAS_GIFT`), tracking/notas, camas por dimensão e aniversários | [Jogador](porting/jogador.md) |
| Relógio, datas (`days_per_season` 30..3000 + sync `harvestfestival:clock`), clima diário/previsão, inverno físico/visual, servidor vazio, festivais, HUD/edit e consumidores de `NewDayEvent` | [Calendário](porting/calendario.md) |
| Caixa (`harvestfestival.shipping`), Cesta (`harvestfestival:basket` 27 slots + GUI/coleta/1×3/descarga), fila, `BlockEntity`/funil/drop, preços JSON + `SizedPrice`/`sized_prices` + `WorldShippingPrices` (`/hf shipping`), `hay_block` (900G), `feather`/`leather`/`chicken_feed` e resumo matinal por tamanho | [Remessas](porting/remessas.md) |
| Enxada/regador/foice/machado/martelo até mystril, carga/área/nível/durabilidade, água, esforço, sono, umidade, *jump-smash*, `TreeTasks` (Machado HF `7..3` golpes), mineração 3D de pedra, sons `smash_wood`/`smash_rock`/`tree_chop`/`tree_fall` e wireframe | [Ferramentas](porting/ferramentas.md) |
| 20 cultivos, estação nula no Nether/End, chuva agrícola, morte/recursos de campo, `randomTick`/bonemeal unificados em `orchard/settings.json`, estufa `#harvestfestival:greenhouse_glass` (`Greenhouse`), política vanilla e grama dupla; 19-B adiada | [Cultivos](porting/cultivos.md) |
| Árvores frutíferas: produtor persistente independente, toras vanilla maduras, `FruitLeavesBlock extends LeavesBlock` + `#minecraft:leaves` (item/bloco), suporte/decay, botão central, hitboxes das novas texturas e estufa 46-C | [Árvores frutíferas](porting/arvores-frutiferas.md) |
| Aspersores velho/ferro: ordem diária, tanque transacional e transferência | [Aspersores](porting/aspersores.md) |
| Abas criativas (5 abas: `SEEDS` 25, `TOOLS_AND_BLOCKS` 33, `FARMING` 47, `ANIMALS` 26 e `MINING` 45) | [Abas criativas](porting/abas-criativas.md) |

## Contratos transversais e decisões obrigatórias

- Alimentação conjunta de todos os cultivos/frutas HF entregue na **Fatia 46-A** (`CropFoods`, `DataComponents.FOOD` + `Consumables.DEFAULT_FOOD`; detalhes em [Cultivos](porting/cultivos.md#fatia-46-a--alimentação-dos-cultivos-hf)).
- **Fatia 46-B (24/12/2026; aprovada em 25/12/2026):** `days_per_season` único (`30..3000`, padrão `30`, retrocompatível) em `calendar/clock.json` com sync S→C e rebase em `/reload` (`ticks_per_day` fixo em `24000`); `trees_grow_daily`/`enable_bonemeal`/`seasonal_bonemeal` unificados em `orchard/settings.json` (detalhes em [Calendário](porting/calendario.md) e [Cultivos](porting/cultivos.md)).
- **Fatia 46-C (25/12/2026; aceita em 25/12/2026):** estufa data-driven (`#harvestfestival:greenhouse_glass`, 18 vidros vanilla + `#c:glass_blocks` opcional, scan vertical `y+1..y+16` com céu livre ou luz artificial `LightLayer.BLOCK >= 9`, gancho `SeasonService.isGreenhouse`) protegendo cultivos comuns e árvores frutíferas fora do Nether/End sem isentar água/seca (detalhes em [Cultivos](porting/cultivos.md#fatia-46-c--estufa-harvestfestivalgreenhouse_glass) e [Árvores frutíferas](porting/arvores-frutiferas.md#atualização-fatia-46-c--estufa-em-árvores-frutíferas-25122026)).
- **Fatia 47-A (25/12/2026; aceita completa com `TreeTasks` em 26/12/2026):** `SmashableContract` em `core` + 12 `FieldResourceBlock` (`ISmashable`), 5 Machados (`axe..axe_mystril`, com `TreeTasks`/`AxeChopState` exclusivo do Machado HF em `7/6/5/4/3` golpes cobrindo árvores vanilla e frutíferas maduras) e 5 Martelos (`hammer..hammer_mystril`, *jump-smash*, nivelamento de farmland e mineração 3D de pedra), sons MIT (`smash_wood`/`smash_rock`/`tree_chop`/`tree_fall`), tooltips/wireframe e `FruitLeavesBlock extends LeavesBlock` + `data/minecraft/tags/item/leaves.json` (detalhes em [Ferramentas](porting/ferramentas.md#fatia-47-a--machado-martelo-e-ismashable) e [Árvores frutíferas](porting/arvores-frutiferas.md#atualização-fatia-47-a--compatibilidade-de-folhas-leavesblock-25122026)).
- **Fatia 47-B (26/12/2026; aceita em 26/12/2026):** 5 blocos de `BlockNature` (`matsutake`, `bamboo`, `mint`, `chamomile`, `lavender`, não comestíveis, preços/tags/presentes/MIT), Coleta Diária Sazonal data-driven em **Modo A** (`GatheringRegistry`/`GatheringSavedData`/`GatheringDaily`, teto `256`/cidade e `4`/chunk, `+24`/dia, limpeza fora de estação, idade `10` dias só flora sazonal, madeira/pedra permanentes, sem force-load e idempotente por ciclo) e Cesta de Remessas (`harvestfestival:basket` em `shipping`, 27 slots, GUI `basket.png`, `DataComponents.CONTAINER`, coleta automática, colheita 1×3 via `BasketContract`, descarga na Caixa de Remessas e loja do Yulif por `5000G`; detalhes em [Coleta](porting/gathering.md) e [Remessas](porting/remessas.md)).
- **Fatia 48-A (26/12/2026; aceita em 26/12/2026):** base `harvestfestival.animals` (+ `.client`) sem novos mixins, `SizeableSize`/`SizeableContract` (`harvestfestival:size`) em `core`, `SizedPrice`/`sized_prices` em `shipping` (`egg` `50/60/80G`, `milk` `100/150/200G`, `wool` `500/750/1000G`, `feather` `30G`, `leather` `80G`), 3 entidades HF (`cow`/`sheep`/`chicken`) com modelos 3D MIT e 16 texturas verificadas (SHA256), `ranch_tag` para domesticar animais vanilla (`#harvestfestival:domesticatable/*`), `AnimalStats` (persistente + sync S→C), carinho/alimentação/ciclo diário idempotente e reorganização em 4 abas criativas (detalhes em [Animais](porting/animais.md)).
- **Fatia 48-B (26/12/2026; revisada e aceita em 27/12/2026):** ferramentas/petiscos (`milker`/`brush`/`medicine`/`miracle_potion`/`chicken_feed` `1G`/`treat_*`), 4 blocos com sync S→C, guards read-only, `particle` de madeira e `BlockContentBreakParticle` (3 `SimpleParticleType`s via `registerSpecial` amostrando a UV opaca exata exibida em `trough`/`feeding_tray`/`nest`/`incubator` cheios; vazios emitem só madeira), `trough` `multipart` reto/L até 3 blocos, vaca HF `0.9×1.4`, `getPickResult()`, reprodução vanilla bloqueada em domesticados, gestação 7 dias, IA corrigida, corações de sol em saudáveis, `CarriedPoultry`/`CarriedPoultryPayload` sem mixin, ciclo diário 3 fases sem force-load, 19 assets MIT SHA256 e aba `ANIMALS` em 26 entradas (detalhes em [Animais](porting/animais.md)).
- **Fatia 48-C (27/12/2026):** `OfferKind.ENTITY`/`ShopListing.Presentation`/`ShopTransactions.EntityPurchaseHandler` (sem nova aresta no DAG), `barn.json` (`15` listagens) e `poultry.json` (`9` listagens) com compra de vaca/ovelha na guia e galinha na cabeça, `BasketContract.tryAutoStore` na tosquia (`HfSheepEntity` e ovelha vanilla domesticada), 5 notas de cuidados animais e `PageAnimals` como sub-aba em `Relações` no `StatsBookScreen` (`128` blocos, badges e tooltip rico); **124 suítes / 633 testes** OK (detalhes em [Animais](porting/animais.md), [Lojas](porting/shops.md) e [Conhecimento](porting/knowledge.md)).
- **Fatia 49-A (28/12/2026; aceita em 28/12/2026):** base `harvestfestival.mining` (zero mixins, zero ciclos no DAG, `ArchitectureBoundaryTest` trocando `minerals` → `mining` + `.client`/`.command`), 19 materiais exclusivos (`mythic_stone` nome verde) + 5 vanilla (`copper_ingot`/`gold_ingot`/`amethyst_shard`/`diamond`/`emerald`), 12 nós `OreBlock` (somente Martelo HF tier `1..4`, `pink_diamond` `1/512`, `obtained` **antes** de `BasketContract.tryAutoStore`, fallback simples em `ore_rock`/`ore_gem`), 8 `MineStoneBlock` (`mine_ladder_hole` com sussurro), 2 `MineDirtBlock` (`multipart`), 60 PNGs `16×16` MIT (SHA-256), 5ª aba criativa `mining` (41 entradas), 24 preços JSON, tags `#c:*`/`#harvestfestival:*`/`gifts/*`/bloco, coleção `mining` (excluída de `shipping`) e 3 notas (`mining`, `hammer`, `axe`) com gatilhos práticos (detalhes em [Mineração](porting/mining.md)).
- **Fatia 49-B1 (28/12/2026; aceita em 28/12/2026):** `mining → {core, calendar, tools, town}` no DAG, `mine_ids` retrocompatível em `TownSavedData` (`0..31999`), dimensão `harvestfestival:mine` data-driven, `MineMath`, `MineOreRegistry` (`standard.json`/`winter.json` incl. `weed`), `MineSavedData` thread-safe com gancho `49-D`, `MineLayoutGenerator`/`MineChunkGenerator` (cache por instância limpo em `ServerStoppedEvent`), portal `1×2` estilo Portal do End (`MinePortalBlock` + `MinePortalBlockEntity` + `MinePortalRenderer`/shader 3 modos: Overworld ultra-escuro, interno abissal e saída branco brilhante luz `15`; colisão `Shapes.empty()`; moldura editável em `mining_hill.json`, `1048` blocos), `MineLadderBlock` (`mine_ladder` oculta + `mine_ladder_decorative`), abertura de `mine_ladder_hole`, `EscapeRopeItem`, `/hf mine`, 62 PNGs MIT (SHA-256; 18 `portal_*.png` legados removidos), tags (`#minecraft:climbable`) e aba `mining` com **43 entradas**; **126 suítes / 645 testes** OK (detalhes em [Mineração](porting/mining.md) e [Cidades](porting/town.md)).
- **Fatia 49-B2 (28/12/2026; aceita em 28/12/2026):** `MiningDaily` sem force-load (`chunk_regen_days` em `MineSavedData`, `NewDayEvent` + fila em `ChunkEvent.Load` drenada em `ServerTickEvent.Post`), 8 condições `MapCodec` em `Registries.LOOT_CONDITION_TYPE` (`from`, `between`, `between100`, `ends`, `exact`, `multiple`, `obtained`, `season`), `gems.json`/`junk.json` (6 `*_cursed` aguardam `50-A`) conectados a `OreBlock` e *jump-smash* (`SmashingArea` com partículas mesmo em drop `0`), elevador manual (`mine_elevator` 2 blocos + `elevator_cable` + `MineElevatorManager`, `preRemoveSideEffects`, modelo `elevator_top.json` sem `fridge_top`), nota `elevator` (**17 notas**), 3 novos PNGs MIT (**65 PNGs**), aba `mining` com **45 entradas** e `mining → {core, calendar, tools, town}` intacto; **127 suítes / 650 testes** OK (detalhes em [Mineração](porting/mining.md)).
- Todo item novo deve incluir textura do original (MIT) e destino explícito nas abas criativas aprovadas.
- Plantio de sementes exige solo arado válido no bloco clicado antes do 3×3 (divergência autorizada em [Cultivos](porting/cultivos.md)).
- Servidor é autoridade dos dados; ouro/aniversário/relações/missões/tracking sincronizam apenas ao titular via `OwnerAttachmentSync`.
- Calendário deriva do relógio persistente do Overworld (`WorldClocks.OVERWORLD`); `DailyCycleData` identifica transições, não mede tempo.
- `NewDayEvent` notifica uma transição observada, sem compensação de dias pulados. Remessas pagam apenas na próxima virada com o jogador conectado.
- **Descartes e revisão de mineração (06/12/2026; revisado em 27/12/2026):** pesca, culinária e `MobHandler` permanecem fora do núcleo próprio (integrações na Fase 4 com Farmer's Delight + Hands-On Delight, Starcatcher + Hands-On Fishing, MrCrayfish Furniture Refurbished e Serene Seasons). Em **27/12/2026**, a dimensão de mineração original modernizada e os animais sombrios foram **restaurados** no núcleo como `harvestfestival.mining` (+ `.client`, `.command`), com elevador apenas manual e reaproveitamento máximo de materiais vanilla via `#c:*`; a ideia de Pedra-Mãe/Geodos foi adiada para pós-port em módulos isolados.
- **Arquitetura de fronteiras (13/12/2026):** DAG estrito verificado por `ArchitectureBoundaryTest`, `economy` separado de `shipping`, 4 arquivos `*.mixins.json` por sistema dono.
- **Higiene de recursos:** packs de sprites de staging ficam fora de `src/main/resources/` (em `ui-staging/`).

## Validação e pendências obrigatórias

- **Cenário 8 (espelho cliente de ouro e aniversário):** **HUD de ouro e aniversário validado manualmente pelo responsável em 23/12/2026 sem vazamento.** Demais menus/telas futuros seguem sujeitos à verificação em 2 clientes. A inspeção JDB sem HUD foi registrada na [21-E](archive/fatia-21-e-validacao-integrada.md), e o roteiro integrado base está na [fatia 8](archive/fatia-08-validacao-integrada.md).
- Demais pendências manuais (24.5, rodapé pós-30, pós-revisão 31, pós-35 e **48-C**) e `UI.0.x` pausada até Fatia 53 *(antiga 51)*: centralizadas em [STATUS](STATUS.md#pendências-abertas-reais).

## Ambiente consolidado

Preferência expressa do responsável (05/12/2026): **não controlar aplicativos nem executar `runClient`/sessões manuais no PC sem solicitação explícita.** Leituras, edições e `build`/testes automatizados são executáveis pelo agente.

Na raiz `C:\dev\harvest-festival-port`, em PowerShell (variáveis somente do processo):

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.13.9-hotspot'
$env:GRADLE_USER_HOME = 'C:/gradle-home'
New-Item -ItemType Directory -Path 'build/tmp' -Force | Out-Null
$env:TEMP = (Resolve-Path 'build/tmp').Path
$env:TMP = $env:TEMP
.\gradlew.bat build test --rerun '-Dorg.gradle.jvmargs=-Xmx1G -Dfile.encoding=COMPAT' --max-workers=2 --console=plain
```

- Java 21 inicia o Gradle; toolchain de compilação/testes/jogo permanece Java 25.
- Temporários locais resolvem falha de loopback; caminho ASCII e `COMPAT` resolvem falha do executor de testes.
- Quedas `EXCEPTION_ACCESS_VIOLATION` em `glfw.dll` têm causa não determinada (sem bug comprovado do mod).

## Mixins ativos (4 configs por sistema em `neoforge.mods.toml`)

- `harvestfestival.calendar.mixins.json`: `DailyWeatherMixin`, `EmptyServerClockMixin`, `WinterPrecipitationMixin` e cliente `WinterParticlesMixin` — justificativas em [Calendário](porting/calendario.md).
- `harvestfestival.crops.mixins.json`: `FruitSupportMixin`, `TreeRandomTickMixin`, `TreeTrunkMixin` — justificativas em [Árvores frutíferas](porting/arvores-frutiferas.md).
- `harvestfestival.tools.mixins.json`: `FarmlandBlockMixin`, `PlayerSleepAccessor` — justificativas em [Ferramentas](porting/ferramentas.md).
- `harvestfestival.player.mixins.json`: `BedMemoryMixin` — justificativas em [Ferramentas](porting/ferramentas.md).

## Histórico e itens não verificados

- **Não verificado:** comportamento herdado 1.12.2 de `FieldWeedBlock`/`ItemSickle` (detalhes em [Ferramentas](porting/ferramentas.md)); paridade item-a-item das 20 tabelas `gift_preferences/*.json` (planejada).
- [Índice dos registros preservados](archive/README.md): histórico completo das fatias 0–45, Onda 1 e regressões.
