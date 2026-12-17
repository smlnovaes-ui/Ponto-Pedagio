# Catálogo offline — etapa de homologação

A consulta não usa serviço de rede. O APK inclui um inventário de praças federais a partir
do Datastore aberto da ANTT e tarifas verificadas de um recorte: P6 Moreira César (decisão
SUROD 1.053/2026) e quatro praças estaduais da SP-070 (Ecovias Leste Paulista/ARTESP).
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
