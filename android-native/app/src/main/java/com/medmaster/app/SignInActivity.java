package com.medmaster.app;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

/** Sign in with the account the reader already has on the site: an email code, nothing else. */
public class SignInActivity extends BaseActivity {

    private EditText email, code;
    private TextView status, send, verify;
    private LinearLayout step2;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "الدخول", "Sign in"),
                S.t(this, "بنفس حساب الموقع", "The same account as the site"), true);

        TextView lead = Blocks.p(this, S.t(this,
                "اكتب إيميلك، هنبعتلك كود 6 أرقام على نفس الإيميل. مفيش باسورد ومفيش حساب جديد.",
                "Type your email and we send a 6-digit code to it. No password, no new account."));
        lead.setTextColor(Theme.dim(this));
        host.addView(lead);

        email = Blocks.input(this, S.t(this, "الإيميل", "Email"), 0);
        email.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        host.addView(email);

        send = Blocks.btn(this, S.t(this, "ابعتلي كود", "Send me a code"), true, new View.OnClickListener() {
            @Override public void onClick(View v) { start(); }
        });
        host.addView(send);

        step2 = new LinearLayout(this);
        step2.setOrientation(LinearLayout.VERTICAL);
        step2.setVisibility(View.GONE);
        host.addView(step2);

        code = Blocks.input(this, S.t(this, "الكود (6 أرقام)", "The code (6 digits)"), InputType.TYPE_CLASS_NUMBER);
        step2.addView(code);

        verify = Blocks.btn(this, S.t(this, "دخول", "Sign in"), true, new View.OnClickListener() {
            @Override public void onClick(View v) { confirm(); }
        });
        step2.addView(verify);

        status = Blocks.p(this, "");
        status.setTextColor(Theme.dim(this));
        host.addView(status);

        if (Auth.signedIn(this)) {
            status.setText(S.t(this, "انت داخل بالفعل: ", "Already signed in: ") + Auth.email(this));
        }
    }

    private void start() {
        final String mail = email.getText().toString().trim();
        if (mail.length() < 5 || mail.indexOf('@') < 1) {
            status.setText(S.t(this, "اكتب إيميل صحيح.", "Type a valid email."));
            return;
        }
        send.setEnabled(false);
        status.setText(S.t(this, "بنبعت الكود…", "Sending the code…"));
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject body = new JSONObject();
                    body.put("email", mail);
                    body.put("locale", Lang.isArabic(SignInActivity.this) ? "ar" : "en");
                    final JSONObject r = Auth.post("/api/auth/email/start", body);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            send.setEnabled(true);
                            if (r.optBoolean("ok", false)) {
                                step2.setVisibility(View.VISIBLE);
                                code.requestFocus();
                                status.setText(S.t(SignInActivity.this,
                                        "الكود اتبعت على " + mail + ". اكتبه فوق.",
                                        "The code went to " + mail + ". Type it above."));
                            } else if ("email_not_configured".equals(r.optString("error"))) {
                                status.setText(S.t(SignInActivity.this,
                                        "خدمة الإيميل متقفلة دلوقتي. جرّب بعدين.",
                                        "Email sign-in is switched off right now. Try later."));
                            } else {
                                status.setText(S.t(SignInActivity.this,
                                        "مش قادر أبعت الكود: " + r.optString("error", "?"),
                                        "Could not send the code: " + r.optString("error", "?")));
                            }
                        }
                    });
                } catch (Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            send.setEnabled(true);
                            status.setText(S.t(SignInActivity.this, "مفيش نت — جرّب تاني.", "No connection — try again."));
                        }
                    });
                }
            }
        }, "mye-signin-start").start();
    }

    private void confirm() {
        final String mail = email.getText().toString().trim();
        final String c = code.getText().toString().trim();
        if (c.length() < 4) {
            status.setText(S.t(this, "اكتب الكود اللي وصلك.", "Type the code you received."));
            return;
        }
        verify.setEnabled(false);
        status.setText(S.t(this, "بنتحقق…", "Checking…"));
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject body = new JSONObject();
                    body.put("email", mail);
                    body.put("code", c);
                    body.put("app_version", appVersion());
                    body.put("locale", Lang.isArabic(SignInActivity.this) ? "ar" : "en");
                    body.put("device", Auth.device(SignInActivity.this));
                    final JSONObject r = Auth.post("/api/auth/email/verify", body);
                    final String token = r.optString("token", "");
                    if (r.optBoolean("ok", false) && token.length() > 0) {
                        String who = mail;
                        JSONObject user = r.optJSONObject("user");
                        if (user != null && user.optString("email", "").length() > 0) who = user.optString("email");
                        Auth.save(SignInActivity.this, token, who);
                        Sync.syncQuietly(SignInActivity.this);
                        runOnUiThread(new Runnable() {
                            @Override public void run() { finish(); }
                        });
                        return;
                    }
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            verify.setEnabled(true);
                            String err = r.optString("error", "");
                            String msg = "code_invalid".equals(err) || "invalid_code".equals(err)
                                    || "wrong_code".equals(err) || "code_expired".equals(err)
                                    || "expired".equals(err)
                                    ? S.t(SignInActivity.this, "الكود غلط أو انتهت صلاحيته.", "The code is wrong or expired.")
                                    : S.t(SignInActivity.this, "الدخول ما تمش: " + err, "Sign-in failed: " + err);
                            status.setText(msg);
                        }
                    });
                } catch (Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            verify.setEnabled(true);
                            status.setText(S.t(SignInActivity.this, "مفيش نت — جرّب تاني.", "No connection — try again."));
                        }
                    });
                }
            }
        }, "mye-signin-verify").start();
    }

    private String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "";
        }
    }
}
