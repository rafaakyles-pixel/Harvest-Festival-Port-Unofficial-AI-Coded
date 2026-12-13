# Abas criativas

Fatia 38: `harvestfestival:calendar` adicionada ao final dos itens visíveis da aba Ferramentas e blocos (após `blue_feather`), em pilha de tamanho 64 e com textura original `textures/items/calendar.png`. `CreativeTabsTest` atualizado (`33` itens visíveis distintos).

Fatia 33: `harvestfestival:blue_feather` adicionada ao final dos itens visíveis da aba Ferramentas e blocos (após `weed`), em pilha de tamanho 1 e com textura original `feather_blue.png` → `blue_feather.png`. `CreativeTabsTest` atualizado (32 itens visíveis distintos).

Fatia 22-B: seis galhos/tocos, seis pedras/rochedos e erva daninha adicionados após os aspersores na aba Ferramentas e blocos, nessa ordem, com pilhas normais. Recursos autorizados explicitamente pelo responsável; nenhuma aba nova. Coleta normal, preços e limites no [contrato de cultivos](cultivos.md#esclarecimentos-após-o-aceite--12112026). Teste de conteúdo/ordem atualizado.

Entrega autorizada da 20: 19-A recebeu aceite global do responsável, com plantio normal do Nabo Robusto, sem resultados individuais dos demais testes. 19-B permanece integralmente adiada, inclusive saco HF; decisões específicas “reavaliar se retomada”. Destinos implementados e testados na 20: sementes pêssego/laranja/banana/maçã/uva após as atuais; pêssego e aspersor velho definitivos são exemplares da 20-A, não itens fictícios de teste. Velho e ferro vazios ao final de Ferramentas e blocos; quatro produtos HF e folhas obtíveis somente busca; maçã nos destinos vanilla; bases/topos/frutos técnicos sem exposição. Destinos confirmados pelo responsável; nenhuma aba nova, receita de aquisição ou conversão automática. Detalhes e distribuição sazonal em [Árvores](arvores-frutiferas.md) e [Aspersores](aspersores.md). Cenário 8 permanece não executado.

Entrega 19-A autorizada: saco Nabo Robusto após grama na aba Sementes; produto somente na busca, ao final dos produtos HF. Recursos originais, ACA262 nas duas camadas e traduções incluídos. 19-B integralmente adiada, inclusive saco HF: nether wart permanece somente nos destinos vanilla preexistentes. Essa decisão sucede a proposta abaixo; exposição criativa não implementa aquisição pelo tutorial.

## Destinos propostos da 19 — sem implementação

Leitura de ItemHFSeeds.getSubItems/Crop.REGISTRY comprova exposição criativa original dos sacos tutorial_turnip e nether_wart; o campo privado de nether wart não impede enumeração. ItemCrop.getCreativeStack inclui produto tutorial próprio e exclui a variante HF legada de nether wart, cujo produto efetivo é vanilla. Essa exposição não comprova obtenção survival: tutorial depende de missões/trocas; saco nether wart não tem aquisição survival encontrada no núcleo.

Proposta explícita para as abas já aprovadas: acrescentar saco Nabo Robusto após grama e saco nether wart após ele na aba Sementes; produto Nabo Robusto somente na busca, seguindo a divisão moderna já adotada. Item vanilla nether wart conserva abas/busca vanilla, sem duplicata HF; bloco genérico permanece técnico. Sacos neck/body nas cores ACA262/8B0000; produto tutorial usa PNG original. Exposição permite testes, mas não implementa lojas, recompensas, distribuição automática ou conversão vanilla→HF. Recurso visual vanilla 26.2 e nome derivado de seu produto são adaptação proposta para nether wart, não validação visual realizada. Cenário 8 permanece aberto.

Em 18/11/2026, o responsável declarou a fatia 18 aprovada: aceite global de 18-A1/A2, 18-V e 18-B, sucedendo as pendências de aceite dessas entregas abaixo. Relatou ter visto a grama crescer em duas camadas; não foram informados resultados individuais dos demais testes. Nenhuma execução em jogo é atribuída ao agente. Cenário 8 não executado, dedicado/multiplayer pendentes e memória de camas por dimensão adiada permanecem explícitos.

Entrega da 18 autorizada em 18/11/2026: sementes de melancia/abóbora/grama acrescentadas ao final da aba; Feno somente na busca. Frutos vanilla preservam destinos vanilla e crop_top é técnico, sem item/aba. Sacos originais e item grass.png MIT incluídos; teste de ordem/destinos atualizado e tintas/recursos verificados por arquivo, sem aceite visual.

Levantamento anterior da 18, sem registro novo naquela etapa: proposta de acrescentar sementes de melancia/abóbora/grama ao final da ordem vigente, preservando todos os destinos anteriores; forragem somente na busca. Produtos vanilla conservam suas abas, sem duplicatas HF. Representação/item final da abóbora depende de decisão explícita; se próprio, seu destino deve integrar essa aprovação. Sacos reutilizam neck/body originais, cores C92B3E/E09A39/7AC958. Forragem usa crops/grass.png original, nomes Fodder/Feno, sem prometer funcionalidade de cocho. Evidência por leitura de recursos, sem validação visual.

Em 17/11/2026, o responsável informou que tudo ocorreu bem e declarou a fatia 17 concluída. Aceite global de 17-A/17-B1/17-B2/17-F1/17-F2/17-F3/17-F4, sucedendo as pendências de aceite dessas entregas abaixo, sem atribuir resultados individuais ou execução de cliente ao agente. Cenário 8 não executado, dedicado/multiplayer pendentes e memória de camas por dimensão adiada permanecem explícitos.

Responsável confirmou a fatia 16 finalizada ao solicitar a 17. Aceite global sucede pendências da 16 abaixo, sem inferir testes individuais de idiomas/aparência ou encerrar cenário 8/dedicado/multiplayer.

Aceite global da fatia 15 informado pelo responsável em 16/11/2026, incluindo 15-F, 15-A e 15-V; sucede as pendências de aceite dessas entregas registradas abaixo. Não atribui validação individual de aparência/idiomas, tráfego ou execução ao agente. Cenário 8 e dedicado/multiplayer permanecem pendentes; indicadores do regador confirmados funcionais.

Fatia 13 aprovada em 14/11/2026, com prioridade de implementação. Novos itens devem ter destino explícito nestas abas a partir desta entrega; não adicionar itens técnicos nem criar categorias adicionais silenciosamente.

- Sementes: nabo, pepino, trigo HF, cebola, espinafre, cenoura, beterraba, batata, morango, tomate, berinjela, repolho, abacaxi, milho, batata-doce, pimentão verde; ícone saco de nabo.
- Ferramentas e blocos: enxadas básica/cobre/prata/ouro/mystril, regadores básico/cobre/prata/ouro/mystril, foices básica/cobre/prata/ouro/mystril, caixa; ícone enxada básica. Ordem por família/tier aprovada na 15-F e estendida na 16-F; ordem anterior da fatia 13 era enxada, regador, foice, caixa.
- Produtos nabo/pepino/cebola/espinafre/morango/tomate/berinjela/repolho/abacaxi/milho/batata-doce/pimentão verde: somente busca global, conforme plano aprovado; trigo/cenoura/beterraba/batata/batata venenosa mantêm abas vanilla e busca, sem registros HF duplicados.

Fatia 17: cinco sementes acrescentadas após berinjela, cinco produtos após berinjela somente na busca e ouro/mystril após prata em cada família. Ferramentas novas sem carga/nível/dano; regadores vazios. Recursos originais e traduções acompanham cada recorte. Teste de ordem ampliado; sem receitas/serviços novos e sem aceite visual atribuído ao agente.

Ordem estável independente de idioma; sementes antes de ferramentas/blocos. Traduções en_us/pt_br. Pilhas normais, regador vazio e foice nova. Sem aquisição survival nova.

Fatia 16 aprovada e implementada: três sementes após batata, três produtos após espinafre somente na busca e foices cobre/prata após básica, novas com nível/carga/dano zero. Teste existente de conteúdo/ordem atualizado e executado na suíte de 192; build final reutilizou resultados. Texturas originais e idiomas empacotados; aparência em runClient não conferida pelo agente. Alimentação de todos os alimentos adiada em conjunto. Cenário 8 e dedicado/multiplayer permanecem pendentes.

15-F: quatro itens novos com texturas originais, carga/nível zero e dano zero; regadores mantêm reserva inicial vazia. Teste de conteúdo/ordem atualizado e executado; validação manual dos novos tiers pendente. Naquela entrega não houve alteração na aba de sementes ou nos produtos; 15-A e o recorte da 15-V vieram depois.

15-V não registra itens/abas nem muda seus destinos. Receitas novas produzem sementes vanilla existentes; não concedem aquisição de sacos HF. Restrições por tags não removem itens das abas ou inventários.

15-A autorizada: sementes novas depois de espinafre, na ordem cenoura/beterraba/batata, pilhas normais, sacos originais e traduções pt_br/en_us. Teste de ordem ampliado; ferramentas e produtos HF anteriores preservados. Obtenção por aba/comandos não antecipa lojas, ferreiro ou receitas. Validação visual em cliente permanece pendente.

Aceite posterior global da 15-A informado pelo responsável ao solicitar a 15-V; não atribui execução individual de aparência/idiomas ao agente nem encerra cenário 8.

API local exata 26.2.0.93: DeferredRegister com CREATIVE_MODE_TAB; builder/title/icon/displayItems/withTabsBefore; Output.accept e SEARCH_TAB_ONLY. Original HFTab consultado, mas divisão em duas abas é decisão do responsável.

Cenário 8 permanece não executado e vinculado ao complemento visual do regador. Abas e testes de componentes não comprovam sincronização de ouro/aniversário. Validação visual em runClient pendente.

Em 14/11/2026 o responsável declarou a fatia 13 completa. Aceite global, sem atribuir execução individual de cenários ou testes ao agente. Cenário 8, indicadores do regador e dedicado/multiplayer permanecem pendentes; fadiga, desmaio e recuperação seguem para a fatia 14.

Fatia 14: ordem anterior preservada, sementes novas após trigo e produtos novos após nabo/pepino na busca. Teste de conteúdo/ordem executado. Indicadores do regador confirmados funcionais pelo responsável; cenário 8 permanece pendente independentemente destas abas.
