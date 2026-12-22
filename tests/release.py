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
# Check the thresholds actually used by the Android screen.
import re
src=(main/'java/dev/liferpg/pilot')
groups=re.findall(r'^ +badge\("[^"]+",[^,]+,"[^"]+",([^)]+)\);',(src/'MainActivity.java').read_text(),re.M)
assert len(groups)==6
levels=re.search(r'MILESTONES=\{([^}]+)',(src/'Streak.java').read_text()).group(1)
goals=[list(map(int,g.replace('Streak.MILESTONES',levels).split(','))) for g in groups]
assert sum(map(len,goals))==35
assert all(g==sorted(set(g)) and g[0]>0 for g in goals)
print('6 achievements, 35 ordered goals OK')
