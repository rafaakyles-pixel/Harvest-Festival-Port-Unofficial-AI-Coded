# Diretrizes e regras fundamentais para o desenvolvimento e portabilidade do projeto. 

**Alteração deste arquivo:** `AGENTS.md` só pode ser editado mediante autorização explícita do responsável para a alteração em questão. Autorizações para implementar features, corrigir bugs ou atualizar outros documentos não autorizam modificar este arquivo. A autorização de uma edição não se estende a edições futuras.

## 1. Visão Geral do Projeto
Portabilidade do mod Harvest Festival com **modernização da implementação** como prioridade.
- **Gameplay percebido:** regras, valores, progressão e interações que o jogador percebe devem corresponder ao original, conferidas nele antes de implementar. Não presumir regras vanilla ou de outros mods.
- **Prioridade à modernização:** entre reproduzir o original literalmente e uma solução moderna e idiomática para Minecraft 26.2 / NeoForge, escolha a moderna, mesmo quando isso se afastar do original. Modernização > fidelidade.
- **Liberdade com registro (sem pedir aprovação):** arquitetura, estruturas de dados, persistência, rede, uso de data components, datapacks, registros e eventos modernos, reorganização interna e pequenos ajustes de gameplay decorrentes dessas soluções. Registrar cada divergência no contrato pertinente em `docs/porting/`, com o motivo.
- **Exige decisão do responsável:** mecânica inexistente no original, remoção ou adiamento de feature do `FEATURES.md`, mudança de escopo de fatia ou fase, e ajustes amplos de progressão ou economia.
- **Visual:** texturas, modelos e animações não são área de criatividade. Reutilizar os do original (convertendo formato quando necessário) ou usar placeholders elaborados.
- **Base original:** Branch 1.12.2-0.6.X do repositório Snownee/Harvest-Festival (fork de joshiejack/Harvest-Festival, licença MIT).
- **Alvo:** Minecraft 26.2 com NeoForge 26.2.0.93.
- **Estrutura:** Um único mod durante o port, organizado em fronteiras desacopladas por mecânica (sem ciclos) para permitir futuro desmembramento em módulos/mods separados e pontes opcionais para mods externos após a conclusão do port.
- **Escopo:** Uso pessoal, sem publicação.

## 2. Fluxo de Início de Tarefa (Otimizado para Contexto)
Antes de escrever qualquer código, execute os seguintes passos de leitura direcionada:
1. **Prioridade do Prompt:** Leia prioritariamente os arquivos essenciais indicados de forma explícita pelo responsável no prompt da tarefa.
2. **Consulta Direcionada:** Se o prompt não especificar arquivos essenciais ou houver dúvida de fronteira:
   - Consulte apenas a fatia ativa em `docs/STATUS.md` (evite ler o histórico completo de fatias já concluídas).
   - Consulte o índice em `docs/PORTING_NOTES.md` e abra **apenas** o contrato de `docs/porting/` diretamente relacionado ao sistema alterado.
   - Consulte `docs/DEPENDENCIES.md` sempre que a tarefa criar API entre sistemas, alterar dependências entre pacotes ou introduzir serviço/ponte.
   - `docs/FEATURES.md` e catálogos em `docs/catalogs/` só devem ser lidos sob demanda explícita para planejamento de escopo ou inventário de variantes.
3. **Código de Referência:** Consulte em `reference/original-1.12.2/` apenas o código estritamente necessário para comprovar a mecânica em questão, incluindo condições, configurações padrão, exceções e interações relevantes. Quando o comportamento for herdado do Minecraft/Forge original, confira também essa implementação; não o deduza pela versão alvo. Se a leitura não esclarecer o funcionamento, valide no jogo original quando possível ou apresente a incerteza ao responsável antes de implementar.

**Atenção:** A fase atual do projeto e os pacotes permitidos estão definidos em `docs/STATUS.md`. Se a tarefa solicitada exigir ações fora da fase atual, interrompa o processo e solicite confirmação explícita antes de prosseguir.

## 3. Estrutura de Diretórios
- `reference/original-1.12.2/`: Código do mod original. **Estritamente leitura.**
- `src/`: Código novo. Único diretório onde a escrita de código é permitida.
- `docs/FEATURES.md`: Inventário de features por sistema, integrações adiadas e cobertura.
- `docs/catalogs/`: catálogos de consulta, lidos somente quando necessário: 
	 -  `variants.md`, `content-registries.md`, `quests.md`, `resources.md`.
- `docs/DEPENDENCIES.md`: Grafo de dependências, fronteiras aprovadas entre sistemas (DAG), contratos de API/serviços e sequência de modularização.
- `docs/PORTING_NOTES.md`: Registro de equivalências (1.12.2 → 26.2), mixins utilizados, decisões técnicas e integrações com outros mods.
- `docs/STATUS.md`: Controle de fases (pronto, em andamento, pendente, decisões em aberto).

## 4. Regras de Código e Modding
- **Evidência de gameplay:** Registre no contrato pertinente em `docs/porting/` as fontes consultadas e o comportamento comprovado. Diferencie leitura de código de observação em jogo; nunca atribua testes manuais não realizados. Divergência intencional segue a regra de liberdade da seção 1; mecânica ausente no original exige decisão explícita do responsável antes da implementação. Recortes de fatia delimitam o que será entregue, mas não autorizam inventar o funcionamento das partes incluídas.
- **Uso de APIs:** Não invente APIs de Minecraft ou NeoForge. Verifique a documentação oficial ou o código-fonte da versão alvo. Se a verificação for impossível, registre a incerteza como "não verificado" em `PORTING_NOTES.md`.
- **Sistemas Modernos:** Utilize sempre o equivalente moderno do NeoForge 26.2 (eventos, capabilities, registros, data packs) em vez de tentar replicar mecanismos obsoletos do Forge 1.12.2. Divergências em relação ao original seguem os níveis definidos na seção 1.
- **Data-Driven:** Priorize dados em vez de código hardcoded. Receitas, loot tables, tags, traduções (lang) e configurações devem ser implementados em JSON.
- **Tags:** É obrigatório o uso de tags para itens e blocos (sementes, cultivos, minérios, comidas, etc.) em vez de IDs fixos. Esta é a base para compatibilidade.
- **Mixins:** Devem ser utilizados como último recurso, apenas quando não houver alternativa viável via API ou evento. Todo novo mixin deve ser documentado em `PORTING_NOTES.md` detalhando o alvo e o motivo.
- **Integrações:** Integrações com mods específicos ficam listadas como "adiadas" em `FEATURES.md` e só devem ser implementadas mediante solicitação explícita.
- **Escopo:** Não refatore nem altere código que não faça parte do escopo direto da tarefa atual.
- **Origem obrigatória na referência (anti-invenção):** Antes de criar ou alterar mecânica de gameplay, missão, loja, item ou configuração, cite explicitamente a classe e linha de `reference/original-1.12.2/`. Se não existir na referência nem em decisão registrada do responsável, **pare e pergunte** — é proibido criar missões substitutas, recompras em lojas, temas ou atalhos de progressão sem autorização explícita.
- **Proibição de antecipar fatias futuras ou refatorações estéticas:** Não inicie trabalho de UI/polimento reservado a fatias futuras (ex.: `UI.0.x` / Fatia 51) nem crie assets ou sistemas fora da fatia solicitada no prompt.
- **Higiene de recursos (`src/main/resources/`):** É proibido manter packs descompactados de rascunho, sprites órfãos sem consumidor ativo ou fixtures de teste (ex.: `test_example.json`) dentro de `src/main/resources/`. Todo arquivo novo em `assets/` ou `data/` deve ter consumidor ativo no código ou em teste de produção.
- **Dúvidas:** Pergunte antes de implementar apenas se houver ambiguidade sobre o comportamento do original ou decisão de escopo (nível "exige decisão" da seção 1). Escolhas de API e de implementação são suas: decida e registre.

## 5. Pacotes e Arquitetura
- A criação de novos pacotes de sistema (ex: plantação, mineração, NPCs) é condicionada à existência prévia e aprovação do arquivo `docs/DEPENDENCIES.md`, com o devido registro em `docs/STATUS.md`.
- Cada tarefa deve consistir em uma fatia vertical pequena e de escopo fechado, contendo critérios de conclusão verificáveis definidos na própria solicitação.
- **Escrita de prompts de fatia:** prompts devem ser curtos, direcionados e caber confortavelmente em uma única sessão (quebrar em subfatias `NN-X1/X2` se acumularem múltiplos subsistemas). Especificar apenas: objetivo jogável, leitura mínima necessária, decisões já fechadas, armadilhas conhecidas da referência/código, fora de escopo e critérios objetivos de pronto — sem microgerenciar nomes de classes/implementação interna nem repetir regras permanentes já definidas neste `AGENTS.md`.
- **Fronteira de feature (Nível 1, obrigatório):** cada sistema possui pacote próprio com API pública mínima e classes internas `package-private` (ou em subpacote interno); nenhum sistema pode importar classes internas de outro nem criar ciclos no grafo de `docs/DEPENDENCIES.md`, com verificação automatizada na suíte de testes a partir da Fatia B1.
- **Pontes substituíveis (Nível 2, sem especulação):** criar interface de serviço (implementação padrão do port + adaptador opcional) somente quando houver candidato externo real documentado (ex.: estações/calendário, economia, remessas/precificação, construções); não criar abstração Java especulativa onde tags JSON/datapacks já bastam.
- **Invariantes e desmembramento (Nível 3, pós-port):** refatorações de fronteira não podem alterar gameplay percebido nem IDs de registro, attachments ou schemas NBT (`harvestfestival:*`); após a Onda 1, cada sistema com mixin hospeda seus próprios mixins em `<sistema>.mixin`; separação física em subprojetos Gradle/mods ocorre somente após a conclusão do port.

## 6. Build e Validação
- **Obrigatório:** O build deve ser executado antes da conclusão de qualquer tarefa, válido a partir da fase 1. Corrija falhas antes de reportar.
- **Comandos (Windows):** `.\gradlew.bat build` e `.\gradlew.bat runClient`.
- Limitações de verificação (exemplo: impossibilidade de abrir o cliente do jogo no ambiente atual) devem ser relatadas explicitamente na resposta.
- Nunca declare uma tarefa como concluída com sucesso sem ter validado o build.
- **Regra de verdade para testes:** É proibido declarar `0 falhas` ou concluir uma tarefa se qualquer teste de `gradlew test` falhar — mesmo que a falha pareça não relacionada ao escopo atual. Reporte-a como bloqueio imediato e resolva antes de concluir.

## 7. Controle de Versão (Git) e Entregáveis
- **Proibição:** Não execute comandos que alterem o repositório Git (`git add`, `git commit`, `git push`, `git rm`, `git reset`, `git checkout`, `git stash`, etc.).
- Ao finalizar uma tarefa, forneça como resposta:
  1. A lista exata de arquivos criados ou modificados.
  2. Um resumo técnico das alterações (máximo de 5 linhas).
  3. Instruções de verificação (comando ou ação). Para toda entrega com impacto jogável, incluir obrigatoriamente um **roteiro de verificação manual numerado e detalhado na resposta final** (pré-condições/comandos exatos, passo a passo da ação, resultado esperado visível e casos de borda) — nunca resumido a uma frase genérica.
  4. Uma sugestão de mensagem de commit (em português), seguindo o formato `tipo: descrição curta da mudança`.
  5. Divergências em relação ao original introduzidas nesta tarefa (uma linha cada), para revisão.
- Atualize `docs/STATUS.md` e `docs/PORTING_NOTES.md` sempre que a tarefa impactar o status estrutural ou técnico do projeto.

## 8. Convenções de Idioma
- Toda a documentação (arquivos `.md`) e mensagens de commit devem ser escritas em **Português**.
- Nomes de classes, pacotes, métodos, variáveis e identificadores devem seguir as convenções Java e Minecraft, escritos em **Inglês**.

## 9. Manutenção da documentação (controle de tamanho)

- **Leitura cirúrgica:** priorize estritamente os arquivos indicados no prompt da tarefa. Não faça leitura preventiva ou cumulativa de múltiplos arquivos de documentação. Quando consultar `docs/STATUS.md`, foque na seção da fatia ativa; quando consultar `docs/porting/`, leia apenas o contrato do sistema ativo. `docs/archive/` só é consultado quando houver referência explícita a procedimento histórico necessário.
- **PORTING_NOTES é uma entrada estável:** escopo, ambiente consolidado, decisões transversais, pendências obrigatórias e índice por sistema. Não acrescentar uma seção por fatia nem tabela global acumulativa de APIs. Meta de até 200 linhas, sem omitir informação nem juntar parágrafos artificialmente para cumprir contagem; detalhes vigentes vão ao contrato pertinente.
- **Ao concluir uma fatia**, atualizar no lugar o contrato de `docs/porting/<sistema>.md`: comportamento final, decisões do responsável, formato persistido, API pública, APIs verificadas com versão/evidência, limitações e validação. Evitar duplicar APIs já documentadas. Cerca de 15 linhas é meta para resumo, somente quando não omitir informações; contratos completos não têm esse limite.
- **Contagens de testes:** distinguir novos testes da suíte total e execução efetiva de resultados em cache. Não ampliar cobertura manual a partir de build ou codec.
- **Não registrar** em STATUS/PORTING_NOTES: roteiros manuais, horários/logs intermediários, tentativas falhas ou última linha literal do build. Roteiros novos vão **detalhados na resposta final** (nunca reduzidos ou omitidos); pendências obrigatórias e procedimentos reutilizáveis ficam no arquivo histórico pertinente ou seção de ambiente, com link.
- **Histórico:** evidências, incidentes e decisões substituídas vão para `docs/archive/fatia-NN-nome.md`, nunca apagados sem aprovação; referenciar no STATUS diretamente ou pelo índice histórico. Contratos ainda consumidos pertencem a `docs/porting/`, não exclusivamente ao arquivo histórico.
- **Ambiente:** consolidar procedimento e limitações no PORTING_NOTES; não repetir por fatia. Preservar evidências antigas no histórico.
- **Compactação existente:** exige tarefa própria autorizada e preservação de decisões, pendências obrigatórias (inclusive cenário 8), limitações e rastreabilidade. A manutenção rotineira dos contratos e índice segue esta regra sem exigir novas compactações periódicas.
