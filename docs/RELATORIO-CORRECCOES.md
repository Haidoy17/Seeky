# Relatório de correcções — 5.108.0

O estado de cada tarefa está em [PLANO-ACTUALIZACAO.md](PLANO-ACTUALIZACAO.md). Aqui fica o que mudou, por grupo de alterações.

| Grupo | Tarefas | O que mudou | Ficheiros principais |
|---|---|---|---|
| Notas bloqueadas | DADOS-01 | Um só caminho até ao texto das notas. `StudyStore` devolve uma nota bloqueada sem título, texto nem etiquetas e recusa alterá-la | `NoteVault`, `StudyStore`, `NotepadStore` |
| Cópias | DADOS-02, SEG-04 | Inventário único do que entra; estado das notas; cifra por palavra-passe; restauro numa só transacção; cópias antigas aceites | `BackupInventory`, `BackupCrypt`, `BackupPassword`, `WorkspaceBackup`, `BackupWork` |
| Actualizações do Windows | SEG-01, SEG-07 | Aviso assinado, descarga para o disco, instalação à parte e regresso à versão anterior | `UpdateManifest`, `DeskUpdates`, `tools/sign_update.py`, `publicar.yml` |
| Ligação ao computador | SEG-02, SEG-05 | Uma tentativa por código, 5 minutos, limites antes da autenticação | `SyncWire`, `SyncServer`, `SyncClient`, `DeskSync` |
| Páginas de PDF | PDF-01 a 11, PDF-16 | Resultado reaberto e conferido, originais protegidos, acções perigosas fora, tudo ou nada ao dividir, rascunho no Windows, aviso ao deixar páginas de fora | `PageWriter`, `PageDeck`, `PagesActivity`, `DeskPages` |
| Serviço de IA | SEG-06 | Corpo limitado enquanto se lê, campos conferidos. Continua desligado | `server/seeky-ia/worker.js` |
| Arquivos | SEG-07 | Espaço livre e crescimento anormal | `ArchiveFiles` |
| Bases do Windows | DADOS-03 | Colunas acrescentadas de forma verificada, falhas registadas | `DeskStore` |
| Falhas à vista | ARQ-02 | 43 gravações do Windows avisam quando falham; a limpeza de fotografias pára na dúvida; uma eliminação falhada na sincronização volta a tentar-se | `DeskMain`, `NotepadStore`, `PhoneSync` |
| Bloqueio do Seeky | BUILD-01 | Android 9 usa o ecrã do telemóvel; biometria com a permissão certa; PIN quando não há sensor | `Auth`, `LockActivity` |
| Compilação | BUILD-01, 04, 05, 06, 07, DEP-01 | Lint a bloquear, acções por *commit*, Gradle conferido, testes Android no CI, inventário conferido, três bibliotecas actualizadas | `.github/workflows`, `tools/sbom.py` |

## O que não mudou

Identidade `mz.bam.seeky.v51`, certificado, Java, SQLite, funcionamento sem Internet, idiomas e aspecto. Nenhum serviço online foi ligado.
