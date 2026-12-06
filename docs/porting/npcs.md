# NPCs — contrato da fatia 24

## Implementação e fronteiras de validação

Recorte aprovado implementado em `harvestfestival.npcs`/`harvestfestival.npcs.client`: tipo `harvestfestival:jamie`, criação pelo `/summon` administrativo do motor, sem item/receita/spawn natural. `JamieEntity` usa `PathfinderMob`, sem goals, com NoAI, persistência obrigatória e recusa de dano; reaplica essas invariantes após ler dados. Não coleta itens. `/kill` remove diretamente o exemplar, sem dano, loot ou experiência, para permitir limpeza administrativa. Física e deslocamento externo continuam pertencendo ao motor; ausência de rotina não significa uma estátua imóvel.

**Persistência e identidade:** o próprio `EntityType` identifica Jamie; não há campo NPC duplicado, registro paralelo de habitantes, cidade fictícia ou attachment novo. `Entity.save/saveAsPassenger/saveWithoutId/load` persiste `id=harvestfestival:jamie`, UUID, posição e dados comuns; `Mob` persiste flags. `EntityType.by/create/loadStaticEntity` resolve o ID no registro e rejeita desconhecidos/ausentes sem fallback para Jamie. Sem save antigo de NPCs para migrar. Cada invocação explícita cria exemplar independente, conforme decisão aprovada; nenhum handler de login/chunk cria cópias.

**Sincronização:** tracking padrão do motor, raio configurado de cinco chunks e intervalo três ticks (equivalência dos 80 blocos/três ticks de `HFNPCs.preInit` original). `ServerEntity.addPairing/sendPairingData` envia entidade e dados; `ClientboundAddEntityPacket` transporta tipo, UUID, posição e rotação, inclusive ao novo observador. Não há payload próprio, consumidor de calendário ou mutação de dados do jogador.

**Aparência e nome:** `entity.harvestfestival.jamie`: “Mayor Jeimmi” em en_us e pt_br. Por decisão explícita do responsável, os NPCs desta e das próximas fatias mantêm o nome original em inglês, sem nomes diferentes por idioma. A versão inicial usou “Dionísio” do pt_BR original; essa escolha foi substituída pela decisão atual, mantendo a evidência histórica. Jamie é o identificador interno; nome padrão vem do tipo. Sem placa sobre a cabeça, como `RenderNPC.canRenderName=false`. Malha 64×64 herdada de humanoide, braço esquerdo largo com UV 32,48 e sem espelhamento, demais partes conforme `ModelBiped`; escala 0,9375, altura lógica 1,6 e largura 0,6. Jamie mantém height=1, offset=0 e alex=false na referência. Renderizador usa estado moderno, sem camadas de equipamentos fora do recorte administrativo.

**Proveniência:** textura `assets/harvestfestival/textures/entity/jamie.png` copiada byte a byte de Snownee/Harvest-Festival, branch 1.12.2-0.6.X; SHA256 `f01c5119e3e66cae3f64c35bac93719d4d5dafb0a8d97b40c3b3445c8892f841`. Licença/aviso MIT já preservados em `META-INF/licenses/harvest-festival-original.txt`. Hash e dimensões conferidos, sem inspeção visual em jogo. Herança conferida no [ModelBiped 1.12.2](https://github.com/KealJones/mc-1.12.2-source_files/blob/master/src/minecraft/net/minecraft/client/model/ModelBiped.java), além de `ModelNPC`/`RenderNPC` locais; leitura de código, não observação no original.

**APIs verificadas:** fontes locais exatas `build/moddev/artifacts/minecraft-patched-26.2.0.93-sources.jar`: `EntityType.Builder`, `Entity`, `Mob`, `LivingEntity`, `PathfinderMob`, `ServerEntity`, `ClientboundAddEntityPacket`, `HumanoidModel`, `MobRenderer`, `HumanoidMobRenderer`, `LivingEntityRenderer`; `neoforge-26.2.0.93-sources.jar`: `EntityAttributeCreationEvent` e `EntityRenderersEvent.RegisterLayerDefinitions/RegisterRenderers`. Registro por `DeferredRegister`, atributos pelo evento e cliente por `EventBusSubscriber(Dist.CLIENT)`. Sem mixin/AT/reflexão. Identidade pelo tipo e estado de renderização são adaptações modernas; ausência de cidade/diálogo/rotina/dano são simplificações explicitamente aprovadas, não paridade final.

**Cobertura:** testes de registro/atributos/dimensões, ID salvo pelo codec real com rejeição de IDs inválidos/ausentes, ida e volta do pacote de criação para duas decodificações independentes, integridade da textura/traduções e bake da malha. Não equivalem a carregar uma entidade em mundo, validar disco/chunk, sessão dedicada, reconexão, dano em jogo ou dois clientes reais. Resultado final do build no STATUS. Cliente, servidor de jogo e original não executados nesta implementação; aceite manual permanece pendente, conforme preferência do responsável.

## Estado e recorte aprovado

Plano de 05/12/2026 aprovado explicitamente pelo responsável na resposta «Aprovado», incluindo recorte, simplificações, pacotes e sequência; implementação registrada acima. Fatia 23 testada e aprovada pelo responsável; isso não atribui testes ao agente nem detalha cenários não relatados. A Fase 3 continua vigente.

**Recorte aprovado:** presença persistente de Jamie, um único NPC humano do original, acessível apenas por invocação administrativa para validar o ciclo servidor → entidade → aparência no cliente → salvamento → recarga. É uma primeira fatia técnica vertical observável, não a entrega de um morador funcional, tutorial ou aquisição em survival. Escolha de Jamie: `HFNPCs.MAYOR`, identidade padrão da entidade base e caminho humano comum, sem a especialização do construtor, minerador ou deusa.

Entregar identidade estável, nome original em inglês em todos os idiomas, modelo/textura originais adaptados ao renderizador moderno, dimensões conferidas e persistência da entidade sem despawn natural. A identidade deve permanecer igual após descarregar/recarregar o chunk, reconectar e reiniciar o mundo/servidor; não recriar entidades durante login ou renderização. Não introduzir item invocador, receita ou spawn natural nesta fatia.

## Evidência consultada

Leitura estática da referência `reference/original-1.12.2/src/main/java/joshie/harvest/`, branch 1.12.2-0.6.X; nenhum jogo original executado:

| Fonte e ponto | Comportamento comprovado / consequência |
| --- | --- |
| `npcs/HFNPCs.java`, `MAYOR` | Jamie, mulher, idosa, aniversário em 8 do verão. A 24 não ativa efeitos de aniversário nem duplica a tabela já existente do jogador. |
| `npcs/NPCHelper.java`, `getEntityForNPC` | Jamie usa `EntityNPCVillager`; construtor, minerador e deusa têm entidades especializadas. |
| `npcs/entity/EntityNPC.java`, construtor, `getName`, `canDespawn`, NBT e spawn data | Persistência habilitada, sem despawn natural; nome vem da definição NPC; tamanho 0,6 × (1,6 × altura do NPC). Salva identificador `NPC` e cidade `Town` quando presente; envia identidade/cidade ao cliente. |
| `EntityNPC.getTownUUID` e `NPCHelper.getNPCIfExists` | Resolve cidade próxima, registra habitante e trata duplicata; a busca usa UUID do NPC na cidade e entidade encontrada no servidor. Não comprova unicidade global entre dimensões ou entidades descarregadas. |
| `npcs/item/ItemNPCSpawner.java`, `onItemUse` | Reposiciona NPC vivo encontrado ou cria acima do bloco; reduz a pilha. Não é um ovo vanilla nem autoriza inventar uma receita. Seu vínculo com cidade impede copiar somente a criação e chamá-la de paridade. |
| `EntityNPC.processInteract`, `NPCHelper.getGuiIDForNPC` | Abre GUI no servidor, com escolha dependente de ocupação, loja e relações; conversa não é mensagem de chat isolada. |
| `npcs/entity/EntityNPCHuman.java` | Natação, olhar, portas, conversa, pathing e agenda; dano pode alterar relações e aplicar regeneração; morte marca retorno pela cidade. Não assumir IA vanilla de aldeão, invulnerabilidade ou morte definitiva como equivalentes. |

## Dependências, decisões aprovadas e verificações pendentes

- Reutilizada base de registros/recursos e infraestrutura de servidor/cliente. Aprovados e criados somente `harvestfestival.npcs` e `harvestfestival.npcs.client`, produção e testes correspondentes. Cliente isolado para não carregar renderização no dedicado; inicialização dedicada real ainda a validar.
- Cidade, residência, agenda, construção, missões, lojas, diálogo, presentes e relações formam um ciclo real no original. Nenhum pacote desses sistemas é solicitado nesta 24; animais, pesca, mineração e culinária completos não são pré-requisitos desse recorte.
- **Decisão de escopo aprovada:** manter temporariamente o exemplar administrativo sem cidade, agenda, diálogo e efeitos relacionais. Isso é simplificação autorizada pelo responsável, não equivalência com o original. Não criar cidade fictícia, saudação inventada ou simuladores dos sistemas ausentes.
- **Decisão de comportamento aprovada:** para manter a 24 pequena, entregar exemplar sem IA de rotina e sem dano durante a validação administrativa. Ambas são divergências temporárias do humano original aprovadas explicitamente pelo responsável; não tratá-las como comportamento final dos NPCs.
- Aprovados Jamie e acesso administrativo por `/summon` do motor, sem comando HF próprio. Cada invocação explícita poderá criar outro exemplar; não prometer a unicidade por cidade original. Essa diferença foi aprovada explicitamente.
- Identidade persistida na entidade pelo tipo, sem attachment do jogador ou banco paralelo. Formato, tratamento de identidade inválida, APIs, modelo, escala e licença verificados conforme a implementação acima; permanecem pendentes somente os cenários reais de validação, sem presumir APIs de sistemas futuros.
- A tabela de aniversários e o calendário existentes só serão consumidos quando a fatia correspondente tiver esse comportamento; não criar segundo relógio nem atualizar relações fictícias no `NewDayEvent`.

## Critérios de conclusão da futura implementação

1. Decisões acima e pacotes aprovados e registrados no STATUS antes do código; fontes/API exatas e divergências registradas neste contrato.
2. Jamie invocável administrativamente, identificável por nome e aparência original, sem aquisição normal ou conteúdo de outro NPC. Testes de dados/identidade e validação visual real separados.
3. Identidade e entidade preservadas em salvamento/recarga, unload/reload e reconexão; observadores distintos veem o mesmo NPC sem duplicação automática. Identidade inválida tratada de forma definida e testada, sem substituição silenciosa por outro personagem.
4. Servidor dedicado inicia sem classes de cliente; validação com dois observadores cobre tracking inicial e tardio. Build e testes automatizados não substituem esses cenários de jogo.
5. Nenhum efeito em ouro, aniversário, remessas ou agricultura. Caso o escopo passe a incluir interface, incorporar novamente o critério de isolamento do cenário 8, encerrado na 21-E, sem reutilizar aquele aceite como teste da nova interface.
6. Build aprovado, documentação atualizada, limitações declaradas e aceite do responsável. Testes manuais/controle de aplicativos pelo agente somente mediante solicitação explícita; até lá, esses critérios permanecem a executar pelo responsável ou em tarefa autorizada.

## Sequência aprovada

**24 — exemplar persistente de Jamie → 25 — foice nas ervas daninhas HF → 26 — próximo recorte de NPCs, a planejar.** A 25 é obrigatória e não depende de concluir NPCs; deve ser entregue antes de ampliar o catálogo ou iniciar diálogo/cidade na 26. Seu levantamento e critérios estão em [Ferramentas](ferramentas.md#fatia-25-proposta--foice-nas-ervas-daninhas-hf). A 26 deverá conferir os caminhos de cidade/residência e interação antes de escolher um único fluxo funcional, sem pré-aprovação nesta sequência.

Coleta diária geral, ferramentas especiais de madeira/pedra e 19-B integralmente adiadas. A 25 não inclui flores, folhas ou vegetação vanilla, mesmo que o predicado antigo da foice fosse mais amplo.
