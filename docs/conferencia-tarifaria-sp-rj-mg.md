# Conferência tarifária SP, RJ e MG

O método de pesquisa incorporado com o ChatGPT é executado localmente pelo
aplicativo. A conferência mensal e o botão **Conferir reajustes** acionam as
mesmas rotinas. Em **Ver pesquisa** ficam os links e resultados disponíveis.

## Pesquisa e conciliação

- Cartógrafo confere rodovia, km, sentido, acessos e passagem efetiva.
- Pesquisador busca atos no Diário Oficial paulista por assunto e por nome de
  concessionária do catálogo. Consulta também índices da AGETRANSP e da ARTEMIG.
- Pascal distingue passagem, horário e entrada/saída.
- Argos compara categoria, escopo e vigência. Atos regulatórios incompatíveis,
  suspensões e falta de identificação mantêm a cobrança pendente.

A leitura de tabelas estaduais exige identificação da praça, rodovia, km,
concessionária, tarifa integral de automóvel e vigência. O ato regulatório
pode prevalecer sobre o aviso da concessionária quando ambos tratam do mesmo
objeto e período. Uma retificação deve indicar o ato substituído. Os leitores
têm formatos limitados e atos não reconhecidos permanecem pendentes.

## Imagens do Diário Oficial

A rotina paulista também lê anexos em imagem usando reconhecimento local.
O resultado de OCR é um indício e não altera tarifas automaticamente.
Uma imagem revisada pode ser reconhecida pelo seu resumo SHA-256, junto com
a publicação e a vigência exatas. Alterações exigem nova revisão.

## Mogi, SP-088

A Deliberação ARTESP 815/2026, Anexo 01, apresenta o P2a, acesso à Estrada da
Pedreira, com tarifa integral de R$ 0,60 e AVI de R$ 0,57. A básica sem
arredondamento é R$ 0,602170. A notícia da ARTESP menciona R$ 0,62.
A vigência publicada é de 01/11/2026 a 31/10/2027.

A tarifa do trecho não substitui a tarifa integral de R$ 2,08 do P02.
A passagem pelo trecho reduzido depende da confirmação dos acessos e do
sentido. A referência revisada fica visível sem entrar automaticamente no total.

- Ato no DOE https://do-api-web-search.doe.sp.gov.br/v2/publications/754262b2-18ad-4435-c322-08df2e3e9a56
- Concessionária https://novolitoral.com.br/imprensa/tarifas-da-cobranca-eletronica-da-cnl-serao-atualizadas-pelo-ipca-partir-de-1o-de-novembro/

## Limites

A busca é limitada por páginas e fontes disponíveis. O aplicativo mantém
pendências quando não consegue localizar o ato, ler a tabela ou comprovar a
passagem. Não há chamada ao ChatGPT em tempo de execução. A revisão de novos
anexos por imagem exige validação antes de qualquer aplicação tarifária.
