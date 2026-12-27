// A página /painel: 9 espaços para as chaves. A palavra-passe fica só na memória da página.
const HTML = nonce => `<!doctype html><html lang="pt"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="robots" content="noindex"><title>Seeky IA · Chaves</title>
<style nonce="${nonce}">
:root{color-scheme:light dark;--bg:#f4f6f7;--ink:#17242b;--soft:#5a6a72;--line:#d5dde0;--field:#fff;--accent:#0b7a75;--on:#fff;--bad:#b3261e;--wait:#8a5a00}
@media(prefers-color-scheme:dark){:root{--bg:#10181c;--ink:#e8eef0;--soft:#9fb0b7;--line:#2b3a41;--field:#182328;--accent:#5fd0c5;--on:#06201e;--bad:#ff9d94;--wait:#f0c069}}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--ink);font:16px/1.5 system-ui,sans-serif}main{max-width:620px;margin:0 auto;padding:28px 18px 60px}
h1{font-size:24px;margin:0 0 6px}p{margin:0 0 14px;color:var(--soft)}label{font-weight:600;white-space:nowrap}
input{width:100%;min-width:0;height:46px;padding:0 14px;border:1px solid var(--line);border-radius:12px;background:var(--field);color:var(--ink);font:inherit}
button{height:46px;padding:0 18px;border:0;border-radius:23px;background:var(--accent);color:var(--on);font:600 15px system-ui,sans-serif;cursor:pointer}button.plain{background:none;color:var(--accent);padding:0 10px}button:disabled{opacity:.5}
:focus-visible{outline:2px solid var(--accent);outline-offset:2px}
.row{display:flex;gap:8px;margin-top:8px}.slot{padding:16px 0;border-top:1px solid var(--line)}.head{display:flex;justify-content:space-between;gap:12px}.state{color:var(--soft);text-align:right}.ok{color:var(--accent)}.bad{color:var(--bad)}.wait{color:var(--wait)}.note{margin:6px 0 0;font-size:14px;min-height:21px}[hidden]{display:none!important}
</style></head><body><main>
<h1>Chaves da Seeky IA</h1>
<form id="login"><p>Entre com a palavra-passe que escolheu ao criar o serviço.</p><label for="pass">Palavra-passe</label><div class="row"><input id="pass" type="password" autocomplete="current-password" required><button>Entrar</button></div><p class="note bad" id="wrong" role="alert"></p></form>
<section id="panel" hidden><p id="use"></p><p>Cole até 9 chaves do Google AI Studio. A quota da Google é contada por projecto: chaves do mesmo projecto partilham a mesma quota.</p><div id="slots"></div></section>
</main><script nonce="${nonce}">
const $=id=>document.getElementById(id);let pass='';
async function ask(path,body){const r=await fetch('/painel/'+path,{method:'POST',headers:{Authorization:'Bearer '+encodeURIComponent(pass)},body:JSON.stringify(body||{})});const j=await r.json();if(!r.ok)throw new Error(j.error&&j.error.message||'Erro '+r.status);return j}
function el(tag,cls,text){const e=document.createElement(tag);if(cls)e.className=cls;if(text)e.textContent=text;return e}
const STATES={ok:['Pronta','ok'],rest:['Sem quota agora','wait'],refused:['Recusada pela Google','bad']};
async function show(at,message,bad){const s=await ask('estado');$('use').textContent='Hoje: '+s.today.total+(s.today.total===1?' pedido de ':' pedidos de ')+s.today.installs+(s.today.installs===1?' aparelho.':' aparelhos.');const box=$('slots');box.replaceChildren();
s.slots.forEach((k,i)=>{const d=el('div','slot'),h=el('div','head'),l=el('label','','Chave '+(i+1));l.htmlFor='k'+i;const st=k?STATES[k.state]:['Vazio',''];h.append(l,el('span','state '+st[1],(k?'…'+k.end+' · ':'')+st[0]));
const f=el('form','row'),inp=el('input');inp.id='k'+i;inp.type='password';inp.autocomplete='off';inp.spellcheck=false;inp.placeholder=k?'Colar outra para trocar':'Colar a chave';const b=el('button','','Guardar');f.append(inp,b);
const n=el('p','note '+(bad?'bad':'ok'),i===at?message:'');n.setAttribute('role','status');
const act=async(path,body)=>{d.querySelectorAll('button').forEach(x=>x.disabled=true);n.className='note';n.textContent='Um momento…';try{const r=await ask(path,body);await show(i,r.message||'Chave removida.')}catch(e){n.className='note bad';n.textContent=e.message;d.querySelectorAll('button').forEach(x=>x.disabled=false)}};
f.onsubmit=e=>{e.preventDefault();if(inp.value.trim())act('guardar',{slot:i,key:inp.value.trim()});else inp.focus()};d.append(h,f);
if(k){const t=el('button','plain','Testar'),r=el('button','plain','Remover');t.type=r.type='button';t.onclick=()=>act('testar',{slot:i});r.onclick=()=>{if(confirm('Remover a chave '+(i+1)+'?'))act('remover',{slot:i})};const a=el('div');a.append(t,r);d.append(a)}
d.append(n);box.append(d)})}
$('login').onsubmit=async e=>{e.preventDefault();pass=$('pass').value;$('wrong').textContent='';try{await show();$('login').hidden=true;$('panel').hidden=false;$('pass').value=''}catch(x){$('wrong').textContent=x.message}};
</script></body></html>`;

export function page() {
  const nonce = btoa(String.fromCharCode(...crypto.getRandomValues(new Uint8Array(16))));
  return new Response(HTML(nonce), { headers: { 'content-type': 'text/html; charset=utf-8', 'cache-control': 'no-store', 'referrer-policy': 'no-referrer', 'x-content-type-options': 'nosniff',
    'content-security-policy': `default-src 'none'; style-src 'nonce-${nonce}'; script-src 'nonce-${nonce}'; connect-src 'self'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'` } });
}
