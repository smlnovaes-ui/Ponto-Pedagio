# Rotas locais gratuitas

O Ponto Rota usa o catálogo de pedágios do aplicativo e uma geometria de rota para pesquisar passagens. Este serviço privado fornece geocodificação e rotas com Valhalla e dados do OpenStreetMap. O aplicativo também inclui seis pares de cidades armazenados para consulta sem servidor.

## Preparar no Linux ou WSL

Requer Python 3.11 ou superior, acesso à internet durante a instalação, espaço em disco e memória para compilar o grafo. Para o extrato do Sudeste, reserve vários GB livres. O processamento pode demorar alguns minutos ou mais.

```bash
bash tools/free-routing/setup.sh
```

O script instala as dependências em ambiente virtual, baixa o extrato fixado de 16/12/2026 e verifica seu SHA-256. A compilação usa quatro threads por padrão. Para outro extrato OSM, informe o arquivo local e use um diretório novo.

```bash
PONTO_DATA="$HOME/.local/share/ponto-rota-novo" PONTO_PBF="/caminho/arquivo.osm.pbf" \
  PONTO_THREADS=4 bash tools/free-routing/setup.sh
```

A disponibilidade de endereços depende das etiquetas do OpenStreetMap. A busca usa cidade e UF, com endereço quando disponível. Nomes ambíguos ou endereços ausentes exigem outra referência. O extrato padrão cobre SP, RJ, MG e ES. Rotas que saiam da área do extrato podem ficar incompletas ou indisponíveis. Para cobertura nacional, prepare um extrato maior e dimensione os recursos.

## Usar com Android por USB

Inicie o servidor na mesma máquina onde o ADB está acessível.

```bash
"$HOME/.local/share/ponto-rota/venv/bin/python" tools/free-routing/server.py \
  "$HOME/.local/share/ponto-rota/graph"
adb devices
adb -s SERIAL_DO_APARELHO reverse tcp:8765 tcp:8765
```

No aplicativo, abra **Serviços de mapas (configuração técnica)** e toque em **Preencher USB**. Depois abra **Simular rota e pedágios**. Informe origem, destino e data. Escolha as alternativas da ida e da volta. Os pontos identificados podem ser abertos no aplicativo de mapas.

No Windows com WSL, execute o servidor no WSL e o ADB no Windows. Verifique se `http://127.0.0.1:8765/health` responde no Windows antes do encaminhamento. A conexão USB deve permanecer ativa para consultas ao servidor. O servidor escuta apenas no loopback. O encaminhamento pode precisar ser refeito após reconectar o aparelho.

## Consultas sem servidor

Os pares Lorena ↔ Santos, Belo Horizonte, São Paulo, Poços de Caldas, Juiz de Fora e Vitória incluem uma geometria local para cada sentido. São referências de cidade, sem escolha de endereço específico. Para regenerá-las após atualizar o grafo:

```bash
"$HOME/.local/share/ponto-rota/venv/bin/python" tools/free-routing/cache_routes.py \
  "$HOME/.local/share/ponto-rota/graph" app/src/main/assets/route-cache
```

## Limites e fontes

O traçado é uma sugestão calculada a partir dos dados do mapa. A identificação e os preços dependem do catálogo de praças, das regras por sentido e da vigência. O aplicativo sinaliza pendências e apresenta subtotal quando não pode confirmar o total. Free Flow exige localização e regra de cobrança verificadas. Confirme a rota e os valores com a concessionária quando houver lacunas.

Dados © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), sob ODbL. Extrato [Geofabrik](https://download.geofabrik.de/south-america/brazil/sudeste.html). Referências municipais [IBGE](https://servicodados.ibge.gov.br/api/v1/localidades/municipios). Motor [Valhalla](https://github.com/valhalla/valhalla). Ao distribuir bases derivadas, observe as obrigações de atribuição e compartilhamento da ODbL.
