package android.view;

public class View {
    private float alpha = 1;
    private int accessibility;
    public float getAlpha() { return alpha; }
    public void setAlpha(float value) { alpha = value; }
    public int getImportantForAccessibility() { return accessibility; }
    public void setImportantForAccessibility(int value) { accessibility = value; }
    public interface OnClickListener { void onClick(View view); }
}
