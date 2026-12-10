package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

/**
 * One screen for everything that opens an outside page: if the address is set it opens the page in
 * the isolated viewer, and if it is not set yet it says so and offers the site meanwhile.
 */
public class LinkActivity extends BaseActivity {

    public static final String TITLE_AR = "title_ar";
    public static final String TITLE_EN = "title_en";
    public static final String URL = "url";
    public static final String ABOUT_AR = "about_ar";
    public static final String ABOUT_EN = "about_en";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        String url = getIntent().getStringExtra(URL);
        String titleAr = getIntent().getStringExtra(TITLE_AR);
        String titleEn = getIntent().getStringExtra(TITLE_EN);

        if (Links.live(url)) {
            Intent i = new Intent(this, AtlasViewActivity.class);
            i.putExtra(AtlasViewActivity.URL, url);
            i.putExtra(AtlasViewActivity.TITLE, S.t(this, titleAr, titleEn));
            startActivity(i);
            finish();
            return;
        }

        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, titleAr, titleEn), S.t(this, "بيتفتح من جوه التطبيق", "opens inside the app"), true);
        String aboutAr = getIntent().getStringExtra(ABOUT_AR);
        String aboutEn = getIntent().getStringExtra(ABOUT_EN);
        if (aboutAr != null) host.addView(Blocks.p(this, S.t(this, aboutAr, aboutEn == null ? aboutAr : aboutEn)));
        host.addView(Blocks.h2(this, S.t(this, "اللينك لسه مش متوصل", "The address is not live yet")));
        host.addView(Blocks.p(this, S.t(this,
                "المحتوى ده بيتفتح من لينك واحد، واللينك مش متوصل في النسخة اللي معاك. أول ما يتوصل، البند بيفتح المحتوى على طول من غير تحديث للتطبيق لو اللينك من السيرفر.",
                "This content opens from a single address, and that address is not connected in your copy. Once it is, the item opens the content straight away.")));
        host.addView(Blocks.btn(this, S.t(this, "افتح موقع MYE", "Open the MYE site"), true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(LinkActivity.this, AtlasViewActivity.class);
                i.putExtra(AtlasViewActivity.URL, Links.SITE);
                i.putExtra(AtlasViewActivity.TITLE, "MYE");
                startActivity(i);
                finish();
            }
        }));
    }
}
