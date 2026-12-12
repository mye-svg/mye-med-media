package com.medmaster.app;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

/** Self-update screen: shows the installed version, asks version.json, and proves the install path. */
public class UpdateActivity extends BaseActivity {

    private TextView tvLocal, tvRemote, tvInstall;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_update);

        Ui.header(this, getString(R.string.update_title), getString(R.string.update_sub), true);

        tvLocal = (TextView) findViewById(R.id.tv_local);
        tvRemote = (TextView) findViewById(R.id.tv_remote);
        tvInstall = (TextView) findViewById(R.id.tv_install);
        TextView check = (TextView) findViewById(R.id.b_check);
        TextView test = (TextView) findViewById(R.id.b_test);
        Theme.primary(check);
        Theme.secondary(test);

        tvLocal.setText(getString(R.string.update_installed, installed()));
        tvRemote.setText(R.string.update_server_idle);
        tvInstall.setText(R.string.update_untested);

        check.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { askServer(); }
        });
        test.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { tvInstall.setText(Updater.installPathReport(UpdateActivity.this)); }
        });

        if (getIntent().getBooleanExtra("verify", false)) {
            tvInstall.setTextSize(11);
            tvInstall.setText("بيختبر التحقق…");
            UpdateProof.run(this, new UpdateProof.Cb() {
                @Override public void onReport(String text) { tvInstall.setText(text); }
            });
        }
        if (getIntent().getBooleanExtra("verifydl", false)) {
            tvInstall.setTextSize(11);
            tvInstall.setText("بينزّل النسخة المنشورة ويتحقق منها…");
            UpdateProof.runDownloadCheck(this, new UpdateProof.Cb() {
                @Override public void onReport(String text) { tvInstall.setText(text); }
            });
        }
        if (getIntent().getBooleanExtra("probe", false)) {
            tvInstall.setText(Updater.installPathReport(this));
        }
        if (getIntent().getBooleanExtra("check", false)) askServer();
        if (getIntent().getBooleanExtra("download", false)) {
            tvRemote.setText(R.string.update_downloading);
            Updater.testDownload(this, new Updater.VersionCb() {
                @Override public void onVersion(int code, String name, String apk) {
                    tvRemote.setText(getString(R.string.update_server, name + " (" + code + ")") + "\n" + apk);
                }

                @Override public void onError(String message) {
                    tvRemote.setText(getString(R.string.update_unreachable, message));
                }
            });
        }
    }

    private void askServer() {
        tvRemote.setText(R.string.update_asking);
        Updater.fetchVersion(this, new Updater.VersionCb() {
            @Override public void onVersion(int code, String name, String apk) {
                String newer = code > codeOf() ? " · فيه تحديث" : " · مفيش تحديث";
                tvRemote.setText("آخر نسخة على السيرفر: " + name + " (" + code + ")" + newer
                        + (apk.isEmpty() ? "" : "\n" + apk));
            }

            @Override public void onError(String message) {
                tvRemote.setText(getString(R.string.update_unreachable, message));
            }
        });
    }

    private String installed() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName + " (" + pi.versionCode + ")";
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "UpdateActivity.java:81: " + t);
            return "?";
        }
    }

    private int codeOf() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "UpdateActivity.java:89: " + t);
            return 0;
        }
    }
}
