package android.content.res;
public class Resources {
    public int getIdentifier(String name,String type,String pkg){return name.endsWith("_on")?2:1;}
    public android.util.DisplayMetrics getDisplayMetrics(){return new android.util.DisplayMetrics();}
}
