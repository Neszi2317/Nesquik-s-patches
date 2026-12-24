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

    static float normalized(float value) {
        return Float.isFinite(value) ? Math.max(0, Math.min(1, value)) : 0;
    }

    // X's press scale is 1.0 at rest. Use the native lift too, including a held drag.
    static float lift(float scale, float spring, float motion) {
        float pressure=Math.max(normalized((scale-1f)/.0393f),normalized(spring));
        return Math.max(pressure, .66f*normalized(motion));
    }

    // A second copy of the Morphe shader samples the unblurred Haze source.
    // The capsule keeps its existing frost. A tap never sharpens the rest of the bar.
    static float[] droplet(float[] bar,float lift,int chroma,int power) {
        lift=normalized(lift);
        if (lift<=.015f || bar[25]<=0 || power<=0) return null;
        final float strength=normalized(power/100f), d=bar[30];
        float t=lift-1f;
        float raised=Math.min(1.055f,1+2.35f*t*t*t+1.35f*t*t);
        float stretch=bar[32];
        float midX=(bar[20]+bar[22])*.5f, midY=bar[3]+bar[5]*.5f;
        float width=Math.min(bar[4],(bar[22]-bar[20])*(1+strength*(.085f*raised+.12f*stretch)));
        float height=Math.min(bar[5],bar[5]*(.95f+.11f*raised)*(1-.045f*stretch));
        float left=Math.max(bar[2],Math.min(midX-width*.5f,bar[2]+bar[4]-width));
        float r=Math.min(width,height)*.5f;
        float alpha=bar[25]*Math.min(1,1.35f*lift);
        float[] lens=bar.clone();
        lens[2]=left; lens[3]=midY-height*.5f;
        lens[4]=width; lens[5]=height; lens[6]=lens[7]=r;
        lens[9]=bar[9]*(.85f+.35f*strength);
        lens[10]=r*.88f;
        lens[11]=bar[11]*normalized(chroma/100f)*1.6f;
        lens[12]=bar[12]*(1+.32f*raised);
        lens[14]=bar[14]*(bar[13]==1?.45f:.25f);
        lens[25]=lens[26]=0; // no nested selection bubble
        lens[27]=(bar[13]==1?.34f:.16f)*strength;
        lens[28]=12*d; lens[29]=3.5f*d;
        lens[34]=alpha;
        lens[36]=midX; lens[37]=midY;
        lens[38]=strength*lift;
        lens[39]=1;
        bar[25]*=1-alpha;
        return lens;
    }
}
