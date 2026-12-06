# Controle de estado, acompanhamento de tarefas e registro de decisões do projeto. O avanço de fases e a aprovação de artefatos devem ser registrados obrigatoriamente neste arquivo.

## Fase Atual
**Fase 3: Sistemas** — avanço autorizado explicitamente pelo responsável em 08/11/2026. Fase 2 e oitava fatia concluídas com ressalva do cenário 8.
- **Aceite:** cenários 1–7 e 9 aceitos conforme a cobertura e limitações da tabela. Mantido o comportamento offline observado: remessas pagam na próxima virada com o jogador conectado; nenhuma correção solicitada.
- **Cenário 8 encerrado na 21-E:** falha de isolamento inicial reproduzida e corrigida; inspeção real por depurador nos dois clientes comprovou valores do titular, isolamento, atualização, limpeza, reinício/reconexão, troca dimensional e renascimento exercitados. Evidências e limites no [registro da 21-E](archive/fatia-21-e-validacao-integrada.md). A cobertura integrada final da E está consolidada no mesmo registro.
- **Pacotes já aprovados:** `harvestfestival`, `harvestfestival.player`, `harvestfestival.player.command`, `harvestfestival.calendar`, `harvestfestival.calendar.command`, `harvestfestival.tools` (09/11/2026) e `harvestfestival.crops` (11/11/2026), produção e testes. Pacotes `harvestfestival.npcs` e `harvestfestival.npcs.client` aprovados em 05/12/2026 para a 24, produção e testes. Pacote `harvestfestival.town` aprovado em 06/12/2026 para a fatia 29 (produção e testes), a partir de `docs/DEPENDENCIES.md`. Subpacote interno `harvestfestival.tools.mixin` aprovado explicitamente na fatia 11 para isolar o mixin de umidade.
- **Fatia 9 concluída:** responsável confirmou teste validado e fatia aprovada em 09/11/2026. Enxada/regador de nível único, solo mínimo `prepared_soil`, regras por tags e água persistente no item aceitos em single player. Servidor dedicado e multiplayer permanecem pendentes. Complemento visual do regador solicitado separadamente; cultivo permanece na fatia 10.
- **Aceite explícito do responsável:** remessa de jogador offline na virada só é paga na próxima virada com ele conectado; comportamento adotado.
- **Critério de aceite futuro obrigatório:** o cenário 8 (espelho cliente de ouro e aniversário) deve integrar os critérios de aceite da primeira fatia que introduzir HUD ou interface.
- **Limites:** referência somente leitura; integrações específicas adiadas; esta transição não implementa sistemas nem autoriza HUD ou efeitos de aniversário.

## Fases do Projeto
O desenvolvimento segue uma ordem estrita. O avanço para a próxima fase só é permitido após o registro explícito da mudança de fase neste arquivo.

0. [x] **Auditoria:** Inventário de features, criação do grafo de dependências e levantamento de mixins/integrações.
1. [x] **Esqueleto (validado):** Configuração do projeto NeoForge 26.2 compilando e abrindo o jogo com o mod carregado, sem conteúdo; funcionamento confirmado pelo usuário.
2. [x] **Base Compartilhada:** concluída pelo responsável em 08/11/2026, com cenário 8 transportado como pendência obrigatória.
3. [ ] **Sistemas (Atual):** Implementação modular de sistemas (um por vez), seguindo estritamente a ordem definida em `DEPENDENCIES.md`.
4. [ ] **Polimento:** Integrações com outros mods e refinamentos finais.

---
## Acompanhamento de Tarefas

### Fatia 20 — aceite global; produtor independente aprovado

Em 23/11/2026, responsável aprovou registro persistente único por árvore para manter frutos após cortar base/topo, sem reproduzir produtores por folhas/toras, e confirmou migração conservadora: árvores antigas com base preservam progresso e vinculam somente base/topo HF; antigas sem base exigem replantio. Árvores novas vinculam as toras efetivamente geradas; último vínculo removido encerra produção. Implementado e aceite global informado para a fatia 20, sem presumir reteste manual ou agricultura inteira concluída. Contrato vigente em [Árvores frutíferas](porting/arvores-frutiferas.md). Build aprovado: 284 testes efetivamente executados, nove novos sobre os 275 anteriores, zero falhas/erros/ignorados; quatro tarefas executadas e cinco UP-TO-DATE. runClient/original não executados neste complemento. Cenário 8 não executado, dedicado/multiplayer pendentes e camas por dimensão adiadas permanecem.

Em 23/11/2026, responsável informou que por enquanto está bom e aprovou a fatia após os ajustes solicitados: Silk Touch coleta folhas; metades maduras do tronco independentes, mantendo o par juvenil após confirmação específica. Alterações implementadas e build aprovado: 275 testes efetivamente executados (um novo e um existente ampliado), zero falhas/erros/ignorados; duas tarefas executadas e sete UP-TO-DATE. runClient não executado neste ajuste; nenhum resultado individual adicional nem reteste manual atribuído ao responsável. Cenário 8, dedicado/multiplayer e camas por dimensão mantêm suas pendências.

Responsável confirmou as decisões específicas de dimensões/Plains, atuação sem proprietário, correção da espécie das folhas, atualização integral do tanque e destinos/remessa. Após esclarecimento, aprovou exigir espaço para crescer, incluindo copa integral antes de amadurecer, sem sobrescrever obstáculos. Implementação de 20-A–E autorizada e entregue; critérios e fronteiras nos contratos. Aprovação não registra execução de testes ainda não realizados.

Revisão de 21/11/2026 por leitura do original, herança Forge e fontes exatas do alvo: [Árvores frutíferas](porting/arvores-frutiferas.md) e [Aspersores](porting/aspersores.md). Escopo geral da 20 aprovado: completar cinco árvores e ambos os aspersores, sem infraestrutura sem consumidor. Distribuição implementada: 20-A infraestrutura funcional de ambos com pessegueiro e aspersor velho definitivos; 20-B completa verão com laranja/banana e regressão do pêssego; 20-C completa outono com maçã/uva; 20-D entrega ferro e fecha as duas variantes; 20-E integra e corrige lacunas internas. Cada entrega tem comportamento testável, dados/recursos, persistência e validação próprios. Proposta anterior A–G preservada nos contratos como substituída; sem arquivo de plano ou compactação; código somente nos pacotes existentes.

Decisões específicas aprovadas e implementadas: árvores com estação nula/Plains, proteção do topo/template/limpeza acima e chunks, atuação autônoma sem dono versus permissões por proprietário, correção da espécie nos bits antigos de folhas, sincronização do tanque após toda alteração e destinos criativos/remessa da maçã. Suporte Plains, quebra/Silk Touch, callbacks de folhas/templates, clamp e transferência transacional foram conferidos por leitura; critérios concretos nos contratos, sem alegar teste em jogo. Hidratação da máquina original independe de disable_growth por caminho próprio; não é extensão automática da exceção dos regadores. Lojas, NPCs/missões e aquisição normal permanecem excluídos; a previsão anterior de NPCs na 21 foi substituída: início na 22 ou 23 após o fechamento agrícola aprovado. 19-B integralmente adiada, inclusive saco HF, sem tocar nether wart vanilla; decisões específicas “reavaliar se retomada”.

Validação documental inicial: build aprovado, uma tarefa executada e oito UP-TO-DATE; test reutilizou 251 resultados anteriores. **Revisão documental anterior:** build aprovado, nove tarefas UP-TO-DATE, inclusive test; 251 resultados anteriores reutilizados, zero falhas/erros/ignorados, nenhum teste novo ou reexecutado. Nenhum jogo executado naquela preparação.

**Entrega da implementação:** builds próprios de A, B, C e D aprovados, respectivamente 261/262/264/267 testes executados. Validação final da E: 274 testes efetivamente executados, 23 novos sobre a base de 251, zero falhas/erros/ignorados; duas tarefas executadas e sete UP-TO-DATE. runClient iniciou e carregou os recursos finais sem erro de modelo/textura nos logs, mas controle visual da janela Java não foi autorizado pela ferramenta. Não houve teste manual de gameplay, inspeção visual ou execução do original. Naquela entrega, os aceites manuais permaneciam pendentes; o aceite global posterior está registrado acima, sem atribuir resultados individuais. Não confundir inicialização com validação funcional em mundo. Cenário 8 não executado, dedicado/multiplayer pendentes, indicadores do regador funcionais e camas por dimensão adiadas permanecem. Não declara sistema agrícola inteiro concluído.


Confirmação final após ajuste apenas de whitespace: build aprovado, uma tarefa executada e oito UP-TO-DATE; test reutilizou os mesmos 274 resultados da execução efetiva anterior, sem testes adicionais.

### Fatia 19 — 19-A aceita globalmente; 19-B integralmente adiada

**Aceite global informado nesta revisão pelo responsável:** 19-A completamente aprovada; Nabo Robusto plantado normalmente. Sucede a pendência manual da entrega abaixo, sem inventar resultados individuais dos demais testes nem atribuir execução ao agente. Cenário 8 não executado, dedicado/multiplayer pendentes e camas por dimensão adiadas permanecem.

**Decisão posterior do responsável:** implementar somente 19-A completa, ampliada para estação nula no Nether/End em todos os cultivos HF. 19-B integralmente adiada, inclusive saco HF; manter crescimento vanilla. Modelos vanilla e recusa de estágios HF 3/4: **“reavaliar se retomada”**. Essa decisão sucede o escopo anterior abaixo, cujo levantamento fica preservado. Implementação e cobertura vigentes em [Cultivos](porting/cultivos.md#19-a--entrega-autorizada-e-decisão-dimensional-ampliada).

19-A entregue nos pacotes existentes: semente/produto Nabo Robusto, dados/loot/tags/preço 10, recursos originais, abas e slots 107–109; estação nula para todos os HF no Nether/End, sem alterar calendário/vanilla. Build aprovado com 251 testes efetivamente executados (10 novos), zero falhas/erros/ignorados; cinco tarefas executadas e quatro UP-TO-DATE. Cliente/original não executados; aceite manual pendente. Cenário 8 não executado, dedicado/multiplayer pendentes e camas por dimensão adiadas permanecem. Não conclui agricultura inteira.

### Sequência aprovada pelo responsável — fechamento agrícola → NPCs na 22 ou 23

Decisão de 23/11/2026: fatia 20 aprovada; adiar o início dos NPCs, anteriormente previsto na 21, para a fatia 22 ou 23, somente após entrega e aceite de A–E e dos três complementos abaixo, incluindo também as correções de frutos acrescentadas nesta data. A 21 concentra o fechamento agrícola; a distribuição poderá ocupar também a 22, definindo então o início dos NPCs na 23. Numeração final condicionada aos recortes, sem antecipar aceite ou implementação.

| Entrega planejada | Escopo e critério de conclusão |
| --- | --- |
| A — Clima diário | Previsão persistida de sete dias, pesos sazonais, opções originais e sincronização; validar virada, sono, transições, reconexão e reabertura sem novo sorteio indevido. |
| B — Chuva e agricultura | Hidratação de cultivos/solo, preparo e carga de chunks; conferir exposição, bioma e ordem com crescimento, secagem e aspersores, sem duplicação. |
| C — Inverno | Precipitação sazonal e exceções por bioma, neve/gelo, nevasca e degelo; validar efeitos visuais e físicos, iluminação, cobertura e recarga. |
| D — Camas por dimensão | Memória individual dos pontos de cama por dimensão para retorno no desmaio; validar persistência, isolamento, substituição de ponto em outra dimensão, cama ausente/destruída e fallback original. Não habilita sono no Nether/End nem calendários independentes. |
| E — Dedicado/multiplayer | Servidor dedicado e dois clientes: clima, sono coletivo, virada única, cultivos, árvores, aspersores, ferramentas, permissões, persistência e reconexão. Incluir cenário 8 de ouro/aniversário, ainda não executado. |
| Complemento — Servidor vazio | Conferir e portar opção original de impedir avanço do relógio sem jogadores, desligada por padrão; validar comportamento habilitado/desabilitado sem mudar a decisão vigente de pagamento offline. |
| Complemento — Morte de plantas | Substituição aleatória por recursos conforme o original; delimitar dependências de coleta e variantes antes de implementar, sem substitutos inventados. |
| Complemento — Umidade | Completar controles de umidade pendentes, verificando opções originais e interação com solo, chuva e rega. Não inclui automaticamente todos os controles de enxadas vanilla. |
| Correções — Frutos de árvores | Adição autorizada em 23/11/2026: quebrar a folha imediatamente acima remove o fruto e solta o produto uma única vez; ajustar caixa de seleção/interação ao visual das cinco espécies, mantendo ausência de colisão. Entregar e validar durante estas fatias, antes dos NPCs. Escopo e divergência autorizada em [Árvores frutíferas](porting/arvores-frutiferas.md#correções-de-frutos-planejadas--decisão-de-23112026). |

Registro inicial de escopo/prioridade sem implementação; a entrega 21-A está descrita abaixo. Ordem-base A→B→C→D→E; complementos devem integrar o aceite anterior aos NPCs, com recortes pequenos e dependências conferidas antes do código. A aprovação da sequência não aprova divergências, APIs ou novos pacotes. Obtenção por lojas/missões, serviços de melhoria/reparo e demais complementos dependentes de NPCs serão realizados após os NPCs. 19-B, milho de duas camadas e ampliação da foice mantêm decisões próprias.

### Distribuição dos ajustes solicitados em 25/11/2026

Após aceitar a 21-B, o responsável relatou frutos ainda suspensos ao quebrar folhas e ausência de cópia pelo botão central (clique na roda do mouse) em troncos, frutas e cultivos. Solicitação de planejamento, sem implementação nesta revisão. Preservar C/inverno e D/camas como entregas próprias; os sufixos abaixo identificam complementos separados, não ampliação automática desses escopos.

| Recorte | Encaixe e critérios |
| --- | --- |
| 21-C.1 — Suporte e seleção dos frutos | Após C: executar a queda já autorizada ao quebrar a folha imediatamente superior e o ajuste pendente da caixa de seleção. Cinco espécies; um produto por fruto, sem duplicação, respeitando cancelamento/permissões e mantendo ausência de colisão. Não ampliar automaticamente para decay/explosões. |
| 21-C.2 — Cópia de troncos e frutas | Após C.1, antes de D: botão central retorna o item correspondente ao alvo/espécie. Conferir original, herança e API exata antes de definir o item de troncos e frutos; divergências concretas exigem decisão. Cobrir estágios e partes aplicáveis das cinco árvores, sem colher, remover ou duplicar produção; não introduzir concessão de itens em survival. |
| 21-D.1 — Cópia de sementes dos cultivos | Após D, antes de E: botão central sobre cultivo HF retorna suas sementes correspondentes. Conferir estágios, pares e casos mortos/transformados no original; não presumir que hastes/frutos já convertidos para vanilla mantêm identidade HF. Sem alterar crescimento, colheita ou inventário survival por concessão. |
| 21-E — Regressão integrada | Além do escopo vigente, validar os três recortes com dois clientes: item/espécie corretos, sincronização, limites de inventário criativo/survival e ausência de drops/produção duplicados. Cenário 8 continua obrigatório. |

Ordem inicial desses recortes: C → C.1 → C.2 → D → D.1 → E. Atualização de 28/11/2026: C.2, a conversão madura em toras vanilla com migração conservadora/farinha nas posições vinculadas e a cópia dos 20 cultivos atuais (D.1 antecipada) foram aceitas pelo responsável, junto aos aceites 20/A/B/C/C.1. Sequência vigente: D → E e complementos agrícolas conforme dependências; NPCs continuam adiados até fechamento e aceites. Não foram relatados resultados individuais adicionais nem ampliada cobertura dedicada/multiplayer; cenário 8 permanece obrigatório. Complementos de servidor vazio, morte de plantas e umidade continuam obrigatórios; a distribuição não os cancela.

### Fatia 21-A — clima diário

- Aceite informado pelo responsável na solicitação da 21-B: 21-A testada e aprovada. Aceite global, sem atribuir resultados individuais adicionais ou ampliar cobertura para dedicado/multiplayer; cenário 8 permanece pendente.

- Implementados cinco estados, previsão persistida de sete dias, pesos/opções originais em JSON, transições graduais e espelho cliente autoritativo. Integração no `NewDayEvent` existente; ajustes HF de data não deslocam previsão nem simulam dias. Comando `/hf weather` consulta/altera somente o dia atual. Fontes, peculiaridades preservadas, formato salvo e APIs em [Calendário](porting/calendario.md#clima-diário--fatia-21-a).
- Controle por tipo `minecraft:overworld`, via mixin no subpacote existente; não controla Nether/End ou tipos próprios. Nenhum pacote de sistema novo. Hidratação por chuva, inverno físico/visual, camas, complementos e correções de frutos permanecem nos recortes próprios; NPCs continuam adiados até o aceite combinado.
- Build aprovado: 15 testes novos, 299 totais efetivamente executados, zero falhas/ignorados; quatro tarefas executadas e cinco `UP-TO-DATE`, sem resultado de testes reutilizado em cache. Cobertura detalhada no contrato de calendário.
- Na entrega original, validação real de cliente, reconexão, sono, salvar/reabrir e dedicado/multiplayer estava pendente; o aceite posterior da 21-A está registrado acima, sem inventar resultados individuais. Testes automatizados não substituem sessões; dedicado/multiplayer e aceite de A–E/fechamento agrícola permanecem pendentes.

### Fatia 21-B — precipitação e hidratação agrícola

- Aceite global em 25/11/2026: responsável declarou «Fatia 21-B aprovada». Sucede a pendência de aceite da entrega abaixo, sem atribuir resultados individuais, execução ao agente ou cobertura adicional em dedicado/multiplayer. Cenário 8 permanece não executado.

- Implementados predicado agrícola diário, preparo adiado e hidratação na leitura de chunks, preservando a distinção entre clima diário e intensidade. Ordem explícita no evento existente: clima → crescimento → hidratação/secagem → aspersores. Tag de exclusão de biomas aprovada pelo responsável em 24/11/2026; contrato e evidências em [Cultivos](porting/cultivos.md#chuva-agrícola--fatia-21-b), preparo em [Ferramentas](porting/ferramentas.md#integração-de-precipitação--21-b).
- Build aprovado: 11 testes novos/310 totais efetivamente executados, zero falhas/erros/ignorados; quatro tarefas executadas e cinco UP-TO-DATE, com test executada, sem resultados de testes reutilizados em cache. Testes de regras, recursos, biomas reais do alvo e coordenação por adaptadores; não são sessões de jogo ou carga real de mundo.
- Nenhuma sessão de cliente/original/dedicado realizada pelo agente nesta entrega; aceite posterior da B registrado acima, sem detalhamento individual dos testes manuais. Saves do port mantêm formatos, sem migração 1.12.2. Sem pacote/mixin novo ou alteração nas regras de regadores, aspersores, remessas e sono coletivo.
- Na entrega da B, C/inverno físico e visual, D/camas, E/dedicado e multiplayer, complementos e correções de frutos ficaram nos recortes próprios; implementação posterior da C registrada abaixo. NPCs adiados até fechamento agrícola e aceites. Cenário 8 permanece não executado.

### Fatia 21-C — inverno físico e visual

- Aceite global informado pelo responsável após a entrega: «Aprovado». Não atribui resultados individuais adicionais, sessões ao agente ou cobertura de dedicado/multiplayer; cenário 8 permanece pendente.

- Implementação entregue para aceite: formação sazonal de neve/gelo, colunas de precipitação, supressão original de partículas/sons e neblina; nevasca/degelo no evento diário existente, antes da agricultura. Contrato, fontes, persistência e limites em [Calendário](porting/calendario.md#inverno-físico-e-visual--fatia-21-c).
- Responsável aprovou altura completa da dimensão e classificação moderna de biomas/posição; identidade do port prioriza adaptações ao ambiente moderno mantendo grande fidelidade ao original. Tag e hidratação agrícola da 21-B preservadas; nenhum pacote novo. Dois mixins restritos no subpacote existente; apresentação utiliza espelho autoritativo.
- Build aprovado com **12 testes novos/322 totais efetivamente executados**, sem falhas/erros/ignorados; quatro tarefas executadas e cinco UP-TO-DATE, sem reutilizar resultados da tarefa test. Cobertura de regras, biomas reais do alvo, codec/configuração e transformação do servidor; não equivale a gameplay observado.
- C aceita globalmente, sem ampliar aceites A/B/C para dedicado/multiplayer nem encerrar cenário 8. Próximo recorte: C.1 — suporte e seleção dos frutos; depois C.2 → D → D.1 → E, além dos complementos agrícolas vigentes. NPCs permanecem adiados até fechamento e aceites; agricultura/A–E não estão concluídos.

### Fatia 21-C.1 — suporte e seleção dos frutos

- Implementada para aceite: quebra confirmada por jogador da folha imediatamente superior agenda remoção de um fruto e um produto da espécie; snapshots/restauração e alterações concorrentes invalidam a confirmação. Extensão solicitada em 27/11/2026 inclui remoção da folha frutífera por decay, usando a mesma confirmação sem varredura de frutos. Explosões e comandos não disparam queda. Colheita direta preservada; responsável reafirmou remoção sazonal sem drop. Produtor, vínculos e saves sem mudança; possibilidade futura de resíduo sazonal registrada no contrato de árvores, sem implementação autorizada.
- Seleção das cinco espécies derivada dos planos cruzados e pixels visíveis, incluindo uva e banana; colisão física permanece vazia. Mixin restrito ao retorno da remoção por jogador e observador existente reutilizado; fontes exatas, motivos e divergência autorizada no [contrato de árvores](porting/arvores-frutiferas.md#suporte-e-seleção-dos-frutos--fatia-21-c1).
- Build aprovado: **sete testes novos/329 totais efetivamente executados**, zero falhas/erros/ignorados; quatro tarefas executadas e cinco UP-TO-DATE, sem reutilizar resultados de test. Cobertura por regras/adaptadores, recursos e transformação real da classe alvo; não comprova gameplay ou rede.
- Extensão de decay: build aprovado com **um teste novo/330 totais efetivamente executados** (oito novos na C.1 acumulada), zero falhas/erros/ignorados; quatro tarefas executadas e cinco UP-TO-DATE, sem cache de test. Teste acrescentado cobre perdas simultâneas de suporte, notificação repetida e disputa com colheita/restauração; observação real de decay continua pendente.
- runClient/original/dedicado/multiplayer não executados pelo agente nesta entrega. No pedido da C.2, o responsável confirmou a C.1 aprovada, incluindo extensão de decay, sucedendo a pendência de aceite anterior. Aceites 20/A/B/C/C.1 não ampliados para dedicado/multiplayer; cenário 8 permanece obrigatório. Sequência C.2 → D → D.1 → E; NPCs continuam adiados e agricultura/A–E não estão concluídos.

### Fatia 21-C.2 — cópia de troncos e frutas

- Implementada para aceite: bases/topos HF das cinco espécies retornam a semente correspondente; frutos retornam produto colhido por divergência explicitamente autorizada após comprovar o ItemBlock técnico original. Toras vanilla e folhas preservam seus itens. Pela alteração estrutural autorizada em 28/11/2026, base/topo maduros agora se tornam toras vanilla e passam a copiar tora; representação HF legada ainda não convertida mantém semente. Matriz/fontes/APIs no [contrato de árvores](porting/arvores-frutiferas.md#cópia-pelo-botão-central--fatia-21-c2).
- Cópia comum/com dados não exporta UUID, estágio/ciclo ou dados persistidos HF da árvore; usa APIs existentes, sem novo mixin ou acesso ao produtor durante cópia. Seleção/concessão continua no motor, sem concessão nova em survival. C.1 e suas fronteiras preservadas.
- Ampliação autorizada após explicação das consequências: maturação substitui base/topo por toras, preservando produtor único e ciclo; conversão conservadora de saves maduros sem recriar partes cortadas. Pontos aleatórios originais preservados e farinha habilitada mantida somente nas duas posições originais ainda vinculadas, por evento NeoForge. Schemas persistidos intactos; definição de árvore agora exige `mature_trunk`. Detalhes e limites no contrato de árvores.
- Solicitação adicional antecipou a implementação da D.1: cópia dos 20 cultivos atuais e grama dupla, casos murchos/sem dados conforme original e frutos convertidos vanilla preservados; Ctrl+cópia sem contadores agrícolas. Matriz e limites em [Cultivos](porting/cultivos.md#cópia-dos-cultivos--antecipação-da-21-d1). No pedido da D, o responsável aprovou a cópia dos 20 cultivos atuais, sem relatar testes individuais adicionais.
- Build aprovado: **12 testes novos/342 totais efetivamente executados**, zero falhas/erros/ignorados; quatro tarefas executadas e cinco UP-TO-DATE, sem cache de test. Novos testes: quatro C.2, três cópia dos cultivos e cinco maturação/migração/produtor; não substituem sessão real de inventário/rede.
- runClient/original/dedicado/multiplayer não executados pelo agente nesta entrega. No pedido da D, o responsável confirmou C.2, a conversão madura em toras vanilla (incluindo migração conservadora e farinha vinculada) e D.1 antecipada aprovadas. Esses aceites sucedem a pendência anterior, sem atribuir testes individuais nem ampliar dedicado/multiplayer. Cenário 8, E e demais complementos agrícolas continuam obrigatórios; NPCs adiados até fechamento agrícola e aceites, sem declarar agricultura inteira concluída.

### Fatia 21-D — memória individual de camas por dimensão

- Validada e aprovada integralmente pelo responsável: attachment individual por dimensão, captura exclusiva da definição efetiva por cama e retorno do desmaio pelas coordenadas armazenadas; outra dimensão não substitui a anterior. Dimensão permitida mantém retorno local, demais usam Overworld; ausência de ponto mantém fallback original. Cama destruída não provoca validação de respawn nem busca de destino seguro.
- Decisões do responsável: excluir anchors/comandos da memória e não importar RespawnConfig dos saves atuais; iniciar na próxima definição por cama. Persistência, cópia na morte, matriz dimensional, adaptações de momento da gravação/ciclo de vida e justificativa do mixin em [Ferramentas](porting/ferramentas.md#memória-individual-de-camas--fatia-21-d). Respawn vanilla após morte preservado.
- Build aprovado: **10 testes novos/352 totais efetivamente executados**, zero falhas/erros/ignorados; quatro tarefas executadas e cinco UP-TO-DATE, sem cache de test. Cobertura de attachments, NBT comprimido, cópia NeoForge, adaptadores de captura/cancelamento e aplicação do mixin à classe transformada; não são sessões reais de morte, reconexão, reinício ou teleporte.
- O responsável declarou a 21-D completamente validada e aprovada, encerrando seu aceite. Relatou retorno às coordenadas da cama destruída e uso do Nether no teste; o aceite integral não atribui execução individual a outros cenários nem sessões ao agente. E, dedicado/multiplayer, cenário 8 e complementos agrícolas permanecem entregas separadas pendentes; NPCs adiados e agricultura inteira não concluída.

Sequência anterior preservada abaixo como histórico substituído apenas quanto à prioridade/início dos NPCs:

- Fatia 19: escopo aprovado para nabo de tutorial e nether wart, conforme o prompt apresentado. Conferir o original e apresentar os recortes concretos antes de escrever código; a aprovação de escopo já está dada, sem necessidade de repeti-la. Ajustes de recorte podem acomodar esta sequência; ambiguidades e divergências de gameplay continuam exigindo decisão explícita.
- Fatia 20: concluir árvores frutíferas e aspersores em entregas menores, nomeadas 20-A, 20-B e assim por diante. Número, conteúdo e ordem dos subrecortes serão definidos pelo levantamento do original e das dependências, com critérios e validação por entrega; não presumir que um único subrecorte cobre todas as árvores ou todos os aspersores.
- Fatia 21: iniciar o desenvolvimento de NPCs. Essa prioridade sucede a sugestão de iniciar NPCs na 20 e antecipa seu início em relação à ordem geral sugerida no grafo. Delimitar as dependências necessárias de cidade, residência, diálogo e progressão sem antecipar automaticamente os sistemas completos.
- A Fase 3 permanece vigente. A sequência não declara concluídos os demais sistemas ou complementos agrícolas, nem aprova APIs, novos pacotes concretos ou divergências ainda não examinados. Milho de duas camadas continua adiado até texturas e recorte próprios; demais pendências obrigatórias permanecem.

Validação desta atualização de sequência: build aprovado, nove tarefas UP-TO-DATE, incluindo test; nenhum teste novo ou reexecutado, 241 resultados anteriores reutilizados. Somente STATUS, FEATURES, DEPENDENCIES e PORTING_NOTES alterados nesta atualização; sem implementação ou execução de cliente.

### Resumo de Fatias Concluídas

| Fatia | Sistema / Escopo | Aceite / Data | Documento de referência |
| --- | --- | --- | --- |
| 1 | Saldo por jogador (`PlayerGold`) e comandos administrativos | 02/11/2026 | [fatia-01-ouro.md](archive/fatia-01-ouro.md) |
| 2–3 | Calendário básico persistente e transição diária (`NewDayEvent`) | 02/11/2026 | [fatias-02-03-calendario.md](archive/fatias-02-03-calendario.md) |
| 4 | Sincronização de saldo com o titular | 04/11/2026 | [fatia-04-sincronizacao.md](archive/fatia-04-sincronizacao.md) |
| 5 | Caixa de remessas e pagamento na virada do dia | 05/11/2026 | [fatia-05-remessas.md](archive/fatia-05-remessas.md) |
| 6 | Preços por datapack recarregáveis e tags de item | 06/11/2026 | [fatia-06-precos.md](archive/fatia-06-precos.md) |
| 7 | Aniversário do jogador e comandos de consulta | 08/11/2026 | [fatia-07-aniversarios.md](archive/fatia-07-aniversarios.md) |
| 8 | Validação integrada dedicada/multiplayer (2 clientes, Fase 2 encerrada) | 08/11/2026 | [fatia-08-validacao-integrada.md](archive/fatia-08-validacao-integrada.md) |
| 9 | Enxada e regador básicos, solo preparado (`PreparedSoil`) | 09/11/2026 | [fatia-09-ferramentas.md](archive/fatia-09-ferramentas.md) |
| 10 | Nabo comum, ciclo de cultivo de 4 dias e colheita | 12/11/2026 | [cultivos.md](porting/cultivos.md) |
| 11 | Farmland compartilhada e mixin de umidade (`FarmlandBlockMixin`) | 12/11/2026 | [ferramentas.md](porting/ferramentas.md) |
| 12 | Pepino, rebrota limitada (8 colheitas) e correções de estágio | 14/11/2026 | [cultivos.md](porting/cultivos.md) |
| 13 | Trigo, corte por foice e abas criativas | 14/11/2026 | [cultivos.md](porting/cultivos.md) |
| 14 | Cebola, espinafre, esforço, desmaio e sono instantâneo | 15/11/2026 | [ferramentas.md](porting/ferramentas.md) |
| 15 | Tiers de enxada/regador até prata (15-F), cenoura/beterraba/batata (15-A), política vanilla (15-V) | 16/11/2026 | [ferramentas.md](porting/ferramentas.md) / [cultivos.md](porting/cultivos.md) |
| 16 | Morango, tomate, berinjela e foices de cobre/prata | 16/11/2026 | [cultivos.md](porting/cultivos.md) / [ferramentas.md](porting/ferramentas.md) |
| 17 | Repolho, abacaxi, milho, batata-doce, pimentão e ferramentas ouro/mystril | 17/11/2026 | [cultivos.md](porting/cultivos.md) / [ferramentas.md](porting/ferramentas.md) |
| 18 | Melancia, abóbora e grama dupla de corte único | 18/11/2026 | [cultivos.md](porting/cultivos.md) |
| 19 | Nabo Robusto (19-A) com estação nula dimensional; 19-B adiada | 21/11/2026 | [cultivos.md](porting/cultivos.md#19-a--entrega-autorizada-e-decisão-dimensional-ampliada) |

> Histórico detalhado das fatias 10 a 18 e registros de encerramento da Fase 2 preservados em [fatias-10-18-historico.md](archive/fatias-10-18-historico.md).

### 🔄 Em Andamento
- **Unificação de `/hf calendar` (pós-28, 06/12/2026):** por decisão explícita do responsável, `/hf day`, `/hf season` e `/hf year` foram substituídos por `/hf calendar` (consulta sem argumentos e subcomandos `day`, `season`, `year`, `set <season> <day> [<year>]`). Build aprovado (`--rerun`): 2 testes novos em `CalendarCommandsTest` / 408 totais efetivamente executados (0 falhas/erros/ignorados).
- **Fatia 29 (nomes únicos dos 19 NPCs, base de cidades `town` e rotinas diárias `Schedule`) implementada em 06/12/2026:** nomes `.name` dos 19 NPCs padronizados e idênticos em `en_us.json` e `pt_br.json` (com atualização das citações em diálogos `pt_br`); pacote `harvestfestival.town` criado com `TownSavedData` (`SavedData` por dimensão), `Town`, `TownAnchor` e comandos administrativos `/hf town` (`LEVEL_GAMEMASTERS`); sistema data-driven `NpcSchedule` + `NpcScheduleGoal` + `WorldCalendar.timeOfDay` com agendas transcritas para os 17 NPCs com rotina (`goddess` e `brandon` sem rotina; `goddess` permanece imóvel/flutuante com `offset > 0`). Build aprovado (`--rerun`): 8 testes novos / 416 totais efetivamente executados (0 falhas/erros/ignorados); `runClient`/dedicado/cenário 8 pendentes de validação manual. Contratos em [NPCs](porting/npcs.md) e [Cidades](porting/town.md).
- **Fatia 28 (presentes por tags, entrega diária e reações dos NPCs) concluída e aprovada em 06/12/2026:** aceite completo do responsável registrado, incluindo validação de `/hf calendar`, aniversário (`×10`) e recarga via `/reload` (406 testes executados na entrega). Contratos em [NPCs](porting/npcs.md) e [Jogador](porting/jogador.md#relacionamento-com-npcs--fatias-27-e-28).
- **Calibração pós-27 (`eye_height` e flutuação da Deusa) aprovada pelo responsável em 06/12/2026.**
- **Fatia 27 (relacionamento/afinidade, conversa diária e calendário do Tiberius) concluída e aprovada em 06/12/2026:** aceite do responsável registrado após validação em jogo (395 testes executados na entrega). Contratos em [Jogador](porting/jogador.md#relacionamento-com-npcs--fatias-27-e-28) e [NPCs](porting/npcs.md).
- **Fatia 26 (demais NPCs iniciais da vila) concluída e aprovada em 06/12/2026:** aceite do responsável registrado para os 15 NPCs restantes (`ashlee`, `jim`, `jenni`, `candice`, `daniel`, `brandon`, `liara`, `katlin`, `jacob`, `thomas`, `cloe`, `abi`, `girafi`, `tiberius`, `fenn`), placeholders e renderização infantil/`slim` (385 testes executados na entrega). Contrato em [NPCs](porting/npcs.md).
- **Fatia 25 (foice nas ervas daninhas HF) concluída e aprovada em 06/12/2026:** domínio estrito `harvestfestival:weed` via tag `sickle_weeds`, `SickleArea.isTarget`, `SickleItem.mineBlock` e `FieldWeedBlock.onDestroyedByPlayer` delegando para `SickleArea.creativeBreak` (sem loot criativo, sem custos/nível no criativo, sem pacote `gathering` ou mixin novo). Contrato em [Ferramentas](porting/ferramentas.md#fatia-25--foice-nas-ervas-daninhas-hf). Build aprovado: 4 testes novos / 383 totais efetivamente executados (`--rerun`), zero falhas/erros/ignorados; validação em `runClient`/dedicado/cenário 8 registrada na pendência conjunta atual.
- **Fatia 24.5 (revisão e modernização) implementada em 05/12/2026:** concluídos os 4 itens aprovados da Etapa B sem alteração de formato persistido em disco: `Season` implementa `StringRepresentable` com `Season.CODEC`; `CalendarCommands.seasonArgument`/`getSeason`/`parseSeason` centralizam o parsing nos comandos de calendário e aniversários; `NpcCommands` utiliza `Component.translatable` (`en_us`/`pt_br`); `BirthdayDate.STREAM_CODEC` usa `StreamCodec.composite`. Build aprovado: 2 testes novos / 379 totais efetivamente executados (`--rerun`), zero falhas/erros/ignorados. `runClient`/dedicado/cenário 8 pendentes de validação manual.
- **Fatia 24 concluída e aprovada em 05/12/2026:** base de NPCs (`harvestfestival.npcs` / `harvestfestival.npcs.client`), entidade persistente `HfNpcEntity`, carregador data-driven `NpcRegistry`, os 4 NPCs iniciais (`goddess`, `yulif`, `jade`, `jamie`) com texturas/diálogos originais e aniversários, previsão do tempo na Goddess, comando `/hf npc summon <id>` e tela dedicada `NpcChatScreen`. Contrato e pendências por sistema em [NPCs](porting/npcs.md). Responsável confirmou que todos os NPCs possuem diálogos de fala e solicitou correção ortográfica nos textos `pt_br` da Deusa (aplicada após o aceite). Build aprovado: 4 testes novos / 377 totais efetivamente executados, zero falhas/erros/ignorados.
- **Atualização em 05/12/2026:** fatia 23 testada e aprovada pelo responsável. Este aceite sucede a pendência direcionada registrada na entrega abaixo; nenhum teste manual é atribuído ao agente e não são inferidos resultados individuais adicionais.
- **Fatia 23 implementada; validação direcionada em jogo pendente:** pesos 25/30/9/36 configuráveis e validados, aparência murcha pelo modelo vanilla e área da foice no criativo sem custos/nível. Divergências autorizadas e limites em [Cultivos](porting/cultivos.md#fatia-23--pesos-da-morte-e-apresentação-murcha) e [Ferramentas](porting/ferramentas.md#fatia-23--área-da-foice-no-criativo). Build aprovado: cinco testes novos/373 efetivamente executados, zero falhas/erros/ignorados; três tarefas executadas e seis UP-TO-DATE. Cliente iniciado com os recursos atuais; controle da janela Java recusado pela ferramenta, portanto sem conferência visual nem quebra real nesta entrega. Não declara satisfeitos esses critérios manuais, nem repete/estende a validação geral da 22.
- **Fatia 22 entregue no recorte A/B/C:** controle de relógios sem jogadores, substituição na morte com 13 recursos autorizados e coleta normal, configuração da umidade aleatória. Build aprovado com 11 testes novos/368 executados sem falhas; amostras reais e relato de aparência/coleta, incluindo correção de cor da erva confirmada pelo responsável. [Evidências e limites](archive/fatia-22-complementos-agricolas.md). NPCs, coleta diária geral e conversão especial por machados/martelos HF não implementados; agricultura inteira não concluída.
- **21-E concluída em 03/12/2026 no recorte por amostras:** dedicado e dois clientes reais; cenário8 e farinha corrigidos/revalidados, grupos obrigatórios exercitados, incluindo inverno, âncora, save sem memória e área1×4 nos dois clientes. Responsável dispensou cobertura de 100% das variantes; limites e incidentes preservados na [matriz final](archive/fatia-21-e-validacao-integrada.md). Cinco testes novos na E; última suíte efetiva357 sem falhas; build final aprovado, nove tarefas em cache. Complementos agrícolas continuam pendentes.
- Atualização do responsável em 14/11/2026 nesta solicitação: indicadores do regador já conferidos e funcionais. Substitui a pendência visual nos registros anteriores, sem atribuir testes individuais ao agente. Cenário 8 e dedicado/multiplayer continuam pendentes.
- A inspeção cliente da 21-E reproduziu envio inicial de ouro/aniversário do outro jogador. Correção pontual do caminho sem filtro do NeoForge revalidada, conforme [contrato do jogador](porting/jogador.md).
- Complemento visual autorizado após o aceite da fatia 9: barra de água no item e quantidade exata no tooltip do regador. Sem novo pacote ou alteração do estado persistido. Por introduzir interface, seus critérios de aceite incluem o cenário 8 de espelho cliente de ouro/aniversário, ainda não executado; o indicador de água não comprova esse cenário.

### ⏳ Próximos passos
- Próximo passo após a 29: **30** lojas e comércio (e validação manual pendente de 24.5/25/29/cenário 8).
- **Plano aprovado de fatias futuras de NPCs (pós-26):** **27** relacionamento/afinidade e conversa diária; **28** presentes por tags (`GiftRegistry`, depende parcialmente de culinária/pesca/mineração/animais); **29** cidades/construções mínimas e rotinas/agenda diária; **30** lojas e comércio (depende de cidades e sistemas produtivos); **31** quests e diálogos condicionados; **32** aniversário ativo, festivais e eventos; **33** casamento e vida em família.
- Cenário 8 reintroduzido no roteiro de validação da 24 devido à primeira interface de tela (`NpcChatScreen`).
- Obrigação da Fase 3 reafirmada pelo responsável em 12/11/2026: completar o sistema agrícola e seus itens/ferramentas, procurando paridade de gameplay com o original. Fatias continuam pequenas e verificáveis, mas seus mínimos não encerram o sistema nem transferem funções faltantes ao polimento. Próximas fatias devem tratar ferramentas/sementes vanilla, solo compartilhado, itens e comportamentos agrícolas restantes conforme FEATURES/DEPENDENCIES; dependências de lojas/NPCs permanecem ordenadas pelo grafo.
- Escolha da data de aniversário pelo jogador e HUD/calendário visual continuam adiados.

---

## Registro de Decisões

### ❓ Em Aberto
- **Validação integrada:** cenário 8 pendente; demais resultados aceitos pelo responsável em 08/11/2026, sem ampliar a cobertura observada.
- **Referência Externa:** O conteúdo de `reference/piscary-1.16.5-pirate-treasure/` está fora do escopo até aprovação e direcionamento explícito.

### 🔒 Tomadas
- **Prompts de próximas fatias (14/11/2026):** preferência do responsável por prompts curtos, direcionados à fatia exata, com objetivo, escopo e critérios essenciais explícitos para evitar busca aberta de objetivos. Histórico de no máximo uma fatia anterior; referenciar os documentos vigentes em vez de repetir regras e contratos. Preservar apenas decisões e pendências indispensáveis ao recorte. O prompt já fornecido para a fatia 13 será utilizado como está; aplicar esta preferência aos próximos.
- **Texturas originais obrigatórias (13/11/2026):** aprovação da fatia 12 condicionada pelo responsável a que todo item novo de cada fatia venha com textura original. Pepino e saco de sementes cumprem a condição; exigência registrada sem modificar AGENTS.md. Não autoriza reabrir retroativamente outros itens fora do escopo.
- **Precedência da versão:** O usuário confirmou que deve prevalecer o conteúdo em disco: Minecraft 26.2 / NeoForge 26.2.0.93.
- **Continuação:** Em 30/10/2026, o usuário confirmou que o cliente rodou e aprovou prosseguir para a Fase 2. Não é necessária nova aprovação da transição; permanece necessária a definição de cada fatia conforme a seção 5 de `AGENTS.md`.
- **Versão alvo:** Minecraft 26.2 com NeoForge 26.2.0.93, verificada e confirmada pelo usuário em 30/10/2026. A confirmação da versão não substitui a verificação individual de APIs.
- **Limite de escopo:** Portar somente o conteúdo do mod até 0.6.x; não implementar versões posteriores nem restaurar funcionalidades apenas planejadas em comentários/TODOs.
- **Dependências:** `DEPENDENCIES.md` aprovado pelo usuário em 30/10/2026. Pontos de corte permanecem análise; distribuição em mod único mantida.
- **Builds:** Obrigatórios a partir da Fase 1; build do esqueleto aprovado. A tentativa anterior na Fase 0 havia falhado pela ausência do wrapper, agora incluído.
- **Ambiente validado:** Oracle JDK 25.0.5.0.2, Gradle 9.2.1 e ModDevGradle 2.0.148. Nesta sessão Windows, `TEMP` e `TMP` foram direcionados a `build/tmp` apenas no processo para evitar falha de socket local do Java; procedimento em `PORTING_NOTES.md`.
- **Base de Referência:** Branch `1.12.2-0.6.X` do fork Snownee/Harvest-Festival (Licença MIT).
- **Estrutura Interna:** Mod único, organizado internamente com pacotes divididos por sistema.
- **Arquitetura de Compatibilidade:** Implementação baseada em dados e tags (JSON) desde o dia zero, evitando hardcoding.
- **Controle de Versão:** Commits, pushes e demais alterações de repositório Git serão executados de forma manual e exclusiva pelo desenvolvedor humano.
- **Controle de Ambiente (02/11/2026):** Projeto movido para `C:\dev\harvest-festival-port`; diretório `C:\dev` oculto, sem impedir o acesso. Eclipse Temurin 21.0.13+9 instalado para iniciar o Gradle 9.2.1; a toolchain do projeto permanece Java 25. Build e três testes reexecutados com sucesso no novo caminho, usando `TEMP`/`TMP` locais e override `file.encoding=COMPAT`; procedimento atual em `PORTING_NOTES.md`.

---

## Validação e Encerramento da Fase 2

A Fase 2 e a oitava fatia foram concluídas com ressalva do cenário 8, e a Fase 3 foi autorizada em 08/11/2026. A tabela completa de validação integrada (cenários 1 a 7 e 9), comandos e evidências do servidor dedicado e clientes multiplayer estão preservados na íntegra em [fatia-08-validacao-integrada.md](archive/fatia-08-validacao-integrada.md). A documentação e os testes da fatia 9 estão preservados em [fatia-09-ferramentas.md](archive/fatia-09-ferramentas.md).
