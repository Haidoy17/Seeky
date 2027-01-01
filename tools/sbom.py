#!/usr/bin/env python3
"""Inventário dos componentes de terceiros do Seeky (CycloneDX 1.5): docs/sbom.cdx.json.

  python3 tools/sbom.py           # escreve
  python3 tools/sbom.py --check   # falha se um ficheiro mudou, falta ou sobra (corre em tools/run_tests.py)

Cada componente leva o SHA-256 do ficheiro que vai dentro do Seeky. Nada é descarregado.
"""
from pathlib import Path
import hashlib, json, re, sys
ROOT = Path(__file__).resolve().parents[1]; OUT = ROOT / 'docs/sbom.cdx.json'; sys.path.insert(0, str(ROOT / 'tools'))
import build_desktop as desk

GROUPS = {'bcprov': ('org.bouncycastle', 'MIT'), 'bcpkix': ('org.bouncycastle', 'MIT'), 'bcutil': ('org.bouncycastle', 'MIT'), 'commons-codec': ('commons-codec', 'Apache-2.0'), 'commons-io': ('commons-io', 'Apache-2.0'),
          'commons-compress': ('org.apache.commons', 'Apache-2.0'), 'commons-lang3': ('org.apache.commons', 'Apache-2.0'), 'jump3r': ('de.sciss', 'LGPL-2.1-or-later'), 'pdfbox-android': ('com.tom-roush', 'Apache-2.0'), 'shizuku': ('dev.rikka.shizuku', 'Apache-2.0'),
          'tesseract4android': ('cz.adaptech', 'Apache-2.0'), 'xz': ('org.tukaani', '0BSD'), 'pdfbox': ('org.apache.pdfbox', 'Apache-2.0'), 'fontbox': ('org.apache.pdfbox', 'Apache-2.0'), 'commons-logging': ('commons-logging', 'Apache-2.0'),
          'sqlite-jdbc': ('org.xerial', 'Apache-2.0'), 'slf4j-api': ('org.slf4j', 'MIT'), 'json': ('org.json', 'LicenseRef-Public-Domain')}
NATIVE = {'libjpeg.so': ('libjpeg', 'IJG'), 'libpngx.so': ('libpng', 'libpng-2.0'), 'libleptonica.so': ('leptonica', 'BSD-2-Clause'), 'libtesseract.so': ('tesseract', 'Apache-2.0')}


def component(name, version, digest, where, group='', license_id='', kind='library', purl=''):
    c = {'type': kind, 'bom-ref': f'{where}:{name}@{version}', 'name': name, 'version': version, 'hashes': [{'alg': 'SHA-256', 'content': digest}], 'properties': [{'name': 'seeky:onde', 'value': where}]}
    if group: c['group'] = group
    if license_id: c['licenses'] = [{'license': {'name': license_id}}] if license_id.startswith('LicenseRef') else [{'license': {'id': license_id}}]
    if purl: c['purl'] = purl
    return c
def jar(file, digest, where):
    name, version = re.fullmatch(r'(.+?)-(\d[\w.]*)\.jar', file).groups()
    key = 'shizuku' if name.startswith('shizuku') else name.removesuffix('-jdk18on')
    group, lic = GROUPS[key]; artifact = name.replace('shizuku-', '') if key == 'shizuku' else name
    return component(name, version, digest, where, group, lic, purl=f'pkg:maven/{group}/{artifact}@{version}')
def build():
    sha = lambda p: hashlib.sha256(p.read_bytes()).hexdigest(); out = []; main = ROOT / 'app/src/main'
    for f in sorted((ROOT / 'app/libs').glob('*.jar')): out.append(jar(f.name, sha(f), 'android+windows' if f.name in desk.SHARED_LIBS else 'android'))
    for name, _, digest, where in desk.DEPS:
        if where == 'app': out.append(jar(name, digest, 'windows'))
    out.append(component('zulu-fx-jre', desk.RUNTIME[0].split('-')[0].replace('zulu', '') + ' / 21.0.13', desk.RUNTIME[2], 'windows', 'com.azul', 'GPL-2.0-with-classpath-exception', 'framework'))
    for f in sorted((main / 'jniLibs').rglob('*.so')):
        name, lic = NATIVE[f.name]; out.append(component(name, 'tesseract4android-4.8.0', sha(f), 'android/' + f.parent.name, 'cz.adaptech', lic))
    for d in json.loads((ROOT / 'docs/document_dependencies.json').read_text()): f = next((main / 'assets/document').glob(d['name'] + '*.js')); out.append(component(d['name'], d['version'], sha(f), 'android', '', 'Apache-2.0' if 'Apache' in d['license'] else 'MIT', purl=f"pkg:npm/{d['name']}@{d['version']}"))
    for f in sorted(p for p in main.rglob('*.traineddata')): out.append(component('tessdata_fast-' + f.stem, 'embutido', sha(f), 'android', 'tesseract-ocr', 'Apache-2.0', 'data'))
    gradle = (ROOT / 'app/build.gradle').read_text(); version = re.search(r"versionName '([^']+)'", gradle).group(1)
    return {'bomFormat': 'CycloneDX', 'specVersion': '1.5', 'version': 1, 'metadata': {'component': {'type': 'application', 'name': 'Seeky', 'version': version, 'bom-ref': 'seeky'}}, 'components': out}


if __name__ == '__main__':
    text = json.dumps(build(), ensure_ascii=False, indent=1) + '\n'
    if '--check' in sys.argv:
        if not OUT.is_file() or OUT.read_text(encoding='utf-8') != text: sys.exit('docs/sbom.cdx.json não corresponde aos componentes: corra python3 tools/sbom.py e reveja a diferença.')
        print('SBOM PASS')
    else: OUT.write_text(text, encoding='utf-8'); print(len(json.loads(text)['components']), 'componentes')
