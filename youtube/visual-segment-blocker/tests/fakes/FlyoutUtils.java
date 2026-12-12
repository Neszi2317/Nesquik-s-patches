package app.morphe.extension.youtube.patches.utils;
public class FlyoutUtils {
    public static String id="", label;
    public static android.graphics.drawable.Drawable lastIcon;
    public static android.view.View.OnClickListener action;
    public static String getFlyoutVideoId(){return id;}
    public static void dismissFlyout(){id="";}
    public static int addFlyoutButton(Object menu,android.graphics.drawable.Drawable icon,
            String name,android.view.View.OnClickListener click,int index){
        lastIcon=icon; label=name; action=click; return index+1;
    }
}
