# Sincronizar pela Internet

Entre um telemóvel e um computador já ligados pelo código. Está desligada enquanto `entrega/online.json` tiver
`"enabled": false`; nesse caso a opção nem aparece nas aplicações.

## Como funciona

- Cada par tem uma caixa. O nome, o segredo e as chaves saem do segredo do emparelhamento (HKDF-SHA256), que nunca sai
  dos dois aparelhos. O servidor guarda só o resumo SHA-256 do segredo da caixa.
- Cada aparelho deixa o seu estado (notas, marcações, estudos, leitura) comprimido e cifrado com AES-256-GCM, com uma
  chave por sentido. O outro vai buscá-lo, junta-o como na rede Wi-Fi e deixa o seu.
- As imagens das notas vão à parte, com outra chave e nomes que não se conseguem ligar aos originais.
- Livros, música e ficheiros não passam por aqui. As notas bloqueadas nunca saem do telemóvel.
- O servidor vê o tamanho dos blocos, a hora e o endereço de Internet de quem pede. Ao criar uma caixa guarda um resumo
  do endereço durante cerca de dois dias, para travar abusos.
- Desligar a opção, ou desligar o aparelho, apaga tudo o que a caixa tinha. Caixas sem uso há 90 dias são apagadas quando se cria outra.

## Limites

6 MB por bloco, 25 MB por caixa, 400 MB no total, 100 caixas novas por dia e por endereço.

## Ligar o servidor

1. Num projecto Supabase activo, correr `backend/online.sql` e ver os avisos de segurança.
2. Escrever em `entrega/online.json` o endereço (`https://….supabase.co`) e a chave **publicável** (`sb_publishable_…`), com
   `"enabled": true`. Nunca uma chave secreta: as aplicações recusam-na.
3. As aplicações lêem o ficheiro, no máximo, de 12 em 12 horas; não é preciso uma versão nova.

O plano gratuito do Supabase põe em pausa os projectos com pouco uso durante uma semana.
