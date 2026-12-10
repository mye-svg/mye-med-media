package com.medmaster.app;

import android.os.Bundle;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One anatomy picture, pinch to zoom and drag to move, with its question and answer under it. */
public class AnatomyViewActivity extends BaseActivity {

    public static final String IMG = "img";
    public static final String Q = "q";
    public static final String A = "a";

    private float scale = 1f, dx, dy;
    private float lastX, lastY;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "التشريح", "Anatomy"), S.t(this, "اسحب بإصبعين للتكبير", "Pinch to zoom"), true);

        final FrameLayout frame = new FrameLayout(this);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 380));
        frame.setLayoutParams(flp);
        frame.setBackgroundColor(Theme.surface2(this));
        frame.setClipChildren(true);

        final android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setScaleType(android.widget.ImageView.ScaleType.MATRIX);
        iv.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        Images.load(this, iv, getIntent().getStringExtra(IMG));
        frame.addView(iv);
        host.addView(frame);

        final ScaleGestureDetector sd = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                scale = Math.max(1f, Math.min(6f, scale * d.getScaleFactor()));
                apply(iv);
                return true;
            }
        });
        frame.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                sd.onTouchEvent(e);
                if (e.getPointerCount() == 1) {
                    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                        lastX = e.getX(); lastY = e.getY();
                    } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                        dx += e.getX() - lastX;
                        dy += e.getY() - lastY;
                        lastX = e.getX(); lastY = e.getY();
                        apply(iv);
                    }
                }
                return true;
            }
        });

        TextView q = new TextView(this);
        q.setText(getIntent().getStringExtra(Q));
        q.setTextSize(17);
        q.setTextColor(Theme.text(this));
        q.setLineSpacing(0, 1.35f);
        q.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 6));
        host.addView(q);

        final TextView a = new TextView(this);
        a.setText(getIntent().getStringExtra(A));
        a.setTextSize(14);
        a.setTextColor(Theme.dim(this));
        a.setLineSpacing(0, 1.5f);
        a.setVisibility(View.GONE);
        host.addView(a);

        TextView reveal = new TextView(this);
        reveal.setText(S.t(this, "أظهر الإجابة", "Show the answer"));
        reveal.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        Theme.secondary(reveal);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 12);
        reveal.setLayoutParams(lp);
        reveal.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                a.setVisibility(a.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                ((TextView) v).setText(a.getVisibility() == View.VISIBLE
                        ? S.t(AnatomyViewActivity.this, "إخفاء الإجابة", "Hide the answer")
                        : S.t(AnatomyViewActivity.this, "أظهر الإجابة", "Show the answer"));
            }
        });
        host.addView(reveal);
    }

    private void apply(android.widget.ImageView iv) {
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.postScale(scale, scale, iv.getWidth() / 2f, iv.getHeight() / 2f);
        m.postTranslate(dx, dy);
        iv.setImageMatrix(m);
    }
}
