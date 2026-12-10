package com.medmaster.app;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

/** Self-update screen: shows the installed version, asks version.json, and proves the install path. */
public class UpdateActivity extends Activity {

    private TextView tvLocal, tvRemote, tvInstall;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_update);

        Ui.header(this, getString(R.string.update_title), "تحديث ذاتي · DownloadManager + FileProvider", true);

        tvLocal = (TextView) findViewById(R.id.tv_local);
        tvRemote = (TextView) findViewById(R.id.tv_remote);
        tvInstall = (TextView) findViewById(R.id.tv_install);
        TextView check = (TextView) findViewById(R.id.b_check);
        TextView test = (TextView) findViewById(R.id.b_test);
        Theme.primary(check);
        Theme.secondary(test);

        tvLocal.setText("النسخة المثبتة: " + installed());
        tvRemote.setText("آخر نسخة على السيرفر: —");
        tvInstall.setText("لسه ما اتجربش");

        check.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { askServer(); }
        });
        test.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { tvInstall.setText(Updater.installPathReport(UpdateActivity.this)); }
        });

        if (getIntent().getBooleanExtra("probe", false)) {
            tvInstall.setText(Updater.installPathReport(this));
        }
        if (getIntent().getBooleanExtra("check", false)) askServer();
        if (getIntent().getBooleanExtra("download", false)) {
            tvRemote.setText("بينزّل الـAPK اللي على السيرفر…");
            Updater.testDownload(this, new Updater.VersionCb() {
                @Override public void onVersion(int code, String name, String apk) {
                    tvRemote.setText("السيرفر: " + name + " (" + code + ")\nبينزّل: " + apk);
                }

                @Override public void onError(String message) {
                    tvRemote.setText("فشل التنزيل: " + message);
                }
            });
        }
    }

    private void askServer() {
        tvRemote.setText("بيسأل السيرفر…");
        Updater.fetchVersion(this, new Updater.VersionCb() {
            @Override public void onVersion(int code, String name, String apk) {
                String newer = code > codeOf() ? " · فيه تحديث" : " · مفيش تحديث";
                tvRemote.setText("آخر نسخة على السيرفر: " + name + " (" + code + ")" + newer
                        + (apk.isEmpty() ? "" : "\n" + apk));
            }

            @Override public void onError(String message) {
                tvRemote.setText("مش قادر أوصل للسيرفر: " + message);
            }
        });
    }

    private String installed() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName + " (" + pi.versionCode + ")";
        } catch (Throwable t) {
            return "?";
        }
    }

    private int codeOf() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        } catch (Throwable t) {
            return 0;
        }
    }
}
