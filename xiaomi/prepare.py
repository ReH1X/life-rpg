"""Resolve vendor class names from a local SDK without distributing the SDK."""
from pathlib import Path
from zipfile import ZipFile
from io import BytesIO

def imports(directory):
    found={k:set() for k in ('MiHealthKit','SettingController','DataType','ReadOptions','Field')}
    def scan(jar):
        for path in jar.namelist():
            if not path.startswith('com/xiaomi/') or not path.endswith('.class'):
                continue
            cls=path[:-6].replace('/','.')
            name=cls.split('.')[-1]
            if name in found:
                found[name].add(cls)
    for artifact in sorted(directory.glob('*')):
        if artifact.suffix=='.jar':
            with ZipFile(artifact) as jar: scan(jar)
        elif artifact.suffix=='.aar':
            with ZipFile(artifact) as aar:
                for file in aar.namelist():
                    if file=='classes.jar' or (file.startswith('libs/') and file.endswith('.jar')):
                        with ZipFile(BytesIO(aar.read(file))) as jar: scan(jar)
    for name,options in found.items():
        if len(options)!=1:
            raise ValueError(f'Expected one {name} class in Xiaomi SDK, found {sorted(options)}')
    return '\n'.join('import '+next(iter(options)) for options in found.values())

if __name__=='__main__':
    root=Path(__file__).resolve().parent
    target=root/'generated/RegisteredMiSource.kt'
    target.parent.mkdir(exist_ok=True)
    target.unlink(missing_ok=True)
    template=(root/'RegisteredMiSource.kt.in').read_text(encoding='utf-8')
    target.write_text(template.replace('// SDK_IMPORTS',imports(root/'sdk')),encoding='utf-8')
