package com.medmaster.app;

import android.app.Activity;
import android.content.Context;

/** Every screen inherits the chosen UI language from here. */
public class BaseActivity extends Activity {

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    /** every screen counts as a day of use, so the streak on the home screen is real */
    @Override protected void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        Stats.touch(this);
    }
}
