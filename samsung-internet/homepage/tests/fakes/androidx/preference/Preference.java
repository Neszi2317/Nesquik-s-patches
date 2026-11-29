package androidx.preference;

public class Preference {
    private final String key;
    private int order;

    public Preference(String key) { this.key = key; }
    public String getKey() { return key; }
    public int getOrder() { return order; }
    public void setOrder(int value) { order = value; }
    public void setPersistent(boolean value) {}
}
