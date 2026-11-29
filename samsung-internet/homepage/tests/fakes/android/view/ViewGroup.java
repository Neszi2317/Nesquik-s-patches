package android.view;

import android.content.Context;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;

public class ViewGroup extends View {
    private final Context context;
    private final ArrayList<View> children = new ArrayList<>();
    private Drawable background;
    private int focus;

    public ViewGroup(Context context) { this.context = context; }
    public Context getContext() { return context; }
    public Drawable getBackground() { return background; }
    public void setBackground(Drawable value) { background = value; }
    public int getChildCount() { return children.size(); }
    public View getChildAt(int i) { return children.get(i); }
    public void addView(View view) { children.add(view); }
    public void removeViewAt(int index) { children.remove(index); }
    public int getDescendantFocusability() { return focus; }
    public void setDescendantFocusability(int value) { focus = value; }
    public boolean isAttachedToWindow() { return true; }
}
