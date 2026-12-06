# NPCs — base e NPCs iniciais (fatia 24)

## Estado e recorte implementado

Em 05/12/2026, o responsável aprovou substituir o exemplar único da 24 pela **base de NPCs + 4 NPCs iniciais** (`harvestfestival:goddess`, `yulif`, `jade` e `jamie`) com diálogos originais e tela dedicada (`NpcChatScreen`), mantendo a **fatia 25 (foice nas ervas daninhas HF)** logo em seguida.

## Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/` e `lang/en_US.lang` / `pt_BR.lang` (sem execução do jogo original):

| Fonte | Comportamento comprovado / consequência |
| --- | --- |
| `npcs/HFNPCs.java`, `buildings/HFBuildings.java`, `core/handlers/GoddessHandler.java` | Nenhum NPC nasce automaticamente na geração do mundo; `goddess` pode ser invocada sem construção prévia, `yulif` e `jade` pertencem à construção/quest inicial do carpinteiro, e `jamie` à prefeitura. |
| `api/npc/NPC.java` (`getGreeting`), `core/helpers/TextHelper.java` | Saudações gerais (`harvestfestival.npc.<id>.greeting1..N`), botão de previsão do tempo (`GreetingWeather`), além de condicionais de quest, festival, construção, localização, loja, presente e casamento. |
| `npcs/gui/GuiNPCChat.java`, `npcs/gui/GuiNPCBase.java` | Caixa de diálogo paginada (4 linhas/página), textura `chatbox.png`, placeholders `%1$s` (ouro), `%2$s`/`%3$s` (cônjuges), `%4$s` (jogador), `%5$s` (NPC). |
| `npcs/render/RenderNPC.java` | Modelo humanoide (Steve/Alex), escala `0.9375 * height`, deslocamento vertical (`offset`) e texturas `textures/entity/<id>.png`. |

## Arquitetura, formato persistido e APIs verificadas (MC 26.2 / NeoForge 26.2.0.93)

- **Entidade e registro (`harvestfestival.npcs`):** `HfNpcEntity` (estende `PathfinderMob`), registrada em `NpcContent.NPC` (`harvestfestival:npc`) via `DeferredRegister<EntityType<?>>` e `EntityAttributeCreationEvent`. Persistência sem despawn (`setPersistenceRequired()`, `removeWhenFarAway` falso), invulnerável salvo `DamageTypeTags.BYPASSES_INVULNERABILITY`, identificador `NpcId` salvo via `ValueOutput`/`ValueInput` e sincronizado por `SynchedEntityData` junto de textura, `slim`, `height`, `offset` e `isChild`.
- **Definições e diálogos data-driven (`NpcRegistry` / `NpcDefinition`):** `SimplePreparableReloadListener` registrado em `AddServerReloadListenersEvent` lendo `data/harvestfestival/npcs/<namespace>/<caminho>.json` com `RecordCodecBuilder`/`JsonOps`. Chaves de texto originais em `assets/harvestfestival/lang/en_us.json` e `pt_br.json`.
- **Aniversários:** reutiliza `NpcBirthdays` (fatia 7) pelos arquivos `data/harvestfestival/birthdays/harvestfestival/{goddess,yulif,jade,jamie}.json`.
- **Rede e interface (`OpenNpcChatPayload`, `harvestfestival.npcs.client`):** payload S2C registrado em `RegisterPayloadHandlersEvent` abre `NpcChatScreen` (usando `Minecraft.setScreenAndShow`, `GuiGraphicsExtractor.blit` com `RenderPipelines.GUI_TEXTURED` e `chatbox.png` original, `MouseButtonEvent` e `KeyEvent`). Para `goddess`, inclui botão de previsão do tempo de amanhã (`DailyWeather.get(server).forecast().get(1)`).
- **Renderização:** `HfNpcRenderer` estende `HumanoidMobRenderer` com `ModelLayers.PLAYER` / `PLAYER_SLIM` e `EntityRenderersEvent.RegisterRenderers`.
- **Comando administrativo:** `/hf npc summon <id>` (`NpcCommands`, permissão `LEVEL_GAMEMASTERS`), com sugestões dos IDs carregados em `NpcRegistry`.

## Divergências registradas em relação ao original

1. Entidade única configurável (`HfNpcEntity`) em vez de 4 subclasses (`EntityNPCVillager`, `EntityNPCGoddess`, `EntityNPCBuilder`, `EntityNPCMiner`).
2. Definições de NPC e diálogos em JSON de datapack (`data/harvestfestival/npcs/...`) + `en_us.json`/`pt_br.json`, em vez de registro Java + `.lang` legado.
3. Invocação administrativa via `/hf npc summon <id>` (ou `/summon harvestfestival:npc`) em vez de `ItemNPCSpawner` acoplado a cidade.
4. Sem cidade, IA de rotina, dano, presentes, lojas, quests, festivais ou casamento nesta fatia.

## Diálogos pendentes por dependência

As entradas abaixo estão catalogadas nos JSONs com `requires_system` e ignoradas na seleção até que o respectivo sistema exista:
- `festivals`: falas `.festival` (`goddess`, `yulif`, `jade`, `jamie`).
- `gifts`: falas `.gift` (`goddess`, `yulif`, `jade`, `jamie`).
- `marriage`: falas `.marriage` (`goddess`, `yulif`, `jade`) e placeholders `%2$s`/`%3$s` (usam fallback `harvestfestival.nolover`).
- `shops`: falas `.shop` (`yulif`) e `.buy`/`.buyno` (`jade`).
- `buildings`: falas `harvestfestival.npc.builder.*` (`yulif`).
- `quests`: `tutorial.chicken.reminder.poultry` (`goddess`), `tutorial.cow.reminder.barn` (`yulif`), `trade.seeds.reminder` / `trade.tools.reminder` / `tutorial.supermarket.reminder.supermarket` (`jade`), e `tutorial.upgrading.reminder.blacksmith.*` (`goddess`, `yulif`, `jade`).

## Validação e limitações

- **Automatizada:** `NpcRegistryTest` (4 novos testes) cobrindo carregamento dos 4 JSONs reais, existência de todas as chaves disponíveis em `en_us.json` e `pt_br.json`, filtragem de `requires_system`, seleção de previsão do tempo para todos os valores de `Weather` e tratamento de JSON inválido. Suíte total: 377 testes executados, 0 falhas/erros/ignorados.
- **Limitações:** `runClient`, servidor dedicado, renderização visual das 4 skins, interação em jogo com `NpcChatScreen` e cenário 8 (reintroduzido pela nova interface) não foram executados pelo agente; permanecem para validação manual.
