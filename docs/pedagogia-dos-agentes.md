# Pedagogia dos agentes

## Objetivo

Ensinar procedimentos reutilizáveis para investigar casos novos, identificar evidências insuficientes e encaminhar dúvidas. O currículo é executado por regras locais. Ele não modifica os pesos de um modelo de linguagem e não garante a correção de uma tarifa real.

## Base pedagógica

| Abordagem | Aplicação no Ponto Rota |
| --- | --- |
| Aprendizagem Baseada em Problemas | Investigar uma divergência de tarifa, formular hipóteses e procurar fontes. |
| Aprendizagem Baseada em Projetos | Construir e revisar um relatório completo de ida e volta. |
| Exemplos resolvidos | Demonstrar como identificar categoria, vigência, fonte e trecho. |
| Prática de recuperação | Reexecutar decisões em casos variados, com resposta esperada e feedback. |
| Mediação entre especialistas | Encaminhar a dúvida ao responsável e devolver o erro para revisão. |

As ideias de construção ativa e mediação inspiradas em Piaget e Vygotsky ajudam a organizar a aprendizagem humana. A aplicação aos agentes é uma analogia de projeto. Os módulos Java executam regras e testes explícitos.

## Currículo e avaliação

O currículo `AgentPedagogy` cobre Atlas, Extrator, Cartógrafo, Pesquisador, Pascal, Argos, Nexus e Editor. Cada especialista tem objetivo, procedimento e dois exercícios. A decisão é comparada a uma resposta esperada, com feedback registrado localmente. Os 16 exercícios são exemplos sintéticos. O resultado aparece em **Pedagogia dos agentes** e é salvo no aparelho.

A pesquisa usa o foco do currículo para priorizar localização ou regras tarifárias. As fontes e os bloqueios existentes continuam sendo verificados. A memória de estratégias de `SpecialistKnowledge` registra resultados avaliados do trabalho operacional. A pesquisa também registra localmente quais tipos de busca produziram revisões aceitas pelo validador. Esses resultados ordenam buscas secundárias futuras, preservando a primeira fonte obrigatória. Indícios e fontes indisponíveis não aumentam a pontuação. As notas dos exercícios permanecem separadas dessa memória e não aprovam tarifas.

## Como ensinar novas lições

1. Descrever o problema, a evidência disponível e o resultado esperado.
2. Incluir um exemplo resolvido e uma variação com dados diferentes.
3. Definir a ação esperada, o especialista responsável e o feedback.
4. Executar os testes de regressão, incluindo exemplos com fonte vencida, conflito e passagem não comprovada.
5. Incorporar a regra revisada ao código e verificar seu desempenho em casos novos.

A avaliação sintética mede a execução das regras em exemplos conhecidos. Para medir generalização, manter um conjunto independente de casos reais revisados, registrar erros e comparar versões. O aplicativo ainda não possui uma avaliação independente completa de transferência para todos os pedágios.

## Referências

- [OpenAI — avaliação de fluxos de agentes](https://developers.openai.com/api/docs/guides/agent-evals)
- [OpenAI — avaliação de habilidades](https://developers.openai.com/blog/eval-skills)
- [GitHub — testes do Agents SDK](https://github.com/openai/openai-agents-python/blob/main/docs/testing.md)
- [Prática de recuperação e aprendizagem](https://pubmed.ncbi.nlm.nih.gov/21252317/)
