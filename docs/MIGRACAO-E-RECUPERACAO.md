# Migração e recuperação

## Actualizar

| De | Para | O que acontece |
|---|---|---|
| Android 5.107.0 e anteriores | 5.108.0 | A mesma aplicação (`mz.bam.seeky.v51`) e o mesmo certificado. As bases ficam onde estão; não há conversão |
| Windows 5.107.0 e anteriores | 5.108.0 | A passagem é feita pelo programa **antigo**, que só confere o SHA-256. Da 5.108.0 em diante confere-se a assinatura |

No Windows, as colunas que faltem são acrescentadas ao abrir, e uma falha fica registada em `erros.txt`. Não se apaga nem se reescreve nenhuma tabela.

## Cópias

| Formato | Lê-se na 5.108.0 | Notas |
|---|---|---|
| ZIP da 5.107.0 e anteriores | Sim | Não diz que notas estavam bloqueadas: voltam bloqueadas, salvo se a pessoa disser o contrário |
| 5.108.0 sem palavra-passe | Sim | Leva pastas, cores, lembretes e lixeira; não leva notas bloqueadas |
| 5.108.0 com palavra-passe | Sim | Leva tudo. Versões anteriores não a abrem |

Não entram: índice da música, letras e capas, pasta privada, chaves, palavras-passe e ligação ao computador.

Antes de restaurar, o Seeky confere a cópia inteira e guarda uma recuperação do que estava no telemóvel. Se a troca das bases falhar, nada muda. Se falharem as
partes que vêm depois (preferências, fotografias das notas), diz o que faltou e tenta de novo ao abrir.

## Voltar atrás

- **Windows:** se a versão nova não abrir, volta a anterior sozinha.
- **Android:** o sistema não instala uma versão mais velha por cima. É preciso desinstalar, e isso **apaga os dados**: faça antes uma cópia completa com palavra-passe
  e lembre-se de que a versão antiga não a abre.

## Limites conhecidos

- Restaurar uma cópia antiga e sincronizar a seguir pode voltar a apagar uma nota apagada depois dessa cópia.
- Se a mesma nota mudar nos dois aparelhos antes de se sincronizarem, fica a alteração mais recente segundo os relógios (DADOS-05).
- Não foram ensaiados um disco cheio a meio nem um corte de energia em aparelhos reais.
