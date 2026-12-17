# Teste local do Google Routes

O menu **Google Routes · teste local** consulta o Google Routes em dois sentidos. Mostra distância, duração e estimativa de pedágio por sentido, quando a API retorna esse valor. O botão Google Maps abre uma nova consulta de direções no Maps. O trajeto exibido pelo Maps pode diferir da consulta da API.

A chave permanece no computador. Use uma chave nova e restrita à Routes API. Não a inclua no APK, no Git ou em mensagens. A chave de demonstração serve para protótipos e a documentação não confirma explicitamente o suporte a TOLLS. Verifique a resposta real antes de considerar o teste aprovado. Solicitações com pedágios podem ter preço superior em contas com faturamento.

## Executar com Android por USB

Com Python 3.11 ou superior e ADB instalados, na raiz do projeto

```bash
python3 tools/google-routes/server.py
```

O programa solicita a chave com entrada oculta. Em outro terminal

```bash
adb devices
adb -s SERIAL_DO_APARELHO reverse tcp:8766 tcp:8766
```

Abra o aplicativo, selecione **Google Routes · teste local** e informe origem e destino. O telefone precisa manter a conexão USB. O servidor escuta somente em 127.0.0.1. Para encerrar, pressione Ctrl+C no terminal do servidor e remova o encaminhamento com `adb -s SERIAL_DO_APARELHO reverse --remove tcp:8766`.

Esta é uma integração de protótipo separada da simulação pelo catálogo próprio. A resposta não fornece a lista de praças individuais ou suas coordenadas. Nenhum preço ausente é convertido em zero. Para distribuição, seria necessário um servidor autenticado e protegido por HTTPS e revisar os termos do Google Maps. Os dados do Google não são gravados no catálogo.

Documentação oficial

- https://developers.google.com/maps/documentation/routes/calculate_toll_fees
- https://developers.google.com/maps/api-security-best-practices
- https://developers.google.com/maps/documentation/routes/policies
