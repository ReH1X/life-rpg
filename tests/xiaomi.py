from pathlib import Path
import tempfile, io, runpy, zipfile
import xml.etree.ElementTree as ET
imports=runpy.run_path('xiaomi/prepare.py')['imports']
with tempfile.TemporaryDirectory() as folder:
    directory=Path(folder)
    def rejected():
        try: imports(directory)
        except ValueError: return
        raise AssertionError('missing or ambiguous classes')
    rejected()
    buffer=io.BytesIO()
    with zipfile.ZipFile(buffer,'w') as archive:
        for cls in ['Field','MiHealthKit','DataType','ReadOptions','SettingController']:
            archive.writestr('com/xiaomi/example/'+cls+'.class',b'')
    with zipfile.ZipFile(directory/'fixture.aar','w') as archive:
        archive.writestr('classes.jar',buffer.getvalue())
    assert len(imports(directory).splitlines())==5
    with zipfile.ZipFile(directory/'extra.jar','w') as archive:
        archive.writestr('com/xiaomi/other/Field.class',b'')
    rejected()
ns='{http://schemas.android.com/apk/res/android}'
main=ET.parse('app/src/main/AndroidManifest.xml')
assert main.find('queries/package').get(ns+'name')=='com.xiaomi.healthkit'
assert main.find('application/meta-data') is None
overlay=ET.parse('xiaomi/AndroidManifest.xml')
assert overlay.find('application/meta-data').get(ns+'name')=='com.xiaomi.xms.APP_ID'
print('XMS metadata and SDK class discovery checks passed (synthetic archive)')
