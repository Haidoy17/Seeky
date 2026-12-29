#!/usr/bin/env python3
"""Assina o Seeky com a chave guardada nos segredos do GitHub e confirma que é a chave certa.

Lê do ambiente (nunca da linha de comandos, para não aparecer em registos):
  SEEKY_KEYSTORE_BASE64  o ficheiro da chave em base64
  SEEKY_SIGN_PASSWORD    a palavra-passe da chave
  SEEKY_SIGN_ALIAS       opcional: só é preciso se o ficheiro tiver mais do que uma chave

Uso: python3 tools/sign_apk.py --check                      # só confirma a chave
     python3 tools/sign_apk.py entrada.apk saida.apk        # alinha, assina e verifica
"""
from pathlib import Path
import base64, binascii, os, re, shutil, subprocess, sys, tempfile

# Impressão digital pública do certificado de todas as versões do Seeky. Com outra chave, o Android
# recusaria a actualização por cima da instalação existente.
CERTIFICATE = '6a5f4caa658809842c028af11ba19c88fdf57f2f34f440855e957aed9efb6cef'
EXPECTED = os.environ.get('SEEKY_EXPECTED_CERT', '') or CERTIFICATE  # só os testes mudam isto


def tool(name):
    for var in ('ANDROID_HOME', 'ANDROID_SDK_ROOT'):
        found = sorted(Path(os.environ.get(var) or '/nada').glob('build-tools/*/' + name),
                       key=lambda p: [int(n) for n in re.findall(r'\d+', p.parent.name)])
        if found: return str(found[-1])
    return shutil.which(name) or sys.exit('Falta %s: instale as build-tools do Android.' % name)


def keytool(store, *args):
    r = subprocess.run(['keytool', *args, '-keystore', str(store), '-storepass:env', 'SEEKY_SIGN_PASSWORD',
                        '-J-Duser.language=en'], capture_output=True, text=True)
    if r.returncode: sys.exit('A chave não abriu: confirme SEEKY_KEYSTORE_BASE64 e SEEKY_SIGN_PASSWORD.')
    return r.stdout


def load(folder):
    """Escreve a chave numa pasta temporária e devolve (ficheiro, alias) depois de conferir o certificado."""
    missing = [v for v in ('SEEKY_KEYSTORE_BASE64', 'SEEKY_SIGN_PASSWORD') if not os.environ.get(v, '').strip()]
    if missing: sys.exit('Falta criar no GitHub: ' + ', '.join(missing) + '. Veja «Publicar» no README.')
    try: raw = base64.b64decode(''.join(os.environ['SEEKY_KEYSTORE_BASE64'].split()), validate=True)
    except (binascii.Error, ValueError): sys.exit('SEEKY_KEYSTORE_BASE64 não é base64 válido: copie o texto completo.')
    store = Path(folder) / 'seeky.keystore'
    store.touch(mode=0o600); store.write_bytes(raw)
    alias = os.environ.get('SEEKY_SIGN_ALIAS', '').strip()
    if not alias:
        names = re.findall(r'^Alias name: (.+)$', keytool(store, '-list', '-v'), re.M)
        if len(names) != 1: sys.exit('O ficheiro tem %d chaves: crie também SEEKY_SIGN_ALIAS.' % len(names))
        alias = names[0].strip()
    found = re.search(r'SHA256: ([0-9A-F:]+)', keytool(store, '-list', '-v', '-alias', alias))
    if not found or found.group(1).replace(':', '').lower() != EXPECTED:
        sys.exit('Esta não é a chave do Seeky: o certificado não coincide com o das versões publicadas.')
    return store, alias


def main():
    args = sys.argv[1:]
    if args != ['--check'] and len(args) != 2: sys.exit(__doc__)
    with tempfile.TemporaryDirectory() as folder:
        store, alias = load(folder)
        print('Chave do Seeky confirmada.')
        if args == ['--check']: return
        source, target = map(Path, args)
        aligned = Path(folder) / 'alinhado.apk'
        subprocess.run([tool('zipalign'), '-f', '-P', '16', '4', str(source), str(aligned)], check=True)
        subprocess.run([tool('apksigner'), 'sign', '--ks', str(store), '--ks-key-alias', alias,
                        '--ks-pass', 'env:SEEKY_SIGN_PASSWORD', '--key-pass', 'env:SEEKY_SIGN_PASSWORD',
                        '--v1-signing-enabled', 'true', '--v2-signing-enabled', 'true', '--v3-signing-enabled', 'true',
                        '--v4-signing-enabled', 'false', '--out', str(target), str(aligned)], check=True)
    out = subprocess.run([tool('apksigner'), 'verify', '--print-certs', str(target)], check=True,
                         capture_output=True, text=True).stdout
    if 'SHA-256 digest: ' + EXPECTED not in out: sys.exit('O APK ficou com outro certificado.')
    subprocess.run([tool('zipalign'), '-c', '-P', '16', '4', str(target)], check=True)
    print(out.strip())


if __name__ == '__main__':
    main()
