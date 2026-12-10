package com.medmaster.app;

import android.app.Activity;
import android.content.Context;

/** Every screen inherits the chosen UI language from here. */
public class BaseActivity extends BaseActivity {

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }
}
