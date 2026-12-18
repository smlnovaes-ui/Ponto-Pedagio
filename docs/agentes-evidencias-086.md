# Desenvolvimento dos agentes 0.0.86

## Conciliação de atos

O pesquisador segue referências explícitas de retificação ARTESP para o ato original, inclusive em cadeias. O período precisa coincidir. Atos concorrentes com preços diferentes, referências ausentes e ciclos deixam os registros afetados pendentes. A gravação só substitui uma revisão anterior quando há vínculo explícito de precedência. Uma mudança no mesmo endereço sem retificação comprovada permanece em conflito.

## Leitura de PDF

O leitor de atos ANTT aceita também linhas de duas colunas com espaçamento preservado pelo extrator de PDF, quando o cabeçalho identifica praça, categoria 1 e tarifa integral. Colunas extras, ausência de cabeçalho e praças repetidas não autorizam uma tarifa. A aplicação ainda exige a correspondência de identidade e vigência no catálogo.

## Trechos parciais

Na simulação da Dutra, é possível informar limites em metros após o tipo de dia, por exemplo `SP2@2026-12-18T08:00@UTIL@216000@220000`. O sentido e os limites são validados. A proporção produz apenas uma estimativa, mantida fora do total confirmado até a comprovação dos acessos.

## Limites

A leitura cobre formatos específicos. A confirmação automática de pista, acessos e passagem efetiva em todos os pórticos de SP, RJ e MG continua pendente. As coordenadas aproximadas existentes não comprovam a pista utilizada. Regras de horários e categorias continuam restritas aos escopos implementados. A homologação independente das 50 rotas reais permanece pendente.

## Testes

Execute `sh core/test.sh`. A suíte inclui cadeias de retificação, conflitos, ciclos, tabelas PDF ambíguas e trechos parciais. O workflow Android compila o APK e verifica sua assinatura.
