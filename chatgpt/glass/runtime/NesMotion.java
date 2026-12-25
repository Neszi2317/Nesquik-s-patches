final class NesMotion {
    float x=Float.NaN, goal, velocity, lift, rise;
    boolean pressed, dragging;
    static float clamp(float x,float min,float max){return Math.max(min, Math.min(max,x));}
    static float center(int index,int count,float width,boolean rtl){
        return ((rtl?count-1-index:index)+0.5f)*width/count;
    }
    static int nearest(float x,int count,float width,boolean rtl){
        int i=(int)clamp(x*count/width,0,count-1);
        return rtl?count-1-i:i;
    }
    void select(float position,boolean jump){
        goal=position;
        if(jump||Float.isNaN(x)){x=goal;velocity=0;}
    }
    void drag(float position,float width,int count){
        float r=width/count*0.5f;
        float p=clamp(position,r,width-r);
        velocity=0.6f*velocity+0.4f*(p-x)*60f;
        x=goal=p;
        dragging=true;
    }
    boolean advance(float elapsed,float spring,float speed){
        float t=clamp(elapsed,.001f,.048f)*speed;
        int n=(int)Math.ceil(t*180);
        float dt=t/n;
        float damping=clamp(1.05f-.40f*spring,.48f,1.05f);
        for(int i=0;i<n;i++){
            rise+=(1040*((pressed?1:0)-lift)-64*damping*rise)*dt;
            lift+=rise*dt;
            if(dragging) velocity*=Math.max(0,1-18*dt);
            else { velocity+=(525*(goal-x)-46*damping*velocity)*dt; x+=velocity*dt; }
        }
        if(Math.abs(x-goal)<.10f&&Math.abs(velocity)<.75f){x=goal;velocity=0;}
        if(Math.abs(lift-(pressed?1:0))<.002f&&Math.abs(rise)<.025f){lift=pressed?1:0;rise=0;}
        return x!=goal||velocity!=0||rise!=0||lift!=(pressed?1:0);
    }
}
