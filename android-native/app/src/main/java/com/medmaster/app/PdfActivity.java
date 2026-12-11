package com.medmaster.app;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import android.util.SparseArray;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Native PDF reader on android.graphics.pdf.PdfRenderer. A bundled PDF is copied to the cache the
 * first time; a library PDF is downloaded once and then read from the cache, so it opens offline.
 */
public class PdfActivity extends BaseActivity {

    private static final String TAG = "MYE_PDF";
    public static final String FILE = "file";
    public static final String URL = "url";
    private static final String LIB_BASE = "https://mye-med.pages.dev/packs/library/";

    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final SparseArray<Bitmap> bitmaps = new SparseArray<Bitmap>();

    private PdfRenderer renderer;
    private ParcelFileDescriptor pfd;
    private int[] heights = new int[0];
    private int pageWidth;
    private PageAdapter ad;
    private TextView msg;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_pdf);

        msg = (TextView) findViewById(R.id.msg);
        RecyclerView list = (RecyclerView) findViewById(R.id.list);
        final LinearLayoutManager lm = new LinearLayoutManager(this);
        list.setLayoutManager(lm);
        ad = new PageAdapter();
        list.setAdapter(ad);
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView rv, int dx, int dy) {
                if (renderer == null) return;
                int first = lm.findFirstVisibleItemPosition();
                Ui.header(PdfActivity.this, getString(R.string.pdf_title),
                        S.f(PdfActivity.this, R.string.pdf_page_of, first + 1, renderer.getPageCount()), true);
            }
        });

        Ui.header(this, getString(R.string.pdf_title), getString(R.string.pdf_loading), true);
        msg.setText(R.string.pdf_preparing);

        final String localPath = getIntent().getStringExtra(FILE);
        if (localPath != null) {
            File lf = new File(localPath);
            if (lf.exists()) { openFile(lf); return; }
            msg.setText(R.string.pdf_missing);
            return;
        }

        final String remote = getIntent().getStringExtra(URL);
        if (remote != null && !remote.isEmpty()) {
            bg.execute(new Runnable() {
                @Override public void run() {
                    File file = null;
                    String error = null;
                    try {
                        file = remoteFile(remote);
                    } catch (Throwable t) {
                        Log.w(TAG, "download failed: " + t);
                        error = getString(R.string.pdf_failed) + "\n" + t;
                    }
                    final File f = file;
                    final String e = error;
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (f == null) { msg.setText(e); return; }
                            openFile(f);
                        }
                    });
                }
            });
            return;
        }

        final String subjectId = getIntent().getStringExtra("subject");
        final int chapNum = getIntent().getIntExtra("chap", 1);
        final int partNum = getIntent().getIntExtra("part", 1);

        final Repo repo = Repo.get(this);
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                final Repo.Part p = repo.partOf(subjectId, chapNum, partNum);
                if (p == null) {
                    msg.setText(R.string.pdf_missing);
                    return;
                }
                final String assetPath = repo.bundledPdf(p.key);
                final String libPath = repo.libraryPdf(p.key);
                bg.execute(new Runnable() {
                    @Override public void run() {
                        File file = null;
                        String error = null;
                        try {
                            if (assetPath != null) file = assetToCache(assetPath);
                            else if (libPath != null) file = libraryFile(libPath);
                            else error = getString(R.string.pdf_missing);
                        } catch (Throwable t) {
                            Log.w(TAG, "resolve failed: " + t);
                            error = getString(R.string.pdf_failed) + "\n" + t;
                        }
                        final File f = file;
                        final String e = error;
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (f == null) { msg.setText(e); return; }
                                openFile(f);
                            }
                        });
                    }
                });
            }
        });
    }

    private void openFile(File f) {
        try {
            pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
            renderer = new PdfRenderer(pfd);
            pageWidth = getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 16);
            int n = renderer.getPageCount();
            heights = new int[n];
            for (int i = 0; i < n; i++) {
                PdfRenderer.Page p = renderer.openPage(i);
                heights[i] = Math.max(Ui.dp(this, 200),
                        (int) ((float) pageWidth * p.getHeight() / Math.max(1, p.getWidth())));
                p.close();
            }
            ad.setCount(n);
            msg.setVisibility(View.GONE);
            Ui.header(this, getString(R.string.pdf_title), S.f(this, R.string.pdf_page_of, 1, n), true);
        } catch (Throwable t) {
            Log.w(TAG, "open failed: " + t);
            msg.setText(getString(R.string.pdf_failed) + "\n" + t);
        }
    }

    private File remoteFile(String url) throws Exception {
        File dir = new File(getCacheDir(), "remote");
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, "pdf-" + Math.abs(url.hashCode()) + ".pdf");
        if (out.exists() && out.length() > 1024) return out;
        Log.i(TAG, "download " + pathOnly(url));
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(20000);
        con.setReadTimeout(60000);
        InputStream in = con.getInputStream();
        FileOutputStream o = new FileOutputStream(out);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        o.close();
        in.close();
        con.disconnect();
        return out;
    }

    private File assetToCache(String path) throws Exception {
        File out = new File(getCacheDir(), "pdf-" + Math.abs(path.hashCode()) + ".pdf");
        if (out.exists() && out.length() > 1024) return out;
        InputStream in = getAssets().open(path);
        FileOutputStream o = new FileOutputStream(out);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        o.close();
        in.close();
        return out;
    }

    private File libraryFile(String lib) throws Exception {
        File dir = new File(getCacheDir(), "library");
        if (!dir.exists()) dir.mkdirs();
        String name = lib.substring(lib.lastIndexOf('/') + 1);
        File out = new File(dir, name);
        if (out.exists() && out.length() > 1024) return out;
        StringBuilder url = new StringBuilder(LIB_BASE);
        String[] seg = lib.split("/");
        for (int i = 0; i < seg.length; i++) {
            if (i > 0) url.append('/');
            url.append(URLEncoder.encode(seg[i], "UTF-8").replace("+", "%20"));
        }
        Log.i(TAG, "download " + pathOnly(url.toString()));
        HttpURLConnection con = (HttpURLConnection) new URL(url.toString()).openConnection();
        con.setConnectTimeout(20000);
        con.setReadTimeout(40000);
        InputStream in = con.getInputStream();
        FileOutputStream o = new FileOutputStream(out);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        o.close();
        in.close();
        con.disconnect();
        return out;
    }

    private Bitmap page(int index) {
        Bitmap b = bitmaps.get(index);
        if (b != null) return b;
        try {
            PdfRenderer.Page p = renderer.openPage(index);
            int w = pageWidth;
            int h = heights.length > index ? heights[index] : Ui.dp(this, 400);
            b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            b.eraseColor(Color.WHITE);
            p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            p.close();
            bitmaps.put(index, b);
        } catch (Throwable t) {
            Log.w(TAG, "page " + index + ": " + t);
        }
        return b;
    }

    @Override protected void onDestroy() {
        bg.shutdownNow();
        try { if (renderer != null) renderer.close(); } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "PdfActivity.java:247: " + swallowed); }
        try { if (pfd != null) pfd.close(); } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "PdfActivity.java:248: " + swallowed); }
        renderer = null;
        pfd = null;
        bitmaps.clear();
        super.onDestroy();
    }

    private final class PageAdapter extends RecyclerView.Adapter<PageAdapter.VH> {

        private int count;

        void setCount(int n) {
            count = n;
            notifyDataSetChanged();
        }

        @Override public int getItemCount() { return count; }

        @Override public VH onCreateViewHolder(ViewGroup parent, int viewType) {
            ImageView iv = new ImageView(parent.getContext());
            iv.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            iv.setAdjustViewBounds(false);
            iv.setBackgroundColor(Color.WHITE);
            int pad = Ui.dp(parent.getContext(), 4);
            iv.setPadding(pad, pad, pad, pad);
            return new VH(iv);
        }

        @Override public void onBindViewHolder(final VH h, final int pos) {
            h.iv.getLayoutParams().height = heights.length > pos ? heights[pos] : Ui.dp(PdfActivity.this, 400);
            h.iv.setImageDrawable(null);
            final Bitmap cached = bitmaps.get(pos);
            if (cached != null) {
                h.iv.setImageBitmap(cached);
                return;
            }
            bg.execute(new Runnable() {
                @Override public void run() {
                    final Bitmap b = page(pos);
                    if (b == null) return;
                    runOnUiThread(new Runnable() {
                        @Override public void run() { h.iv.setImageBitmap(b); }
                    });
                }
            });
        }

        final class VH extends RecyclerView.ViewHolder {
            final ImageView iv;

            VH(ImageView v) {
                super(v);
                iv = v;
            }
        }
    }

    /** log the path only: a query string can carry a token */
    private static String pathOnly(String url) {
        if (url == null) return "";
        int q = url.indexOf('?');
        String p = q >= 0 ? url.substring(0, q) : url;
        return p.length() > 120 ? p.substring(0, 120) : p;
    }
}
