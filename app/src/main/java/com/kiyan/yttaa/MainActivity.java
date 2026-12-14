package com.kiyan.yttaa;

import android.Manifest;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.MimeTypeMap;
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

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private static final int FILE_CHOOSER_REQUEST = 1001;
    private static final int NOTIFICATION_PERMISSION_REQUEST = 1002;

    private static final String HOME_URL = "file:///android_asset/index.html";
    private static final String URL_ANIMASU = "https://animasu.me/";
    private static final String URL_SSSTIK = "https://ssstik.io/id";
    private static final String URL_SAVEFROM = "https://savefrom.co.id/youtube-video-downloader";
    private static final String URL_VOOKMAIL = "https://www.vookmail.com/temporary-email-generator";

    private FrameLayout rootLayout;
    private LinearLayout mainColumnLayout;
    private FrameLayout webContainerLayout;
    private FrameLayout fullscreenContainer;
    private LinearLayout topBarLayout;
    private LinearLayout bottomBarLayout;

    private WebView webView;
    private View customVideoView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private boolean isManualWebFullscreen = false;
    private boolean adBlockEnabled = true;

    private ProgressBar topProgressBar;
    private View loadingGlowBar;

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

        mainColumnLayout = new LinearLayout(this);
        mainColumnLayout.setOrientation(LinearLayout.VERTICAL);
        mainColumnLayout.setBackgroundColor(Color.parseColor("#090514"));

        setupTopBar();
        setupLoadingBar();

        webContainerLayout = new FrameLayout(this);
        webView = new WebView(this);
        webContainerLayout.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        mainColumnLayout.addView(webContainerLayout, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1.0f
        ));

        setupBottomBar();

        rootLayout.addView(mainColumnLayout, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        fullscreenContainer = new FrameLayout(this);
        fullscreenContainer.setBackgroundColor(Color.BLACK);
        fullscreenContainer.setVisibility(View.GONE);
        rootLayout.addView(fullscreenContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        setContentView(rootLayout);

        setupWebView();
        webView.loadUrl(HOME_URL);

        progressHandler.postDelayed(this::requestNotificationPermissionSafely, 500);
    }

    private String getAppVersionLabel() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            String verName = info.versionName != null ? info.versionName : "1.0";
            long verCode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? info.getLongVersionCode()
                    : info.versionCode;
            return "v" + verName + " (" + verCode + ")";
        } catch (Exception e) {
            return "v1.0";
        }
    }

    private void requestNotificationPermissionSafely() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(
                            this,
                            new String[]{Manifest.permission.POST_NOTIFICATIONS},
                            NOTIFICATION_PERMISSION_REQUEST
                    );
                }
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == NOTIFICATION_PERMISSION_REQUEST) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (!granted) {
                Toast.makeText(this, "Izin notifikasi belum aktif (cek di Setelan HP)", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void setupTopBar() {
        topBarLayout = new LinearLayout(this);
        topBarLayout.setOrientation(LinearLayout.HORIZONTAL);
        topBarLayout.setGravity(Gravity.CENTER_VERTICAL);
        topBarLayout.setBackgroundColor(Color.parseColor("#180E30"));
        topBarLayout.setPadding(dp(8), dp(5), dp(8), dp(5));

        Button btnBack = makeBarButton("←", false);
        btnBack.setOnClickListener(v -> {
            if (customVideoView != null || isManualWebFullscreen) {
                exitAnyFullscreen();
            } else if (webView != null && webView.canGoBack()) {
                webView.goBack();
            }
        });

        Button btnHome = makeBarButton("Beranda", false);
        btnHome.setOnClickListener(v -> {
            exitAnyFullscreen();
            if (webView != null) {
                webView.loadUrl(HOME_URL);
            }
        });

        Button btnFullscreen = makeBarButton("⛶ Putar", false);
        btnFullscreen.setOnClickListener(v -> toggleVideoFullscreenAndRotate());

        Button btnMenu = makeBarButton("Menu ▾", true);
        btnMenu.setOnClickListener(v -> showTopMenuOptions());

        topBarLayout.addView(btnBack, barBtnParams(0, 0.8f));
        topBarLayout.addView(btnHome, barBtnParams(dp(5), 1.15f));
        topBarLayout.addView(btnFullscreen, barBtnParams(dp(5), 1.25f));
        topBarLayout.addView(btnMenu, barBtnParams(dp(5), 1.3f));

        mainColumnLayout.addView(topBarLayout, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
    }

    private void setupBottomBar() {
        bottomBarLayout = new LinearLayout(this);
        bottomBarLayout.setOrientation(LinearLayout.HORIZONTAL);
        bottomBarLayout.setGravity(Gravity.CENTER_VERTICAL);
        bottomBarLayout.setBackgroundColor(Color.parseColor("#140B29"));
        bottomBarLayout.setPadding(dp(8), dp(4), dp(8), dp(4));

        Button btnAnime = makeBarButton("Animasu", false);
        btnAnime.setOnClickListener(v -> {
            exitAnyFullscreen();
            webView.loadUrl(URL_ANIMASU);
        });

        Button btnTiktok = makeBarButton("SSSTik", false);
        btnTiktok.setOnClickListener(v -> {
            exitAnyFullscreen();
            webView.loadUrl(URL_SSSTIK);
        });

        Button btnYt = makeBarButton("SaveFrom", false);
        btnYt.setOnClickListener(v -> {
            exitAnyFullscreen();
            webView.loadUrl(URL_SAVEFROM);
        });

        Button btnMail = makeBarButton("Vookmail", true);
        btnMail.setOnClickListener(v -> {
            exitAnyFullscreen();
            webView.loadUrl(URL_VOOKMAIL);
        });

        bottomBarLayout.addView(btnAnime, barBtnParams(0, 1.0f));
        bottomBarLayout.addView(btnTiktok, barBtnParams(dp(5), 1.0f));
        bottomBarLayout.addView(btnYt, barBtnParams(dp(5), 1.0f));
        bottomBarLayout.addView(btnMail, barBtnParams(dp(5), 1.0f));

        mainColumnLayout.addView(bottomBarLayout, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
    }

    private void showTopMenuOptions() {
        String adStatusLabel = adBlockEnabled ? "Pemblokir Iklan: AKTIF (Matikan)" : "Pemblokir Iklan: MATI (Aktifkan)";
        String[] options = {
                "Animasu (Anime)",
                "SSSTik (TikTok No Watermark)",
                "SaveFrom (YouTube Downloader)",
                "Vookmail (Email Generator)",
                adStatusLabel,
                "Versi APK: " + getAppVersionLabel()
        };

        new AlertDialog.Builder(this)
                .setTitle("kiyan×yttaa • Menu")
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            exitAnyFullscreen();
                            webView.loadUrl(URL_ANIMASU);
                            break;
                        case 1:
                            exitAnyFullscreen();
                            webView.loadUrl(URL_SSSTIK);
                            break;
                        case 2:
                            exitAnyFullscreen();
                            webView.loadUrl(URL_SAVEFROM);
                            break;
                        case 3:
                            exitAnyFullscreen();
                            webView.loadUrl(URL_VOOKMAIL);
                            break;
                        case 4:
                            adBlockEnabled = !adBlockEnabled;
                            if (adBlockEnabled) {
                                injectAdCleanerJs(webView);
                            }
                            Toast.makeText(
                                    this,
                                    adBlockEnabled ? "Pemblokiran iklan aktif" : "Pemblokiran iklan nonaktif",
                                    Toast.LENGTH_SHORT
                            ).show();
                            break;
                        case 5:
                            Toast.makeText(
                                    this,
                                    "Versi APK: " + getAppVersionLabel(),
                                    Toast.LENGTH_LONG
                            ).show();
                            break;
                    }
                })
                .show();
    }

    private void toggleVideoFullscreenAndRotate() {
        if (customVideoView != null || isManualWebFullscreen) {
            exitAnyFullscreen();
            return;
        }
        if (webView == null) return;

        isManualWebFullscreen = true;
        topBarLayout.setVisibility(View.GONE);
        bottomBarLayout.setVisibility(View.GONE);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        setSystemBarsHidden(true);

        String js = "(function(){" +
                "const vid=document.querySelector('video');" +
                "const target=vid||(Array.from(document.querySelectorAll('iframe')).find(f=>(f.offsetWidth*f.offsetHeight)>40000));" +
                "if(target){" +
                "  if(!document.getElementById('__ky_fs_style')){" +
                "    const st=document.createElement('style');" +
                "    st.id='__ky_fs_style';" +
                "    st.textContent='.__ky_fs_box{position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;max-width:100vw!important;max-height:100vh!important;z-index:2147483647!important;background:#000!important;object-fit:contain!important;}';" +
                "    document.head.appendChild(st);" +
                "  }" +
                "  target.classList.add('__ky_fs_box');" +
                "  if(target.requestFullscreen){target.requestFullscreen().catch(()=>{});}" +
                "  else if(target.webkitRequestFullscreen){target.webkitRequestFullscreen();}" +
                "}" +
                "})();";
        webView.evaluateJavascript(js, null);
        Toast.makeText(this, "Layar penuh & rotasi otomatis aktif", Toast.LENGTH_SHORT).show();
    }

    private void exitAnyFullscreen() {
        if (customVideoView != null) {
            exitFullscreenVideo();
            return;
        }
        if (isManualWebFullscreen) {
            isManualWebFullscreen = false;
            setSystemBarsHidden(false);
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            topBarLayout.setVisibility(View.VISIBLE);
            bottomBarLayout.setVisibility(View.VISIBLE);
            if (webView != null) {
                webView.evaluateJavascript(
                        "document.querySelectorAll('.__ky_fs_box').forEach(el=>el.classList.remove('__ky_fs_box'));",
                        null
                );
            }
        }
    }

    private void setupLoadingBar() {
        LinearLayout loadWrap = new LinearLayout(this);
        loadWrap.setOrientation(LinearLayout.VERTICAL);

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

        loadWrap.addView(topProgressBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(3)
        ));
        loadWrap.addView(loadingGlowBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(2)
        ));

        mainColumnLayout.addView(loadWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
    }

    private Button makeBarButton(String label, boolean highlight) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setTextColor(Color.parseColor(highlight ? "#FFFFFF" : "#E8DCFF"));
        btn.setTextSize(11.5f);
        btn.setAllCaps(false);
        btn.setPadding(dp(6), dp(4), dp(6), dp(4));
        btn.setBackgroundColor(Color.parseColor(highlight ? "#7B2CBF" : "#28174D"));
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        return btn;
    }

    private LinearLayout.LayoutParams barBtnParams(int leftMargin, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(34), weight);
        p.leftMargin = leftMargin;
        return p;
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

    private void setSystemBarsHidden(boolean hide) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                if (hide) {
                    controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                    controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                } else {
                    controller.show(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                }
            }
        } else {
            View decor = getWindow().getDecorView();
            if (hide) {
                decor.setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                );
            } else {
                decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
            }
        }
    }

    private void enterFullscreenVideo(View view, WebChromeClient.CustomViewCallback callback) {
        if (customVideoView != null) {
            callback.onCustomViewHidden();
            return;
        }
        customVideoView = view;
        customViewCallback = callback;

        topBarLayout.setVisibility(View.GONE);
        bottomBarLayout.setVisibility(View.GONE);
        mainColumnLayout.setVisibility(View.GONE);

        fullscreenContainer.removeAllViews();
        fullscreenContainer.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        fullscreenContainer.setVisibility(View.VISIBLE);
        fullscreenContainer.bringToFront();

        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        setSystemBarsHidden(true);
    }

    private void exitFullscreenVideo() {
        if (customVideoView == null) {
            return;
        }
        setSystemBarsHidden(false);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);

        fullscreenContainer.setVisibility(View.GONE);
        fullscreenContainer.removeAllViews();
        customVideoView = null;

        if (customViewCallback != null) {
            customViewCallback.onCustomViewHidden();
            customViewCallback = null;
        }

        mainColumnLayout.setVisibility(View.VISIBLE);
        topBarLayout.setVisibility(View.VISIBLE);
        bottomBarLayout.setVisibility(View.VISIBLE);
    }

    private void injectAdCleanerJs(WebView view) {
        if (view == null || !adBlockEnabled) return;
        String currentUrl = view.getUrl();
        if (currentUrl != null && currentUrl.startsWith("file:///android_asset/")) {
            return;
        }
        String js = "(function(){" +
                "const badWords=['slot','gacor','spin','togel','casino','judol','adsterra','propeller','popads','exoclick','juicyads','mgid','taboola','outbrain'];" +
                "function clean(){" +
                "  document.querySelectorAll('iframe,ins,a,div,section').forEach(el=>{" +
                "    if(el.closest('video') || el.classList.contains('__ky_fs_box')) return;" +
                "    const txt=(el.innerText||'').toLowerCase();" +
                "    const cls=(el.className||'').toString().toLowerCase();" +
                "    const id=(el.id||'').toString().toLowerCase();" +
                "    const src=(el.getAttribute('src')||el.getAttribute('href')||'').toLowerCase();" +
                "    const st=window.getComputedStyle(el);" +
                "    const isFixed=(st.position==='fixed'||st.position==='sticky') && !el.closest('header,nav,video');" +
                "    const hit=badWords.some(w=>cls.includes(w)||id.includes(w)||src.includes(w)||(txt.length>0 && txt.length<120 && (txt.includes('slot')||txt.includes('gacor')||txt.includes('tutup iklan'))));" +
                "    if(hit || (isFixed && el.tagName!=='BUTTON' && el.tagName!=='INPUT' && el.tagName!=='VIDEO')){" +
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

    private boolean shouldBlockUrl(String url) {
        if (!adBlockEnabled || url == null || url.trim().isEmpty()) {
            return false;
        }
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.contains("animasu") || lower.contains("ssstik") || lower.contains("savefrom") || lower.contains("vookmail")) {
            return false;
        }
        return AdBlockHelper.isAdUrl(url) || isLikelyAdDomain(lower);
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
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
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
                if (shouldBlockUrl(url)) {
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
                if (shouldBlockUrl(url)) {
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
                if (adBlockEnabled) {
                    injectAdCleanerJs(view);
                }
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
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                if (adBlockEnabled && !isUserGesture) {
                    return false;
                }
                WebView.HitTestResult hit = view.getHitTestResult();
                String extraUrl = hit != null ? hit.getExtra() : null;
                if (extraUrl != null && !extraUrl.isEmpty() && !shouldBlockUrl(extraUrl)) {
                    view.loadUrl(extraUrl);
                }
                return false;
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                enterFullscreenVideo(view, callback);
            }

            @Override
            public void onHideCustomView() {
                exitFullscreenVideo();
            }

            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                super.onProgressChanged(view, newProgress);
                if (newProgress < 100) {
                    if (topProgressBar.getVisibility() != View.VISIBLE) {
                        startLoadingAnim();
                    }
                    topProgressBar.setProgress(Math.max(8, newProgress));
                    if (newProgress > 35 && adBlockEnabled) {
                        injectAdCleanerJs(view);
                    }
                } else {
                    stopLoadingAnim();
                    if (adBlockEnabled) {
                        injectAdCleanerJs(view);
                    }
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
                startSystemDownload(url, userAgent, contentDisposition, mimeType, null);
            }
        });
    }

    private boolean isLikelyAdDomain(String lowerUrl) {
        String[] blocked = {
                "doubleclick.net", "googlesyndication.com", "adservice.google",
                "adsterra", "popads", "propellerads", "exoclick", "juicyads",
                "mgid.com", "taboola.com", "outbrain.com", "histats.com", "cnzz.com"
        };
        for (String b : blocked) {
            if (lowerUrl.contains(b)) return true;
        }
        return false;
    }

    private String resolveFileName(String url, String contentDisposition, String mimeType, String customName) {
        String baseName = (customName != null) ? customName.trim() : "";
        if (baseName.isEmpty()) {
            baseName = URLUtil.guessFileName(url, contentDisposition, mimeType);
        }
        if (baseName == null || baseName.trim().isEmpty()) {
            baseName = "kiyan_yttaa_" + System.currentTimeMillis();
        }

        baseName = baseName.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        String lowerName = baseName.toLowerCase(Locale.ROOT);
        String lowerUrl = (url != null ? url : "").toLowerCase(Locale.ROOT);
        String lowerMime = (mimeType != null ? mimeType : "").toLowerCase(Locale.ROOT);

        String detectedExt = null;
        if (lowerMime.contains("video/mp4") || lowerUrl.contains(".mp4")) {
            detectedExt = ".mp4";
        } else if (lowerMime.contains("audio/mpeg") || lowerMime.contains("audio/mp3") || lowerUrl.contains(".mp3")) {
            detectedExt = ".mp3";
        } else if (lowerMime.contains("video/webm") || lowerUrl.contains(".webm")) {
            detectedExt = ".webm";
        } else if (lowerMime.contains("audio/mp4") || lowerMime.contains("audio/m4a") || lowerUrl.contains(".m4a")) {
            detectedExt = ".m4a";
        } else if (lowerMime.contains("image/jpeg") || lowerMime.contains("image/jpg") || lowerUrl.contains(".jpg") || lowerUrl.contains(".jpeg")) {
            detectedExt = ".jpg";
        } else if (lowerMime.contains("image/png") || lowerUrl.contains(".png")) {
            detectedExt = ".png";
        } else if (lowerMime.contains("application/zip") || lowerUrl.contains(".zip")) {
            detectedExt = ".zip";
        } else if (lowerMime.contains("application/vnd.android.package-archive") || lowerUrl.contains(".apk")) {
            detectedExt = ".apk";
        } else if (mimeType != null && !mimeType.isEmpty() && !lowerMime.contains("octet-stream")) {
            String extFromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType);
            if (extFromMime != null && !extFromMime.isEmpty()) {
                detectedExt = "." + extFromMime.toLowerCase(Locale.ROOT);
            }
        }

        boolean endsWithBin = lowerName.endsWith(".bin");
        boolean hasKnownExt = lowerName.matches(".*\\.(mp4|mp3|webm|m4a|mkv|avi|mov|jpg|jpeg|png|webp|gif|zip|rar|7z|pdf|apk)$");

        if (detectedExt != null && (endsWithBin || !hasKnownExt)) {
            if (endsWithBin) {
                baseName = baseName.substring(0, baseName.length() - 4);
            }
            baseName = baseName + detectedExt;
        } else if (endsWithBin) {
            baseName = baseName.substring(0, baseName.length() - 4) + ".mp4";
        }

        return baseName;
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
                "<button class='sec' onclick=\"location.href='" + HOME_URL + "'\">Beranda</button>" +
                "</div></body></html>";
        view.loadDataWithBaseURL(failedUrl, html, "text/html", "utf-8", null);
    }

    private long startSystemDownload(
            String url,
            String userAgent,
            String contentDisposition,
            String mimeType,
            String customName
    ) {
        long tempId = System.currentTimeMillis();
        String fileName = resolveFileName(url, contentDisposition, mimeType, customName);
        try {
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                openDownloadInExternalBrowser(url);
                sendDownloadUpdateToWeb(tempId, fileName, url, 0, 0, 0, "failed");
                return -1L;
            }

            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle(fileName);
            request.setDescription("Mengunduh melalui kiyan×yttaa");
            if (mimeType != null && !mimeType.isEmpty() && !mimeType.toLowerCase(Locale.ROOT).contains("octet-stream")) {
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
            sendDownloadUpdateToWeb(tempId, fileName, url, 0, 0, 0, "failed");
            openDownloadInExternalBrowser(url);
            return -1L;
        }
    }

    private void openDownloadInExternalBrowser(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
            Toast.makeText(this, "Dialihkan ke browser eksternal", Toast.LENGTH_SHORT).show();
        } catch (Exception ignored) {
            Toast.makeText(this, "Gagal memulai unduhan", Toast.LENGTH_SHORT).show();
        }
    }

    private void cancelSystemDownload(String idStr) {
        try {
            long downloadId = Long.parseLong(idStr);
            trackedDownloadIds.remove(downloadId);
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            dm.remove(downloadId);
        } catch (Exception ignored) {
        }
        sendDownloadUpdateToWebByIdStr(idStr, "", "", 0, 0, 0, "cancelled");
        Toast.makeText(this, "Unduhan dibatalkan", Toast.LENGTH_SHORT).show();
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
                    String title = titleIdx >= 0 ? cursor.getString(titleIdx) : "file_unduhan.mp4";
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
        sendDownloadUpdateToWebByIdStr(String.valueOf(id), fileName, url, progress, downloadedBytes, totalBytes, status);
    }

    private void sendDownloadUpdateToWebByIdStr(
            String idStr,
            String fileName,
            String url,
            int progress,
            long downloadedBytes,
            long totalBytes,
            String status
    ) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("id", idStr);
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
                long id = startSystemDownload(url.trim(), ua, null, null, fileName);
                if (id > 0 && fileName != null && !fileName.trim().isEmpty()) {
                    String fixedName = resolveFileName(url.trim(), null, null, fileName);
                    sendDownloadUpdateToWeb(id, fixedName, url.trim(), 0, 0, 0, "downloading");
                }
            });
        }

        @JavascriptInterface
        public void cancelDownloadFromWeb(String idStr) {
            if (idStr == null || idStr.trim().isEmpty()) {
                return;
            }
            runOnUiThread(() -> cancelSystemDownload(idStr.trim()));
        }

        @JavascriptInterface
        public String getAppVersion() {
            return getAppVersionLabel();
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
        if (customVideoView != null || isManualWebFullscreen) {
            exitAnyFullscreen();
        } else if (webView != null && webView.canGoBack()) {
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
