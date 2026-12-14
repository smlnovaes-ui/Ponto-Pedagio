# Infraestrutura local piloto (0.0.59)

Objetivo: OSRM (roteamento) + Nominatim (geocodificação) sobre dados públicos OpenStreetMap, sem cobrança por consulta. Computador, disco, internet, energia e manutenção continuam necessários.

## Ambiente
Windows com WSL2 e Docker compatível, ou Linux com Docker Compose. Avaliar RAM e SSD antes de importar. Começar com extrato regional que cubra toda a viagem; não usar um estado isolado para uma rota que atravessa fronteiras. Brasil completo: PBF de aproximadamente 2 GB, índices e processamento exigem espaço adicional e RAM, dimensionar em teste. Não assumir que 2 GB é espaço suficiente.

1. Obter extrato público em https://download.geofabrik.de/south-america/brazil.html e registrar região, data, hash SHA-256 e licença ODbL. Não usar extrato interno.
2. Copiar para infra/data/region.osm.pbf e executar dentro de WSL/Linux: sh infra/prepare.sh (a partir da raiz).
3. Aguardar importação e verificar docker compose logs dentro de infra.
4. Executar python3 infra/probe.py. Os pontos do teste são públicos e não representam atendimento.
5. Antes de acesso pelo Android, configurar endpoint HTTPS autenticado e autorizado, com certificado confiável, controle de acesso e limitação de requisições. Os serviços ficam restritos ao loopback por padrão; não abrir porta pública nem desabilitar TLS no app.
6. Validar endereços reais após autorização, verificar cobertura das rotas e cruzar com catálogos oficiais. Manter identificação e tarifas históricas independentes de OSM. Mapas atuais não comprovam trajetos históricos.

Não existe fallback automático para demos públicas. Não enviar extratos, placas ou informações do segurado ao serviço de mapas. Mostrar atribuição © OpenStreetMap contributors e cumprir ODbL. Não transmitir nem arquivar endereços desnecessariamente. Não atualizar base em funcionamento: preparar nova geração, testar, trocar e manter rollback. Fixar imagens por digest após homologação.

## Fontes
- OSRM: https://github.com/Project-OSRM/osrm-backend
- Nominatim: https://nominatim.org/release-docs/develop/admin/Installation/
- Imagem comunitária: https://github.com/mediagis/nominatim-docker
- Uso do serviço público: https://operations.osmfoundation.org/policies/nominatim/
- Dados: https://download.geofabrik.de/south-america/brazil/

## Evidência
Shell validado sintaticamente; três testes Python do verificador com respostas simuladas aprovados. Conexão real local recusada: Docker não disponível neste ambiente. Compose e importação não executados. Nenhuma homologação Android, rota ou tarifa real.

## Configuração do APK 0.0.66
Após homologação do serviço HTTPS, o mantenedor define URLs públicas do serviço autorizado (sem credenciais) nas variáveis de repositório GitHub Actions `PONTO_GEOCODER_URL` e `PONTO_ROUTER_URL`, ou nas variáveis de ambiente do Gradle local. Nunca usar a instância de demonstração pública para endereços do atendimento. Controle de acesso e proteção de dados no servidor são pré-requisitos. O aplicativo não exige esses campos durante o atendimento e não gera relatório quando faltam evidências. Configuração técnica alternativa pelo menu. A CI executa probe separado com referências públicas, sem dados de motoristas.

## Piloto Rio–Niterói (0.0.68)
Workflow `maps-pilot.yml`: ambiente descartável no GitHub Actions, extrato Geofabrik Sudeste recortado à região RJ, OSRM e Nominatim privados em loopback. O probe verifica geometria e geocodificação pública real, se a importação concluir. A execução não disponibiliza endpoint permanente ao S26; o runner será destruído. Não inserir endereços de clientes. Para produção, homologar host próprio (por exemplo PC do mantenedor), HTTPS, autenticação e limites. A hospedagem e conectividade ficam sob responsabilidade do mantenedor.
