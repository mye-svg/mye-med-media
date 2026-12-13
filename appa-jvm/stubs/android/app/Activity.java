package android.app;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
public class Activity extends Context {
    public boolean isFinishing() { return false; }
    public PackageManager getPackageManager() { return new PackageManager(); }
    public String getPackageName() { return "com.medmaster.app"; }
    public void startActivity(Intent i) { }
}
