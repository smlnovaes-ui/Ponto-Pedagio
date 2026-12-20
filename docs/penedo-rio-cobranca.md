# Penedo e Rio de Janeiro

A simulação reproduz dois traçados de referência entre Penedo e o centro do Rio.
Os arquivos em core/test/fixtures são respostas OSRM reduzidas aos campos usados
pelo motor. Dados cartográficos © OpenStreetMap contributors, ODbL
(https://www.openstreetmap.org/copyright). São traçados de referência e podem
mudar conforme o serviço de mapas e o endereço escolhido.

O voto DGS 019/2023 da ANTT identifica P04 Viúva Graça como principal e P05
como cabine de bloqueio. O contrato descreve a cabine de acesso à BR-465.
O motor exclui P05 quando encontra P04 na pista principal e não encontra
evidência local de BR-465. Se o acesso é confirmado isoladamente, a cabine
pode ser cobrada. Com evidência ambígua, o fechamento fica pendente.
A tabela geográfica da ANTT classifica as duas como principais, portanto
a regra usa também o voto e a descrição contratual.

Fontes

- https://portal.antt.gov.br/documents/498202/0/Voto%2BDGS%2B019-2023.pdf/5d9039d6-bdf5-877c-cea6-3bb4f34e8aa3?t=1677598730613
- https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/br-116-101-sp-rj/arquivos-para-download/esclarecimentos/ata-de-respostas-aos-pedidos-de-esclarecimentos_-edital-no-03-2021.pdf
- https://anttlegis.antt.gov.br/action/UrlPublicasAction.php?acao=abrirAtoPublico&cod_menu=9230&cod_modulo=623&num_ato=00000262&seq_ato=000&sgl_orgao=SUROD%2FANTT%2FMT&sgl_tipo=DCS&vlr_ano=2026

A localização de Itatiaia usa o PER publicado no voto DFR 011/2021 e a
quilometragem atual da lista ANTT. Os registros antigos Norte e Sul são
associados ao mesmo local bidirecional, preservando seus IDs de tarifa e
histórico. A passagem a leste do local não é cobrada. Quando as tarifas
divergem na data solicitada, o total fica pendente.

- https://portal.antt.gov.br/documents/498202/0/Voto%2BDFR%2B011-2021.pdf/3b2d4a70-08d0-c764-78a9-97f9b0763216?t=1629230727417
- https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ccr-rio-sp/localizacao-das-pracas-de-pedagio

Para registros RioSP de Arujá, Guararema e Jacareí sem coordenadas,
a localização principal publicada serve apenas como área de pesquisa de
25 km. Registros desconhecidos dentro dessa área continuam pendentes.
Essa área conservadora não comprova passagem e nunca gera cobrança.
