package fr.nesquik.tv;

import java.util.*;

public final class MixedTest {
    // Reference model scans the raw ranges instead of using indexes or merged rows.
    public static void main(String[] args) {
        Random random=new Random(381);
        for(int batch=0;batch<50;batch++){
            StringBuilder spec=new StringBuilder();
            for(int i=0;i<60;i++){
                long start=random.nextInt(300000), end=start+1+random.nextInt(6000);
                String mode=new String[]{" M"," S"," Z(0,0,500,500)"," Z(700,300,150,300)"}[random.nextInt(4)];
                spec.append(Segments.clock(start)).append('-').append(Segments.clock(end)).append(mode).append('\n');
            }
            List<Segments.Range> rows=Segments.rows(spec.toString(),false);
            Segments list=Segments.parse(spec.toString());
            if(!list.toString().equals(Segments.parse(list.toString()).toString()))throw new AssertionError("format");
            Segments.Window window=new Segments.Window();
            for(int j=0;j<1000;j++){
                long t=random.nextInt(310000);
                int margin=random.nextInt(500);
                Set<String> expected=new HashSet<>();
                boolean black=false;
                long jump=-1;
                for(Segments.Range r:rows){
                    if(t>=r.start-margin && t<r.end+margin) {
                        if(r.zone==null)black=true;
                        else expected.add(r.zone.toString());
                    }
                    if(r.skip && t>=r.start && t<r.end)jump=Math.max(jump,r.end);
                }
                if(jump!=-1){
                    long prev;
                    do {
                        prev=jump;
                        for(Segments.Range r:rows)if(r.skip && r.start<=jump && r.end>jump)jump=r.end;
                    }while(prev!=jump);
                }
                window.update(list,t,margin,0);
                Set<String> actual=new HashSet<>();
                for(Segments.Zone z:window.visible)actual.add(z.toString());
                if(!actual.equals(expected) || black!=(list.distance(t,margin)<0) || jump!=list.skipTarget(t))
                    throw new AssertionError("batch "+batch+" at "+t);
            }
        }
        System.out.println("OK — 50000 random mixed positions, masks, rectangles and exact skip ends");
    }
}
