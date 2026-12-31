# Ouro e aniversários — contratos vigentes

Consultar para dados do jogador, sincronização e aniversários. Na 21-E, o isolamento inicial de ouro/aniversário foi reproduzido e corrigido por depurador nas duas JVMs clientes (sem HUD); em 23/12/2026, o responsável **validou manualmente o HUD de ouro e aniversário sem vazamento** (mantendo a checagem para menus/telas futuros ainda não exercitados em 2 clientes). Histórico em [arquivo](../archive/README.md).

Na 21-D, `harvestfestival:bed_memory` acrescenta memória individual de camas exclusivamente no servidor, serializada em `points` (dimensão → três coordenadas), imutável e preservada por `copyOnDeath()`. Na **Fatia B3**, `BedMemoryMixin` passou ao subpacote dono `harvestfestival.player.mixin` (`harvestfestival.player.mixins.json`). O ciclo normal de salvamento conserva reconexão/reinício; não altera ouro/aniversário/remessas nem o respawn vanilla. Por decisão do responsável, saves existentes começam sem entradas e não importam RespawnConfig. Origem por cama, momento da captura, substituição, ausência de remoção automática, matriz dimensional, APIs e limites no [contrato de esforço/sono](ferramentas.md#memória-individual-de-camas--fatia-21-d).

> **Nota modular (Fatia B3):** `PlayerGold` (`harvestfestival:gold`) e `GoldCommands` (`/hf gold`) foram extraídos para `harvestfestival.economy` e `harvestfestival.economy.command` (com acesso via `EconomyService`), preservando IDs de attachment, codec, sincronização ao titular e comportamento descritos abaixo.

### Comportamento e limites da fatia

- Referências consultadas: `player/stats/Stats`, `StatsServer`, `PlayerLoader` e `player/command/HFCommandGold`. Saldo inicial zero, armazenamento `long`, valores negativos permitidos e soma com overflow de 64 bits preservados, sem teto ou clamp adicional.
- O original mantém dados por UUID fora da entidade. No port, o attachment `harvestfestival:gold` é salvo pelo ciclo vanilla/NeoForge de dados do jogador. `copyOnDeath()` preserva o ouro na substituição da entidade ao renascer. Não há migração dos arquivos `HF/<UUID>.dat` de 1.12.2 nesta fatia.
- Atualizado na quarta fatia e na Fatia 36: `PlayerGold.get(Player)` permite leitura no cliente; `set/add` continuam recebendo `ServerPlayer`. Comandos executam no servidor. O attachment sincroniza o saldo somente ao dono; o HUD de ouro foi entregue na Fatia 36 (`CalendarHudOverlay`).
- Traduções dos comandos em JSON `en_us` e `pt_br`. Ouro não depende de lojas ou remessas.

### APIs verificadas na versão exata

Conferidas nas fontes locais `neoforge-26.2.0.93-sources.jar` e `build/moddev/artifacts/minecraft-patched-26.2.0.93-sources.jar`, e confirmadas por compilação/execução:

| Necessidade | API usada |
| --- | --- |
| Registro do dado | `DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID)` e registro no `IEventBus` do mod |
| Valor inicial e persistência | `AttachmentType.builder(() -> 0L).serialize(Codec.LONG.fieldOf("gold"))`; nesta versão, `serialize` recebe `MapCodec` |
| Leitura/alteração | `ServerPlayer.getData/setData` com fornecedor do attachment |
| Preservação no renascimento | `AttachmentType.Builder.copyOnDeath()` |
| Comandos | `RegisterCommandsEvent` no `NeoForge.EVENT_BUS`, Brigadier e `EntityArgument.player()` |
| Permissão administrativa | `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)`, equivalente ao nível 2 usado pelo original |
| Mensagens | `CommandSourceStack.sendSuccess` e `Component.translatable` |

O payload é um composto com campo `gold` de 64 bits dentro de `neoforge:attachments` / `harvestfestival:gold`. O salvamento acompanha autosave e saída normal do jogador/mundo; não é uma gravação síncrona de disco a cada comando.
Quarta fatia aprovada pelo usuário e implementada em 02/11/2026. O original `StatsServer.syncGold` envia `PacketSyncGold` apenas ao jogador proprietário, com um long de 64 bits; o cliente atualiza seus próprios dados. O port mantém o codec persistente e `copyOnDeath`, sem pacote próprio nem mensagem cliente → servidor para alterar ouro. Na 21-E, `OwnerAttachmentSync` substitui a sobrecarga de codec da sincronização para contornar o envio inicial sem filtro no NeoForge alvo.

APIs reconferidas nas fontes locais de NeoForge 26.2.0.93 e Minecraft correspondente na 21-E: `AttachmentSync.syncUpdate` aplica `sendToPlayer`, incluindo o titular entre os destinatários; **`syncInitialAttachments` não aplica esse filtro**, corrigindo a afirmação anterior deste contrato. `AttachmentSyncHandler.write` sem bytes no caminho inicial faz o NeoForge omitir o attachment. O handler do port suprime esse caminho e escreve o valor completo nas atualizações filtradas por `holder == recipient`. `IAttachmentHolder.syncData` reenvia ouro/aniversário nos eventos `PlayerLoggedInEvent`, `PlayerRespawnEvent` e `PlayerChangedDimensionEvent`, disparados após a sincronização inicial em `PlayerList`/`ServerPlayer`. Um attachment ausente envia remoção e conserva o padrão zero/vazio. Trata-se de adaptação à implementação exata do NeoForge, sem mudança de gameplay, formato salvo, mixin ou HUD. Na **Fatia B1**, `OwnerAttachmentSync` foi extraído para `harvestfestival.core` sem referências a pacotes de gameplay: os 5 anexos sincronizados ao titular (`PlayerGold.GOLD`, `PlayerBirthday.BIRTHDAY`, `PlayerRelationships.RELATIONSHIPS`, `PlayerQuests.QUESTS` e `PlayerTracking.TRACKING`) registram-se uniformemente via `OwnerAttachmentSync.registerForRefresh(...)`, enquanto `HarvestFestival` invoca `OwnerAttachmentSync.register()`.

`PlayerGold.get(Player)` disponibiliza a leitura do espelho ao HUD e às telas do mod. Na **Fatia 36** (aprovada globalmente em 07/12/2026), `CalendarHudOverlay` (`harvestfestival.calendar.client`) passa a exibir continuamente o saldo do titular retornado por `PlayerGold.get(mc.player)` no canto superior direito (editável via `/hf edit gold`). Alterações pela API do mod continuam restritas a `ServerPlayer`. Ler o attachment de outro jogador no cliente não fornece seu saldo real. Nenhuma classe exclusiva do cliente foi importada pelo código comum.
### Original e decisões do responsável

No original, `StatsServer.setBirthday` copia a data corrente quando o aniversário ainda é nulo; `SyncHandler.onPlayerLogin` chama essa rotina na entrada. A data inclui dia, estação e ano, persiste em `Birthday` e chega somente ao titular por `PacketSyncBirthday`/`StatsClient`. `PlayerTrackerServer` possui disparo `birthday` quando o ano corrente é maior que 1; `GreetingTime` consulta anos decorridos. Esses efeitos e a atribuição automática não foram portados.

NPCs já têm aniversários no original: `HFNPCs.register` recebe dia/estação e constrói `CalendarDate` com ano padrão 1; `NPC` guarda essa data. `CalendarHelper.isDateSame` compara somente dia/estação. `ContainerNPCGift` multiplica pontos por 10 no aniversário, sujeito à aceitação do presente e ao marcador de relacionamento `BIRTHDAY_GIFT`. A cidade também possui uma data de fundação chamada `birthday` em `TownDataServer`, utilizada no cálculo de anos. Relações, presentes, cidade e seus efeitos não integram esta fatia.

**Extensões/decisões do responsável:** tabela independente de aniversários de NPCs por identificador e datapack (sem entidade ou catálogo); jogador inicialmente sem data e sem atribuição na entrada; representação anual sem ano; definição/limpeza exclusivamente administrativas nesta fatia. A existência de aniversários de NPCs é original; a nova base orientada a JSON é a extensão.

### Formato persistido e API

`BirthdayDate(Season, int)` reutiliza `Season` (`StringRepresentable` com `Season.CODEC`) e a validação de `CalendarDate.of`, com dias de 1 a `CalendarDate.DAYS_PER_SEASON` (30). O codec valida estação/dia; a comparação anual ignora o ano de `CalendarDate`. Na rede (`BirthdayDate.STREAM_CODEC`), usa `StreamCodec.composite` (`ByteBufCodecs.idMapper` + `VAR_INT`) em vez de `ByteBufCodecs.fromCodec`, sem alterar o formato NBT persistido em disco.

Attachment `harvestfestival:birthday`, dentro dos attachments do jogador: composto com campo opcional `date`, cujo valor contém `season` (spring/summer/autumn/winter) e `day` inteiro. Ausência é representada por attachment inexistente ou composto sem `date`; não há data sentinela nem ano artificial persistido. `clear` grava `Optional.empty()` pelo `setData`, permitindo sincronizar a limpeza. `copyOnDeath()` conserva o estado no renascimento.

`PlayerBirthday.get(Player)` lê também o espelho cliente; `getFrom(IAttachmentHolder)` expõe leitura sobre holders de anexo. `set(ServerPlayer, BirthdayDate)` e `clear(ServerPlayer)` (e `clearOn(IAttachmentHolder)`) alteram o dado no servidor. Na **Fatia 38**, a escolha única pela `CalendarScreen` (`ChooseBirthdayPayload` / `CalendarBirthdaySelection`) valida estação/dia (`1..30`) e autorização estrita (`sender == target`) e chama `PlayerBirthday.trySetOnce` / `trySetOnceOn` diretamente sobre o attachment existente `PlayerBirthday.BIRTHDAY`, permitindo definir somente quando ausente; redefinição ou limpeza permanecem restritas a `/hf birthday`. Detalhes em [Conhecimento e interfaces](knowledge.md).

Os comandos seguem o estilo do ouro: `/hf birthday [player] get`, `set <season> <day>` e `clear`; alvo omitido usa o executor jogador, console informa jogador conectado, nomes e seletores de jogador único são aceitos. Todos os comandos desta fatia exigem `LEVEL_GAMEMASTERS`. Dias inválidos são recusados, sem clamp; estações reutilizam `CalendarCommands.seasonArgument`/`getSeason` e aceitam maiúsculas/minúsculas.

### Regras de NPC por datapack

Uma regra por `data/harvestfestival/birthdays/<namespace>/<caminho>.json`, com `{"season":"spring","day":15}`. Estação JSON usa os nomes minúsculos e dia deve ser inteiro de 1 a 30. O caminho identifica o titular, sem exigir registro de NPC. O arquivo de teste `test_example.json` foi removido na Fatia 45.1; restam os **19 arquivos** de aniversário dos NPCs em `data/harvestfestival/birthdays/harvestfestival/`.

`NpcBirthdays.get(Identifier)` devolve data opcional; `isBirthday(Identifier, CalendarDate)` é consulta pura e devolve falso para ID ausente. A tabela é somente do servidor, sem sincronização de catálogo. A recarga prepara uma tabela nova e publica um mapa imutável inteiro. Vale o arquivo de maior precedência por caminho. Arquivo efetivo inválido é descartado com aviso `Ignoring NPC birthday <caminho>`; **não** recupera a regra inferior. Demais arquivos continuam; remoções e alterações aparecem na recarga seguinte.

### APIs conferidas e validação automatizada

Fontes locais `neoforge-26.2.0.93-sources.jar` e `minecraft-patched-26.2.0.93-sources.jar`: `AttachmentType.Builder.serialize(MapCodec)`, `copyOnDeath`, `sync(BiPredicate, StreamCodec)`, cópia em `AttachmentInternals`, `ByteBufCodecs.fromCodec/optional`, `IdentifierArgument.id/getId`, `Commands.hasPermission(LEVEL_GAMEMASTERS)`, `AddServerReloadListenersEvent`/`addListener`, `SimplePreparableReloadListener.prepare/apply` e `ResourceManager.listResources`. `FallbackResourceManager` e `MultiPackResourceManager` resolvem precedência. A compilação confirmou as chamadas utilizadas.

Onze testes novos: dois de data (limites/codec e comparação anual), cinco de jogador (ausência inicial, definir/limpar e reler NBT comprimido, isolamento, cópia na morte e codificação de rede), quatro de tabela (inválidos junto de válida, consultas, precedência/remoção entre recargas e arquivo superior inválido sem fallback). Os testes de precedência usam `PathPackResources` e `MultiPackResourceManager` reais sobre diretórios temporários. O teste de morte usa reflexão exclusivamente em `src/test` para executar a rotina privada de cópia de titulares do NeoForge com seu flag `copyOnDeath`, sem construir servidor ou simular morte no jogo.

Na 21-E houve inspeção real: cliente HFTester1 recebeu dados privados do remoto HFTester2 na entrada. `StatsServer.syncBirthday`/`syncGold` do original foram reconferidos: enviam somente ao titular. A correção usa o mesmo `OwnerAttachmentSync` para ambos; entrada, atualização isolada, limpeza, reinício/reconexão, troca dimensional e renascimento foram revalidados por depurador, lendo titular e remoto nos dois sentidos. Cenário 8 encerrado; evidência e limites no [registro da 21-E](../archive/fatia-21-e-validacao-integrada.md). Dois testes novos dos handlers registrados; build com 354 testes efetivamente executados, zero falhas. Consultas administrativas verificam somente o servidor.

## Validação consolidada

Ouro: 3 testes iniciais. Aniversários: 11 novos, suíte total 37; correção booleano/texto: 1 novo, suíte total 38. Single player aceito com limites históricos; dedicado conforme fatia 8, sem encerrar espelho cliente. A mensagem test usa Boolean.toString; retorno Brigadier continua 1/0. Escolha pelo jogador e efeitos adiados.

Comandos de ouro: /hf gold [player] get|set|add; set/add recebem valor. PlayerGold.addTo é a soma reutilizada por remessas.

---

## Relacionamento com NPCs — Fatias 27 e 28

### Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/`:
- `api/player/RelationshipType.java`: `RelationshipType.NPC` define máximo de `50000` RP.
- `api/npc/RelationStatus.java`: `MET` permanente (`isPermenant = true`), `TALKED`/`GIFTED` diários (`isPermenant = false`, `isSeasonal = false`), `CHRISTMAS_GIFT`/`BIRTHDAY_GIFT` sazonais (`isSeasonal = true`), `MARRIED` permanente.
- `player/relationships/RelationshipData.java` e `RelationshipDataServer.java`: mapa por NPC com padrão `0`, clamp `[0, 50000]`; `talkTo` concede `+100` RP e marca `TALKED` apenas uma vez por dia, além de marcar `MET`; `gift` ignora se já possui `GIFTED`, não marca `GIFTED` quando `amount == 0`, e marca `GIFTED` ao somar os RP; `newDay` remove status não permanentes (e remove sazonais apenas na troca de estação); bloco comentado de casamento (`propose`, `isEllegibleToMarry`, `MARRIAGE_REQUIREMENT = 50000`, `MARRIED` permanente).
- `npcs/gui/ContainerNPCGift.java`: no aniversário do NPC (sem `BIRTHDAY_GIFT`), marca `BIRTHDAY_GIFT` e multiplica os RP por `10`.
- `knowledge/gui/stats/relations/button/ButtonRelationsNPC.java`: `hearts = (int) (((double) relationship / 50000) * 10)`, equivalente a `5000` RP por coração (0..10).
- `player/command/HFCommandRelationship.java`: `/hf relationship [player] <npc|all|clear> ...`, leitura e soma de RP.

### Formato persistido e API

- `RelationStatus` (`harvestfestival.player`): enum `StringRepresentable` com `MET` (permanente), `TALKED` (diário), `GIFTED` (diário), `BIRTHDAY_GIFT` (sazonal), `CHRISTMAS_GIFT` (sazonal, ordinal 4) e `MARRIED` (permanente, adicionado ao final na fatia 33 para preservar ordinais `0..4` de rede e compatibilidade retroativa com saves sem `"married"`) (`CODEC` + `STREAM_CODEC`).
- `RelationshipData` (`harvestfestival.player`): record imutável `(Map<Identifier, Integer> points, Map<Identifier, Set<RelationStatus>> statuses)` com constantes `MIN_POINTS = 0`, `MAX_POINTS = 50_000`, `MARRIAGE_REQUIREMENT = MAX_POINTS`, `MAX_HEARTS = 10`, `POINTS_PER_HEART = 5_000`, `DAILY_TALK_BONUS = 100`, `BIRTHDAY_GIFT_MULTIPLIER = 10`, `CHRISTMAS_GIFT_MULTIPLIER = 5` e `CHRISTMAS_DAY = 25` (`isChristmas` verdadeiro em `winter` 25). `giveGift(npcId, qualityPoints, npcBirthday, christmas)` (mantendo sobrecarga de 3 parâmetros) ignora se já `GIFTED`, prioriza `×10` (`BIRTHDAY_GIFT`) e, no `else if`, aplica `×5` (`CHRISTMAS_GIFT`) na 1ª vez da estação no Natal, somando com clamp `[0, 50_000]` + `GIFTED` quando `delta != 0`. `resetDaily` limpa `TALKED`/`GIFTED` todo dia e `BIRTHDAY_GIFT`/`CHRISTMAS_GIFT` somente na troca de estação, preservando `MET` e `MARRIED`.
- **Casamento (Fatia 33):** `spouseId()` (determinístico por ordem lexicográfica de `Identifier`), `isMarried()`, `isMarriedTo(npcId)`, `hasMarriageEligibleCandidate(Predicate<Identifier>)`, `canPropose(npcId, marriageCandidate)` e `propose(npcId, marriageCandidate)` (exige `marriageCandidate == true`, jogador solteiro e `points(npcId) >= 50_000`; marca `MARRIED` e `MET`, máximo 1 cônjuge por jogador; sem penalidade `-500` RP na recusa e sem conquista legada, por divergência documentada do vestígio comentado da 0.6.x).
- **Aniversário ativo do jogador (Fatia 32):** conforme leitura de `player/PlayerTrackerServer.java` (`today.getYear() > 1 && CalendarHelper.isDateSame(today, stats.getBirthday())`), `PlayerBirthday.onNewDay(NewDayEvent)` envia `harvestfestival.player.birthday.today` aos jogadores conectados cujo aniversário definido coincida com `today` e `today.year() > 1` (`isBirthdayNotificationDue`/`birthdayAnnouncement`), mantendo a decisão de não atribuir aniversário automaticamente na entrada.
- Attachment `harvestfestival:relationships` em `PlayerRelationships`: `AttachmentType.builder(() -> RelationshipData.EMPTY).serialize(RelationshipData.MAP_CODEC).copyOnDeath().sync(new OwnerAttachmentSync<>(RelationshipData.STREAM_CODEC))`; também reenviado ao titular em `OwnerAttachmentSync.refresh` (login, respawn e troca de dimensão).
- API pública: `PlayerRelationships.get/getPoints/getHearts/hasStatus/getSpouseId/isMarried/isMarriedTo` (leitura no servidor e espelho cliente do titular); `setPoints/addPoints/clearPoints/clearAllPoints/talkTo/giveGift/propose` restritas a `ServerPlayer`; `PlayerRelationships.newDay(NewDayEvent)` executa `resetDaily` nos jogadores conectados (limpando `TALKED`/`GIFTED` na virada de dia e `BIRTHDAY_GIFT` na troca de estação).
- **Limitação herdada / decisão de arquitetura:** assim como `PlayerShipping`, `PlayerRelationships.newDay` percorre `event.getServer().getPlayerList().getPlayers()` (jogadores conectados na virada). Jogadores offline na virada mantêm `TALKED` caso tenham saído no mesmo dia antes de uma virada offline.
- Comandos administrativos em `RelationshipCommands` (`/hf relationship [player] get <npc|all> | set <npc|all> <value> | add <npc|all> <delta> | clear [<npc>]`), com `LEVEL_GAMEMASTERS`, recebendo o fornecedor de IDs de NPCs (`Supplier<? extends Collection<Identifier>>`, desacoplado de `NpcRegistry` na Fatia B2 via composição em `HarvestFestival`) e mensagens traduzíveis em `en_us.json` e `pt_br.json`.

### APIs conferidas e validação (Fatias 27 e 28)

- Conferidas nas fontes locais `minecraft-patched-26.2.0.93-sources.jar`: `Codec.unboundedMap`, `ByteBufCodecs.map`, `ByteBufCodecs.collection`, `StreamCodec.composite` (até 12 campos), `Identifier.CODEC`/`Identifier.STREAM_CODEC`.
- **Testes novos (Fatia 27):** 7 em `PlayerRelationshipsTest` (estado padrão/NBT vazio, round-trip `CODEC` + NBT comprimido, isolamento entre titulares, `copyOnDeath` via `AttachmentInternals`, `STREAM_CODEC`, clamp `[0, 50_000]` + cálculo de corações nos limiares exatos, `talkTo` único/dia + reset diário no `NewDayEvent` + `clear`/`clearAll`) e 1 em `OwnerAttachmentSyncTest` (omissão no pacote inicial sem filtro e envio completo na atualização ao titular).
- **Testes novos (Fatia 28):** 3 em `RelationshipGiftTest` (round-trip `CODEC`/NBT e `STREAM_CODEC` com `GIFTED`/`BIRTHDAY_GIFT` + leitura de save legado só com `met`/`talked`; `giveGiftOn` único/dia e `qualityPoints == 0` sem `GIFTED`; multiplicador `×10` 1×/estação, clamp em 0 para negativo e reset diário de `GIFTED` vs sazonal de `BIRTHDAY_GIFT`).
- **Testes novos (Fatia 32):** 2 em `RelationshipGiftTest` (ordinais `0..4`, `CHRISTMAS_GIFT ×5` em `winter` 25 1×/estação, prioridade de `BIRTHDAY_GIFT ×10` sobre Natal, round-trip NBT/`STREAM_CODEC`, reset diário vs sazonal; notificação de aniversário com data ausente, ano 1 suprimido, ano `>= 2` ativo e chaves `en_us`/`pt_br`).
- **Testes novos (Fatia 33):** 1 em `RelationshipGiftTest` (6 testes totais na classe): ordinal `MARRIED` (`5`), permanência em reset diário/sazonal, elegibilidade apenas com NPC casável e `>= 50_000` RP, recusa de segunda proposta mantendo cônjuge único, round-trip NBT e `STREAM_CODEC`.

---

## Tracking de itens obtidos e enviados — Fatia 37-A

### Evidência consultada no original

Leitura estática em `reference/original-1.12.2/src/main/java/joshie/harvest/`:
- `player/tracking/Tracking.java`, `TrackingServer.java` e `TrackingClient.java`: mantêm `obtained` (`Set<ItemStackHolder>`), `shipped` (`Set<StackSold>`), `recipes`, `notes`, `unread` e `mineFloorReached`; `addAsObtained` registra o item e sincroniza ao titular (`PacketSyncObtained` / `PacketSyncObtainedSet`).
- `player/tracking/TrackingServer.newDay`: ao liquidar `toBeShipped`, soma em `shipped` e marca o item em `obtained` (no original filtrado por `CollectionHelper.isInShippingCollection`).
- `tools/ToolEvents.java`: `ItemPickupEvent` chama `addAsObtained` para ferramentas; demais chamadas em `cooking/`, `fishing/`, `mining/`, `quests/` e `shops/` cobrem obtenção por culinária, pesca, mineração, missões e lojas.

### Formato persistido, eventos e API

- `TrackingData` (`harvestfestival.player`): record imutável `(Set<Identifier> obtained, Map<Identifier, Long> shipped, Set<Identifier> learnedNotes, Set<Identifier> readNotes)` (com construtor retrocompatível de 2 argumentos) e `EMPTY`, normalização no construtor (ignora entradas `null`, quantidades `<= 0L` e garante o invariante `readNotes ⊆ learnedNotes`), `MAP_CODEC`/`CODEC` (`obtained`, `learned_notes` e `read_notes` opcionais ordenados lexicograficamente — compatível com saves existentes sem esses campos — e `shipped` opcional via `Codec.unboundedMap(Identifier.CODEC, Codec.LONG)`) e `STREAM_CODEC` de 4 campos (`ByteBufCodecs.collection` + `ByteBufCodecs.map` com `ByteBufCodecs.VAR_LONG`). Recebe lotes liquidados de `harvestfestival.shipping.PlayerShipping` via `PlayerShipping.addShippedListener` registrado na composição raiz em `HarvestFestival` (chamando `PlayerTracking.recordShippedBatchOn`).
- Métodos puros de consulta e mutação em `TrackingData` consumidos pelo `StatsBookSnapshot` (Fatias 39-A/B): `hasObtained(Identifier)`, `shippedCount(Identifier)`, `obtainedCount()`, `totalShippedCount()` (soma saturada em `Long.MAX_VALUE`), `markObtained(Identifier)`, `recordShipped(Identifier, long)`, `recordShippedBatch(Map<Identifier, Long>)`, `hasLearnedNote(Identifier)`, `hasReadNote(Identifier)`, `isNoteUnread(Identifier)`, `learnNote(Identifier)`, `learnNotes(Collection<Identifier>)`, `markNoteRead(Identifier)` e `clearNotes()`.
- Attachment `harvestfestival:tracking` em `PlayerTracking`: `AttachmentType.builder(() -> TrackingData.EMPTY).serialize(TrackingData.MAP_CODEC).copyOnDeath().sync(new OwnerAttachmentSync<>(TrackingData.STREAM_CODEC))`, registrado também em `OwnerAttachmentSync.registerForRefresh(TRACKING)` para reenvio ao titular em login, respawn e troca dimensional.
- API pública em `PlayerTracking`: leitura no servidor e espelho cliente do titular via `get(Player)`, `hasObtained(Player, Identifier|Item|ItemStack)`, `getShippedCount(Player, Identifier|Item)`, `hasLearnedNote(Player, Identifier)`, `hasReadNote(Player, Identifier)` e `isNoteUnread(Player, Identifier)`; escrita restrita a `ServerPlayer` via `markObtained`, `recordShipped`, `learnNote`, `learnNotes` e `markNoteRead` (e variantes `*On(IAttachmentHolder, ...)`). Na Fatia 39-B, `PlayerTracking.NoteLearnedListener` (`setNoteLearnedListener` conectado na composição raiz a `NoteDefinition::notifyLearned`) notifica o jogador no chat na primeira vez que aprende uma nota sem acoplar `player` a `knowledge`.
- Eventos de aquisição no servidor (`PlayerTracking.registerEvents`, filtrados por `instanceof ServerPlayer`): `ItemEntityPickupEvent.Post` (quando `!original.isEmpty() && current.getCount() < original.getCount()`), `PlayerEvent.ItemCraftedEvent` (`event.getCrafting()`) e `PlayerEvent.ItemSmeltedEvent` (`event.getSmelting()`).
- **Divergências intencionais registradas:**
  - Identificação por `Identifier` de item (`BuiltInRegistries.ITEM.getKey`) e contagem `long` em vez de `ItemStackHolder`/metadado numérico `1.12.2` (`StackSold`).
  - Marcação em `obtained` para qualquer item coletado do chão, fabricado, fundido ou enviado via remessa (sem exigir `CollectionHelper.isInShippingCollection`, mantendo o escopo simplificado para `GuiStats` após descarte de culinária/pesca do núcleo).
  - `recipes` e `mineFloorReached` permanecem fora deste contrato (culinária/pesca e dimensão de mineração adiadas/descartadas); `notes` e `readNotes` foram integrados na Fatia 39-B diretamente em `TrackingData` para reaproveitar o mesmo attachment sincronizado ao titular e manter o DAG sem que `quests`/`shops` importem `knowledge`.

### APIs conferidas e validação

- Conferidas nos fontes locais `minecraft-patched-26.2.0.93-sources.jar` e `neoforge-26.2.0.93-sources.jar` (e compiladas no build): `ByteBufCodecs.VAR_LONG`, `ItemEntity.playerTouch` (`EventHooks.fireItemPickupPost`), `ResultSlot.checkTakeAchievements` (`EventHooks.firePlayerCraftingEvent`), `FurnaceResultSlot.checkTakeAchievements` (`EventHooks.firePlayerSmeltedEvent`).
- **Testes novos (Fatia 37-A):** 4 em `PlayerTrackingTest` (padrão vazio/normalização/saturação/lote, round-trip `MAP_CODEC`/NBT comprimido/`STREAM_CODEC`, isolamento/ignorar vazio+ar/`copyOnDeath` via `AttachmentInternals`, e integração `PlayerShipping.depositInto`/`pay` somando `shipped` e marcando `obtained` sem dupla contagem) e 1 em `OwnerAttachmentSyncTest` (`trackingNeverEntersUnfilteredInitialPacketButUpdatesRemainComplete`). Limite: testes não simulam `ServerPlayer` real disparando eventos de coleta/craft/fornalha nem execução em `runClient`/multiplayer.

---

## Gatilhos de avanços (`EventTrigger` — Fatia 51-C)

- **`PlayerGold` (`harvestfestival.economy`):** `MILLIONAIRE_THRESHOLD = 1_000_000L` e `isMillionaire(long)`. `set`, `add` e novas sobrecargas `setOn`/`addTo(holder, amount, eventSink)` disparam `EventTrigger.MILLIONAIRE` sempre que o saldo resultante for `>= 1_000_000L`. **Divergência:** no original (`PlayerTrackerServer.java:115`) era verificado apenas no `newDay`; no port dispara imediatamente ao atingir o limiar (cobrindo remessas, missões e `/hf gold`).
- **`PlayerBirthday` (`harvestfestival.player`):** `dailyAdvancementEvents(Optional<BirthdayDate>, CalendarDate)` calcula os eventos do `onNewDay`: `first_christmas` (via `RelationshipData.isChristmas(today)`), `birthday` (via `isBirthdayNotificationDue`, ano `> 1`), e os 6 marcos sazonais — `today.year() >= 2` (`SPRING`→`cucumber`, `SUMMER`→`tomato`, `AUTUMN`→`eggplant`) e `today.year() >= 3` (`SPRING`→`strawberry`, `SUMMER`→`corn`, `AUTUMN`→`green_pepper`). **Divergência:** no original (`PlayerTrackerServer.java:128-146`) usava `yearsPassed` desde a fundação da cidade em `if/else if`; no port usa `CalendarDate.year()` (alinhado a `min_year` em `shops/general.json`, pois `Town` não persiste `birthday` e `player` não depende de `town`) com dois `if` independentes para não travar o pai caso o jogador alcance diretamente o ano 3.
- **`PlayerRelationships` (`harvestfestival.player`):** `FRIEND_THRESHOLD = RelationshipData.POINTS_PER_HEART` (`5_000`) e `isFriendThresholdReached(int)`. `setPointsOn`, `addPointsOn`, `talkToOn` e `giveGiftOn` (com sobrecargas públicas aceitando `@Nullable Consumer<String> eventSink`) disparam `EventTrigger.MAKE_FRIEND` ao atingir `>= 5_000` RP (conforme `RelationshipDataServer.java:74`).
- **Validação:** coberto em `AdvancementsTest.allFourteenCustomEventsTriggerFromTheirOwningSystems` (suíte total: **134 suítes / 689 testes**, `0` falhas/erros/ignorados).
