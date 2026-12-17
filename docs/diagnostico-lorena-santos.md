# Diagnóstico Lorena ↔ Santos

## Método de conferência

1. Geocodificar os dois municípios e calcular cada sentido separadamente. Guardar a geometria e as rodovias de cada passo.
2. Identificar cada cobrança pela rodovia, UF, km, nome e concessionária. Consultar a tabela oficial vigente para automóvel e registrar fonte e data.
3. Conferir a localização em mapa independente. Para as quatro praças verificadas, usar os centros aproximados das estruturas do OpenStreetMap, com atribuição aos colaboradores. As tarifas continuam vinculadas às fontes oficiais.
4. Projetar cada ponto na geometria do passo da mesma rodovia. Exigir proximidade de até 150 m e conferir a regra de sentido. Uma coordenada arredondada pode indicar uma possibilidade sem confirmar uma passagem.
5. Para o Siga Fácil, consultar a concessionária sobre a cobrança e o mapa indicado pelo Governo de São Paulo. A Anchieta cobra por passagem em ambos os sentidos. Os demais modelos Free Flow podem exigir relações de entrada e saída.
6. Para o Rodoanel, identificar os acessos e a continuidade do trecho. A SPMAR informa cobrança na saída, uma tarifa por trecho. A estimativa Leste/Sul só é exibida para a conexão Ayrton Senna ↔ Anchieta reconhecida pela geometria. Os pontos exibidos são referências dos acessos, sujeitos à confirmação das alças.
7. Somar as cobranças confirmadas e mostrar separadamente as estimativas. Bloquear o fechamento enquanto houver incerteza sobre o percurso, tarifa ou sentido.

## Resultado de referência em 17/12/2026

| Cobrança | Ida | Volta | Evidência |
| --- | ---: | ---: | --- |
| Moreira César, BR-116 | 17,10 | 17,10 | [ANTT](https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ccr-rio-sp/tarifas-de-pedagio), [mapa](https://www.openstreetmap.org/way/558596432) |
| Caçapava, SP-070 | 5,80 | 5,80 | [Ecovias Leste](https://www.ecoviaslestepaulista.com.br/servicos/tarifas-pedagio), [mapa](https://www.openstreetmap.org/way/293931665) |
| São José dos Campos, SP-070 | 5,70 | 5,70 | [Ecovias Leste](https://www.ecoviaslestepaulista.com.br/servicos/tarifas-pedagio), [mapa](https://www.openstreetmap.org/way/293934016) |
| Guararema, SP-070 | 5,70 | 5,70 | [Ecovias Leste](https://www.ecoviaslestepaulista.com.br/servicos/tarifas-pedagio), [mapa](https://www.openstreetmap.org/way/293934015) |
| Anchieta, SP-150, Free Flow | 20,30 | 20,30 | [Ecovias Imigrantes](https://www.ecoviasimigrantes.com.br/noticias/releases-institucionais/pedagio-eletronico-comeca-a-operar-no-sistema-anchieta-imigrantes-a-0h-de-1o-de-dezembro-267057), [mapa indicado pelo Siga Fácil](https://www.google.com/maps/d/viewer?mid=1DTMOGD_YuAebNnVy9ZfFOeCsPAbB8ZE) |
| Rodoanel Leste, estimativa | 4,30 | 4,30 | [Diário Oficial](https://do-api-publication-pdf.doe.sp.gov.br/v1/editions/aaa2e3f8-d4f3-4c2d-a681-cb59638d200b#page=58) |
| Rodoanel Sul, estimativa | 5,70 | 5,70 | [Diário Oficial](https://do-api-publication-pdf.doe.sp.gov.br/v1/editions/aaa2e3f8-d4f3-4c2d-a681-cb59638d200b#page=58) |

Subtotal confirmado de R$ 54,60 por sentido. Estimativa com o Rodoanel de R$ 64,60 por sentido e R$ 129,20 na viagem completa. O catálogo ainda contém pontos sem localização suficiente para liberar o total fixo. Rotas alternativas podem ter outras cobranças.

## Manutenção

`VerifiedTollLocations` vincula evidências geográficas a identidades específicas e preserva a origem das tarifas. `OfficialAnchietaImigrantesCatalog` mantém as regras e os pontos publicados do Siga Fácil. `FixedFreeFlowRules` só soma a regra por passagem explicitamente verificada. `RodoanelSpmarSections` produz estimativas de trecho e mantém o fechamento bloqueado.

Ao ampliar a cobertura, registrar fonte, data, direção, coordenadas e vigência de cada ponto. Verificar a passagem nas duas geometrias e em rotas que não cruzam o ponto. Atualizar a evidência antes de usar tarifas após a data de verificação. Executar `sh core/test.sh` e o workflow Android de QA. O catálogo nacional completo continua sujeito a auditoria de cobertura.
