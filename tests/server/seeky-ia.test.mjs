// Testes do serviço Seeky IA (Cloudflare Worker) com o Google e o armazenamento simulados. Correr: node tests/server/seeky-ia.test.mjs
import worker, { Cofre } from '../../server/seeky-ia/worker.js';
let checks = 0; const ok = (v, n) => { if (!v) throw new Error('FALHOU: ' + n); checks++; console.log('PASS ' + n); };
const PASS = 'uma senha comprida é boa', K = n => 'AIzaSyTeste-' + String(n).repeat(24);
function service(vars = {}) {
  const data = new Map(); let writes = 0;
  const cofre = new Cofre({ storage: { get: async k => structuredClone(data.get(k)), put: async (k, v) => { writes++; data.set(k, structuredClone(v)); } } });
  const env = { PAINEL_SENHA: PASS, PER_INSTALL: '3', PER_IP: '5', PER_DAY: '100', MODELS: 'gemini-3.5-flash-lite,gemini-3.5-flash', ...vars, COFRE: { idFromName: n => n, get: () => ({ fetch: (u, i) => cofre.fetch(new Request(u, i)) }) } };
  return { env, data, writes: () => writes, panel: async (path, body = {}, pass = PASS, ip = '9.9.9.9') => { const r = await worker.fetch(new Request('https://x.workers.dev/painel/' + path, { method: 'POST', headers: { Authorization: 'Bearer ' + encodeURIComponent(pass), 'CF-Connecting-IP': ip }, body: JSON.stringify(body) }), env); return { status: r.status, text: await r.text() }; } };
}
let sent = [], answers = {}; const good = () => new Response('{"candidates":[{"content":{"parts":[{"text":"Olá"}]}}]}', { status: 200 });
globalThis.fetch = async (url, init) => { sent.push({ url, init }); const a = answers[init.headers['x-goog-api-key']]; return a ? new Response(a[1], { status: a[0] }) : good(); };
const used = () => sent.map(s => s.init.headers['x-goog-api-key']);
const install = '0123456789abcdef0123456789abcdef';
const req = (model, body, headers = {}) => new Request(`https://seeky-ia.exemplo.workers.dev/v1beta/models/${model}:generateContent`, { method: 'POST', headers: { 'X-Seeky-Install': install, 'CF-Connecting-IP': '1.2.3.4', ...headers }, body: JSON.stringify(body) });
const body = { contents: [{ role: 'user', parts: [{ text: 'Olá' }] }], systemInstruction: { parts: [{ text: 'És o Seeky' }] }, generationConfig: { temperature: 0.35, maxOutputTokens: 999999 }, tools: [{ codeExecution: {} }] };

let s = service(), r = await worker.fetch(req('gemini-3.5-flash-lite', body), s.env); ok(r.status === 503, 'without keys the service says so');
r = await s.panel('guardar', { slot: 0, key: K(1) }); ok(r.status === 200, 'a key is saved in the panel');
sent = []; let before = s.writes(); r = await worker.fetch(req('gemini-3.5-flash-lite', body), s.env);
ok(r.status === 200 && (await r.text()).includes('Olá'), 'a normal request is answered');
ok(s.writes() - before === 1, 'one write per request');
ok(used()[0] === K(1) && sent[0].url.endsWith('/gemini-3.5-flash-lite:generateContent') && !sent[0].url.includes('AIza'), 'the key goes only from the server to Google');
const forwarded = JSON.parse(sent[0].init.body);
ok(!forwarded.tools && forwarded.generationConfig.maxOutputTokens === 4096, 'tools are dropped and the answer size is capped');
r = await worker.fetch(req('gemini-9-ultra', body), s.env); ok(r.status === 404, 'a model that is not offered looks not found (the app tries the next)');
r = await worker.fetch(req('gemini-3.5-flash', body, { 'X-Seeky-Install': 'x' }), s.env); ok(r.status === 403, 'a request without the app id is refused');
r = await worker.fetch(new Request('https://x.workers.dev/v1beta/models/gemini-3.5-flash:generateContent', { method: 'POST', headers: { 'X-Seeky-Install': install }, body: 'x'.repeat(300000) }), s.env); ok(r.status === 413, 'a request that is too large is refused');
await worker.fetch(req('gemini-3.5-flash', body), s.env); await worker.fetch(req('gemini-3.5-flash', body), s.env);
r = await worker.fetch(req('gemini-3.5-flash', body), s.env); ok(r.status === 429 && (await r.text()).includes('limite diário deste aparelho'), 'the daily limit per device is enforced');

// 9 chaves: repartição, descanso e chave recusada
s = service({ PER_INSTALL: '1000', PER_IP: '1000', PER_DAY: '1000' });
for (let i = 0; i < 9; i++) await s.panel('guardar', { slot: i, key: K(i + 1) });
sent = []; for (let i = 0; i < 9; i++) await worker.fetch(req('gemini-3.5-flash', body), s.env);
ok(new Set(used()).size === 9 && sent.length === 9, 'nine requests use the nine keys');
answers = { [K(1)]: [429, '{"error":{"details":[{"quotaId":"GenerateRequestsPerDayPerProject"}]}}'], [K(2)]: [400, '{"error":{"details":[{"reason":"API_KEY_INVALID"}]}}'] };
sent = []; let fine = 0; for (let i = 0; i < 18; i++) fine += (await worker.fetch(req('gemini-3.5-flash', body), s.env)).status === 200;
ok(fine === 18, 'a key without quota or refused is skipped and the person gets the answer');
ok(used().filter(k => k === K(1)).length === 1 && used().filter(k => k === K(2)).length === 1, 'and it is not tried again while it rests');
let list = await s.panel('estado'); let slots = JSON.parse(list.text).slots;
ok(slots[0].state === 'rest' && slots[1].state === 'refused' && slots[2].state === 'ok', 'the panel shows the state of each key');
ok(!list.text.includes('AIza') && slots[8].end === '9999', 'the panel never gets the keys back');
answers[K(3)] = [400, '{"error":{"message":"texto inválido"}}']; sent = []; for (let i = 0; i < 7; i++) await worker.fetch(req('gemini-3.5-flash', body), s.env); ok(sent.length === 7, 'other Google errors go back without spending more keys');
answers = Object.fromEntries([...Array(9)].map((_, i) => [K(i + 1), [429, '{"error":{"details":[{"retryDelay":"30s"}]}}']]));
r = await worker.fetch(req('gemini-3.5-flash', body), s.env); sent = []; const again = await worker.fetch(req('gemini-3.5-flash', body), s.env); ok(r.status === 429 && again.status === 429 && sent.length === 0, 'with every key resting Google is not asked');

// Painel
answers = { [K('a')]: [403, '{}'], [K('b')]: [429, '{}'] }; s = service();
ok((await s.panel('guardar', { slot: 0, key: K('a') })).status === 400 && !JSON.parse((await s.panel('estado')).text).slots[0], 'a key refused by Google is not saved');
ok((await s.panel('guardar', { slot: 0, key: K('b') })).text.includes('sem quota') && JSON.parse((await s.panel('estado')).text).slots[0].state === 'rest', 'a valid key without quota is saved');
ok((await s.panel('guardar', { slot: 1, key: K('b') })).status === 409, 'the same key twice is refused');
ok((await s.panel('guardar', { slot: 9, key: K('c') })).status === 400 && (await s.panel('guardar', { slot: 1, key: 'curta' })).status === 400, 'wrong slot or text is refused');
await s.panel('remover', { slot: 0 }); ok(!JSON.parse((await s.panel('estado')).text).slots[0], 'a key can be removed');
for (let i = 0; i < 10; i++) r = await s.panel('estado', {}, 'errada', '6.6.6.6'); ok(r.status === 401, 'a wrong password is refused');
ok((await s.panel('estado', {}, PASS, '6.6.6.6')).status === 429 && (await s.panel('estado')).status === 200, 'ten failures block that address for an hour, not the others');
ok((await service({ PAINEL_SENHA: '' }).panel('estado', {}, '')).status === 503 && (await service({ PAINEL_SENHA: 'curta' }).panel('estado', {}, 'curta')).status === 503, 'the panel stays closed without a long password');
r = await worker.fetch(new Request('https://x.workers.dev/painel'), s.env); ok(r.status === 200 && r.headers.get('content-security-policy').includes("frame-ancestors 'none'"), 'the panel page opens');
r = await worker.fetch(new Request('https://x.workers.dev/', { method: 'GET' }), s.env); ok(r.status === 200, 'the service says it is up');
console.log('SeekyIaWorkerTest: ' + checks + ' checks');
