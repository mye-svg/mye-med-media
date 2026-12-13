package android.content;

/** JVM stand-in, only the members ContentUpdater touches. */
public interface SharedPreferences {
    String getString(String key, String def);
    Editor edit();

    interface Editor {
        Editor putString(String key, String value);
        Editor remove(String key);
        void apply();
    }
}
