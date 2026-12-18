# Experiências e avaliação

## Memória operacional

A pesquisa orientada registra etapas de busca, estratégia, fonte pública, resultado, foco e contexto rodoviário. Os monitores oficiais de ARTESP e dos estados também registram as revisões aceitas. As experiências são locais ao aparelho, limitadas a 500 episódios e separadas dos relatórios. Não são gravados textos de documentos, placas, dados pessoais ou URLs com parâmetros. Fontes sem URL reutilizável continuam exigindo pesquisa.

Experiências aceitas pelo validador podem sugerir fontes em tarefas semelhantes por estado, modalidade, foco, rodovia e concessionária. Toda fonte é consultada novamente e passa pelos validadores existentes. Conflitos e revisões solicitadas reduzem a prioridade de fontes secundárias. A fonte obrigatória permanece consultável. Falhas de rede expiram em 6 horas, conflitos em 30 dias e experiências aceitas em 180 dias.

Em **Experiências e avaliação**, é possível inspecionar as etapas, sinalizar um motivo para revisão e limpar a memória local. A sinalização registra a decisão anterior e a ação sugerida. Ela não altera tarifas e não equivale a uma aprovação independente.

## Avaliação

A suíte de regressão executa 50 trechos sintéticos com resultados esperados de pontos, ordem, subtotal e bloqueio. Há também verificações de ida e volta em seis pares de cidades com geometrias reais em cache. As 12 verificações de cache conferem invariantes e, na Dutra metropolitana, quantidade e sentido dos pórticos. Elas não comprovam todos os valores ou a passagem real de um motorista.

A suíte de referências revisadas usa `app/src/main/assets/route-references-v1.tsv`. O arquivo começa vazio. Cada linha deve identificar origem e destino públicos, data, SHA-256 do arquivo de geometria no cache, IDs esperados em ordem, subtotal, condição de fechamento, referência documental e produtor e revisor distintos. A ida e a volta exigem linhas separadas. As geometrias precisam existir no índice de cache. A referência deve ser revisada com atos tarifários e evidência independente do resultado do simulador.

A meta de 50 rotas reais homologadas permanece pendente. Para completar a suíte, incorporar geometrias de corredores relevantes e resultados esperados revisados, incluindo acessos, categoria, data e regra de cobrança. Para cobranças por horário ou trecho, ampliar a referência com os respectivos dados de passagem antes de homologar esses casos.

## Verificação

```sh
sh core/test.sh
python3 scripts/verify_fundamental_proofs.py
```

O CI executa a suíte antes da compilação Android. O diagnóstico em tela roda verificações locais com o catálogo atual do aparelho. Os resultados reais completos dependem de evidências independentes.
