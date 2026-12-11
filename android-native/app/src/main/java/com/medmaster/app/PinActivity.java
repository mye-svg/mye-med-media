package com.medmaster.app;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

/** Put MYE_N on the home screen so it opens with one tap. */
public class PinActivity extends BaseActivity {

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "تثبيت التطبيق", "Pin the app"),
                S.t(this, "أيقونة على الشاشة الرئيسية", "a home screen icon"), true);
        host.addView(Blocks.p(this, S.t(this,
                "التطبيق بيفتح من غير إنترنت، فتثبيته على الشاشة الرئيسية بيخليه على بعد دوسة واحدة. لو الأيقونة موجودة بالفعل مش هيحصل حاجة.",
                "The app works offline, so a home screen icon puts it one tap away. If the icon is already there, nothing changes.")));
        host.addView(Blocks.btn(this, S.t(this, "ثبّت الأيقونة", "Pin the icon"), true, new View.OnClickListener() {
            @Override public void onClick(View v) { pin(); }
        }));
        host.addView(Blocks.h2(this, S.t(this, "لو الزر مشتغلش", "If the button does nothing")));
        host.addView(Blocks.mono(this, Bidi.wrap(S.t(this,
                "· افتح درج التطبيقات، اضغط مطولاً على MYE_N، واسحبها للشاشة الرئيسية.\n"
                + "· على شاومي وسامسونج ممكن تحتاج تفعيل صلاحية إنشاء الاختصارات من الإعدادات.",
                "· Open the app drawer, long press MYE_N and drag it to the home screen.\n"
                + "· On Xiaomi and Samsung you may need to allow shortcut creation in settings."))));
    }

    private void pin() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ShortcutManager sm = (ShortcutManager) getSystemService(SHORTCUT_SERVICE);
                if (sm != null && sm.isRequestPinShortcutSupported()) {
                    ShortcutInfo info = new ShortcutInfo.Builder(this, "mye-home")
                            .setShortLabel("MYE_N")
                            .setLongLabel(getString(R.string.app_name))
                            .setIcon(Icon.createWithResource(this, R.mipmap.ic_launcher))
                            .setIntent(new Intent(this, MainActivity.class).setAction(Intent.ACTION_MAIN))
                            .build();
                    sm.requestPinShortcut(info, null);
                    Toast.makeText(this, S.t(this, "وافق على الإضافة في النافذة اللي ظهرت.", "Confirm the add prompt."), Toast.LENGTH_LONG).show();
                    return;
                }
            }
            Intent legacy = new Intent("com.android.launcher.action.INSTALL_SHORTCUT");
            legacy.putExtra(Intent.EXTRA_SHORTCUT_NAME, getString(R.string.app_name));
            legacy.putExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE,
                    Intent.ShortcutIconResource.fromContext(this, R.mipmap.ic_launcher));
            legacy.putExtra(Intent.EXTRA_SHORTCUT_INTENT, new Intent(this, MainActivity.class));
            sendBroadcast(legacy);
            Toast.makeText(this, S.t(this, "طلبنا إضافة الأيقونة.", "Asked for the icon."), Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, S.t(this, "الشاشة الرئيسية رفضت الطلب. اعملها من درج التطبيقات.", "The launcher refused. Do it from the app drawer."), Toast.LENGTH_LONG).show();
        }
    }
}
