package com.kiyan.yttaa;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.util.HashSet;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private static final int FILE_CHOOSER_REQUEST = 1001;

    private FrameLayout rootLayout;
    private WebView webView;
    private ProgressBar topProgressBar;
    private View loadingGlowBar;
    private Button fabMenuBtn;

    private ValueCallback<Uri[]> filePathCallback;
    private final Handler progressHandler = new Handler(Looper.getMainLooper());
    private final Set<Long> trackedDownloadIds = new HashSet<>();
    private boolean isPollingDownloads = false;

    private final Runnable downloadProgressRunnable = new Runnable() {
        @Override
        public void run() {
            pollActiveDownloads();
            if (!trackedDownloadIds.isEmpty()) {
                progressHandler.postDelayed(this, 600);
            } else {
                isPollingDownloads = false;
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(Color.parseColor("#090514"));

        webView = new WebView(this);
        rootLayout.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        setupLoadingAnimationOverlay();
        setupFloatingMenuButton();
        setContentView(rootLayout);

        setupWebView();
        webView.loadUrl("https://animasu.me/");
    }

    private void setupLoadingAnimationOverlay() {
        LinearLayout topWrap = new LinearLayout(this);
        topWrap.setOrientation(LinearLayout.VERTICAL);

        topProgressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        topProgressBar.setMax(100);
        topProgressBar.setProgress(0);
        topProgressBar.setVisibility(View.GONE);
        topProgressBar.getProgressDrawable().setColorFilter(
                Color.parseColor("#C77DFF"),
                android.graphics.PorterDuff.Mode.SRC_IN
        );

        loadingGlowBar = new View(this);
        loadingGlowBar.setBackgroundColor(Color.parseColor("#56CFE1"));
        loadingGlowBar.setVisibility(View.GONE);

        topWrap.addView(topProgressBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(4)
        ));
        topWrap.addView(loadingGlowBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(2)
        ));

        rootLayout.addView(topWrap, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
        ));
    }

    private void startLoadingAnim() {
        topProgressBar.setVisibility(View.VISIBLE);
        loadingGlowBar.setVisibility(View.VISIBLE);
        AlphaAnimation pulse = new AlphaAnimation(0.25f, 1.0f);
        pulse.setDuration(450);
        pulse.setRepeatMode(Animation.REVERSE);
        pulse.setRepeatCount(Animation.INFINITE);
        loadingGlowBar.startAnimation(pulse);
    }

    private void stopLoadingAnim() {
        loadingGlowBar.clearAnimation();
        loadingGlowBar.setVisibility(View.GONE);
        topProgressBar.setProgress(100);
        progressHandler.postDelayed(() -> {
            topProgressBar.setVisibility(View.GONE);
            topProgressBar.setProgress(0);
        }, 250);
    }

    private void setupFloatingMenuButton() {
        fabMenuBtn = new Button(this);
        fabMenuBtn.setText("KY");
        fabMenuBtn.setTextColor(Color.WHITE);
        fabMenuBtn.setTextSize(13f);
        fabMenuBtn.setAllCaps(false);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(999));
        bg.setColor(Color.parseColor("#9D4EDD"));
        bg.setStroke(dp(1), Color.parseColor("#56CFE1"));
        fabMenuBtn.setBackground(bg);
        fabMenuBtn.setElevation(dp(8));

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(dp(46), dp(46));
        params.gravity = Gravity.BOTTOM | Gravity.END;
        params.setMargins(dp(16), dp(16), dp(16), dp(72));

        fabMenuBtn.setOnClickListener(v -> showQuickActionDialog());
        rootLayout.addView(fabMenuBtn, params);
    }

    private void showQuickActionDialog() {
        String[] items = {
                "Buka Portal Hub (index.html)",
                "Buka Animasu (https://animasu.me/)",
                "Buka SSSTik",
                "Buka SaveFrom",
                "Buka Vookmail",
                "Bersihkan Iklan Halaman Sekarang",
                "Muat Ulang Halaman"
        };

        new AlertDialog.Builder(this)
                .setTitle("kiyan×yttaa Menu")
                .setItems(items, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            webView.loadUrl("file:///android_asset/index.html");
                            break;
                        case 1:
                            webView.loadUrl("https://animasu.me/");
                            break;
                        case 2:
                            webView.loadUrl("https://ssstik.io/id");
                            break;
                        case 3:
                            webView.loadUrl("https://savefrom.co.id/youtube-video-downloader");
                            break;
                        case 4:
                            webView.loadUrl("https://www.vookmail.com/temporary-email-generator");
                            break;
                        case 5:
                            injectAdCleanerJs(webView);
                            Toast.makeText(this, "Pembersih iklan dijalankan", Toast.LENGTH_SHORT).show();
                            break;
                        case 6:
                            webView.reload();
                            break;
                    }
                })
                .show();
    }

    private void injectAdCleanerJs(WebView view) {
        if (view == null) return;
        String js = "(function(){" +
                "const badWords=['slot','gacor','spin','togel','casino','judol','ads','banner','popup','iklan','adsterra','propeller','popads'];" +
                "function clean(){" +
                "  document.querySelectorAll('iframe,ins,a,div,section').forEach(el=>{" +
                "    const txt=(el.innerText||'').toLowerCase();" +
                "    const cls=(el.className||'').toString().toLowerCase();" +
                "    const id=(el.id||'').toString().toLowerCase();" +
                "    const src=(el.getAttribute('src')||el.getAttribute('href')||'').toLowerCase();" +
                "    const st=window.getComputedStyle(el);" +
                "    const isFixed=(st.position==='fixed'||st.position==='sticky') && !el.closest('header,nav');" +
                "    const hit=badWords.some(w=>cls.includes(w)||id.includes(w)||src.includes(w)||(txt.length>0 && txt.length<140 && (txt.includes('slot')||txt.includes('gacor')||txt.includes('tutup iklan'))));" +
                "    if(hit || (isFixed && el.tagName!=='BUTTON' && el.tagName!=='INPUT')){" +
                "      el.style.setProperty('display','none','important');" +
                "      el.style.setProperty('visibility','hidden','important');" +
                "      el.style.setProperty('height','0px','important');" +
                "    }" +
                "  });" +
                "}" +
                "clean();" +
                "if(!window.__kyAdObserver){" +
                "  window.__kyAdObserver=new MutationObserver(clean);" +
                "  window.__kyAdObserver.observe(document.documentElement,{childList:true,subtree:true});" +
                "}" +
                "})();";
        view.evaluateJavascript(js, null);
    }

    private void setupWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        settings.setSupportMultipleWindows(false);
        settings.setUserAgentString(
                "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        );

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (AdBlockHelper.isAdUrl(url) || isLikelyAdDomain(url)) {
                    return true;
                }
                if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("file://")) {
                    return false;
                }
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Tidak dapat membuka tautan", Toast.LENGTH_SHORT).show();
                }
                return true;
            }

            @Nullable
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (AdBlockHelper.isAdUrl(url) || isLikelyAdDomain(url)) {
                    return new WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            new ByteArrayInputStream(new byte[0])
                    );
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                startLoadingAnim();
                notifyPageEvent("started", url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                stopLoadingAnim();
                injectAdCleanerJs(view);
                notifyPageEvent("finished", url);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request != null && request.isForMainFrame()) {
                    stopLoadingAnim();
                    String failedUrl = request.getUrl() != null ? request.getUrl().toString() : "";
                    String desc = error != null && error.getDescription() != null
                            ? error.getDescription().toString()
                            : "ERR_NAME_NOT_RESOLVED";
                    showErrorPage(view, failedUrl, desc);
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                super.onProgressChanged(view, newProgress);
                if (newProgress < 100) {
                    if (topProgressBar.getVisibility() != View.VISIBLE) {
                        startLoadingAnim();
                    }
                    topProgressBar.setProgress(Math.max(8, newProgress));
                    if (newProgress > 35) {
                        injectAdCleanerJs(view);
                    }
                } else {
                    stopLoadingAnim();
                    injectAdCleanerJs(view);
                }
            }

            @Override
            public boolean onShowFileChooser(
                    WebView webView,
                    ValueCallback<Uri[]> filePathCallback,
                    FileChooserParams fileChooserParams
            ) {
                if (MainActivity.this.filePathCallback != null) {
                    MainActivity.this.filePathCallback.onReceiveValue(null);
                }
                MainActivity.this.filePathCallback = filePathCallback;

                Intent intent = fileChooserParams.createIntent();
                try {
                    startActivityForResult(intent, FILE_CHOOSER_REQUEST);
                } catch (Exception e) {
                    MainActivity.this.filePathCallback = null;
                    Toast.makeText(MainActivity.this, "Pemilih file tidak tersedia", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }
        });

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(
                    String url,
                    String userAgent,
                    String contentDisposition,
                    String mimeType,
                    long contentLength
            ) {
                if (url == null || url.trim().isEmpty()) {
                    return;
                }
                startSystemDownload(url, userAgent, contentDisposition, mimeType);
            }
        });
    }

    private boolean isLikelyAdDomain(String url) {
        if (url == null) return false;
        String lower = url.toLowerCase();
        String[] blocked = {
                "doubleclick.net", "googlesyndication.com", "adservice.google",
                "adsterra", "popads", "propellerads", "exoclick", "juicyads",
                "mgid.com", "taboola.com", "outbrain.com", "histats.com", "cnzz.com"
        };
        for (String b : blocked) {
            if (lower.contains(b)) return true;
        }
        return false;
    }

    private void showErrorPage(WebView view, String failedUrl, String description) {
        String safeUrl = failedUrl.replace("'", "\\'").replace("\"", "&quot;");
        String safeDesc = description.replace("<", "&lt;").replace(">", "&gt;");
        String html = "<!DOCTYPE html><html lang='id'><head><meta charset='UTF-8'>" +
                "<meta name='viewport' content='width=device-width, initial-scale=1.0'>" +
                "<style>body{margin:0;min-height:100vh;display:grid;place-items:center;padding:20px;" +
                "background:#090514;color:#f5efff;font-family:sans-serif;text-align:center;}" +
                ".box{max-width:420px;padding:22px;border-radius:18px;background:rgba(34,19,68,0.85);" +
                "border:1px solid rgba(199,125,255,0.3);}" +
                "h2{margin:0 0 8px;font-size:18px;color:#c77dff;}" +
                "p{margin:0 0 12px;font-size:13px;color:#b5a6d6;word-break:break-word;}" +
                "button{padding:10px 16px;margin:4px;border:none;border-radius:10px;font-weight:700;" +
                "background:#9d4edd;color:#fff;cursor:pointer;}" +
                ".sec{background:rgba(255,255,255,0.1);}</style></head><body><div class='box'>" +
                "<h2>Halaman Tidak Dapat Dimuat</h2>" +
                "<p>URL: " + safeUrl + "</p>" +
                "<p>Detail: " + safeDesc + "</p>" +
                "<button onclick=\"location.href='" + safeUrl + "'\">Muat Ulang</button>" +
                "<button class='sec' onclick=\"location.href='https://animasu.me/'\">Animasu</button>" +
                "</div></body></html>";
        view.loadDataWithBaseURL(failedUrl, html, "text/html", "utf-8", null);
    }

    private long startSystemDownload(String url, String userAgent, String contentDisposition, String mimeType) {
        try {
            String fileName = URLUtil.guessFileName(url, contentDisposition, mimeType);
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle(fileName);
            request.setDescription("Mengunduh melalui kiyan×yttaa");
            if (mimeType != null && !mimeType.isEmpty()) {
                request.setMimeType(mimeType);
            }
            if (userAgent != null && !userAgent.isEmpty()) {
                request.addRequestHeader("User-Agent", userAgent);
            }
            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null && !cookies.isEmpty()) {
                request.addRequestHeader("Cookie", cookies);
            }
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);

            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            long downloadId = dm.enqueue(request);

            trackedDownloadIds.add(downloadId);
            sendDownloadUpdateToWeb(downloadId, fileName, url, 0, 0, 0, "downloading");
            startProgressPolling();

            Toast.makeText(this, "Mulai mengunduh: " + fileName, Toast.LENGTH_SHORT).show();
            return downloadId;
        } catch (Exception e) {
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                startActivity(intent);
            } catch (Exception ignored) {
                Toast.makeText(this, "Gagal memulai unduhan", Toast.LENGTH_SHORT).show();
            }
            return -1L;
        }
    }

    private void startProgressPolling() {
        if (!isPollingDownloads) {
            isPollingDownloads = true;
            progressHandler.postDelayed(downloadProgressRunnable, 300);
        }
    }

    private void pollActiveDownloads() {
        if (trackedDownloadIds.isEmpty()) {
            return;
        }

        DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        Set<Long> finishedIds = new HashSet<>();

        for (Long id : trackedDownloadIds) {
            DownloadManager.Query query = new DownloadManager.Query().setFilterById(id);
            try (Cursor cursor = dm.query(query)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int statusIdx = cursor.getColumnIndex("status");
                    int bytesSoFarIdx = cursor.getColumnIndex("bytes_so_far");
                    int totalBytesIdx = cursor.getColumnIndex("total_size");
                    int titleIdx = cursor.getColumnIndex("title");
                    int uriIdx = cursor.getColumnIndex("uri");

                    int status = statusIdx >= 0 ? cursor.getInt(statusIdx) : DownloadManager.STATUS_RUNNING;
                    long bytesSoFar = bytesSoFarIdx >= 0 ? cursor.getLong(bytesSoFarIdx) : 0L;
                    long totalBytes = totalBytesIdx >= 0 ? cursor.getLong(totalBytesIdx) : -1L;
                    String title = titleIdx >= 0 ? cursor.getString(titleIdx) : "file_unduhan";
                    String srcUrl = uriIdx >= 0 ? cursor.getString(uriIdx) : "";

                    int progress = 0;
                    if (totalBytes > 0) {
                        progress = (int) Math.min(100, Math.max(0, (bytesSoFar * 100L) / totalBytes));
                    }

                    String stateStr = "downloading";
                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        progress = 100;
                        stateStr = "completed";
                        finishedIds.add(id);
                    } else if (status == DownloadManager.STATUS_FAILED) {
                        stateStr = "failed";
                        finishedIds.add(id);
                    } else if (status == DownloadManager.STATUS_PAUSED) {
                        stateStr = "paused";
                    }

                    sendDownloadUpdateToWeb(id, title, srcUrl, progress, bytesSoFar, totalBytes, stateStr);
                } else {
                    finishedIds.add(id);
                }
            } catch (Exception ignored) {
            }
        }

        trackedDownloadIds.removeAll(finishedIds);
    }

    private void sendDownloadUpdateToWeb(
            long id,
            String fileName,
            String url,
            int progress,
            long downloadedBytes,
            long totalBytes,
            String status
    ) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("id", String.valueOf(id));
            payload.put("fileName", fileName);
            payload.put("url", url);
            payload.put("progress", progress);
            payload.put("downloadedBytes", downloadedBytes);
            payload.put("totalBytes", totalBytes);
            payload.put("status", status);

            final String jsonStr = JSONObject.quote(payload.toString());
            runOnUiThread(() -> {
                if (webView != null) {
                    webView.evaluateJavascript(
                            "if(window.onNativeDownloadUpdate){window.onNativeDownloadUpdate(" + jsonStr + ");}",
                            null
                    );
                }
            });
        } catch (Exception ignored) {
        }
    }

    private void notifyPageEvent(String eventType, String url) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("event", eventType);
            payload.put("url", url);
            final String jsonStr = JSONObject.quote(payload.toString());
            runOnUiThread(() -> {
                if (webView != null) {
                    webView.evaluateJavascript(
                            "if(window.onNativePageEvent){window.onNativePageEvent(" + jsonStr + ");}",
                            null
                    );
                }
            });
        } catch (Exception ignored) {
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private class AndroidBridge {
        @JavascriptInterface
        public void startDownloadFromWeb(String url, String fileName) {
            if (url == null || url.trim().isEmpty()) {
                return;
            }
            runOnUiThread(() -> {
                String ua = webView.getSettings().getUserAgentString();
                long id = startSystemDownload(url, ua, null, null);
                if (id > 0 && fileName != null && !fileName.trim().isEmpty()) {
                    sendDownloadUpdateToWeb(id, fileName.trim(), url, 0, 0, 0, "downloading");
                }
            });
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST) {
            if (filePathCallback == null) {
                return;
            }
            Uri[] results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        progressHandler.removeCallbacks(downloadProgressRunnable);
        super.onDestroy();
    }
}
