# Plano de actualização e estado de cada tarefa

Origem: plano de auditoria da 5.107.0. Base: `2960b41` (5.107.0). Trabalho: 5.108.0, 1 de Janeiro de 2027.

Estados usados: `POR VERIFICAR`, `CONFIRMADO`, `EM IMPLEMENTAÇÃO`, `CORRIGIDO E TESTADO`, `CORRIGIDO MAS NÃO VALIDADO`,
`NÃO REPRODUZIDO`, `BLOQUEADO`, `ADIADO COM JUSTIFICAÇÃO`. «Testado» quer dizer testes automáticos, sem aparelhos reais.

**Esta versão não está pronta para distribuição comercial** segundo a secção 15 do plano: ver `RELEASE-CHECKLIST.md`.

## Versões

| Versão | O que leva |
|---|---|
| 5.108.0 | Segurança: notas, cópias, actualizações do Windows, emparelhamento, PDF, limites, CI |
| 5.109.0 | Estabilidade: DADOS-04, DADOS-05, PERF-02, UX-06 |
| 5.110.0 | Desempenho: PERF-01, PERF-03, PERF-04, PDF-12, PDF-13, UX-05 |
| 6.0.0 | Divisão em módulos: ARQ-01, ARQ-03, ARQ-04, UX-01 |

## Tarefas

| ID | Prioridade | Estado | Ficheiros | Testes | Limitação ou pendência |
|---|---|---|---|---|---|
| DADOS-01 | P0 | CORRIGIDO E TESTADO | NoteVault, NotepadStore, StudyStore, StudyHub, AiReference, LibrarySearch | Security5108Test; regra NOTE VAULT em tools/run_tests.py | O texto das notas está na base privada da aplicação sem cifra própria (ver SEG-03) |
| DADOS-02 | P0 | CORRIGIDO E TESTADO | WorkspaceBackup, BackupInventory, BackupWork, AutoBackup | Backup5108Test | media_library.db, letras, capas, pasta privada, chaves e emparelhamento ficam de fora, e a aplicação di-lo |
| SEG-01 | P0 | CORRIGIDO MAS NÃO VALIDADO | UpdateManifest, DeskUpdates, tools/sign_update.py, publicar.yml | sign_update_test.py, DeskUpdatesTest, --check-update no Windows do GitHub | Instalar e voltar atrás num Windows real: NÃO EXECUTADO |
| SEG-02 | P1 | CORRIGIDO E TESTADO | SyncWire, SyncServer, SyncClient, DeskSync | Link549Test, Link5108Test | Sem SPAKE2 nem revisão criptográfica independente |
| SEG-03 | P1 | ADIADO COM JUSTIFICAÇÃO | — | — | Cifrar as notas em repouso com o Keystore exige telemóveis reais: uma chave perdida seria perda de dados |
| SEG-04 | P1 | CORRIGIDO E TESTADO | BackupCrypt (Argon2id + AES-256-GCM, Bouncy Castle) | Backup5108Test | Quem esquecer a palavra-passe não recupera a cópia |
| SEG-05 | P1 | CORRIGIDO E TESTADO | SyncServer | Link5108Test | — |
| SEG-06 | P1 | CORRIGIDO E TESTADO | server/seeky-ia/worker.js | seeky-ia.test.mjs, seeky-ia-limites.test.mjs (simulado) | Serviço desligado. O identificador de instalação não é autenticação: decidir antes de activar |
| SEG-07 | P1 | CORRIGIDO E TESTADO | DeskUpdates, ArchiveFiles | Security5108Test, DeskUpdatesTest | — |
| SEG-08 | P1 | CORRIGIDO E TESTADO | tools/sbom.py, docs/DEPENDENCIAS.md | sbom.py --check | Procura automática de vulnerabilidades BLOQUEADA aqui (rede); feita à mão |
| DADOS-03 | P1 | CORRIGIDO E TESTADO | DeskStore.column, DeskStudies, DeskSync | DeskSelfTest (migração) | Só se acrescentam colunas; não há número de versão do esquema no Windows |
| DADOS-04 | P1 | CONFIRMADO | NotepadStore.cleanMedia, PhoneSync | Security5108Test (lixeira estragada) | Corrigidos dois casos reais de perda; o diário comum a várias bases fica para a 5.109 |
| DADOS-05 | P1 | CONFIRMADO | — | — | Nas notas ganha a alteração mais recente, pelo relógio de cada aparelho. Guardar a outra versão como cópia fica para a 5.109 |
| PDF-01 | P1 | CORRIGIDO E TESTADO | PageWriter.used (recursos partilhados) | Pages5108Test | Não é remoção confidencial: ver PDF-16 |
| PDF-02 | P1 | CORRIGIDO E TESTADO | PageWriter.harmless | Pages5108Test | — |
| PDF-03 | P1 | CORRIGIDO E TESTADO | PageWriter (página em branco, progresso) | Pages5108Test | — |
| PDF-04 | P1 | CORRIGIDO E TESTADO | PageWriter (formulários e XFA avisados) | Pages5108Test | — |
| PDF-05 | P1 | CORRIGIDO E TESTADO | DeskPages.original, PagesActivity.original | Pages5108Test, DeskPagesTest | — |
| PDF-06 | P1 | CORRIGIDO E TESTADO | PagesActivity (1 GB, espaço livre, cópia em disco) | Pages5108Test | Sem limite de tempo; pode cancelar-se |
| PDF-07 | P1 | CORRIGIDO E TESTADO | PageDeck (5000) | Pages5108Test | — |
| PDF-08 | P1 | CORRIGIDO E TESTADO | PageWriter (40 PDF), fotografias até 200 megapíxeis | Pages5108Test | Pico de memória não medido |
| PDF-09 | P1 | CORRIGIDO E TESTADO | PagesActivity, DeskPages.split (tudo ou nada) | Pages5108Test, DeskPagesTest | — |
| PDF-10 | P1 | CORRIGIDO E TESTADO | DeskPages (rascunho) | DeskPagesTest | No Android só volta enquanto o sistema guardar o ecrã |
| PDF-11 | P1 | CORRIGIDO E TESTADO | PageWriter.check | Pages5108Test, DeskPagesTest | Comparação visual só no corpus de teste |
| PDF-12 | P1/P2 | ADIADO COM JUSTIFICAÇÃO | — | — | 5.110 |
| PDF-13 | P2 | ADIADO COM JUSTIFICAÇÃO | — | — | Já existe compressão simples; qualidade configurável na 5.110 |
| PDF-14 | P3 | ADIADO COM JUSTIFICAÇÃO | — | — | Funcionalidade nova |
| PDF-15 | P3 | ADIADO COM JUSTIFICAÇÃO | — | — | Funcionalidade nova |
| PDF-16 | P1 | CORRIGIDO E TESTADO | PageDeck.SECRET, PagesActivity, DeskPages, notas da versão | Pages5108Test | Só o aviso. Remoção segura não existe |
| ARQ-01 | P2 | ADIADO COM JUSTIFICAÇÃO | — | — | 6.0 |
| ARQ-02 | P1/P2 | CORRIGIDO E TESTADO | DeskMain.lost, NotepadStore, PhoneSync | DeskSelfTest, Security5108Test | 43 gravações do Windows já não falham em silêncio. Restam capturas vazias de leitura e limpeza (298 Android, 129 Windows), não vistas uma a uma |
| ARQ-03 | P2 | ADIADO COM JUSTIFICAÇÃO | tools/run_tests.py compara os dois PageWriter | PAGE WRITER TWINS | 6.0 |
| ARQ-04 | P2 | ADIADO COM JUSTIFICAÇÃO | — | — | 6.0 |
| PERF-01 | P1 | CONFIRMADO | ArchiveFiles, PagesActivity, DeskPages, SyncServer, worker | Ver PDF-06, SEG-05, SEG-07 | Limites postos onde eram precisos por segurança; gestor central na 5.110 |
| PERF-02 | P1/P2 | CONFIRMADO | — | — | 33 new Thread no Android e 22 no Windows, contados; classificar na 5.109 |
| PERF-03 | P2 | ADIADO COM JUSTIFICAÇÃO | — | — | 5.110 |
| PERF-04 | P2 | BLOQUEADO | — | — | Precisa de aparelhos reais |
| PRIV-01 | P1 | CORRIGIDO E TESTADO | docs/SEGURANCA-E-PRIVACIDADE.md | Revisão do código | — |
| PRIV-02 | P1 | CONFIRMADO | AndroidManifest (USE_BIOMETRIC), SEGURANCA-E-PRIVACIDADE | Lint | Recusar e retirar cada permissão num telemóvel: NÃO EXECUTADO |
| PRIV-03 | P1 | CONFIRMADO | ArchiveFiles, PageWriter, SyncServer | Testes de ficheiros hostis | WebViews e Shizuku revistos só pela documentação existente |
| PRIV-04 | P1 | CORRIGIDO E TESTADO | AppDiagnostics, DiagnosticTrace | Revisão do código | O registo de erros do Windows fica no próprio computador e pode ter caminhos de ficheiros |
| PRIV-05 | P1 | BLOQUEADO | Testes sintéticos existentes | Security5108Test, Link5108Test | Auditoria independente por fazer |
| DEP-01 | P1 | CORRIGIDO E TESTADO | docs/sbom.cdx.json | sbom.py --check | Origem das bibliotecas do OCR conforme docs/DEPENDENCIAS_OCR.json |
| DEP-02 | P2 | CORRIGIDO E TESTADO | assets/licenses, THIRD_PARTY.md, sbom.cdx.json | sbom.py --check | — |
| DEP-03 | P2 | CONFIRMADO | README, build.gradle | — | Versões fixas; duas compilações iguais byte a byte não foram comparadas |
| UX-01 | P2 | ADIADO COM JUSTIFICAÇÃO | — | — | 6.0 |
| UX-02 | P2 | BLOQUEADO | — | — | Precisa de aparelhos reais |
| UX-03 | P2 | BLOQUEADO | — | — | Precisa de aparelhos reais |
| UX-04 | P2 | CONFIRMADO | Translations.java | — | Textos novos traduzidos; catálogo completo por rever |
| UX-05 | P2 | ADIADO COM JUSTIFICAÇÃO | — | — | 5.110 |
| UX-06 | P2 | ADIADO COM JUSTIFICAÇÃO | — | — | 5.109 |
| BUILD-01 | P1 | CORRIGIDO E TESTADO | app/build.gradle, lint-baseline.xml, android.yml | gradle lintDebug | 44 avisos antigos registados, analisados por tipo |
| BUILD-02 | P2 | ADIADO COM JUSTIFICAÇÃO | — | — | R8 só depois de testar em ARM real |
| BUILD-03 | P0/P1 | BLOQUEADO | Ver SEG-01 | — | Authenticode precisa de um certificado comprado |
| BUILD-04 | P2 | CORRIGIDO E TESTADO | gradle-wrapper.properties | A compilação no GitHub descarregou e conferiu o Gradle | — |
| BUILD-05 | P2 | CORRIGIDO E TESTADO | .github/workflows | CI | — |
| BUILD-06 | P1 | CORRIGIDO E TESTADO | android.yml (ecras), windows.yml | As três partes correm no GitHub | — |
| BUILD-07 | P1 | CORRIGIDO E TESTADO | sbom.py, sign_update.py, publicar.yml | run_tests.py | Aviso automático de vulnerabilidades por ligar |
| BUILD-08 | P1 | BLOQUEADO | — | — | Precisa de um telemóvel e de um Windows reais |
| BUILD-09 | P2 | CORRIGIDO E TESTADO | README.md | — | — |
| BUILD-10 | P1 | CORRIGIDO E TESTADO | entrega/online.json, entrega/seeky-ia.json | enabled: false nos dois | — |

## Módulos

A revisão própria de cada módulo só foi feita onde havia tarefas desta versão. Nos restantes, os testes automáticos
existentes passam, o que não substitui a revisão.

| ID | Módulo | Estado | Nota |
|---|---|---|---|
| MOD-01 | Gestor de ficheiros | CONFIRMADO | Extracção: SEG-07 |
| MOD-02 | Flash | CONFIRMADO | Notas bloqueadas: DADOS-01 |
| MOD-03 | Biblioteca | POR VERIFICAR | — |
| MOD-04 | Leitor PDF | POR VERIFICAR | — |
| MOD-05 | Leitor EPUB | POR VERIFICAR | — |
| MOD-06 | Word/DOCX | POR VERIFICAR | — |
| MOD-07 | Conversor | POR VERIFICAR | — |
| MOD-08 | Organizador PDF | CORRIGIDO E TESTADO | PDF-01 a PDF-11 |
| MOD-09 | Digitalizador | POR VERIFICAR | — |
| MOD-10 | OCR | POR VERIFICAR | — |
| MOD-11 | Editor fotográfico | POR VERIFICAR | — |
| MOD-12 | Bloco de notas | CORRIGIDO E TESTADO | DADOS-01, DADOS-02 |
| MOD-13 | Bíblia | POR VERIFICAR | — |
| MOD-14 | Estudos | CONFIRMADO | Notas bloqueadas: DADOS-01 |
| MOD-15 | Música e vídeo | POR VERIFICAR | — |
| MOD-16 | Leitura em voz alta | POR VERIFICAR | — |
| MOD-17 | Exportação de áudio | POR VERIFICAR | — |
| MOD-18 | Inteligência artificial | CONFIRMADO | SEG-06; chaves pessoais por rever |
| MOD-19 | Sincronização Wi-Fi | CORRIGIDO E TESTADO | SEG-02, SEG-05 |
| MOD-20 | Sincronização online | POR VERIFICAR | Desligada |
| MOD-21 | Backup | CORRIGIDO E TESTADO | DADOS-02, SEG-04 |
| MOD-22 | Actualização Android | POR VERIFICAR | Sem alterações |
| MOD-23 | Actualização Windows | CONFIRMADO | SEG-01; falta um Windows real |

## Garantia de qualidade

| ID | Área | Estado | Evidência |
|---|---|---|---|
| QA-01 | Segurança das notas | CORRIGIDO E TESTADO | Security5108Test, Backup5108Test |
| QA-02 | Backup | CORRIGIDO E TESTADO | Backup5108Test; disco cheio NÃO EXECUTADO |
| QA-03 | Actualizações | CORRIGIDO MAS NÃO VALIDADO | DeskUpdatesTest, sign_update_test; máquina real NÃO EXECUTADO |
| QA-04 | Sincronização | CORRIGIDO E TESTADO | Link5108Test, Link549Test; relógios errados por corrigir (DADOS-05) |
| QA-05 | IA e servidor | CORRIGIDO E TESTADO | Simulado |
| QA-06 | PDF | CORRIGIDO E TESTADO | Pages5108Test, DeskPagesTest |
| QA-07 | Arquivos | CORRIGIDO E TESTADO | Security5108Test |
| QA-08 | SQLite | CONFIRMADO | Migração testada; corrupção e interrupção NÃO EXECUTADO |
| QA-09 | Android | BLOQUEADO | Só API 33 simulada |
| QA-10 | Windows | BLOQUEADO | Só Linux e o Windows do GitHub |
| QA-11 | Acessibilidade | BLOQUEADO | Aparelhos |
| QA-12 | Desempenho | BLOQUEADO | Aparelhos |
| QA-13 | Regressão | CORRIGIDO E TESTADO | Todas as suites automáticas; sem aparelhos |
| QA-14 | Distribuição | POR VERIFICAR | Depois de o GitHub assinar |

## Decisões tomadas

Cada linha diz o que se decidiu, porquê, e o que custa se a decisão estiver errada.

1. **A chave de sempre assina também o aviso do Windows** (RSASSA-PSS com SHA-256 e um prefixo próprio). Evita um segundo segredo
   para guardar. Se a chave do Android se perder ou for roubada, perdem-se as duas. O programa já aceita Ed25519 para mudar mais tarde.
2. **O aviso assinado não tem prazo.** Um prazo deixaria sem actualizações quem passa meses sem Internet. Quem repetir um aviso antigo
   só consegue esconder uma versão nova; nunca instala uma mais velha.
3. **Cópia sem palavra-passe não leva notas bloqueadas.** Ao restaurar, as que estão no telemóvel ficam. Quem perder o telemóvel sem ter posto
   palavra-passe perde essas notas; a aplicação avisa e diz quantas ficam de fora.
4. **Cópias antigas: as notas sem estado conhecido voltam bloqueadas**, e a pessoa pode desmarcar. Custa desbloquear notas que eram abertas.
5. **A recuperação local**, na área privada da aplicação, leva as notas bloqueadas sem cifra. Está no mesmo sítio que as próprias notas.
6. **SEG-03 adiado** (cifrar as notas no telemóvel). Num telemóvel com a raiz desbloqueada, as notas lêem-se na base de dados.
7. **Restaurar uma cópia antiga e sincronizar a seguir** pode voltar a apagar uma nota que foi apagada no computador depois dessa cópia.
8. **O emparelhamento fica com o método actual** (ECDH com compromisso, confirmado dígito a dígito), sem biblioteca SPAKE2. Passa a haver uma tentativa por código,
   5 minutos por código, um emparelhamento de cada vez e paragem ao fim de 5 falhas. Falta uma revisão criptográfica independente.
9. **Migrações do Windows só acrescentam colunas** e são verificadas, sem número de versão nem cópia prévia da base.
10. **O PDF novo perde** as acções que não sejam ir para uma página, abrir um endereço da Internet, escrever um e-mail ou telefonar, e as anotações multimédia.
11. **Limites:** 40 PDF por documento, 1 GB por ficheiro no Android, 200 megapíxeis por fotografia, 5000 páginas.
12. **Serviço de IA:** o identificador é escolhido pelo telemóvel e não prova quem é. Há limites por endereço e por dia. Autenticação a sério antes de activar.
13. **Lint:** os 44 erros antigos ficam registados em `app/lint-baseline.xml`; são falsos ou sem efeito (ver `RELATORIO-TESTES.md`).
14. **Uma entrada ilegível na lixeira** impede a limpeza de fotografias sem uso até ser eliminada. Ocupa espaço, mas não apaga nada por engano.
