"""Rebuild the collection from the last published MPP, preserving other assets exactly.
Usage from repo root: python samsung-internet/bench/assemble.py TOOLCHAIN STANDALONE_MPP
"""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
from tempfile import TemporaryDirectory
from hashlib import sha256
import subprocess as sp
import sys
import re

base = Path("bundles/Nesquiks-patches-0.4.55.mpp")
out = Path("bundles/Nesquiks-patches-0.4.56.mpp")
tc, module = map(Path, sys.argv[1:])

def replaced(key):
    return (re.fullmatch(r'fr/nesquik/patches/sbrowser/[^/]+\.class', key)
            or key == 'extensions/nesquik-sbrowser-blocker.mpe'
            or key.endswith('nesquik_sbrowser_blocker.kotlin_module')
            or re.fullmatch(r'classes\d*\.dex', key)
            or key == 'META-INF/MANIFEST.MF')

with TemporaryDirectory() as work, ZipFile(base) as old, ZipFile(module) as new:
    rest = Path(work)/'rest.jar'
    all_patches = Path(work)/'all.mpp'
    with ZipFile(rest,'w',ZIP_DEFLATED) as z:
        for k in old.namelist():
            if not replaced(k) and k.endswith('.class'):
                z.writestr(k,old.read(k))
    sp.run(['python3','tools/merge-bundles.py','--r8',tc/'r8.jar','--android-jar',tc/'android.jar',
            '--morphe-jar',tc/'morphe.jar','--version','0.4.56','--output',all_patches,rest,module],check=True)
    with ZipFile(all_patches) as dex, ZipFile(out,'w',ZIP_DEFLATED) as z:
        z.writestr('META-INF/MANIFEST.MF',dex.read('META-INF/MANIFEST.MF').replace(b'Patcher-Version: 2.4.0',b'Patcher-Version: 2.9.2'))
        for k in dex.namelist():
            if re.fullmatch(r'classes\d*\.dex',k):
                z.writestr(k,dex.read(k))
        for k in old.namelist():
            if not replaced(k):
                z.writestr(k,old.read(k))
        for k in new.namelist():
            if not k.endswith('/') and k not in ('META-INF/MANIFEST.MF','classes.dex'):
                z.writestr(k,new.read(k))
    with ZipFile(out) as z:
        assert len(z.namelist())==len(set(z.namelist())) and z.testzip() is None
        keep=[k for k in old.namelist() if not replaced(k)]
        assert all(z.read(k)==old.read(k) for k in keep)
        print(len(keep),'unchanged archive entries checked byte for byte')
catalog=Path("bundles/catalogs")/(sha256(out.read_bytes()).hexdigest()+".txt")
data=sp.check_output(['java','-jar',tc/'morphe.jar','list-patches','--with-packages','--with-versions','--patches',out])
catalog.write_bytes(b'\n'.join(x for x in data.splitlines() if not x.startswith(b'INFO: Morphe data root:'))+b'\n')
