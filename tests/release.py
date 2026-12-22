from pathlib import Path
import json,xml.etree.ElementTree as ET
main=Path('app/src/main')
traits=json.loads((main/'assets/traits.json').read_text())
assert len(traits)==15 and all(len(m)>=5 for t,m in traits)
for i in range(20): ET.parse(main/f'res/drawable/glyph{i}.xml')
manifest=ET.parse(main/'AndroidManifest.xml')
perms=[e.attrib['{http://schemas.android.com/apk/res/android}name'] for e in manifest.findall('uses-permission')]
assert len([p for p in perms if '.health.READ_' in p])==7
assert all('INTERNET' not in p and 'WRITE_' not in p for p in perms)
print('Traits, icons and permission declarations OK')
