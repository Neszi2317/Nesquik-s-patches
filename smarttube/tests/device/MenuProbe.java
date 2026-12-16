package fr.nesquik.tv.test;
import android.app.*;
import android.content.*;
import android.os.*;
import android.util.Log;
import android.view.accessibility.AccessibilityNodeInfo;
import java.lang.reflect.*;
import java.util.List;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

/** Exercise the injected menu and Android text editing in the actual patched process. */
public class MenuProbe extends Probe {
    static String testId="BCDEFGHIJKL", value="00:12-00:27 M\n02:40-02:42 S\n01:04:15-01:04:39 Z(40,100,200,500)";
    @Override public Activity newActivity(ClassLoader loader, String name, Intent intent)
            throws IllegalAccessException,InstantiationException,ClassNotFoundException {
        if (name.endsWith(".SplashActivity")) return new MenuScreen();
        return super.newActivity(loader,name,intent);
    }
    public static class MenuScreen extends Activity {
        public void onCreate(Bundle b) {
            super.onCreate(b);
            try {
                Video video=new Video(); video.videoId=testId;
                getSharedPreferences("nesquik.tv.segments.v1",0).edit().remove("video."+testId).apply();
                Class<?> c=cls(base+"common.app.presenters.dialogs.menu.VideoMenuPresenter");
                Object menu=c.getMethod("instance",Context.class).invoke(null,this);
                Field v=c.getDeclaredField("mVideo"); v.setAccessible(true); v.set(menu,video);
                Field d=c.getDeclaredField("mDialogPresenter");d.setAccessible(true);
                Object dialog=d.get(menu);
                Field f=dialog.getClass().getDeclaredField("mCategories");f.setAccessible(true);
                List<?> categories=(List<?>)f.get(dialog);
                int initial=categories.size();
                Method add=c.getDeclaredMethod("appendReturnToBackgroundVideoButton");add.setAccessible(true);
                add.invoke(menu);
                Object entry=categories.get(initial);
                Object option=((List<?>)entry.getClass().getField("options").get(entry)).get(0);
                String title=option.getClass().getMethod("getTitle").invoke(option).toString().trim();
                log("menu="+title);
                if(!title.equals("Masquer des passages"))throw new AssertionError(title);
                option.getClass().getMethod("onSelect",boolean.class).invoke(option,true);
            } catch(Throwable t){Log.e("SegmentProbe","menu error",t);}
        }
    }
    static AccessibilityNodeInfo find(AccessibilityNodeInfo node,boolean edit) {
        if(node==null)return null;
        if(edit ? node.isEditable() : "Enregistrer".equalsIgnoreCase(String.valueOf(node.getText())))return node;
        for(int i=0;i<node.getChildCount();i++){
            AccessibilityNodeInfo match=find(node.getChild(i),edit);
            if(match!=null)return match;
        }
        return null;
    }
    AccessibilityNodeInfo locate(boolean edit) {
        for(int i=0;i<24;i++){
            SystemClock.sleep(500);
            AccessibilityNodeInfo n=find(getUiAutomation().getRootInActiveWindow(),edit);
            if(n!=null)return n;
        }
        throw new AssertionError("Android control "+edit);
    }
    @Override public void onStart(){
        try{
            super.onStart();
            AccessibilityNodeInfo text=locate(true);
            log("focus="+text.isFocused()+" multiline="+text.isMultiLine());
            Bundle b=new Bundle();
            b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value);
            if(!text.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b))throw new AssertionError("edit");
            SystemClock.sleep(3500);
            if(!locate(false).performAction(AccessibilityNodeInfo.ACTION_CLICK))throw new AssertionError("save");
            SystemClock.sleep(1500);
            if(!value.equals(getTargetContext().getSharedPreferences("nesquik.tv.segments.v1",0)
                    .getString("video."+testId,null)))throw new AssertionError("storage");
            log("menu test passed");
            finish(Activity.RESULT_OK,new Bundle());
        }catch(Throwable t){Log.e("SegmentProbe","menu test failed",t);finish(Activity.RESULT_CANCELED,new Bundle());}
    }
}
