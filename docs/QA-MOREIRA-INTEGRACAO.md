# Moreira César: QA de integração
- Branch QA, sem implantação ou alteração de assinatura. O aplicativo de QA usa a
  mesma MainActivity, importador e editor; seus mapas e motor local são provisionados pela CI.
- Corredor limitado a Lorena–São José dos Campos, ida e volta dirigindo, passeio,
  03/12/2026, pontos municipais de referência, não endereços arbitrários.
- Datas e registros suportados no cenário: sem extrato (2 linhas reconstruídas),
  completo (2 do extrato), parcial (1 do extrato e 1 reconstruída). O extrato é
  sintético, mas as rotas e os documentos de tarifa usados em QA são reais.
- A passagem original conserva ID e horário; a tarifa integral vem da pesquisa,
  não do valor debitado. Bloqueia saldo de linhas não associadas, conflitos, duplicidade
  no mesmo sentido, leitura ambígua e divergência das fontes. O relatório mantém fontes
  na auditoria privada, fora do PDF.
- Bloqueio offline é testado nos mesmos métodos de aprovação/emissão da tela.
  A emissão positiva exige rede validada. Captura oficial identificada, com hash
  conferido, não é consulta ao vivo do Android.
- Os testes instrumentados exercitam o adaptador Android usado na tela. Não
  substituem validação de navegação manual, integração nacional ou homologação no S26.
