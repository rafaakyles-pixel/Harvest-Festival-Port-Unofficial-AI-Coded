# Controle de Estado do Projeto

Controle curto de fase, pacotes aprovados, estado por sistema, pendências reais e decisões vigentes. Histórico narrativo completo das fatias concluídas em [docs/archive/](archive/README.md).

## Fase Atual e Fatia Ativa
- **Fase atual:** **Fase 3: Sistemas** (Fases 0, 1 e 2 concluídas).
- **Última fatia concluída:** **Fatia 50-B** (Ferreiro Daniel, Padre Thomas, troca inicial da Jade `trade_tools`, 4 missões JSON `meet_daniel`/`daniel_cursed_notes`/`meet_thomas`/`thomas_cheaper_blessing`, 3 notas `upgrading`/`repairing`/`secret_cursed` com `NoteVisualRenderer` e som `blessing.ogg` — **aceita em 30/12/2026**). **Fatia 50-A** aceita em 29/12/2026; **Fatias 49-A/B1/B2/C/D** aceitas em 28/12/2026; **Fatia 48-C** entregue em 27/12/2026 (aguardando validação manual).
- **Próxima fatia planejada:** **`51-A/B/C` (Correio, Quadro de Missões e Avanços)** → **`52-A/B/C` (Festivais)** → **`53` (UI geral, com `UI.0.x` pausada até lá)** → **Fase 4 (Integrações)** → **Pós-port (módulos isolados + Pedra-Mãe/Geodos)**.

## Pacotes Aprovados (Produção e Testes)
`harvestfestival` (raiz bootstrap), `core`, `calendar` (+ `.client`, `.command`, `.mixin`), `economy` (+ `.command`), `shipping` (+ `.client`), `player` (+ `.command`, `.mixin`), `tools` (+ `.mixin`), `crops` (+ `.mixin`), `town`, `npcs` (+ `.client`), `quests`, `shops` (+ `.client`), `knowledge` (+ `.client`), `buildings` (+ `.client`), `gathering`, `animals` (+ `.client`), `mining` (+ `.client`, `.command`).

## Índice Compacto: Sistema → Referência 1.12.2 → Port → Estado

| Sistema | Referência (`reference/original-1.12.2/.../joshie/harvest/`) | Port (`src/main/java/harvestfestival/`) | Estado |
| --- | --- | --- | --- |
| **Core / Raiz** | `HarvestFestival`, `core/` (161), `api/` (100) | `HarvestFestival`, `CreativeTabs`, `core/` (12) | **Parcial** (5 abas criativas na 49-A; `HfTags` mineração + `onSmashedDrops`; DAG OK; faltam Mailbox, Stand/Plate/Pot, 28 Advancements) |
| **Economy** | `player/stats/Stats*`, `player/command/HFCommandGold` | `economy/` (4) | **Concluído** (ouro + `EconomyService` + `/hf gold`) |
| **Shipping** | `core/block/BlockStorage(SHIPPING/BASKET)`, `TileShipping`, `TileBasket`, `ShippingRegistry`, `TrackingRenderer` | `shipping/` (25) | **Quase concluído** (`SizedPrice`/`sized_prices` na 48-A + Cesta aceita na 47-B; faltam modelo original da caixa de remessas e som `SHIPPED`) |
| **Calendar** | `calendar/` (27), `NewDay`/`OfflineTickHandler`, `EntityRendererMixin` | `calendar/` (41) | **Parcial** (`days_per_season` 30..3000 + sync S→C concluídos na 46-B; faltam `ticks_per_day` configurável, cores sazonais/céu, festivais multi-dia) |
| **Player** | `player/` (36) | `player/` (10) | **Quase concluído** (faltam `/hf note`, gatilhos de avanços) |
| **Tools** | `tools/` (13), `core/base/item/ItemTool*`, `SleepHandler` | `tools/` (39) | **Concluído** (50-A aceita; 50-B aceita 30/12/2026: `ToolServiceOps`, `BLESSING_SOUND`) |
| **Crops** | `crops/` (42) | `crops/` (54) | **Parcial** (Marco 4 concluído: 46-A alimentação + 46-B `randomTick`/bonemeal + 46-C estufa `#harvestfestival:greenhouse_glass` para cultivos/árvores; 19-B e milho 2 camadas adiados) |
| **Town** | `town/` (19) | `town/` (5) | **Quase concluído** (coleta diária + vínculo `townId ↔ mineId` retrocompatível na 49-B1; faltam quadro diário, correio e festivais) |
| **NPCs** | `npcs/` (82) | `npcs/` (36) | **Quase concluído** (`GoddessSummoner` fiel ao original; faltam `GreetingBefore*`, `ItemNPCSpawner`/`NPC_KILLER`, convites) |
| **Shops** | `shops/` (51) | `shops/` (18) | **Quase concluído** (`requires_obtained` na 49-D; `miner` 10, `carpenter` 33, `general` 31, `barn` 15, `poultry` 9; faltam `TRADER`/`BLOODMAGE`/festivais e travas de missões futuras) |
| **Quests** | `quests/` (184) | `quests/` (12 + 17 JSONs) | **Parcial** (`50-B` aceita: Daniel/Thomas/Jade + 4 missões JSON; faltam Quadro, missões restantes e 100% dos festivais) |
| **Buildings** | `buildings/` (50) | `buildings/` (36 + 14 JSONs + 9 overlays) | **Quase concluído** (faltam trocar placeholders de `quest_block`/`trough`/`stand` e configs `CHEAT_BUILDINGS`/`BUILDING_SPEED`) |
| **Knowledge** | `knowledge/` (56), `core/tile/TileMailbox` | `knowledge/` (28) | **Parcial** (coleção `mining`; **20 notas ativas** incl. `upgrading`/`repairing`/`secret_cursed` + 3 renders visuais na 50-B; `UI.0.x` pausada até 53; faltam Mailbox/Cartas e 12 notas ativas) |
| **Gathering** | `gathering/` (8), `core/{BlockFlower,BlockGoddessWater,GoddessHandler}` | `gathering/` (13) + `crops/FieldResources*` (3) | **Concluído** (6 flores + água/ritual + 12 `FieldResourceBlock` + 5 `BlockNature` + Coleta Diária Sazonal data-driven concluídos na 47-B) |
| **Animals** | `animals/` (47), `core/*Sizeable*` | `animals/` (35 + `.client` 10) | **Concluído** (**48-A aceita 26/12/2026; 48-B aceita 27/12/2026; 48-C entregue 27/12/2026 aguardando validação manual** — `Sizeable`, 3 entidades HF + modelos 3D MIT, `ranch_tag`, ferramentas/petiscos, 4 blocos com partículas exatas, gestação/incubação, IA, `CarriedPoultry`, ciclo diário 3 fases, lojas `barn`/`poultry`, Cesta na tosquia, notas e `PageAnimals`) |
| **Mining** | `mining/` (42) | `mining/` (36 + `.client` 12 + `.command` 1) | **Concluído — Fatias 49-A/B1/B2/C/D aceitas (28/12/2026)** (dimensão `harvestfestival:mine`, `ChunkGenerator`/`MineSavedData`/`MiningDaily`, `MineOreRegistry` JSON, 8 condições + `gems`/`junk`, portal `1×2` estilo End, escadas/`mine_ladder_hole`, `escape_rope`, elevador manual, `/hf mine`, 4 criaturas sombrias + drops/invocadores + modelos 3D MIT isolados, acampamento do Brandon + `chests/miner.json` + placa, 71 PNGs MIT) |
| **Fishing / Cooking** | `fishing/` (19), `cooking/` (45) | *(descartados)* | **Descartados do núcleo (06/12/2026) → Fase 4** |

## Pendências Abertas Reais
- **Cenário 8 (espelho cliente de ouro e aniversário):** **HUD de ouro e aniversário validado manualmente pelo responsável em 23/12/2026 sem vazamento.** A prova técnica via JDB sem HUD ocorreu na 21-E ([registro](archive/fatia-21-e-validacao-integrada.md)). Mantém-se atenção a menus/telas futuros que exibam esses dados e ainda não tenham sido validados em 2 clientes simultâneos.
- **Validações manuais pendentes:** Fatia 24.5, ajuste de rodapé pós-30, reteste pós-revisão de recompensas/falas da Fatia 31, complemento pós-35 (`shop_festival_closed`) e **Fatia 48-C**. *(Fatias 25, 45.1, 46-A, 46-B, 46-C, 47-A completa com `TreeTasks`, 47-B, **48-A**, **48-B**, **49-A**, **49-B1**, **49-B2**, **49-C**, **49-D**, **50-A** e **50-B** confirmadas aprovadas pelo responsável em 23–30/12/2026.)*
- **`UI.0.x` pausada até a Fatia 53:** alterações de `UI.0.1–UI.0.1.3` em `CalendarScreen` permanecem aguardando validação/conclusão na Fatia 53 *(antiga 51)*; sprites de rascunho foram movidos para `ui-staging/` (fora do JAR); `edge_{left,right,bottom}` seguem preservados até revisão na Fatia 53.
- **Conferência de paridade planejada:** revisar item-a-item os 20 JSONs de `gift_preferences/*.json` contra os `Gifts*.java` originais em tarefa futura.
- **Ideia registrada (NÃO implementada):** textura extra `cabbage_5.png` adicionada manualmente pelo responsável (ideia de plantas deixarem base morta ao morrer — não aprovada nem em escopo).
- **Referência externa:** `reference/piscary-1.16.5-pirate-treasure/` fora de escopo até autorização explícita.

## Decisões Vigentes do Responsável
- **30/12/2026 (Aceite da Fatia 50-B + polimentos adiados):** aprovada a **Fatia 50-B** em 30/12/2026. Adiados para **Fase 4 / polimento e desmembramento**: entrega de papel físico consumível pelos NPCs cujos diálogos mencionam entregar notas (clicar com botão direito ensina as notas no Livro de Estatísticas; se já aprendidas, consome o item e avisa que já foram lidas). Adiado para polimento de UI/diálogos (**Fatia 53 / Fase 4**): revisão de rótulos de horário/diálogos de NPCs (ex.: adaptar `"Quando abre a loja?"` no Danieru para horário de funcionamento da forja e ajustes análogos em outros NPCs).
- **29/12/2026 (Aceite da Fatia 50-A + `HfCommonConfig`):** aprovada a **Fatia 50-A** após ajustes pós-teste: adicionado `HfCommonConfig` (`harvestfestival-common.toml`, `[tools].smashDropLocation` com `ANCHOR` padrão, `PLAYER` e `BLOCK`), correção de itens fantasmas no Inventário Criativo (`ScreenEvent.Opening` → `broadcastChanges()`), efeito `harvestfestival:cursed` ajustado para `205/200` ticks sem piscar e com atualização imediata de nível, `/hf tool` usando `getPlayerOrException()` e padronização de traduções `pt_br`.
- **28/12/2026 (Aceite da Fatia 49-C + velocidades das criaturas sombrias):** aprovado rebalancear `MOVEMENT_SPEED` / `MELEE_SPEED` (`dark_chick` `0.25/1.15`, `dark_chicken` `0.23/1.10`, `dark_sheep` `0.21/1.10`, `dark_cow` `0.20/1.05`) após teste manual indicar lentidão excessiva e patas da vaca quase imóveis (efeito `speed²` + multiplicadores `< 1.0` do 1.12.2); **Fatia 49-C aceita em 28/12/2026**.
- **28/12/2026 (Aceite da Fatia 49-B1 e da Fatia 49-B2):** aprovadas as Fatias 49-B1 e 49-B2 (`MiningDaily`, 8 condições de loot + `gems.json`/`junk.json`, elevador manual `mine_elevator`/`elevator_cable`, nota `elevator`, 65 PNGs MIT e aba `mining` com 45 entradas).
- **28/12/2026 (Portal da mina `1×2` estilo Portal do End):** aprovado substituir o portal `3×2` de 36 variantes por vão vertical `1×2` atravessável (`Shapes.empty()`) com moldura/fundo editáveis em `mining_hill.json`, usando `BlockEntityRenderer` + shader próprio em 3 modos (Overworld ultra-escuro, interno abissal e saída branco brilhante luz `15`), removendo as 18 texturas e 19 modelos legados.
- **28/12/2026 (Aceite da Fatia 49-A + recorte `49-B1`/`49-B2`):** aprovada a Fatia 49-A e dividida a 49-B em `49-B1` (dimensão `harvestfestival:mine`, portais, escadas, `mine_ladder_hole`, `escape_rope` e `/hf mine`, entregue em 28/12/2026) e `49-B2` (`MiningDaily`, 8 condições de loot + `gems.json`/`junk.json`, elevador manual e nota `elevator`).
- **28/12/2026 (Hitboxes escalonadas Opção B):** aprovada `VoxelShape` escalonada (2–3 caixas via `Shapes.or(...).optimize()`) em todos os **12 nós da mina** (`OreNodeType` + `OreRockBlock` com `variant=0..4` determinística) e nas **6 rochas de campo** (`FieldResources`: `stone_*`, `boulder_*`), com `getCollisionShape == getShape` (permitindo *step-up* natural nas pedras baixas `≤ 9.5 px` e mantendo `ANIMAL_COLLISION_SHAPE` para `Animal`).
- **27/12/2026 (Revisão do Escopo da Mina — Fatias 49–53):**
  - **Restaurada a dimensão de mineração original (modernizada para MC 26.2 / NeoForge)** e os **animais sombrios (`EntityDark*`)** no núcleo do port, substituindo o plano de minérios no Overworld (`harvestfestival.minerals` → **`harvestfestival.mining`** + `.client`, `.command`).
  - **Materiais (`49-A`):** abordagem que adicione o mínimo de itens novos, reaproveitando ao máximo equivalentes vanilla (`copper_ingot`, `gold_ingot`, `diamond`, `emerald`, `amethyst_shard` via tags `#c:*`).
  - **Elevador (`49-B`):** manter apenas o elevador manual (`ELEVATOR_CABLE` após `adamantite`, fiel ao original; sem checkpoints automáticos).
  - **Pedra-Mãe / Geodos / Jazidas especiais:** adiados para pós-port, após a separação física em módulos isolados (Nível 3).
  - **Renumeramento aprovado:** **`49-A/B/C/D`** (base/nós + dimensão/portal/regen + animais sombrios + lojas/missões da mina) → **`50-A/B`** (tiers `cursed`/`blessed`/`mythic` + Ferreiro/Padre) → **`51-A/B/C`** (Correio, Quadro/recorrentes/travas de lojas e Avanços) → **`52-A/B/C`** (Festivais) → **`53`** (UI geral / `UI.0.x` / placeholders) → **Fase 4** → **Pós-port**.
- **27/12/2026 (Fechamento 48-B + Entrega Fatia 48-C):**
  - **Aceite da Fatia 48-B** registrado em 27/12/2026, após ajuste final das partículas de quebra dos 4 blocos de manejo (`BlockContentBreakParticle` amostrando a região UV opaca exata exibida no bloco; vazios emitem somente madeira).
  - **Fatia 48-C entregue em 27/12/2026:** lojas `barn.json` (`15`) e `poultry.json` (`9`) com compra de animais vivos via `OfferKind.ENTITY` + `ShopTransactions.EntityPurchaseHandler` (sem nova aresta no DAG); integração `BasketContract.tryAutoStore` na tosquia (`HfSheepEntity` e ovelha vanilla domesticada); 5 notas de animais (`care_cows`, `care_sheep`, `care_chickens`, `care_happiness`, `care_stress`); e `PageAnimals` como sub-aba em `Relações` no `StatsBookScreen`.
- **27/12/2026 (Revisão pós-teste de vacas da Fatia 48-B):**
  - Bloquear reprodução vanilla em animais vanilla domesticados (reprodução apenas via Poção Milagrosa / Incubadora; selvagens continuam normais).
  - `TroughBlock` reestruturado em `multipart` (`NORTH`/`EAST`/`SOUTH`/`WEST`/`FILL_LEVEL`, `13` modelos modulares sem sobreposição e `11` legados removidos, `VoxelShape` de `16` estados) com suporte a **conexão em L** (até `3` blocos, ponte entre duas pontas e split BFS seguro ao quebrar master/meio/quina — aprovado em 27/12/2026).
  - Hitbox da vaca HF ajustada de `1.4×1.4` para **`0.9×1.4`** adulto / **`0.45×0.7`** bezerro (`AnimalContent.COW` + `HfCowEntity`).
  - Auditoria complementar (27/12/2026): sync S→C (`getUpdateTag`/`getUpdatePacket`/`sendBlockUpdated` + `canFill`/`canInsertEgg`) nos 4 `BlockEntity`s, split de cocho ao quebrar o bloco central, drop do ovo ao quebrar ninho, `getPickResult()` nas 3 entidades HF, `ChickenLayEggGoal`, `MilkerItem.releaseUsing` e novo `CarriedPoultry`/`CarriedPoultryPayload` sem mixin (contornando `EntityTypes.PLAYER.noSave()` no MC 26.2).
  - Nova tag `#harvestfestival:animal_edible_grass` incluindo gramas verdes e secas vanilla (`short_grass`, `tall_grass`, `short_dry_grass`, `tall_dry_grass`), excluindo `harvestfestival:grass` plantada.
  - Restaurados corações de exposição ao sol apenas para animais saudáveis e feedback direto (corações + `GENERIC_EAT` / partículas de quebra) ao comer em cocho/comedouro/pasto.
- **26/12/2026 (Fatia 48-B — Ferramentas, Petiscos, Blocos, Gestação/Incubação e IA + aceite da 48-A):**
  - Aceite da **Fatia 48-A** registrado em 26/12/2026 (após correções do crash ao posicionar ovelha HF, tosquia da ovelha vanilla domesticada, corações espontâneos em animais sem comida/doentes e altura de bebês/galinhas).
  - Mecânicas da 48-B aplicam-se uniformemente a animais HF e vanilla domesticados (`ranch_tag`).
  - `daysPregnant` incrementado 1×/dia (duração exata de `7` dias); `TroughBlock` usa `FILL_LEVEL` `0..3` com modelos baked sem `SpecialRenderer`; `AnimalDailyUpdates` usa `ChunkEvent.Load`/`Unload` sem force-load em 3 fases (`PRE` → `MAIN` → `POST`); `chicken_feed` `1G`; aba `ANIMALS` com **26 entradas**.
- **26/12/2026 (Fatia 48-A — Base de Animais, `Sizeable`, `ranch_tag` e 4 Abas Criativas + aceite da 47-B):**
  - Aceite da **Fatia 47-B** (5 `BlockNature`, Coleta Diária Sazonal Modo A e Cesta `harvestfestival:basket`) registrado em 26/12/2026.
  - **A1 + A3 (HF + Vanilla):** coexistência normal de animais vanilla (`CAN_SPAWN = true`); entidades HF (`cow`, `sheep`, `chicken`) com **3 modelos 3D customizados MIT + 7 texturas originais**; novo item `harvestfestival:ranch_tag` (receita `paper` + `string`) domestica animais vanilla elegíveis (`#harvestfestival:domesticatable/{cow,sheep,chicken}`) para participarem de `AnimalStats`, carinho, alimentação e ciclo diário.
  - **A2 + A4 (`Sizeable`):** **3 itens únicos** (`egg`, `milk`, `wool`) usando `DataComponent` `harvestfestival:size` (`SizeableSize`: `SMALL`/`MEDIUM`/`LARGE`, padrão `SMALL`); `mayonnaise` omitido (Fase 4 / culinária); `egg` (`3/4/5`, sat. `0.8F`) e `milk` (`2/3/4`, sat. `0.6F`) comestíveis; `wool` não comestível.
  - **A5 (Abas Criativas):** reorganização em **4 abas** (`seeds` 25, `tools_and_blocks` 33, `farming` 47, `animals` 13), removendo a ocultação em `SEARCH_TAB_ONLY`.
- **26/12/2026 (Fatia 47-B — Coleta Diária Sazonal, `BlockNature` e Cesta + aceite de `TreeTasks`):**
  - Aceite da **Fatia 47-A completa** (incluindo o complemento `TreeTasks` exclusivo do Machado HF) registrado em 26/12/2026.
  - **Cesta (`harvestfestival:basket`):** solução moderna idiomática em `harvestfestival.shipping` (+ `BasketScreen` em `.client`) sem `EntityBasket` sobre a cabeça: item/bloco (`DataComponents.CONTAINER` + `BaseContainerBlockEntity`), GUI 27 slots com textura MIT `basket.png`, coleta automática de itens enviáveis (inclusive parcial), colheita 1×3 de cultivos via `BasketContract` em `core`, e clique direito com a Cesta na Caixa de Remessas para descarregar tudo.
  - **Aquisição da Cesta:** adicionada na loja do Yulif (`carpenter.json`) por `5000G` (com nota `harvestfestival:shipping`), compensando o descarte de culinária para a Fase 4 (no original só existia na barraca do Festival de Culinária).
  - **`BlockNature`:** 5 variantes (`matsutake` `350G`, `bamboo` `50G`, `mint` `20G`, `chamomile` `30G`, `lavender` `40G`) **não comestíveis diretamente** (fiel ao original), com preços JSON, tags/preferências de presente e texturas MIT.
  - **Coleta Diária Sazonal (Modo A aprovado em 26/12/2026) e Aba Criativa:** `GatheringRegistry` + `GatheringSavedData` + `GatheringDaily` em `harvestfestival.gathering` com população persistente (sem force-load, raio `48..256`, `max_active=256`, `daily_spawns=24`, `max_per_chunk=4`, `seasonal_max_age_days=10` só para flora sazonal, madeira/pedra permanentes até coleta, limpeza fora de estação na troca de estação e idempotente por ciclo); `basket` após `shipping_box` e 5 `BlockNature` após as 6 flores em `TOOLS_AND_BLOCKS` (**57 itens visíveis**). Cesta validada manualmente pelo responsável em 26/12/2026.
- **25/12/2026 (Fatia 47-A — Machado, Martelo, `ISmashable` e folhas):**
  - Aceite da Fatia **46-C** registrado pelo responsável em 25/12/2026.
  - 5 tiers atuais (`basic`..`mystril`) sem carga/descarga (fiel a `ItemToolSmashing`), IDs `axe`/`hammer` + `_copper.._mystril`; `cursed`/`blessed`/`mythic` fora de escopo até a Fatia 50-A *(antiga 49-B)*.
  - **Fatia 47-A aprovada pelo responsável em 25/12/2026** após todos os testes manuais.
  - **`TreeTasks` reativado exclusivamente para Machados HF (`AxeItem`)** (revisão de 25/12/2026): derrubada em `7/6/5/4/3` golpes de `basic` a `mystril` (agachar corta 1 tora normalmente), sem afetar machados vanilla; árvores frutíferas maduras HF seguem o mesmo comportamento das árvores vanilla (`#minecraft:logs` + `#minecraft:leaves`). *(Substitui a decisão anterior de remover `TreeTasks`.)*
  - `FruitLeavesBlock` migrado para `extends LeavesBlock` + `data/minecraft/tags/item/leaves.json` para compatibilidade com mods de Fast Leaf Decay (ex.: Poppy Leaves).
  - Modo Criativo alinhado à Foice (Fatias 23/25): *jump-smash* e mineração 3D do Martelo aplicam área sem drops/nível/durabilidade/esforço; quebra normal sem pular quebra apenas o centro.
  - Ferramentas vanilla nos 12 `FieldResourceBlock` dropam o próprio bloco; somente Machado/Martelo HF com tier >= mínimo acionam `SmashableContract` (`oak_log` 1/2/6/3/4/12, `stone` 1/2/4/3/6/12). 10 ferramentas após `sickle_mystril` (**51 itens visíveis**).
- **25/12/2026 (Fatia 46-C — Estufa):**
  - Detecção estilo Serene Seasons ampliada: bloco `#harvestfestival:greenhouse_glass` na coluna `y + 1 .. y + 16`, sem bloco opaco intermediário (com pass-through de tronco/folhas para árvores frutíferas), com céu livre acima do vidro **ou** luz artificial (`LightLayer.BLOCK`) `>= 9` (permitindo estufas subterrâneas/multi-andar iluminadas).
  - Apenas a tag `data/harvestfestival/tags/block/greenhouse_glass.json` populada com os 18 vidros vanilla + `#c:glass_blocks` opcional (`required: false`), sem bloco/item novo.
  - Estufa restrita a dimensões com estação (`agriculturalSeason != null`); Nether/End permanecem sem proteção de estufa.
  - Estufa cobre também árvores frutíferas (crescimento no inverno, frutificação fora de estação sob cobertura e preservação de frutos na limpeza diária).
  - Aceite da Fatia **46-B** registrado pelo responsável em 25/12/2026.
- **24/12/2026 (Fatia 46-B):**
  - Manter `ticks_per_day` fixo em `24000` nesta fatia.
  - Usar campo único `days_per_season` (padrão `30`, faixa `30..3000`, opcional/retrocompatível) em `data/harvestfestival/calendar/clock.json`.
  - Unificar `trees_grow_daily`, `enable_bonemeal` e `seasonal_bonemeal` dos cultivos comuns em `data/harvestfestival/orchard/settings.json` (sem criar `crop_settings/growth.json`), com todos os 4 campos opcionais e independentes.
  - Escalonar proporcionalmente festivais, aniversários (NPCs/jogador) e Natal para `days_per_season` (`1→1`, `30→days_per_season`).
- **23/12/2026 (Pós-auditoria / Fatia 45.1):**
  - Remover `accepts_shipping_items` da Jenni (`general.json` só vende; venda geral volta a ser pela Caixa de Remessas).
  - Água da Deusa fiel ao original: apenas com Deusa ausente um item invoca, conta como presente diário (se elegível) e descarta a pilha inteira; com ela presente, nada acontece.
  - Manter as novas texturas de bloco `*_fruit.png` e recalcular as hitboxes em `TreeFruitBlock` para `FruitSupportTest` passar.
  - Remover `deliver_logs`/`deliver_stone`/`deliver_turnips` (ficam para o Quadro na Fatia 50), unificar `meet_yulif`/`meet_jade` com `tutorial_carpenter`/`tutorial_crops` e remover `+250 RP` inventado das missões `meet_*`.
  - Alinhar `trade_seeds` às regras de `QuestFlowerTrader` (sem inverno, cota 10/5 dias, desativa após `meet_jenni`, 1/30 semente tutorial).
  - Restaurar `harvestfestival:calendar` em `clockmaker.json` e `meet_tiberius.json`, `hay_block` (900G) e travas de ano/edifício/missão nas lojas.
  - Manter casamento/Pena Azul (exceção aprovada ao limite 0.6.x), `chat_theme` (a ampliar para os demais NPCs) e `NpcDialogueCamera`.
  - Pausar `UI.0.x` até a Fatia 53 *(antiga 51)*; packs de sprites não utilizados movidos para `ui-staging/` (fora do JAR); `sssss` e `npc/test_example.json` removidos.
  - Pasta `textures/item-bkp/` removida pelo próprio responsável (uso de Git/original).
  - Não criar teste automatizado de higiene de recursos; manter testes unitários únicos de árvore Brigadier para os 4 comandos.
- **13/12/2026 (Arquitetura):** fronteiras modulares Nível 1/2/3 em DAG (`ArchitectureBoundaryTest`), `economy` separado de `shipping`, mixins por sistema.
- **06/12/2026 (Escopo):** descartados do núcleo pesca, culinária, dimensão de mineração *(reintegrada com animais sombrios em 27/12/2026)* e `MobHandler` (substituídos por integrações na Fase 4: Farmer's Delight + Hands-On Delight, Starcatcher + Hands-On Fishing, MrCrayfish Furniture Refurbished, Serene Seasons); aprovados `knowledge`, `buildings`, `gathering`, `animals`, `minerals` *(renomeado para `mining` em 27/12/2026)*, fuga/dano em NPCs, fundação automática, calendário configurável e Estufa (`#harvestfestival:greenhouse_glass`).
- **05/12/2026 (Ambiente):** não controlar aplicativos nem rodar `runClient`/sessões manuais no PC sem solicitação explícita.
- **13–14/11/2026 (Padrões):** todo item novo com textura original; destino criativo explícito; alimentação conjunta adiada para Fatia 46-A; prompts curtos e direcionados; roteiros manuais **detalhados somente na resposta final**.
- **08/11/2026 (Remessas):** jogador offline na virada recebe na próxima virada conectado.
- **30/10/2026 (Base):** MC 26.2 / NeoForge 26.2.0.93, branch `1.12.2-0.6.X` (MIT), mod único, data-driven/tags, sem commits Git pelo agente.
