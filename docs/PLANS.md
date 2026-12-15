# Planos de execução
Usar para tarefas complexas; não substituir ROADMAP. Objetivo, contexto, limites, passos, critérios verificáveis, resultados e pendências. Para continuação em nova sessão, conferir estado real no Git e arquivos, não presumir que a conversa anterior foi preservada.

## Plano ativo — EXTRATOR (próximo marco)
Objetivo: interpretar acionamento e texto de extrato sem cadastro manual de passagens, com mínimo de perguntas.
Contexto: Beta 03, REVISAO_OPENAI.md, AppointmentHints, Intake, NEXUS, Association, ReportDocument.
Limites: sem API paga, sem transmissão externa, sem GPS, sem integração Ponto Drive; sem declarar tarifa oficialmente confirmada pelo parsing.
1. Definir contrato tipado com valor candidato, proveniência, posição, ausência e conflito. Isolar entrada original de saída normalizada.
2. Montar fixtures sintéticas/desidentificadas: acionamentos em formatos distintos, endereços multiline, placas parciais, datas conflitantes, extratos abrangentes, multilinhas, estornos e textos maliciosos.
3. Implementar parser local de acionamento e extrato textual; preservar transações excluíveis para revisão, sem inclusão automática.
4. Conectar sugestões à UI e às perguntas NEXUS; testar não repetição e correção. Separar sugestões de confirmações.
5. Medir exatidão por campo e registros, executar regressões, registrar limitações, revisar com motorista.
6. Leitura PDF/OCR em incremento independente; confirmar dependência, licença e custo; testar formato real antes de fechar marco.
Done: fixtures esperadas, nenhum valor inventado ou transação atribuída automaticamente, regressões aprovadas, descrição explícita do que não foi testado. Não declarar APK ou leitura PDF funcionando sem executar ambiente Android.
Estado: passos 1–3 realizados para formatos textuais iniciais; passo 4 parcial (sugestões na fonte Android); passo 5 regressões JVM e uma amostra real, sem corpus amplo nem homologação Android; passo 6 pendente. Ver VALIDACAO_0.0.11.md.
Adendo 0.0.12: independência da ordem dos blocos rotulados testada com 10.000 embaralhamentos (seed fixa). Campos sem rótulo não têm garantia de reconhecimento; empresa no cabeçalho é sugestão.
Adendo 0.0.13: Intake ativa revisão e perguntas de essenciais; 16 combinações de ausência testadas. Complementares não bloqueiam. Data do extrato é sugestão. Pesquisa externa, merge de mensagens, detalhe de categoria/eixos e integração final com relatório permanecem pendentes.

Adendo 0.0.15: seleção vinculada ao Intake, fonte da interface e leitor local implementados; PDFBox Android 2.0.27.0 e ML Kit bundled 16.0.1 (documentação https://github.com/tomroush/pdfbox-android e https://developers.google.com/ml-kit/vision/text-recognition/v2/android). Sem API ou envio de arquivos. 19 testes adicionais, SDK indisponível; dependências não resolvidas nem auditadas em build, corpus OCR e persistência multiatendimento pendentes.

Adendo 0.0.16: reserva persistente local em arquivo privado com escrita atômica e rechecagem antes de confirmação. Sem liberar reservas antigas automaticamente; revisão/liberação explícita e conciliação de fingerprints variados ainda pendentes. Auditoria pessoal solicitada ao motorista; nenhuma alegação de homologação Android ou de proteção universal contra duplicidades.

Adendo 0.0.17: usuário autorizou Wi-Fi/dados móveis para pesquisa pública, sem custo de API e sem transmissão de documentos. Fontes: https://developer.android.com/develop/connectivity/network-ops/connecting ; ANTT RioSP https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ccr-rio-sp/tarifas-de-pedagio ; ANTT Ecovias Rio Minas https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ecoriominas/revisoes-e-reajustes/tarifas-de-pedagios ; URLs concessionárias em OfficialSources. Aquisição de HTML não equivale a validação, consulta no Android não executada. 26 verificações JVM adicionais.

Adendo 0.0.18: NationalSimulationTest cobre as cinco regiões com fixtures artificiais e verifica bloqueio de emissão antes da pesquisa. Não representa consulta real de praças, tarifas ou homologação Android. Estorno negativo é excluído; conciliação com a cobrança original permanece pendente.

Adendo 0.0.19: contratos de geografia e evidência tipados; fontes reais registradas em DutraPilot. ANTT P04/P05 são entidades distintas; P05 é cabine de bloqueio conforme https://portal.antt.gov.br/documents/498202/0/Voto%2BDGS%2B019-2023.pdf/5d9039d6-bdf5-877c-cea6-3bb4f34e8aa3 . Não inventar distâncias/tempos, não chamar catálogo piloto de roteador. 21 verificações JVM; integração Android somente fonte, não homologada.

Adendo 0.0.20: incremento deliberadamente pequeno. Estruturas de tabela observadas nas duas páginas oficiais ANTT do piloto; fixtures sintéticas e verificações de rejeição. Nenhuma tarifa promovida pelo parser; data de obtenção não é data de vigência, e hash não comprova autenticidade. Android e HTML bruto vivo não homologados.

Adendo 0.0.21: ampliar sem presumir cobertura universal. Base ANTT de praças e dicionário oficial validam esquema, não bytes vivos; recurso web retornou bloqueio. Parser rejeita linhas malformadas e conserva situação desconhecida/inativa. Consulta por código, UF e trecho; fonte fixa pública, sem envio de dados pessoais. Resultado vazio não equivale a rodovia sem pedágio.

Adendo 0.0.22: extrato primeiro. Cruzamento conservador de nome, rodovia, UF e km; ausência de resultado não garante inexistência. Dados locais, somente download público. Sem confirmação tarifária automática ou inferência de vigência a partir do status atual. Android não homologado.

Adendo 0.0.23: diretório oficial https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes ; links por âncora, candidatos externos não acessados automaticamente, falha explícita se estrutura incompatível. Sem pesquisa de motores externos, sem custo ou envio de dados pessoais. Fixtures não equivalem a HTML vivo homologado.

Adendo 0.0.24: integração por provedor injetável; limite de oito páginas por rodada, sem consulta por lançamento repetido, ambiguidades preservadas. A interface aciona investigação em um toque; não confundir descoberta com validação. Homologação externa pendente.

Adendo 0.0.25: reutilizar parser conservador sem inferir IDs por slug. Candidatos com proveniência, sem autorização de tarifa. Limite oito páginas tarifárias, sem acessar site externo automaticamente. Fixtures sintéticas, consulta viva e Android não homologados.

Adendo 0.0.26: datas reais de transação guiam pesquisa; ano corrente da viagem e anterior são ponto inicial, jamais cobertura garantida. Sem aprovação por data de publicação. Atos PDF encontrados não são ainda interpretados. Teste sintético de reajuste entre dois dias. Android não homologado.

Adendo 0.0.27: objetivo: interpretar atos descobertos por data de passagem, conservando origem e hash de bytes, sem extrapolar vigência. Implementado leitor de datas explícitas à meia-noite e formato tabular estrito delimitado; datas relativas, retificações, duplicidades e conflitos bloqueiam promoção. Referências consultadas: Regulamento ANTT 6.032/2023 art. 55 (https://anttlegis.antt.gov.br/action/ActionDatalegis.php?acao=detalharAto&cod_menu=5408&cod_modulo=161&numeroAto=00006032&orgao=DG%2FANTT%2FMT&pesquisa=true&seqAto=000&tipo=RES&valorAno=2023), anúncio BR-101/RJ (https://www.gov.br/antt/pt-br/assuntos/ultimas-noticias-antt/antt-aprova-revisao-e-reajuste-das-tarifas-de-pedagio-da-br-101-rj/). O anúncio diferencia ato de 24/08/2026 e cobrança de 09/09/2026. Fixtures sintéticas, não bytes oficiais. Resultado permanece candidato e não alimenta total definitivo. Limites: PDF escaneado não interpretado neste fluxo, layouts de anexos não homologados, ausência de SDK, pesquisa federal incompleta e sem fonte estadual/operadora automatizada.

Adendo 0.0.28: recuperação da pesquisa antes de emitir PDF. Distinguir falha de acesso, dúvida geográfica, ausência de documentação e tarifa não validada. Não repetir a pergunta de trajeto após resposta ou desconhecimento; aceitar extrato posteriormente, preservar texto original, reavaliar associação e jamais substituir tarifa oficial por débito. Códigos rodoviários lembrados apenas restringem candidatos existentes. Roteador não implementado; não oferecer hipóteses inventadas. Estado de recuperação mantido durante recriação da Activity, não armazenamento durável de rascunho. Testes JVM e fonte Android, sem build.

Adendo 0.0.29: objetivos de conclusão do PESQUISADOR: descobrir qualquer concessão sem cadastro fixo, obter atos e tarifas, delimitar vigência comprovada, cruzar autoridades, recuperar falhas e validar cada passagem. Implementado nesta rodada: variantes observadas em fontes oficiais ANTT (Decisão SUROD 1846/2026 e tarifas PR Vias), matriz textual e data numérica, contrato explícito ReviewedTariff (evidência revisada independente, intervalo sem extrapolação), pistas estaduais ARTESP (https://www.artesp.sp.gov.br/artesp/setor-regulado/rodovia/pedagios) e AGERGS (https://agergs.rs.gov.br/). São pontos de partida, não descoberta automática universal. Testes com fixtures sintéticas baseadas em formatos observados via busca web; sem bytes de PDF oficial processados ao vivo. Revisão de evidência no núcleo ainda não ligada à UI de aprovação; fontes estaduais/operadoras e Android pendentes. Nenhuma API paga ou envio de dados pessoais.

Adendo 0.0.30: prioridade 2 autorizada, CARTÓGRAFO com extrato. StatementJourney ordena por data/hora real, associa por ID, conserva ambiguidades, calcula apenas diferença de marcos quando rodovia/UF/ano de referência coincidem. Intervalo incompatível com referência heurística de 130 km/h gera alerta, não prova velocidade, trajeto ou infração. Sentido explícito é candidato; divergência com catálogo deixa pendência. Município e concessionária rotulados restringem candidatos. UI encaminha pendência ao protocolo de recuperação. 14 verificações JVM sintéticas, sem roteador nacional, fonte viva ou Android homologado.

Adendo 0.0.31: integrar PASCAL e ARGOS ao fluxo de extrato. Somar centavos inteiros e diferenças com overflow detectado, impedir total definitivo quando houver duplicidade, associação incompatível, cobertura não revisada, geografia desconhecida ou tarifa divergente/pendente. Resultado íntegro vinculado à revisão NEXUS, invalidado por mudança no atendimento. UI mostra débitos e pendências, não promove candidatos. Testes sintéticos de integração positiva e negativa, sem homologação Android ou prova de pesquisa nacional automática. EDITOR ainda precisa consumir resultado aceito e vincular aprovação à emissão.

Adendo 0.0.32: objetivo EDITOR e geração de PDF. Dados derivados exclusivamente de auditoria aceita na revisão atual, aprovação explícita e bloqueio após correção. PDF A4 local em Java, sem API e sem dependência adicional, fontes padrão WinAnsi (caracteres não suportados bloqueiam emissão), quebra de linhas e páginas com cabeçalho repetido, totais em centavos. UI WebView local sem rede/JS e gravação por seletor de documento. Prévia HTML e PDF compartilham dados, não são renderização visual idêntica. Testes JVM e Poppler de amostras sintéticas 1 e 5 páginas; Android não compilado, fontes reais automáticas e compartilhamento pendentes.

Adendo 0.0.33: compartilhar exclusivamente PDF aprovado na revisão vigente, gerar arquivo no cache privado com nome padronizado e diretório único; FileProvider não exportado concede leitura temporária por Intent, MIME application/pdf, EXTRA_STREAM e ClipData. WhatsApp normal (com.whatsapp), Business (com.whatsapp.w4b) e seletor alternativo. Destinatário e confirmação de envio exclusivamente no app receptor. Sem automação de mensagens, API paga ou acesso geral a arquivos. Referências: https://developer.android.com/training/secure-file-sharing/share-file e https://developer.android.com/reference/android/content/Intent. 8 testes JVM de entrada e aprovação existente; manifesto/XML conferidos. Sem SDK/Gradle, build e funcionamento WhatsApp não homologados; cache não é persistência de atendimentos.

Adendo 0.0.34: salvar rascunhos e histórico local sem nuvem. DraftStore usa UUID, checksum SHA-256 e escrita atômica, documentos textuais preservados e versões PDF sem sobrescrita. UI salva após respostas/seleção e ao pausar, retoma ativo e permite alternar atendimentos. Nova aprovação obrigatória após reinício; cópia histórica identificada no seletor. Não retomar thread de rede antiga, retomar pesquisa a partir da pendência. Reservas de associações anteriores não liberadas automaticamente. Sem criptografia adicional além do sandbox Android; sem transação única entre ledger e rascunho, sem guarda integral do PDF original importado, sem homologação física. 17 testes JVM.

Adendo 0.0.35: seguir decisão em MEMORIA_COMPARTILHADA.md, inspirada na documentação oficial OpenAI Context management, Sessions e Prompt caching. Manter execução local Java sem API; reutilizar descoberta pública com TTL e limite, preservar pesquisa tarifária vigente e evitar cruzamento de dados privados. 15 verificações JVM; integração em fonte Android, não executada em dispositivo; eficiência de rede real não medida.

Adendo 0.0.36: conforme APRENDIZADO_SUPERVISIONADO.md, adaptar padrões OpenAI de aprovação humana e avaliação iterativa ao núcleo Java. Aprovação explícita, catálogo público recente, alias restrito a trecho do nome oficial, nenhuma promoção automática; revogação e conflito bloqueado. 16 verificações JVM, sem API, sem treino de modelo ou homologação Android. Próximas unidades de aprendizado dependem de avaliação representativa.

## 0.0.37
Objetivo: aprender aliases públicos automaticamente, com guardrails e sem aprovar tarifas. Implementado, verificação JVM; pendente corpus real, Android e expansão. Ver APRENDIZADO_AUTOMATICO.md.

## 0.0.38
Descobrir esquema a partir dos cabeçalhos explícitos; preservar texto, data de transação/cobrança, valores em centavos e linha original. Não inferir esquema sem cabeçalho. Pendente memória persistente de formatos, CSV com aspas e OCR variável, corpus real, Android.

## 0.0.39 — sete prioridades
Objetivo: base gratuita e integrada sem LLM/servidor externo. Memória local com contadores tipados e pontuação de URLs públicas restritas. Registro de resultados de extração, geografia e auditoria; priorização real de consulta por histórico de descoberta, sem alterar limites ou aprovação. Aliases automáticos incompatíveis são removidos com catálogo fresco sem linhas rejeitadas. Leitura com aspas e rótulos destacados. Falha de memória não bloqueia fluxo. Não armazenar texto pessoal na memória adaptativa. Não confundir métricas estruturais com correção factual; não há aprendizagem irrestrita de formatos, previsão de rota ou avaliação independente real.
Testes: 17 de memória adaptativa, 3 adicionais de invalidação de aliases, regressão. Android/SDK indisponíveis.

## 0.0.40 — saída estimada sem extrato
Objetivo: quando o chamado fornece acionamento e previsão em minutos, preencher automaticamente saída estimada = acionamento + previsão. Usar data confirmada, preservar virada de dia na estimativa tipada, prefixo ~ na hora, nunca assumir horário comprovado. Reconhecer Aceite rotulado e cabeçalho PIER datado; não usar agendamento genérico como acionamento. Sem dados válidos, manter pergunta. Regressões JVM e caso Allianz 07/09: saída 14:54, pergunta Q25 suprimida; bloqueio posterior por permanência desconhecida. Sem Android homologado nem reconstrução autônoma concluída.

## 0.0.41 — permanência estimada
Regra autorizada: 30 minutos automáticos quando retorno dirigindo e horário de retorno desconhecido. Valor marcado ~30, alterável, sem se tornar horário comprovado. Não preencher em retorno sem condução ou quando horário real fornecido. Teste real sem extrato e regressões JVM; Android não homologado.
Resultado real: Q33 suprimida, núcleo chegou a PROCESS "Associar registros e reconciliar evidências"; sem passagens selecionadas e auditoria pendente. Não há cálculo autônomo nem PDF nesta execução.

## Marco 0.0.46 — pré-Android
Objetivo: fortalecer o contrato de roteamento aberto, obtenção de base oficial e segurança de hipóteses sem extrato. Executar somente operações locais ou consultas públicas permitidas; sem GPS, API paga, envio de documentos ou servidor público sem política de uso. Critérios: dados inválidos bloqueiam, geometria não comprova praça, base anterior preservada, testes JVM e distinção explícita das pendências Android/externas.

Resultado: 17 novas verificações (2 importação de contingência, 7 reconstrução, 8 OSRM) e regressão JVM aprovada. Revisão estática de Manifest e FileProvider: somente INTERNET, backup desativado, tráfego claro desativado, compartilhamento de cache restrito a PDF aprovado por ação do motorista. Sem teste Android, sem servidor OSRM autorizado e sem download oficial de base nesta sessão. Não confundir contrato de roteamento com provedor funcional; nenhum endereço de atendimento transmitido. Importação de contingência ainda sem tela Android. Fonte de referência: https://github.com/Project-OSRM/osrm-backend/blob/master/docs/http.md.

## Marco 0.0.47
Adaptador OSRM com transporte injetável e HTTPS limitado, parsing JSON estrito, resposta sem rota/indisponível/inválida e verificação de proximidade dos pontos terminais. Nenhum endpoint padrão; não enviar endereço nem extrato. Adicionado ponto de pesquisa AGETRANSP validado documentalmente, não tarifas automáticas. Testes sintéticos de transporte, não homologação externa.

## Marco 0.0.48
Políticas verificadas: https://routing.openstreetmap.de/about.html e https://operations.osmfoundation.org/policies/nominatim/. O serviço público de geocodificação não foi integrado: veda envio de dados pessoais, exige controle agregado, atribuição e cache. Roteamento público FOSSGIS consultado pontualmente, sem dados privados, com User-Agent identificável; não selecionado como endpoint padrão. Resolução local depende de índice autorizado. Teste real da resposta de roteamento aprovado, sem prova de viagem real. Fonte MG: https://artemig.mg.gov.br/noticias/governo-de-minas-cumpre-determinacao-do-tce-mg-sobre-reajuste-das-tarifas-de-pedagio-do-lote-2/. Continuação: fonte independente de UF, quilometragem e sentido, geocodificação privada, integração real ao Intake e fluxo de PDF.

## Marco 0.0.49
Integração do resultado de RouteWorkflow à sessão real Intake/NEXUS, não apenas função independente. Tokens vinculados à instância, revisão e geração de pesquisa; seleção consultiva sem alterar aprovação. 15 verificações específicas e regressão JVM final aprovadas. Primeira execução de teste falhou por sequência de preenchimento inválida no próprio teste; corrigida para fluxo real de confirmação do acionamento e repetida. Não há conexão de produção nem interface/persistência de hipóteses.

## Marco 0.0.50
Implementar capacidades operacionais dos oito especialistas e comunicação direta com contexto, destinatário e limite. Memória somente de enums, contadores e UUIDs aleatórios de eventos, sem documentos ou dados pessoais. Pendência não altera ranking; duas falhas consecutivas suspendem estratégia; reteste validado a reabilita. Janela de deduplicação de 2.000 eventos. Revisores são contratos de módulos, não autenticação independente. Diagnóstico e registro de pendência na investigação Android, sem compilação. 22 verificações e regressão JVM aprovadas. Ranking ainda consultivo e não ligado a todas as decisões.

## Marco 0.0.51
Avaliar estrutura das fontes e cálculos por implementação separada; distinguir disponibilidade, pendência e erro. NEXUS escolhe cache versus atualização explícita, sem omitir verificações necessárias nem declarar fonte autenticada. Integração na investigação Android usa revisão corrente. 13 testes específicos e uma verificação de auditoria adicional, regressão JVM final aprovada. Sem Android/fluxo externo neste marco; redução de perguntas é regra implementada, não métrica comprovada.

### 0.0.57
Objetivo: descobrir candidatos espaciais sem depender do nome da praça no extrato e navegar fontes oficiais em profundidade limitada. Sem API paga. Critério: testes de proximidade, isolamento de URLs externas e ausência de dupla consulta; não aprovar tarifa ou percurso por proximidade. Pendências: roteador/geocodificador autorizado, consulta externa real, Android, fontes estaduais completas.

### 0.0.58
Continuar prioridades em ordem. Adaptador de geocodificação estruturada e roteamento ida/retorno somente com URLs autorizadas; direção candidata baseada em marcos quilométricos com origem atribuída. Critérios: não usar centro da cidade nem inferir sentido pelo rumo; rejeitar ambiguidade. Bloqueio: falta de servidores de produção e acesso direto às fontes; homologação 8 não executada.

### 0.0.59
Infraestrutura piloto gratuita auto-hospedada OSRM/Nominatim com dados OSM públicos; provisionamento regional e verificação local. Sem endpoint público padrão. Testar verificador e sintaxe. Docker ausente; instalar em host autorizado antes de homologar. TLS e autenticação Android pendentes, sem portas públicas.

### 0.0.60 — Ponto Loop Engine experimental
Objetivo: recuperação limitada sem autoaprovação. NEXUS tenta aquisição alternativa se fonte indisponível; CARTÓGRAFO usa roteador alternativo autorizado apenas em falha de transporte; PESQUISADOR tenta novamente transporte com teto global de oito chamadas tarifárias; ARGOS confere identidade integral dos registros além da matemática antes de aceitar auditoria. Não executar loop de autocorreção do próprio ARGOS: correções devem vir de especialistas ou novas evidências e retornar ao gate. Estados e trilha de tentativa em memória, ainda sem persistência/agendamento. Testar estados, contagem de consultas, fonte recuperada, rejeição de auditoria com registros ausentes. Android, desempenho real, fontes externas e homologação integral pendentes.

### 0.0.61 — comunicação corretiva
ARGOS emite tarefas tipadas (associação, cobertura, geografia, tarifa e conflito); NEXUS encaminha apenas pendências pertinentes ao provedor; nova auditoria sobre extrato imutável e evidências acumuladas. Até seis solicitações no núcleo, três no adaptador de confirmação. Conflito e cobertura não podem ser resolvidos por autoaprovação. Hipótese geográfica nova requer confirmação do motorista. Testes com provedores controlados; fonte real e fluxo da interface Android ainda não homologados.

### 0.0.62 — execução delegada
Objetivo: avançar sem aprovações intermediárias até bloqueio real. Trilha privada de tentativas NEXUS, correção da atribuição de resultado ao fallback, proteção contra substituição de ambiguidades, índice geográfico local regional importável. Não restaura evidência validada de trilha, nem retoma automaticamente operação interrompida; reconsulta necessária. Testes sintéticos e replay textual do extrato real: 58 registros, 10 sugeridos, 7177 centavos. Sem Docker/ADB/Gradle neste ambiente e sem base nacional geocodificada pronta.

### 0.0.63
Teste adversarial de chamadas e extratos. Critério: preservar campos e transações, rejeitar ambiguidade e duplicidade. Reproduzidas sete falhas antes da correção. Testar permutações e dois layouts reais. Limites: sem fonte tarifária real ou homologação Android.

## 0.0.64 — retomada de roteamento sem extrato
Objetivo: conectar a pesquisa de rota à interface após resposta desconhecida, preservando revisão e gate de auditoria. Implementado adaptador de endereço conservador, configuração HTTPS explícita e pesquisa em thread. Caso Panda identifica faixa 497-401 como endereço não exato; ainda exige resolução geográfica adequada. Critério pendente: serviço real autorizado, tratamento de faixas e bairros com alternativas verificáveis, armazenamento das hipóteses de retorno, cruzamento tarifário e homologação Android. Nenhuma API paga.

## 0.0.65 — localização flexível
Preservar entrada original; interpretar coordenadas explicitamente informadas (sem GPS), faixa numérica como referência e rua sem número. Não declarar posição aproximada como confirmação do local, nem usar rota candidata como transação. Testes com coordenadas informadas e transporte simulado; pendente homologação real e os formatos listados no ROADMAP.

## Plano ativo 0.0.66 — seis prioridades pós-QA
- Roteamento: URLs HTTPS autorizadas configuráveis pelo mantenedor no build, sem demos públicos e sem credenciais; se ausentes, motorista recebe pendência clara. Infra local está documentada; ainda não provisionada neste ambiente.
- Integração: pesquisa de corredor chama pesquisa histórica nas datas disponíveis e investigação estadual limitada. A pesquisa continua candidata, não certifica tarifas.
- Associação: eliminar posições geográficas incompatíveis com sequência global, sem converter candidatos em comprovantes.
- Auditoria e PDF: fixture sintética abrangente com outro veículo, estacionamento, dias fora da janela, meia-noite e Free Flow proporcional; valor integral separado do débito. Não habilitar emissão Android sem dados validados.
- Regressão: descobrir todos os testes JVM com método main; CI compila a versão e dispara QA da mesma execução, emulador com dois cenários. Probe de rede separado, sem dados de motoristas.
- Aceite final: servidor real autorizado, pesquisa e vigência comprovadas, PDF pelo APK e compartilhamento Android; continuam pendentes até evidência.
- Evidência 0.0.66: build GitHub 49282767206 aprovado; probe ANTT falhou em formato desconhecido. 0.0.67 tenta o Datastore oficial do mesmo recurso, valida antes de cachear e registra falhas de ambas as representações. Testes JVM aprovados; novo probe é necessário.

### Piloto de integração 0.0.68
- Caso delimitado: praça Niterói-1, BR-101/RJ km 322,230, sentido decrescente; categoria passeio e data de transação 03/12/2026. Duas publicações oficiais concordam em R$ 6,90; vigência anunciada 02/12/2026. A janela de validação de um dia é conservadora e não significa expiração contratual. O índice ANTT indica a decisão, sem leitura integral do ato neste piloto.
- Emissão só após seleção compatível, consulta das fontes, confirmação de cobertura pelo motorista, auditoria e aprovação da prévia. Não é generalização nacional nem passagem real comprovada por fixture.
- Testes vivos e sintéticos separados. CI privada descartável de mapas; endpoint Android permanente continua bloqueado até configuração segura.

### Estudo de mapas locais — piloto isolado (14/12/2026)
Ver ESTUDO_MAPAS_LOCAIS.md. Preservar APK 0.0.68 e backend opcional, testar Valhalla 0.6.4 + Andorinha 3.9.1, dados CNEFE e regras de precisão, sem API paga. CI separada em três trilhas: desktop, geocodificação, Android nativo. Não declarar rota ou cobertura validada só com fixtures. Conversão SQLite regional, ligação ao NEXUS e integração com prova tarifária ficam condicionadas ao resultado.

## Ponte Rio–Niterói — QA ponta a ponta
Objetivo: provar rota Valhalla/Andorinha, cruzamento oficial e sentido, consulta HTTPS Android, auditoria NEXUS e PDF com fonte. Branch experimental qa/ponte-pdf, ID Android separado, versão estável 0.0.68 intacta. Motor, tela e PDF reutilizam fontes reais do app; teste instrumentado aciona núcleo e não os toques da UI. Entrada sintética autorizada, não é viagem comprovada nem reembolso. Janela revisada 03/12/2026, automóvel 2 eixos, R$ 6,90. Coordenadas públicas de QA já usadas no piloto e referência/cartografia oficial ANTT. Critérios: rota ida cruza referência e praça em ordem; volta não cobra; falta rota, fonte, confirmação ou rede bloqueia; arquivo PDF baixável e conferido pelo Poppler. Sem GeocodeBR e sem consulta paga. Pendentes: CI real, validação visual, S26 e integração operacional.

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
