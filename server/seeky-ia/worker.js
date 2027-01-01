// Seeky IA — serviço sem chave para as aplicações Seeky (Android e Windows).
// Guarda até 9 chaves do Google Gemini (postas em /painel, com palavra-passe) e reencaminha só pedidos
// generateContent, com modelos permitidos, tamanho limitado e limites diários por instalação, por endereço e no total.
import { page } from './painel.js';

const MAX_BODY = 200_000;          // caracteres de JSON por pedido (texto; sem áudio grande)
const MAX_OUTPUT = 4096;           // tokens de resposta no máximo

function reply(obj, status = 200) {
  return new Response(JSON.stringify(obj), { status, headers: { 'content-type': 'application/json; charset=utf-8', 'cache-control': 'no-store' } });
}
function error(code, status, message) { return reply({ error: { code, status, message } }, code); }

const SLOTS = 9;
const MIN_PASSWORD = 12, MAX_FAILURES = 10, HOUR = 3600_000;
const validKey = k => typeof k === 'string' && /^[A-Za-z0-9._\-]{20,200}$/.test(k);

/**
 * Um só objecto guarda as chaves e as contagens do dia (o KV gratuito só deixa gravar 1000 vezes por dia).
 * Só o Worker fala com ele; as chaves nunca voltam ao painel, só os últimos 4 caracteres.
 */
export class Cofre {
  constructor(state) { this.storage = state.storage; }
  async fetch(request) {
    const { op, ...data } = await request.json();
    if (!['take', 'result', 'list', 'save', 'reveal', 'failures', 'failed'].includes(op)) return reply({}, 404);
    return reply(await this[op](data) ?? {});
  }
  async keys() { return (await this.storage.get('keys')) || Array(SLOTS).fill(null); }
  /** Conta o pedido (as três contagens numa só gravação) e devolve as chaves a tentar, começando cada vez numa diferente. */
  async take({ day, model, install, ip, limits, now }) {
    let use = await this.storage.get('use');
    if (!use || use.day !== day) use = { day, total: 0, ips: {}, installs: {} };
    if (use.total >= limits.total) return { limit: 'total' };
    if ((use.ips[ip] || 0) >= limits.ip) return { limit: 'ip' };
    if ((use.installs[install] || 0) >= limits.install) return { limit: 'install' };
    const keys = await this.keys(), filled = keys.map((k, slot) => k && { slot, key: k.key, rest: Math.max(k.rest?.[model] || 0, k.refused || 0) }).filter(Boolean);
    if (!filled.length) return { limit: 'none' };
    const ready = filled.filter(k => k.rest <= now);
    if (!ready.length) return { limit: 'rest' };
    const start = use.total % ready.length;
    use.total++; use.ips[ip] = (use.ips[ip] || 0) + 1; use.installs[install] = (use.installs[install] || 0) + 1;
    await this.storage.put('use', use);
    return { keys: [...ready.slice(start), ...ready.slice(0, start)].map(({ slot, key }) => ({ slot, key })) };
  }
  /** Uma chave sem quota descansa neste modelo; uma recusada pela Google fica marcada no painel. */
  async result({ slot, key, model, refused, until }) {
    const keys = await this.keys(), k = keys[slot];
    if (!k || k.key !== key) return; // foi trocada entretanto
    if (refused) k.refused = until; else k.rest = { ...k.rest, [model]: until };
    await this.storage.put('keys', keys);
  }
  async list({ day, now }) {
    const use = await this.storage.get('use');
    return { today: use && use.day === day ? { total: use.total, installs: Object.keys(use.installs).length } : { total: 0, installs: 0 },
      slots: (await this.keys()).map(k => k && { end: k.key.slice(-4), state: k.refused > now ? 'refused' : Object.values(k.rest || {}).some(t => t > now) ? 'rest' : 'ok' }) };
  }
  async save({ slot, key }) {
    const keys = await this.keys();
    if (key && keys.some((k, i) => k && i !== slot && k.key === key)) return { duplicate: true };
    keys[slot] = key ? { key } : null; await this.storage.put('keys', keys); return { ok: true };
  }
  async reveal({ slot }) { return { key: (await this.keys())[slot]?.key || '' }; }
  /** Tentativas falhadas de entrar no painel, por endereço, na última hora. */
  async failures({ ip, now }) { const f = ((await this.storage.get('failures')) || {})[ip]; return { blocked: !!f && f.until > now && f.n >= MAX_FAILURES }; }
  async failed({ ip, now }) {
    const all = Object.fromEntries(Object.entries((await this.storage.get('failures')) || {}).filter(([, f]) => f.until > now));
    all[ip] = { n: (all[ip]?.n || 0) + 1, until: now + HOUR }; await this.storage.put('failures', all);
  }
}
async function vault(env, op, data = {}) {
  const r = await env.COFRE.get(env.COFRE.idFromName('seeky')).fetch('https://cofre/', { method: 'POST', body: JSON.stringify({ op, ...data }) });
  return r.json();
}
async function same(a, b) {
  const h = async s => new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(s)));
  const [x, y] = await Promise.all([h(a), h(b)]); let d = 0; for (let i = 0; i < x.length; i++) d |= x[i] ^ y[i]; return d === 0;
}
const google = (model, key, body) => fetch(`https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`,
  { method: 'POST', headers: { 'content-type': 'application/json', 'x-goog-api-key': key }, body: JSON.stringify(body) })
  .catch(() => error(503, 'UNAVAILABLE', 'Seeky IA: a Google não respondeu. Tente daqui a pouco.'));
const refusedKey = (status, text) => status === 401 || status === 403 || (status === 400 && /API_KEY_INVALID|API key (not valid|expired)/i.test(text));
/** Quanto tempo uma chave sem quota descansa: o que a Google indicar; uma hora quando acabou a quota do dia. */
function restFor(text) {
  if (/PerDay/i.test(text)) return HOUR;
  const s = Number((text.match(/"retryDelay"\s*:\s*"(\d+)/) || [])[1] || 60); return Math.min(HOUR, Math.max(5, s) * 1000);
}
const models = env => (env.MODELS || 'gemini-3.5-flash-lite,gemini-3.5-flash').split(',').map(s => s.trim()).filter(Boolean);
const address = request => request.headers.get('CF-Connecting-IP') || 'desconhecido';
const today = () => new Date().toISOString().slice(0, 10);

async function panel(request, env, path) {
  if (request.method === 'GET' && path === '/painel') return page();
  if (request.method !== 'POST') return error(404, 'NOT_FOUND', 'Not found');
  const password = env.PAINEL_SENHA || '', ip = address(request), now = Date.now();
  if (password.length < MIN_PASSWORD) return error(503, 'UNAVAILABLE', `Defina PAINEL_SENHA no Cloudflare com pelo menos ${MIN_PASSWORD} caracteres.`);
  if ((await vault(env, 'failures', { ip, now })).blocked) return error(429, 'RESOURCE_EXHAUSTED', 'Muitas tentativas. Espere uma hora.');
  const given = (request.headers.get('Authorization') || '').replace(/^Bearer /, '');
  let typed = ''; try { typed = decodeURIComponent(given); } catch {}
  if (!(await same(typed, password))) { await vault(env, 'failed', { ip, now }); return error(401, 'UNAUTHENTICATED', 'Palavra-passe errada.'); }
  if (path === '/painel/estado') return reply(await vault(env, 'list', { day: today(), now }));
  const raw = await request.text(); let body; try { body = raw.length <= 2000 && JSON.parse(raw); } catch {}
  const slot = body?.slot; if (!Number.isInteger(slot) || slot < 0 || slot >= SLOTS) return error(400, 'INVALID_ARGUMENT', 'Espaço inválido.');
  if (path === '/painel/remover') return reply(await vault(env, 'save', { slot, key: '' }));
  if (path !== '/painel/guardar' && path !== '/painel/testar') return error(404, 'NOT_FOUND', 'Not found');
  const saving = path === '/painel/guardar', key = saving ? String(body.key || '').trim() : (await vault(env, 'reveal', { slot })).key;
  if (!validKey(key)) return error(400, 'INVALID_ARGUMENT', saving ? 'Isto não parece uma chave do Google AI Studio. Copie-a inteira, sem espaços.' : 'Este espaço está vazio.');
  // Uma chave que a Google recusa não é guardada; sem quota neste momento é guardada na mesma.
  const model = models(env)[0], r = await google(model, key, { contents: [{ role: 'user', parts: [{ text: 'Responde só: ok' }] }], generationConfig: { maxOutputTokens: 16 } }), text = await r.text();
  if (refusedKey(r.status, text)) { if (!saving) await vault(env, 'result', { slot, key, model, refused: true, until: now + HOUR }); return error(400, 'INVALID_ARGUMENT', 'A Google recusou esta chave. Confirme-a em aistudio.google.com.'); }
  if ((saving || r.ok) && (await vault(env, 'save', { slot, key })).duplicate) return error(409, 'ALREADY_EXISTS', 'Esta chave já está noutro espaço.');
  if (r.status === 429) await vault(env, 'result', { slot, key, model, until: now + restFor(text) });
  return reply({ ok: true, message: r.ok ? 'A chave funciona.' : r.status === 429 ? 'A chave é válida, mas agora está sem quota.' : `A Google respondeu com o erro ${r.status}. Teste de novo daqui a pouco.` });
}

/** Lê o corpo até ao limite e pára aí, mesmo que o pedido não diga o tamanho. */
async function bounded(request, max) {
  if (!request.body) return '';
  const reader = request.body.getReader(), decoder = new TextDecoder(); let size = 0, text = '';
  for (;;) {
    const { done, value } = await reader.read(); if (done) return text + decoder.decode();
    size += value.length; if (size > max) { await reader.cancel(); return null; }
    text += decoder.decode(value, { stream: true });
  }
}
/** Só texto e som curto dentro do pedido; nunca endereços para a Google ir buscar, nem outras opções. */
function plainTurn(x) {
  if (!x || typeof x !== 'object' || !Array.isArray(x.parts) || x.parts.length === 0 || x.parts.length > 20) return null;
  const parts = [];
  for (const p of x.parts) {
    const media = p?.inline_data ?? p?.inlineData;
    if (typeof p?.text === 'string') parts.push({ text: p.text });
    else if (media && typeof media.data === 'string' && /^audio\/[a-z0-9.+-]{1,40}$/i.test(media.mime_type ?? media.mimeType ?? '')) parts.push({ inline_data: { mime_type: media.mime_type ?? media.mimeType, data: media.data } });
    else return null;
  }
  return { ...(x.role === 'user' || x.role === 'model' ? { role: x.role } : {}), parts };
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === 'GET' && url.pathname === '/') return reply({ ok: true, service: 'Seeky IA' });
    if (url.pathname === '/painel' || url.pathname.startsWith('/painel/')) return panel(request, env, url.pathname);
    const match = url.pathname.match(/^\/v1beta\/models\/([a-z0-9][a-z0-9.\-]{2,63}):generateContent$/);
    if (request.method !== 'POST' || !match) return error(404, 'NOT_FOUND', 'Not found');
    const model = match[1];
    const allowed = models(env);
    // A model that is not offered looks "not found" to the app, which then tries the next one.
    if (!allowed.includes(model)) return error(404, 'NOT_FOUND', `models/${model} is not found or is not supported for generateContent`);
    const install = request.headers.get('X-Seeky-Install') || '';
    if (!/^[a-f0-9]{32}$/.test(install)) return error(403, 'PERMISSION_DENIED', 'Seeky IA: pedido sem identificação da aplicação.');
    if (Number(request.headers.get('content-length') || 0) > MAX_BODY) return error(413, 'INVALID_ARGUMENT', 'Seeky IA: pedido demasiado grande.');
    const raw = await bounded(request, MAX_BODY * 4); // bytes: um carácter ocupa até quatro
    if (raw === null || raw.length > MAX_BODY) return error(413, 'INVALID_ARGUMENT', 'Seeky IA: pedido demasiado grande.');
    let body; try { body = JSON.parse(raw); } catch { return error(400, 'INVALID_ARGUMENT', 'Seeky IA: pedido inválido.'); }
    if (!Array.isArray(body.contents) || body.contents.length === 0 || body.contents.length > 20) return error(400, 'INVALID_ARGUMENT', 'Seeky IA: pedido inválido.');
    const contents = body.contents.map(plainTurn), system = body.systemInstruction ? plainTurn(body.systemInstruction) : null;
    if (contents.includes(null) || (body.systemInstruction && !system)) return error(400, 'INVALID_ARGUMENT', 'Seeky IA: pedido inválido.');
    // Only what the apps send: the conversation, the instructions and a bounded configuration. No tools, no files.
    const config = body.generationConfig || {};
    const clean = {
      contents,
      ...(system ? { systemInstruction: system } : {}),
      generationConfig: {
        temperature: Math.min(1, Math.max(0, Number(config.temperature ?? 0.35))),
        maxOutputTokens: Math.min(MAX_OUTPUT, Math.max(16, Number(config.maxOutputTokens ?? 2048))),
        ...(config.thinkingConfig && typeof config.thinkingConfig.thinkingLevel === 'string' ? { thinkingConfig: { thinkingLevel: config.thinkingConfig.thinkingLevel.slice(0, 16) } } : {}),
      },
    };
    const now = Date.now(), number = (v, d) => Number(v) > 0 ? Number(v) : d;
    const limits = { install: number(env.PER_INSTALL, 40), ip: number(env.PER_IP, 120), total: number(env.PER_DAY, 1000) };
    const turn = await vault(env, 'take', { day: today(), model, install, ip: address(request), limits, now });
    if (turn.limit === 'none') return error(503, 'UNAVAILABLE', 'Seeky IA: o serviço ainda não tem chaves.');
    if (turn.limit) return error(429, 'RESOURCE_EXHAUSTED', {
      total: 'Seeky IA: o limite diário do serviço foi atingido. Tente amanhã ou use a sua própria chave.',
      ip: 'Seeky IA: limite diário desta rede atingido. Tente amanhã ou use a sua própria chave.',
      install: 'Seeky IA: limite diário deste aparelho atingido. Tente amanhã ou use a sua própria chave.',
      rest: 'Seeky IA: há muitos pedidos neste momento. Tente daqui a pouco.' }[turn.limit]);
    for (const { slot, key } of turn.keys) {
      const answer = await google(model, key, clean), text = await answer.text(), refused = refusedKey(answer.status, text);
      if (refused || answer.status === 429) { await vault(env, 'result', { slot, key, model, refused, until: now + (refused ? HOUR : restFor(text)) }); continue; }
      // Os outros erros da Google voltam como são (nunca trazem a chave); a aplicação explica-os.
      return new Response(text.length > 400_000 ? '{"error":{"code":502,"status":"UNAVAILABLE","message":"Resposta demasiado grande"}}' : text,
        { status: answer.status, headers: { 'content-type': 'application/json; charset=utf-8', 'cache-control': 'no-store' } });
    }
    return error(429, 'RESOURCE_EXHAUSTED', 'Seeky IA: há muitos pedidos neste momento. Tente daqui a pouco.');
  },
};
