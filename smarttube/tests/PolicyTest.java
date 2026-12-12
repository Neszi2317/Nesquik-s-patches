package fr.nesquik.tv;
import java.util.Random;
public final class PolicyTest {
    static void check(boolean value) { if (!value) throw new AssertionError(); }
    public static void main(String[] args) {
        String list = "02:40-02:42\n00:12-00:27\n04:15-04:39\n07:09-07:38\n00:26-00:28\n00:28-00:29\n00:12-00:27\n61:10.1-01:01:14";
        Segments s = Segments.parse(list);
        check(s.toString().equals("00:12-00:29\n02:40-02:42\n04:15-04:39\n07:09-07:38\n01:01:10.100-01:01:14"));
        for (String invalid : new String[]{"01:00-00:59","00:00-00:00","00:60-02:03","01:60:00-04:00:00","x","01:00-01:10,02:00-02:10"}) {
            try { Segments.parse("00:00-00:12\n"+invalid); throw new AssertionError(); }
            catch (IllegalArgumentException ex) { check("2".equals(ex.getMessage())); }
        }
        Policy p = new Policy(s,250);
        check(p.hide(-1) && !p.hide(11749) && p.hide(11750) && p.hide(29249) && !p.hide(29250));
        check(p.delay(11500,2)==125 && p.delay(11500,0.5f)==500);
        check(!new Policy(Segments.EMPTY,250).hide(-1));
        Random random = new Random(12);
        for (int i=0;i<100;i++) {
            boolean[] expected = new boolean[3600];
            StringBuilder rows = new StringBuilder();
            for(int j=0;j<100;j++){
                int a=random.nextInt(3550), b=a+random.nextInt(49)+1;
                java.util.Arrays.fill(expected,a,b,true);
                rows.append(Segments.clock(a*1000L)).append('-').append(Segments.clock(b*1000L)).append('\n');
            }
            Policy actual=new Policy(Segments.parse(rows.toString()),0);
            for(int t=0;t<3600;t++) check(expected[t]==actual.hide(t*1000L));
        }
        System.out.println("OK — parsing, canonical form, margins, speed, 360000 time samples");
    }
}
