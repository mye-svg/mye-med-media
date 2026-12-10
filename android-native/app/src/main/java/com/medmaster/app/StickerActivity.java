package com.medmaster.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Turn any picture into a sticker with a caption, made on the phone. */
public class StickerActivity extends BaseActivity {

    private static final int PICK = 4401;
    private Bitmap source;
    private ImageView preview;
    private EditText caption;
    private File saved;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "صانع الاستيكر", "Sticker maker"),
                S.t(this, "صورة + كلام = استيكر", "a picture plus a caption"), true);
        host.addView(Blocks.p(this, S.t(this,
                "اختار صورة من الموبايل، اكتب الكلام اللي تحبه، والتطبيق بيقصّها دايرة بإطار أبيض ويكتب الكلام عليها ويحفظها PNG باخلفية شفافة.",
                "Pick a picture, type a caption; the app cuts it in a circle with a white rim, writes the caption and saves it as a transparent PNG.")));
        host.addView(Blocks.btn(this, S.t(this, "اختار صورة", "Pick a picture"), true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("image/*");
                try { startActivityForResult(i, PICK); }
                catch (Throwable t) { android.widget.Toast.makeText(StickerActivity.this, S.t(StickerActivity.this, "مفيش معرض.", "No gallery."), android.widget.Toast.LENGTH_SHORT).show(); }
            }
        }));

        preview = new ImageView(this);
        preview.setAdjustViewBounds(true);
        preview.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 240)));
        host.addView(preview);

        caption = Blocks.input(this, S.t(this, "اكتب الكلام على الاستيكر", "Caption on the sticker"), 0);
        caption.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        host.addView(caption);

        host.addView(Blocks.btn(this, S.t(this, "اعمل الاستيكر", "Make the sticker"), true, new View.OnClickListener() {
            @Override public void onClick(View v) { make(); }
        }));
        host.addView(Blocks.btn(this, S.t(this, "ابعت الاستيكر", "Send the sticker"), false, new View.OnClickListener() {
            @Override public void onClick(View v) { share(); }
        }));
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK || res != Activity.RESULT_OK || data == null || data.getData() == null) return;
        try {
            InputStream in = getContentResolver().openInputStream(data.getData());
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, o);
            if (in != null) in.close();
            int scale = 1;
            while (o.outWidth / scale > 1400) scale *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = scale;
            InputStream in2 = getContentResolver().openInputStream(data.getData());
            source = BitmapFactory.decodeStream(in2, null, o2);
            if (in2 != null) in2.close();
            preview.setImageBitmap(source);
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, S.t(this, "مش قادر يقرا الصورة.", "Cannot read the picture."), android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private void make() {
        if (source == null) {
            android.widget.Toast.makeText(this, S.t(this, "اختار صورة الأول.", "Pick a picture first."), android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            int size = 720;
            Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            float rim = size * 0.045f;
            float r = size / 2f - rim;
            Path clip = new Path();
            clip.addCircle(size / 2f, size / 2f, r, Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            Bitmap scaled = Bitmap.createScaledBitmap(source, (int) (r * 2), (int) (r * 2), true);
            c.drawBitmap(scaled, size / 2f - r, size / 2f - r, p);
            c.restore();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(rim);
            p.setColor(Color.WHITE);
            c.drawCircle(size / 2f, size / 2f, r + rim / 2f, p);

            String text = caption.getText().toString().trim();
            if (text.length() > 0) {
                Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
                band.setColor(Color.argb(170, 0, 0, 0));
                RectF box = new RectF(0, size * 0.76f, size, size);
                c.drawRect(box, band);
                Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
                tp.setColor(Color.WHITE);
                tp.setTextAlign(Paint.Align.CENTER);
                tp.setTextSize(size * 0.072f);
                tp.setTypeface(Theme.display(this));
                c.drawText(text.length() > 28 ? text.substring(0, 28) + "…" : text, size / 2f, size * 0.855f, tp);
            }

            File d = new File(getFilesDir(), "stickers");
            if (!d.exists()) d.mkdirs();
            saved = new File(d, "sticker-" + System.currentTimeMillis() + ".png");
            FileOutputStream fo = new FileOutputStream(saved);
            out.compress(Bitmap.CompressFormat.PNG, 100, fo);
            fo.close();
            preview.setImageBitmap(out);
            android.widget.Toast.makeText(this, S.t(this, "الاستيكر جاهز.", "Sticker ready."), android.widget.Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, S.t(this, "الحفظ فشل: ", "Saving failed: ") + t, android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void share() {
        if (saved == null || !saved.exists()) {
            android.widget.Toast.makeText(this, S.t(this, "اعمل الاستيكر الأول.", "Make the sticker first."), android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Uri u = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", saved);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("image/png");
            i.putExtra(Intent.EXTRA_STREAM, u);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, S.t(this, "ابعت عن طريق", "Send with")));
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, S.t(this, "مش قادر يبعت.", "Cannot share."), android.widget.Toast.LENGTH_SHORT).show();
        }
    }
}
