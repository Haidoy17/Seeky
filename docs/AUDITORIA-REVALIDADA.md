# Auditoria revalidada

Cada constatação do plano foi procurada no código da 5.107.0 (`2960b41`) antes de se mudar alguma coisa.

## Confirmadas e corrigidas na 5.108.0

| ID | O que se encontrou | Gravidade | Consequência |
|---|---|---|---|
| DADOS-01 | `StudyStore` lia a tabela `notes` sem ver se a nota estava bloqueada | Alta | O texto aparecia nos Estudos, na pesquisa e nos pedidos à IA |
| DADOS-02 | A cópia levava a tabela das notas mas não a base do bloco de notas | Alta | Uma nota bloqueada voltava aberta; perdiam-se pastas vazias, cores, lembretes e lixeira |
| SEG-01 | O Windows confiava num ficheiro com o SHA-256 servido do mesmo sítio que o pacote | Alta | Quem controlasse esse sítio podia trocar os dois |
| SEG-02 | Cada código errado revelava um dígito binário do código certo, e o mesmo código servia cinco vezes | Alta | Cerca de 0,6 % de hipóteses por código, em vez de uma num milhão |
| SEG-04 | A cópia era um ZIP sem cifra | Alta | Quem tivesse o ficheiro lia tudo |
| SEG-05 | Um processo por ligação, sem limite, e mensagens grandes antes de saber quem ligava | Média | Um aparelho na rede podia esgotar o computador |
| SEG-06 | O corpo do pedido era lido inteiro antes de se medir | Média | Serviço desligado: sem efeito até hoje |
| SEG-07 | A descarga ficava em memória; os arquivos não olhavam ao espaço livre nem ao crescimento | Média | Falta de memória, telemóvel cheio |
| DADOS-03 | Colunas acrescentadas dentro de capturas vazias | Média | Uma migração falhada passava despercebida |
| PDF-01 a PDF-11 | Confirmadas, com duas notas: o Android já guardava o estado do ecrã (PDF-10), e a página em branco só tinha o tamanho errado quando não havia aviso de progresso (PDF-03) | Média | PDF incompletos, originais substituídos, acções perigosas copiadas |
| ARQ-02 | 43 gravações do Windows falhavam sem dizer nada; uma entrada estragada na lixeira levava à eliminação de fotografias | Alta (fotografias), média | Perda silenciosa |
| BUILD-01, 05, 06, 09 | Lint sem efeito, acções do GitHub por etiqueta, testes Android fora do CI, README da 5.19.0 | Média | Regressões por apanhar |

## Encontradas durante o trabalho, fora do plano

- **Android 9:** pedir o PIN pelo `BiometricPrompt` chamava uma função que só existe no Android 10. A aplicação fechava.
  Deduzido do código e do Lint; não foi reproduzido num Android 9.
- **`USE_BIOMETRIC` em falta** no manifesto: o pedido de impressão digital era recusado e caía sempre no PIN.
  Também deduzido do código.
- **Limpeza de fotografias:** com mais de 10 000 notas com imagens, as das notas que sobravam do limite eram tratadas como sem uso.

## Confirmadas e por corrigir

DADOS-04, DADOS-05, PERF-01, PERF-02, PRIV-02, PRIV-03 e os adiamentos estão em `PLANO-ACTUALIZACAO.md`, com o motivo.

## Recontagens

| O que se contou | Plano | 5.107.0 | 5.108.0 |
|---|---|---|---|
| Capturas vazias, Android | 297 | 295 | 298 |
| Capturas vazias, Windows | 177 | 177 | 129 |
| `new Thread`, Android / Windows | 34 / 22 | 33 / 22 | 33 / 22 |

As três capturas a mais no Android são de limpeza, em código novo.
