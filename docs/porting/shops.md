# Lojas e comércio (`harvestfestival.shops` / `harvestfestival.shops.client` — Fatias 30, 31, 33 e 35)

## Estado e recorte implementado

- **Fatia 30 (aprovada em 06/12/2026; ajuste de rodapé pós-30 aprovado em 06/12/2026):** sistema data-driven de lojas recarregável via `/reload` (`ShopRegistry`), horários semanais (`ShopHours`), listagens com filtro sazonal e estoque diário opcional (`ShopListing`), controle persistente de estoque diário (`ShopStockData`, resetado em `NewDayEvent`), compra autoritativa no servidor (`ShopTransactions` + `PlayerGold`), protocolo de rede (`RequestOpenShopPayload`, `OpenShopPayload`, `PurchaseShopItemPayload`), integração no diálogo dos NPCs (`OpenNpcChatPayload` / `HfNpcEntity` / `NpcChatScreen`), tela de loja `NpcShopScreen` (com dica de rodapé `"Shift + Comprar: 10 unidades"` / `"Shift + Buy: 10 units"` e `clipToWidth`) e 6 lojas populadas em `data/harvestfestival/shops/`.
- **Fatia 31 (implementada em 06/12/2026):** suporte opcional a `requires_quest` em `ShopHours.OpeningWindow` e `ShopListing`, aplicado à abertura de quarta-feira da `jenni` (`general.json`, `9000..17000`, `harvestfestival:open_wednesdays`) e ao `iron_sprinkler` do `yulif` (`carpenter.json`, `harvestfestival:sell_sprinkler`).
- **Fatia 33 (implementada em 06/12/2026):** suporte opcional a `requires_marriage_eligible` em `ShopListing` (`RejectionReason.MARRIAGE_ELIGIBILITY_REQUIRED` em `ShopTransactions`), aplicado à oferta `blue_feather` (`harvestfestival:blue_feather`, `1000G`, `stock: 1`) em `general.json`, liberada quando o jogador possui ao menos 1 NPC casável (`marriage_candidate: true`) com `>= 50_000` RP.
- **Fatia 35 (aprovada em 06/12/2026; complemento pós-35 na mesma data):** bloqueio das lojas durante festivais com `shops_open = false` (`FestivalDefinition.shopsOpen()` / `FestivalData.getActive(server)`) em `ShopRegistry.isOpen` / `isOpenForNpc`, `ShopTransactions.validatePurchase` / `handleOpenShop` / `handlePurchase` (retornando `SHOP_CLOSED`) e `HfNpcEntity.sendChatWithContext` (exibindo diálogo explicativo `.shop.festival_closed` em `NpcChatScreen` no complemento pós-35).
- **Fatia 39-B (15/12/2026):** adicionado o campo opcional `notes` (`List<Identifier>`) em `ShopListing`, aplicado às 5 sementes de árvore de `general.json` (`harvestfestival:trees`) e à `shipping_box` de `carpenter.json` (`harvestfestival:shipping`); `ShopTransactions.handleOpenShop` ensina `harvestfestival:shops` ao abrir uma loja e `ShopTransactions.handlePurchase` ensina `listing.notes()` após entrega dos itens.
- **Fora de escopo:** itens de sistemas ainda não portados (animais, culinária, pesca, mineração, blueprints de `buildings`, melhoria/reparo/bênção de ferramentas e lojas de festivais), venda de itens pelo jogador em lojas e requisitos de materiais/ano.

## Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/` e `lang/en_US.lang` / `pt_BR.lang` (cp1252) (sem execução do jogo original):

| Fonte | Comportamento comprovado / consequência |
| --- | --- |
| `shops/HFShops.java`, `crops/HFCrops.java`, `cooking/item/ItemIngredients.java` | Define as lojas, horários e preços originais: `general` (`jenni`), `carpenter` (`yulif`), `miner` (`brandon`), `clockmaker` (`tiberius`), `barn` (`jim`), `poultry` (`ashlee`), além de lojas fora de escopo (`cafe`, `kitchen`, `baitshop`, `bloodmage`, `trader` e festivais). `daniel` (Blacksmith) não possui `Shop` na branch 1.12.2-0.6.X (apenas quests de upgrade/reparo); minérios/materiais vanilla pertencem ao `miner` (`brandon`). `SALT` custa `25G`; `general` lista sementes com `seedCost > 0` (exclui `tutorial_turnip`), ferramentas básicas (`500G`/`750G`, estoque `1`) e `minecraft:sugar` (`25G`). |
| `shops/ShopHours.java`, `calendar/CalendarHelper.java` (`isBetween`) | `isBetween` compara `timeOfDay` (`0..23999`) de forma inclusiva (`daytime >= open && daytime <= close`) por `Weekday`. |
| `shops/data/ShopData.java`, `shops/data/ShopInventory.java` | Controla compras diárias por item limitado (`stock > 0`) e reseta contadores de compra na virada do dia (`newDay`). |
| `shops/packet/PacketPurchaseItem.java`, `shops/gui/GuiNPCShop.java`, `shops/purchasable/PurchasableCropSeeds.java` | Valida saldo `stats.getGold() - (cost * amount) >= 0`, debita ouro, entrega itens no inventário (ou dropa quando cheio), filtra sementes pela estação atual e exibe saldo e custo na interface da loja. |
| `shops/purchasable/PurchasableBlueFeather.java`, `shops/HFShops.java` | Oferta comentada de `BLUE_FEATHER` (`1000G`, `stock = 1`) no `SUPERMARKET` (`general`), exigindo `amount == 1` e `isEllegibleToMarry()` (`>= 50_000` RP em algum NPC). |
| `api/npc/NPC.java`, `api/npc/greeting/GreetingShop.java`, `npcs/greeting/GreetingSupermarket.java`, `npcs/NPCHelper.java` | `NPC.setShop` associa `GreetingShop` com tooltip `harvestfestival.npc.tooltip.clock` e texto `<npc>.shop`; o acesso à loja ocorre quando há loja aberta no horário atual. |

## Catálogo inicial populado (`data/harvestfestival/shops/`)

| Arquivo / ID | NPC (`harvestfestival:*`) | Horários (`0..24000`) | Conteúdo já portado incluído |
| --- | --- | --- | --- |
| `general.json` (`harvestfestival:general`) | `jenni` | Seg/Ter/Qui/Sex `9000..17000`; Qua `9000..17000` (`open_wednesdays`); Sáb `11000..15000` | 19 sementes de cultivos HF com `seedCost > 0` (por estação) + 5 sementes de árvores frutíferas (`banana`/`orange`/`peach` verão; `apple`/`grape` outono) + `hoe` (`500`, estoque 1), `sickle` (`500`, estoque 1), `watering_can` (`750`, estoque 1), `minecraft:sugar` (`25`) e `harvestfestival:blue_feather` (`1000`, estoque 1, `requires_marriage_eligible: true`). |
| `carpenter.json` (`harvestfestival:carpenter`) | `yulif` | Dom–Sex `9000..17500` | `minecraft:oak_log` (`10`), `minecraft:stone` (`20`), `harvestfestival:shipping_box` (`80`), `harvestfestival:old_sprinkler` (`800`), `harvestfestival:iron_sprinkler` (`1500`, requer `sell_sprinkler`). |
| `miner.json` (`harvestfestival:miner`) | `brandon` | Seg–Sáb `11000..16000` | `minecraft:torch` (`40`, estoque 160), `minecraft:coal` (`150`), `minecraft:iron_ingot` (`300`), `minecraft:gold_ingot` (`500`). |
| `clockmaker.json` (`harvestfestival:clockmaker`) | `tiberius` | Seg–Sex `8000..15000` | `minecraft:clock` (`500`), `minecraft:compass` (`150`), `minecraft:map` (`100`). |
| `barn.json` (`harvestfestival:barn`) | `jim` | Seg–Sáb `10000..15000` | `harvestfestival:grass` (`100`), `minecraft:lead` (`150`), `minecraft:name_tag` (`250`), `minecraft:saddle` (`1000`), `minecraft:shears` (`2000`, estoque 1). |
| `poultry.json` (`harvestfestival:poultry`) | `ashlee` | Seg–Sáb `6000..12000` | `minecraft:name_tag` (`250`). |

## Formato JSON, persistência e API pública

- **Definição JSON (`ShopDefinition`):** `id`, `npc`, `name_key` (opcional, padrão `<ns>.shop.<path>`), `hours` (lista não vazia de `{weekday, open, close, requires_quest?}`, `0 <= open <= close <= 24000`) e `listings` (lista não vazia sem `id` duplicado de `{id, item, count (1..64, padrão 1), cost (>= 0), seasons (lista opcional), stock (1..10000 opcional), requires_quest?, requires_marriage_eligible? (padrão false), notes? (lista opcional de notas)}`).
- **Persistência (`ShopStockData`):** `SavedData` no Overworld (`harvestfestival:shop_stock`) salvando `purchased` (`shopId -> listingId -> int`) e `last_reset_cycle` (`long`). `onNewDay(NewDayEvent)` limpa `purchased` de forma idempotente pelo identificador de ciclo `event.getCycle()`.
- **API e rede (`harvestfestival.shops` / `harvestfestival.shops.client`):**
  - `ShopRegistry.INSTANCE` (`SimplePreparableReloadListener`, registrado em `AddServerReloadListenersEvent`, recarregável via `/reload`): `get`, `findByNpc`, `all`, `ids`, `isOpen(ShopDefinition, CalendarDate, long, Predicate<Identifier>, Optional<FestivalDefinition>)`, `isOpenForNpc(..., Predicate<Identifier>, Optional<FestivalDefinition>)`. Rejeita JSON malformado, `id`/`npc` duplicados, `cost < 0`, `stock <= 0` ou faixas horárias inválidas com log de aviso sem descartar arquivos válidos.
  - `ShopTransactions.validatePurchase` / `handleOpenShop` / `handlePurchase`: valida jogador não espectador, entidade `HfNpcEntity` viva a `<= 8` blocos (`64.0D` quadrática), loja aberta para o jogador (`PlayerQuests.isCompleted`) no `CalendarDate.weekday()` / `WorldCalendar.timeOfDay` e sem bloqueio de festival ativo (`FestivalData.getActive(server)` com `shopsOpen == false` retorna `SHOP_CLOSED`), estação em `listing.seasons()`, desbloqueio por missão (`QUEST_REQUIRED`), elegibilidade matrimonial (`MARRIAGE_ELIGIBILITY_REQUIRED` via `RelationshipData.hasMarriageEligibleCandidate(NpcRegistry.INSTANCE::isMarriageCandidate)`), estoque em `ShopStockData`, quantidade `1..64`, ausência de overflow (`Math.multiplyExact`) e saldo via `PlayerGold.get`. Debita via `PlayerGold.add(player, -totalCost)` e entrega via `Player.addItem` com fallback `Player.drop(batch, false)` se o inventário encher, sem perder ouro em falha.
  - Payloads (`ShopNetwork`, canal `"1"`): `RequestOpenShopPayload` (`harvestfestival:request_open_shop`, C→S), `PurchaseShopItemPayload` (`harvestfestival:purchase_shop_item`, C→S) e `OpenShopPayload` + `ShopOfferSnapshot` (`harvestfestival:open_shop`, S→C).
  - Cliente (`NpcShopScreen` + `ShopClient`): exibe título, saldo de ouro, lista rolável (botões `▲`/`▼` e `mouseScrolled`, 6 linhas visíveis), ícone/tooltip vanilla do item, preço, estoque restante, botão Comprar (Shift+clique compra até 10 unidades limitado por estoque/ouro) e atualização em tempo real ao receber `OpenShopPayload`.

## APIs verificadas nos fontes 26.2 / NeoForge 26.2.0.93

- `Minecraft#gui`, `Gui#screen`, `Screen#rebuildWidgets`, `GuiEventListener#mouseScrolled`, `Minecraft#hasShiftDown`, `Font#plainSubstrByWidth`, `GuiGraphicsExtractor#fill`/`outline`/`item`/`itemDecorations`/`setTooltipForNextFrame`, `BuiltInRegistries.ITEM#getOptional`/`getKey`, `Player#addItem`/`drop`, `StreamCodec.of`. Demais APIs de `SavedData` e `SimplePreparableReloadListener` reutilizam verificações já registradas nos contratos de calendário e NPCs.

## Divergências registradas em relação ao original

1. Definições de lojas, horários e listagens em JSON de datapack (`data/harvestfestival/shops/*.json`) recarregáveis via `/reload`, em vez de registro estático Java (`HFShops.java`) e `ShopInventory` acoplado a cidades.
2. Estoque diário global do mundo persistido no `SavedData` do Overworld (`harvestfestival:shop_stock`, idempotente via `NewDayEvent.getCycle()`), em vez de `ShopData` por cidade (`TownDataServer`).
3. Itens do carpinteiro que no original exigiam materiais em madeira/minério (`shipping_box`, `old_sprinkler`, `iron_sprinkler`) e não dependem de `buildings`/`quests` foram convertidos temporariamente para custo exclusivo em ouro (`80G`, `800G`, `1500G`), e compras exigem apenas ouro enquanto o sistema de materiais/quests não existe.
4. Requisitos de abertura de loja por missão inicial (`SpecialRulesQuest`) permanecem removidos para permitir acesso imediato às lojas; `open_wednesdays` (Jenni) e `sell_sprinkler` (Yulif) passaram a ser avaliados por jogador via `PlayerQuests` a partir da fatia 31.
5. Lojas com catálogo ainda fora de escopo (animais, culinária, pesca, magia de sangue, trader, upgrades de ferreiro e lojas de festivais) e venda de itens pelo jogador ao lojista permanecem fora desta fatia; `NpcShopScreen` usa layout nativo limpo do MC 26.2 com rolagem e atalho Shift em vez da textura `shop.png`/`ShopFontRenderer` do 1.12.2.
6. Corrigidas duas divergências do `pt_BR.lang` original nas chaves `harvestfestival.npc.jenni.shop` (que omitia quarta-feira) e `harvestfestival.npc.ashlee.shop` (que dizia `5h às 11h` em vez de `6h às 12h`), e traduzidas `harvestfestival.npc.tooltip.clock` e `harvestfestival.shop.clockmaker` ausentes do `pt_BR.lang` original.
7. `blue_feather` em `general.json` filtra `hasMarriageEligibleCandidate(NpcRegistry.INSTANCE::isMarriageCandidate)` (exige NPC casável com `>= 50_000` RP, ignorando não casáveis) e oculta a oferta na loja até desbloquear, em vez de listá-la com tooltip `LOCKED`/`UNLOCKED` como em `PurchasableBlueFeather` comentado.

## Validação e limitações

- **Automatizada (fatias 30, 31, 33, 35 e pós-35):**
  - `ShopHoursTest` (3 testes ao todo; +1 novo na fatia 31 cobrindo `OpeningWindow` com `requires_quest`).
  - `ShopRegistryTest` (2 testes: carga dos 6 JSONs reais incluindo validação da janela de quarta-feira da Jenni, `iron_sprinkler` no Yulif e `blue_feather` em `general.json`; rejeição segura de JSON inválido/duplicado).
  - `ShopTransactionsTest` (6 testes ao todo; +1 novo na fatia 31 cobrindo `requires_quest`, +1 novo na fatia 33 cobrindo `requires_marriage_eligible` e `MARRIAGE_ELIGIBILITY_REQUIRED`, e +1 novo na fatia 35 cobrindo bloqueio por `shops_open = false` e liberação com `shops_open = true`).
  - `NpcRegistryTest` (15 testes ao todo; +1 novo pós-35 cobrindo diálogos `.shop.festival_closed` e fallback).
  - Suíte total via `.\gradlew.bat build test --rerun`: **461 testes efetivamente executados**, 0 falhas, 0 erros, 0 ignorados.
- **Limitações:** `runClient`, servidor dedicado, validação visual da dica ajustada no rodapé de `NpcShopScreen`, compras com inventário cheio e `/reload` em mundo vivo não foram executados pelo agente; aceite da Fatia 30 informado pelo responsável para a entrega anterior ao ajuste pós-30.
