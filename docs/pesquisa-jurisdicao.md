# Pesquisa de jurisdição por trecho

A pesquisa parte da rodovia, UF, quilômetro e data. O mecanismo consulta um
metabuscador SearXNG configurado, procura documentos governamentais e muda os
termos quando uma consulta falha. Quando encontra um responsável ou uma
operadora, usa o nome na busca seguinte por contrato e tarifa.

A leitura aceita HTML e PDF com texto. Um indício precisa apresentar rodovia,
UF e km ou intervalo no mesmo parágrafo. Períodos explícitos são comparados
com a data solicitada. Fontes divergentes ficam sinalizadas. Links de concessionárias explicitamente indicados por uma fonte governamental
podem ser consultados para encontrar tarifas. Valores integrais
de automóvel encontrados no mesmo contexto são exibidos como candidatos.
Nenhum resultado da busca altera automaticamente o catálogo ou o total.

## Aplicativo

Em **Menu → Pesquisa de jurisdição**, configure a base HTTPS de um SearXNG
com JSON habilitado. A pesquisa manual aceita qualquer rodovia e UF válidas
na forma informada. Salvar a configuração também habilita a pesquisa online
em simulações de rota. Ela pesquisa até três candidatos próximos do traçado,
em ida e volta, em segundo plano. Os demais ficam indicados como pendentes.
O catálogo local continua disponível sem conexão.

A pesquisa envia ao servidor os termos públicos da rodovia, UF, km e ano.
Os mecanismos externos usados pelo SearXNG também recebem as consultas.
Configure apenas um servidor autorizado. O aplicativo não contém chaves ou
servidor público predefinido.

## Servidor local por USB

Com Docker Compose e ADB instalados, na raiz do projeto execute

    cd tools/jurisdiction-search
    python3 init.py
    docker compose up -d
    adb reverse tcp:8080 tcp:8080

No aplicativo, informe http://127.0.0.1:8080. O encaminhamento depende da
conexão USB. Para encerrar, execute docker compose down e
adb reverse --remove tcp:8080. Para acesso sem USB, use um servidor HTTPS
com controle de acesso e certificado válido. Não exponha a configuração
local sem proteção. A imagem usa a versão latest; fixe um digest revisado
em instalações de produção.

Documentação do serviço
[Search API](https://docs.searxng.org/dev/search_api.html) e
[configuração](https://docs.searxng.org/admin/settings/settings.html).

## Limites

O mecanismo conserva links e trechos para revisão. Tabelas complexas,
documentos digitalizados sem texto, mudanças de endereço, fontes inacessíveis
e atos sem escopo explícito podem permanecer pendentes. Uma faixa de datas
não comprova ausência de revogação posterior. A proximidade geográfica de uma
praça também exige validação de sentido e acesso. A aprovação de tarifas
continua sujeita aos leitores e à conferência existentes no catálogo.

## Testes

sh core/test.sh inclui testes com fontes simuladas e um servidor HTTP local
para o contrato JSON. A validação online depende de um SearXNG acessível e das
fontes governamentais. O fluxo Android precisa ser validado no dispositivo.
