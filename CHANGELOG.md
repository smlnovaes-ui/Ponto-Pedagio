# 0.0.86 — Evidências e retificações

- Conciliação de cadeias explícitas de retificações ARTESP, com bloqueio de ciclos e ramificações conflitantes.
- Leitura conservadora de tabelas PDF de categoria 1 com colunas identificadas.
- Entrada de limites de trechos parciais da Dutra, mantidos como estimativa pendente.

# 0.0.85 — Experiências e avaliação

- Traços públicos locais, revisão de erros e recuperação de fontes em casos semelhantes.
- Avaliação de rotas com referências revisáveis e verificações de cache.

# 0.0.84 — Pedagogia dos agentes

- Currículo local por competência, exercícios com feedback e avaliação reproduzível.
- Busca orientada pela competência e pelo tipo de regra tarifária.

# 0.0.83 — Base fundamental

- Diagnóstico das oito dimensões por registro ativo de SP, RJ e MG.
- Pesquisa orientada pelas lacunas, com provas revisadas e vigência.
- Auditoria reproduzível e validação de evidências fixadas no GitHub.

# Histórico

## 0.0.82 — Conciliação tarifária
- Pesquisa no DOE por concessionária e leitura local de anexos em imagem.
- Comparação de atos e avisos com escopo, categoria e vigência.
- Referência revisada de R$ 0,60 para o trecho P2A de Mogi, sem cobrança automática de trecho não comprovado.
- Leitura conservadora de tabelas estaduais e ampliação da busca em RJ e MG.

## 0.0.81 — Pesquisa orientada (18/12/2026)
- Pesquisa automática de pendências SP/RJ/MG em fontes oficiais, com documentos vinculados e estratégias alternativas.
- Indícios anteriores orientam buscas futuras. Tentativas e fontes ficam disponíveis em Conferir reajustes.
- Revisões estaduais passam pelos leitores existentes e pela conciliação de conflitos. Localização e regras sem comprovação permanecem pendentes.

## 0.0.80 — Conferência tarifária assistida (18/12/2026)
- Lições locais de pesquisa e auditoria para os especialistas, com fontes identificadas.
- Novo Litoral com nove posições publicadas, incluindo dois pontos de monitoramento sem cobrança.
- Divergência P2A de Mogi bloqueada. Coordenadas e passagem dos pórticos ainda exigem confirmação.
- Alterações detectadas nas fontes da CNL suspendem as tarifas locais até revisão.

## 0.0.79 — Cobertura principal SP, RJ e MG (18/12/2026)
- Prioriza fontes, concessões e políticas dos três estados no monitor tarifário.
- Exibe por estado registros ativos sem lacunas e pendências, inclusive as que têm raio indeterminado.
- Mantém os demais estados no catálogo e o recorte de 1.000 km de Lorena. Esta versão não acrescenta tarifas oficiais.

## 0.0.78 — Free Flow (18/12/2026)
- Tabela da Deliberação ANTT 298/2026 para trechos completos da expressa da Dutra, com horário e tipo de dia informados.
- Sentido dos pórticos da Dutra verificado na geometria. Horário estimado de passagem para a Rio-Santos.
- Conferência mensal e manual do anexo da ANTT. Alterações exigem revisão. Trechos parciais e acessos incertos continuam pendentes.
- Regressões JVM com rotas armazenadas nos dois sentidos. Homologação Android depende da CI.
## 0.0.70 — conciliação dos bloqueios nacionais (17/12/2026)
- Classificação única para praça física, Free Flow e validador técnico não tarifável; nomes explícitos deixam de gerar tarifa convencional ausente.
- Conciliação auditável de aliases BR/UF somente com nome, município, km e número de rodovia coincidentes; conflitos de tarifa preservam a base anterior.
- Contratos encerrados/caducados e dois pontos legados de Viúva Graça são mantidos como históricos inativos, sem ocultar as concessões sucessoras.
- Isenção de automóveis em Trairão representada como passagem livre, distinta de tarifa monetária de R$ 0.
- Diagnóstico por raio de 1.000 km de Lorena e gate do snapshot persistido exigem zero bloqueios nacionais, zero no recorte e zero duplicidades.
- Regressão JVM e testes determinísticos dos caminhos de diagnóstico ampliados; homologação Android executada pela CI.

- QA Ponte: PDF e prévia sem bloco de fontes ou finalidade; evidências verificadas separadamente no artefato de auditoria. Sem mudança no APK estável.
## QA Ponte Rio–Niterói (branch experimental, sem alteração do APK estável)
- Prova instrumentada com fontes do app e biblioteca nativa; corredor oficial e sentido, tarifa e PDF com fontes. Atendimento sintético e bloqueios; resultado condicionado à CI.
- Teste LocalRoutingBridge autocontido para evitar dependências de classes de teste ausentes no GitHub.

## Estudo de mapas locais — 14/12/2026 (sem alteração da versão APK)
- Contratos Java de roteamento local e precisão geográfica, geração Andorinha fixada e piloto separado para validar dependências e dados reais.
- Workflow experimental de três provas; não substitui infraestrutura de produção nem altera o fluxo Android estável.

## 0.0.68 — 14/12/2026
- Piloto restrito Ponte Rio–Niterói: confronto da tabela ANTT, localização, índice da decisão e comunicado da concessionária para um dia e categoria revisados. Falha fechada e confirmação antes da auditoria/PDF.
- CI experimental de mapas privados OSRM/Nominatim com recorte Geofabrik RJ e referências públicas. Não é servidor permanente.
- Testes sintéticos e probes reais são independentes; APK e homologação externa sujeitos aos resultados da CI.

## 0.0.66 — 14/12/2026
- Configuração de mapas separada do atendimento; suporte a URLs autorizadas no build sem credenciais.
- Consulta histórica pelas datas disponíveis, fallback de fontes estaduais e refinamento de sequência cronológica.
- Fixture de extrato amplo, geração de PDF JVM, regressão de todos os testes e CI encadeado ao artefato Android.
- Não foi provisionado serviço real nem certificada tarifa oficial; homologação Android completa ainda pendente.

## 0.0.4 — 12/12/2026
- Catálogo de 50 perguntas adaptativas, respostas, condições e ações.
- Lições da simulação registradas; sem implementação Android.

## 0.0.3 — 12/12/2026
- Beta 03 oficial consolidada por 27 seções; Beta 02 histórica.
- Relatórios mistos separados por títulos; cinco casos de aceitação adicionais.
- Sem código ou testes executados.

## 0.0.2 — 12/12/2026
- Beta 02 integral preservada, delta conhecido Beta 03 separado.
- 21 requisitos rastreados e 24 cenários de aceitação definidos.
- Sem implementação ou testes executados.

## 0.0.1 — 12/12/2026
- Escopo 1.0 e funcionalidades futuras registrados.
- Regras recuperadas da Beta 03 e exemplos documentados.
- Arquitetura proposta e critérios de homologação inicial.
- Sem código Android ou APK nesta etapa.

## 0.0.5 — 12/12/2026
- IDs exclusivos, ATLAS e contrato futuro documentados.
- Núcleo Java inicial para classificação de associação e soma de tarifas validadas; 13 testes executados.
- Android SDK e Gradle não encontrados; UI, associação persistente, sequência geográfica, OCR e fontes externas pendentes.

## 0.0.6 — 12/12/2026
- 32 cenários adicionais de regressão executados; 45 verificações aprovadas no total.
- 70 simulações de mesa especificadas para homologação futura.
- Registradas lacunas entre simulação conversacional, especificação e implementação.

## 0.0.7 — 12/12/2026
- NEXUS inicial: seleção de perguntas, modalidades de extrato, retorno, alternativa por permanência, bloqueios e revisão da aprovação.
- 33 novos testes; 78 verificações no total.
- Ainda sem interface Android, persistência ou adaptadores reais.

## 0.0.8 — 12/12/2026
- Auditoria: 30.000 estados pseudoaleatórios; 200.527 verificações adicionais e 78 regressões aprovadas.
- ReportGate vincula linhas e revisão; rejeição de callbacks desatualizados com revisão explícita.
- Roteiro de auditoria pessoal registrado, execução conjunta pendente.

## 0.0.9 — 12/12/2026
- Simulação pessoal sem extrato aprovada pelo motorista (SOS do Vale, 28/11); não equivale a teste Android.
- Modelo imutável de documento liga cabeçalho, detalhes, evidências, vigência e valores à aprovação.
- Prévia HTML A4 com seções por proveniência; fontes internas não exportadas.
- 23 novas verificações, 101 regressões no total e 200.527 verificações pseudoaleatórias mantidas.
- SDK Android e Gradle continuam indisponíveis; PDF nativo, OCR, pesquisa e compartilhamento real não integrados.

## 0.0.10 — 12/12/2026
- Primeiro código-fonte Android nativo: tela de entrada, compartilhamento de texto recebido, seleção de arquivo, perguntas adaptativas e revisão da última resposta.
- ATLAS/Intake liga respostas reais ao NEXUS; valida datas, horas e permanência; preserva desconhecimento. Sugere data explicitamente rotulada, sem confirmação automática.
- 56 novas verificações de interação; 157 regressões no total, mais auditoria de 200.527 verificações.
- A seleção de arquivo ainda não importa seu conteúdo. Processamento externo bloqueado até adaptadores; não há emissão de PDF pelo aplicativo.
- Não foi possível compilar ou testar Android: SDK/Gradle/adb ausentes. Fonte não homologada em dispositivo.

## Revisão técnica sobre 0.0.10 — 12/12/2026
- Revisão de documentação oficial OpenAI: orquestração, extração estruturada, ferramentas, avaliações, segurança e custos.
- Regras permanentes e próximos critérios de aceitação atualizados.
- Sem integração de API, custo externo ou alteração de código nesta revisão; versão Android permanece 0.0.10.

## Complemento metodológico sobre 0.0.10 — 12/12/2026
- Revisão das seis transcrições do minicurso Hashtag, confrontada com documentação oficial de configuração Codex.
- Planejamento versionado, critérios de conclusão, rotina de auditoria local e skill de repositório.
- Sem alteração funcional no Android, sem banco de dados remoto, sem integração paga.

## 0.0.11 — 12/12/2026
- EXTRATOR local: acionamento e extrato textual, candidatos com proveniência, erros/ambiguidade, valores em centavos, datas reais e preservação do original.
- Fonte Android recebe texto colado, mostra resumo e sugere veículo do extrato mediante confirmação.
- 47 novas verificações (204 regressões acumuladas); auditoria adicional mantida. Teste real externo de texto: 39 lançamentos, 9 na data de 30/11, R$ 67,00.
- PDF/OCR Android, revisão individual e associação efetiva ainda pendentes. Nenhuma API paga.

## 0.0.12 — 12/12/2026
- Extração de acionamento independente da ordem dos blocos rotulados; rótulos sem dois-pontos aceitos. Cabeçalho de empresa sem rótulo tratado como sugestão, não como confirmação.
- 10.000 permutações pseudoaleatórias de 13 blocos com 120.004 verificações, mais regressões anteriores. Formatos sem rótulos ambíguos continuam pendentes.
- Sem homologação Android.

## 0.0.13 — 12/12/2026
- Intake/NEXUS: revisão única dos candidatos do acionamento, perguntas específicas somente para essenciais ausentes/conflitantes, categoria tarifária e opção de pendência.
- Extrato precede pergunta sobre data faltante; data única de passagem vira sugestão, nunca confirmação automática.
- CIA opcional no cabeçalho; campos complementares vazios não exigem preenchimento.
- 86 novas verificações e 10 verificações adicionais no teste de interação; 300 regressões acumuladas, auditorias de estado e ordem mantidas.
- Fonte Android atualizada sem build; pesquisa externa, associação completa, categoria/eixos efetivos de veículos especiais e persistência ainda pendentes.

## 0.0.14 — 12/12/2026
- GOAL.md registra sete etapas autorizadas e critérios verificáveis.
- Contrato de comunicação com isolamento, revisão, dependências, rejeição de respostas antigas e limite de tentativas.
- Revisão de extrato textual em lote, seleção explícita e preservação de registros excluídos.
- 41 novas verificações, 341 regressões; sem integração real de todos os especialistas, SDK/Gradle ausentes.

## 0.0.15 — 12/12/2026
- Associação explícita de passagens importadas, preservação do texto, identificação por hash e bloqueio de prováveis duplicidades.
- Leitor Android local PDF/texto/imagem com OCR integrado na fonte; ainda não compilado ou homologado.
- 19 verificações adicionais JVM; persistência multiatendimento e validação Android pendentes.

## 0.0.16 — 12/12/2026
- Reservas persistentes locais de passagens confirmadas impedem reassociação do mesmo fingerprint a um atendimento distinto.
- Reimportação em extrato abrangente e rechecagem no Intake; falha fechada em histórico inválido.
- 15 verificações adicionais de persistência e integração JVM; revisão de estornos, liberação auditada e homologação Android pendentes.

## 0.0.17 — 12/12/2026
- Cobertura observada, complementação de extratos sem repetir cópias exatas, período final confirmado, reconhecimento parcial de cabeçalho PIER e política integral no Intake.
- Consulta pública HTTPS a fontes ANTT e concessionárias da Dutra, sem dados pessoais; validação automática ainda pendente.
- 26 verificações JVM adicionais. Android não compilado nem homologado.

## 0.0.18 — 12/12/2026
- 15 cenários sintéticos nacionais e 86 verificações adicionais, com cobertura das cinco regiões.
- Sem alteração no motor de produção; sem homologação geográfica, tarifária ou Android.

## 0.0.19 — 12/12/2026
- CARTÓGRAFO e PESQUISADOR: contratos, piloto Dutra baseado em fontes oficiais, validação cruzada e bloqueio de conflitos/Free Flow.
- 21 verificações adicionais; roteamento nacional e pesquisa automática ainda não implementados.

## 0.0.20 — 12/12/2026
- Adaptador conservador ANTT para candidatos de categoria 1, proveniência e rejeição de estruturas ambíguas.
- 20 verificações adicionais JVM; validação cruzada automática ainda pendente.

## 0.0.21 — 12/12/2026
- Descoberta de praças por rodovia/UF/trecho na base federal, concessionária, km, status e data de inativação.
- 17 verificações JVM; CSV real e Android não homologados, fontes estaduais e tarifas dinâmicas pendentes.

## 0.0.22 — 12/12/2026
- Identificação candidata de praça a partir do extrato selecionado, alerta de homônimos e conflito de identificadores.
- 12 verificações JVM; consulta real ao CSV e Android pendentes.

## 0.0.23 — 12/12/2026
- Descoberta de concessões e páginas de pesquisa ANTT por links publicados; distinção de contratos encerrados e caducidade.
- 12 verificações JVM; HTML vivo, fontes estaduais, automação de tarifas e Android pendentes.

## 0.0.24 — 12/12/2026
- Integração de identificação candidata e descoberta automática federal por concessionária, consultas deduplicadas.
- 12 verificações JVM; sem validação automática de tarifas ou homologação Android.

## 0.0.25 — 12/12/2026
- Interpretação dinâmica de tabelas ANTT descobertas; proveniência e consultas deduplicadas.
- 10 verificações JVM; formatos externos e validação de vigência pendentes.

## 0.0.26 — 12/12/2026
- Pesquisa por anos da viagem e anterior, atos candidatos e seleção de evidências por passagem.
- 10 verificações JVM; leitura/validação automática de atos e Android pendentes.

## 0.0.27 — 12/12/2026
- Leitura conservadora de vigência explícita à meia-noite e linhas de tarifa integral de categoria 1 no mesmo ato; data de publicação não determina início de cobrança.
- Download restrito de PDF oficial descoberto, sem redirecionamento, até 8 MB e quatro atos por rodada; hash e origem preservados no resultado candidato.
- 16 novas verificações JVM (617 regressões e 320531 verificações adicionais aleatórias/de ordenação acumuladas).
- PDF real, formatos tabulares variados, fontes estaduais, concessionárias, vigência relativa e homologação Android ainda pendentes. Nenhuma tarifa aprovada automaticamente.

## 0.0.28 — 12/12/2026
- NEXUS/Intake: protocolo de recuperação por indisponibilidade, percurso incerto, documentação insuficiente e tarifa pendente.
- Pergunta de percurso sem repetição na sessão; códigos rodoviários informados filtram somente candidatos, sem alterar extrato ou validar tarifa.
- Aceita extrato posterior à ausência declarada, reinicia associação e exige revisão; preserva informação na recriação da Activity.
- 18 novas verificações JVM; Android, persistência de rascunhos entre sessões e roteamento nacional real pendentes.

## 0.0.29 — 12/12/2026
- Leitura de datas numéricas de vigência e matriz textual de anexo ANTT, categoria 1; cabeçalho P1/P2 também aceito no HTML.
- Contrato ReviewedTariff vincula ato a praça, categoria, sentido, intervalo documentado e evidência independente da concessionária após revisão explícita; não promove candidatos automaticamente.
- Pistas públicas complementares ARTESP e AGERGS e termos de investigação por rodovia/UF/ano, sem presumir jurisdição ou cobertura.
- 15 verificações JVM adicionais, total 650 regressões; Android e aquisição de fontes estaduais/operadoras ainda não homologados.

## 0.0.30 — 12/12/2026
- CARTÓGRAFO: sequência cronológica de passagens selecionadas, cruzamento explícito de município/concessionária, sentido declarado, comparação de km somente na mesma rodovia/UF/referência.
- Detecta igualdade de horário, intervalo suspeito, divergência de sentido, ambiguidades e status histórico pendente; não inventa caminho ou distância.
- 14 verificações JVM adicionais (664 regressões acumuladas); integração em fonte Android e recuperação NEXUS; homologação real pendente.

## 0.0.31 — 12/12/2026
- StatementAudit integra PASCAL/ARGOS: débitos, tarifas integrais validadas, diferenças, bloqueios de duplicidade, associação, cobertura e evidência geográfica/tarifária.
- Intake recebe auditoria revisada por revisão NEXUS; somente resultado integralmente validado libera estado de prévia. Correções invalidam resultado.
- UI apresenta auditoria pendente de extrato; ainda não possui provedor nacional de evidências revisadas nem emissão PDF.
- 21 verificações JVM adicionais (685 regressões); Android não homologado.

## 0.0.32 — 12/12/2026
- EDITOR converte auditoria aceita em documento, retém período comum e fontes internas, aplica nome padronizado e aprovação vinculada à revisão.
- Gerador Java de PDF A4 local, Helvetica, azul-marinho, tabela paginada, seções por proveniência; UI apresenta prévia e grava via seletor Android.
- 7 novas verificações JVM (692 regressões); PDFs sintéticos de 1 e 5 páginas renderizados e inspecionados com Poppler. Android e pesquisa real ainda não homologados; compartilhamento na próxima etapa.

## 0.0.33 — 12/12/2026
- Após aprovação, opções WhatsApp, WhatsApp Business, seletor Android e salvar PDF; cada ação revalida a aprovação.
- FileProvider privado, cache restrito, URI content somente leitura temporária, sem envio automático ou permissão geral de armazenamento. Arquivos temporários únicos, limpeza oportunista após sete dias.
- 8 novas verificações JVM (700 regressões) e inspeção estática do manifesto/XML. Dependência AndroidX Core declarada; build, compartilhamento real e homologação Android não executados.

## 0.0.34 — 12/12/2026
- Rascunhos locais por UUID, snapshot versionado com checksum, escrita atômica, restauração de respostas/extratos em texto/seleção/pendências e rascunho ativo.
- ATLAS lista atendimentos, permite alternar/criar e retomar; não restaura aprovações nem validações externas como vigentes.
- PDFs aprovados arquivados em versões imutáveis por atendimento, cópia histórica exportável após confirmação.
- 17 verificações JVM (717 regressões); Android não homologado. Rascunhos contêm texto extraído, não cópia integral dos arquivos originais; texto ainda não confirmado é preservado ao pausar, não a cada tecla em encerramento abrupto.

## 0.0.35 — 12/12/2026
- Memória compartilhada local inicial, baseada na distinção de contexto, sessões e armazenamento da documentação OpenAI.
- Cache público de descoberta ANTT com proveniência, TTL 6h, SHA-256, tamanho e escopo limitados e atualização explícita; não reaproveita tarifas aprovadas nem dados privados.
- 15 novas verificações JVM (732 regressões); Android e aprendizado supervisionado pendentes.

## 0.0.36 — 12/12/2026
- Aprendizado supervisionado inicial: sugestões de aliases públicos de praças, aprovação explícita humana, escopo rodovia/UF/km/concessão e revogação.
- Integração à investigação conserva AMBIGUOUS; catálogo atual e vigência continuam obrigatórios.
- 16 novas verificações JVM (748 regressões), sem fine-tuning/API, Android não homologado.

- **0.0.37** — aprendizado automático restrito a aliases públicos corroborados por identificadores explícitos e catálogo; 15 verificações JVM adicionais.

- 0.0.38: descoberta automática de layout de extrato com cabeçalhos explícitos, TSV/semicolon, 302 verificações sintéticas.

- 0.0.39: memória adaptativa integrada, ranking de fontes, reversão de aliases e ampliação de leitura; 20 novas verificações JVM.

## 0.0.40 — 12/12/2026
- Preencher automaticamente horário estimado de saída sem extrato a partir do acionamento e prévia válidos. Mantém horário aproximado e data de virada de dia.
- Sete verificações específicas e regressão JVM; teste real avançou até a pendência de permanência no destino. Não conclui reconstrução autônoma.

## 0.0.41 — 12/12/2026
- Permanência estimada de 30 min quando horário de retorno desconhecido; ajuste manual.

## 0.0.42 — 12/12/2026
- Associação por alinhamento sequencial de hipóteses de rota com extrato, preservando horários originais, extras, lacunas e empates.
- Integração experimental ao corredor Lavrinhas–Rio; diferencia variantes P04/P05 sem autorizar PDF ou reembolso.
- Onze verificações específicas JVM; build Android e cobertura nacional ao vivo pendentes.

## 0.0.43
- Corrige conflito explícito de município e concessionária na associação sequencial.
- Conhecimento geográfico revisado compartilhado entre identificação por extrato e sequência: Moreira César e Pinda → Pindamonhangaba/SP, com fontes públicas. Relações ambíguas não são aceitas.
- 9 novas verificações JVM; descoberta automática nacional e homologação Android pendentes.

## 0.0.44
- Corrige quatro conflitos reproduzidos: campos repetidos de município, concessionária, sentido e nome explícito da praça.
- Aceita cabeçalho municipal do dicionário ANTT.
- Motor espacial offline para segmentos com rodovia, UF e sentido conhecidos; coordenadas inválidas, pontos ambíguos e inativos não entram nas hipóteses.
- Oito testes adicionais e regressão JVM. Extrato real auditado localmente: 58 registros, 2 candidatos na data/veículo do teste, sem linhas pendentes.
- Download ANTT bloqueado nesta sessão; roteamento nacional, cache geográfico, integração de fontes estaduais, aprendizado automático e Android ainda pendentes.

## 0.0.45
- Cache federal persistente, atualização após 30 dias sob demanda, gravação atômica e fallback explicitamente desatualizado.
- Ponte entre resultado espacial e associação sequencial, exigindo identidades resolvidas; lacunas de coordenadas e ambiguidades bloqueiam hipótese.
- Integração do cache à consulta nacional Android (sem compilação Android neste ambiente).
- Roteamento ao vivo, fontes estaduais e aprendizado geográfico nacional permanecem pendentes.

## 0.0.46
- Contrato de requisição OSRM HTTPS e decodificação polyline6, sem servidor pago ou demo público padrão.
- Reconstrução temporal por segmentos atribuídos e durações, com bloqueio por lacunas, geometria descontínua, identidade não resolvida e virada de data pendente.
- Reforço de nome e município no vínculo espacial; importação alternativa CSV preserva indicador de base sem atualização oficial.
- Sem roteamento remoto ativo, sem geocodificação automática, sem cobertura estadual homologada.

## 0.0.47
- Adaptador de resposta OSRM com limites, HTTPS sem redirecionamento e transporte substituível, validação de geometrias e proximidade dos extremos.
- Estados explícitos de indisponibilidade, erro e ausência de rota; não confundir com ausência de pedágios.
- Fonte estadual adicional: AGETRANSP/RJ como ponto de partida para pesquisa de concessionárias e tarifas.
- 14 novas verificações do adaptador e uma de fonte estadual; não há endpoint de produção, geocodificação ou homologação Android.

## 0.0.48
- Resolução local por endereço exato, município e UF; ambiguidade ou ausência não vira coordenada estimada.
- Leitura de referências rodoviárias nos passos OSRM, sem inferir UF ou sentido quilométrico por rumo.
- Contrato consultivo RouteWorkflow vinculado à revisão NEXUS, sem aprovar geografia/tarifa automaticamente; ainda não ligado à tela ou à persistência.
- Fonte estadual ARTEMIG/MG adicionada como ponto de partida.
- Teste externo com coordenadas públicas aproximadas no Vale do Paraíba: servidor FOSSGIS retornou HTTP 200, uma rota de 68.814,5 m e 4.109,6 s, 70 passos interpretados. Não representa atendimento real.
- Dez verificações novas JVM, mais uma de resposta externa. Sem geocodificação nacional, base estadual completa, servidor de produção ou homologação Android.

## 0.0.49
- Integração de resultado consultivo de percurso à sessão Intake/NEXUS: requisição ligada a atendimento, revisão e geração.
- Rejeita respostas de outra sessão, pesquisa substituída, atendimento alterado ou resultado inconsistente. Permite escolher hipótese sem confirmar evidências, tarifas ou PDF.
- 15 novas verificações JVM e regressão completa. Resultado em memória, sem conexão de produção, tela de pesquisa ou persistência de hipóteses.

## 0.0.50
- Perfis operacionais tipados dos oito especialistas, memória persistente de desempenho por capacidade/estratégia, deduplicação limitada de eventos, suspensão após duas rejeições consecutivas e retomada após reteste validado.
- Comunicação direta tipada entre especialistas no contrato Collaboration, isolamento de contexto, destinatário e invalidação de consultas antigas.
- Diagnóstico Android e registro de pendências na investigação real, sem contabilizá-las como acertos. Android não compilado.
- 22 verificações novas JVM e regressão aprovada. Revisores são papéis contratuais, não agentes IA independentes; novos veredictos de sucesso/rejeição ainda dependem de integração de avaliadores independentes.

## 0.0.51
- Avaliador estrutural independente do resultado de descoberta de fontes (não certifica tarifa ou autenticidade), conferência aritmética de totais em BigInteger e correspondência das linhas do relatório.
- NEXUS ordena cache/atualização com indicadores de SOURCE_DISCOVERY, preserva atualização explícita e fallback conservador quando memória falha.
- Indisponibilidade de fonte prioriza recuperação antes de pergunta de rota; conflito explícito continua exigindo investigação; situação histórica isolada é pendência de pesquisa.
- Liga resultados ao diagnóstico e aprendizado no acionamento real de investigação Android, apenas após conferir revisão/atendimento. Nenhum resultado pendente vale como acerto.
- 14 verificações adicionadas e regressão JVM aprovada; Android, eficiência quantitativa e avaliadores dos demais especialistas permanecem pendentes.

## 0.0.52 — 12/12/2026
- Avaliação de rastreabilidade de documentos, consistência de identificadores geográficos e fidelidade dos dados do relatório; memória recebe apenas vereditos estruturais.
- ATLAS/NEXUS: contadores da sessão atual, sem confundir reabertura de tela com resposta ou repetição com erro.
- Métrica de precisão/recall de campos depende de referência anotada independente. Não certifica OCR, rota histórica ou aparência do PDF.

## 0.0.53 — 13/12/2026
- Modelo corporativo fixo no gerador Java e na prévia: origem e destino antes dos veículos, tabela de extrato sem título redundante, fechamento agrupado e identidade azul-marinho.
- Preserva identificação explícita de horários reconstruídos em relatórios sem extrato ou mistos. Associação geográfica derivada de extrato continua sujeita à auditoria e aprovação.

## 0.0.54 — 13/12/2026
- Homologação visual pelo motorista do modelo corporativo Rev2. Empresa à esquerda, data à direita e linha divisória. Rodapé de fechamento com quantidade de passagens à esquerda e Total à direita.
- Modelo incorporado ao PDF Java e à prévia HTML.

## 0.0.55 — 13/12/2026
- Agendamento informal "Para as 20:00"; extrato vertical com linhas em branco; estadia excluída de pedágios.
- Sugestão temporal baseada em placa, data, agendamento e intervalos, sem confirmação automática.
- Android exige rede validada para nova emissão, mantendo rascunho e documentos. Exportação de PDF já arquivado não é nova emissão.
- Reteste de documento real por extração Poppler: 58 lançamentos nas duas variantes e 10 sugestões (R$ 71,77). OCR nativo, fontes estaduais, associação geográfica e emissão operacional ainda pendentes.
- Entrada Android para compartilhamento de múltiplos anexos: extratos em espera, acionamento textual reconhecido, indicação de placas OCR para conferência; sem homologação Android.

## 0.0.56
- Integração de hipóteses sequenciais com aceitação de auditoria no núcleo, revisão e cobertura explícitas.
- Validação de escopo Free Flow, descoberta estadual preliminar (SP/RJ/MG/RS), leitura de tabela CAT-1.
- Teste de regressão Java passou. Reexecução com texto de extrato real: 58 registros, 10 sugeridos, débito 7177 centavos; com rota e evidências sintéticas de teste, 7350 centavos e PDF produzido. Não equivale à homologação autônoma: fontes externas, roteamento e ligação Android ainda pendentes.

## 0.0.57
- CARTÓGRAFO: corredor espacial consultivo de alternativas, sem inferir sentido, tarifa ou passagem efetiva.
- PESQUISADOR: busca limitada em páginas públicas vinculadas; pesquisa estadual também quando a ANTT falha.
- Sem homologação de rede ou Android.

## 0.0.58
- Adaptador de geocodificação estruturada Nominatim-compatible, sem endpoint padrão.
- Orquestração consultiva de ida e retorno com autorização explícita.
- Sentido candidato por marcos quilométricos, sem inferir pelo rumo geográfico.
- Testes de núcleo com fixtures; serviço externo e Android não homologados.

## 0.0.59
- Infraestrutura piloto OSRM/Nominatim, configuração de containers restrita ao loopback, script de preparação e verificador de serviços.
- Testes do verificador passaram; infraestrutura não iniciada neste ambiente. Sem uso de API paga.

## 0.0.60
- PontoLoop: estratégias únicas, estados explícitos, teto de tentativas e detecção de resultado repetido.
- NEXUS: fallback de aquisição; não apagar ambiguidade. CARTÓGRAFO: fallback opcional de roteador autorizado.
- PESQUISADOR: retry de I/O limitado, sem transformar candidatos em tarifas aprovadas.
- ARGOS: verificação independente de identidades no gate de auditoria.
- Testes sintéticos; não implica melhoria de desempenho real.

## 0.0.61
- ARGOS/NEXUS: pendências tipadas e encaminhamento por especialista com orçamento e detecção de estagnação.
- CARTÓGRAFO: novas hipóteses não podem certificar a si próprias.
- PESQUISADOR: evidências adicionais somente para a praça, data, categoria e escopo solicitados; conflito bloqueia.
- Reauditoria no adaptador de confirmação; testes com dados controlados, sem homologação externa.

## 0.0.62
- Trilha local NEXUS persistida a cada tentativa com retenção limitada, sem dados pessoais.
- Aprendizado atribui resultado à estratégia efetivamente utilizada; conflito/ambiguidade não é descartado pelo fallback.
- Índice regional de endereços exatos importável, consulta local antes do geocodificador externo; sem base real incorporada.
- Replay textual de extrato real, sem tarifas fornecidas: 58 registros, 10 sugeridos, R$ 71,77 debitados.
- Roteador regional experimental em grafo dirigido, sem conversão OSM, integração Android ou prova de cobertura; teste sintético de menor tempo e orçamento.

## 0.0.63 — auditoria adversarial
- Sete falhas reproduzidas antes da correção: agendamento absorvido em endereço, endereço multilinha incompleto, observações/estrutura de destino, origem vazia absorvendo destino, placa com hífen e múltiplas placas.
- Corrigidos limites de blocos, placa formatada/ambígua, tipo de destino isolado, normalização de duplicidade e ESTADIA na leitura tabular.
- 2000 permutações adicionais de chamados e 2000 de extratos abrangentes, além de casos específicos. Replay de ambas as extrações do extrato real: 58 registros e dez sugeridos, R$ 71,77; não valida tarifas.

## 0.0.64 — 13/12/2026
- Integração inicial do botão de roteamento ao adaptador Intake; configuração de provedores HTTPS autorizados, execução fora da UI e alternativas consultivas.
- Parser conservador de endereço; faixa de numeração não tratada como endereço exato.
- Seis verificações específicas JVM aprovadas. Regressões anteriores executadas; verificação Git indisponível nesta cópia ZIP. Android e serviços reais não homologados.

## 0.0.65 — 13/12/2026
- Localizações declaradas em DMS, decimal, links Google Maps/Waze com coordenadas explícitas e Plus Code completo de dez caracteres úteis. Sem GPS.
- Numeração intermediária de faixa (401–497 => 449), consulta de rua como referência quando número indisponível, sem substituir original.
- Roteamento direto e misto por coordenadas, sem geocodificar coordenadas fornecidas; retorno independente. Respostas ambíguas bloqueadas.
- Regressões JVM executadas, teste específico ampliado aprovado. Serviços reais e Android não homologados. Links encurtados, pontos comerciais, códigos curtos, referências rodoviárias e geocodificação aproximada por bairro ainda pendentes.

## 0.0.67 — 14/12/2026
- Probe real do 0.0.66 encontrou formato desconhecido no CSV ANTT. Adicionada representação Datastore do mesmo recurso oficial como fallback (com validação de estrutura e taxa de rejeição); suporte a TSV, data ISO e decodificação alternativa.
- Testes JVM: regressão e fallback simulado aprovados. Nova consulta real e homologação Android ainda pendentes.
