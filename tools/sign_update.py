#!/usr/bin/env python3
"""Assina o aviso de actualização do Seeky para Windows: entrega/windows/update.json.

Parte de entrega/windows/latest.json (que continua a existir para as versões anteriores à 5.108), confirma que o
pacote está ao lado com o tamanho e o SHA-256 anunciados, e assina com a mesma chave que assina o APK, lida dos
segredos do GitHub (ver tools/sign_apk.py). A chave pública tem de ser a que vai dentro do Seeky; se não for, pára.

Uso: python3 tools/sign_update.py [pasta]      # por omissão entrega/windows
"""
from pathlib import Path
import base64, datetime, hashlib, json, os, re, subprocess, sys, tempfile
sys.path.insert(0, str(Path(__file__).resolve().parent))
import sign_apk

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / 'desktop/src/mz/bam/seeky/android/UpdateManifest.java'
KEY_ID = 'seeky-2026'


def client_key():
    block = re.search(r'SEEKY_2026 = (.*?);', CLIENT.read_text(encoding='utf-8'), re.S).group(1)
    return ''.join(re.findall(r'"([^"]+)"', block))


def main():
    folder = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / 'entrega/windows'
    latest = json.loads((folder / 'latest.json').read_text(encoding='utf-8'))
    package = folder / latest['app'].rsplit('/', 1)[1]
    data = package.read_bytes()
    if hashlib.sha256(data).hexdigest() != latest['sha256'] or len(data) != latest['bytes']:
        sys.exit('O pacote não corresponde a latest.json: nada foi assinado.')
    payload = json.dumps({'schema': 1, 'app': 'mz.bam.seeky.desktop', 'platform': 'windows-x64', 'versionCode': latest['versionCode'],
                          'versionName': latest['versionName'], 'package': latest['app'], 'sha256': latest['sha256'], 'bytes': latest['bytes'],
                          'issued': datetime.datetime.now(datetime.timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ'), 'notes': latest.get('notes', '')},
                         ensure_ascii=False, separators=(',', ':')).encode('utf-8')
    with tempfile.TemporaryDirectory() as temp:
        store, alias = sign_apk.load(temp)
        source = Path(temp) / 'aviso.json'; source.write_bytes(payload)
        r = subprocess.run(['java', str(ROOT / 'tools/SignUpdate.java'), str(store), alias, str(source)], capture_output=True, text=True)
        if r.returncode: sys.exit('Não foi possível assinar o aviso de actualização.')
        public, signature = r.stdout.split()
    if public != os.environ.get('SEEKY_EXPECTED_SPKI', client_key()):  # só os testes mudam isto
        sys.exit('A chave que assinou não é a que está dentro do Seeky: o aviso não foi escrito.')
    out = {'format': 'seeky-update-1', 'payload': base64.b64encode(payload).decode(), 'signatures': [{'key': KEY_ID, 'signature': signature}]}
    (folder / 'update.json').write_text(json.dumps(out, indent=2) + '\n', encoding='utf-8')
    print('update.json assinado para', latest['versionName'])


if __name__ == '__main__':
    main()
