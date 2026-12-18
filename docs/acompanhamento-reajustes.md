# Vigência e acompanhamento de tarifas

Uma tarifa tem data inicial de vigência. A data de consulta registra quando a fonte foi lida e não determina o vencimento. O motor usa a última revisão oficial com início até a data da viagem e respeita um fim explícito quando existir. A tabela anterior permanece disponível para viagens históricas.

## Funcionamento no Android

O aplicativo agenda uma conferência no primeiro dia de cada mês às 03h, no horário de Brasília, com conexão disponível. No menu, **Conferir reajustes** e depois **Conferir agora** solicita a mesma conferência a qualquer momento. O Android pode adiar tarefas conforme as condições do aparelho. Solicitações simultâneas compartilham uma conferência em andamento. O botão **Atualizar status** mostra o progresso e as pendências registradas. Tarefas diárias de versões anteriores são canceladas ao inicializar o agendamento. A conferência procura concessões na lista da ANTT, consulta fontes cadastradas e compara hashes. Alterações e falhas ficam visíveis no resumo.

Para concessões com correspondências revisadas, o leitor procura atos oficiais vinculados à concessão. Ele lê o PDF e, quando necessário, busca o texto na legislação da ANTT. A atualização exige data explícita, tabela de automóvel, correspondência das praças e fonte identificada. A revisão é gravada localmente com data, valor, endereço da fonte e hash. Divergências para a mesma praça e data impedem a gravação.

## Cobertura e limites

A descoberta e o monitoramento abrangem o catálogo disponível. A aplicação automática inicial cobre praças físicas de categoria 1 com correspondências explícitas em RioSP, Rio Minas, Autopista Fluminense, Ecoponte e Via Cristais. A quantidade depende dos registros ativos no catálogo instalado.

Em São Paulo, o aplicativo também pesquisa em cada conferência mensal ou manual as deliberações da ARTESP no Diário Oficial estadual. O leitor cruza concessionária, rodovia, quilômetro e nome da praça física com o catálogo. Reconhece anexos de cinco e seis colunas, incluindo o formato de 2026. Usa a coluna de automóveis e a data de vigência expressa. Retificações com referência inequívoca ao ato original prevalecem para as linhas correspondentes, preservando o histórico. A fonte e o hash ficam registrados.

A cobertura estadual automática depende dos formatos reconhecidos de cada fonte. O menu Conferir reajustes mostra contagens por estado e suspensões registradas. Anexos em imagem, novas praças sem correspondência, atos de outros estados, cobranças por trecho e Free Flow permanecem pendentes. Um hash alterado sozinho não comprova preço novo. Atos sem data explícita, tabelas ambíguas, fontes indisponíveis e novas praças permanecem pendentes.

Para ampliar a cobertura, valide o regulador e o formato de cada ato, registre correspondências e acrescente testes com fontes oficiais e casos de conflito. Para fontes federais, as correspondências ficam em TariffRevisionPolicies. Sistemas por trecho exigem regras próprias de entrada, saída e categoria.

## Verificação

Execute `sh core/test.sh`. O fluxo de QA do Android está em `.github/workflows/tariff-watch-qa.yml`. Os testes incluem vigência futura, histórico, conflitos, categoria, leitura do texto oficial e prevenção de vencimento artificial.

## Outros estados

O monitor estadual executa consultas independentes para RJ, MG e PR em cada conferência mensal ou manual. Registra a consulta, alterações de índice, fontes examinadas, falhas e pendências. O Android pode adiar a execução.

| Estado | Fonte | Aplicação automática |
| --- | --- | --- |
| RJ | AGETRANSP, índices de deliberações e páginas das operadoras | Tabela homologada da Rota 116, quando houver praça física correspondente no catálogo. A Via Lagos possui uma referência inicial revisada na tabela da AGETRANSP e lê os valores de dias úteis e de fins de semana e feriados na tabela da agência. A data de passagem seleciona o valor. Feriados municipais sem regra de aplicação comprovada permanecem pendentes. |
| MG | ARTEMIG, pesquisa e páginas de deliberações | Atos com categoria 1, preço e data explícitos para Rodovias do Sul de Minas, vinculados a praças físicas EPR Sul de Minas. Outros formatos ficam pendentes. |
| PR | AGEPAR e DER/PR | Monitoramento de índices e documentos. Aplicação de novos preços ainda exige leitor validado. Concessões federais delegadas à ANTT seguem o fluxo federal. |

Em SP, MG e RJ, avisos oficiais com identificação inequívoca do ato e da concessionária podem suspender a tarifa no motor. Um restabelecimento explícito com data encerra o intervalo de suspensão. A suspensão conhecida da Deliberação ARTEMIG 41/2026 mantém a EPR Sul de Minas pendente até haver evidência de restabelecimento. Os formatos de aviso reconhecidos são limitados, exigindo revisão quando não forem reconhecidos.

O leitor preserva vigências finais expressas, rejeita conflitos de preço para a mesma praça e data e mantém as fontes e os hashes. A leitura não cria praças nem valida posições ausentes. Uma página alterada gera pendência para conferência. Free Flow e tarifas por trecho continuam dependentes de regras próprias.

Fontes de referência

- https://www.agetransp.rj.gov.br/operadoras/rota116
- https://www.agetransp.rj.gov.br/operadoras/vialagos
- https://artemig.mg.gov.br/artemig/consultas-e-audiencias-publicas/
- https://www.agepar.pr.gov.br/Pagina/Rodovias
- https://www.der.pr.gov.br/Pagina/Concessoes-Rodoviarias

O portal da ARTEMIG pode estar indisponível. A falha aparece como pendência e será tentada novamente no ciclo seguinte.
