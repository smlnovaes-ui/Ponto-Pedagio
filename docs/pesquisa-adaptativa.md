# Pesquisa de pedágios por trecho

A simulação usa o catálogo local para identificar candidatos em cada sentido.
Em segundo plano, a pesquisa consulta a identidade da praça, rodovia, UF,
quilômetro e data. As consultas mudam quando uma fonte falha. As fontes
governamentais podem indicar o site oficial da concessionária. Resultados de
busca são apenas indicações até a leitura do documento.

O leitor aceita linhas com identidade e tarifa integral explícitas e tabelas
com cabeçalhos reconhecidos. Valores de categoria diferente, desconto e
vigência incompatível são descartados. Fontes com valores diferentes ficam
em conflito. A pesquisa por rodovia também procura tabelas oficiais de
localização para sinalizar pontos ausentes do catálogo. Esses pontos ainda
precisam de validação geográfica e de sentido.

Configure em Menu → Pesquisa de jurisdição um servidor SearXNG com JSON para
busca aberta. Sem servidor, a consulta usa as fontes governamentais já
cadastradas. Apenas rodovia, UF, km, nome da praça e data são utilizados nas
consultas. A busca aberta depende da disponibilidade do servidor e das fontes.
A pesquisa pode ser encerrada ao fechar a janela da rota.

As informações encontradas ficam visíveis na simulação. O total continua
sujeito às regras existentes do motor. Uma coincidência entre fontes não
comprova passagem, sentido, faixa ou regra Free Flow. Formatos não reconhecidos
permanecem pendentes de revisão. Não há garantia de cobertura de todas as
praças ou de todos os documentos.

Os testes do núcleo incluem pesquisa com falha de fonte, divergência,
vigência, categoria, leitura de tabela e descoberta de localização.
