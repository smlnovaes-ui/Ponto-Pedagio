# Catálogo offline — etapa de homologação

A consulta não usa serviço de rede. O APK inclui um inventário de praças federais a partir
do Datastore aberto da ANTT. A base contém 27 registros com tarifa de automóvel comprovada,
incluindo:
- [Moreira César](https://anttlegis.antt.gov.br/action/ActionDatalegis.php?acao=abrirTextoAto&cod_menu=8561&cod_modulo=161&link=S&numeroAto=00001053&orgao=SUROD%2FANTT%2FMT&seqAto=000&tipo=DCS&valorAno=2026) e quatro praças da [SP-070](https://www.ecoviaslestepaulista.com.br/noticias/releases-institucionais/tarifas-de-pedagio-no-corredor-ayrton-senna-carvalho-pinto-serao-reajustadas-a-partir-de-1o-de-julho-259341).
- Oito praças da [Fernão Dias](https://anttlegis.antt.gov.br/action/ActionDatalegis.php?acao=abrirTextoAto&cod_menu=9230&cod_modulo=623&numeroAto=00000127&orgao=DG%2FANTT%2FMT&seqAto=000&tipo=DLB&valorAno=2026), com os dois sentidos de Mairiporã representados nas suas [posições separadas](https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/motiva-minas-sp/localizacao-das-pracas-de-pedagio).
- Cinco pórticos da [Nova 381](https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/nova-381/tarifas-de-pedagio/tarifas-de-pedagio), com [vigência em 06/08/2026](https://www.gov.br/antt/pt-br/assuntos/ultimas-noticias-antt/antt-conclui-primeira-revisao-tarifaria-da-nova-381-com-aplicacao-de-mecanismos-de-controle-previstos-em-contrato/).
- Oito pontos da [EPR Sul de Minas](https://eprsuldeminas.com.br/tarifa-de-pedagio/duf/), com [localizações oficiais](https://eprsuldeminas.com.br/pedagio-eletronico/) e [vigência em 16/11/2026](https://eprsuldeminas.com.br/tarifa-de-pedagio-no-sul-de-minas-sera-reajustada-a-partir-de-16-de-novembro/). Só a tarifa integral de automóvel está confirmada nessa concessão; descontos e outras categorias não foram inferidos.
As linhas sem categoria, fonte oficial e vigência válidas são exibidas como não verificadas.
Datas posteriores à coleta da fonte também não são tratadas como verificadas. O inventário
não implica tarifa confirmada nem cobertura completa dos estados. Exibir uma praça
no inventário não prova que ela está cobrando em uma data histórica.

A geração da base é reproduzível com JDK 17+:
1. Obter o JSON da fonte `NationalPlazaCatalog.DATASTORE_API_URL` e verificar que o total
   informado bate com os registros retornados.
2. Compilar `core/src` e `scripts/BuildCatalogSeed.java` juntos.
3. Executar `BuildCatalogSeed ANTT.json docs/catalogo-tarifas-auditadas.tsv INSTANTE_UTC app/src/main/assets/national-toll-catalog-v1.snapshot`.

A versão empacotada mantém sua evidência separada dos downloads auxiliares, que não
determinam tarifas verificadas. O botão e o agendamento mensal usam o mesmo repositório
e não substituem o último download quando a página se repete, o download falha ou a
validação estrutural rejeita o resultado. As tarifas oficiais auditadas desta etapa só
mudam em novo pacote; atualizar essas tarifas pelo botão depende de ingerir publicações
oficiais, com normalização por concessionária, categoria, sentido e vigência.
Não há alegação de cobertura estadual nacional nesta etapa.

A CI usa o pacote isolado `br.com.pontopedagio.app.catalogoqa` exclusivamente no
emulador, sem validar ou modificar assinatura de distribuição nem instalação física.

Depois do dia da coleta (horário de São Paulo), a consulta não confirma a tarifa para a nova data. Ela pode mostrar o último valor oficial como referência, com a data da coleta. Isso não valida o valor para reembolso nem libera a emissão de PDF.
