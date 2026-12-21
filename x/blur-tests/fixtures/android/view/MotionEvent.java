package android.view;
public final class MotionEvent {
 public static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3,ACTION_POINTER_DOWN=5;
 private final int type;
 public MotionEvent(int event){type=event;}
 public int getActionMasked(){return type;}
 public int getPointerCount(){return 1;}
 public float getX(){return 0;}
 public float getY(){return 0;}
}
