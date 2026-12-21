# Notas de portabilidade

Referência técnica de entrada. Leia a cada tarefa; consulte somente os contratos pertinentes abaixo.
Histórico não faz parte da leitura inicial. Regras de manutenção na seção 9 de `AGENTS.md`.

## Escopo e alvo

- Original: `reference/original-1.12.2/`, branch `1.12.2-0.6.X`, somente leitura; conteúdo até 0.6.x.
- TODOs e vestígios não constituem compromisso de implementação; ambiguidades exigem consulta ao responsável.
- Minecraft 26.2 / NeoForge 26.2.0.93; ModDevGradle 2.0.148, Gradle 9.2.1, toolchain Java 25.
- Identidade definida pelo responsável em 25/11/2026: port quase idêntico ao original, priorizando atualizações para o ambiente moderno. Na 21-C foram aprovadas altura completa da dimensão e classificação moderna de precipitação por bioma/posição; a classificação agrícola aprovada na 21-B permanece independente. Decisões e adaptações concretas em [Calendário](porting/calendario.md#inverno-físico-e-visual--fatia-21-c).
- Mod único `harvestfestival`, versão técnica `0.1.0-dev`. Fase e pacotes autorizados: [STATUS](STATUS.md).
- Não prometer migração de saves 1.12.2; as fatias implementadas não realizam essa migração.
- Grafo e prioridade executiva em [DEPENDENCIES](DEPENDENCIES.md): 20 aprovada; fechamento agrícola A–E e complementos de servidor vazio, substituição de plantas após morte e controle de umidade, além das correções de queda/caixa de seleção dos frutos registradas em [Árvores](porting/arvores-frutiferas.md), antes dos NPCs, adiados para a 22 ou 23. Escopo e critérios em [STATUS](STATUS.md#sequência-aprovada-pelo-responsável--fechamento-agrícola--npcs-na-22-ou-23). Complementos dependentes de NPCs ficam após os NPCs; integrações específicas continuam adiadas em [FEATURES](FEATURES.md). Decisão de 23/11/2026, sem implementação nesta revisão.

## Consulta por sistema

20, 21-A/B/C/C.1/C.2 aceitas globalmente, incluindo decay, sem ampliar cobertura dedicada/multiplayer; remoção sazonal sem drop. No pedido da D, o responsável aprovou também toras vanilla maduras, conversão conservadora de saves e farinha nas posições originais vinculadas, além da cópia dos 20 cultivos atuais/D.1 antecipada. Nenhum teste individual adicional foi relatado. Contratos em [Árvores](porting/arvores-frutiferas.md) e [Cultivos](porting/cultivos.md#cópia-dos-cultivos--antecipação-da-21-d1). D/camas completamente validada e aprovada pelo responsável, com contrato em [Ferramentas](porting/ferramentas.md#memória-individual-de-camas--fatia-21-d); depois E e complementos agrícolas conforme dependências, sem encerrar cenário 8. NPCs seguem adiados até fechamento agrícola e aceites; critérios em [STATUS](STATUS.md).

Leia o documento correspondente antes de alterar o sistema ou implementar um consumidor de seu contrato.
As APIs verificadas e os formatos persistidos ficam nesses documentos, junto às limitações da verificação.
Não há tabela global acumulativa nem diário de fatias neste arquivo.

| Quando consultar | Contrato vigente |
| --- | --- |
| Constantes compartilhadas (`HfCore.MOD_ID`), tags/contratos mínimos (`HfTags`, `SoilContract`, `SickleContract`), `OwnerAttachmentSync`, `NpcChatHooks`, pontes `SeasonService`/`EconomyService`/`ShippingValueService` e guarda arquitetural (`ArchitectureBoundaryTest`, Onda 1 `B1–B3`) | [Núcleo e fronteiras](porting/core.md) |
| Bloco/item `harvestfestival:calendar`, `CalendarScreen`, snapshot de festivais/aniversários e escolha única de aniversário pelo jogador (Fatia 38); `harvestfestival:stats_book`, `StatsBookScreen`, coleções extensíveis por tags e guia inicial de notas (Fatias 39-A/B) | [Conhecimento e interfaces](porting/knowledge.md) |
| Base de NPCs e 19 NPCs iniciais da vila (fatias 24, 26–35), nomes padronizados, diálogos, presentes, rotinas diárias/festivas (`NpcSchedule`), IA/dano/respawn (`NpcTownRespawn`), lojas, missões e casamento | [NPCs](porting/npcs.md) |
| Motor de missões (`QuestRegistry`, `PlayerQuests`, `QuestEngine`, `QuestActions`, `QuestCommands`, 11 missões iniciais) | [Missões](porting/quests.md) |
| Lojas e comércio (`ShopRegistry`, `ShopHours`, `ShopStockData`, `ShopTransactions`, `NpcShopScreen`, 6 lojas iniciais, requisitos de missão/casamento e bloqueio em festivais) | [Lojas](porting/shops.md) |
| Base persistente de cidades por dimensão (`TownSavedData`), âncoras, habitantes, edifícios (`TownBuildingRecord`) e comando `/hf town` (fatias 29, 35 e 41-A) | [Cidades](porting/town.md) |
| Templates data-driven (`BuildingRegistry`, piloto `carpenter`), validação de terreno, fundação automática, ponte `TownBuildingService`, `BlueprintItem` e `/hf building` (fatia 41-A) | [Construções](porting/buildings.md) |
| Ouro (`harvestfestival.economy`), relacionamentos com NPCs (`GIFTED`/`BIRTHDAY_GIFT`/`CHRISTMAS_GIFT`/`MARRIED`), tracking, attachments, sincronização, aniversários do jogador (notificação `year > 1`) e NPCs | [Jogador](porting/jogador.md) |
| Relógio, datas, clima diário/previsão, festivais (`FestivalRegistry`/`FestivalData`/`shops_open`/`/hf festival`), virada do dia e consumidores de `NewDayEvent` | [Calendário](porting/calendario.md) |
| Caixa (`harvestfestival.shipping`), fila, preços por item/tag (`ShippingValueService`), resumo matinal, venda e pagamento | [Remessas](porting/remessas.md) |
| Enxada/regador/foice até mystril, carga/área/nível/durabilidade, água, esforço e solo | [Ferramentas](porting/ferramentas.md) |
| Cultivos até a 19-A, estação nula no Nether/End para todos os HF; 19-B integralmente adiada com levantamento preservado; transformação em vanilla, grama dupla, loot e política delimitada | [Cultivos](porting/cultivos.md) |
| Árvores frutíferas: produtor persistente independente dos troncos, migração conservadora, templates, folhas/frutos e adaptações aprovadas na 20 | [Árvores frutíferas](porting/arvores-frutiferas.md) |
| Aspersores velho/ferro: ordem diária, tanque e transferência implementados; aquisição externa adiada | [Aspersores](porting/aspersores.md) |

Abas e destino criativo dos itens: [Abas criativas](porting/abas-criativas.md). Desde 14/11/2026, itens novos devem receber destino explícito nas abas aprovadas. Isso não encerra cenário 8.

Continuidade agrícola e intenção futura de milho em duas camadas, adiada até texturas/recorte próprios, em [FEATURES](FEATURES.md#sequência-agrícola-pendente); evidências corrigidas de reflexão/handlers em [Cultivos](porting/cultivos.md). Planos transitórios removidos após implementação por autorização do responsável; roteiros manuais somente na resposta final.

Aceites globais das fatias 15, 16, 17, 18 e 19-A registrados em [STATUS](STATUS.md), sem inferir resultados individuais de testes; na 19-A o responsável relatou plantio normal do Nabo Robusto. Evidências, contratos implementados e levantamento da continuidade agrícola nos contratos de [Cultivos](porting/cultivos.md) e [Ferramentas](porting/ferramentas.md). Ampliação futura da foice para vegetação vanilla permanece fora da 20; cenário 8 e dedicado/multiplayer permanecem pendentes.

### Contratos transversais e decisões obrigatórias

- Estrutura de alimentação de todos os alimentos será implementada conjuntamente em uma fatia posterior, por decisão explícita do responsável ao aprovar a fatia 16. Produtos HF desta expansão permanecem sem alimentação; isso não representa paridade alimentar com o original.
- Todo item novo adicionado em uma fatia deve incluir textura do original, conforme condição explícita do responsável em 13/11/2026. Registrar proveniência/licença e distinguir inspeção de arquivo de validação em jogo. Não alterar AGENTS.md sem autorização específica.
- Plantio de sementes exige solo arado válido no bloco clicado antes de tentar o 3×3, por solicitação explícita de 14/11/2026. É divergência autorizada do original, que valida cada destino sem essa condição central; contrato e evidência em [Cultivos](porting/cultivos.md).
- A Fase 3 deve completar o gameplay de cada sistema em fatias verificáveis; mínimos aprovados não equivalem a sistema completo. Pendências agrícolas, incluindo relação com ferramentas vanilla e solo compartilhado, pertencem à Fase 3, não ao polimento. Diretriz reafirmada em 12/11/2026; detalhes em [Ferramentas](porting/ferramentas.md).
- Servidor é autoridade dos dados; ouro/aniversário sincronizam apenas ao titular. Comandos administrativos consultam o servidor.
- O calendário deriva do relógio persistente do Overworld; não criar segundo calendário. A sequência técnica persistente de eventos aprovada na fatia 10 identifica atualizações, não mede dias ou tempo; contrato em [Calendário](porting/calendario.md).
- Consumidor agrícola resolve estação nula no Nether/End para todos os cultivos HF, por aprovação ampliada da 19-A. Demais dimensões mantêm estação global; plantas existentes nessas duas dimensões murcham na próxima virada processada. Não altera relógio nem plantas vanilla. 19-B adiada integralmente; suas decisões específicas serão reavaliadas se retomada.
- `NewDayEvent` notifica uma transição observada; não compensa dias pulados nem promete transação durável contra crash.
- Remessas fixam preço no depósito e pagam na próxima virada com o jogador conectado. Não pagam offline nem ao reconectar; comportamento aceito em 08/11/2026.
- A escolha de aniversário pelo jogador foi entregue na Fatia 38 em `CalendarScreen` / `CalendarBirthdaySelection` (definição única quando ainda vazio, reutilizando `PlayerBirthday.BIRTHDAY` com autorização estrita ao titular); redefinição/limpeza seguem restritas a `/hf birthday` e efeitos adicionais além da notificação permanecem fora de escopo.
- **Decisões de escopo e compatibilidade (06/12/2026):** descartados do núcleo próprio pesca (`fishing`), culinária (`cooking`), dimensão de mineração e `MobHandler` (mantém spawns vanilla); substituídos na Fase 4 por integrações orientadas a tags com **Farmer's Delight + Hands-On Delight**, **Starcatcher (+ Hands-On Fishing)**, **MrCrayfish's Furniture Mod: Refurbished** e **Serene Seasons**, além de `harvestfestival.minerals` no mundo e tags comuns (`#c:ingots/copper`, `#c:ingots/gold`, `#c:ingots/silver`, `#harvestfestival:building_stone`).
- **Adaptações survival aprovadas (06/12/2026):** NPCs fogem de mobs hostis e sofrem dano/respawn (Fatia 35); início survival via ritual da Deusa terá guia in-game sem geração natural da flor; edifícios terão fundação/base automática e avisos na prévia; calendário terá duração configurável, e inverno rigoroso ganhará Estufa por tag (`#harvestfestival:greenhouse_glass`).
- **Arquitetura de fronteiras (13/12/2026):** Nível 1 obrigatório (pacotes em DAG, API mínima, internos restritos, `ArchitectureBoundaryTest`, mixins por sistema), Nível 2 em pontes reais (`SeasonService`, `EconomyService`, `ShippingValueService`/`shipping` separado de `economy`, futuro `TownBuildingService`), Nível 3 pós-port; Onda 1 (`B1–B3`) antes da Fatia 39, sem mudar gameplay nem IDs/saves (`harvestfestival:*`). Mapa e sequência em [DEPENDENCIES](DEPENDENCIES.md#arquitetura-de-fronteiras-e-sequência-de-modularização-13122026).
- Cultivos avaliam farmland com `moisture=7` ou precipitação agrícola antes da passagem diária de solo; sem precipitação, secagem 7→3→0 e retorno à terra sem planta seguem vigentes. Integração 21-B, tag de biomas aprovada e regra distinta de preparo/carga em [Cultivos](porting/cultivos.md#chuva-agrícola--fatia-21-b). Migração de prepared_soil e pisoteio da fatia 11 mantidos, sem compensação retroativa. Clima diário em [Calendário](porting/calendario.md#clima-diário--fatia-21-a); inverno físico/visual permanece na C.
- Rega ampliada por autorização de 16/11/2026: qualquer bloco pode iniciar a área existente, com alterações/custos somente em solos aceitos pelas regras; regadores são exceção à negação de uso da política vanilla. Geometria, permissões e limites em [Ferramentas](porting/ferramentas.md#ampliação-autorizada-da-rega--16112026).

## Validação e pendências obrigatórias

Os registros de aceites anteriores abaixo preservam sua cobertura na época. Menções históricas a cenário8/dedicado pendentes são sucedidas pela matriz final da 21-E, sem ampliar as variantes efetivamente exercitadas.

- Fase 2 encerrada pelo responsável em 08/11/2026 com ressalva do cenário 8; Fase 3 autorizada.
- Cenários 1–7 e 9 aceitos conforme cobertura e limitações registradas na [fatia 8](archive/fatia-08-validacao-integrada.md).
- Isso não atribui execução a variantes não observadas, incluindo variantes mutadoras de permissões e repetições adicionais de testes de datapack.
- **Cenário 8 encerrado na 21-E após correção:** inspeção real nos dois clientes comprovou titular, isolamento, atualização, limpeza, reinício/reconexão, troca dimensional e renascimento exercitados. Correção do envio inicial sem filtro do NeoForge 26.2.0.93 no [contrato do jogador](porting/jogador.md); evidência no registro da E, sem ampliar cobertura dos demais sistemas.
- Essa obrigação **já integra o aceite do complemento visual do regador**. Barra/tooltip de água, mensagens administrativas e testes de codec não comprovam espelho de ouro/aniversário.
- Roteiro existente: seção “Roteiro integrado completo” da [fatia 8](archive/fatia-08-validacao-integrada.md). Não criar documento vazio nem adiar a obrigação para outra interface.
- Regressão dedicada atual: [fatia 21-E](archive/fatia-21-e-validacao-integrada.md), concluída em 03/12 por amostras conforme orientação do responsável, com matriz, evidências e limites separados por cenário. Correções de sincronização inicial e farinha revalidadas; contrato da farinha em [Árvores](porting/arvores-frutiferas.md). Inspeção de attachments executada por depurador local, sem HUD; usar `--init-script src/test/validation/21e-debug.init.gradle` nos dois runs e portas loopback 5005/5006. Pausas prolongadas causam timeout; retomar imediatamente após cada leitura.
- A pendência não autoriza antecipar HUD de ouro/aniversário ou calendário visual.
- Fatia 9 aceita em single player em 09/11/2026, sem relato individual por passo; dedicado/multiplayer continuam pendentes.
- Indicadores do regador confirmados funcionais pelo responsável nesta solicitação em 14/11/2026. Substitui a pendência visual dos registros anteriores; não encerra cenário 8 nem dedicado/multiplayer.
- Fatia 11: farmland compartilhada aceita pelo responsável em 12/11/2026 («Testado e aprovado»), em single player, sem detalhamento individual dos cenários. Esse aceite não encerra cenário 8, indicadores, dedicado ou multiplayer; texturas tiveram confirmação separada. Evidência e cobertura em [Ferramentas](porting/ferramentas.md).
- Fatia 10: teste final aprovado pelo responsável em 12/11/2026, sem ampliar cobertura além do ciclo single player entregue. Build anterior aprovado, 24 testes novos/81 totais executados. Cobertura em [Cultivos](porting/cultivos.md); dedicado/multiplayer e cenário 8 continuam pendentes. Texturas da enxada/regador confirmadas separadamente pelo responsável em 12/11/2026 como correspondentes ao original; barra/tooltip e cenário 8 permanecem pendentes.

- Fatia 12 e correções aceitas globalmente pelo responsável em 14/11/2026 («Confirmado a fatia»), sem ampliar cobertura individual, dedicado/multiplayer, cenário 8 ou indicadores do regador. Contrato em [Cultivos](porting/cultivos.md).

## Ambiente consolidado

Preferência expressa do responsável em 05/12/2026: não controlar aplicativos nem realizar testes manuais no PC sem solicitação explícita. Leituras, alterações documentais e build foram autorizados nesta tarefa de planejamento. Essa autorização não inclui runClient, servidor de jogo ou sessões manuais; não atribuir ao agente os testes/aceites informados pelo responsável.

Na raiz `C:\dev\harvest-festival-port`, em PowerShell; variáveis somente do processo:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.13.9-hotspot'
$env:GRADLE_USER_HOME = 'C:/gradle-home'
New-Item -ItemType Directory -Path 'build/tmp' -Force | Out-Null
$env:TEMP = (Resolve-Path 'build/tmp').Path
$env:TMP = $env:TEMP
.\gradlew.bat build '-Dorg.gradle.jvmargs=-Xmx1G -Dfile.encoding=COMPAT' --max-workers=2 --console=plain
```

- Java 21 é o launcher Gradle deste ambiente; a toolchain de compilação/testes/jogo permanece Java 25.
- Para reexecutar testes: `build test --rerun` com os mesmos argumentos. `test UP-TO-DATE` não comprova nova execução.
- Para cliente: substituir `build` por `runClient`. Perfil atual em `run/client1`; saves/datapacks/logs ficam nessa pasta.
- Servidor + dois clientes: configuração e comandos reutilizáveis na [fatia 8](archive/fatia-08-validacao-integrada.md).
- Temporários locais resolveram a falha de loopback observada; caminho ASCII e `COMPAT` resolveram a falha observada do executor de testes.
- Quedas `EXCEPTION_ACCESS_VIOLATION` em `glfw.dll`: causa não determinada, sem bug do mod comprovado.
- Avisos OSHI/Perflib não impediram carregamento/menu observados; isso não demonstra inocuidade em qualquer situação.
- Nenhuma configuração global alterada. Incidentes e procedimentos anteriores permanecem no [histórico](archive/README.md).

## Equivalências e limites de verificação

- Fatia 25 implementada em [Ferramentas](porting/ferramentas.md#fatia-25--foice-nas-ervas-daninhas-hf): foice nas ervas daninhas HF (`harvestfestival:weed` via tag `sickle_weeds`, `SickleArea.isTarget`, `FieldWeedBlock.onDestroyedByPlayer` -> `creativeBreak` sem loot/custos no criativo); `runClient`/dedicado/cenário 8 pendentes. Fatia 24 implementada em [NPCs](porting/npcs.md): entidade `HfNpcEntity`, `NpcRegistry` data-driven, `NpcChatScreen` dedicada e os 4 NPCs iniciais (`goddess`, `yulif`, `jade`, `jamie`). Não inclui flores/folhas/vegetação vanilla; coleta diária geral, ferramentas especiais madeira/pedra e 19-B adiadas.

- Fatia 23: pesos de morte configuráveis e apresentação murcha em [Cultivos](porting/cultivos.md#fatia-23--pesos-da-morte-e-apresentação-murcha); área criativa sem custos/nível em [Ferramentas](porting/ferramentas.md#fatia-23--área-da-foice-no-criativo). Divergências autorizadas, sem mixin/pacote novo ou migração de mortos. NPCs na 24, com plano aprovado no contrato próprio; coleta diária geral, ferramentas especiais de madeira/pedra e 19-B continuam adiadas.

- Servidor vazio e umidade configurável: contratos vigentes em [Calendário](porting/calendario.md#servidor-vazio--fatia-22-a) e [Ferramentas](porting/ferramentas.md#controle-de-umidade--fatia-22-c). `calendar.mixin.EmptyServerClockMixin` cancela `ServerClockManager.tick` somente pela opção/vazio, sem evento equivalente; pausa automática moderna permanece independente. Substituição na morte e 13 recursos autorizados com coleta normal em [Cultivos](porting/cultivos.md#esclarecimentos-após-o-aceite--12112026); conversão especial por machados/martelos HF continua no sistema dessas ferramentas.

| Original 1.12.2 | Direção de portagem |
| --- | --- |
| `OreDictionary`, metadados e IDs fixos | Tags, registros modernos, JSON; variantes nos catálogos |
| Receitas/preços/cultivos em Java | Dados e regras declarativas, definidos na fatia correspondente |
| `WorldSavedData`, NBT manual | Escolher mecanismo por escopo; attachments já verificados para jogador, sem presumir APIs dos demais sistemas |
| `HFTrackers` | Contratos básicos e composição gradual conforme dependências |
| Pacotes/proxies | Rede moderna e isolamento cliente; verificar APIs específicas por sistema |
| `WorldProvider`, dimensões numéricas | Reavaliar mineração/clima na versão alvo |
| GUIs, TESR, OpenGL | Reimplementar conforme a versão alvo |

Direções arquiteturais não são aprovação de APIs concretas. Verificações exatas e suas evidências estão nos contratos por sistema.

## Mixins e itens não verificados

- Clima diário: `harvestfestival.calendar.mixin.DailyWeatherMixin` substitui `ServerLevel.advanceWeatherCycle` apenas em tipos `minecraft:overworld`; nenhuma API/evento equivalente nas fontes exatas 26.2.0.93. Previsão, rede, transições, comandos e limites em [Calendário](porting/calendario.md#clima-diário--fatia-21-a). Renderização sazonal específica continua fora da 21-A.

- Árvores, 23/11/2026: `crops.mixin.TreeTrunkMixin` observa a mutação real em `LevelChunkSection.setBlockState` dentro de `LevelChunk.setBlockState` para encerrar vínculos sem depender de eventos parciais de quebra/colocação; `crops.mixin.TreeRandomTickMixin` preserva sorteios nos dois pontos originais quando os troncos HF já não existem, usando `ServerLevel.tickChunk` (pacote dono `harvestfestival.crops.mixin` a partir da B3). Eventos disponíveis não cobrem essas operações integralmente; fontes exatas, persistência/migração, snapshots e testes em [Árvores frutíferas](porting/arvores-frutiferas.md).
- Frutos, C.1: `crops.mixin.FruitSupportMixin` envolve `ServerPlayerGameMode.removeBlock` para observar remoção efetiva por jogador, inclusive criativo, após cancelamentos/permissões. Evento de quebra é anterior à remoção e loot não cobre criativo; por isso não substituem esse ponto. Reutiliza `TreeTrunkMixin` para invalidar confirmações por alterações/restauração, sem mudar vínculos. API exata 26.2/26.2.0.93, geometria, divergência autorizada e limites em [Árvores](porting/arvores-frutiferas.md#suporte-e-seleção-dos-frutos--fatia-21-c1).

- Abóbora vanilla lisa 26.2 e adaptações da grama aprovadas em 18/11/2026; fontes/APIs e diferenças em Cultivos. Alternativa de abóbora própria não adotada (suas APIs não foram verificadas). Ramo visual sazonal e callbacks originais da grama não observados em jogo; par coerente é adaptação aprovada. Sem mixin novo.

- Original tem exatamente 2 mixins de cliente; levantamento completo em [mixins originais](archive/mixins-originais.md).
- Inverno: `calendar.mixin.WinterPrecipitationMixin` adapta as consultas de formação em `ServerLevel.tickPrecipitation`; `calendar.mixin.WinterParticlesMixin`, exclusivo do cliente, cancela `ClientLevel.tickWeatherEffects` conforme o último clima não ensolarado. Eventos modernos atendem colunas e neblina, mas não essas duas interceptações sem substituir dados dimensionais. Fontes exatas, justificativas, alcance e validação em [Calendário](porting/calendario.md#inverno-físico-e-visual--fatia-21-c).
- Anzol: equivalente para reconhecer vara HF no renderizador **não verificado**. Investigar extensão moderna; renderizador próprio é alternativa, sem decisão aprovada.
- Access transformers, reflexão e provedores antigos devem ser reavaliados caso a caso, sem cópia automática.
- Árvores/aspersores da 20 implementados nos pacotes existentes, com exceção dimensional própria, copa integral protegida, autonomia sem dono e flags de espécie/sincronização integral aprovados. Ajuste de 23/11: folhas obtíveis por tesoura ou Silk Touch, metades maduras independentes e par juvenil mantido por decisão explícita; detalhes no contrato de árvores. APIs, saves, recursos e validações nos contratos; cliente sem inspeção visual autorizada, dedicado/multiplayer pendentes. Nenhuma migração/conversão vanilla→HF ou aquisição substituta.
- Fatia 11: `harvestfestival.tools.mixin.FarmlandBlockMixin`, subpacote aprovado explicitamente pelo responsável. Alvo `FarmlandBlock.randomTick`, injeção HEAD cancelável para solos participantes por tag; impede hidratação/secagem aleatória concorrendo com o ciclo diário. A fonte exata 26.2.0.93 não oferece evento cancelável nesse método. Queda e ticks de obstrução permanecem vanilla/NeoForge. Evidências, limites e migração em [Ferramentas](porting/ferramentas.md).

- Fatia 14: `harvestfestival.tools.mixin.PlayerSleepAccessor`, autorizado explicitamente pelo responsável, escreve somente `Player.sleepCounter` no desmaio com sono instantâneo. Fonte exata 26.2.0.93 não expõe setter/evento equivalente; decisão coletiva de sono continua no motor. Aplicação à classe transformada testada; aceite global da fatia 14 informado pelo responsável em 15/11/2026, sem detalhamento individual do sono. Contrato em [Ferramentas](porting/ferramentas.md).

- Memória de camas: `player.mixin.BedMemoryMixin` envolve a chamada de `ServerPlayer.setRespawnPosition` na lambda de `startSleepInBed`, para identificar origem por cama e registrar somente atribuição aceita. Eventos exatos 26.2.0.93 não oferecem conjuntamente origem e confirmação posterior ao cancelamento; polling perde alterações intermediárias. Captura por tag, persistência individual e adaptações no [contrato](porting/ferramentas.md#memória-individual-de-camas--fatia-21-d).

## Histórico e manutenção

- [Índice dos registros preservados](archive/README.md): texto anterior integral, dividido por assunto/fatia; propostas antigas não prevalecem sobre decisões posteriores.
- Atualizar contratos por sistema no lugar, preservando decisões substituídas no histórico quando necessário.
- Acrescentar aqui apenas decisões transversais, pendências obrigatórias ou uma linha de índice para novo sistema.
- Não acrescentar resumos por fatia, listas globais de APIs ou logs de build. A meta é manter esta entrada estável durante a portagem.


Memória de camas por dimensão implementada na 21-D, sucedendo o adiamento da fatia 14: somente camas, sem importar RespawnConfig, conforme decisões do responsável. Retorno condicionado à dimensão permitida e fallback original preservados; limites, persistência, adaptações e APIs em [Ferramentas](porting/ferramentas.md#memória-individual-de-camas--fatia-21-d).
