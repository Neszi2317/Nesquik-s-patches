package app.morphe.extension.newx.liquidglass;

/** Parameters in Haze sample pixels, in the order of the Morphe AGSL uniforms. */
final class Optics {
    static float high(long v) { return Float.intBitsToFloat((int)(v >>> 32)); }
    static float low(long v) { return Float.intBitsToFloat((int)v); }

    static float[] values(long sample, long origin, long size, float density, boolean light,
                          int count, float position, boolean rtl, int bend, int shine, int transparency, float openness) {
        float sw=high(sample), sh=low(sample), x=high(origin), y=low(origin), w=high(size), h=low(size);
        if (!(sw>0 && sh>0 && sw<=16384 && sh<=16384 && w>=h-1 && h>=4 && w<=sw+2 && h<=sh+2
                && x>=-1 && y>=-1 && x+w<=sw+2 && y+h<=sh+2 && density>0 && density<=12)) return null;
        float ref=bend/100f, gloss=shine/100f, radius=Math.min(h,w)/2;
        // The dock contracts to a single tab. Hide the lens once slots overlap.
        float edge=Math.min(4*density,h*.1f);
        boolean lens=count>=2 && count<=12 && position>=0 && position<=count-1
                && openness>.05f && w>h*1.25f;
        float slot=lens?(w-2*edge)/count:0;
        float width=lens?Math.min(Math.max(54*density,Math.min(Math.max(77*density,slot),slot+8*density)),slot*1.18f):0;
        float at=rtl?count-1-position:position;
        float left=lens?x+edge+at*(w-2*edge-width)/(count-1):0, right=left+width;
        float stretch=lens?Math.abs(position-Math.round(position))*2:0;
        float tint=light?1f:0f;
        return new float[]{
            sw,sh,x,y,w,h,radius,radius,0,
            ref==0?0:(5.5f+15*ref)*density, Math.min(h*.44f,(20+12*ref)*density),
            3.55f*ref*density,.95f*gloss,light?0:1,1-transparency/100f,tint,tint,tint,
            gloss,1.24f,left,y+edge,right,y+h-edge,Math.min(right-left,h-2*edge)/2,
            lens?openness:0,lens && ref>0?1:0,0,0,0,density,1,stretch,0,1,0,0,0,0,0
        };
    }
}
