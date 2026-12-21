import androidx.compose.runtime.i.Composer;
import app.morphe.extension.newx.mediablur.BlurRuntime;
import com.x.ui.common.text.n;
import androidx.compose.ui.graphics.n0.Blurred;
import java.util.function.Consumer;
public final class Blur1253Test {
 public static final class NativeId { public final long a; NativeId(long value){a=value;} }
 public static final class Controller {public NativeId V(){return new NativeId(100L);} }
 public static final class Sheet {public Controller d(){return new Controller();} }
 public static final class Row {public final NativeId c;Row(long value){c=new NativeId(value);} }
 public static final class Media {public String a(){return "sample";}}
 static final Object BASE=new Object();
 static void row(long id, Composer c,Consumer<Composer> inner){BlurRuntime.scope(new Object[]{new Row(id),inner,null,null,null,null,c,0},6);}
 static void expect(boolean pass){if(!pass)throw new AssertionError();}
 static void thread(Composer c){
  int before=n.renders;
  row(100,c,r->expect(BlurRuntime.media(new Media(),BASE,r)==null));
  expect(n.renders==before+1 && n.icon.res()==1 && n.onClick!=null && n.label.contains("Activer"));
  n.onClick.invoke();
  row(100,c,r->expect(BlurRuntime.media(new Media(),BASE,r)==null));
  expect(n.icon.res()==2 && n.label.contains("Désactiver"));
  row(101,c,r->{
   Object effect = BlurRuntime.media(new Media(),BASE,r);
   if (Boolean.getBoolean("blur.test.reveal")) {
    expect(effect instanceof androidx.compose.ui.graphics.n0.Interactive);
    var interactive=(androidx.compose.ui.graphics.n0.Interactive) effect;
    expect(interactive.blur().base()==BASE && interactive.blur().effect()!=null);
    expect(interactive.input().a.invoke(new android.view.MotionEvent(android.view.MotionEvent.ACTION_DOWN)));
    expect(interactive.input().a.invoke(new android.view.MotionEvent(android.view.MotionEvent.ACTION_UP)));
    expect(BlurRuntime.media(new Media(),effect,r)==BASE);
   } else expect(effect instanceof Blurred b && b.base()==BASE && b.effect()!=null);
   expect(BlurRuntime.surface(1,r)==2);
  });
  expect(n.renders==before+2);
  n.onClick.invoke();
  row(101,c,r->expect(BlurRuntime.media(new Media(),BASE,r)==BASE));
 }
 public static void main(String[] args) {
  Composer c=new Composer(); Consumer<Composer> screen=Blur1253Test::thread;
  row(100,c,r->expect(BlurRuntime.media(new Media(),BASE,r)==null));
  expect(n.renders==0);
  BlurRuntime.scope(new Object[]{screen,new Controller(),null,null,c,0,0},4);
  BlurRuntime.scope(new Object[]{new Sheet(),null,null,null,screen,c,0,0},5);
  System.out.println("PASS: X 12.53 native header toggles reply blur in the detail and sheet; feed and root unchanged");
 }
}
