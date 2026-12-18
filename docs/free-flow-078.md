# Free Flow no Ponto Rota 0.0.78

## Funcionamento

O catálogo nacional e o simulador continuam sendo usados para localizar praças e pórticos. As regras de cobrança são aplicadas depois da identificação da passagem.

| Cobrança | Tratamento |
|---|---|
| Por passagem | Regras existentes para Nova 381 e Siga Fácil, com vigência e localização verificadas. |
| Por horário | Rio-Santos usa a tarifa integral e o horário local estimado a partir dos passos da rota. Sem horário suficiente, a tarifa variável permanece pendente. |
| Por trecho | Dutra metropolitana usa o anexo da Deliberação ANTT 298/2026, por segmento, hora e tipo de dia. O usuário confirma a expressa, os segmentos completos e a ausência de isenção de Arujá. |
| Trecho parcial | O motor pode produzir uma estimativa proporcional com os limites informados. O valor fica fora do total confirmado até a validação dos acessos. |
| Rodoanel SPMAR | Mantém as estimativas existentes para a ligação Leste/Sul. Alças e valores permanecem sujeitos a conferência. |

A entrada e a saída reais da expressa não são identificadas de forma confiável pelos passos do serviço de mapas. A tela permite informar os segmentos completos de cada sentido. Os segmentos SP1–SP3 seguem o sentido crescente e RJ1–RJ4 o decrescente. Os horários informados são os de entrada no segmento. O tipo de dia especial deve ser conferido pelo usuário. A tela aceita datas de saída independentes para ida e volta.

Exemplo de linha para a tela de horários: `RJ2@2026-12-18T08:00@UTIL`. Informe os segmentos na ordem da viagem. As classes disponíveis são UTIL, SABADO, DOMINGO, IDA_FERIADO, EMENDA e VOLTA_FERIADO. As tarifas são integrais para automóvel, sem desconto de TAG.

## Responsabilidades

- Cartógrafo verifica rodovia, localização, sentido e a passagem em cada sentido da viagem. A proximidade de uma pista não confirma o uso da expressa.
- Pesquisador verifica a identidade, a categoria, a vigência e a modalidade nas fontes oficiais. A tabela da Dutra é comparada no acompanhamento de reajustes.
- O motor evita somar o pórtico novamente quando ele já pertence a um segmento confirmado. Valores sem evidência continuam pendentes.

## Fontes

- [Deliberação ANTT 298/2026 e anexo](https://anttlegis.antt.gov.br/action/ActionDatalegis.php?acao=abrirTextoAto&cod_menu=7795&cod_modulo=161&link=S&numeroAto=00000298&orgao=DG%2FANTT%2FMT&seqAto=000&tipo=DLB&valorAno=2026), vigência para o usuário em 23/10/2026.
- [Nota técnica ANTT 9210](https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ccr-rio-sp/revisoes-e-reajustes/2026/sei_45291002_nota_tecnica_9210.pdf), limites e sentidos dos segmentos.
- [RioSP](https://rodovias.motiva.com.br/riosp/freeflow/), regras da Rio-Santos e da pista expressa.

A célula RJ4, 21h, dia útil, apresenta oito casas decimais no anexo consultado. O motor mantém esse caso pendente. O total dos segmentos utiliza os valores publicados, arredondados para centavos ao final.

O arquivo Java da tabela foi extraído com `scripts/build_dutra_flow_table.py` do HTML oficial. O acompanhamento compara as 168 linhas e seus fatores e valores. Mudanças exigem revisão antes de usar a tabela nova. Falhas de rede são registradas pelo acompanhamento.

## Verificação

A suíte JVM inclui testes de horário, vigência, duplicidade, sentido, tarifa parcial e alteração do anexo. O replay usa respostas de roteamento armazenadas para Lorena e Santos, Belo Horizonte, São Paulo, Poços de Caldas, Juiz de Fora e Vitória, em ambos os sentidos. O replay comprova o comportamento do catálogo armazenado, com pendências preservadas. Ele não comprova cobertura integral dos 1.000 km nem substitui a conferência da pista usada em uma viagem real.

A validação de Android e a geração do APK dependem do workflow Free Flow 0.0.78.
