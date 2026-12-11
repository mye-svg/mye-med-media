package com.medmaster.app;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

/** Sign in with the account the reader already has on the site: an email code, nothing else. */
public class SignInActivity extends BaseActivity {

    private EditText email, code;
    private TextView status, send, verify, change;
    private LinearLayout step2;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private int cooldown = 0;
    private String sentTo = "";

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

        change = Blocks.btn(this, S.t(this, "غيّر الإيميل", "Use a different email"), false, new View.OnClickListener() {
            @Override public void onClick(View v) { back(); }
        });
        step2.addView(change);

        status = Blocks.p(this, "");
        status.setTextColor(Theme.dim(this));
        host.addView(status);

        if (Auth.signedIn(this)) {
            status.setText(S.t(this, "انت داخل بالفعل: ", "Already signed in: ") + Auth.email(this));
        }
    }

    /** the way back out of "code sent": pick another address without leaving the app */
    private void back() {
        step2.setVisibility(View.GONE);
        code.setText("");
        sentTo = "";
        email.setEnabled(true);
        email.requestFocus();
        status.setText(S.t(this, "اكتب الإيميل الصح وابعت الكود تاني.",
                "Type the right address and send the code again."));
        ui.removeCallbacksAndMessages(null);
        send.setEnabled(true);
        send.setText(S.t(this, "ابعتلي كود", "Send me a code"));
    }

    private void start() {
        final String mail = email.getText().toString().trim();
        if (!looksLikeEmail(mail)) {
            status.setText(S.t(this, "الإيميل مش صحيح — اكتبه بالشكل name@example.com.",
                    "That email is not valid — it looks like name@example.com."));
            email.requestFocus();
            return;
        }
        send.setEnabled(false);
        status.setText(S.t(this, "بنبعت الكود…", "Sending the code…"));
        new Thread(new Runnable() {
            @Override public void run() {
                JSONObject r = null;
                String problem = null;
                try {
                    JSONObject body = new JSONObject();
                    body.put("email", mail);
                    body.put("locale", Lang.isArabic(SignInActivity.this) ? "ar" : "en");
                    r = Auth.post("/api/auth/email/start", body);
                } catch (UnknownHostException e) {
                    problem = S.t(SignInActivity.this, "مفيش نت — اتأكد من الاتصال وجرّب تاني.",
                            "No connection — check it and try again.");
                } catch (SocketTimeoutException e) {
                    problem = S.t(SignInActivity.this, "الاتصال بطيء والكود ما اتبعتش. جرّب تاني.",
                            "The connection was slow and the code was not sent. Try again.");
                } catch (IOException e) {
                    problem = S.t(SignInActivity.this, "النت قطع في نص الإرسال. جرّب تاني.",
                            "The connection dropped while sending. Try again.");
                } catch (Throwable t) {
                    problem = S.t(SignInActivity.this, "مش قادر أبعت الكود دلوقتي. جرّب تاني.",
                            "Could not send the code right now. Try again.");
                }
                final JSONObject answer = r;
                final String failed = problem;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (failed != null) {
                            send.setEnabled(true);
                            status.setText(failed);
                            return;
                        }
                        if (answer.optBoolean("ok", false)) {
                            sentTo = mail;
                            email.setEnabled(false);
                            step2.setVisibility(View.VISIBLE);
                            code.requestFocus();
                            status.setText(S.t(SignInActivity.this,
                                    "الكود اتبعت على " + mail + ". اكتبه فوق، أو غيّر الإيميل لو مش صح.",
                                    "The code went to " + mail + ". Type it above, or change the address if it is wrong."));
                            tick();
                        } else {
                            send.setEnabled(true);
                            status.setText(message(answer.optString("error", ""), true));
                        }
                    }
                });
            }
        }, "mye-signin-start").start();
    }

    private void confirm() {
        final String mail = sentTo.length() > 0 ? sentTo : email.getText().toString().trim();
        final String c = code.getText().toString().trim();
        if (c.length() < 4) {
            status.setText(S.t(this, "اكتب الكود اللي وصلك.", "Type the code you received."));
            return;
        }
        verify.setEnabled(false);
        status.setText(S.t(this, "بنتحقق…", "Checking…"));
        new Thread(new Runnable() {
            @Override public void run() {
                JSONObject r = null;
                String problem = null;
                try {
                    JSONObject body = new JSONObject();
                    body.put("email", mail);
                    body.put("code", c);
                    body.put("app_version", appVersion());
                    body.put("locale", Lang.isArabic(SignInActivity.this) ? "ar" : "en");
                    body.put("device", Auth.device(SignInActivity.this));
                    r = Auth.post("/api/auth/email/verify", body);
                } catch (UnknownHostException e) {
                    problem = S.t(SignInActivity.this, "مفيش نت — اتأكد من الاتصال وجرّب تاني.",
                            "No connection — check it and try again.");
                } catch (SocketTimeoutException e) {
                    problem = S.t(SignInActivity.this, "الاتصال بطيء والتحقق ما تمش. جرّب تاني.",
                            "The connection was slow and the check did not finish. Try again.");
                } catch (IOException e) {
                    problem = S.t(SignInActivity.this, "النت قطع في نص التحقق. جرّب تاني.",
                            "The connection dropped while checking. Try again.");
                } catch (Throwable t) {
                    problem = S.t(SignInActivity.this, "مش قادر أتحقق دلوقتي. جرّب تاني.",
                            "Could not check right now. Try again.");
                }
                final JSONObject answer = r;
                final String failed = problem;
                final String token = answer == null ? "" : answer.optString("token", "");
                if (failed == null && answer.optBoolean("ok", false) && token.length() > 0) {
                    String who = mail;
                    JSONObject user = answer.optJSONObject("user");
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
                        status.setText(failed != null ? failed
                                : message(answer.optString("error", ""), false));
                    }
                });
            }
        }, "mye-signin-verify").start();
    }

    /** one plain sentence per real answer from the server */
    private String message(String error, boolean sending) {
        String e = error == null ? "" : error;
        if ("bad_email".equals(e)) {
            return S.t(this, "الإيميل مش صحيح — اكتبه بالشكل name@example.com.",
                    "That email is not valid — it looks like name@example.com.");
        }
        if ("email_not_configured".equals(e)) {
            return S.t(this, "خدمة كود الإيميل متقفلة دلوقتي. جرّب بعدين.",
                    "Email codes are switched off right now. Try later.");
        }
        if ("wrong_code".equals(e) || "code_invalid".equals(e) || "invalid_code".equals(e)) {
            return S.t(this, "الكود غلط. راجع الأرقام اللي في الإيميل وجرّب تاني.",
                    "That code is wrong. Check the digits in the email and try again.");
        }
        if ("code_expired".equals(e) || "expired".equals(e)) {
            return S.t(this, "الكود انتهت صلاحيته. اطلب كود جديد بالزر فوق.",
                    "That code has expired. Ask for a new one with the button above.");
        }
        if ("rate_limited".equals(e) || "too_many".equals(e) || "too_many_attempts".equals(e)
                || "too_many_requests".equals(e)) {
            return S.t(this, "جرّبت كتير في وقت قصير. استنى دقيقة وجرّب تاني.",
                    "Too many tries in a short time. Wait a minute and try again.");
        }
        if (e.length() > 0) {
            android.util.Log.w("MYE_AUTH", "sign-in " + (sending ? "start" : "verify") + ": " + e);
        }
        return sending
                ? S.t(this, "مش قادر أبعت الكود دلوقتي. جرّب تاني بعد شوية.",
                "Could not send the code right now. Try again in a bit.")
                : S.t(this, "مش قادر أدخلك دلوقتي. جرّب تاني بعد شوية.",
                "Could not sign you in right now. Try again in a bit.");
    }

    /** 30 seconds between codes, so the server never has to answer "too many" */
    private void tick() {
        cooldown = 30;
        send.setEnabled(false);
        ui.post(new Runnable() {
            @Override public void run() {
                if (cooldown <= 0) {
                    send.setEnabled(true);
                    send.setText(S.t(SignInActivity.this, "ابعت كود تاني", "Send another code"));
                    return;
                }
                send.setText(S.t(SignInActivity.this,
                        "ابعت تاني بعد " + cooldown + " ثانية",
                        "Send again in " + cooldown + "s"));
                cooldown--;
                ui.postDelayed(this, 1000);
            }
        });
    }

    private static boolean looksLikeEmail(String s) {
        int at = s.indexOf('@');
        int dot = s.lastIndexOf('.');
        return s.length() >= 6 && at > 0 && dot > at + 1 && dot < s.length() - 1 && s.indexOf(' ') < 0;
    }

    private String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "SignInActivity.java:274: " + t);
            return "";
        }
    }

    @Override protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
