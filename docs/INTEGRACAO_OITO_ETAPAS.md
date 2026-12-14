# Integração operacional — oito etapas
Escopo: core local, sem API paga, sem GPS e sem dados pessoais no repositório.
Referências: https://developers.openai.com/tracks/building-agents ; https://developers.openai.com/api/docs/guides/agent-evals ; https://developers.openai.com/api/docs/guides/evaluation-best-practices ; https://docs.github.com/en/actions/tutorials/build-and-test-code/java-with-gradle ; https://project-osrm.org/docs/ ; https://operations.osmfoundation.org/policies/nominatim/
1. Infraestrutura: contratos HTTPS e receita local existentes; endpoint real autorizado e cobertura nacional pendentes. Não usar serviço público como backend implícito.
2. Geografia e tarifas: ponte RouteInvestigation conecta candidatos de geometria a catálogo ANTT, diretório de concessões e tabelas; sem certificar preço.
3. Ida/retorno: resultados separados e vinculados à revisão e à requisição imutável, com seleção independente. Persistência durável e auditoria de reconstrução pendentes.
4. Extrato: mantém associação revisada e reservas; cruzamento automatizado com as duas geometrias e correção de reserva pendentes.
5. Recuperação: limites e falha explícita mantidos; retomar de forma durável e investigar fontes alternativas ainda pendentes.
6. Memória: não promover candidato geográfico a fato; proveniência e revalidação necessárias; persistência de hipótese pendente.
7. ATLAS: pesquisa disponível na pergunta de percurso, sem exigir conhecer nome de rodovia; ainda exige escolha e não substitui validação do trajeto.
8. PDF: gate de evidências e aprovação existente preservado; reconstrução completa ainda não ligada à emissão.
Critério de encerramento: fontes reais, sentidos, vigências por data e categoria, passagem estimada distinguível de extrato, totais exatos, aprovação vinculada e revisão em Android. Não declarar conclusão pela compilação. Testes sintéticos são regressões de contrato, não homologação nacional.

## Continuidade e cruzamento de extratos
- Hipóteses escolhidas são preservadas localmente em checkpoint delimitado e vinculado aos dados do atendimento. Restaurar não certifica direção, vigência ou valor. Alterações invalidam hipóteses. Não preservar alternativas não escolhidas.
- A revisão de extrato associado oferece investigação do corredor. Cruzamento local por identidade candidata e ordem, sem usar valor debitado, sem alterar seleção e sem presumir retorno não confirmado.
- 14 verificações novas com fixtures; 37 verificações direcionadas aprovadas. Homologação APK não retomada. Permanecem pendentes fonte autorizada, persistência de evidência oficial, cobertura estadual e auditoria integral de reconstrução.
