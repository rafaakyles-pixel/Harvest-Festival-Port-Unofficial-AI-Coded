# Núcleo compartilhado e fronteiras modulares — contrato vigente

Consultar para constantes compartilhadas sem dependência de gameplay, contratos mínimos em `core`, sincronização de anexos ao titular, pontes de serviço Nível 2 e regras automatizadas de arquitetura da Onda 1 (`B1–B3`).

## `harvestfestival.core` (Fatias B1–B2)

- `HfCore.MOD_ID` (`"harvestfestival"`): constante de compilação canônica usada por `@Mod`, `@EventBusSubscriber`, `DeferredRegister`, `TagKey` e listeners de dados em todos os sistemas; `HarvestFestival` no pacote raiz deixa de expor `MOD_ID`.
- `HfTags` (B2; ampliado na 46-C e 47-A): define `CROPS` (`harvestfestival:crops`), `CROP_SOILS` (`harvestfestival:crop_soils`), `GREENHOUSE_GLASS` (`harvestfestival:greenhouse_glass`), `SICKLES` (`harvestfestival:sickles`), `AXES` (`harvestfestival:axes`), `HAMMERS` (`harvestfestival:hammers`), `SMASHABLE_AXE` (`harvestfestival:smashable/axe`), `SMASHABLE_HAMMER` (`harvestfestival:smashable/hammer`) e `HAMMER_MINEABLE_STONE` (`harvestfestival:hammer_mineable_stone`) sem dependências de gameplay.
- `SmashableContract` (47-A): contrato mínimo de blocos quebráveis por Machado/Martelo HF (`ToolType { AXE, HAMMER }`, `ToolMatch(type, tierLevel, usable)`, `Smashable` com `smashToolType`, `requiredSmashTier`, `smashDrops`, `canSmashWith`, `ToolResolver` recebendo `net.minecraft.world.item.ItemInstance` para compatibilidade com `LootContextParams.TOOL` do MC 26.2, além de `registerToolResolver`/`resetToolResolver`/`reset`/`resolveTool`/`asSmashable`/`canSmash`). Registrado por `ToolContent.register` (`SmashingToolItem::resolve`) e implementado pelos 12 `FieldResourceBlock`, mantendo `tools` e `crops` desacoplados no DAG.
- `SoilContract` (B2): contrato mínimo de solo (`managed`, `watered`, `dry`, `needsMigration`, `migrate`) com política padrão para `#harvestfestival:crop_soils` / `FarmlandBlock.MOISTURE` e `register(Policy)`/`reset()`; `ToolContent.register` registra `FarmlandSoil.registerContract()` para migrar `prepared_soil` sem ciclo `crops ↔ tools`.
- `SickleContract` (B2): contrato mínimo de corte em área (`CreativeBreakHandler`, `PairedBlockHandler`, `partner`, `permitted`, `reset()`); `ToolContent.register` registra `SickleArea::creativeBreak` e `CropContent.register` registra `CropPair.registerContract()`.
- `OwnerAttachmentSync<T>`: extraído de `harvestfestival.player` para `harvestfestival.core`, sem dependências diretas de pacotes de gameplay (`PlayerGold`, `PlayerBirthday`, `PlayerRelationships` etc.).
  - Mantém o mesmo contrato de rede da 21-E (`sendToPlayer` restrito a `holder == recipient`, supressão de `initialSync == true` em `write`, decodificação integral em `read`).
  - `registerForRefresh(Supplier<? extends AttachmentType<?>>)` (idempotente via `CopyOnWriteArrayList.addIfAbsent`) registra os 5 anexos sincronizados ao titular (`PlayerGold.GOLD`, `PlayerBirthday.BIRTHDAY`, `PlayerRelationships.RELATIONSHIPS`, `PlayerQuests.QUESTS` e `PlayerTracking.TRACKING`).
  - `register()` (idempotente via `AtomicBoolean`) é chamado na composição raiz em `HarvestFestival` para reenviar todos os anexos registrados em `PlayerLoggedInEvent`, `PlayerRespawnEvent` e `PlayerChangedDimensionEvent`.

## Quebra dos ciclos de NPCs e comandos (Fatia B2)

- `NpcChatHooks` (`harvestfestival.npcs`): desacopla `HfNpcEntity` e `NpcChatScreen` de `quests` e `shops` por meio de `QuestHook`, `ShopHook`, `QuestPrompt` e fábricas de payload (`QuestActionPayload` / `RequestOpenShopPayload`) registradas em `QuestNetwork.register` e `ShopNetwork.register`, mantendo defaults no-op seguros e `reset()`.
- `RelationshipCommands.register(RegisterCommandsEvent, Supplier<? extends Collection<Identifier>>)` (`harvestfestival.player.command`): recebe o fornecedor de IDs de NPCs (`NpcRegistry.INSTANCE::ids`) na composição raiz em `HarvestFestival`, eliminando a dependência `player.command → npcs`.

## Pontes Nível 2 (Fatias B2–B3)

- `SeasonService` (`harvestfestival.calendar`, holder `package-private` `SeasonServiceHolder`): provê `getSeason(MinecraftServer|Level)`, `getAgriculturalSeason(...)` (nula no Nether/End) e `isGreenhouse(LevelReader, BlockPos)` (padrão `false`, adicionado na 46-C para futura ponte Serene Seasons), com implementação padrão delegando a `WorldCalendar`, além de `defaultService()`, `register(SeasonService)` e `reset()`. Consumido por `CropDailyUpdates`, `CropBlock`, `Greenhouse`, `OrchardDaily`, `FruitLeavesBlock`, `TreeGrowth`, `TreeBlock`, `TreeTopBlock`, `TreeProducers` e `ToolSleep`.
- `EconomyService` (`harvestfestival.economy`, holder `package-private` `EconomyServiceHolder`): provê `getGold`, `setGold` e `addGold`, com `defaultService()`, `registerDefault`, `register` (override que não é sobrescrito por `registerDefault`) e `reset()`. Na B3, com `PlayerGold` e `GoldCommands` extraídos para `harvestfestival.economy` (+ `.command`), `EconomyServiceHolder.DEFAULT` delega diretamente a `PlayerGold` (sem wrapper temporário em `HarvestFestival`); `GoldCommands`, `PlayerShipping`, `CalendarHudOverlay`, `HfNpcEntity`, `QuestActions` e `ShopTransactions` consomem `EconomyService.get()`.
- `ShippingValueService` (`harvestfestival.shipping`, holder `package-private` `ShippingValueServiceHolder`): `@FunctionalInterface` (`long getSellValue(ItemStack)`), com `get()`, `defaultService()` (delegando a `ShippingPrices.INSTANCE::price`), `register(ShippingValueService)` e `reset()`. Consumido por `PlayerShipping.depositInto`, `ShippingBoxBlock.entityInside`/`collectDroppedUnit` e `ShippingBoxBlockEntity` (`ShippingItemHandler`).

## Extração de `shipping` e mixins por sistema (Fatia B3 — encerramento da Onda 1)

- `harvestfestival.shipping` (+ `.client`): hospeda `ShippingContent`, `ShippingBoxBlock`, `ShippingBoxBlockEntity`, `ShippingItemHandler`, `ShippingQueue`, `PlayerShipping`, `ShippingPrices`, `ShippingValueService`, `MorningShippingSummaryPayload`, `MorningShippingSummaryState`, `ShippingNetwork`, `MorningShippingSummaryOverlay` e `ShippingClient`, mantendo intactos todos os IDs (`harvestfestival:shipping_box`, `harvestfestival:shipping_queue`, `harvestfestival:morning_shipping_summary`, `harvestfestival:shipping_prices`) e schemas NBT.
- `PlayerShipping.addShippedListener(ShippedBatchListener)` / `removeShippedListener` desacoplam `shipping → player`: `HarvestFestival` registra o bridge para `PlayerTracking.recordShippedBatchOn` sem dependência direta de `shipping` sobre `player`.
- Mixins distribuídos integralmente para os sistemas donos com 4 arquivos declarados em `META-INF/neoforge.mods.toml`: `harvestfestival.calendar.mixins.json` (`DailyWeatherMixin`, `EmptyServerClockMixin`, `WinterPrecipitationMixin` e cliente `WinterParticlesMixin`), `harvestfestival.crops.mixins.json` (`FruitSupportMixin`, `TreeRandomTickMixin`, `TreeTrunkMixin`), `harvestfestival.tools.mixins.json` (`FarmlandBlockMixin`, `PlayerSleepAccessor`) e `harvestfestival.player.mixins.json` (`BedMemoryMixin`). O antigo `harvestfestival.mixins.json` foi removido.

## Guarda arquitetural (`ArchitectureBoundaryTest`)

- Inspeciona simultaneamente o bytecode compilado em `build/classes/java/main/harvestfestival` (JDK 25 `java.lang.classfile.ClassFile`), os fontes em `src/main/java/harvestfestival` (capturando constantes inlinadas em compilação como `@EventBusSubscriber`) e as configurações de mixin em `neoforge.mods.toml` + `src/main/resources/*.mixins.json`.
- Regras impostas em `gradlew test` (sem *allowlists* temporárias a partir da B3):
  - **Pacotes aprovados:** todas as classes e fontes pertencem aos pacotes listados em `STATUS.md`; o pacote raiz `harvestfestival` contém apenas bootstrap/composição (`HarvestFestival`, `CreativeTabs`).
  - **Isolamento da raiz e pureza de `core`:** zero dependências de subpacotes sobre `harvestfestival` (raiz) e zero dependências de `harvestfestival.core` sobre outros pacotes `harvestfestival.*`; exige `HfCore`, `OwnerAttachmentSync`, `HfTags`, `SoilContract`, `SickleContract` e `SmashableContract`.
  - **Encapsulamento, visibilidade e mixins:** proíbe acesso externo a `.client`, `.mixin` (exceto o sistema dono) e `.command` (exceto raiz bootstrap e outros `.command`); exige que todo `.mixin` importe apenas o pacote do sistema dono ou `core`, além de correspondência 1-para-1 entre as 4 configs `[[mixins]]` e os fontes `.java` em `*/mixin/`; exige `AccessFlag.PUBLIC` em alvos entre pacotes e proíbe reflexão (`Class.forName`, `setAccessible`).
  - **DAG e zero ciclos:** valida arestas entre sistemas diretamente contra [DEPENDENCIES](../DEPENDENCIES.md) sem nenhuma *allowlist* temporária; `systemGraphIsStrictlyAcyclic` comprova ausência total de ciclos no grafo de produção.

## Invariantes e validação

- Zero alterações de gameplay percebido, IDs de registro, attachments ou schemas NBT (`harvestfestival:*`).
- Validação B1 (`--rerun`): **10 testes novos / 491 totais efetivamente executados** (`6` em `ArchitectureBoundaryTest`, `3` em `HfCoreTest`, `1` em `OwnerAttachmentSyncTest`), zero falhas/erros/ignorados.
- Validação B2 (`--rerun`): **7 testes novos / 498 totais efetivamente executados** (`2` em `CoreContractsTest`, `2` em `SeasonServiceTest`, `1` em `EconomyServiceTest`, `1` em `NpcChatHooksTest`, `1` em `RelationshipCommandsTest`), zero falhas/erros/ignorados; `runClient` não executado pelo agente.
- Validação B3 (`--rerun`): **4 testes novos / 502 totais efetivamente executados** (`1` em `ArchitectureBoundaryTest`, `1` em `EconomyServiceTest`, `2` em `ShippingValueServiceTest`), zero falhas/erros/ignorados; `runClient` não executado pelo agente.

## Configuração cliente consolidada (Fatia 40-B)

- `HfClientSettings` (`record` imutável com bounds de HUD e padrões `true` para exibições/recursos) e `HfClientConfig` (`ModConfigSpec SPEC` registrado como `ModConfig.Type.CLIENT` em `HarvestFestival`, substituindo o `SPEC` isolado de `CalendarHudConfig`) organizam `harvestfestival-client.toml` em 5 seções traduzidas (`hud`, `tools`, `buildings`, `dialogue`, `tooltips`), sem dependências de `harvestfestival.core` sobre outros pacotes do mod.
- `CalendarHudConfig` delega integralmente a `HfClientConfig` preservando todas as chaves `[hud]`, limites e assinaturas públicas; `NpcDialogueCamera` e `NpcClient` consomem `enableDialogueCamera` e `hideHudDuringDialogue`; tooltips e wireframe consomem `showSeedTooltips`, `showToolTooltips`, `showShippingValueTooltips` e `showToolWireframe`.
- **Validação (`.\gradlew.bat build test --rerun`):** `2` testes em `HfClientConfigTest` (padrões, clamps, isolamento do fallback e chaves `harvestfestival.configuration.*` em `en_us`/`pt_br`) + `ArchitectureBoundaryTest` (7 testes) sem violações.
