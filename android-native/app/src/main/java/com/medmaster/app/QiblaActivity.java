package com.medmaster.app;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/**
 * The qibla direction from where the phone is standing: the bearing to the Kaaba, the distance to
 * it, and a needle that turns with the phone when the compass is available.
 */
public class QiblaActivity extends BaseActivity implements SensorEventListener, LocationListener {

    private static final double KAABA_LAT = 21.4225;
    private static final double KAABA_LON = 39.8262;

    private TextView line;
    private TextView status;
    private Needle needle;
    private SensorManager sensors;
    private double bearing = Double.NaN;
    private float azimuth = Float.NaN;
    private LocationManager locs;
    private boolean listening;
    private final Handler giveUp = new Handler(Looper.getMainLooper());
    private final Runnable stopListening = new Runnable() {
        @Override public void run() {
            stopFixes();
            if (Double.isNaN(bearing)) {
                status.setText(S.t(QiblaActivity.this,
                        "مفيش إحداثيات لسه. افتح الخرائط مرة أو فعّل تحديد الموقع وجرب تاني.",
                        "No coordinates yet. Open a map once or turn on location and try again."));
            }
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "القبلة", "Qibla"), S.t(this, "اتجاه الكعبة من مكانك", "the direction of the Kaaba"), true);

        needle = new Needle(this);
        needle.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 240), Ui.dp(this, 240)));
        LinearLayout wrap = new LinearLayout(this);
        wrap.setGravity(Gravity.CENTER);
        wrap.addView(needle);
        host.addView(wrap);

        line = new TextView(this);
        line.setTextColor(Theme.accent(this));
        line.setTextSize(22);
        line.setTypeface(Theme.display(this));
        line.setGravity(Gravity.CENTER);
        line.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
        host.addView(line);

        status = Blocks.p(this, S.t(this, "بندوّر على موقعك…", "Finding your position…"));
        status.setGravity(Gravity.CENTER);
        host.addView(status);

        host.addView(Blocks.p(this, S.t(this,
                "الاتجاه محسوب من إحداثياتك الحالية لدائرة العرض والطول للكعبة. لو الموبايل فيه بوصلة، السهم بيلف مع حركة الموبايل: خلي السهم على العلامة الليمون وتبقى متجه للقبلة. لو مفيش بوصلة، لف الموبايل لحد ما أعلى الشاشة يبقى ناحية الشمال والدرجة اللي فوق هي اتجاه القبلة.",
                "The bearing is computed from your current coordinates to the Kaaba. With a compass the needle follows the phone: line it up with the lime mark. Without one, turn the phone until the top points north and read the angle above.")));

        host.addView(Blocks.btn(this, S.t(this, "حدّث الموقع", "Refresh the position"), false, new View.OnClickListener() {
            @Override public void onClick(View v) { locate(); }
        }));
    }

    @Override protected void onResume() {
        super.onResume();
        locate();
        sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensors != null) {
            Sensor rot = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
            if (rot != null) sensors.registerListener(this, rot, SensorManager.SENSOR_DELAY_UI);
        }
    }

    @Override protected void onPause() {
        super.onPause();
        if (sensors != null) sensors.unregisterListener(this);
        stopFixes();
    }

    private void locate() {
        try {
            locs = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (locs == null) { status.setText(S.t(this, "مفيش خدمة موقع على الجهاز.", "No location service on this device.")); return; }
            Location best = null;
            List<String> providers = locs.getProviders(true);
            for (int i = 0; i < providers.size(); i++) {
                Location l = locs.getLastKnownLocation(providers.get(i));
                if (l == null) continue;
                if (best == null || l.getTime() > best.getTime()) best = l;
            }
            if (best != null) { show(best); return; }
            // nothing saved yet: ask the providers for one fix instead of sending the reader to a map
            status.setText(S.t(this, "بندوّر على موقعك…", "Finding your position…"));
            stopFixes();
            locs.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this);
            locs.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000L, 0f, this);
            listening = true;
            giveUp.removeCallbacks(stopListening);
            giveUp.postDelayed(stopListening, 20000L);
        } catch (SecurityException e) {
            status.setText(S.t(this, "التطبيق محتاج صلاحية الموقع. فعّلها من إعدادات الموبايل.",
                    "The app needs the location permission. Turn it on in the phone settings."));
        } catch (Throwable t) {
            status.setText(S.t(this, "تعذّر تحديد الموقع: ", "Could not get the position: ") + t);
        }
    }

    private void stopFixes() {
        giveUp.removeCallbacks(stopListening);
        if (!listening || locs == null) return;
        listening = false;
        try { locs.removeUpdates(this); } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "QiblaActivity.java:134: " + swallowed); }
    }

    private void show(Location l) {
        bearing = bearingTo(l.getLatitude(), l.getLongitude());
        double km = distanceKm(l.getLatitude(), l.getLongitude());
        line.setText(String.format(Locale.US, "%.0f°", bearing));
        // the unit is Arabic in the Arabic UI, so the number does not jump to the wrong side of the line
        status.setText(S.t(this, "المسافة للكعبة ", "Distance to the Kaaba ")
                + String.format(Locale.US, "%.0f", km) + S.t(this, " كم", " km"));
        needle.setBearing(bearing, azimuth);
    }

    @Override public void onLocationChanged(Location l) {
        if (l == null) return;
        stopFixes();
        show(l);
    }

    @Override public void onProviderEnabled(String p) { }

    @Override public void onProviderDisabled(String p) { }

    @Override public void onStatusChanged(String p, int status, Bundle extras) { }

    static double bearingTo(double lat, double lon) {
        double p1 = Math.toRadians(lat), p2 = Math.toRadians(KAABA_LAT);
        double dl = Math.toRadians(KAABA_LON - lon);
        double y = Math.sin(dl);
        double x = Math.cos(p1) * Math.tan(p2) - Math.sin(p1) * Math.cos(dl);
        double deg = Math.toDegrees(Math.atan2(y, x));
        return (deg + 360) % 360;
    }

    static double distanceKm(double lat, double lon) {
        double r = 6371.0;
        double p1 = Math.toRadians(lat), p2 = Math.toRadians(KAABA_LAT);
        double dp = p2 - p1, dl = Math.toRadians(KAABA_LON - lon);
        double a = Math.sin(dp / 2) * Math.sin(dp / 2) + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    @Override public void onSensorChanged(SensorEvent e) {
        float[] r = new float[9];
        float[] o = new float[3];
        SensorManager.getRotationMatrixFromVector(r, e.values);
        SensorManager.getOrientation(r, o);
        azimuth = (float) ((Math.toDegrees(o[0]) + 360) % 360);
        needle.setBearing(bearing, azimuth);
    }

    @Override public void onAccuracyChanged(Sensor s, int a) { }

    /** A circle with a lime needle that turns to the qibla. */
    static final class Needle extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private double bearing = Double.NaN;
        private float azimuth = Float.NaN;

        Needle(Context c) { super(c); }

        void setBearing(double b, float az) {
            bearing = b;
            azimuth = az;
            invalidate();
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            int w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f, r = Math.min(w, h) / 2f - 8;
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(2f);
            paint.setColor(Theme.line(getContext()));
            c.drawCircle(cx, cy, r, paint);
            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setColor(Theme.faint(getContext()));
            c.drawCircle(cx, cy, 4f, paint);
            double rot = Float.isNaN(azimuth) ? bearing : bearing - azimuth;
            c.save();
            c.rotate((float) rot, cx, cy);
            paint.setColor(Theme.accent(getContext()));
            android.graphics.Path p = new android.graphics.Path();
            p.moveTo(cx, cy - r + 6);
            p.lineTo(cx - 14, cy);
            p.lineTo(cx + 14, cy);
            p.close();
            if (!Double.isNaN(bearing)) c.drawPath(p, paint);
            c.restore();
            paint.setColor(Theme.text(getContext()));
            paint.setTextSize(r * 0.14f);
            paint.setTextAlign(android.graphics.Paint.Align.CENTER);
            c.drawText("N", cx, cy - r + r * 0.22f, paint);
        }
    }
}
