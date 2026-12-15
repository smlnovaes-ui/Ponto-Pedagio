# Marcos

- [x] 0A — Escopo e documentação inicial.
- [x] 0B1 — Incorporar Beta 02 integral, delta conhecido Beta 03 e matriz de aceitação.
- [x] 0B2 — Incorporar consolidação Beta 03 oficial e resolver relatório misto.
- [ ] 0C — Validar ambiente Android e selecionar fontes de rotas/tarifas, OCR e pesquisa.
- [ ] 1 — Protótipo Android com os dois modos e fluxo de revisão.
- [ ] 2 — Domínio, cálculo e PDF padronizado com testes.
- [ ] 3 — Importação de extratos e validação de registros.
- [ ] 4 — Reconstrução sem extrato, fontes oficiais e vigência.
- [ ] 5 — Salvar, compartilhar pelo WhatsApp, testes Android e entrega APK.
- [ ] Futuro — cadastro manual, GPS, rastreamento, financeiro e integração opcional Ponto Drive.

Não iniciar funcionalidades a partir de requisitos não confirmados. Validar saída de cada marco antes de avançar.

## Preparação incremental
- [x] 0.0.9 — Contrato integrado de prévia/documento e aprovação dos dados completos, validado na JVM.
- [ ] Android — Implementar adaptadores e interface; validar em SDK/emulador antes de declarar o marco 1 concluído.
- [x] 0.0.10 — Estrutura Android nativa e ligação de entrada/perguntas ao NEXUS; adaptador testado na JVM.
- [ ] Compilar APK de depuração e testar UI com SDK/emulador; conectar extração, fontes e prévia/PDF.
- [x] Revisão documental OpenAI — estratégia local-first, segurança, contratos, critérios de avaliação e custos registrados em REVISAO_OPENAI.md.
- [ ] EXTRATOR — parser local + corpus de avaliação anotado; PDF/OCR e provedores avaliados separadamente.
- [x] Complemento metodológico das seis aulas — AGENTS, PLANS, rotina de auditoria local e skill do repositório.
- [x] 0.0.11 — EXTRATOR textual local e sugestões na fonte Android; testes JVM e exemplo de extrato real convertido externamente.
- [ ] EXTRATOR — leitura PDF/OCR no Android, revisão de campos e associação de registros, corpus amplo e homologação.
- [x] 0.0.12 — Regressão de ordem do acionamento, rótulos sem dois-pontos e empresa sugerida.
- [x] 0.0.13 — Integração de campos ausentes/conflitantes à revisão do NEXUS/Intake; categoria e sugestão de data pelo extrato.
- [ ] Objetivo de interoperabilidade e aprendizado: acompanhar as sete etapas em GOAL.md.
- [x] 0.0.14 — Núcleo de comunicação e revisão de extrato testados; integração operacional ainda pendente.
- [x] 0.0.15 — Associação seletiva integrada ao Intake/NEXUS, fonte Android para PDF/OCR local, revisão e bloqueios; 19 verificações novas na JVM.
- [ ] Homologar leitura e OCR Android com extratos reais variados; persistir associação entre atendimentos, tratar ambiguidades e estornos.
- [x] 0.0.16 — Persistência de reservas por fingerprint, reimportação, concorrência no processo e falha fechada; integração Intake/NEXUS testada na JVM.
- [ ] Homologação pessoal com extrato abrangente, divergências de OCR, estornos e liberação auditada; homologação Android.
- [x] 0.0.17 — Aprendizados PANDA/PIER: cobertura observada, extratos complementares, janela de viagem, cabeçalho PIER, política integral no Intake e aquisição HTTPS de fontes fixas.
- [ ] Homologar Android, incluir demais layouts, revisão de estornos e liberação auditada; CARTÓGRAFO e validação automática do PESQUISADOR.
- [x] 0.0.18 — Corpus nacional sintético: 15 atendimentos, 86 verificações JVM adicionais; condições geográficas e tarifas reais não homologadas.
- [x] 0.0.19 — CARTÓGRAFO/PESQUISADOR: contratos e piloto Dutra, verificação cruzada, bloqueio de tarifa pendente; 21 verificações JVM.
- [ ] Roteador geográfico nacional, catálogo abrangente e histórico vigente, pesquisa automática e validação de Free Flow; integração operacional ao NEXUS e Android.
- [x] 0.0.20 — Leitura restrita de tabelas ANTT e proveniência de candidatos; 20 verificações JVM.
- [ ] Validar adaptador com HTML real recebido no Android, documento de vigência, tabelas de concessionárias e fontes estaduais.
- [x] 0.0.21 — Descoberta federal por BR/UF/trecho e status declarado, parser CSV baseado em dicionário ANTT; 17 verificações JVM.
- [ ] Homologação CSV vivo, descoberta de concessionárias e tarifas por fontes estaduais/municipais, correlação histórica de concessão e operação.
- [x] 0.0.22 — Investigação de praças a partir de extrato detalhado, sem identificação pelo preço isolado; 12 verificações JVM.
- [ ] Priorizar homologação dos extratos detalhados e genéricos, depois reconstrução sem extrato.
- [x] 0.0.23 — Descoberta dinâmica de fontes federais pelo diretório ANTT, sem cadastro de URL por concessão; 12 verificações JVM.
- [ ] Ligar descoberta ao catálogo automaticamente, fontes estaduais e validação de páginas descobertas; homologar HTML vivo.
- [x] 0.0.24 — Integração automática catálogo → descoberta federal por concessionária, deduplicação e falha explícita; 12 verificações JVM.
- [x] 0.0.25 — Leitura de candidatos categoria 1 em páginas tarifárias ANTT descobertas dinamicamente; 10 verificações JVM.
- [ ] Vincular identidade de praça e vigência por ato regulatório; ampliar formatos, conferência cruzada e homologação real.
- [x] 0.0.26 — Pesquisa histórica vinculada às datas das passagens, descoberta de atos candidatos e seleção de evidência temporal; 10 verificações JVM.
- [x] 0.0.27 — Leitor inicial de atos regulatórios, vigência explícita e linhas tabulares restritas; aquisição PDF na fonte Android; 16 verificações JVM.
- [ ] Homologar atos reais, tabelas de anexos, correspondência geográfica, datas relativas à publicação e segunda fonte independente antes de autorizar tarifas.
- [x] 0.0.28 — Protocolo de recuperação da investigação, complemento documental e bloqueio de tarifa sem prova; 18 verificações JVM.
- [ ] Homologar interação Android, roteamento real e persistência de rascunhos entre sessões.
- [x] 0.0.29 — Datas numéricas, matriz de anexo, contrato de vinculação revisada e pontos de partida estaduais SP/RS; 15 verificações JVM.
- [ ] PESQUISADOR: descoberta e aquisição realmente automática estadual/operadoras, revisão de evidência vinculada no fluxo Android, formatos adicionais/Free Flow e homologação com documentos vivos.
- [x] 0.0.30 — CARTÓGRAFO com extrato: sequência observada, qualificadores, sentido explícito, alertas geográficos e recuperação; 14 verificações JVM.
- [ ] Confirmar identidade histórica, ampliar fontes estaduais, homologar extratos reais e integrar cruzamentos validados à auditoria; não declarar rota reconstruída a partir de sequência observada.
- [x] 0.0.31 — PASCAL/ARGOS integrados ao núcleo com extrato e contrato Intake/NEXUS; 21 verificações.
- [ ] Vincular resultado auditado ao EDITOR e aprovação, implementar PDF Android e obter evidências revisadas reais via CARTÓGRAFO/PESQUISADOR.
- [x] 0.0.32 — EDITOR ligado à auditoria, PDF local independente de Android, prévia/aprovação e gravação via SAF na fonte Android; testes JVM e inspeção visual sintética.
- [ ] Homologar gravação Android e integrar fontes reais revisadas; compartilhar PDF por WhatsApp.
- [x] 0.0.33 — Compartilhamento nativo de PDF aprovado na fonte Android, WhatsApp/Business e seletor alternativo; 8 verificações JVM.
- [ ] Homologar envio real e persistência de rascunhos/atendimentos; confirmar resolução da dependência AndroidX no build.
- [x] 0.0.34 — Persistência local multiatendimento, retomada de rascunho e histórico versionado PDF; 17 verificações JVM.
- [ ] Homologar Android, restauração após morte do processo, correções de vínculos reservados e armazenamento de originais binários se necessário.
- [x] 0.0.35 — Memória compartilhada inicial: contexto existente, rascunho privado e cache público de descoberta; 15 verificações JVM.
- [ ] Aprendizado supervisionado, controles de acesso adicionais e homologação de eficiência Android.
- [x] 0.0.36 — Aprendizado supervisionado inicial de aliases públicos e integração de sugestões; 16 verificações JVM.
- [ ] Ampliar aprendizado a outros padrões com corpus separado, auditoria de revogações, autorização e homologação Android.

- [x] 0.0.37 — aprendizado automático inicial de aliases públicos sem aprovação humana; 15 verificações JVM.
- [ ] Aprendizado de outros conhecimentos, corpus independente, auditoria/revogação e homologação Android.

## Aprendizado autônomo — ordem de execução
1. EXTRATOR: formatos de extrato (0.0.38: descoberta de layout rotulado; memória persistente e corpus real pendentes).
2. EXTRATOR: formatos de acionamento.
3. PESQUISADOR: fontes oficiais e estratégias.
4. CARTÓGRAFO: rodovias e praças.
5. ARGOS: padrões de erros.
6. NEXUS: coordenação.
7. Avaliação contínua e reversão.

- [x] 0.0.39 — Base integrada das sete prioridades: CSV/TSV entre aspas, rótulos WhatsApp, contadores locais tipados, ranking de fontes públicas, revalidação de aliases, perfil de pendências ARGOS, ordenação de consultas e reversão automática de prioridade. 20 verificações novas.
- [ ] Aprender esquemas inteiramente desconhecidos e reutilizar mapeamentos com validação independente; corpus real, fontes estaduais, investigação nacional, ações adaptativas ARGOS e NEXUS além do ranking, avaliações independentes e homologação Android.
- [x] 0.0.40 — Saída estimada pelo acionamento + prévia, com testes JVM; reconstrução sem extrato ainda pendente.
- [x] 0.0.41 — padrão estimado de permanência de 30 min, ajustável; núcleo JVM.
- [x] 0.0.42 — Motor de correlação sequencial reutilizável com piloto Dutra, testes JVM.
- [ ] Alimentar com hipóteses de roteamento nacional validadas e homologar Android com extratos reais variados.
- [x] 0.0.43 — relações geográficas revisadas e rejeição de conflitos explícitos; descoberta e atualização autônomas de relações ainda pendentes.
- [x] 0.0.45 — cache federal e ponte geográfica/sequencial, JVM.
- [x] 0.0.46 — contrato OSRM e reconstrução temporal por segmentos previamente atribuídos, JVM.
- [ ] Servidor de roteamento autorizado, geocodificação e atribuição independente de rodovia/UF/sentido; importação real ANTT e estadual; homologação pré-Android completa.
- [x] 0.0.47 — adaptador OSRM testado com transporte simulado; fonte AGETRANSP/RJ descoberta.
- [ ] Configurar endpoint autorizado, verificar respostas reais e atribuir rodovia/UF/sentido; fontes estaduais com importação e tarifas históricas.
- [x] 0.0.48 — resposta externa OSRM de teste interpretada, índices locais de endereço e refs rodoviárias, contrato consultivo revisionado; ARTEMIG.
- [ ] Serviço de produção autorizado, índice nacional geocodificado, segmento com UF/sentido comprovados, integração Intake/NEXUS/EDITOR real.
- [x] 0.0.49 — NEXUS/Intake recebe e seleciona hipótese vinculada à sessão/revisão; testes de obsolescência.
- [ ] Provedor autorizado e botão de pesquisa no Android, persistência de hipóteses e integração com evidências geográficas/tarifárias.
- [x] 0.0.50 — perfis e memória individual, troca direta tipada em Collaboration, diagnóstico e observação de pendências.
- [ ] Conectar avaliadores independentes reais, habilitar seleção adaptativa cautelosa, validar eficiência com corpus e Android.
- [x] 0.0.51 — avaliação estrutural de fontes e conferência aritmética, escolha de cache/atualização pelo NEXUS, priorização de recuperação.
- [ ] Avaliadores independentes de extração, geografia/rota, edição, UX e outros especialistas; medir redução real de perguntas, homologar dispositivo.
- [x] 0.0.57 — detecção consultiva de praças por proximidade de geometrias alternativas e navegação limitada de fontes estaduais com fallback federal indisponível.
- [ ] Validar com geometria real, converter candidatos em rodovia/sentido/vigência comprovados e conectar geocodificador e roteador autorizados.
- [x] 0.0.58 — contrato de geocodificação exata e roteamento ida/retorno autorizado; sentido inferido consultivamente por marcos de km.
- [ ] Configurar e validar fontes reais (geocodificação, roteamento e marcos); pesquisa tarifária histórica e homologação autônoma pendentes.
- [x] 0.0.59 — receita de provisionamento local e teste de saúde, sem downloads ou instalação efetiva.
- [ ] Executar importação regional em host com Docker, homologar HTTPS/autorização e rotas, depois ampliar cobertura e pesquisar tarifas oficiais.
- [x] 0.0.60 — motor de loop limitado, políticas NEXUS/CARTÓGRAFO/PESQUISADOR e gate independente ARGOS; comparação sintética de chamadas.
- [ ] Persistir trilhas, configurar alternativa de roteamento, integrar correções por novas evidências, medir desempenho real e homologar Android.
- [x] 0.0.61 — comunicação corretiva tipada e reauditoria limitada; integração ao adaptador de confirmação e diagnóstico Android.
- [ ] Provedores reais de pesquisa corretiva, confirmação geográfica na interface, persistência de trilhas e homologação integral.
- [x] 0.0.62 — persistência da trilha NEXUS, atribuição correta de estratégia e contrato de índice de endereços local com fallback autorizado.
- [ ] Produzir índice regional real, conectar roteamento Android, persistência dos demais loops, medir eficiência em dispositivo e concluir homologação com fontes oficiais.
- [x] 0.0.62 — roteador local experimental para grafo dirigido preparado; testes sintéticos.
- [ ] Converter extratos OSM com restrições de conversão, perfil automóvel, vinculação de endereço ao grafo, alternativas e validação real; não usar grafo piloto como roteador de produção.
- [x] 0.0.63 — auditoria adversarial de acionamentos e extratos; sete falhas iniciais reproduzidas e corrigidas, regressões ampliadas.
- [x] 0.0.64 — adaptador de endereço e ação de pesquisa de rota no Android, proteção de revisão e seis verificações JVM específicas.
- [ ] 0.0.64 — habilitar serviço HTTPS real, melhorar resolução de faixas e bairros sem adivinhar, persistir hipóteses ida/retorno e integrar auditoria sem extrato; validar Android e viagens reais.
- [x] 0.0.65 — coordenadas DMS e decimais, links explícitos Google/Waze, Plus Code completo com precisão de 10 caracteres, intervalos e referência de rua; testes JVM.
- [ ] Resolver links curtos autorizados, referências comerciais/rodoviárias, bairro/CEP, códigos curtos e tolerância a erros de digitação com evidência; homologação externa/Android e auditoria tarifária.
- [x] 0.0.66 — configuração técnica de mapas no build; pesquisa de datas em corredores, refinamento da sequência ida/volta e fixture abrangente com geração PDF JVM.
- [ ] Provisionar servidor real HTTPS e validar endereços/rotas; validar fontes históricas federais/estaduais, conectar evidências aprovadas ao gate Android, testar PDF/WhatsApp no emulador. CI e probe não substituem essas verificações.
- [x] 0.0.67 — reação à falha real do 0.0.66: fallback oficial CKAN, datas ISO e diagnóstico de erro. Regressão aprovada; não declarar sucesso da fonte até novo probe real.
- [ ] 0.0.68 — homologar fluxo de evidência da Ponte com fontes ao vivo, APK e extrato real; piloto limitado à categoria 1 e 03/12/2026.
- [ ] Homologar importação privada de mapas RJ em CI e provisionar serviço permanente autorizado; expandir para outras regiões sem usar demonstrações públicas.
- [x] Estudo Valhalla Mobile/Andorinha/GeocodeBR: contratos, catálogo fixado, validação de arquivos e piloto CI independente preparados.
- [ ] Executar provas reais, converter dados CNEFE, medir cobertura e desempenho, integrar ao APK principal e homologar no S26. Manter servidor opcional até aprovação.

- [ ] Ponte Rio–Niterói — QA isolado utilizando código do aplicativo, roteamento nativo, cruzamento e fontes ao vivo, auditoria e PDF; homologação antes de ampliar rotas. Sem alteração da versão estável.

## QA Moreira César — 15/12/2026 (branch experimental)
- Meta: identificar uma cobrança por sentido na BR-116, P06, tarifa integral na data do atendimento QA (03/12/2026), total de referência R$ 34,20, sem fixar a tarifa no motor operacional.
- Adicionado suporte ao arquivo JSON independente publicado pela ANTT, com validação de schema, campos e fallback CSV/Datastore/CKAN. Fonte: https://dados.antt.gov.br/dataset/praca-de-pedagio/resource/d400debd-8058-4971-9625-8b614b08cf9c
- Núcleo JVM: suíte core/test.sh aprovada; 33 verificações no catálogo nacional. Android com dados controlados: https://github.com/smlnovaes-ui/Ponto-Pedagio/actions/runs/49567561095 — aprovado (PDF e proximidade de cada rota; linhas de teste injetadas, não certifica travessias). O valor é extraído do fixture, não fixado no leitor. Restaurado acesso restrito ao método de aceitação de reconstrução.
- Android ao vivo: https://github.com/smlnovaes-ui/Ponto-Pedagio/actions/runs/49567561122 — compilou, porém os 4 caminhos de aquisição não retornaram dados aceitos pelo leitor; nenhuma emissão auditada. Próximo: diagnosticar Content-Type, tamanho, estrutura e status HTTP sem assumir que toda resposta JSON inválida seja HTML. Captura integral verificável, cruzamento do trace por sentido e validação das tarifas permanecem pendentes. Poços = cobertura incompleta; BH em espera. Main/0.0.68 preservados.

## P06 — diagnóstico HTTP e prova de captura oficial separada
- QA restrito: identidade por rodovia, município, operadora, km e sentido; aproximação de 150 m é candidata, não comprovante. Agrupamento de registros P06 equivalentes; direção por produto escalar no eixo deste corredor; conflito ou outra praça bloqueia. Teste JVM: 13 verificações adicionais aprovadas.
- HTTP registra status, tipo e tamanho quando a resposta é HTML; sem contornar controles de acesso. Nova prova CI por captura real de documentos oficiais no runner, com URLs, data, metadados e SHA-256 (integridade, não assinatura da ANTT), separada da consulta Android. Nenhuma captura sintética substitui fonte oficial. A captura não certifica vigência por si só; o leitor continua validando regras e datas. Emissão offline segue proibida.
- Ponto Rota: módulo futuro separado; rastreamento por raio não comprova transação e não deve certificar tarifa. APK estável intacto. Resultados Android pendentes.

- Resultado confirmado em 15/12/2026: job LIVE_ANDROID https://github.com/smlnovaes-ui/Ponto-Pedagio/actions/runs/49573666120/job/152645732458 passou; 275 praças, ida 100,284 km, retorno 106,145 km, uma passagem por sentido, 1710 centavos cada, PDF 3420 centavos. Artefato 16898570210. Homologação restrita ao piloto e cenário QA. Job capture falhou por envelope JSON; ajustar leitura sem remover validação de schema. O catálogo exportado não é uma tabela de tarifas; evidências oficiais tarifárias são separadas.
