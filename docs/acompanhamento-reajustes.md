# Vigência e acompanhamento de tarifas

Uma tarifa tem data inicial de vigência. A data de consulta registra quando a fonte foi lida e não determina o vencimento. O motor usa a última revisão oficial com início até a data da viagem e respeita um fim explícito quando existir. A tabela anterior permanece disponível para viagens históricas.

## Funcionamento no Android

O aplicativo agenda uma conferência diária com conexão disponível. No menu, **Conferir reajustes** também agenda uma consulta. O Android pode adiar tarefas conforme as condições do aparelho. A conferência procura concessões na lista da ANTT, consulta fontes cadastradas e compara hashes. Alterações e falhas ficam visíveis no resumo.

Para concessões com correspondências revisadas, o leitor procura atos oficiais vinculados à concessão. Ele lê o PDF e, quando necessário, busca o texto na legislação da ANTT. A atualização exige data explícita, tabela de automóvel, correspondência das praças e fonte identificada. A revisão é gravada localmente com data, valor, endereço da fonte e hash. Divergências para a mesma praça e data impedem a gravação.

## Cobertura e limites

A descoberta e o monitoramento abrangem o catálogo disponível. A aplicação automática inicial cobre praças físicas de categoria 1 com correspondências explícitas em RioSP, Rio Minas, Autopista Fluminense, Ecoponte e Via Cristais. A quantidade depende dos registros ativos no catálogo instalado.

Em São Paulo, o aplicativo também pesquisa diariamente as deliberações da ARTESP no Diário Oficial estadual. O leitor cruza concessionária, rodovia, quilômetro e nome da praça física com o catálogo. Usa a coluna de automóveis e a data de vigência expressa. Retificações com referência inequívoca ao ato original prevalecem para as linhas correspondentes, preservando o histórico. A fonte e o hash ficam registrados.

A cobertura estadual automática inicial se limita aos formatos reconhecidos de publicações da ARTESP em SP. Anexos em imagem, novas praças sem correspondência, atos de outros estados, cobranças por trecho e Free Flow permanecem pendentes. Um hash alterado sozinho não comprova preço novo. Atos sem data explícita, tabelas ambíguas, fontes indisponíveis e novas praças permanecem pendentes.

Para ampliar a cobertura, valide o regulador e o formato de cada ato, registre correspondências e acrescente testes com fontes oficiais e casos de conflito. Para fontes federais, as correspondências ficam em TariffRevisionPolicies. Sistemas por trecho exigem regras próprias de entrada, saída e categoria.

## Verificação

Execute `sh core/test.sh`. O fluxo de QA do Android está em `.github/workflows/tariff-watch-qa.yml`. Os testes incluem vigência futura, histórico, conflitos, categoria, leitura do texto oficial e prevenção de vencimento artificial.
