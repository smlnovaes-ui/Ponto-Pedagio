# Base fundamental do Ponto Rota

## Escopo e situação

A base fundamental reúne oito dimensões por registro ativo de SP, RJ e MG. O catálogo existente permanece como fonte operacional. A inspeção usa a mesma data da consulta e as fontes incorporadas ou revisões carregadas pelo aplicativo. O diagnóstico não altera tarifas nem autoriza uma passagem.

O catálogo offline de 18/12/2026 contém 220 registros ativos em SP, 19 no RJ e 54 em MG, excluídos validadores não tarifáveis. São registros do catálogo, não uma contagem comprovada de todos os pontos existentes nas rodovias. A auditoria conservadora encontrou 0/293 registros com as oito dimensões comprovadas. A existência de tarifas ou testes unitários isolados não equivale à homologação de uma rota.

| Dimensão | Responsável | Comprovados SP | RJ | MG |
| --- | --- | ---: | ---: | ---: |
| Geografia | Cartógrafo | 61 | 0 | 14 |
| Malha rodoviária | Cartógrafo | 0 | 0 | 0 |
| Tarifas | Pesquisador | 34 | 17 | 33 |
| Regulação | Pesquisador | 15 | 14 | 20 |
| Documentos | Pesquisador | 34 | 17 | 33 |
| Cálculo | Pascal | 30 | 16 | 32 |
| Auditoria | Argos | 0 | 0 | 0 |
| Testes | Nexus | 0 | 0 | 0 |

Esses números refletem os critérios desta versão e a data acima. Podem mudar com atualizações e revisões locais. Geografia exige coordenadas válidas com referência oficial incorporada ou revisão independente. A malha exige revisão de sentido, acessos e conexão. O cálculo distingue cobrança fixa, janela de horário e trecho. Uma regra de trecho exige confirmação dos acessos e da passagem efetiva. A tarifa integral refere-se à categoria de automóvel, respeitando vigência e isenções.

## Uso

No menu **Base fundamental**, consulte o resumo e abra cada registro para ver as lacunas, o responsável e as fontes. **Conferir reajustes** continua acionando a pesquisa existente, que agora recebe as lacunas da base. O agendamento mensal e os bloqueios do simulador permanecem ativos. Uma pesquisa pode encontrar um indício sem aprovar uma tarifa. Uma passagem ainda depende da geometria da rota e das regras do motor.

Para reproduzir a auditoria offline com Java 17 e Python disponíveis:

```sh
sh scripts/audit_fundamental_base.sh 2026-12-18 /tmp/base-fundamental
python3 scripts/verify_fundamental_proofs.py
python3 scripts/test_fundamental_proofs.py
sh core/test.sh
```

A saída contém resumo, registros por dimensão com fontes e impressão digital, e plano de pendências. A ordem prioriza SP/RJ/MG e a proximidade de Lorena dentro do grupo. A classificação de raio utiliza distância geográfica, não distância percorrida.

## Evidências e aprovação

O arquivo `app/src/main/assets/fundamental-proofs-v1.tsv` começa vazio de propósito. Cada linha futura identifica a dimensão, o ID, a impressão digital, a vigência inclusiva, produtor, revisor independente, URL fixada, SHA-256 e caso. A impressão digital é produzida pelo relatório para a data consultada e muda quando os dados materiais mudam. Revisões conflitantes ou vencidas não liberam a dimensão.

O procedimento de revisão é o seguinte.

1. Localizar o ato oficial e registrar identidade, categoria, sentido, vigência, documento e exceções. Para trechos, documentar entrada e saída e a tabela aplicável.
2. Registrar em JSON a evidência da dimensão. Incluir `dimension`, `id`, `fingerprint`, `from`, `through`, `producer`, `reviewer`, `caseId` e uma lista `evidence` com referências verificáveis. Para TESTS, incluir `routes.outbound` e `routes.return` com `geometryRef`, `expected`, `actual` e `passed`. Guardar referências a geometrias, fontes e resultados completos em arquivos versionados sem dados pessoais.
3. Revisar o conteúdo e executar os testes. Gravar o JSON em um commit do repositório. Em commit posterior, inserir no TSV a URL do arquivo com o SHA completo do commit e o SHA-256 dos bytes do JSON. O commit precisa estar na história disponível ao CI.
4. Executar a verificação de provas e a auditoria. O CI verifica hash, identidade, vigência, revisores distintos e resultados de ida e volta registrados. A conferência humana do conteúdo e a execução dos testes continuam necessárias. A prova não altera o cálculo nem substitui o bloqueio de rotas.

## Plano de conclusão da cobertura

1. Cartógrafo e Pesquisador devem fechar primeiro as identidades e coordenadas sem referência, depois confirmar sentidos e atos vigentes. Priorizar o raio de 1.000 km de Lorena e investigar também os registros sem coordenadas.
2. Pascal deve verificar regras de passagem, janelas e matrizes por trecho. A referência Mogi exige atenção aos acessos e à divergência entre valores publicados.
3. Argos deve conferir independentemente duplicidades, vigência, fontes e valores. Nexus deve executar rotas de ida e volta com geometria e resultados esperados, incluindo Dutra, Rio-Santos, Nova 381 e Rodoanel.
4. A cobertura só chega a 100% quando todas as dimensões dos registros do escopo estiverem comprovadas e o inventário tiver sido confrontado com fontes oficiais. Casos sem evidência permanecem pendentes. O catálogo não demonstra, sozinho, a ausência de pontos ainda não cadastrados.

## Referências de engenharia

- [OpenAI Structured Outputs](https://platform.openai.com/docs/guides/structured-outputs) orienta contratos estruturados e ressalta a necessidade de validar os valores.
- [OpenAI avaliações](https://platform.openai.com/docs/guides/evaluation-best-practices) orienta testes com casos representativos e critérios definidos.
- [GitHub Actions com Java e Gradle](https://docs.github.com/en/actions/use-cases-and-examples/building-and-testing/building-and-testing-java-with-gradle) fundamenta a verificação automatizada.
- [GitHub Actions artifacts](https://docs.github.com/en/actions/using-workflows/storing-workflow-data-as-artifacts) documenta a distribuição dos resultados de compilação.

O aplicativo utiliza regras locais e pesquisa de fontes públicas. Esta implementação não exige chave da API da OpenAI.
