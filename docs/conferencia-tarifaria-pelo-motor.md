# Conferência tarifária pelo motor Ponto Rota

A conferência começa com a geometria da rota selecionada e o catálogo nacional carregado pelo aplicativo. Ida e retorno são processados separadamente por `TollRouteSimulator.simulateAndAssess`. `RouteTariffConference` usa essa saída para produzir registros e tarefas. A pesquisa de fontes recebe as concessões desses registros.

## Responsabilidades

1. **Cartógrafo** verifica a sequência, o trecho, o sentido e a situação operacional. Os indícios de praças sem localização e os pontos ambíguos são encaminhados para conferência. Eles ficam fora do total até que o motor reconheça a passagem.
2. **Pesquisador** recebe o identificador, rodovia, UF, km, sentido a confirmar, categoria e data. Confere a tarifa integral em atos do regulador e na tabela da concessionária. Registra documento, URL, vigência e escopo. Usa `Pesquisador.validate` para evidências revisadas. Resultados de busca e valores extraídos de tabelas permanecem candidatos até a revisão.
3. **ARGOS** examina as divergências e os bloqueios do motor. Uma tarifa oficial cadastrada pode ser exibida como referência do catálogo. A indicação de conferência cruzada exige evidências revisadas e compatíveis com o mesmo registro.
4. **NEXUS** encaminha as pendências aos responsáveis e conserva a revisão da rota. Uma alteração de percurso ou data exige nova conferência.

## Regras de cobrança

- Usar a categoria de passeio de dois eixos e a tarifa integral. Descontos de TAG não alteram a tarifa de reembolso.
- Free Flow com regra fixa exige regra específica reconhecida pelo motor. Pórticos com cobrança por trecho exigem comprovação de entrada, saída e regra aplicável. Um valor por pórtico isolado não autoriza soma de uma matriz de trechos.
- Verificar vigência na data da passagem. Uma observação antiga não comprova tarifa futura. Para passagem que atravessa a meia-noite, conferir a data efetiva de cada passagem antes da aprovação.
- Conservar divergências, ausência de fonte e incerteza de sentido como pendências. Gravar alterações no catálogo somente após revisão da identidade e da evidência.
- A rotina da tela pesquisa fontes e mostra tarefas. A pesquisa automática ainda não transforma documentos candidatos em evidências revisadas nem atualiza o catálogo por conta própria.

## Testes

`RouteTariffConferenceTest` usa dados sintéticos e o mesmo simulador da aplicação para verificar ida e retorno, indícios sem localização, evidências cruzadas, divergência e vigência. Execute `sh core/test.sh` para a suíte Java.
