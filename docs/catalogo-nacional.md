# Catálogo nacional de pedágios — Ponto Rota

## Objetivo

O catálogo é nacional e independente de qualquer rota de teste. Cada atualização gera uma cópia local
versionada, com fontes, hash de integridade e relatório de qualidade.

## Ordem de fontes

1. Órgão regulador competente e atos tarifários oficiais.
2. Página oficial da concessionária.
3. Cadastro oficial de praças e pórticos.
4. Fontes auxiliares, usadas para descoberta e comparação; nunca como única confirmação para PDF.

A ANTT é a fonte-base das concessões federais e dos pórticos Free Flow. As fontes estaduais entram
como conectores próprios, com UF, URL, vigência e responsável claramente registrados.

## Fluxo de atualização

1. Baixar cada fonte por HTTPS e registrar seu hash.
2. Guardar o conteúdo bruto no processo de importação e normalizar campos.
3. Conciliar registros por rodovia, UF, km, município e sentido.
4. Não fundir automaticamente registros ambíguos: eles viram possível duplicidade.
5. Validar coordenadas, tarifas de automóvel, vigência, Free Flow e cobertura por UF.
6. Gerar snapshot e manifesto. O app só substitui a cópia anterior após a validação.
7. Rodar rotas de regressão variadas; uma rota de usuário serve como teste, não como exceção.

## Regras de segurança para cálculo

- Praça física sem tarifa atual: não entra em total final.
- Praça/pórtico sem coordenada: permanece no catálogo, mas não prova passagem.
- Free Flow é registrado separadamente; só entra no total quando a regra de entrada/saída estiver resolvida.
- Possível duplicidade impede PDF final até a revisão.
- Rota sem qualquer ponto de cobrança identificado é marcada como cobertura inconclusiva, e não como R$ 0,00.

## Inclusão de uma nova fonte estadual

O conector deve informar: UF, regulador, URL oficial, formato, campos de praça/rodovia/km/tarifa,
data de vigência e coordenadas. A fonte entra primeiro em homologação; só depois alimenta o snapshot
publicado para os aparelhos.

Não criar rotas especiais, totais manuais ou exceções por cidade.
