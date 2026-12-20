# Integração de tarifas pesquisadas

A pesquisa da rota roda em segundo plano. Cada sentido usa sua própria data e
geometria. Quando há tarifa física integral coincidente em documento do
regulador cadastrado e no site da concessionária vinculado por esse documento,
o motor pode usar a tarifa na simulação.

A aplicação exige identidade da praça, rodovia, UF, km, sentido explícito,
vigência compatível e evidência local de passagem. Divergências, ausência de
sentido e revisões ou suspensões locais preservam o catálogo existente.
Os valores aplicados são temporários para a simulação atual. A pesquisa não
altera o catálogo persistido.

Free Flow continua usando as regras específicas já implementadas. Uma tarifa
encontrada em texto não comprova entrada, saída, faixa, horário ou isenção.
Pórticos sem regra confirmada continuam pendentes.

A busca aberta requer o servidor SearXNG configurado em Menu → Pesquisa de
jurisdição. Sem ele, apenas fontes governamentais já cadastradas são consultadas.
As verificações automáticas são conservadoras e documentos em formatos não
reconhecidos permanecem pendentes.
