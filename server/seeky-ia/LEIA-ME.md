# Seeky IA — serviço sem chave

Com este serviço, quem instala o Seeky (Android ou Windows) usa a Seeky IA **sem criar uma chave**.
As suas chaves do Google Gemini (até 9) ficam **só na sua conta do Cloudflare**, nunca dentro do APK nem do
instalador (de lá qualquer pessoa as conseguiria tirar e gastar).

## Pôr a funcionar (uma vez, também dá no telemóvel)

1. Toque no botão e entre (ou crie conta gratuita) no Cloudflare e no GitHub:

   [![Deploy to Cloudflare](https://deploy.workers.cloudflare.com/button)](https://deploy.workers.cloudflare.com/?url=https://github.com/Haidoy17/Seeky/tree/main/server/seeky-ia)

2. Em `PAINEL_SENHA`, invente uma palavra-passe com 12 ou mais caracteres. Publique.
3. O Cloudflare mostra o endereço, por exemplo `https://seeky-ia.<nome>.workers.dev`. Abra-o com `/painel` no fim,
   entre com a palavra-passe e cole as chaves. Cada uma é testada antes de ser guardada.
4. Em `entrega/seeky-ia.json`, no `main`:
   ```json
   { "enabled": true, "service": "https://seeky-ia.<nome>.workers.dev" }
   ```
   As aplicações lêem este ficheiro (no máximo de 12 em 12 horas) e passam a usar o serviço quando a pessoa não tem
   chave própria. Para desligar: `"enabled": false`.

Pelo computador, em vez do botão: `npx wrangler login`, `npx wrangler deploy` e `npx wrangler secret put PAINEL_SENHA`.

## Limites e custos

- Por omissão: 40 pedidos por aparelho, 120 por rede e 1000 no total por dia (`wrangler.toml`).
- Os pedidos são repartidos pelas chaves. Uma chave sem quota descansa e a seguinte responde.
- A Google conta a quota **por projecto, não por chave**: 9 chaves do mesmo projecto valem o mesmo que uma. Os termos
  das API da Google não permitem contornar os limites; para muitos utilizadores, o caminho certo é uma chave com
  facturação activa e um limite de gastos.
- Só passam pedidos de texto `generateContent` para os modelos em `MODELS`.
- Quem usa a sua própria chave continua a falar directamente com a Google.
