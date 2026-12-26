# Notas de portabilidade

Referência técnica de entrada. Leia a cada tarefa; consulte somente os contratos pertinentes abaixo.
Histórico não faz parte da leitura inicial. Regras de manutenção na seção 9 de `AGENTS.md`.

## Escopo e alvo

- Original: `reference/original-1.12.2/`, branch `1.12.2-0.6.X`, somente leitura; conteúdo até 0.6.x (com exceção aprovada do casamento/Pena Azul na Fatia 33).
- TODOs e vestígios não constituem compromisso de implementação; ambiguidades exigem consulta ao responsável.
- Minecraft 26.2 / NeoForge 26.2.0.93; ModDevGradle 2.0.148, Gradle 9.2.1, toolchain Java 25.
- Identidade: port quase idêntico ao original em gameplay percebido, priorizando modernização técnica no ambiente 26.2.
- Mod único `harvestfestival`, versão técnica `0.1.0-dev`. Fase, pacotes aprovados e pendências reais: [STATUS](STATUS.md).
- Não há migração de saves 1.12.2.
- Grafo e sequência executiva em [DEPENDENCIES](DEPENDENCIES.md): Marco 4 concluído (`46-A`, `46-B`, `46-C` aceita em 25/12/2026) → **`47-A` concluída** → `47-B` → `48-A/B/C` → `49-A/B` → `50-A/B/C` → `51` (UI geral; `UI.0.x` pausada até lá) → Fase 4.

## Consulta por sistema

Leia apenas o contrato do sistema alterado ou consumido antes de editar código. Não há tabela global acumulativa nem diário de fatias neste arquivo.

| Quando consultar | Contrato vigente |
| --- | --- |
| Constantes (`HfCore.MOD_ID`), tags/contratos (`HfTags` incl. `GREENHOUSE_GLASS`, `AXES`/`HAMMERS`/`SMASHABLE_*`/`HAMMER_MINEABLE_STONE`, `SoilContract`, `SickleContract`, `SmashableContract`, `GoddessContract`), `OwnerAttachmentSync`, `HfClientConfig` (5 seções), pontes `SeasonService` (incl. `isGreenhouse`)/`EconomyService`/`ShippingValueService` e `ArchitectureBoundaryTest` | [Núcleo e fronteiras](porting/core.md) |
| Flores HF, `goddess_water`, som `goddess_spawn`, ritual do vaso e invocação fiel da Deusa (`harvestfestival.gathering`) | [Coleta e Deusa](porting/gathering.md) |
| `harvestfestival:calendar`, `CalendarScreen`, `harvestfestival:stats_book`, `StatsBookScreen`, coleções por tags e 8 notas | [Conhecimento e interfaces](porting/knowledge.md) |
| 19 NPCs, diálogos, presentes, rotinas (`NpcSchedule`), IA/dano/respawn, casamento, `chat_theme`, `NpcDialogueCamera` e `GoddessSummoner` | [NPCs](porting/npcs.md) |
| Motor de missões (`QuestRegistry`, `PlayerQuests`, `QuestEngine`, `QuestActions`, `QuestCommands`, 12 missões reais, `trade_limit`/`rare_item`/`seasons`/`requires_not_quests`) | [Missões](porting/quests.md) |
| Lojas e comércio (`ShopRegistry`, `ShopHours`, `ShopStockData`, `ShopTransactions`, `NpcShopScreen`, 6 lojas, travas de ano/edifício/missão) | [Lojas](porting/shops.md) |
| Cidades por dimensão (`TownSavedData`), âncoras, habitantes, edifícios (`TownBuildingRecord`) e `/hf town` | [Cidades](porting/town.md) |
| 14 templates data-driven, 9 `festival_overlays`, validação, fundação automática, prévia 3D, `BuildingBuilderGoal`, demolição e `/hf building` | [Construções](porting/buildings.md) |
| Ouro (`harvestfestival.economy`), relacionamentos (`MARRIED`, `GIFTED`, `BIRTHDAY_GIFT`, `CHRISTMAS_GIFT`), tracking/notas, camas por dimensão e aniversários | [Jogador](porting/jogador.md) |
| Relógio, datas (`days_per_season` 30..3000 + sync `harvestfestival:clock`), clima diário/previsão, inverno físico/visual, servidor vazio, festivais, HUD/edit e consumidores de `NewDayEvent` | [Calendário](porting/calendario.md) |
| Caixa (`harvestfestival.shipping`), fila, `BlockEntity`/funil/drop, preços JSON + `WorldShippingPrices` (`/hf shipping`), `hay_block` (900G) e resumo matinal | [Remessas](porting/remessas.md) |
| Enxada/regador/foice/machado/martelo até mystril, carga/área/nível/durabilidade, água, esforço, sono, umidade, *jump-smash*, `TreeTasks` (Machado HF `7..3` golpes), mineração 3D de pedra, sons `smash_wood`/`smash_rock`/`tree_chop`/`tree_fall` e wireframe | [Ferramentas](porting/ferramentas.md) |
| 20 cultivos, estação nula no Nether/End, chuva agrícola, morte/recursos de campo, `randomTick`/bonemeal unificados em `orchard/settings.json`, estufa `#harvestfestival:greenhouse_glass` (`Greenhouse`), política vanilla e grama dupla; 19-B adiada | [Cultivos](porting/cultivos.md) |
| Árvores frutíferas: produtor persistente independente, toras vanilla maduras, `FruitLeavesBlock extends LeavesBlock` + `#minecraft:leaves` (item/bloco), suporte/decay, botão central, hitboxes das novas texturas e estufa 46-C | [Árvores frutíferas](porting/arvores-frutiferas.md) |
| Aspersores velho/ferro: ordem diária, tanque transacional e transferência | [Aspersores](porting/aspersores.md) |
| Abas criativas (`SEEDS` e `TOOLS_AND_BLOCKS`, 51 itens visíveis) | [Abas criativas](porting/abas-criativas.md) |

## Contratos transversais e decisões obrigatórias

- Alimentação conjunta de todos os cultivos/frutas HF entregue na **Fatia 46-A** (`CropFoods`, `DataComponents.FOOD` + `Consumables.DEFAULT_FOOD`; detalhes em [Cultivos](porting/cultivos.md#fatia-46-a--alimentação-dos-cultivos-hf)).
- **Fatia 46-B (24/12/2026; aprovada em 25/12/2026):** `days_per_season` único (`30..3000`, padrão `30`, retrocompatível) em `calendar/clock.json` com sync S→C e rebase em `/reload` (`ticks_per_day` fixo em `24000`); `trees_grow_daily`/`enable_bonemeal`/`seasonal_bonemeal` unificados em `orchard/settings.json` (detalhes em [Calendário](porting/calendario.md) e [Cultivos](porting/cultivos.md)).
- **Fatia 46-C (25/12/2026; aceita em 25/12/2026):** estufa data-driven (`#harvestfestival:greenhouse_glass`, 18 vidros vanilla + `#c:glass_blocks` opcional, scan vertical `y+1..y+16` com céu livre ou luz artificial `LightLayer.BLOCK >= 9`, gancho `SeasonService.isGreenhouse`) protegendo cultivos comuns e árvores frutíferas fora do Nether/End sem isentar água/seca (detalhes em [Cultivos](porting/cultivos.md#fatia-46-c--estufa-harvestfestivalgreenhouse_glass) e [Árvores frutíferas](porting/arvores-frutiferas.md#atualização-fatia-46-c--estufa-em-árvores-frutíferas-25122026)).
- **Fatia 47-A (25/12/2026; base aceita em 25/12/2026 + complemento `TreeTasks`):** `SmashableContract` em `core` + 12 `FieldResourceBlock` (`ISmashable`), 5 Machados (`axe..axe_mystril`, com `TreeTasks`/`AxeChopState` exclusivo do Machado HF em `7/6/5/4/3` golpes cobrindo árvores vanilla e frutíferas maduras) e 5 Martelos (`hammer..hammer_mystril`, *jump-smash*, nivelamento de farmland e mineração 3D de pedra), sons MIT (`smash_wood`/`smash_rock`/`tree_chop`/`tree_fall`), tooltips/wireframe e `FruitLeavesBlock extends LeavesBlock` + `data/minecraft/tags/item/leaves.json` (detalhes em [Ferramentas](porting/ferramentas.md#fatia-47-a--machado-martelo-e-ismashable) e [Árvores frutíferas](porting/arvores-frutiferas.md#atualização-fatia-47-a--compatibilidade-de-folhas-leavesblock-25122026)).
- Todo item novo deve incluir textura do original (MIT) e destino explícito nas abas criativas aprovadas.
- Plantio de sementes exige solo arado válido no bloco clicado antes do 3×3 (divergência autorizada em [Cultivos](porting/cultivos.md)).
- Servidor é autoridade dos dados; ouro/aniversário/relações/missões/tracking sincronizam apenas ao titular via `OwnerAttachmentSync`.
- Calendário deriva do relógio persistente do Overworld (`WorldClocks.OVERWORLD`); `DailyCycleData` identifica transições, não mede tempo.
- `NewDayEvent` notifica uma transição observada, sem compensação de dias pulados. Remessas pagam apenas na próxima virada com o jogador conectado.
- **Descartes (06/12/2026):** pesca, culinária, dimensão de mineração e `MobHandler` fora do núcleo próprio; integrações na Fase 4 com Farmer's Delight + Hands-On Delight, Starcatcher + Hands-On Fishing, MrCrayfish Furniture Refurbished e Serene Seasons.
- **Arquitetura de fronteiras (13/12/2026):** DAG estrito verificado por `ArchitectureBoundaryTest`, `economy` separado de `shipping`, 4 arquivos `*.mixins.json` por sistema dono.
- **Higiene de recursos:** packs de sprites de staging ficam fora de `src/main/resources/` (em `ui-staging/`).

## Validação e pendências obrigatórias

- **Cenário 8 (espelho cliente de ouro e aniversário):** **HUD de ouro e aniversário validado manualmente pelo responsável em 23/12/2026 sem vazamento.** Demais menus/telas futuros seguem sujeitos à verificação em 2 clientes. A inspeção JDB sem HUD foi registrada na [21-E](archive/fatia-21-e-validacao-integrada.md), e o roteiro integrado base está na [fatia 8](archive/fatia-08-validacao-integrada.md).
- Demais pendências manuais (24.5, rodapé pós-30, pós-revisão 31, pós-35 e complemento `TreeTasks` da 47-A) e `UI.0.x` pausada até Fatia 51: centralizadas em [STATUS](STATUS.md#pendências-abertas-reais).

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
