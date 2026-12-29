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
        # Check separate passes on the same local pixels. No Android view is simulated here.
        for W,H in [(630,102),(630,174),(630,312),(114,76),(96,96)]:
            surface=sk.Surface(W,H);c=surface.getCanvas();c.clear(0)
            r=min(H*.5,54)
            c.drawRoundRect(sk.Rect.MakeWH(W,H),r,r,pen('303030' if night else 'f8f8f8'))
            c.drawRect(sk.Rect.MakeXYWH(W//2,20,3,H-40),pen('ffffff' if night else '000000'))
            c.drawRect(sk.Rect.MakeXYWH(24,22,10,20),pen('0080ff'))
            fg=surface.makeImageSnapshot(); e=empty(W,H)
            def apply(input,kind,down=0,**params):
                props={'shape':[W/2,r,2,kind],'motion':[down,0,W/2,H/2],'focus':[W*.3,H*.5]}
                props.update(params)
                return arr(glass(input,e,night=night,params=props))
            local=apply(fg,2);held=apply(fg,2,1)
            assert local[0,0,3]==0 and 140<local[H//2,W//2+12,3]<205
            assert np.array_equal(held[22:42,24:34],arr(fg)[22:42,24:34])
            assert np.array_equal(held[20:H-20,W//2:W//2+3],arr(fg)[20:H-20,W//2:W//2+3])
            assert abs(held-local).max()>4
            bg=field(night,0,W,H);optical=apply(bg,-1,1)
            assert np.array_equal(optical[0,0],arr(bg)[0,0])
            assert np.abs(optical-apply(field(night,1,W,H),-1,1)).max()>20
            for key,setting in [('optic',[0,.94,.91,.79]),('optic',[.97,0,.91,.79]),('optic',[.97,.94,0,.79]),('surface',[0,1.02,.93,int(night)])]:
                assert np.abs(optical-apply(bg,-1,1,**{key:setting})).max()>3
            print('Skia local/backdrop',night,W,H,'scroll, optics, cursor, attachment color and alpha OK')
        # Four rows inside the final card. Preserve label contrast and
        # verify that pressure changes pixels near the finger, not every row.
        for W,H,dp in [(398,402,1.575),(646,672,2.625)]:
            card=sk.Surface(W,H);c=card.getCanvas();c.clear(0)
            r=22*dp
            c.drawRoundRect(sk.Rect.MakeWH(W,H),r,r,pen('303030' if night else 'f8f8f8'))
            for row in range(4):
                y=int(H*(row+.5)/4)
                c.drawRect(sk.Rect.MakeXYWH(W*.5,y-4,W*.3,8),pen('ffffff' if night else '000000'))
            source=card.makeImageSnapshot()
            def popup(row,pressure):
                return arr(glass(source,empty(W,H),night=night,params={'shape':[W/2,r,dp,3],
                    'motion':[pressure,0,W/2,H/2],'focus':[W*.30,H*(row+.5)/4]}))
            idle=popup(0,0)
            assert idle[0,0,3]==0 and 200<idle[H//2,W//2,3]<245
            for row in range(4):
                y=int(H*(row+.5)/4)
                pressed=popup(row,1)
                assert np.array_equal(pressed[y,W*3//5],arr(source)[y,W*3//5])
                delta=np.abs(pressed-idle).sum(axis=(1,2))
                assert delta.max()>100 and np.argmax([v.sum() for v in np.array_split(delta,4)])==row
            print('Skia popup: four touch locations, alpha and contrast OK',night,W,H)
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
def composer(night,t,x,lift):
    w,h=564,88
    sheet=sk.Surface(w,h);c=sheet.getCanvas()
    c.clear(color('131824' if night else 'e5ecff'))
    pos=100+76*np.sin(t*.032)
    c.drawRoundRect(sk.Rect.MakeXYWH(pos,-14,222,140),30,30,pen('593164' if night else 'efbdda'))
    c.drawRoundRect(sk.Rect.MakeXYWH(pos+240,-24,160,130),26,26,pen('164467' if night else 'a3ddfc'))
    for i in range(7):
        a=(i*30-t*0.75)%190-20
        c.drawLine(pos+16,a,pos+140+i%3*24,a,pen('955785' if night else 'e99fca',5))
    fg=sk.Surface(w,h);f=fg.getCanvas();f.clear(0)
    f.drawRoundRect(sk.Rect.MakeWH(w,h),44,44,pen('303030' if night else 'f8f8f8'))
    tint='ffffff' if night else '0e1725'
    f.drawLine(31,44,59,44,pen(tint,3));f.drawLine(45,30,45,58,pen(tint,3))
    label(f,'Envoyer un message à Dots',90,52,24,tint)
    f.drawRoundRect(sk.Rect.MakeXYWH(511,23,17,31),9,9,pen(tint,3))
    f.drawArc(sk.Rect.MakeXYWH(505,29,29,31),0,180,False,pen(tint,3))
    f.drawLine(519,60,519,68,pen(tint,3))
    def render(source,kind):
        return glass(source,empty(w,h),night=night,params={'shape':[282,44,2,kind],
          'motion':[lift,0,282,44],'focus':[x+12,44]})
    out=sk.Surface(w,h);cv=out.getCanvas();cv.clear(0)
    cv.drawImage(render(sheet.makeImageSnapshot(),-1),0,0)
    cv.drawImage(render(fg.makeImageSnapshot(),2),0,0)
    return out.makeImageSnapshot()
def movie(trace,filename):
    ff=subprocess.Popen(['ffmpeg','-loglevel','error','-y','-f','rawvideo','-pix_fmt','rgba','-s','640x760',
        '-r','30','-i','-','-an','-vcodec','libx264','-preset','veryfast','-crf','15','-pix_fmt','yuv420p',
        '-movflags','+faststart',filename],stdin=subprocess.PIPE)
    for i,x,lift,vel in np.loadtxt(trace)[::2]:
        frame=sk.Surface(640,760);c=frame.getCanvas();c.clear(color('101521'))
        label(c,'NESQUIK    /    0.4.59',38,43,17,'a5bcff',True)
        label(c,'Saisie et navigation',38,98,38,'ffffff',True)
        for night,y in [(True,174),(False,440)]:
            label(c,'SOMBRE' if night else 'CLAIR',38,y-14,15,'a5bcff',True)
            c.save()
            c.clipRRect(sk.RRect.MakeRectXY(sk.Rect.MakeXYWH(38,y,564,194),24,24),True)
            c.drawRect(sk.Rect.MakeXYWH(38,y,564,194),pen('000000' if night else 'ffffff'))
            c.drawImage(composer(night,i,x,lift),38,y)
            iconsLayer=sk.Surface(564,104);iconsLayer.getCanvas().clear(0);icons(iconsLayer.getCanvas(),night)
            c.drawImage(glass(empty(),iconsLayer.makeImageSnapshot(),x,lift,vel,night),38,y+90)
            c.restore()
        label(c,'SIMULATION SKIA    /    FOND SYNTHÉTIQUE',38,697,17,'9fb2da',True)
        label(c,'Deux passes avec réfraction du fond · hors Android',38,729,17,'b1bbd4')
        ff.stdin.write(frame.makeImageSnapshot().toarray(colorType=rgb).tobytes())
    ff.stdin.close();assert ff.wait()==0
if __name__=='__main__':
    test()
    if len(sys.argv)>1:movie(*sys.argv[1:])
