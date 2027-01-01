// 5.108 (SEG-06): o intermediário da Seeky IA, com um cofre e uma Google de fingir. Nunca fala com a internet.
import assert from 'node:assert';
import worker from '../../server/seeky-ia/worker.js';

const sent = []; globalThis.fetch = async (url, init) => { sent.push({ url: String(url), body: JSON.parse(init.body) }); return new Response('{"candidates":[]}', { status: 200 }); };
const E = process.env; let answer = { keys: [{ slot: 0, key: 'A'.repeat(39) }] };
const stub = { fetch: async () => new Response(JSON.stringify(answer)) };
for (const name of ['take', 'result']) stub[name] = async () => answer;
const env = { VAULT: { idFromName: () => 'x', get: () => stub, getByName: () => stub }, COFRE: { idFromName: () => 'x', get: () => stub, getByName: () => stub } };
const call = (body, head = {}) => worker.fetch(new Request('https://x.invalid/v1beta/models/' + (E.MODEL || MODEL) + ':generateContent', { method: 'POST', duplex: 'half', headers: { 'X-Seeky-Install': 'a'.repeat(32), ...head }, body }), env);
import { readFileSync } from 'node:fs';
const source = readFileSync(new URL('../../server/seeky-ia/worker.js', import.meta.url), 'utf8'), MODEL = source.match(/gemini-[a-z0-9.\-]+/)[0];
const ask = (...parts) => JSON.stringify({ contents: [{ role: 'user', parts }] });

assert.equal((await call(ask({ text: 'olá' }))).status, 200); assert.equal(sent.at(-1).body.contents[0].parts[0].text, 'olá');
assert.equal((await call(ask({ inline_data: { mime_type: 'audio/aac', data: 'AAAA' } }))).status, 200);
const before = sent.length;
for (const bad of [{ fileData: { fileUri: 'https://interno.invalid/' } }, { file_data: { file_uri: 'gs://x' } }, { functionCall: { name: 'x' } }, { inline_data: { mime_type: 'text/html', data: 'AA' } }, {}]) assert.equal((await call(ask(bad))).status, 400, JSON.stringify(bad));
assert.equal((await call(ask({ text: 'x' }), { 'X-Seeky-Install': 'nada' })).status, 403);
// Sem tamanho anunciado: pára no limite, sem ler até ao fim.
let pulled = 0; const endless = new ReadableStream({ pull(c) { pulled++; c.enqueue(new Uint8Array(65536).fill(97)); } }); assert.equal((await call(endless)).status, 413); assert.ok(pulled < 40, 'leu de mais: ' + pulled);
answer = { limit: 'install' }; assert.equal((await call(ask({ text: 'x' }))).status, 429);
assert.equal(sent.length, before); console.log('SEEKY IA PASS');
