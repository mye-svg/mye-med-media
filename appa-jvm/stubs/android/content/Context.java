package android.content;

import java.io.File;

/** JVM stand-in, only the members ContentUpdater touches. */
public class Context {
    public static final int MODE_PRIVATE = 0;
    public Context getApplicationContext() { return this; }
    public File getFilesDir() { return new File("/tmp/jvm-app/files"); }
    public File getCacheDir() { return new File("/tmp/jvm-app/cache"); }
    public SharedPreferences getSharedPreferences(String name, int mode) { return null; }
}
