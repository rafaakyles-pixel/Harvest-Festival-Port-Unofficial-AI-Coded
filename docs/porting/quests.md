# Missões e diálogos condicionados (`harvestfestival.quests` — Fatia 31)

## Estado e recorte implementado

- **Fatia 31 (aprovada pelo responsável em 06/12/2026 após ajuste de UX e revisão de recompensas/falas):** motor data-driven de missões recarregável via `/reload` (`QuestRegistry` em `data/harvestfestival/quests/`), persistência por jogador (`PlayerQuests` / `QuestProgressData`, attachment `harvestfestival:quests` com `copyOnDeath()` e sincronização isolada ao titular via `OwnerAttachmentSync`), regras puras de elegibilidade/prioridade/consumo atômico (`QuestEngine`), ações autoritativas cliente → servidor (`QuestActionPayload` / `QuestNetwork` / `QuestActions`), comandos administrativos (`QuestCommands`: `/hf quest [player] list | complete <id> | revoke <id> | purge`), integração nos NPCs (`DialogueEntry` com `requires_quest`/`requires_not_quest`, `OpenNpcChatPayload` ampliado para 17 campos, botão de missão em `NpcChatScreen` com tooltip do título e pré-visualização local da fala `start` antes de exibir `Aceitar Missão`), integração nas lojas (`requires_quest` em `ShopHours.OpeningWindow` e `ShopListing`), ativação de `harvestfestival.npc.jenni.shop.wednesday` e catálogo inicial fechado de 11 missões.
- **Fatia 39-B (15–16/12/2026):** adicionado o campo opcional `notes` (`List<Identifier>`) em `QuestDefinition.Reward` e entrega automática via `PlayerTracking.learnNotes` em `QuestActions.grantRewards` (`grantNoteRewards`), populado em `meet_jenni` (`harvestfestival:supermarket`) e na 12ª missão `meet_jade` (`jade`, requer `meet_yulif`, entrega ferramentas básicas + `3× turnip_seeds` + `250` RP + notas `farming` e `sickle`, com o tutorial multi-etapa adiado para a Fatia 45). Adicionado também o campo booleano opcional `real_quest` (padrão `true`) em `QuestDefinition`, definido como `false` nos 7 JSONs de apresentação (`meet_*.json`) para ocultá-las da sub-aba `Concluídas` do Livro de Estatísticas preservando o progresso/dependências em `PlayerQuests`.
- **Fora de escopo:** bloco/GUI `BlockQuestBoard`, missões dependentes de sistemas ainda não portados (animais, culinária, pesca, mineração, construções/edifícios, festivais, melhoria/reparo/bênção de ferramentas) e polimento visual de telas (adiado por decisão do responsável para fatia dedicada de UI).

## Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/` e `lang/en_US.lang` / `pt_BR.lang` (cp1252) (sem execução do jogo original):

| Fonte | Comportamento comprovado / consequência |
| --- | --- |
| `quests/Quests.java`, `quests/base/QuestMeeting.java`, `quests/town/friendship/QuestWednesday.java`, `QuestSprinkler.java`, `quests/player/friendship/QuestJenni15KWednesday.java`, `QuestYulif15KSprinkler.java`, `quests/base/QuestFriendshipStore.java` | No original, `JENNI_15K` (`friendship.jenni.wednesday`, `15000` RP) desbloqueia `OPEN_WEDNESDAYS` (`shop.wednesday`) e entrega 2 sementes sazonais; `YULIF_15K` (`friendship.yulif.sprinkler`, `15000` RP) desbloqueia `SELL_SPRINKLER` (`item.sprinkler`) e entrega 1 aspersor de ferro. |
| `shops/HFShops.java`, `npcs/greeting/GreetingSupermarket.java` | `SUPERMARKET` abre às quartas (`9000..17000`) quando `OPEN_WEDNESDAYS` está concluída, alternando a fala do relógio de `jenni.shop` para `jenni.shop.wednesday`; `CARPENTER` lista `Sprinkler.IRON` apenas quando `SELL_SPRINKLER` está concluída. |
| `quests/data/QuestData.java`, `QuestDataServer.java`, `quests/town/tasks/QuestCollectCrops.java`, `QuestCollectWoodStone.java`, `quests/command/Command*Quest*.java` | Progresso mantém conjuntos `current` (ativas) e `finished` (concluídas), entrega de itens consome do inventário do jogador antes de concluir e premiar (ouro, afinidade e itens com drop no chão se inventário cheio), e comandos `/hf` oferecem `list`, `complete`, `revoke` e `purge` no nível OP 2 (`LEVEL_GAMEMASTERS`). |

## Catálogo inicial populado (`data/harvestfestival/quests/`)

| ID (`harvestfestival:*`) | NPC | Tipo / Requisito | Recompensa |
| --- | --- | --- | --- |
| `meet_jenni` | `jenni` | `talk` | `250` RP, `4× harvestfestival:cucumber_seeds`, nota `supermarket` |
| `meet_yulif` | `yulif` | `talk` | `250` RP |
| `meet_jade` | `jade` | `talk`, `meet_yulif` | `250` RP, `hoe`, `watering_can`, `sickle`, `3× turnip_seeds`, notas `farming` + `sickle` |
| `meet_brandon` | `brandon` | `talk` | `250` RP |
| `meet_tiberius` | `tiberius` | `talk` | `250` RP, `1× minecraft:clock` |
| `meet_jim` | `jim` | `talk` | `250` RP |
| `meet_ashlee` | `ashlee` | `talk` | `250` RP |
| `open_wednesdays` | `jenni` | `talk`, `meet_jenni`, `15000` RP | `2× harvestfestival:cabbage_seeds` |
| `sell_sprinkler` | `yulif` | `talk`, `meet_yulif`, `15000` RP | `1× harvestfestival:iron_sprinkler` |
| `deliver_turnips` | `katlin` | `deliver` (`5× #c:crops/turnip`) | `600G`, `1500` RP |
| `deliver_logs` | `yulif` | `deliver` (`16× #minecraft:logs`), `meet_yulif` | `320G`, `1500` RP |
| `deliver_stone` | `brandon` | `deliver` (`32× minecraft:cobblestone`), `meet_brandon` | `400G`, `1500` RP |

## Formato JSON, persistência e API pública

- **Definição JSON (`QuestDefinition`):** `id`, `npc`, `title_key` (opcional, padrão `<ns>.quest.<path>.title`), `requires_quests` (lista opcional), `min_relationship` (`0..50000`, padrão `0`), `objective` (`type`: `"talk"` ou `"deliver"`, `item` literal ou `#tag` + `count` `1..640` apenas para `"deliver"`), `dialogues` (`start` e `reminder` opcionais não vazios, `complete` obrigatório), `reward` (`gold >= 0`, `relationship` `0..50000`, `items` `[{item, count 1..64}]`, `notes` lista opcional de IDs de notas) e `real_quest` (booleano opcional, padrão `true`; `false` nas apresentações `meet_*.json`). Mantido construtor auxiliar de 8 argumentos (`realQuest = true`).
- **Persistência (`QuestProgressData` + `PlayerQuests`):** record imutável `(Set<Identifier> active, Set<Identifier> completed)` com invariante disjunto (ID concluído é removido de `active`), `MAP_CODEC`/`STREAM_CODEC` e attachment `harvestfestival:quests` com `copyOnDeath()` e `OwnerAttachmentSync` (registrado via `OwnerAttachmentSync.registerForRefresh` para reenvio ao titular em login, respawn e troca de dimensão).
- **Motor e protocolo (`QuestRegistry`, `QuestEngine`, `QuestActionPayload`, `QuestActions`, `QuestCommands`):**
  - `QuestRegistry.INSTANCE` (`SimplePreparableReloadListener`, registrado em `AddServerReloadListenersEvent`): rejeita JSON inválido ou `id` duplicado com aviso sem descartar arquivos válidos.
  - `QuestEngine.selectOffer`: prioriza ativa pronta (`TALK` ou `DELIVER` com itens suficientes) > elegível `TALK` > elegível `DELIVER` (`ACCEPT`) > ativa `DELIVER` sem itens (`REMINDER`).
  - `QuestActions.handle`: valida não espectador, `HfNpcEntity` viva a `<= 8` blocos (`64.0D` quadrática), pertencimento da missão ao NPC, consumo atômico no inventário principal + hotbar + mão secundária (slots `0..35` e `Inventory.SLOT_OFFHAND`, sem tocar armadura, com `inventory.setChanged()` e `inventoryMenu.broadcastChanges()`) e entrega recompensas (`PlayerGold.add`, `PlayerRelationships.addPoints` e `Player.addItem` com fallback `Player.drop`), respondendo via `HfNpcEntity.sendChatWithContext`.
  - `QuestCommands`: `/hf quest [player] list | complete <id> | revoke <id> | purge`, permissão `LEVEL_GAMEMASTERS` e chaves em `en_us.json` / `pt_br.json`.

## APIs verificadas nos fontes 26.2 / NeoForge 26.2.0.93

- `Inventory.INVENTORY_SIZE` (`36`), `Inventory.SLOT_OFFHAND` (`40`), `Inventory#getItem`/`removeItem`/`setChanged`, `AbstractContainerMenu#broadcastChanges`, `DataComponentMap#builder` / `DataComponents.MAX_STACK_SIZE` (em testes unitários), `CopyOnWriteArrayList`, `Button.Builder#tooltip` e `Tooltip#create`. Demais APIs de attachments, rede e comandos reutilizam verificações registradas em [Jogador](jogador.md), [NPCs](npcs.md) e [Lojas](shops.md).

## Divergências registradas em relação ao original

1. Missões definidas declarativamente em JSON recarregável (`data/harvestfestival/quests/*.json`) em vez de subclasses Java (`@HFQuest`), sem `QuestManager` por cidade ou dummy town quests (`QuestWednesday`/`QuestSprinkler`): as próprias missões por jogador (`harvestfestival:open_wednesdays` e `harvestfestival:sell_sprinkler`) condicionam falas, horários e listagens.
2. Aceite, lembrete e conclusão de missões ocorrem por botão explícito em `NpcChatScreen` com payload autoritativo `QuestActionPayload` (validando distância `<= 8` blocos no servidor), em vez de scripts por etapa/fechamento de chat e sem `BlockQuestBoard` nesta fatia.
3. Progresso armazenado por jogador no attachment `harvestfestival:quests` (`active` + `completed` disjuntos) com `copyOnDeath()` e sincronização ao titular via `OwnerAttachmentSync`, sem distinguir missões de cidade (`TargetType.TOWN`) nesta fatia.
4. `open_wednesdays` concede recompensa fixa de `2× harvestfestival:cabbage_seeds` (em vez de variar entre `pineapple`/`green_pepper`/`cabbage` por estação), sem alteração de placa em construção (`buildings` fora de escopo), e os pedidos de entrega (`deliver_turnips`, `deliver_logs`, `deliver_stone`) são missões únicas diretas pelos NPCs (`katlin`, `yulif`, `brandon`) com recompensas em ouro/RP em vez de missões diárias aleatórias no quadro da cidade.
5. `consumeItems` verifica e consome itens em todo o inventário principal, hotbar e mão secundária (`0..35` e `SLOT_OFFHAND`), em vez de exigir o stack na mão segurada como nas tarefas diárias originais.

## Validação e limitações

- **Automatizada (fatia 31):**
  - `QuestRegistryTest` (2 testes novos): carga dos 11 JSONs reais com validação de NPCs, pré-requisitos, traduções `en_us`/`pt_br`, nomes padronizados e invariante de recompensa × texto; rejeição isolada de JSON inválido/duplicado.
  - `PlayerQuestsTest` (4 testes novos): padrão vazio/NBT ausente, round-trip `CODEC`/NBT comprimido e invariante disjunto, isolamento entre titulares + `copyOnDeath`, e `STREAM_CODEC` de `QuestProgressData` e `QuestActionPayload`.
  - `QuestEngineTest` (3 testes novos): elegibilidade/limiares (`14999` vs `15000`), prioridade e transições de estado, e `ItemMatcher` + consumo atômico em múltiplos stacks.
  - `OwnerAttachmentSyncTest` (+1 teste novo, 4 ao todo), `NpcRegistryTest` (+1 teste novo e atualização para 17 campos, 12 ao todo), `ShopHoursTest` (+1 teste novo, 3 ao todo), `ShopRegistryTest` (asserções de `requires_quest`, 2 ao todo) e `ShopTransactionsTest` (+1 teste novo, 4 ao todo).
  - Suíte total via `.\gradlew.bat build test --rerun`: **439 testes efetivamente executados** (13 novos na fatia 31), 0 falhas, 0 erros, 0 ignorados.
- **Limitações:** `runClient`, servidor dedicado, fluxo completo em mundo vivo (aceite/entrega/conclusão com `HfNpcEntity`, atualização imediata de loja/diálogo, `/hf quest` e `/reload` em sessão ativa) e cenário 8 não foram executados pelo agente; permanecem para validação manual.
