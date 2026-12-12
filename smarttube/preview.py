"""Repackage the *unsigned* stable APK for side-by-side smoke testing only."""
from zipfile import ZipFile
from sys import argv
old = 'org.smarttube.stable'
new = 'org.nesquik.tvlocal1'
assert len(old)==len(new)
with ZipFile(argv[1]) as source, ZipFile(argv[2], 'w') as dest:
    for info in source.infolist():
        data = source.read(info)
        if info.filename == 'AndroidManifest.xml':
            a,b = old.encode('utf-16le'),new.encode('utf-16le')
            if data.count(a)<5:
                raise ValueError('unexpected binary manifest')
            data = data.replace(a,b)
        elif info.filename == 'resources.arsc':
            for encoding in ['ascii','utf-16le']:
                data = data.replace(old.encode(encoding),new.encode(encoding))
            data = data.replace(b'\x09\x09SmartTube\x00', b'\x09\x09ST Local+\x00')
        elif info.filename.startswith('res/') and info.filename.endswith('.xml'):
            data = data.replace(old.encode(),new.encode())
        dest.writestr(info,data)
