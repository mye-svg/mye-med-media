package com.medmaster.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.widget.LinearLayout;
import android.widget.Toast;

final class SourceButton {
    static void add(Activity owner, LinearLayout host, String label, String url) {
        host.addView(Blocks.btn(owner, label, false, v -> {
            try { owner.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
            catch (ActivityNotFoundException e) {
                Toast.makeText(owner, S.t(owner, "مفيش متصفح على الجهاز.", "No browser on this phone."), Toast.LENGTH_SHORT).show();
            }
        }));
    }
}
