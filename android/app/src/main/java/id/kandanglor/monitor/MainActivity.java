package id.kandanglor.monitor;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.Toast;

/**
 * Kandang Lor rev2: pembungkus WebView untuk web pemantau kandang.
 * - Membuka alamat server (bawaan https://kdg-lor.eh-repot.my.id). Tanda masuk (cookie) disimpan aplikasi 90 hari.
 * - Belum masuk (server menjawab 401) atau server tak terjangkau: halaman awal (assets/mulai.html) untuk menempel tautan /web dari bot Telegram.
 * - Dialog alert/confirm/prompt halaman tampil sebagai dialog Android; unduhan (Excel) masuk folder Download; pilih berkas didukung.
 * - Tautan ke situs lain dibuka di aplikasi lain. Tombol Kembali menelusuri riwayat halaman.
 */
public class MainActivity extends Activity {
    private static final String ALAMAT_BAWAAN = "https://kdg-lor.eh-repot.my.id";
    private static final String HALAMAN_AWAL = "file:///android_asset/mulai.html";
    private static final int REQ_FILE = 1001;
    private static final int REQ_IZIN = 1002;

    private WebView web;
    private SharedPreferences sp;
    private ValueCallback<Uri[]> chooserCb;
    private String[] unduhTunda;
    private boolean awalTampil = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences("kandang", MODE_PRIVATE);
        if (Build.VERSION.SDK_INT >= 21) getWindow().setStatusBarColor(Color.parseColor("#1F4E46"));

        web = new WebView(this);
        web.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        web.setBackgroundColor(Color.parseColor("#EEF5EF"));
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setTextZoom(100);                       // ukuran huruf HP tidak merusak tata letak
        s.setAllowFileAccess(false);              // asset tetap bisa dibuka
        s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSupportMultipleWindows(false);
        CookieManager.getInstance().setAcceptCookie(true);

        web.addJavascriptInterface(new Jembatan(), "KL");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return bukaTautan(r.getUrl());
            }

            @Override
            public void onPageStarted(WebView v, String url, android.graphics.Bitmap icon) {
                awalTampil = url != null && url.startsWith("file:///android_asset/");
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame() && !awalTampil) tampilAwal("putus");
            }

            @Override
            public void onReceivedHttpError(WebView v, WebResourceRequest r, WebResourceResponse res) {
                if (r.isForMainFrame() && !awalTampil && res.getStatusCode() == 401) tampilAwal("belum");
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView v, String url, String pesan, final JsResult hasil) {
                new AlertDialog.Builder(MainActivity.this).setMessage(pesan).setCancelable(false)
                        .setPositiveButton("OK", (d, w) -> hasil.confirm()).show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView v, String url, String pesan, final JsResult hasil) {
                new AlertDialog.Builder(MainActivity.this).setMessage(pesan).setCancelable(false)
                        .setPositiveButton("OK", (d, w) -> hasil.confirm())
                        .setNegativeButton("Batal", (d, w) -> hasil.cancel()).show();
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView v, String url, String pesan, String isi, final JsPromptResult hasil) {
                final EditText et = new EditText(MainActivity.this);
                et.setText(isi);
                new AlertDialog.Builder(MainActivity.this).setMessage(pesan).setView(et).setCancelable(false)
                        .setPositiveButton("OK", (d, w) -> hasil.confirm(et.getText().toString()))
                        .setNegativeButton("Batal", (d, w) -> hasil.cancel()).show();
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (chooserCb != null) chooserCb.onReceiveValue(null);
                chooserCb = cb;
                try {
                    startActivityForResult(p.createIntent(), REQ_FILE);
                } catch (ActivityNotFoundException e) {
                    chooserCb = null;
                    Toast.makeText(MainActivity.this, "Tidak ada aplikasi pemilih berkas", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }
        });
        web.setDownloadListener((url, ua, cd, mime, len) -> unduh(url, ua, cd, mime));

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else if (!bukaDariIntent(getIntent())) {
            buka();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        bukaDariIntent(intent);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (web != null) web.saveState(out);
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
        if (web != null) web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.removeJavascriptInterface("KL");
            web.destroy();
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    /* ---------- alamat dan navigasi ---------- */

    private String alamat() {
        return sp.getString("alamat", ALAMAT_BAWAAN);
    }

    private String hostServer() {
        Uri u = Uri.parse(alamat());
        return u.getHost() == null ? "" : u.getHost();
    }

    private void buka() {
        web.loadUrl(alamat() + "/");
    }

    private void tampilAwal(String pesan) {
        web.loadUrl(HALAMAN_AWAL + "?m=" + pesan);
    }

    /** Tautan dari luar (mis. tautan /web di Telegram) yang mengarah ke server ini dibuka di sini. */
    private boolean bukaDariIntent(Intent it) {
        if (it == null || !Intent.ACTION_VIEW.equals(it.getAction())) return false;
        Uri u = it.getData();
        if (u == null || !"https".equals(u.getScheme())) return false;
        if (!hostServer().equalsIgnoreCase(u.getHost()) && !Uri.parse(ALAMAT_BAWAAN).getHost().equalsIgnoreCase(u.getHost())) return false;
        web.loadUrl(u.toString());
        return true;
    }

    private boolean bukaTautan(Uri u) {
        String skema = u.getScheme() == null ? "" : u.getScheme();
        if (skema.equals("file") || skema.equals("about") || skema.equals("blob") || skema.equals("data")) return false;
        if ((skema.equals("https") || skema.equals("http")) && hostServer().equalsIgnoreCase(u.getHost())) return false;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, u));
        } catch (Exception e) {
            Toast.makeText(this, "Tidak bisa membuka tautan ini", Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    /* ---------- unduhan ---------- */

    private void unduh(String url, String ua, String cd, String mime) {
        if (Build.VERSION.SDK_INT <= 28 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            unduhTunda = new String[]{url, ua, cd, mime};
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_IZIN);
            return;
        }
        try {
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            String nama = URLUtil.guessFileName(url, cd, mime);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null) r.addRequestHeader("Cookie", cookie);
            if (ua != null) r.addRequestHeader("User-Agent", ua);
            if (mime != null && mime.length() > 0) r.setMimeType(mime);
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, nama);
            ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(r);
            Toast.makeText(this, "Mengunduh " + nama + " ke folder Download", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Unduhan gagal: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] izin, int[] hasil) {
        if (code == REQ_IZIN && unduhTunda != null) {
            String[] u = unduhTunda;
            unduhTunda = null;
            if (hasil.length > 0 && hasil[0] == PackageManager.PERMISSION_GRANTED) unduh(u[0], u[1], u[2], u[3]);
            else Toast.makeText(this, "Izin penyimpanan ditolak, unduhan dibatalkan", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int hasil, Intent data) {
        if (req == REQ_FILE && chooserCb != null) {
            chooserCb.onReceiveValue(hasil == RESULT_OK ? WebChromeClient.FileChooserParams.parseResult(hasil, data) : null);
            chooserCb = null;
            return;
        }
        super.onActivityResult(req, hasil, data);
    }

    /* ---------- jembatan untuk halaman awal (assets/mulai.html) ---------- */

    private class Jembatan {
        @JavascriptInterface
        public String alamat() {
            return MainActivity.this.alamat();
        }

        /** Simpan alamat server baru (hanya https). */
        @JavascriptInterface
        public boolean simpanAlamat(final String a) {
            if (a == null) return false;
            String t = a.trim();
            while (t.endsWith("/")) t = t.substring(0, t.length() - 1);
            Uri u = Uri.parse(t);
            if (!"https".equals(u.getScheme()) || u.getHost() == null || u.getHost().length() < 4) return false;
            sp.edit().putString("alamat", t).apply();
            return true;
        }

        /** Buka tautan masuk dari bot Telegram. Hanya tautan https ke alamat server yang diterima. */
        @JavascriptInterface
        public boolean masuk(final String tautan) {
            if (tautan == null) return false;
            final Uri u = Uri.parse(tautan.trim());
            if (!"https".equals(u.getScheme()) || u.getHost() == null || !hostServer().equalsIgnoreCase(u.getHost())) return false;
            runOnUiThread(() -> web.loadUrl(u.toString()));
            return true;
        }

        @JavascriptInterface
        public void buka() {
            runOnUiThread(() -> MainActivity.this.buka());
        }
    }
}
