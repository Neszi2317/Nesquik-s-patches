package com.x.ui.common.text;
import kotlin.jvm.functions.Function0;
import com.x.icons.b;
public final class n {
 public static int renders;
 public static b icon;
 public static String label;
 public static Function0<?> onClick;
 public static void b(b i,Object m,Object shape,String text,Function0<?> action,Object c,int f,int defaults){
   renders++; icon=i; label=text; onClick=action;
 }
}
