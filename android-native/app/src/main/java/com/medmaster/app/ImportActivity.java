package com.medmaster.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Locale;

/** Bring your own PDFs and pictures into the app, then read them here without a connection. */
public class ImportActivity extends BaseActivity {

    private static final int PICK = 4201;
    private LinearLayout host;
    private LinearLayout list;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "استيراد ملفات", "Import files"),
                S.t(this, "PDF وصور — بتتحفظ على الجهاز", "PDF and pictures, kept on the phone"), true);
        host.addView(Blocks.p(this, S.t(this,
                "اختار ملفات PDF أو صور من الموبايل، والتطبيق بياخد نسخة منها ويقراها من غير إنترنت. الصور بتتفتح بالمعرض، وملفات PDF بتتقرا جوه التطبيق.",
                "Pick PDFs or pictures from the phone. The app keeps a copy and opens them offline. Pictures open in the gallery viewer, PDFs are read inside the app.")));
        host.addView(Blocks.btn(this, S.t(this, "اختار ملفات", "Choose files"), true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try { startActivityForResult(i, PICK); }
                catch (Throwable t) { toast(S.t(ImportActivity.this, "مفيش مدير ملفات على الجهاز.", "No file manager on this phone.")); }
            }
        }));
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        host.addView(list);
        draw();
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    private File dir() {
        File d = new File(getFilesDir(), "imported");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK || res != Activity.RESULT_OK || data == null) return;
        int copied = 0;
        try {
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    if (copy(data.getClipData().getItemAt(i).getUri())) copied++;
                }
            } else if (data.getData() != null) {
                if (copy(data.getData())) copied++;
            }
        } catch (Throwable t) {
            toast(S.t(this, "النسخ فشل: ", "Copy failed: ") + t);
        }
        if (copied > 0) toast(S.t(this, "تم استيراد ", "Imported ") + copied);
        draw();
    }

    private boolean copy(Uri uri) throws Exception {
        String name = nameOf(uri);
        File out = new File(dir(), name);
        int n = 2;
        while (out.exists()) { out = new File(dir(), n + "-" + name); n++; }
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) return false;
        FileOutputStream fo = new FileOutputStream(out);
        byte[] buf = new byte[32768];
        int r;
        while ((r = in.read(buf)) > 0) fo.write(buf, 0, r);
        fo.close();
        in.close();
        return true;
    }

    private String nameOf(Uri uri) {
        String s = uri.getLastPathSegment();
        if (s == null) s = "file";
        int slash = s.lastIndexOf('/');
        if (slash >= 0) s = s.substring(slash + 1);
        if (s.indexOf('.') < 0) s = s + ".bin";
        return s.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private void draw() {
        list.removeAllViews();
        File[] files = dir().listFiles();
        if (files == null || files.length == 0) {
            list.addView(Blocks.p(this, S.t(this, "لسه مفيش ملفات مستوردة.", "Nothing imported yet.")));
            return;
        }
        java.util.Arrays.sort(files, new java.util.Comparator<File>() {
            @Override public int compare(File a, File b) { return Long.compare(b.lastModified(), a.lastModified()); }
        });
        list.addView(Blocks.h2(this, S.t(this, "الملفات المستوردة", "Imported files")));
        for (int i = 0; i < files.length; i++) {
            final File f = files[i];
            LinearLayout card = Blocks.card(this);
            TextView t = new TextView(this);
            t.setText(f.getName());
            t.setTextColor(Theme.text(this));
            t.setTextSize(14);
            card.addView(t);
            TextView meta = Blocks.p(this, String.format(Locale.US, "%.1f MB", f.length() / 1048576.0));
            meta.setTextColor(Theme.faint(this));
            card.addView(meta);
            TextView open = Blocks.btn(this, S.t(this, "افتح", "Open"), false, new View.OnClickListener() {
                @Override public void onClick(View v) { openFile(f); }
            });
            card.addView(open);
            TextView del = Blocks.btn(this, S.t(this, "امسح", "Delete"), false, new View.OnClickListener() {
                @Override public void onClick(View v) { f.delete(); draw(); }
            });
            card.addView(del);
            list.addView(card);
        }
    }

    private void openFile(File f) {
        String n = f.getName().toLowerCase();
        if (n.endsWith(".pdf")) {
            Intent i = new Intent(this, PdfActivity.class);
            i.putExtra(PdfActivity.FILE, f.getAbsolutePath());
            startActivity(i);
            return;
        }
        try {
            Uri u = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(u, n.endsWith(".png") ? "image/png" : n.endsWith(".jpg") || n.endsWith(".jpeg") ? "image/jpeg" : "*/*");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (Throwable t) {
            toast(S.t(this, "مفيش تطبيق بيفتح النوع ده.", "No app opens this kind of file."));
        }
    }
}
