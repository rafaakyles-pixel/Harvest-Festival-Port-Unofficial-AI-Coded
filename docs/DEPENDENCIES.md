# Dependências entre sistemas

Auditoria de 30/10/2026. **Aprovado pelo usuário em 30/10/2026.** A Fase 1 foi posteriormente autorizada e seu esqueleto validado; os pacotes permitidos continuam definidos em `STATUS.md`. A aprovação do grafo não autoriza antecipar sistemas das próximas fases. A distribuição permanece em mod único conforme `AGENTS.md`.

Fatia 20: cinco árvores e dois aspersores implementados em harvestfestival.crops, consumindo calendário, solo e remessas existentes. NPCs/lojas/missões são dependências externas de aquisição, mantidas fora da conclusão funcional; a previsão anterior de NPCs na 21 foi substituída: início na 22 ou 23 após o fechamento agrícola aprovado. Cobertura automatizada e limites manuais nos contratos de árvores/aspersores.

## Leitura do grafo

### Arquitetura de fronteiras e sequência de modularização (13/12/2026)

Por decisão explícita do responsável em 13/12/2026, o port adota arquitetura orientada a fronteiras para viabilizar futuro desmembramento em módulos ou mods separados após a conclusão do port, bem como pontes opcionais para mods externos, **sem alterar o gameplay percebido** nem quebrar saves existentes:

- **Níveis de ambição e invariantes:**
  - **Nível 1 (obrigatório):** cada sistema tem pacote próprio com API pública mínima e classes internas `package-private` (ou em subpacote interno); nenhum sistema acessa classes internas de outro nem forma ciclos no DAG. Validado automaticamente em `gradlew test` via `ArchitectureBoundaryTest` a partir da Fatia B1.
  - **Nível 2 (pontes sem especulação):** interfaces de serviço apenas onde houver substituto externo real plausível e baixo custo: `SeasonService` (`calendar` → Serene Seasons), `EconomyService` (`economy` → mods de moeda/economia), `ShippingValueService`/`ShippingService` (`shipping`, **mantido separado de `economy`** para integração com mod focado em shipping e precificação de Farmer's Delight/Starcatcher) e futuro `TownBuildingService` (`buildings` na Fatia 41). Não criar interfaces Java especulativas onde tags JSON/datapacks já bastam (`gifts`, `crops`, `minerals`, `cooking`/`fishing` externos, `knowledge`).
  - **Nível 3 (pós-port):** desmembramento físico em subprojetos Gradle ou mods separados (`hf-core`, `hf-calendar`, `hf-economy`, `hf-shipping`, `hf-farming`, `hf-village`, `hf-animals`, `hf-minerals`, `hf-knowledge`) avaliado e executado somente após concluir o port.
  - **Invariante de persistência:** todos os IDs de registro, attachments e schemas NBT (`harvestfestival:*`) permanecem idênticos.

- **Mapa de fronteiras (DAG alvo):**

| Pacote / Sistema | Subpacotes aprovados | Dependências permitidas |
| --- | --- | --- |
| `harvestfestival.core` | — | Apenas Minecraft / NeoForge (sem dependência de gameplay; hospeda `MOD_ID`, `OwnerAttachmentSync` e contratos mínimos) |
| `harvestfestival.calendar` | `.client`, `.command`, `.mixin` | `core` (+ `economy` apenas em `calendar.client` para leitura do saldo no HUD) |
| `harvestfestival.economy` | `.command` | `core` |
| `harvestfestival.shipping` | `.client` | `core`, `calendar`, `economy` (separado de `economy` por decisão de 13/12/2026) |
| `harvestfestival.player` | `.command`, `.mixin` | `core`, `calendar` (hospeda aniversário/tracking/memória de camas) |
| `harvestfestival.tools` | `.mixin` | `core`, `calendar`, `player` (sem dependência direta de `crops`) |
| `harvestfestival.crops` | `.mixin` | `core`, `calendar` (integra solo/ferramentas via tags e contrato mínimo) |
| `harvestfestival.town` | — | `core` |
| `harvestfestival.npcs` | `.client` | `core`, `calendar`, `economy`, `player`, `town` (sem depender de `shops` ou `quests`) |
| `harvestfestival.quests` | — | `core`, `calendar`, `economy`, `player`, `npcs` |
| `harvestfestival.shops` | `.client` | `core`, `calendar`, `economy`, `player`, `town`, `npcs`, `quests`, `buildings`, `shipping` |
| `harvestfestival.buildings` | `.client` | `core`, `calendar`, `economy`, `player`, `town`, `npcs` |
| `harvestfestival.knowledge` | `.client` | Consumidor de topo (`core`, `calendar`, `economy`, `shipping`, `player`, `npcs`, etc.); nenhum sistema de gameplay depende de `knowledge` |
| Futuros (Marco 5) | `gathering`, `animals` (+ `.client`), `minerals` | Respeitam o mesmo DAG sem ciclos ao serem criados |
| `harvestfestival` (raiz) | — | Apenas composição/bootstrap (`HarvestFestival`, `CreativeTabs`); **nenhum** sistema importa a raiz |

- **Sequência da Onda 1 (executada ANTES da Fatia 39):**
  1. **Fatia B1 (`core` + `ArchitectureBoundaryTest`):** extrair `MOD_ID` e `OwnerAttachmentSync` para `harvestfestival.core`, eliminar a dependência reversa sobre `HarvestFestival` e ativar `ArchitectureBoundaryTest` com *allowlist* temporária dos 4 ciclos atuais (`crops ↔ tools`, `npcs ↔ quests`, `npcs ↔ shops`, `player.command → npcs`) e dos mixins ainda concentrados em `tools.mixin`.
  2. **Fatia B2 (quebra dos 4 ciclos + serviços Nível 2):** eliminar os 4 ciclos por inversão mínima (tags/contratos de solo e corte; ponto de extensão de contexto/ações de chat no `npcs` para `shops` e `quests`; remoção do acoplamento `player.command → npcs`), introduzir `SeasonService` e `EconomyService` e zerar a *allowlist* de ciclos.
  3. **Fatia B3 (separação `economy` vs `shipping` + mixins por sistema):** extrair `harvestfestival.economy` (`PlayerGold` + `EconomyService`) e `harvestfestival.shipping` (`ShippingBox*`, `ShippingContent`, `ShippingItemHandler`, `ShippingQueue`, `PlayerShipping`, `ShippingPrices`, `ShippingValueService`, `MorningShippingSummary*`), distribuir os 10 mixins de `tools.mixin` para `calendar.mixin`, `crops.mixin`, `tools.mixin` e `player.mixin`, preservando 100% dos IDs/saves e removendo toda *allowlist* do `ArchitectureBoundaryTest`.

### Decisão de escopo e novos pacotes aprovados (06/12/2026)

Por decisão explícita do responsável em 06/12/2026, após a conclusão do plano de NPCs (Fatias 24–33):
- **Novos pacotes aprovados para a Fase 3 (produção e testes):**
  - `harvestfestival.knowledge` e `harvestfestival.knowledge.client` (calendário visual, livro de estatísticas extensível por tags, notas, caixa de correio e cartas);
  - `harvestfestival.buildings` e `harvestfestival.buildings.client` (templates modernos, blueprints, prévia 3D, fundação automática, avisos, `EntityAIBuild` e `BuildingFestival`);
  - `harvestfestival.gathering` (coleta diária sazonal ao redor da cidade, flores e ritual da Deusa);
  - `harvestfestival.animals` e `harvestfestival.animals.client` (vacas, ovelhas, galinhas, produtos `Sizeable`, cochos/ninhos/incubadora e `PageAnimals`);
  - `harvestfestival.minerals` (geração natural de minérios no Overworld/Deepslate e materiais/gemas para upgrades e aspersores, **sem dimensão de mina**).
- **Sistemas descartados do núcleo próprio → movidos para compatibilidade/integração na Fase 4:**
  - `fishing` próprio descartado (substituído por integração futura com **Starcatcher + Hands-On Fishing**);
  - `cooking` próprio descartado (substituído por integração futura com **Farmer's Delight + Hands-On Delight** e **MrCrayfish's Furniture Mod: Refurbished**);
  - Dimensão própria de `mining` (portal, andares, elevador e animais sombrios) descartada em favor de minérios no mundo em `harvestfestival.minerals` + uso de tags (`#c:ingots/copper`, `#c:ingots/gold`, `#c:ingots/silver`);
  - `MobHandler` (restrição de spawn hostil acima de Y=60) descartado: mantém spawn vanilla e adiciona fuga de mobs hostis na IA dos NPCs.
- **Ordem de marcos aprovada:** Marco 1 (`34–35` NPCs Vivos) → Marco 2 (`36–40` Interface Completa + Cenário 8) → Marco 3 (`41–45` Mundo Construível + Início Survival com Guia) → Marco 4 (`46-A/B/C` Alimentação Conjunta, Calendário Configurável/Tags Survival e Estufa `#harvestfestival:greenhouse_glass` preparada para **Serene Seasons**) → Marco 5 (`47` Coleta + Machado/Martelo → `48` Animais → `49` Minérios no Mundo + Ferreiro/Padre → `50` Correio/Quadro/Avanços/Festivais) → **`51` Reformulação Geral da UI (decisão de 22/12/2026, antes da Fase 4)**.

Prioridade aprovada pelo responsável em 05/12/2026: 23 testada e aprovada pelo responsável → 24, primeiro exemplar persistente de NPC → 25, quebra de ervas daninhas HF pela foice → 26, continuação de NPCs a delimitar. [Contrato aprovado da 24](porting/npcs.md). A resposta explícita «Aprovado» autoriza `harvestfestival.npcs`/`harvestfestival.npcs.client` para produção e testes e o recorte administrativo sem cidade, IA de rotina, dano e interação. Implementação pendente; não aprova outros pacotes. O ciclo NPC–cidade–construção–missões continua real; a proposta não o substitui por sistemas fictícios. A 25 usa tools/crops existentes e não depende dos NPCs, nem habilita coleta diária geral ou ferramentas especiais de madeira/pedra; 19-B permanece adiada.

`A --> B` significa **A usa B**, e não ordem de inicialização. O original contém ciclos e acesso indireto por `HFApi`/`HFTrackers`; portanto não existe uma ordenação topológica de todos os pacotes atuais. `LoadOrder` ordena registros, não elimina dependências de execução. O grafo abaixo resume relações funcionais; a matriz de imports ao final complementa com acoplamentos estáticos, inclusive de renderização e inicialização.

```mermaid
flowchart TD
  Produção[ Cultivos, animais, coleta e pesca ] --> Tempo[Calendário e atualizações diárias]
  Produção --> Ferramentas[Ferramentas e esforço]
  Produção --> Economia[Economia e rastreamento]
  Ferramentas --> Produção
  Mina[Mineração] --> Tempo
  Mina --> Ferramentas
  Mina --> Economia
  Cozinha[Culinária] --> Produção
  Cozinha --> Economia
  Lojas[Lojas] --> Economia
  Lojas --> Produção
  Lojas --> Mina
  Lojas --> Cozinha
  Lojas --> NPC[NPCs e relações]
  Lojas --> Missões[Missões]
  Lojas --> Construção[Construções]
  Construção --> Cidade[Cidades]
  Construção --> NPC
  Cidade --> Construção
  Cidade --> Missões
  NPC --> Cidade
  NPC --> Lojas
  NPC --> Missões
  NPC --> Tempo
  Missões --> NPC
  Missões --> Cidade
  Missões --> Produção
  Missões --> Mina
  Missões --> Cozinha
  Missões --> Lojas
  Festas[Festivais] --> Tempo
  Festas --> Construção
  Festas --> Cidade
  Festas --> Missões
  Festas --> Produção
  Festas --> Cozinha
  Festas --> Lojas
  Conhecimento[Livros, cartas, GUIs e coleções] --> Missões
  Conhecimento --> NPC
  Conhecimento --> Economia
  Conhecimento --> Festas
  Economia --> Tempo
  Economia --> Jogador[Dados do jogador]
  Jogador --> Missões
  Jogador --> Conhecimento
  Jogador --> NPC
  Tempo --> Base[API, registros, rede e persistência]
  Jogador --> Base
  Cidade --> Base
  Plugins[Integrações adiadas] --> Produção
  Plugins --> Lojas
  Plugins --> NPC
```

Os subsistemas também usam a base compartilhada; essas arestas repetidas foram omitidas do desenho. O nó produção é uma abreviação visual, não uma proposta de pacote único.

## Evidências e consequências

| Sistema consumidor | Dependências funcionais e evidência no original |
| --- | --- |
| Núcleo/API | `HFTrackers` referencia calendário, jogadores, cidades, animais e minas; `HFCore` registra blacklist de presentes. O núcleo atual não é independente. Contratos e utilitários precisam ser distinguidos dos registros de conteúdo. |
| Calendário | `CalendarServer`/handlers coordenam novo dia; `CalendarHUD` consulta ouro; `HFFestivals` importa construções, animais, culinária, notas e missões. Separar relógio básico de festivais na sequência de portagem. |
| Jogador/economia | `PlayerTrackerServer` contém missões, relações, cartas, estatísticas e rastreamento; `newDay` paga remessas e atualiza relações/cartas. `TileShipping` e `ShippingRegistry` usam dados do jogador. |
| Cultivos | `HFCrops` registra ingredientes, alimentação e preços; `TileCrop` usa calendário/rega; `SpecialRulesYear`/`SpecialRulesRanch` ligam sementes à cidade. |
| Ferramentas | `ItemHoe`/`ItemWateringCan`/`ItemSickle` operam cultivos; `ItemHammer`/`ItemAxe` operam recursos; `HFTools` inclui varas de `HFFishing`. Melhorias/reparo/bênção são serviços de missões/NPCs. |
| Animais | `AnimalStatsHF` usa clima, relações e atualizações diárias; ração/forragem vem de cultivos; produtos usam tamanhos/preços/culinária e concursos. |
| Coleta | `GatheringDaily` e `HFGathering` usam estações, blocos compartilhados e ferramentas de quebra; materiais entram em receitas, lojas e missões. |
| Pesca | `ItemFishingRod` depende da base de ferramentas; `FishingAPI`/loot usam estações, horários e níveis; criatório usa atualização diária. Peixes alimentam cozinha, remessas e missões. |
| Mineração | `MiningDaily` usa estação/dia; `MiningHelper` usa ferramentas, loot, rastreamento e teleporte; `MineManager` persiste a distribuição das minas. Animais sombrios reutilizam conteúdo animal. |
| Culinária | `HFIngredients`/`HFRecipes` unem cultivos, produtos animais, coleta e peixes; `CookingHelper`/livro usam receitas aprendidas. Geladeira e utensílios reutilizam inventários/renderização do núcleo. |
| Cidades/construções | `TownDataServer` mantém edifícios, missões e festivais; `HFBuildings` referencia NPCs; `PlaceableNPC`/`PlaceableMoveIn` e `EntityAIBuild` fecham o ciclo cidade–construção–NPC. |
| NPCs/relações | `HFSchedules` usa calendário e locais de edifícios; saudações consultam missões/lojas; `GiftRegistry` e `HFGifts*` usam produtos dos vários sistemas e relações do jogador. |
| Lojas | `HFShops` reúne NPCs, edifícios, cultivos, animais, materiais, receitas e varas; requisitos consultam calendário, amizade, missões e histórico de obtenção/remessas. |
| Missões | `QuestDataServer` funciona sob jogador ou cidade; missões concretas usam todos os sistemas produtivos, NPCs, lojas e construções. Separar motor de missões de catálogo/recompensas permite iniciar antes do conteúdo completo. |
| Festivais | `HFFestivals`, `BuildingFestival` e `QuestContest*` unem calendário, cidade, estruturas, animais, culinária, cartas e lojas sazonais. É uma das últimas fatias de conteúdo. |
| Conhecimento/interfaces | `GuiStats`, páginas de coleções e relações consultam os sistemas respectivos; cartas podem aceitar missões. GUIs específicas devem acompanhar a fatia do sistema proprietário, e não esperar uma fase única de interface. |
| Integrações | `plugins` adapta APIs externas aos registros internos: Aquaculture → pesca/cozinha/lojas; BOP → cultivos/coleta/cozinha; IE → cultivos/receitas externas; Blood Magic → lojas/NPCs; CraftTweaker → registros; Buttons/Morpheus → calendário/sono (comentados). Todas adiadas. |

## Ordem sugerida de portagem

Esta ordem propõe **fatias internas**, não a cópia sequencial dos pacotes acoplados. Cada futura tarefa precisa de critérios verificáveis e da fase autorizada.

1. **Fase 1, esqueleto:** confirmar combinação Minecraft/NeoForge/Java/Gradle; compilar e abrir o mod vazio.
2. **Contratos e infraestrutura sem dependências de gameplay:** identificadores, registros, configuração, tags/dados, serialização e rede. Evitar copiar o agregador `HFTrackers` como fundação monolítica.
3. **Dados básicos do jogador e relógio:** saldo, aniversário, data/estação, persistência, sincronização e notificação de novo dia; sem catálogos de festivais, missões ou relações completos.
4. **Economia básica e conteúdo compartilhado:** registro de preços, remessas, pagamento diário, cesta, flores e itens/blocos de apoio; validar salvar/reabrir mundo e pagamento uma única vez.
5. **Ferramentas mínimas + coleta:** ações e esforço, rochas/madeira e recursos sazonais; adicionar apenas os contratos necessários a cultivos e mineração.
6. **Cultivos + ferramentas agrícolas:** primeira fatia semente–plantio–rega–novo dia–colheita–remessa; depois demais cultivos, árvores e aspersores. Desbloqueios comerciais entram quando lojas/cidade existirem.
7. **Animais:** alimentação–dia–produção–remessa, reprodução e saúde; concursos ficam para festivais.
8. **Pesca:** vara–captura–remessa; depois armadilha/criatório. **Mineração:** dimensão–andar–minério–saída, depois elevador, renovação e criaturas sombrias. Ambas reutilizam ferramentas/dados; a ordem entre elas pode ser trocada após conferir seus registros de conteúdo.
9. **Culinária:** ingredientes já existentes, utensílios, preparo, geladeira e livro; obtenção de receitas por NPC ainda desacoplada do motor culinário.
10. **Contratos de cidade, edifícios, NPC e missão:** estabelecer referências por identificador e dados persistidos; fatia integrada de uma cidade, um edifício, um morador e um diálogo. O original exige resolver o ciclo, não escolher arbitrariamente um pacote inteiro primeiro.
11. **Relações, rotinas e lojas:** presentes/amizade, horários, compras com ouro/materiais e construção pelo carpinteiro; adicionar serviços de melhoria/reparo.
12. **Conteúdo de missões e progressão:** apresentações, tutorial, desbloqueios de cidade, amizade/receitas e pedidos recorrentes; ligar condições comerciais e ferramentas.
13. **Festivais completos:** cenários, convites, visitantes/lojas, concursos e recompensas; começar por um festival e validar restauração do cenário.
14. **Cobertura final:** coleções/notas/avanços e recursos de interface restantes, configurações e comportamento multiplayer. Persistência e UI essenciais já devem acompanhar cada fatia anterior.
15. **Integrações externas:** somente mediante solicitação explícita, na fase apropriada; não restaurar código comentado automaticamente.

## Prioridade vigente — fechamento agrícola antes dos NPCs

Atualização de 25/11/2026: 21-B aceita globalmente. Novas correções distribuídas em C.1 (queda/seleção de frutos), C.2 (cópia de troncos/frutas pelo botão central) e D.1 (cópia de sementes dos cultivos), com regressão em E e aceite anterior aos NPCs. São complementos separados de inverno/camas, nos sistemas existentes, sem novos pacotes aprovados ou APIs presumidas. Ordem e critérios em [STATUS](STATUS.md#distribuição-dos-ajustes-solicitados-em-25112026); demais complementos obrigatórios mantidos.

Em 23/11/2026, responsável confirmou a fatia 20 aprovada e adiou NPCs para a fatia 22 ou 23, após entrega e aceite de A–E (clima diário, chuva/agricultura, inverno, camas por dimensão e dedicado/multiplayer) e dos complementos servidor vazio, substituição de plantas após morte e controle de umidade. A 21 inicia esse fechamento; a necessidade de distribuí-lo também na 22 define o início dos NPCs na 23. Escopo e critérios centralizados em [STATUS](STATUS.md). Complementos dependentes de NPCs, incluindo aquisição por lojas/missões e serviços de melhoria/reparo, ficam após os NPCs. Não altera o grafo estático nem autoriza novos pacotes ou divergências; a substituição de plantas exige conferir suas dependências de coleta antes da implementação.

Histórico da sequência 19–21, preservado abaixo: a previsão anterior de NPCs na 21 foi substituída pela decisão acima.

Atualização posterior do responsável: executar apenas 19-A (Nabo Robusto), ampliada para ausência de estação no Nether/End em todos os cultivos HF. 19-B (nether wart HF, inclusive saco) adiada integralmente, preservando vanilla; decisões específicas reavaliadas se retomada. Esta revisão sucede o escopo da 19 no parágrafo abaixo, sem alterar 20-A/B/etc. nem início dos NPCs na 21.

O responsável definiu a sequência executiva: 19 para nabo de tutorial e nether wart, com escopo do prompt aprovado e ajustes de recorte compatíveis com esta sequência; 20 para concluir árvores frutíferas e aspersores em subfatias 20-A, 20-B etc.; desenvolvimento de NPCs iniciado na 21. Essa decisão prevalece sobre a ordem sugerida acima quanto ao início de NPCs: animais, pesca, mineração e culinária completos não são pré-requisitos gerais para começar esse trabalho.

O grafo estático permanece evidência das dependências originais. Antes de cada entrega, conferir os caminhos realmente consumidos e delimitar o mínimo necessário, particularmente o ciclo NPC–cidade–construções–missões. Não simular sistemas ausentes para forçar a nova ordem nem antecipá-los integralmente. Os subrecortes da 20 e o primeiro recorte concreto da 21 serão definidos após levantamento, com APIs verificadas, persistência e critérios de conclusão próprios. Novos pacotes concretos serão registrados em STATUS quando delimitados. A Fase 3 e as pendências existentes permanecem vigentes.

Revisão da 20 em 21/11/2026: A entrega infraestrutura funcional de árvores **e** aspersores, com pessegueiro e velho definitivos; B completa verão (laranja/banana e integração do pêssego); C completa outono (maçã/uva); D entrega ferro e fecha variantes; E integra/corrige cobertura dentro da 20. B/C/D dependem tecnicamente da A; máquinas consomem calendário/solo, não lojas/árvores. A deve coordenar três passagens globais crescer→secar→regar, preservando o ciclo vigente e sem force-load proposto. Templates são dados de árvores, sem importar construções/cidade. Aquisição por lojas/missões e alimentação conjunta permanecem dependências externas explícitas, sem impedir o fechamento funcional dos dois sistemas e sem substitutos inventados. Contratos de [árvores](porting/arvores-frutiferas.md) e [aspersores](porting/aspersores.md) registram evidência, APIs exatas, critérios e decisões específicas; proposta anterior preservada ali como substituída. Reutilizar pacotes aprovados crops/tools/calendar/player, sem novo pacote de sistema. 19-A aceita globalmente, com relato de plantio normal do Nabo Robusto; 19-B adiada integralmente. A previsão anterior de NPCs na 21 foi substituída: início na 22 ou 23 após o fechamento agrícola aprovado.

## Pontos de corte possíveis

| Corte hipotético | Contratos que precisariam atravessar a fronteira | Custo/limite |
| --- | --- | --- |
| Base + calendário/economia | Data, novo dia, jogador, remessas, tags e registros | Viável após remover dependências reversas de `HFTrackers`/registros. O núcleo original ainda conhece os consumidores. |
| Agricultura e pecuária | Rega, alimentação, produtos, tamanhos e calendário | Compartilham forragem, ferramentas, cozinha e concursos; separar requer adaptadores de conteúdo. |
| Pesca | Níveis de ferramenta, loot, espécies, receitas, preços | Corte relativamente localizado; loja, missões e cozinha precisam registrar integrações sem dependência circular. |
| Mineração | Dimensão/teleporte, ferramentas, materiais e progresso | Precisa desacoplar criaturas sombrias de animais e recompensas/serviços de NPCs. |
| Culinária | Ingredientes/receitas por dados, inventários e desbloqueios | Catálogo atual referencia diretamente outros sistemas; interfaces por tags permitiriam corte. |
| Vida na cidade | NPCs, construções, lojas, relações, missões e festivais | Forte componente cíclico; manter unido seria mais simples que separar um mod por pacote. |
| Compatibilidade externa | Registros públicos dos sistemas internos | Melhor fronteira para adaptadores opcionais; não exige vários mods. |

Estes cortes são análise arquitetural, não uma mudança da decisão de mod único nem aprovação para criar pacotes.


## Matriz de dependências estáticas observadas

Extraída dos imports ativos `joshie.harvest.*` de todos os arquivos Java do pacote consumidor, removendo comentários. Destinos são os primeiros segmentos abaixo de `joshie.harvest`; imports do próprio pacote foram omitidos. Não inclui acessos indiretos via `HFApi`, reflexão ou JSON e não é uma ordem de portagem. `raiz` indica classes como `HarvestFestival`.

| Pacote consumidor | Pacotes usados diretamente |
| --- | --- |
| `animals` | `api`, `calendar`, `core`, `raiz`, `tools` |
| `api` | `buildings`, `calendar`, `cooking`, `core`, `crops`, `npcs`, `raiz` |
| `buildings` | `api`, `core`, `mining`, `npcs`, `raiz`, `town` |
| `calendar` | `animals`, `api`, `buildings`, `cooking`, `core`, `knowledge`, `mining`, `npcs`, `quests`, `raiz`, `town` |
| `cooking` | `animals`, `api`, `core`, `crops`, `fishing`, `gathering`, `quests`, `raiz` |
| `core` | `animals`, `api`, `buildings`, `calendar`, `cooking`, `crops`, `fishing`, `knowledge`, `mining`, `npcs`, `player`, `quests`, `raiz`, `shops`, `tools`, `town` |
| `crops` | `api`, `buildings`, `calendar`, `core`, `gathering`, `raiz`, `shops`, `town` |
| `fishing` | `api`, `calendar`, `cooking`, `core`, `gathering`, `knowledge`, `npcs`, `raiz`, `tools`, `town` |
| `gathering` | `api`, `core`, `raiz`, `tools`, `town` |
| `knowledge` | `animals`, `api`, `buildings`, `calendar`, `cooking`, `core`, `crops`, `fishing`, `mining`, `npcs`, `player`, `quests`, `raiz`, `shops`, `tools`, `town` |
| `mining` | `animals`, `api`, `buildings`, `calendar`, `core`, `npcs`, `raiz`, `tools`, `town` |
| `mixin` | `api`, `fishing` |
| `npcs` | `animals`, `api`, `buildings`, `calendar`, `cooking`, `core`, `fishing`, `gathering`, `knowledge`, `mining`, `player`, `quests`, `raiz`, `shops`, `town` |
| `player` | `api`, `calendar`, `core`, `knowledge`, `npcs`, `quests`, `raiz`, `town` |
| `plugins` | `api`, `core`, `crops`, `raiz`, `shops` |
| `quests` | `animals`, `api`, `buildings`, `calendar`, `cooking`, `core`, `crops`, `fishing`, `gathering`, `knowledge`, `mining`, `npcs`, `player`, `raiz`, `shops`, `tools`, `town` |
| `shops` | `animals`, `api`, `buildings`, `calendar`, `cooking`, `core`, `crops`, `fishing`, `gathering`, `knowledge`, `mining`, `npcs`, `player`, `quests`, `raiz`, `tools`, `town` |
| `tools` | `animals`, `api`, `calendar`, `core`, `crops`, `fishing`, `raiz` |
| `town` | `api`, `buildings`, `calendar`, `core`, `gathering`, `knowledge`, `mining`, `npcs`, `quests`, `shops` |
