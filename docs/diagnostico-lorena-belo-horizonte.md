# Diagnóstico Lorena ↔ Belo Horizonte

Conferência em 17/12/2026 para automóvel, com tarifa integral. Foram calculadas duas rotas independentes com Valhalla local, usando os pontos municipais de referência de Lorena (-22,7309, -45,1246) e Belo Horizonte (-19,9208, -43,9378).

## Rota mais rápida entre as alternativas retornadas

| Praça | Rodovia | Km de cadastro | Ida | Volta |
| --- | --- | ---: | ---: | ---: |
| Santa Rita do Sapucaí, EPR | BR-459 | 116,950 | R$ 10,60 | R$ 10,60 |
| São Gonçalo do Sapucaí, P4 | BR-381 | 805,200 | R$ 3,70 | R$ 3,70 |
| Carmo da Cachoeira, P5 | BR-381 | 735,500 | R$ 3,70 | R$ 3,70 |
| Santo Antônio do Amparo, P6 | BR-381 | 658,300 | R$ 3,70 | R$ 3,70 |
| Carmópolis de Minas, P7 | BR-381 | 597,700 | R$ 3,70 | R$ 3,70 |
| Itatiaiuçu, P8 | BR-381 | 545,900 | R$ 3,70 | R$ 3,70 |
| **Total calculado** | | | **R$ 29,10** | **R$ 29,10** |

Ida 525,4 km e cerca de 6h02. Volta 526,2 km e cerca de 6h01. As cobranças aparecem na ordem inversa no retorno. Total de R$ 58,20. Nenhum pórtico Free Flow foi identificado nessa geometria. O ponto exato de partida, os acessos e a rota escolhida podem alterar o resultado.

## Comparação e correções

O catálogo anterior identificava zero praças e mantinha 17 referências sem coordenadas nas rodovias consultadas. Após conciliar as coordenadas, as duas pernas identificam seis praças, com subtotal de R$ 29,10 cada. Os cinco pórticos Nova 381 ficam fora da rota selecionada. A identificação de uma rodovia em um passo longo pode refletir o nome do acesso anterior. Para aceitar essa geometria, o código exige proximidade de dois pontos oficiais distintos da mesma rodovia e referência à rodovia em passo adjacente. Sem essa confirmação a passagem fica pendente.

As alternativas de cerca de 494 km e 482 km na ida têm caminhos diferentes. A primeira ainda apresenta cadastros sem coordenadas em outras rodovias. A segunda passa pela BR-040 e apresenta tarifa pendente. Seus subtotais incompletos não servem como total de viagem.

O P02 da Nova 381 foi corrigido de km 342,270 para km 345,270 pela tabela da concessionária. Os cinco pórticos têm tarifa integral por passagem cadastrada. A regra exige passagem confirmada na geometria da rodovia.

## Fontes

- [ANTT, localização das praças Motiva Minas SP](https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/motiva-minas-sp/localizacao-das-pracas-de-pedagio)
- [Motiva, tarifa de R$ 3,70](https://rodovias.motiva.com.br/minas-sp/noticias/2026/maio/motiva-minas_sp-e-antt-assinam-modernizacao-do-contrato-da-ferna/)
- [ARTEMIG, termo aditivo com coordenadas EPR](https://artemig.mg.gov.br/wp-content/uploads/2025/10/01_Termo_Aditivo_Lote-2.pdf#page=4)
- [EPR, localização operacional](https://eprsuldeminas.com.br/operacoes/) e [tarifa de automóvel](https://eprsuldeminas.com.br/tarifa-de-pedagio/duf/)
- [Nova 381, carta ao usuário](https://nova381.com/wp-content/uploads/2026/05/Carta-ao-Usuario_Nova-381.pdf#page=24), [tabela oficial por pórtico](https://nova381.com/wp-content/dados_main/pedagios.json) e [regras tarifárias](https://nova381.com/tarifas-e-descontos/)

O termo aditivo EPR indica km 117+300 para Santa Rita e coordenadas geográficas. A operação atual da EPR indica km 116+950. O catálogo usa a quilometragem operacional e conserva as coordenadas do termo como referência.

## Manutenção e validação

Os dados são conciliados por identificador, concessão, rodovia, UF e km. A rotina de atualização reaplica as evidências e registra as fontes. O teste de instrumentação cobre as duas pernas com o catálogo embarcado. Executar `sh core/test.sh` para os testes do núcleo e o workflow Android de QA para homologar o aplicativo no dispositivo.
