package android.content.res;
import java.io.*;
public class AssetManager {
    public static final int ACCESS_STREAMING=2;
    public InputStream open(String name,int mode) throws IOException {
        return new FileInputStream(System.getProperty("assets")+"/"+name);
    }
}
