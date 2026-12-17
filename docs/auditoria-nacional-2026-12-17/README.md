# Auditoria do catálogo Ponto Rota

Conferência do catálogo local após aplicar as evidências embarcadas em 17/12/2026 para automóvel, com tarifa integral. A auditoria aplica as mesmas evidências locais usadas pelo aplicativo na primeira abertura. A auditoria abrange os 446 registros disponíveis, distribuídos por 13 UFs. A presença de uma UF no catálogo não comprova cobertura completa do estado.

## Resultado

| Indicador | Registros |
| --- | ---: |
| Ativos com pelo menos uma lacuna | 376 |
| Com lacuna dentro de 1.000 km de Lorena | 225 |
| Com lacuna e raio indeterminado | 123 |
| Localização ausente | 94 |
| Localização arredondada | 29 |
| Tarifa de automóvel ausente | 64 |
| Tarifa de automóvel sem confirmação na data | 281 |
| Regra Free Flow pendente | 105 |
| Sentido pendente | 136 |

As categorias de lacunas se sobrepõem. O raio usa distância geodésica a partir de -22,7309, -45,1246. Coordenadas ausentes ou com menos de quatro casas decimais ficam indeterminadas para a classificação do raio. O valor calculado em linha reta não representa distância rodoviária.

## Correções e evidências

- ARTESP forneceu arquivos geográficos de concessões. Foram produzidas 58 correspondências documentadas por identidade e km. Na primeira aplicação, 55 localizações foram preenchidas ou refinadas. Cada referência conserva URL e SHA-256 do arquivo de origem.
- A tabela da Nova 381 forneceu os cinco pórticos, valores integrais e coordenadas. O P02 foi corrigido para km 345,270. A cobrança é somada uma vez por passagem com evidência geográfica local.
- As tabelas ANTT da Via Cristais e da Ecovias Rio Minas foram conciliadas com 19 praças. A localização da Via Cristais foi confrontada com a tabela geográfica da ANTT. A tabela da Ecovias também foi conferida com o comunicado da operadora.
- A Autopista Fluminense teve cinco tarifas de R$ 10,80 conciliadas com a ANTT, incluindo o sentido específico de São Gonçalo. A praça Niterói-1 da Ecovias Ponte foi conciliada a R$ 6,90 no sentido decrescente.
- A Rota das Bandeiras teve oito tarifas integrais cadastradas. Cinco dessas praças ainda estão sem coordenadas detalhadas. Sete referências do programa opcional Ponto a Ponto foram separadas da tarifa integral para evitar dupla cobrança.
- Os três pórticos da Rio-Santos receberam as tarifas de R$ 4,90 em dias úteis e R$ 8,10 nos períodos de fim de semana e feriado. A regra considera os horários locais e o calendário nacional de 2026. Quando a data sozinha permite duas tarifas, o total permanece pendente de horário. A localização de parte dos pórticos ainda precisa de confirmação detalhada.
- O leitor do CSV da ANTT passou a aceitar aspas internas em nomes sem aspas delimitadoras e datas com fuso. A comparação do inventário encontrou correspondência para as 287 linhas aceitas, após conciliar os aliases conhecidos de Moreira César e Nova 381 P02.
- Duas linhas do CSV não foram importadas porque descrevem acessos sem código rodoviário normalizado. Quatro linhas com situação ativa e data de inativação permanecem com situação desconhecida para revisão.
- A atualização preserva evidências tarifárias oficiais anteriores quando a nova fonte só oferece valores auxiliares. A data original da evidência é mantida.

## Situação de homologação

A auditoria de cobertura ainda identifica 376 registros ativos com lacunas. Desses, 225 estão dentro do raio de 1.000 km e 123 têm raio indeterminado. O contador legado de bloqueios de tarifa usa critérios diferentes e não representa a cobertura completa. Os 69 bloqueios mencionados anteriormente não podem ser considerados homologados apenas pelo contador legado zerado.

## Arquivos

- [Lacunas por registro](catalogo-nacional-lacunas.tsv) inclui todos os registros, com prioridade dentro do raio, raio indeterminado e fora do raio.
- [Resumo por UF](catalogo-nacional-por-uf.tsv) agrega as lacunas.
- [ANTT sem correspondência](antt-sem-correspondencia.tsv) contém apenas o cabeçalho porque todas as linhas aceitas encontraram correspondência. Isso não cobre as duas linhas rejeitadas nem todas as concessões estaduais.

## Fontes

- [Deliberação ARTESP 922/2026](https://doe.sp.gov.br/executivo/secretaria-de-parcerias-em-investimentos/deliberacao-artesp-n-922-de-27-de-novembro-de-2026-2026112711351712032319761), vigência de 01/12/2026 a 30/06/2027 para o Siga Fácil.

- [Inventário ANTT](https://dados.antt.gov.br/dataset/a7e1e12d-f8e8-40cd-bc1f-57973a4a4a6d/resource/9aa29243-c54c-4084-bc3d-c44a75c9bd7e/download/dados-dos-praas-de-pedgio.csv). Cópia de teste convertida de ISO-8859-1 para UTF-8. SHA-256 original `e551d99f3e64fa53f1fa8542915bae1990a50602c0c4eaadee99d6878caa0489`.
- [Malha rodoviária ARTESP](https://dadosabertos.artesp.sp.gov.br/dataset/malha-rodoviaria).
- [Nova 381, dados por pórtico](https://nova381.com/wp-content/dados_main/pedagios.json) e [regras](https://nova381.com/tarifas-e-descontos/). SHA-256 do JSON arquivado `a696b595e2cf198ebb065108ea83b90fa50402b1f4182404fc55b2df5e3f2862`.
- [Via Cristais, tarifas ANTT](https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/via-cristais/revisoes-e-reajustes/tarifas-de-pedagio) e [localização ANTT](https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/via-cristais/revisoes-e-reajustes/localizacao-das-pracas-de-pedagio).
- [Ecovias Rio Minas, tarifas ANTT](https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ecoriominas/revisoes-e-reajustes/tarifas-de-pedagios) e [comunicado de reajuste da operadora](https://www.ecoviasriominas.com.br/noticias/releases/reajuste-de-tarifas-de-pedagio-da-ecovias-rio-minas-passa-a-valer-neste-domingo-22-03-254239).

- [Autopista Fluminense, tarifas](https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/autopista-fluminense/tarifas-de-pedagio) e [localização](https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/autopista-fluminense/localizacao-das-pracas-de-pedagio).
- [Ecovias Ponte, tarifas](https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ecoponte/tarifas-de-pedagio) e [localização](https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ecoponte/localizacao-das-pracas-de-pedagio).
- [Rota das Bandeiras, tarifas integrais](https://www.rotadasbandeiras.com.br/show.aspx?idCanal=%2BuKQ0e5BDOr40d8cNsvSrA%3D%3D) e [Ponto a Ponto](https://www.rotadasbandeiras.com.br/show.aspx?idCanal=tAPHQTA2HDKNxUfAPCJRCw%3D%3D).
- [RioSP, tarifas Rio-Santos](https://rodovias.motiva.com.br/riosp/noticias/2026/agosto/pedagios-da-via-dutra-e-da-rio-santos-terao-novos-valores-a-partir/) e [regras](https://rodovias.motiva.com.br/riosp/central-de-ajuda/duvidas-frequentes/).

## Reprodução e limites

Execute `sh scripts/audit_national_catalog.sh 2026-12-17` e `sh core/test.sh`. O comparador usa o CSV ANTT arquivado nessa data. O script de extração ARTESP aceita um cache de KMZ e os argumentos descritos em `scripts/build_artesp_location_evidence.py --help`.

A verificação tarifária vale até a data da última observação da fonte. A atualização online aceita tabelas revisadas sem alteração. Uma tabela alterada exige nova conciliação. Acesso HTTP à ANTT retornou 403 neste ambiente, por isso a atualização automática dessas páginas ainda precisa de teste no Android.

O catálogo continua em ampliação. Para Free Flow com cobrança por entrada e saída, é necessário cadastrar a matriz tarifária e a regra de percurso antes de fechar o total. A auditoria de lacunas não prova que todas as cobranças existentes foram inventariadas. A homologação em emulador deve ser conferida nos resultados dos workflows de QA.
