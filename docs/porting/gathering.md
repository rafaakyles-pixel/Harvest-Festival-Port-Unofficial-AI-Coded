# Coleta, Flores, Água e Ritual da Deusa (`harvestfestival.gathering` — Fatia 45)

## Estado e recorte implementado

- **Fatia 45 (fechamento do Marco 3 — entregue em 23/12/2026):** ativação do pacote aprovado `harvestfestival.gathering` (sem subpacote `.client` e sem novos mixins), registrando:
  - As **6 flores HF** (sem duplicar `harvestfestival:weed`, que permanece em `harvestfestival.crops`): `goddess_flower` (`0G`, nome em `AQUA`, tooltip `harvestfestival.tooltip.flower`, vida útil inicial `50` ticks) e as 5 flores silvestres sazonais (`moondrop_flower` `60G`, `toy_flower` `130G`, `pinkcat_flower` `70G`, `blue_magic_flower` `80G`, `red_magic_flower` `200G`) com preços em `data/harvestfestival/shipping_prices/items/harvestfestival/`, texturas originais, `blockstates`, `models`, `items`, `loot_table`s, tags (`#harvestfestival:flowers`, `#minecraft:flowers`, `#harvestfestival:gifts/flower`) e destino em `CreativeTabs.TOOLS_AND_BLOCKS` (`41` itens visíveis distintos).
  - O fluido/bloco **`harvestfestival:goddess_water`** (`GoddessWaterBlock`, não drenável por balde, `FluidType` raro, tags `#minecraft:water`), reutilizando `goddess_still.png`/`goddess_flow.png` (+ `.mcmeta`) via `RegisterFluidModelsEvent` (`FluidModel.Unbaked`), com detecção de itens jogados na água para invocar ou presentear a Deusa através de `GoddessContract`.
  - O som **`harvestfestival:goddess_spawn`** (`sounds/goddess.ogg` + `sounds.json`).
  - O **Ritual do Vaso** (`GoddessRitualRules` + `GoddessRitualHandler`): clique direito com `minecraft:stick` em vaso preenchido (`#minecraft:flower_pots`, exceto `minecraft:flower_pot` vazio) cercado nas 4 direções cardinais por exatamente `2` blocos de água em `y - 1` e `2` plantas/flores em `y` (`water == 2 && flower == 2`, cooldown `1000 ms`, partículas `LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH`, chance `1/9` de conversão em `harvestfestival:goddess_flower`, som `goddess_spawn` e aprendizado da nota `harvestfestival:goddess`).
  - A **invocação na água**: jogar `harvestfestival:goddess_flower` em água por `50` ticks consome `1` flor e invoca/move `harvestfestival:goddess` em `y + 1` (`fromFlower = true`, reaproveitando instância em raio `32`). Fora d'água, `ItemExpireEvent#addExtraLife(5950)` estende a duração para os `6000` ticks normais.
- **Fora de escopo (fatias futuras):** geração diária sazonal de coleta ao redor da cidade, galhos/rochas, machado e martelo (**Fatia 47**).

## Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/` e `resources/assets/harvestfestival/` (sem execução do jogo original):

| Fonte | Comportamento comprovado / consequência |
| --- | --- |
| `core/HFCore.java`, `core/block/BlockFlower.java` | `GODDESS(0L)`, `MOONDROP(60L)`, `TOY(130L)`, `PINKCAT(70L)`, `BLUE_MAGICGRASS(80L)`, `RED_MAGICGRASS(200L)`, `WEED(1L)` (já em `crops`). `FLOWER_AABB = 0.3..0.7 × 0..0.6` (`4.8..11.2 × 0..9.6` em pixels). `GODDESS` usa nome `AQUA`, tooltip `harvestfestival.tooltip.flower` e `getEntityLifeSpan = 50`. |
- `core/block/BlockGoddessWater.java` | `drain == null` (não drenável por balde). Ao colidir com `EntityItem` fora de `blacklist`, chama `!GoddessHandler.spawnGoddess(world, entity, false, false)`: **somente quando a Deusa está ausente** (invoca nova Deusa), aplica presente diário ao lançador (`GIFTED`) e chama `entity.setDead()` descartando o stack inteiro. Quando a Deusa já está presente em raio `32`, ignora. |
| `core/handlers/GoddessHandler.java` | `RightClickBlock` com `stick` em vaso preenchido, `water == 2 && flower == 2`, cooldown `1000 ms`, `playEvent(2005)`, chance `1/9`, substitui o vaso por flor da Deusa e toca `HFSounds.GODDESS_SPAWN` (`0.5F`, `1.1F`). `ItemExpireEvent` em água invoca a Deusa (`fromFlower = true, move = true`); fora d'água estende em `+5950` ticks (`6000` total). |
| `textures/blocks/{goddess,moondrop,toyflower,pinkcat,blue_magicgrass,red_magicgrass,goddess_still,goddess_flow}.png`, `.mcmeta`, `sounds/goddess.ogg` | Reutilizados integralmente em `assets/harvestfestival/textures/block/` e `assets/harvestfestival/sounds/`. |

## Arquitetura, contratos e APIs verificadas (MC 26.2 / NeoForge 26.2.0.93)

- **DAG sem ciclos:** `harvestfestival.gathering` depende apenas de `harvestfestival.core`. A ponte `GoddessContract` em `harvestfestival.core` (`NpcBridge` + `GatheringBridge`) desacopla `gathering` ↔ `npcs`, ligada na composição em `HarvestFestival.java`. `GatheringClient` reside diretamente em `harvestfestival.gathering` (seguindo `OrchardClient`), pois `.client` não está na lista de pacotes aprovados para `gathering`.
- **Registros (`GatheringContent`):** `GODDESS_WATER_TYPE`, `GODDESS_WATER_STILL`, `GODDESS_WATER_FLOWING`, `GODDESS_WATER` (`GoddessWaterBlock`, sem item de balde), `GODDESS_SPAWN_SOUND` e `ALL_FLOWERS` (`goddess_flower`, `moondrop_flower`, `toy_flower`, `pinkcat_flower`, `blue_magic_flower`, `red_magic_flower`).
- **APIs verificadas nos fontes 26.2 / NeoForge 26.2.0.93:**
  - `RegisterFluidModelsEvent` + `FluidModel.Unbaked(still, flowing, null, null)` + `net.minecraft.client.resources.model.sprite.Material` (em 26.2, `IClientFluidTypeExtensions` não expõe mais `getStillTexture()`/`getFlowingTexture()`).
  - `BaseFlowingFluid.Source` / `BaseFlowingFluid.Flowing`, `FluidType.Properties`, `LiquidBlock#pickupBlock` / `getPickupSound`.
  - `ItemExpireEvent#addExtraLife(int)` (não cancelável em 26.2).
  - `LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH` (`1505`, substituto de `2005`).
  - `PlayerInteractEvent.RightClickBlock#setCanceled(true)` / `setCancellationResult(InteractionResult.SUCCESS)`.
  - `SoundEvent.createVariableRangeEvent(Identifier)`.
  - `BlockTags.FLOWER_POTS` / `BlockTags.FLOWERS` / `BlockTags.CROPS` (`BlockTags.SAPLINGS` ausente em 26.2; `SaplingBlock` é coberto por `VegetationBlock`).

## Divergências registradas em relação ao original

1. As 6 flores e `goddess_water` usam blocos/itens próprios em `harvestfestival.gathering` (sem `BlockFlower` baseado em metadata e sem duplicar `weed`, que permanece em `harvestfestival.crops`), com preços de remessa em JSON.
2. Renderização de `goddess_water` usa `RegisterFluidModelsEvent` + `FluidModel.Unbaked` (API moderna 26.2) em vez de `registerFluidBlockRendering`.
3. `ItemExpireEvent` usa `addExtraLife(5950)` (não cancelável em 26.2) em vez de cancelar o evento e gravar `NBTTagCompound` vazio no `ItemStack`, e preserva flores excedentes quando mais de 1 flor é lançada na água.
4. `GoddessRitualHandler` cancela `RightClickBlock` ao acionar o ritual para impedir que o `FlowerPotBlock` ejete a flor ao clicar com graveto, e notifica `RITUAL_SUCCESS_LISTENERS` para ensinar a nota `harvestfestival:goddess` ao jogador.
5. `GoddessWaterBlock` + `GoddessSummoner` (corrigido na Fatia 45.1, fiel ao original `BlockGoddessWater.java` + `GoddessHandler.java`): apenas quando a Deusa está ausente em raio `32`, o item não-blacklisted a invoca, aplica presente diário (se lançador conectado e não `GIFTED`, respondendo via chat) e descarta o `ItemEntity` inteiro; quando já presente, ignora.
6. `GoddessContract` em `harvestfestival.core` conecta `gathering` e `npcs` sem introduzir ciclo no DAG.

## Validação e limitações

- **Validação pós-teste (23/12/2026):** corrigida duplicação da flor no vaso ao clicar com graveto (`GoddessRitualRules.shouldCancelPotInteraction` + cancelamento em cliente e servidor com `TriState.FALSE` em `GoddessRitualHandler.onRightClickBlock`, inclusive durante cooldown) e impedido loop de reinvocação (`evaluateFlowerExpire` só invoca quando `inWater && currentLifespan <= FLOWER_WATER_TICKS`).
- **Fatia 45.1 (23/12/2026 — Decisão A2):** `GoddessSummoner` + `GoddessWaterBlock` alinhados a `BlockGoddessWater.java` + `GoddessHandler.java` (1.12.2): apenas com a Deusa ausente em raio `32`, o item invoca, aplica presente diário se elegível e descarta o stack inteiro; com ela presente, ignora.
- **Automatizada (`.\gradlew.bat build test --rerun`):** `GatheringFlowersAndRitualTest` (2/2), `GoddessLifecycleTest` (2/2), `FruitSupportTest` (8/8), `ArchitectureBoundaryTest` (7/7), `CreativeTabsTest` (2/2). Total: **569 testes efetivamente executados em 110 suítes**, `0` falhas, `0` erros, `0` ignorados.
- **Limitações:** `runClient`, renderização animada da `goddess_water` e das flores em jogo, reprodução sonora de `goddess.ogg`, clique real no vaso, invocação real na água e presente via lago em mundo vivo não foram executados pelo agente.
