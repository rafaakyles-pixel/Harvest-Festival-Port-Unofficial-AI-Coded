# Controle de Estado do Projeto

Controle curto de fase, pacotes aprovados, estado por sistema, pendências reais e decisões vigentes. Histórico narrativo completo das fatias concluídas em [docs/archive/](archive/README.md).

## Fase Atual e Fatia Ativa
- **Fase atual:** **Fase 3: Sistemas** (Fases 0, 1 e 2 concluídas).
- **Última fatia concluída:** **Fatia 45.1** — saneamento da auditoria (23/12/2026): regras em `AGENTS.md`, correção de `FruitSupportTest`, Água da Deusa fiel ao original, remoção de `accepts_shipping_items` da Jenni, travas de ano/edifício/missão nas lojas, `calendar` no Clockmaker/`meet_tiberius`, `hay_block` (900G), remoção de `deliver_*`, unificação `meet_yulif`/`meet_jade` sem `+250 RP`, `trade_seeds` fiel, limpeza de staging para `ui-staging/`, testes de árvore Brigadier dos 4 comandos e compactação documental.
- **Próxima fatia planejada:** **`46-A` (Alimentação conjunta de cultivos e frutas HF)** → `46-B` → `46-C` → `47-A/B` → `48-A/B/C` → `49-A/B` → `50-A/B/C` → **`51` (UI geral, com `UI.0.x` pausada até lá)** → **Fase 4 (Integrações)**.

## Pacotes Aprovados (Produção e Testes)
`harvestfestival` (raiz bootstrap), `core`, `calendar` (+ `.client`, `.command`, `.mixin`), `economy` (+ `.command`), `shipping` (+ `.client`), `player` (+ `.command`, `.mixin`), `tools` (+ `.mixin`), `crops` (+ `.mixin`), `town`, `npcs` (+ `.client`), `quests`, `shops` (+ `.client`), `knowledge` (+ `.client`), `buildings` (+ `.client`), `gathering`.
Aprovados para criação futura (Marco 5): `animals` (+ `.client`), `minerals`.

## Índice Compacto: Sistema → Referência 1.12.2 → Port → Estado

| Sistema | Referência (`reference/original-1.12.2/.../joshie/harvest/`) | Port (`src/main/java/harvestfestival/`) | Estado |
| --- | --- | --- | --- |
| **Core / Raiz** | `HarvestFestival`, `core/` (161), `api/` (100) | `HarvestFestival`, `CreativeTabs`, `core/` (8) | **Parcial** (DAG OK; faltam Basket, Mailbox, Stand/Plate/Pot, Sizeable, 28 Advancements, sons) |
| **Economy** | `player/stats/Stats*`, `player/command/HFCommandGold` | `economy/` (4) | **Concluído** (ouro + `EconomyService` + `/hf gold`) |
| **Shipping** | `core/block/BlockStorage(SHIPPING)`, `TileShipping`, `ShippingRegistry`, `TrackingRenderer` | `shipping/` (17) | **Quase concluído** (`hay_block` 900G incluso; faltam modelo original da caixa, som `SHIPPED`, Basket) |
| **Calendar** | `calendar/` (27), `NewDay`/`OfflineTickHandler`, `EntityRendererMixin` | `calendar/` (41) | **Parcial** (faltam duração configurável, cores sazonais/céu, festivais multi-dia) |
| **Player** | `player/` (36) | `player/` (10) | **Quase concluído** (faltam `/hf note`, gatilhos de avanços) |
| **Tools** | `tools/` (13), `core/base/item/ItemTool*`, `SleepHandler` | `tools/` (29) | **Parcial** (faltam Axe+TreeTasks, Hammer, Cursed/Blessed/Mythic, sons/partículas, `/hf tool`, serviços) |
| **Crops** | `crops/` (42) | `crops/` (52) | **Parcial** (`FruitSupportTest` corrigido p/ novas texturas; faltam `FoodProperties`, Estufa, bonemeal/random-tick em cultivos comuns; 19-B e milho 2 camadas adiados) |
| **Town** | `town/` (19) | `town/` (5) | **Parcial** (faltam estado por cidade de quadro diário, coleta, correio e festivais) |
| **NPCs** | `npcs/` (82) | `npcs/` (36) | **Quase concluído** (`GoddessSummoner` fiel ao original; faltam `GreetingBefore*`, `ItemNPCSpawner`/`NPC_KILLER`, convites) |
| **Shops** | `shops/` (51) | `shops/` (18) | **Parcial** (Jenni só vende, `calendar` no Clockmaker e travas ativas; faltam `TRADER`/`BLOODMAGE`/festivais e travas de missões futuras) |
| **Quests** | `quests/` (184) | `quests/` (9 + 12 JSONs) | **Parcial** (`deliver_*` removidas, `meet_yulif`/`meet_jade` unificadas sem `+250 RP`, `trade_seeds` fiel; faltam Quadro, missões restantes e 100% dos festivais) |
| **Buildings** | `buildings/` (50) | `buildings/` (36 + 14 JSONs + 9 overlays) | **Quase concluído** (faltam trocar placeholders de `quest_block`/`trough`/`stand` e configs `CHEAT_BUILDINGS`/`BUILDING_SPEED`) |
| **Knowledge** | `knowledge/` (56), `core/tile/TileMailbox` | `knowledge/` (26) | **Parcial** (`UI.0.x` pausada até 51; faltam Mailbox/Cartas, `PageAnimals`, `mining` collection, 24 notas ativas, 3 `NoteRender*`) |
| **Gathering** | `gathering/` (8), `core/{BlockFlower,BlockGoddessWater,GoddessHandler}` | `gathering/` (7) + `crops/FieldResources*` (3) | **Parcial** (6 flores + água/ritual fiéis; faltam `BlockNature`, spawn diário e `ISmashable`) |
| **Animals** | `animals/` (47), `core/*Sizeable*` | *(inexistente)* | **Não iniciada (0%)** |
| **Minerals** | `mining/` (`BlockOre`, `ItemMaterial`) | *(inexistente)* | **Não iniciada (0%)** *(dimensão descartada)* |
| **Fishing / Cooking** | `fishing/` (19), `cooking/` (45) | *(descartados)* | **Descartados do núcleo (06/12/2026) → Fase 4** |

## Pendências Abertas Reais
- **Cenário 8 (espelho cliente de ouro e aniversário):** **HUD de ouro e aniversário validado manualmente pelo responsável em 23/12/2026 sem vazamento.** A prova técnica via JDB sem HUD ocorreu na 21-E ([registro](archive/fatia-21-e-validacao-integrada.md)). Mantém-se atenção a menus/telas futuros que exibam esses dados e ainda não tenham sido validados em 2 clientes simultâneos.
- **Validações manuais pendentes:** Fatia 24.5, ajuste de rodapé pós-30, reteste pós-revisão de recompensas/falas da Fatia 31 e complemento pós-35 (`shop_festival_closed`). *(Fatias 25 e 45.1 confirmadas aprovadas pelo responsável em 23/12/2026.)*
- **`UI.0.x` pausada até a Fatia 51:** alterações de `UI.0.1–UI.0.1.3` em `CalendarScreen` permanecem aguardando validação/conclusão na Fatia 51; sprites de rascunho foram movidos para `ui-staging/` (fora do JAR); `edge_{left,right,bottom}` seguem preservados até revisão na Fatia 51.
- **Conferência de paridade planejada:** revisar item-a-item os 20 JSONs de `gift_preferences/*.json` contra os `Gifts*.java` originais em tarefa futura.
- **Ideia registrada (NÃO implementada):** textura extra `cabbage_5.png` adicionada manualmente pelo responsável (ideia de plantas deixarem base morta ao morrer — não aprovada nem em escopo).
- **Referência externa:** `reference/piscary-1.16.5-pirate-treasure/` fora de escopo até autorização explícita.

## Decisões Vigentes do Responsável
- **23/12/2026 (Pós-auditoria / Fatia 45.1):**
  - Remover `accepts_shipping_items` da Jenni (`general.json` só vende; venda geral volta a ser pela Caixa de Remessas).
  - Água da Deusa fiel ao original: apenas com Deusa ausente um item invoca, conta como presente diário (se elegível) e descarta a pilha inteira; com ela presente, nada acontece.
  - Manter as novas texturas de bloco `*_fruit.png` e recalcular as hitboxes em `TreeFruitBlock` para `FruitSupportTest` passar.
  - Remover `deliver_logs`/`deliver_stone`/`deliver_turnips` (ficam para o Quadro na Fatia 50), unificar `meet_yulif`/`meet_jade` com `tutorial_carpenter`/`tutorial_crops` e remover `+250 RP` inventado das missões `meet_*`.
  - Alinhar `trade_seeds` às regras de `QuestFlowerTrader` (sem inverno, cota 10/5 dias, desativa após `meet_jenni`, 1/30 semente tutorial).
  - Restaurar `harvestfestival:calendar` em `clockmaker.json` e `meet_tiberius.json`, `hay_block` (900G) e travas de ano/edifício/missão nas lojas.
  - Manter casamento/Pena Azul (exceção aprovada ao limite 0.6.x), `chat_theme` (a ampliar para os demais NPCs) e `NpcDialogueCamera`.
  - Pausar `UI.0.x` até a Fatia 51; packs de sprites não utilizados movidos para `ui-staging/` (fora do JAR); `sssss` e `npc/test_example.json` removidos.
  - Pasta `textures/item-bkp/` removida pelo próprio responsável (uso de Git/original).
  - Não criar teste automatizado de higiene de recursos; manter testes unitários únicos de árvore Brigadier para os 4 comandos.
- **13/12/2026 (Arquitetura):** fronteiras modulares Nível 1/2/3 em DAG (`ArchitectureBoundaryTest`), `economy` separado de `shipping`, mixins por sistema.
- **06/12/2026 (Escopo):** descartados do núcleo pesca, culinária, dimensão de mineração e `MobHandler` (substituídos por integrações na Fase 4: Farmer's Delight + Hands-On Delight, Starcatcher + Hands-On Fishing, MrCrayfish Furniture Refurbished, Serene Seasons); aprovados `knowledge`, `buildings`, `gathering`, `animals`, `minerals`, fuga/dano em NPCs, fundação automática, calendário configurável e Estufa (`#harvestfestival:greenhouse_glass`).
- **05/12/2026 (Ambiente):** não controlar aplicativos nem rodar `runClient`/sessões manuais no PC sem solicitação explícita.
- **13–14/11/2026 (Padrões):** todo item novo com textura original; destino criativo explícito; alimentação conjunta adiada para Fatia 46-A; prompts curtos e direcionados; roteiros manuais **detalhados somente na resposta final**.
- **08/11/2026 (Remessas):** jogador offline na virada recebe na próxima virada conectado.
- **30/10/2026 (Base):** MC 26.2 / NeoForge 26.2.0.93, branch `1.12.2-0.6.X` (MIT), mod único, data-driven/tags, sem commits Git pelo agente.
