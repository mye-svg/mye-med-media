package com.medmaster.app;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

/** A control that exists on the old home but has no native screen behind it yet. */
public class SoonActivity extends BaseActivity {

    static Intent intent(Context c, String title, String body) {
        Intent i = new Intent(c, SoonActivity.class);
        i.putExtra("title", title);
        i.putExtra("body", body);
        return i;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_soon);
        String title = getIntent().getStringExtra("title");
        String body = getIntent().getStringExtra("body");
        Ui.header(this, title, getString(R.string.soon_sub), true);
        ((TextView) findViewById(R.id.soon_title)).setText(title == null ? "" : title);
        ((TextView) findViewById(R.id.soon_body)).setText(body == null ? getString(R.string.soon_body) : body);
    }
}
