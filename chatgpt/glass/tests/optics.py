"""Skia CPU fixture. No application frames, screenshots or network access."""
from pathlib import Path
import numpy as np
import skia as sk
import sys, subprocess
shader=sk.RuntimeEffect.MakeForShader((Path(__file__).parents[1]/'glass.agsl').read_text())
rgb=sk.ColorType.kRGBA_8888_ColorType
def color(hex):return int('ff'+hex,16)
def pen(c,stroke=0):
    p=sk.Paint(Color=color(c),AntiAlias=True)
    if stroke:
        p.setStrokeWidth(stroke);p.setStyle(sk.Paint.kStroke_Style);p.setStrokeCap(sk.Paint.kRound_Cap)
        p.setStrokeJoin(sk.Paint.kRound_Join)
    return p
def label(c,text,x,y,sz,col,bold=False):
    f=sk.Font(sk.Typeface.MakeFromName("DejaVu Sans",sk.FontStyle.Bold() if bold else sk.FontStyle.Normal()),sz)
    c.drawString(text,x,y,f,pen(col))
def icons(c,night):
    p=pen('ffffff' if night else '0e1725',4.5)
    path=sk.Path();path.moveTo(81,65)
    for x,y in [(81,47),(102,29),(123,47),(123,68),(108,68),(108,53),(96,53),(96,68),(81,68)]:path.lineTo(x,y)
    c.drawPath(path,p)
    c.drawRoundRect(sk.Rect.MakeXYWH(260,30,44,36),16,16,p)
    for x in (273,282,291):c.drawCircle(x,48,1,p)
    for x in (451,473):
        for y in (38,60): c.drawCircle(x,y,7.4,p)
def glass(bg,front,x=90,lift=0,vel=0,night=True,nav=True,params=None):
    W,H=bg.width(),bg.height()
    # Only the row itself supplies pixels to the shader.
    local=sk.Surface(W,H);c=local.getCanvas();c.clear(0);c.drawImage(bg,0,0);c.drawImage(front,0,0)
    b=sk.RuntimeShaderBuilder(shader)
    b.setChild("layer",local.makeImageSnapshot().makeShader(sk.SamplingOptions(sk.FilterMode.kLinear)))
    values=dict(extent=[W,H],focus=[x+12,H/2],optic=[.97,.94,.91,.79],
        surface=[2.1,1.02,.93,int(night)],motion=[lift,max(-1,min(1,vel/1300)),x+12,H/2],
        shape=[min(W*.45,69),min(35,H*.42),1.5,int(nav)])
    values.update(params or {})
    for k,v in values.items():b.setUniform(k,list(map(float,v)))
    out=sk.Surface(W,H);out.getCanvas().drawPaint(sk.Paint(Shader=b.makeShader()))
    return out.makeImageSnapshot()
def field(night,t,w=564,h=104):
    s=sk.Surface(w,h);c=s.getCanvas();c.clear(color('111927' if night else 'e6f0fc'))
    for i in range(-9,33):
        x=i*27+int(30*np.sin(t))
        col=(['476cff','50d4ed','9677ff','ff9c6a'] if night else ['5f88f5','00a7bd','9c71e6','fe9060'])[i%4]
        c.drawLine(x,0,x-45,h,pen(col,10))
    return s.makeImageSnapshot()
def empty(w=564,h=104):
    s=sk.Surface(w,h);s.getCanvas().clear(0);return s.makeImageSnapshot()
def test():
    arr=lambda im:im.toarray(colorType=rgb).astype(float)
    for night in [True,False]:
        for w,h in [(564,104),(988,124),(330,80),(120,120),(728,210)]:
            bg=field(night,0,w,h);f=empty(w,h)
            def render(**p):return arr(glass(bg,f,w*.5-12,1,night=night,params=p))
            ref=render()
            for name,p in [('RGB',[.97,.94,0,.79]),('bend',[0,.94,.91,.79]),('zoom',[.97,0,.91,.79])]:
                delta=np.abs(ref-render(optic=p))
                assert delta.max()>3,(name,w,delta.max())
            assert np.abs(ref-render(surface=[0,1.02,.93,int(night)])).max()>2
            assert np.abs(ref-render(motion=[0,0,w*.5,h*.5])).max()>5
            assert np.array_equal(ref[0],arr(bg)[0])
            assert not arr(glass(f,f,20,1,night=night,nav=False)).any()
            print('Skia',night,w,h,'RGB, refraction, zoom, blur, touch, no invented background OK')
        glyphs=sk.Surface(564,104);glyphs.getCanvas().clear(0);icons(glyphs.getCanvas(),night)
        g=glyphs.makeImageSnapshot()
        def render(x,lift,nav=True,**p):return arr(glass(empty(),g,x,lift,night=night,nav=nav,params=p))
        a=render(270,1)
        b=render(270,1,optic=[.97,.94,0,.79])
        assert np.max(abs(a-b))>10
        assert np.max(abs(a-render(270,1,surface=[2.1,0,.93,int(night)])))>5
        for x in [90,270,450]:
            ref=render(x,0)
            opaque=arr(g)[:,:,3]==255
            assert np.array_equal(ref[opaque],arr(g)[opaque])
            assert not np.any(ref[94:,:,3])
            assert np.array_equal(render(x,1,False)[:,:,3],arr(g)[:,:,3])
        # Exact screenshot row and system inset. No second bar under the icons.
        blank=empty(656,157)
        for cx in [102,328,554]:
            pic=arr(glass(blank,blank,params={'shape':[88,56,2.625,1],'motion':[0,0,cx,73]}))
            y,x=np.where(pic[:,:,3]>0)
            assert abs(x.mean()+.5-cx)<.51 and abs(y.mean()+.5-73)<.51
            assert y.max()+1852<2000 and x.max()-x.min()<177
        print('Glyph coverage, glint, icon alpha and S24 lens bounds OK',night)
def movie(trace,filename):
    ff=subprocess.Popen(['ffmpeg','-loglevel','error','-y','-f','rawvideo','-pix_fmt','rgba','-s','640x640',
        '-r','60','-i','-','-an','-vcodec','libx264','-preset','veryfast','-crf','16','-pix_fmt','yuv420p',
        '-movflags','+faststart',filename],stdin=subprocess.PIPE)
    for i,x,lift,vel in np.loadtxt(trace):
        frame=sk.Surface(640,640);c=frame.getCanvas();c.clear(color('101521'))
        label(c,'LIQUID GLASS    /    NESQUIK',38,48,18,'a5bcff',True)
        label(c,'Lentille de navigation',38,104,39,'ffffff',True)
        mode='Appui' if i<92 or i>=270 else 'Glissement' if i<230 else 'Relâchement'
        label(c,mode,38,151,23,'b8c5ed')
        for night,y in [(True,217),(False,403)]:
            bg=sk.Surface(564,104);bg.getCanvas().clear(color('000000' if night else 'ffffff'));bg=bg.makeImageSnapshot();f=sk.Surface(564,104);f.getCanvas().clear(0);icons(f.getCanvas(),night)
            label(c,'SOMBRE' if night else 'CLAIR',38,y-10,15,'a5bcff',True)
            c.save()
            c.clipRRect(sk.RRect.MakeRectXY(sk.Rect.MakeXYWH(38,y,564,104),18,18),True)
            c.drawImage(bg,38,y)
            c.drawImage(glass(empty(),f.makeImageSnapshot(),x,lift,vel,night),38,y)
            c.restore()
            if lift>.03:c.drawCircle(x+50,y+121,4+4*lift,pen('cce5ff'))
        label(c,'SIMULATION SKIA   •   FOND SYNTHÉTIQUE',38,585,17,'9fb2da',True)
        label(c,'Shader du patch et ressorts Java · hors Android',38,614,17,'b1bbd4')
        ff.stdin.write(frame.makeImageSnapshot().toarray(colorType=rgb).tobytes())
    ff.stdin.close();assert ff.wait()==0
if __name__=='__main__':
    test()
    if len(sys.argv)>1:movie(*sys.argv[1:])
