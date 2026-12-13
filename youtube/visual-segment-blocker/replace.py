"""Extract the other modules for merge-bundles.py, which regenerates classes.dex."""
import sys
from zipfile import ZipFile, ZIP_DEFLATED

source, output = sys.argv[1:]
with ZipFile(source) as bundle:
    if 'extensions/visual-segments.dex' not in bundle.namelist():
        raise ValueError('Missing Visual Segment Blocker')
    with ZipFile(output, 'w', ZIP_DEFLATED) as other:
        for name in bundle.namelist():
            if name.startswith(('fr/nesquik/visual/', 'META-INF/notices/visual-segments/')) or name in (
                'extensions/visual-segments.dex', 'META-INF/visual-segments-visual_segments.kotlin_module',
                'classes.dex'
            ):
                continue
            other.writestr(name, bundle.read(name))
