package com.medmaster.app;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Locale;

/**
 * Prayer times computed on the phone from the current location: Egyptian General Authority
 * angles (Fajr 19.5, Isha 17.5), Shafi'i Asr. No network, no table to update.
 */
public class PrayerActivity extends BaseActivity {

    private LinearLayout host;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private double lat = 31.2357, lon = 30.0444; // Cairo until the phone says otherwise
    private boolean located;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "مواقيت الصلاة", "Prayer times"), S.t(this, "محسوبة على الجهاز من موقعك", "Computed on the phone"), true);
        askLocation();
        draw();
    }

    private void askLocation() {
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 7);
            return;
        }
        read();
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        if (code == 7 && res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) read();
        draw();
    }

    private void read() {
        try {
            LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            Location l = lm == null ? null : lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            if (l == null) l = lm == null ? null : lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (l != null) {
                lat = l.getLatitude();
                lon = l.getLongitude();
                located = true;
            }
        } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "PrayerActivity.java:65: " + swallowed); }
        ui.post(new Runnable() { @Override public void run() { draw(); } });
    }

    private void draw() {
        host.removeAllViews();
        TextView qibla = Blocks.btn(this, S.t(this, "اتجاه القبلة من مكانك", "Qibla from your position"), true, new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new android.content.Intent(PrayerActivity.this, QiblaActivity.class)); }
        });
        host.addView(qibla);
        Calendar now = Calendar.getInstance();
        double tz = now.getTimeZone().getOffset(now.getTimeInMillis()) / 3600000.0;
        double[] t = times(now, lat, lon, tz);
        String[] names = {
                S.t(this, "الفجر", "Fajr"), S.t(this, "الشروق", "Sunrise"), S.t(this, "الظهر", "Dhuhr"),
                S.t(this, "العصر", "Asr"), S.t(this, "المغرب", "Maghrib"), S.t(this, "العشاء", "Isha")};

        double nowH = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;
        int nextIdx = -1;
        for (int i = 0; i < t.length; i++) if (t[i] > nowH) { nextIdx = i; break; }

        TextView place = new TextView(this);
        place.setText((located ? S.t(this, "موقعك الحالي", "Your location") : S.t(this, "القاهرة (افتراضي)", "Cairo (default)"))
                + "  ·  " + String.format(Locale.US, "%.2f, %.2f", lat, lon));
        place.setTextColor(Theme.faint(this));
        place.setTextSize(12);
        host.addView(place);

        for (int i = 0; i < t.length; i++) {
            TextView row = new TextView(this);
            row.setText(names[i] + "    " + clock(t[i]) + (i == nextIdx ? "   ·  " + S.t(this, "اللي جاي", "next") : ""));
            row.setTextSize(17);
            row.setTextColor(i == nextIdx ? Theme.accent(this) : Theme.text(this));
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 15), Ui.dp(this, 14), Ui.dp(this, 15));
            row.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 8);
            row.setLayoutParams(lp);
            host.addView(row);
        }

        TextView note = new TextView(this);
        note.setText(S.t(this,
                "الحساب: رابطة العالم الإسلامي للفجر والعشاء (19.5° / 17.5°) ومذهب الشافعي للعصر. الفرق دقيقة أو دقيقتين عن مسجدك وارد.",
                "Method: Egyptian General Authority (19.5 / 17.5) and Shafi'i Asr. Expect a minute or two of difference from your mosque."));
        note.setTextColor(Theme.faint(this));
        note.setTextSize(11);
        note.setLineSpacing(0, 1.5f);
        note.setPadding(0, Ui.dp(this, 18), 0, 0);
        host.addView(note);
    }

    private static String clock(double h) {
        int hh = (int) Math.floor(h);
        int mm = (int) Math.round((h - hh) * 60);
        if (mm == 60) { mm = 0; hh++; }
        return String.format(Locale.US, "%02d:%02d", hh % 24, mm);
    }

    /** fajr, sunrise, dhuhr, asr, maghrib, isha in local hours */
    static double[] times(Calendar day, double lat, double lon, double tz) {
        int y = day.get(Calendar.YEAR);
        int m = day.get(Calendar.MONTH) + 1;
        int d = day.get(Calendar.DAY_OF_MONTH);
        double jd = julian(y, m, d) - lon / (15.0 * 24.0);
        double dT = jd - 2451545.0;
        double g = fixAngle(357.529 + 0.98560028 * dT);
        double q = fixAngle(280.459 + 0.98564736 * dT);
        double L = fixAngle(q + 1.915 * sin(g) + 0.020 * sin(2 * g));
        double e = 23.439 - 0.00000036 * dT;
        double dec = asin(sin(e) * sin(L));
        double ra = atan2(cos(e) * sin(L), cos(L)) / 15.0;
        ra = fixHour(ra);
        double eqT = q / 15.0 - ra;
        double dhuhr = fixHour(12 + tz - lon / 15.0 - eqT);

        double fajr = dhuhr - hourAngle(19.5, lat, dec) / 15.0;
        double sunrise = dhuhr - hourAngle(-0.833, lat, dec) / 15.0;
        double maghrib = dhuhr + hourAngle(-0.833, lat, dec) / 15.0;
        double isha = dhuhr + hourAngle(17.5, lat, dec) / 15.0;
        double asrAlt = Math.toDegrees(Math.atan(1.0 / (1.0 + Math.tan(Math.toRadians(Math.abs(lat - dec))))));
        double asr = dhuhr + hourAngle(asrAlt, lat, dec) / 15.0;
        return new double[]{fajr, sunrise, dhuhr, asr, maghrib, isha};
    }

    private static double hourAngle(double alt, double lat, double dec) {
        double c = (sin(alt) - sin(lat) * sin(dec)) / (cos(lat) * cos(dec));
        c = Math.max(-1, Math.min(1, c));
        return Math.toDegrees(Math.acos(c));
    }

    private static double julian(int y, int m, int d) {
        if (m <= 2) { y--; m += 12; }
        double a = Math.floor(y / 100.0);
        double b = 2 - a + Math.floor(a / 4.0);
        return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + d + b - 1524.5;
    }

    private static double fixAngle(double a) { return fix(a, 360.0); }
    private static double fixHour(double a) { return fix(a, 24.0); }
    private static double fix(double a, double b) {
        a = a - b * Math.floor(a / b);
        return a < 0 ? a + b : a;
    }
    private static double sin(double deg) { return Math.sin(Math.toRadians(deg)); }
    private static double cos(double deg) { return Math.cos(Math.toRadians(deg)); }
    private static double asin(double v) { return Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, v)))); }
    private static double atan2(double y, double x) { return Math.toDegrees(Math.atan2(y, x)); }
}
