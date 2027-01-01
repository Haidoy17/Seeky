#!/usr/bin/env python3
"""5.108 (SEG-01): tools/sign_update.py assina o aviso do Windows, e recusa um pacote trocado ou outra chave.

Com uma chave feita para o teste (nunca a do Seeky); a assinatura é conferida pelo openssl, fora do código do Seeky."""
from pathlib import Path
import base64, hashlib, json, os, subprocess, sys, tempfile

ROOT = Path(__file__).resolve().parents[1]; PREFIX = b'SEEKY-UPDATE-MANIFEST\n1\n'
with tempfile.TemporaryDirectory() as t:
    t = Path(t); d = t / 'windows'; d.mkdir(); word = 'palavra-de-teste'; quiet = dict(stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=True)
    subprocess.run(['keytool', '-genkeypair', '-alias', 'x', '-keyalg', 'RSA', '-keysize', '2048', '-dname', 'CN=Teste', '-validity', '10', '-storetype', 'PKCS12', '-keystore', t / 'k', '-storepass', word, '-keypass', word], **quiet)
    der = subprocess.run(['keytool', '-exportcert', '-alias', 'x', '-keystore', t / 'k', '-storepass', word], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, check=True).stdout; (t / 'c.der').write_bytes(der)
    pem = subprocess.run(['openssl', 'x509', '-inform', 'DER', '-in', t / 'c.der', '-pubkey', '-noout'], capture_output=True, check=True).stdout; (t / 'p.pem').write_bytes(pem); spki = ''.join(pem.decode().splitlines()[1:-1])
    package = d / 'Seeky-Desktop-9.9.0-app.zip'; package.write_bytes(b'pacote de teste' * 99)
    latest = {'versionCode': 9009000, 'versionName': '9.9.0', 'app': 'https://raw.githubusercontent.com/Haidoy17/Seeky/main/entrega/windows/' + package.name, 'sha256': hashlib.sha256(package.read_bytes()).hexdigest(), 'bytes': package.stat().st_size, 'notes': 'Notas com acentuação.'}
    (d / 'latest.json').write_text(json.dumps(latest), encoding='utf-8')
    env = dict(os.environ, SEEKY_KEYSTORE_BASE64=base64.b64encode((t / 'k').read_bytes()).decode(), SEEKY_SIGN_PASSWORD=word, SEEKY_SIGN_ALIAS='', SEEKY_EXPECTED_CERT=hashlib.sha256(der).hexdigest())
    def go(**more): return subprocess.run([sys.executable, ROOT / 'tools/sign_update.py', d], env=dict(env, **more), capture_output=True, text=True)
    r = go(); assert r.returncode and not (d / 'update.json').exists(), 'aceitou uma chave que não é a do Seeky'
    r = go(SEEKY_EXPECTED_SPKI=spki); assert r.returncode == 0, r.stderr; assert word not in r.stdout + r.stderr
    u = json.loads((d / 'update.json').read_text()); payload = base64.b64decode(u['payload']); p = json.loads(payload)
    assert u['format'] == 'seeky-update-1' and p['sha256'] == latest['sha256'] and p['notes'] == latest['notes'] and p['package'] == latest['app'] and p['platform'] == 'windows-x64'
    (t / 's').write_bytes(base64.b64decode(u['signatures'][0]['signature'])); verify = ['openssl', 'dgst', '-sha256', '-sigopt', 'rsa_padding_mode:pss', '-sigopt', 'rsa_pss_saltlen:32', '-verify', t / 'p.pem', '-signature', t / 's']
    assert subprocess.run(verify, input=PREFIX + payload, capture_output=True).returncode == 0, 'assinatura inválida'
    assert subprocess.run(verify, input=PREFIX + payload.replace(b'9009000', b'9009001'), capture_output=True).returncode, 'assinatura aceite depois de alterada'
    (d / 'update.json').unlink(); package.write_bytes(b'outro'); r = go(SEEKY_EXPECTED_SPKI=spki); assert r.returncode and not (d / 'update.json').exists(), 'assinou um pacote trocado'
print('SIGN UPDATE PASS')
