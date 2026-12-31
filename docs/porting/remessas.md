# Remessas e preços — contratos vigentes

Entrega autorizada da 20: 19-A aceita globalmente pelo responsável, que relatou plantio normal do Nabo Robusto; nenhum resultado econômico individual novo foi informado. 19-B integralmente adiada; decisões específicas “reavaliar se retomada”. Árvores originais registram produto/preço em HFCrops: pêssego 250, laranja 200, banana 300, maçã vanilla 100 e uva 200. A inclui remessa do pêssego; B completa verão, C outono, com teste de depósito dos cinco produtos reais. Maçã por tag aceita qualquer origem, sem proveniência HF, decisão específica aprovada. Não registrar preços de sementes/folhas/aspersores ou aquisição por loja substituta. Produtos e rejeição de sacos/folhas testados; fila persistida, preço fixado, pagamento único e política offline preservados pela suíte existente. Evidências detalhadas em [Árvores](arvores-frutiferas.md).

Entrega 19-A autorizada: somente Nabo Robusto recebe tag c:crops/tutorial_turnip e preço 10/prioridade zero, separado do nabo comum (60). Saco HF recusado sem consumo; fila/precedência/pagamento offline intactos. A 19-B foi adiada integralmente: nenhuma regra de preço/tag de remessa para nether wart acrescentada. Levantamento econômico abaixo fica preservado como evidência, não como conteúdo entregue.

- **Fatia 45.1 (23/12/2026):** adicionada regra de remessa `data/harvestfestival/shipping_prices/items/minecraft/hay_block.json` (`900G`, `9 × 100G` / `HFCrops`).

Um teste novo percorre duas viradas de inverno e colheita pelo adaptador, deposita tutorial por 10 e nabo comum por 60, rejeita saco sem consumir, descarta preços ativos, persiste fila em NBT comprimido e paga 70 uma única vez. Executado no build de 251 testes (10 novos totais); não comprova sessão/offline/multiplayer real.

Em 18/11/2026, o responsável declarou a fatia 18 aprovada: aceite global de 18-A1/A2, 18-V e 18-B, sucedendo as pendências de aceite dessas entregas abaixo. Relatou ter visto a grama crescer em duas camadas; não foram informados resultados individuais dos demais testes. Nenhuma execução em jogo é atribuída ao agente. Cenário 8 não executado, dedicado/multiplayer pendentes e memória de camas por dimensão adiada permanecem explícitos.

## Entrega econômica da 18

Autorizada em 18/11/2026, com abóbora lisa vanilla. Tags separadas `c:crops/melon_slices`, `c:crops/melons`, `c:crops/pumpkins` e `c:crops/grass` fixam 20/180/220/1 por unidade. Somente minecraft:pumpkin recebe a nova regra de abóbora; carved_pumpkin não recebe preço adicional. Sacos de sementes não recebem preço de remessa. Teste novo usa depósito real, fila persistida em NBT comprimido, recarga de preços e pagamento idempotente (total 421), sem simular sessão ou pagamento offline. Nenhuma alteração no algoritmo de economia. Requisitos de loja continuam documentação, sem lojas/NPCs/missões implementados.

Em 17/11/2026, o responsável informou que tudo ocorreu bem e declarou a fatia 17 concluída. Aceite global de 17-A/17-B1/17-B2/17-F1/17-F2/17-F3/17-F4, sucedendo as pendências de aceite dessas entregas abaixo, sem atribuir resultados individuais ou execução de cliente ao agente. Cenário 8 não executado, dedicado/multiplayer pendentes e memória de camas por dimensão adiada permanecem explícitos.

Responsável confirmou a fatia 16 finalizada ao solicitar a 17. Aceite global inclui seu recorte econômico, sem atribuir resultados individuais de testes nem ampliar cobertura de dedicado/multiplayer ou cenário 8.

Consultar para vendas, fila, preços e pagamentos.

### Comportamento desta fatia

- O usuário autorizou explicitamente preço gravado no próprio item para testes anteriores ao sistema por tags. Usa `minecraft:custom_data` com `SellValue` numérico positivo, equivalente ao override original. Itens vazios, sem preço, com zero ou valor negativo são recusados sem consumo. Os preços por item/tag são definidos na seção de regras abaixo.
- Referências consultadas: `BlockStorage.hasShippedItem/onBlockActivated`, `TileShipping`, `ShippingRegistry.getSellValue`, `TrackingServer.addForShipping/newDay`, `PlayerTrackerServer.newDay`, `NewDayHandler` e `EntityHelper.getPlayerFromUUID`. O depósito manual original envia uma unidade para quem interage, independentemente do dono da caixa; fixa o preço no depósito. O port preserva esse caminho, incluindo consumir uma unidade no criativo. Agachar não deposita.
- `harvestfestival:shipping_box` foi introduzido inicialmente na Fatia 5 como bloco simples sem tela ou entidade de bloco, e evoluído na Fatia 37-B para `EntityBlock` + `ShippingBoxBlockEntity` (persistindo apenas o `UUID` opcional do dono para funis e fallback de drops; ver seção específica abaixo). Não armazena a fila no chunk: o attachment `harvestfestival:shipping_queue` pertence ao jogador e usa `copyOnDeath`. Quebrar a caixa ou descarregar seu chunk não elimina as remessas. Modelo provisório usa textura vanilla de barril; tag `minecraft:mineable/axe` e loot table em JSON. Disponível por `/give`, sem receita nesta fatia.
- Cada entrada contém cópia de uma unidade do item, incluindo componentes, e valor `long` fixado no depósito. A fila usa snapshots imutáveis; alterar o item restante não muda o preço aceito. A fila é consumida no servidor pelo evento diário existente, e a soma usa `PlayerGold.addTo`, também utilizado por `PlayerGold.add`; não há segundo saldo nem segunda implementação da aritmética. Preservados os valores negativos e overflow de `long` do saldo original.
- O consumidor percorre jogadores conectados. Sem jogador conectado, sua fila permanece salva e aguarda um novo evento diário com ele presente; entrar ou reabrir o mundo não dispara pagamento por si só. Não foram adicionados pagamentos retroativos, manipulação de arquivos de jogadores offline nem mudança no detector diário.
- Após consumir a fila, eventos repetidos encontram-na vazia e não pagam novamente os mesmos itens. A garantia é por remessa consumida, não um bloqueio global por data: itens novos entram numa nova fila. Ouro e fila são serializados no mesmo NBT de jogador, e a atualização síncrona ocorre na thread do servidor sem salvamento intermediário. Isso cobre salvamento normal e reabertura; não é promessa de transação durável contra crash, falha de disco ou exceções de outros mods.
- Na Fatia 5 inicial, funis, itens lançados, cesta, proprietário da caixa e histórico de remessas ficaram fora da entrega manual; histórico/tracking foi entregue na Fatia 37-A e dono/drop/funil na Fatia 37-B (permanecendo fora de escopo apenas a cesta portátil `EntityBasket`/`TileBasket`).

### APIs verificadas e testes

Fontes locais exatas: `minecraft-patched-26.2.0.93-sources.jar` e `neoforge-26.2.0.93-sources.jar`. Conferidos `BlockBehaviour.useItemOn`, `DeferredRegister.Blocks.registerBlock`, `Items.registerSimpleBlockItem`, `ItemStack.CODEC/copyWithCount`, `DataComponents.CUSTOM_DATA`, `CustomData.copyTag`, `CompoundTag.getLongOr`, `ExtraCodecs.POSITIVE_LONG`, `AttachmentType.Builder.serialize/copyOnDeath`, `TagValueOutput.createWithContext` e `RegistryAccess.fromRegistryOfRegistries`. Compilação confirma as chamadas usadas. O codec inicialmente tentado `Codec.longRange` não existe nesta versão e foi substituído pelo `ExtraCodecs.POSITIVE_LONG` verificado.

`PlayerShippingTest` acrescenta seis testes: depósito unitário e isolamento da cópia/preço; rejeição sem consumo; persistência da fila e saldo em arquivo NBT comprimido; pagamentos repetidos antes/depois de nova leitura; isolamento entre titulares e fila ausente; reutilização da aritmética de ouro com overflow. Os testes exercitam as funções usadas pelo depósito e pelo consumidor diário, usando os attachments registrados. Não simulam interação de cliente nem publicam um evento com servidor real.

O launcher unitário carrega os registros, mas não vincula os componentes de itens de um mundo. A tentativa de inicializar todos os componentes via dados vanilla encontrou validação NeoForge em `HolderSet$1`; o teste final prepara somente o graveto de teste com `MAX_STACK_SIZE=64` por `Holder.Reference.bindComponents`. Isso fica exclusivamente em `src/test`, sem alteração da inicialização do jogo. O codec real de `ItemStack`, os componentes personalizados e a serialização dos attachments continuam exercitados.

## Regras de preços

Uma regra por recurso em `data/harvestfestival/shipping_prices/items/<namespace>/<caminho>.json` ou `tags/<namespace>/<caminho>.json` sob o mesmo diretório de preços. O datapack de maior precedência fornece o arquivo efetivo para cada caminho. A recarga recompõe a tabela do zero e a publica inteira. Se o arquivo efetivo for inválido, aquela regra é descartada com aviso e as demais continuam disponíveis. Um arquivo removido perde efeito na próxima recarga, respeitada a precedência dos packs.

`price` é inteiro positivo até o máximo de long. A regra de tag exige também `priority`, inteiro de 32 bits com sinal. Vale primeiro o item específico. Entre as tags vigentes do item vale a maior prioridade e, em empate nessa prioridade, o maior preço. O aviso identifica as tags empatadas e sai uma vez por item por recarga. Sem regra aplicável, usa-se a leitura existente de SellValue e exige-se valor positivo. O depósito grava o preço na fila e o pagamento usa o valor gravado.

No original, ShippingRegistry consulta SellValue antes do registro. A precedência desta fatia foi definida pelo responsável. HFCrops usa os preços de venda de Crop e registra os produtos. A tabela inclui cenoura (160 por tag c:crops/carrot desde a 15-A; anteriormente por item), trigo (100 pela tag comum c:crops/wheat) e, na fatia 10, nabo (60 pela tag c:crops/turnip).

APIs conferidas nos artefatos locais de 26.2.0.93 e exercitadas pelo build: AddServerReloadListenersEvent, SortedReloadListenerEvent.addListener, SimplePreparableReloadListener.prepare/apply, ResourceManager.listResources, BuiltInRegistries.ITEM.getOptional e Holder.is(TagKey). A busca opcional permite rejeitar um identificador desconhecido antes da inclusão na tabela.

## Atualizações e validação

17-A/B1/B2: cabbage/pineapple/corn/sweet_potato/green_pepper em c:crops/<espécie> e c:crops, preços 450/420/110/60/80, prioridade zero. Sementes sem preço; três testes novos, um por entrega, conferem fila persistida, preços fixados, pagamento único dos ciclos completos (450/1260/770/840/720) e rejeição sem consumo das sementes. Nenhum algoritmo econômico ou comportamento offline alterado. Builds por entrega aprovados com execução efetiva; limites dos adaptadores e aceites manuais em [Cultivos](cultivos.md).

16-A: produtos `strawberry`, `tomato`, `eggplant` integram `c:crops/<espécie>` e `c:crops`, com preços 50/70/80 e prioridade zero. Sementes sem preço, recusadas sem consumo. Um teste novo percorre os máximos 12/8/8, deposita produtos, persiste fila em NBT comprimido e comprova pagamento único de 600/560/640 após descartar preços ativos. Produto fornecido pelo adaptador de colheita; não comprova mundo completo. Integra 19 novos/192 totais da fatia 16, sem falhas/erros/ignorados; build final aprovado reutilizando testes executados na implementação. Algoritmo econômico e política offline preservados; aquisição comercial e alimentação permanecem adiadas.

Fatia 12: produto `harvestfestival:cucumber` integra `c:crops/cucumber` e `c:crops`, com preço 40/prioridade 0; semente integra `c:seeds`, sem preço. Sem mudança no código econômico. Um teste novo percorre oito colheitas, depósito de oito produtos a 40, descarte da tabela de preços após depósito, persistência da fila em NBT comprimido e pagamento único de 320. Integra os 15 novos/102 totais executados e aprovados da fatia 12. Produto primário fornecido pelo adaptador de teste; não comprova sorteio de loot em mundo, cliente, dedicado ou multiplayer. Aceite manual pendente; detalhes em [Cultivos](cultivos.md).

Fatia 10 não altera código econômico. Novo teste integra nabo maduro, produto/tag/preço reais empacotados, depósito, fila persistida em NBT comprimido e pagamento único de 60; semente recusada. Integra os 24 novos/81 totais executados, sem substituir validação manual do ciclo completo nem sorteio de loot em mundo real. Contrato em [Cultivos](cultivos.md).

SellValue é fallback autorizado; precedência item > tag > SellValue definida pelo responsável. Fatia 5: 6 testes novos, suíte total 19. Fatia 6: 7 novos, suíte total 26; builds e single player aprovados. Cobertura dedicada aceita conforme [fatia 8](../archive/fatia-08-validacao-integrada.md). Pagamento apenas na próxima virada com jogador conectado aceito em 08/11/2026; não paga offline nem ao reconectar.

Fatia 13: trigo HF entrega minecraft:wheat e reutiliza a regra existente c:crops/wheat=100. Nenhuma regra econômica nova. Teste integra corte, depósito, fila em NBT comprimido e pagamento único; produto é fornecido pelo adaptador, sem simular sorteio em mundo.

Fatia 14: onion/spinach integram c:crops/<espécie> e c:crops, preço 100/prioridade 0 por dados; sementes integram c:seeds sem preço. Novo teste deposita nove unidades de cada espécie, grava/reabre NBT comprimido e paga 900 uma única vez por fila. Nenhuma mudança no algoritmo econômico; integra 20 testes novos/139 totais executados. Aceite manual, dedicado/multiplayer e cenário 8 pendentes.

15-A: produtos vanilla em c:crops/carrot=160, beetroot=120, potato=80 e poisonous_potato=1, todos com prioridade 0 e agregados em c:crops. Venenosa tem tag separada, não pertence à tag potato. A regra específica antiga de cenoura foi substituída por tag, conservando 160; datapacks com regra por item continuam tendo precedência. Sementes HF estão em c:seeds, sem regra de preço. HFCrops define preços normais e registra venenosa explicitamente por 1. Teste deposita uma unidade de cada produto, rejeita sementes sem consumi-las, descarta preços ativos, persiste fila em NBT comprimido e paga 361 uma única vez. Não altera algoritmos de preço/fila, política offline ou usos alimentares vanilla; teste não comprova servidor/cliente real.

---

## Integração com Tracking e Resumo Matinal — Fatia 37-A

### Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/`:
- `player/tracking/TrackingServer.newDay`: envia `PacketRenderSold(toBeShipped)` ao jogador titular quando `HFCore.DISPLAY_SHIPPED_LIST && !toBeShipped.isEmpty()`, soma cada `StackSold` em `shipped` e marca em `obtained`.
- `player/packet/PacketRenderSold.java`: no cliente, registra `TrackingRenderer(sold)` e toca `HFSounds.SHIPPED`.
- `player/tracking/TrackingRenderer.java` e `core/HFCore.java`: `TrackingRenderer` desliza a lista para cima a partir da base da tela, mantém visível por `DISPLAY_SHIPPED_TICKS_ON_SCREEN` (`500` no contador de renderização do evento `RenderGameOverlayEvent.Pre` em `ElementType.HOTBAR`), desenha ícone (`StackRenderHelper`), moeda (`gui_elements.png`, `244, 0, 12x12`) e valor formatado em `Locale.ENGLISH`, e depois desliza para baixo antes de se desregistrar.

### Contrato implementado e divergências

- **Liquidação em `PlayerShipping` (`harvestfestival.shipping`, extraído de `player` na Fatia B3):**
  - `PlayerShipping.pay(IAttachmentHolder)` retorna `Optional<MorningShippingSummaryPayload>`: agrega a fila por `Identifier` do item em ordem de depósito (`count` somado e `gold` somado), limpa `QUEUE`, credita `totalGold` via `EconomyService.get().addGold` (ou `PlayerGold.addTo` para holders de teste não-`ServerPlayer`), notifica os ouvintes registrados via `PlayerShipping.addShippedListener` (usado por `HarvestFestival` para atualizar `PlayerTracking.recordShippedBatchOn` sem dependência `shipping → player`) e retorna o resumo quando houver entradas válidas.
  - `PlayerShipping.newDay(NewDayEvent)` envia `MorningShippingSummaryPayload` via `PacketDistributor.sendToPlayer(player, summary)` apenas ao jogador titular conectado na virada do dia; jogadores offline mantêm o comportamento vigente (fila aguarda próxima virada com o jogador conectado).
- **Ponte `ShippingValueService`, payload e estado puro (`harvestfestival.shipping`):**
  - `ShippingValueService` (`@FunctionalInterface`, `getSellValue(ItemStack)`), `ShippingPrices` (implementa `ShippingValueService`), `ShippingQueue` e `MorningShippingSummaryPayload(List<Entry> items, long totalGold)` com `Entry(Identifier itemId, int count, long gold)` (`count > 0`) registrado em `ShippingNetwork` (`RegisterPayloadHandlersEvent`, `playToClient` com `harvestfestival:morning_shipping_summary`).
  - `MorningShippingSummaryState`: máquina de estados por ticks (`SLIDING_IN` → `HOLDING` → `SLIDING_OUT` → `FINISHED`) com `DEFAULT_HOLD_TICKS = 200` (10 s em 20 TPS), `SLIDE_IN_PX_PER_TICK = 2`, `SLIDE_OUT_PX_PER_TICK = 2`, `ROW_HEIGHT = 20`, `BOTTOM_MARGIN = 6` e teto `MAX_VISIBLE_ITEMS = 8` (com linha adicional `+N outros...` e linha `Total` quando há 2 ou mais tipos de itens distintos).
- **HUD cliente (`harvestfestival.shipping.client`):**
  - `MorningShippingSummaryOverlay` registrado em `ShippingClient` via `RegisterGuiLayersEvent` acima de `VanillaGuiLayers.HOTBAR` (`LAYER_ID = harvestfestival:morning_shipping_summary`). Oculta-se quando `mc.gui.hud.isHidden()`.
  - `ShippingClient` avança a animação em `ClientTickEvent.Post` (pausando quando `mc.isPaused()` e limpando se sair do nível) e zera o estado transitório em `ClientPlayerNetworkEvent.LoggingOut`.
- **Divergências intencionais registradas:**
  - Agrupamento por `Identifier` de item com contagem acumulada no ícone e linha adicional `Total` quando há múltiplos itens distintos (em vez de entradas `StackSold` separadas por metadado).
  - Temporização baseada em ticks do cliente (`ClientTickEvent.Post`, `200` ticks = 10 s) em vez de contagem de quadros em `RenderGameOverlayEvent.Pre` (`500` frames no original), garantindo duração independente de FPS.
  - Limite de `8` itens visíveis no resumo matinal (`+N outros...`) para evitar estouro em telas baixas.
  - Sem reprodução sonora (`HFSounds.SHIPPED` ainda não portado) e sem opções de configuração dedicadas para ocultar/ajustar ticks do resumo matinal.

### APIs conferidas e validação

- Conferidas nos fontes locais `minecraft-patched-26.2.0.93-sources.jar` / `neoforge-26.2.0.93-sources.jar`: `RegisterGuiLayersEvent`, `VanillaGuiLayers.HOTBAR`, `ClientTickEvent.Post`, `ClientPlayerNetworkEvent.LoggingOut`, `GuiGraphicsExtractor` (`item`, `itemDecorations(Font, ItemStack, int, int, String)`, `blit`, `text`, `guiHeight`), `RenderPipelines.GUI_TEXTURED`, `PacketDistributor.sendToPlayer`.
- **Testes novos (Fatia 37-A):** 3 em `MorningShippingSummaryTest` (round-trip `STREAM_CODEC` e despacho cliente de `MorningShippingSummaryPayload`; máquina de estados `SLIDING_IN`/`HOLDING`/`SLIDING_OUT`/`FINISHED` e interpolação `partialTick`; limite `MAX_VISIBLE_ITEMS`, `overflowCount`, `hasTotalRow`, `formatGold`, textura `gui_elements.png` e chaves `en_us`/`pt_br`) além do teste de integração em `PlayerTrackingTest`. Limite: renderização visual, temporização em mundo e `runClient` não executados pelo agente.

---

## Caixa de Remessas com BlockEntity, Dono, Drop e Funil — Fatia 37-B

### Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/core/`:
- `block/BlockStorage.java`: `SHIPPING_AABB` (`0..1` em X/Z e `0..0.6` em Y), `onBlockActivated` (depósito manual de 1 unidade para quem interage, agachar retorna `false`), `onBlockPlacedBy` (define `TileShipping.setOwner(UUID)` ao posicionar por jogador), `getPlayer` (prioriza `item.getThrower()` se conectado e recorre a `TileShipping.getOwner()`) e `onEntityCollidedWithBlock` (no servidor, quando `ItemEntity` colide, valida `sell > 0`, envia 1 unidade para o destinatário resolvido, decrementa o stack e chama `setDead()` se zerar).
- `tile/TileShipping.java`: persiste `UUID owner` opcional e expõe `IItemHandler` somente-inserção (1 slot vazio, extração 0) exigindo `owner != null`, `sell > 0` e tracker conectado no servidor (recusa sem consumir caso offline/ausente ou sem preço).

### Contrato implementado e divergências

- **Bloco, forma e `BlockEntity` (`harvestfestival.shipping`):**
  - `ShippingBoxBlock` implementa `EntityBlock`, expõe `SHAPE = Shapes.box(0.0, 0.0, 0.0, 1.0, 0.6, 1.0)` em `getShape` (com `.noOcclusion()` em `ShippingContent.SHIPPING_BOX`) para permitir entrada de `ItemEntity` no volume `entityInside`, mantém `useItemOn` manual (1 unidade para o jogador interagindo, agachar retorna `PASS`) e grava `shippingBox.setOwner(player.getUUID())` em `setPlacedBy` quando posicionado por `ServerPlayer`.
  - `ShippingBoxBlockEntity` (`ShippingContent.SHIPPING_BOX_ENTITY`) persiste `UUID owner` opcional sob a chave `"owner"` via `ValueOutput.storeNullable`/`ValueInput.read` com `UUIDUtil.CODEC`.
- **Coleta por drop (`ShippingBoxBlock.entityInside`):**
  - No servidor (`ServerLevel`), ao colidir um `ItemEntity` vivo com stack não vazio, resolve o destinatário (`resolveDropRecipient`) priorizando `itemEntity.getOwner()` conectado (`ServerPlayer`) e recorrendo ao `owner` conectado da `ShippingBoxBlockEntity`.
  - Se houver `ServerPlayer` conectado e `ShippingValueService.get().getSellValue(stack) > 0`, deposita 1 unidade por vez via `PlayerShipping.depositInto`, atualiza o `ItemEntity` com `setItem(copy)` ou `setItem(ItemStack.EMPTY)` + `discard()` ao zerar; caso contrário (sem preço ou destinatário ausente/offline), recusa sem consumir o item.
- **Automação por funil (`ShippingItemHandler` e `RegisterCapabilitiesEvent`):**
  - `ShippingContent.registerCapabilities` registra `Capabilities.Item.BLOCK` para `SHIPPING_BOX_ENTITY` em todas as faces e `null`.
  - `ShippingItemHandler` estende `SnapshotJournal<Integer>` e implementa `ResourceHandler<ItemResource>` somente-inserção (1 slot virtual sempre vazio/não extraível): exige dono conectado no servidor e `ShippingValueService.getSellValue > 0`; reporta capacidade `0` em `getCapacityAsLong(0, ItemResource.EMPTY)` quando o dono está ausente/offline para que `ResourceHandlerUtil.isFull` evite extrações indevidas de funis; acumula entradas transacionais por `updateSnapshots` e só efetiva `PlayerShipping.depositCommitted` em `onRootCommit`.
- **Utilidades em `harvestfestival.shipping`:**
  - `ShippingQueue.append(ItemStack, long, int)`, `PlayerShipping.depositCommitted`, `ShippingValueService`, `PlayerShipping.addShippedListener`/`removeShippedListener`, e visibilidade pública de `ShippingPrices.INSTANCE`, `ShippingPrices.price`, `PlayerShipping.depositInto` e `PlayerShipping.pay`.
- **Divergências intencionais registradas:**
  - Persistência do dono via `ValueOutput`/`ValueInput` + `UUIDUtil.CODEC` (`"owner"`), omitindo quando nulo em vez de string `"Owner"` em `NBTTagCompound`.
  - Capability moderna `Capabilities.Item.BLOCK` (`ResourceHandler<ItemResource>` + `SnapshotJournal`) no lugar de `IItemHandler` / `EmptyHandler`: suporta inserção em lote até `maxStackSize` (não apenas `1` unidade fixa no retorno) e reversão transacional automática ao abortar/simular.
  - Modelo visual do bloco permanece provisório (`minecraft:block/barrel_side` em `cube_all`), utilizando `SHAPE` (`0..0.6` em Y) para colisão/interação/entrada de itens até futura entrega visual.
  - Coleta por drop verifica `ItemEntity.getOwner()` (`EntityReference` UUID no Minecraft 26.2) diretamente como `ServerPlayer`, em vez de busca por nome de jogador (`getThrower()` string do 1.12.2).

### APIs verificadas e validação

- Conferidas nos fontes locais `minecraft-patched-26.2.0.93-sources.jar` e `neoforge-26.2.0.93-sources.jar`: `EntityBlock`, `BlockBehaviour.getShape`/`entityInside`/`InsideBlockEffectApplier`, `Block.setPlacedBy`, `ItemEntity.getOwner`/`setItem`/`discard`, `ValueOutput.storeNullable`, `UUIDUtil.CODEC`, `Capabilities.Item.BLOCK`, `RegisterCapabilitiesEvent.registerBlockEntity`, `ResourceHandler<ItemResource>`, `ItemResource`, `SnapshotJournal`, `TransferPreconditions`, `ResourceHandlerUtil.isFull`/`move`, `Transaction` e `VanillaInventoryCodeHooks.insertHook`.
- **Testes novos (Fatia 37-B):** 4 testes em `ShippingBoxTest` cobrindo: (a) persistência `ValueOutput`/`ValueInput` + `BlockEntity.loadStatic` do dono opcional, bounds de `SHAPE` e capability registrada em todas as faces/`null`; (b) resolução de destinatário em drops (lançador → dono, recusa sem consumo offline/sem preço, consumo unitário); (c) contrato transacional completo de `ShippingItemHandler` (simulação sem commit, aborts aninhados, inserção unitária/em lote/parcial com `ResourceHandlerUtil.move`, `extract == 0`, rejeição offline/sem preço e retomada online); (d) integração completa de funil + drop com `PlayerShipping.pay`, `PlayerGold`, `PlayerTracking` e `MorningShippingSummaryPayload`. Aceite global informado pelo responsável em 07/12/2026 (sem atribuir cobertura individual não informada). Limite: testes unitários em memória; `runClient` e validação em mundo não executados pelo agente.

---

## Preços de remessa por mundo (`/hf shipping`) e evento de depósito — Complemento pós-39-B

- **Persistência e precedência (`WorldShippingPrices`, `ShippingPrices`):**
  - Criada `WorldShippingPrices` (`SavedData` `harvestfestival:world_shipping_prices` no Overworld via `SavedDataType`, `Codec` com mapa ordenado `Identifier → Long` positivo) sincronizada com `ShippingPrices.setWorldOverrides` em `ServerStartedEvent`, `setPrice`/`removePrice` e limpa em `ServerStoppedEvent`.
  - Em `ShippingPrices.price(ItemStack)`, overrides do mundo têm precedência sobre regras JSON de datapack (`shipping_prices/*.json`) e `SellValue`, e sobrevivem a `/reload`. Por depender de `ShippingValueService.get()`, passam a ser aceitos imediatamente pela caixa de remessas e listados na categoria `shipping` do Livro de Estatísticas (`include_priced_items: true`).
- **Comandos administrativos (`ShippingCommands` em `harvestfestival.shipping`):**
  - Registrado `/hf shipping set <item> <value> | remove <item> | list` (`Commands.LEVEL_GAMEMASTERS`), com sugestões para todos os itens (`set`) ou overrides ativos (`remove`), e traduções em `en_us.json` / `pt_br.json`.
- **Ouvinte de depósito (`PlayerShipping.DepositListener`):**
  - Adicionado `PlayerShipping.addDepositListener`/`removeDepositListener`, disparado em `depositInto` e `depositCommitted` para integrar aprendizados sem violar o DAG (`shipping` continua sem importar `player` ou `knowledge`).
- **Validação (`.\gradlew.bat build test --rerun`):** `2` testes novos em `WorldShippingPricesTest` (round-trip NBT/CODEC, sincronização em `ShippingPrices` + depósito unitário em `PlayerShipping.depositInto`, remoção e chaves `en_us`/`pt_br` do comando), integrados à suíte de `515` testes executados sem falhas/erros/ignorados; execução real de `/hf shipping` no jogo e `runClient` não executadas pelo agente.

---

## Sincronização de preços para tooltips — Fatia 40-B

- **`ShippingPriceSync` (`harvestfestival.shipping`):** payload `harvestfestival:shipping_prices_sync` (`playToClient` em `ShippingNetwork`, enviado em `OnDatapackSyncEvent` e republicado via `ShippingPriceSync.broadcast(server)` em `ShippingCommands.setPrice`/`removePrice`, limpo em `ShippingClient.logout`), resolvendo `ShippingPrices.INSTANCE.price` para todos os itens com valor positivo (incluindo regras por tag, prioridades e `WorldShippingPrices`). O consumo visual com checagem de revelação pertence a `harvestfestival.knowledge.client`, preservando o DAG (`shipping` não importa `player` nem `knowledge`).
- **Validação (`.\gradlew.bat build test --rerun`):** round-trip de `ShippingPriceSync.Snapshot` coberto em `ItemTooltipsTest`, integrado aos `533` testes totais sem falhas.

---

## Cesta de Remessas (`harvestfestival:basket`) — Fatia 47-B (26/12/2026)

### Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/`:
- `core/block/BlockStorage.java`, `core/item/ItemBlockStorage.java`, `core/tile/TileBasket.java`, `core/handlers/BasketHandler.java`, `core/gui/ContainerBasket.java`, `core/gui/GuiBasket.java`, `core/entity/EntityBasket.java`: Cesta de `27` slots (`BASKET_INVENTORY = 27`), `maxStackSize = 1`, dureza `0.5F` (`axe`), hitbox `BASKET_AABB` (`0.2..0.8 × 0..0.5`), aceita apenas itens com `getSellValue(stack) > 0`, bloqueia movimentação da própria cesta enquanto aberta, coleta automática em pickup/colheita, colheita 1×3 lateral em `BlockHFCrops.java:203-253`, descarga completa na Caixa de Remessas e preservação de inventário ao quebrar/recolocar.
- `shops/HFShops.java:633-635`: originalmente vendida na barraca do Festival de Culinária por `5000G` + nota `SHIPPING_BASKET`. Com culinária movida para Fase 4 e festivais na 50-C, aprovada em 26/12/2026 a inclusão em `carpenter.json` (Yulif) por `5000G` + nota `harvestfestival:shipping`.
- Assets MIT reutilizados com SHA256 idêntico: `models/block/basket.json`, `textures/models/basket.png` → `textures/block/basket.png` e `textures/gui/basket.png` (`176×168` úteis em atlas `256×256`).

### Contrato implementado e divergências

- **Registros (`ShippingContent`):** `BASKET` (`BasketBlock extends BaseEntityBlock`), `BASKET_ITEM` (`BasketBlockItem extends BlockItem`, `stacksTo(1)`, `!canFitInsideContainerItems()`), `BASKET_ENTITY` (`BasketBlockEntity extends BaseContainerBlockEntity`) e `BASKET_MENU` (`MenuType<BasketMenu>` via `IMenuTypeExtension.create`).
- **Persistência e regras (`BasketInventory`, `BasketBlock`, `BasketBlockEntity`, `BasketBlockItem`, `BasketMenu`, `BasketScreen`):**
  - Inventário de `27` slots persistido em `DataComponents.CONTAINER` (`ItemContainerContents`) no item e via `ContainerHelper.saveAllItems`/`loadAllItems` + `applyImplicitComponents`/`collectImplicitComponents` na `BasketBlockEntity`; `preRemoveSideEffects` vazio e loot table com `minecraft:copy_components` (`minecraft:custom_name`, `minecraft:container`) + drop em criativo quando não vazia garantem preservação total ao quebrar e recolocar.
  - Somente itens com `ShippingValueService.get().getSellValue(stack) > 0` (e nunca outra Cesta) podem ser inseridos.
  - **Interações:** Shift+Clique Direito com a Cesta na mão abre o `BasketMenu` portátil travando o slot do item aberto (`HeldBasketContainer`); Clique Direito no bloco da Cesta abre o menu do bloco; Clique Direito segurando a Cesta em `ShippingBoxBlock` (ou via `BasketBlockItem.useOn`) descarrega todos os itens elegíveis em `PlayerShipping.depositCommitted` e exibe mensagem de ação (`harvestfestival.basket.shipped` / `empty`).
  - **Coleta automática e colheita 1×3 (`BasketHandler` + `BasketContract` em `core` + `CropBlock`):** `BasketHandler` ouve `ItemEntityPickupEvent.Pre` (absorvendo pilhas inteiras ou parciais com `sellValue > 0` nas cestas carregadas no inventário, respeitando `hasPickUpDelay` e `target`) e registra `BasketContract.Bridge`; `CropBlock.harvest` usa `BasketContract.hasBasket`/`tryAutoStore` para colher em faixa `1×3` perpendicular à direção do jogador e guardar automaticamente os produtos na Cesta.
  - `BasketScreen` (`harvestfestival.shipping.client`) registrado via `RegisterMenuScreensEvent` em `ShippingClient`.
- **Divergências intencionais registradas (aprovadas em 26/12/2026):**
  - Solução moderna idiomática sem `EntityBasket` sobre a cabeça do jogador: a Cesta opera carregada no inventário/hotbar/offhand ou posicionada como bloco (`DataComponents.CONTAINER` + `BaseContainerBlockEntity` + `AbstractContainerMenu`), mantendo todas as capacidades percebidas (GUI 27 slots, coleta automática inclusive parcial, colheita 1×3, descarga em lote na Caixa de Remessas e preservação de inventário).
  - Disponibilizada na loja do Yulif (`carpenter.json`) por `5000G` (com nota `harvestfestival:shipping`) em substituição à barraca do Festival de Culinária.
- **APIs verificadas nos fontes 26.2 / NeoForge 26.2.0.93:** `BaseContainerBlockEntity`, `ContainerHelper.saveAllItems`/`loadAllItems`, `ItemContainerContents.fromItems`/`copyInto`, `DataComponents.CONTAINER`, `IMenuTypeExtension.create`, `RegisterMenuScreensEvent`, `AbstractContainerScreen#extractBackground`, `Container#stopOpen(ContainerUser)`, `ItemEntityPickupEvent.Pre`, `minecraft:copy_components`.
- **Validação (`.\gradlew.bat build test --rerun`):** `BasketTest` (4/4 novos testes cobrindo registros/hitbox/assets/loot `copy_components`/`mineable/axe`/traduções, elegibilidade/empilhamento/componentes/remessa em lote + pagamento, persistência `BasketBlockEntity` NBT + componentes, coleta automática parcial/overflow, colheita 1×3 de `CropBlock` e `BasketMenu` 63 slots/trava de slot/`quickMoveStack`/`stillValid`) + `ShopRegistryTest`/`ShopTransactionsTest`/`CreativeTabsTest`/`ArchitectureBoundaryTest`. Total da suíte: **617 testes executados em 118 suítes**, `0` falhas, `0` erros, `0` ignorados. `runClient` e validação visual/em jogo não executados pelo agente.

---

## Preços `Sizeable` por `DataComponent` — Fatia 48-A (26/12/2026)

- **`SizedPrice` e `ShippingPrices`:** suporte opcional ao objeto `"sized_prices": {"small": <long>, "medium": <long>, "large": <long>}` (positivos) em `shipping_prices/{items,tags}/*.json`, resolvido por `SizeableContract.getSize(stack)` (fallback `SMALL`). `ShippingPrices.sizedPriceOf(ItemStack)` retorna `Optional<SizedPrice>` (overrides de `/hf shipping` têm precedência e desabilitam `sized_prices` para o item). Em tags empatadas, `tieBreakValue()` compara `large` (ou `fixedPrice`).
- **`ShippingPriceSync`:** `Snapshot(prices, sizedPrices)` mantém construtor retrocompatível de 1 argumento e `"sized_prices"` opcional no `CODEC`. `buildServerSnapshot()` envia `sizedPrices` + preço `small` em `prices` (mantendo visibilidade na coleção `shipping` do Livro de Estatísticas); `clientPrice(ItemStack)` consulta primeiro `clientSizedPrices` pelo tamanho do stack.
- **`MorningShippingSummaryPayload` e `PlayerShipping.pay`:** `Entry(itemId, Optional<SizeableSize> size, count, gold)` (construtor retrocompatível de 3 argumentos; `STREAM_CODEC` com `ByteBufCodecs.optional(SizeableSize.STREAM_CODEC)`). `PlayerShipping.pay` agrega linhas do resumo matinal por `(itemId, Optional<SizeableSize>)` e mantém `shippedCounts` por `itemId` para `PlayerTracking`. `MorningShippingSummaryOverlay` aplica `SizeableContract.withSize` ao ícone quando presente.
- **Regras adicionadas (48-A):** `harvestfestival:egg` (`50/60/80G`), `harvestfestival:milk` (`100/150/200G`), `harvestfestival:wool` (`500/750/1000G`), `minecraft:feather` (`30G`) e `minecraft:leather` (`80G`).
- **Regra adicionada (48-B, 26/12/2026):** `harvestfestival:chicken_feed` (`1G`, `data/harvestfestival/shipping_prices/items/harvestfestival/chicken_feed.json`).
- **24 regras adicionadas (49-A, 28/12/2026):** 19 materiais exclusivos HF (`junk_ore` `1G`, `silver` `20G`, `mystril` `40G`, `mythic_stone` `20000G`, `adamantite` `50G`, `agate` `62G`, `alexandrite` `10000G`, `fluorite` `20G`, `moon_stone` `25G`, `orichalc` `50G`, `peridot` `35G`, `pink_diamond` `10000G`, `ruby` `70G`, `sand_rose` `30G`, `topaz` `65G`, `jade` `75G`, `coin_copper` `10G`, `coin_silver` `100G`, `coin_gold` `1000G`) e 5 itens vanilla reaproveitados (`copper_ingot` `15G`, `gold_ingot` `25G`, `amethyst_shard` `60G`, `diamond` `100G`, `emerald` `80G`). Validadas via `ShippingPrices` em `MiningBaseTest`.
- **Validação (`.\gradlew.bat build test --rerun`):** `SizeableShippingTest` (1 teste cobrindo carga dos 5 JSONs reais, `sizedPriceOf`, round-trip `ShippingPriceSync.Snapshot` + `clientPrice`, depósito S/M/L de ovo, pagamento exato `190G`, 3 linhas distintas no resumo e round-trip `STREAM_CODEC`) e `AnimalToolsAndTreatsTest` (preço de `chicken_feed`). Integrado aos **631 testes em 124 suítes**, `0` falhas/erros/ignorados.

## Gatilho de avanço `first_shipping` — Fatia 51-C (30/12/2026)

- `PlayerShipping.pay(IAttachmentHolder, @Nullable Consumer<String> eventSink)` (com a sobrecarga existente `pay(IAttachmentHolder)` delegando para `EventTrigger.trigger` quando o holder é `ServerPlayer`) dispara `EventTrigger.FIRST_SHIPPING` quando `totalGold > 0L` (alinhado a `PlayerTrackerServer.java:111-113`), sem criar dependência fora de `core`.
- **Validação:** coberto em `AdvancementsTest.allFourteenCustomEventsTriggerFromTheirOwningSystems` (fila vazia não dispara; fila com item dispara `"first_shipping"`).
