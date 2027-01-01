# Relatório de testes — 5.108.0

Data: 1 de Janeiro de 2027. Nada foi testado num telemóvel nem num computador com Windows de uma pessoa.

## Antes de mudar (5.107.0, `2960b41`)

| Ambiente | Comando | Resultado |
|---|---|---|
| Linux, JDK 21 | `python3 tools/run_tests.py` | PASSOU |
| Linux, Robolectric 4.14.1, API 33 | `tests/android_runtime/run.py` | PASSOU, 620 testes |
| Linux, JavaFX 21 | autoteste do Windows | PASSOU, 87 verificações |

## Depois

| Tarefas | Ambiente | Comando | Resultado |
|---|---|---|---|
| Núcleo, NOTE VAULT, PageWriter, assinatura, SBOM | Linux | `python3 tools/run_tests.py` | PASSOU |
| DADOS, SEG-02/04/05, PDF, regressão | Linux, Robolectric, API 33 | `tests/android_runtime/run.py` (três partes) | PASSOU, 650 testes |
| SEG-01, SEG-07, DADOS-03, PDF, ARQ-02 | Linux, JavaFX 21 | autoteste do Windows | PASSOU, 98 verificações |
| SEG-06 | Node, fornecedor simulado | `seeky-ia.test.mjs`, `seeky-ia-limites.test.mjs` | PASSOU |
| BUILD-01 | Gradle | `gradle lintDebug` | PASSOU: 0 erros novos, 44 antigos registados, 349 avisos |
| BUILD-04 | GitHub, Ubuntu | `./gradlew assembleDebug lintDebug` | PASSOU |
| Pacote do Windows, com o SQLite e o PDFBox novos | GitHub, Windows Server | workflow Windows | PASSOU |
| BUILD-06 | GitHub, Ubuntu | workflow Android, três partes | PASSOU |

## Erros do Lint

| Tipo | Quantos | Decisão |
|---|---|---|
| `NewApi` em `Auth` e `LockActivity` | 2 | Real: a aplicação fechava no Android 9. Corrigido |
| `MissingPermission` na biometria | 2 | Real: faltava a permissão. Corrigido |
| `NewApi` em `styles.xml` | 1 | O Android 8.0 ignora o atributo. Anotado |
| `ByteOrderMark` | 2 | Passou a escrever-se `\ufeff` |
| `WrongConstant` | 33 | Sem efeito: o valor é válido, mas escrito como número (1 em vez de `VERTICAL`). Registado |
| `ResourceType` | 9 | Falso: números próprios usados como identificadores. Registado |
| `MissingPermission` em `VoiceNotes` | 1 | Falso: a permissão é vista antes de chegar ali. Registado |
| `StartActivityAndCollapseDeprecated` | 1 | Falso: no Android 14 usa-se a forma nova. Registado |

## Falhas encontradas pelos testes novos

- Os códigos de emparelhamento revelavam um dígito binário por tentativa: corrigido antes de publicar.
- Um nome repetido no serviço de IA faria falhar todos os pedidos: apanhado pelo teste dos limites. O serviço está desligado.

## Não executado

| O quê | Porquê |
|---|---|
| Instalar a 5.108.0 por cima da 5.107.0 num telemóvel | Sem aparelho |
| Actualizar e recuperar num Windows 10 ou 11 real | Sem aparelho |
| ARM64 e ARMv7, OCR nativo, Bluetooth, chamadas, TalkBack, bateria, memória | Sem aparelho |
| Android 8, 9 e 14 ou mais recente | O Robolectric usado corre só a API 33 |
| Disco cheio a meio, corte de energia | Não simulado |
| Análise automática de vulnerabilidades | Rede bloqueada neste ambiente |
| Auditoria de segurança independente | Precisa de outra pessoa |
