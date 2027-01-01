# Segurança e privacidade

Descreve o que o código da 5.108.0 faz. O modelo de ameaças resumido está em [SECURITY.md](../SECURITY.md).

## Que dados existem, onde estão e quem os vê

O Seeky não tem conta, telemetria nem servidor obrigatório. Os dados ficam no aparelho.

| Dados | Onde estão | Protecção | Como se apagam |
|---|---|---|---|
| Notas, pastas, lembretes, lixeira | Bases privadas da aplicação | Área privada do Android. O bloqueio é um controlo de acesso: o texto **não** está cifrado à parte | Lixeira, depois eliminação definitiva |
| Fotografias e gravações das notas | `notepad-media`, área privada | Idem | Com a nota; as que ficam sem uso saem ao fim de uma hora |
| Estudos, marcações, leitura | Bases privadas | Idem | Em cada ecrã |
| Índice dos ficheiros | Base privada | Só nomes, caminhos e texto de pesquisa; não inclui notas bloqueadas | Limpar dados da aplicação |
| Chaves de IA da pessoa | Cifradas (AES-GCM, AndroidKeyStore; DPAPI no Windows) | Não vão nas cópias | Definições da IA |
| Ligação ao computador | Chaves cifradas da mesma forma | Não vão nas cópias | Esquecer o aparelho |
| Cópias de segurança | Pasta escolhida pela pessoa | Cifradas se tiverem palavra-passe | Apagar o ficheiro |
| Registo de erros do Android | Preferências, 50 linhas | Sem caminhos, textos nem chaves | Limpar dados |
| Registo de erros do Windows | `%APPDATA%\Seeky\erros.txt`, 200 KB | Fica no computador; pode ter nomes de ficheiros | Apagar o ficheiro |

## Notas bloqueadas

`NoteVault` é o único caminho até ao texto das notas. Estudos, pesquisa, IA, exportação e sincronização recebem só que a nota existe
e está bloqueada. `tools/run_tests.py` falha se outra classe ler a tabela directamente. Uma nota bloqueada só sai do telemóvel dentro de uma
cópia com palavra-passe.

Limite: quem tiver acesso de raiz ao telemóvel, ou a uma cópia sem cifra da área privada, lê as notas (SEG-03, adiado).

## Cópias

Com palavra-passe: chave por Argon2id e conteúdo em AES-256-GCM, por blocos, com a biblioteca Bouncy Castle. Uma palavra-passe errada, um corte ou uma
alteração são detectados antes de se mexer nos dados. O Seeky não guarda a palavra-passe das cópias feitas à mão. A das cópias automáticas fica cifrada
pelo AndroidKeyStore. Sem palavra-passe, as notas bloqueadas ficam de fora e diz-se quantas.

## Ligação entre o telemóvel e o computador

ECDH com compromisso e um código de seis dígitos. Cada código serve uma tentativa e dura 5 minutos; há um emparelhamento de cada vez e, ao fim de
5 falhas, só continua quando a pessoa pede outro código. Depois disso, tudo vai cifrado e autenticado. O computador limita ligações por endereço,
tempo e tamanho antes de saber quem é. Falta uma revisão criptográfica independente.

## Actualizações

- **Android:** o APK tem de coincidir com o SHA-256 publicado e com o certificado instalado.
- **Windows:** `update.json` vem assinado (RSASSA-PSS, SHA-256). Confere-se a assinatura, a versão, o tamanho e o SHA-256. Não se aceita uma versão mais velha.
  A versão anterior fica guardada e volta se a nova não abrir. O programa não tem assinatura Authenticode: o Windows pode avisar que o autor é desconhecido.

## Permissões do Android

| Permissão | Quando se pede | Se for recusada |
|---|---|---|
| Acesso a todos os ficheiros | Ao abrir os ficheiros ou o Flash | Continuam os livros importados, as notas, a Bíblia e os estudos |
| Sobreposição no ecrã | Ao ligar o botão Flash | O Flash abre pelo mosaico ou pela aplicação |
| Microfone | Ao gravar uma nota de voz; ao ligar as barras de som | O resto funciona |
| Notificações | Ao usar leitura, lembretes ou temporizador | Sem avisos |
| Instalar aplicações | Ao actualizar o Seeky ou abrir um APK | Actualização à mão |
| Ignorar optimização de bateria | Só nas definições do Flash | O Android pode fechar o botão |
| Alarmes exactos | Lembretes | O lembrete pode atrasar |
| Biometria | Ao desbloquear | PIN, padrão ou palavra-passe do telemóvel |

Recusar e retirar cada uma num telemóvel real: **não executado** nesta versão.

## O que usa a Internet

Só a pedido da pessoa ou com a função ligada: procura de versões novas, Bíblias livres, letras de músicas, vozes online do Google e a IA com a chave da própria
pessoa (o texto escolhido é enviado ao fornecedor). A sincronização pela Internet e o serviço Seeky IA estão **desligados**
(`entrega/online.json` e `entrega/seeky-ia.json`).

## PDF

O PDF novo leva só as páginas escolhidas e não copia programas, scripts nem envio de formulários. **Apagar páginas não é remover informação
confidencial**: podem restar dados noutras partes do documento. O Seeky não tem uma função de remoção segura.

## Se algo correr mal

1. **Chave de assinatura exposta:** apagar os segredos no GitHub e não publicar mais nada com ela. No Windows, publicar uma versão que confie numa chave nova.
   No Android não há troca simples com este esquema de assinatura; exige planeamento próprio.
2. **Versão com defeito já publicada:** repor no `main` o `latest.json` e o `update.json` anteriores. Quem já instalou precisa de uma versão com número maior.
3. **Telemóvel perdido:** no computador, esquecer o aparelho. Mudar as chaves de IA junto do fornecedor.
4. **Vulnerabilidade comunicada:** seguir [SECURITY.md](../SECURITY.md).
