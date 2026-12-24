"""Desktop Skia smoke test. Feed it the output of GlassTests with assertions on."""
import json
from pathlib import Path
import re
import sys
import textwrap

import numpy as np
import skia

root = Path(__file__).parent / "runtime/app/morphe/extension/newx/liquidglass"
source = (root / "LiquidGlassEngine.java").read_text()
shader = textwrap.dedent(source.split('"""')[1])
effect = skia.RuntimeEffect.MakeForShader(shader)
names = re.findall(r'"(\w+)"', source.split("String[] UNIFORMS = {")[1].split("}")[0])
sizes = list(map(int, re.findall(r"\d+", source.split("int[] UNIFORM_SIZES = {")[1].split("}")[0])))
assert [u.name for u in effect.uniforms()] == names and len(names) == len(sizes) == 29

def render(values, blur=0, scroll=0, mono=False):
    y, x = np.indices((128,420))
    y += scroll
    pixels = np.stack([(x*6)%256,(y*11)%256,((x+y)//8%2)*210+20,x*0+255], axis=2)
    if mono:
        pixels[:,:,:3]=pixels[:,:,2:3]
    image = skia.Image.fromarray(pixels.astype('uint8'), colorType=skia.ColorType.kRGBA_8888_ColorType)
    if blur:
        base=skia.Surface(420,128)
        base.getCanvas().drawImage(image,0,0,paint=skia.Paint(ImageFilter=skia.ImageFilters.Blur(blur,blur)))
        image=base.makeImageSnapshot()
    builder=skia.RuntimeShaderBuilder(effect)
    builder.setChild("content",image.makeShader())
    assert len(values)==sum(sizes)
    i=0
    for name,n in zip(names,sizes):
        builder.setUniform(name,values[i:i+n] if n>1 else float(values[i]))
        i+=n
    result=skia.Surface(420,128)
    result.getCanvas().drawPaint(skia.Paint(Shader=builder.makeShader()))
    return result.makeImageSnapshot().toarray().astype(int)

cases=[json.loads(line) for line in sys.stdin]
ref=render(cases[0])
assert ref[0,0,3]==0 and ref[64,210,3]==255
for feature,alt in zip(("refraction","gloss","theme","transition","selection","blur","scroll"),
                       [render(v) for v in cases[1:6]]+[render(cases[0],4),render(cases[0],0,18)]):
    diff=np.max(np.abs(ref-alt),axis=2)
    count=int((diff>3).sum())
    assert count>100, feature
    print(feature,count)

# Same source for both effects. Only the base receives a blur. The alpha
# blend below matches SRC_OVER with the unpremultiplied arrays returned by Skia.
def press(offset, gray=False, frost=4):
    base=render(cases[offset],frost,mono=gray)
    clear=render(cases[offset+1],0,mono=gray)
    a=clear[:,:,3:4]/255.
    return np.rint(base[:,:,:3]*(1-a)+clear[:,:,:3]*a).astype(int)

held=press(8)
changed=np.max(np.abs(held-render(cases[0],4)[:,:,:3]),axis=2)>3
assert not changed[:,:60].any() and not changed[:,202:].any()
assert changed.sum()>1000
assert np.max(np.abs(held-press(6)))>20
dark=press(8,True)
neutral=press(12,True)
# Prove actual RGB splitting on an achromatic source and a neutral center.
diff=np.max(np.abs(dark-neutral),axis=2)>5
assert diff.sum()>100 and not diff[60:68,133:143].any()
split=np.ptp(dark,axis=2)>8
assert (split & diff).sum()>100 and not split[60:68,133:143].any()
assert not (np.ptp(neutral,axis=2)[60:68,133:143]>2).any()
assert np.abs(held[60:68,133:143]-press(8,frost=0)[60:68,133:143]).max()<=1
print("press",int(changed.sum()))
print("chromaticRim",int(diff.sum()))
