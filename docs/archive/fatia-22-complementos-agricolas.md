# Fatia 22 — complementos agrícolas anteriores aos NPCs

## Escopo e estado

Solicitação de 03/12/2026: executar A/servidor vazio, B/substituição na morte e C/umidade em recortes sequenciais. Aceites da 21-E preservados; NPCs, 19-B, milho duplo e expansão da foice excluídos. Responsável reafirmou prioridade das adaptações modernas sobre reprodução literal.

- 22-A: implementada e validada por amostras reais de vazio, entrada/saída e persistência.
- 22-B: recursos ausentes autorizados explicitamente pelo responsável e implementados com coleta normal, substituição sazonal/seca e pares; relato de aparência/coleta normal recebido. Cor do item da erva corrigida e confirmada em 04/12/2026.
- 22-C: implementada; validação automatizada e amostras reais de solo nos dois modos, recarga/reinício e ordem diária.
- A entrega encerra os três complementos no recorte registrado; não declara agricultura inteira concluída, não implementa NPCs ou ferramentas HF de conversão de recursos.

## Evidência do original — leitura, não execução

A: `HFCore.configure` define `NO_TICK_OFFLINE=false`; `OfflineTickHandler` só registra quando ativo, observa END de todos os mundos, testa lista global vazia e subtrai um do horário. `NewDayHandler` ignora atualizações diária/bihorária enquanto BLOCKED. Adaptação entregue impede avanço automático dos relógios modernos sem alterar suas pausas/taxas/frações, sem retroceder relógio já parado. Não pausa tempo total de jogo, entidades ou clima visual.

B: `TileCrop` consulta `CropData.newDay`; morte resulta de estado morto, NULL_CROP, seca configurada com água requerida e contador >2, ou `GrowthHandler.canGrow` falso (handler básico consulta estação). Hidratação precede essa avaliação. Sorteio `nextInt(4)==0`; dentro dele madeira quando `nextInt(5)<=1`, senão pedra quando novo `nextInt(5)==0`, senão WEED. Probabilidades totais: 75% murcho, 10% madeira, 3% pedra, 12% erva. Madeira/pedra têm seis variantes uniformes cada. Não confundir com drops instantâneos, quebra/colheita ou nova tentativa diária de planta já WITHERED, excluída pelo tickable. Duplos têm tratamento próprio no original; não foi portado parcialmente.

`BlockWood` define BRANCH_SMALL/MEDIUM/LARGE e STUMP_SMALL/MEDIUM/LARGE; `BlockRock`, STONE_SMALL/MEDIUM/LARGE e BOULDER_SMALL/MEDIUM/LARGE. Ambos usam `BlockHFSmashable`, níveis e ferramentas HF (machado/martelo). WEED pertence a `BlockFlower`. Levantamento inicial apontou ausência desses blocos/ferramentas e solicitou decisão. O responsável determinou criá-los. A releitura da herança comprovou que o recurso pode ser recolhido normalmente sem implementar a conversão especial de ferramentas HF: `BlockHFSmashable` recorre ao drop herdado, `BlockHFEnum` conserva o próprio item/metadado; `ForgeHooks.canHarvestBlock`, extraído de sources.zip do userdev 14.23.5.2846, e `Material` no bytecode 1.12.2 confirmam madeira sem exigência de ferramenta e rocha com níveis de picareta. O bloqueio inicial foi superado por esse recorte e pela autorização; não é pendência atual.

Entregues 13 registros de bloco/item em `harvestfestival.crops`, modelos/rotações convertidos do original, sete PNGs copiados de `textures/blocks` (stone0/1/2 e weed/weed1/2/3), loot do próprio recurso, preços originais por tags e aba existente. Texturas de madeira já eram vanilla no original; referências adaptadas para oak/spruce/dark_oak_log modernos. Fonte Snownee/Harvest-Festival, branch1.12.2-0.6.X, licença MIT. `Generate-22Resources.ps1` reproduz os dados sem escrever na referência. Identidades de metadado tornaram-se IDs separados; morte continua nos caminhos aprovados, agora com substituição e sem geração de drops.

C: `HFCrops.configure/init` define `DISABLE_VANILLA_MOISTURE=true` e desliga ticks aleatórios de farmland. `WateringTickHandler` e `WateringHandler` mantêm chuva/carga/preparo/secagem diária independentemente dessa opção. Opções de morte por seca e consumo dos aspersores já existem nos JSONs do port. Implementada somente a opção pendente, liberando o método vanilla moderno quando false; sem controle novo de enxadas.

## APIs e adaptações

Fontes locais exatas: `build/moddev/artifacts/minecraft-patched-26.2.0.93-sources.jar` e JAR de fontes NeoForge 26.2.0.93 no cache Gradle. Relógios: `ServerClockManager`, `MinecraftServer`, `TimeCommand`; solo: `FarmlandBlock`. Contratos vigentes detalhados em [Calendário](../porting/calendario.md#servidor-vazio--fatia-22-a) e [Ferramentas](../porting/ferramentas.md#controle-de-umidade--fatia-22-c).

`EmptyServerClockMixin` é necessário porque não há evento cancelável para o avanço central dos relógios. Não altera gamerules/pausa persistida, nem usa correção posterior que descarte frações. `FarmlandBlockMixin` já existente passa a consultar configuração. Dados recarregáveis por mundo, sem novos pacotes de sistema ou formatos salvos do mod. Pagamentos offline e ausência de compensação permanecem.

## Validação automatizada

- Intermediária A: build aprovado, 4 testes novos e 361 executados, zero falhas/erros/ignorados; cinco tarefas executadas/quatro UP-TO-DATE.
- Intermediária C: primeira execução teve uma falha na fixture do teste novo (trigo sem tag MAINTAINS_FARMLAND carregada pelo suporte). Corrigido para cultivo HF cuja tag é carregada; nenhuma mudança de produção decorrente dessa falha.
- Nova execução de `build runServer` aprovada, incluindo encerramento normal do servidor: 364 testes efetivamente executados, sete novos no total, zero falhas/erros/ignorados; três tarefas executadas/oito UP-TO-DATE no comando combinado. Resultados da tarefa test não foram reutilizados. Relatório XML em `build/test-results/test`.
- Cobertura: JSON/default/inválidos; alternância da política; detector na fronteira; aplicação de mixins; preservação diária e codec de umidade. Suíte anterior executada junto, incluindo chuva, ordem diária, regadores/aspersores, cultivos, persistência e remessas. Não equivale a novas sessões manuais desses caminhos.
- B acrescentou quatro testes: enumeração exata dos sorteios condicionais (75/10/3/12), alcance dos 13 recursos por tags, elegibilidade sazonal/seca/resgate/dedicado/morto após codec e commit único/falha. Total 368 executados, 11 novos nesta fatia. Em 04/12, primeira confirmação de build reutilizou nove tarefas UP-TO-DATE antes de runServer; não foi nova execução dos testes.
- Build após correção de tintura: 368 testes efetivamente executados, zero falhas/erros/ignorados, quatro tarefas executadas/cinco UP-TO-DATE; test executada, sem reutilizar seu resultado. `git diff --check` e hashes de texturas conferidos na revisão final.

## Sessão dirigida — observação do agente

Mundo separado `run/server/hf_validation_22`, datapack local `hf_22_validation`; pausa automática temporariamente em zero para distinguir relógio HF de pausa total. Cópia das propriedades anteriores em `build/tmp/fatia22-server.properties`. Cliente iniciado por `runClient`; entrada real solicitada após preparar terreno.

- A/true, zero jogadores: Overworld e End em zero; tempo total de jogo 868→1102 enquanto Overworld continuou zero. Servidor continuava executando comandos/ticks.
- A/false após `/reload`: ambos relógios em 325; Overworld chegou a 652 posteriormente, ainda sem jogadores. Configuração recarregada novamente para true e horário ajustado explicitamente para 23999; leitura posterior permaneceu 23999, sem emissão diária observada.
- C/false: solo próximo de água atingiu umidade 7; solo isolado sob trigo atingiu zero. Verificação por `execute if block` no servidor real, com chunk forçado e random_tick_speed 100; não é relato visual do responsável. Inicialmente a água se espalhou e contaminou a amostra seca; refeita em X10 com água confinada em X3 antes da leitura válida.
- C/true: preparados solo seco perto da água e solo úmido isolado. Amostra inicial e nova amostra após alternância conservaram 0/7. Cultivo HF preparado em `(6,101,6)`, estágio 1, solo 7, para próxima virada.
- Persistência real: encerramento normal e reabertura conservaram Overworld 23999, cultivo no estágio 1/seca 0/vivo e solos0/7. End foi lido em 741 após reabertura; não houve leitura imediatamente anterior ao encerramento para afirmar igualdade exata desse relógio. Nenhuma atualização diária registrada na carga. Propriedades anteriores restauradas no disco após iniciar a sessão isolada; próxima partida convencional volta ao mundo da 21-E e pausa 60. A sessão atual continua no mundo 22/pausa 0 até encerramento.

## Continuidade da validação — 03 e 04/12/2026

- A: HFTester1 entrou no dedicado a partir do relógio 23999; uma emissão diária 0→1, nabo 1→2/seca 1 e solo 7→3. Após a saída confirmada pelo responsável, relógio 26764 nas duas leituras enquanto tempo total 35399→35745; nenhum novo crescimento. O ingresso posterior dos clientes também ocorreu, sem refazer a regressão 21-E.
- B sazonal: 64 nabos e 64 gramas duplas, criados por comandos administrativos em área isolada do mundo 22. Uma virada de inverno produziu, nos simples, madeira 6/pedra 4/erva 12/murcho 42; nos duplos, 7/2/8/47. As 47 metades superiores murchas permaneceram e as 17 correspondentes a recursos foram removidas. Zero entidades de item na área após morte. Contagens obtidas em cópias de inspeção por clone/fill, sem destruir as amostras originais.
- B seca: opção já existente `dies_without_water_dedicated` temporariamente true em datapack; 16 nabos com seca 3, solo 0 e primavera. Virada produziu madeira 1/pedra 1/erva 2/murcho 12; sem entidades de item. Não altera o padrão do port, restaurado depois.
- `/reload` preservou integralmente blocos e dados das amostras sazonais; comparação de volumes originais/cópias também passou após segunda virada, sem ressorteio de mortos. Saves reais foram efetuados.
- Reinício final após save/stop: comparações integrais das duas áreas sazonais passaram novamente, sem entidades de item na área. Ambos clientes reconectaram; não houve novo sorteio na carga. Defaults de relógio/umidade/seca dedicado restaurados no datapack local e propriedades originais do servidor restauradas no disco. O mundo 22 conserva o relógio administrativo pausado usado na inspeção.
- Relato do responsável após roteiro curto de modelos, coleta de galho/pedra/erva em survival e recolocação: “Tudo normal”, exceto erva cinza no inventário/mão. Não atribuir teste individual a todas as 13 variantes. `HFCore` original usa cor básica de folhagem no item e folhagem do bioma no bloco. Corrigidos tint JSON do item (4764952) e fonte do bloco (foliage); responsável confirmou “Corrigido” após orientação de F3+T. A mudança de fonte Java do bloco requer nova abertura do cliente; a confirmação refere-se à cor do item recarregado, não a uma nova sessão de comparação de biomas.
- C: as amostras reais e a ordem diária acima complementam a suíte automatizada de chuva/rega/aspersores; não foi repetida uma matriz manual dessas combinações nem observado novo consumo de tanque nesta fatia. Sem execução do jogo original.
- Inspeção visual pelo agente não realizada: Computer Use retornou “Computer Use was not approved to use java”; a validação visual/coleta foi feita e relatada pelo responsável. Não houve contorno da restrição.
- Incidentes de execução: o app foi atualizado/reiniciado durante o trabalho e as sessões de terminal anteriores ficaram indisponíveis; XMLs preservados confirmaram 368 testes. Cliente 2 inicialmente resolveu localhost para IPv6 e recebeu conexão recusada; uso de 127.0.0.1 permitiu ingresso. Acesso inicial ao cache Gradle exigiu execução aprovada fora da restrição de escrita; sem alteração global de ambiente.

## Arquivos desta entrega

Em 05/12/2026, o responsável confirmou que já verificou a persistência e dispensou nova abertura do cliente para essa conferência. Relato registrado sem ampliar a cobertura individual das variantes; nenhum cliente reaberto nesta retomada.

Build final de 05/12/2026 aprovado, com as 9 tarefas atualizadas (`UP-TO-DATE`), incluindo testes. Esta conferência reutilizou os resultados anteriores dos 368 testes; não constitui nova execução da suíte.

Lista exata, separada entre criados e modificados, em [Arquivos da fatia 22](fatia-22-arquivos.md). Alterações preexistentes da 21-E preservadas.

Artefatos locais: mundo/datapack de validação, relatórios/logs e cópia de propriedades em build/tmp. Propriedades originais restauradas; nenhuma edição em AGENTS.md, referência ou Git.
