"""Rebuild only the Detox module against the exact 0.4.61 binary collection."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import sys, subprocess, tempfile, hashlib
tc, base, module, output = map(lambda x:Path(x).resolve(),sys.argv[1:])
assert hashlib.sha256(base.read_bytes()).hexdigest()=="b97d0f562cfa7a839e569c56e00424dfbf50d60ee96f62ac08db6b55a3b60f57"
merge=Path(__file__).resolve().parents[1]/'tools'/'merge-bundles.py'
def keep(n):
    return not ('detox' in n.lower() or n in {'classes.dex','META-INF/MANIFEST.MF'} or n.endswith('/'))
with tempfile.TemporaryDirectory() as d, ZipFile(base) as old:
    rest=Path(d)/'rest.mpp'
    with ZipFile(rest,'w',ZIP_DEFLATED) as z:
        for n in old.namelist():
            if keep(n): z.writestr(n, old.read(n))
    subprocess.run([sys.executable,str(merge),'--r8',tc/'r8.jar','--android-jar',tc/'android.jar',
        '--morphe-jar',tc/'morphe.jar','--version','0.4.62','--output',output,rest,module],check=True)
    with ZipFile(output) as result:
        names=[n for n in old.namelist() if keep(n) and n.endswith(('.class','.mpe'))]
        assert all(result.read(n)==old.read(n) for n in names)
        print('PASS',len(names),'unchanged JVM classes and extensions')
