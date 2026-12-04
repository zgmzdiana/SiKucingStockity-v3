package com.sikucing.stockity;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewFeature;
import java.util.Collections;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private WebView brokerWebView;
    private WebView uiWebView;
    private FrameLayout overlayContainer;
    private Button btnNavBack;
    private Button btnNavFwd;
    private Button btnSheetToggle;
    private SharedPreferences prefs;
    private String currentSheetMode = "half"; // "mini" | "half" | "full"

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }

        prefs = getSharedPreferences("SiKucingStockityV3Prefs", MODE_PRIVATE);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B0F19"));

        // Layer 1 (Always Visible, Never Hidden/Paused): Stockity WebView + Compact Top/Bottom Nav
        LinearLayout brokerLayout = new LinearLayout(this);
        brokerLayout.setOrientation(LinearLayout.VERTICAL);

        LinearLayout navBar = buildBrowserNavBar();
        brokerLayout.addView(navBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));

        brokerWebView = new WebView(this);
        brokerLayout.addView(brokerWebView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.0f));

        root.addView(brokerLayout, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Layer 2 (Bottom-Anchored Translucent Overlay Sheet): SiKucing Bot HUD
        overlayContainer = new FrameLayout(this);
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(Color.parseColor("#F50B0F19"));
        sheetBg.setCornerRadii(new float[]{dp(18), dp(18), dp(18), dp(18), 0, 0, 0, 0});
        sheetBg.setStroke(dp(1), Color.parseColor("#263554"));
        overlayContainer.setBackground(sheetBg);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            overlayContainer.setElevation(dp(16));
        }

        uiWebView = new WebView(this);
        uiWebView.setBackgroundColor(Color.TRANSPARENT);
        overlayContainer.addView(uiWebView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        FrameLayout.LayoutParams overlayLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(360), Gravity.BOTTOM);
        root.addView(overlayContainer, overlayLp);

        setContentView(root);

        setupBrokerWebView();
        setupUiWebView();
        setupBackNavigation();

        root.post(() -> applySheetMode("half"));
    }

    private int dp(int val) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, val, getResources().getDisplayMetrics());
    }

    private Button makeNavBtn(String label, int bgColor, int txtColor, float weight) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(txtColor);
        b.setPadding(dp(4), 0, dp(4), 0);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
        gd.setCornerRadius(dp(7));
        b.setBackground(gd);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(30), weight);
        lp.setMargins(dp(2), dp(6), dp(2), dp(6));
        b.setLayoutParams(lp);
        return b;
    }

    private LinearLayout buildBrowserNavBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.parseColor("#111827"));
        bar.setPadding(dp(4), 0, dp(4), 0);

        btnNavBack = makeNavBtn("◀", Color.parseColor("#1F2937"), Color.parseColor("#F1F5F9"), 0.7f);
        btnNavFwd = makeNavBtn("▶", Color.parseColor("#1F2937"), Color.parseColor("#94A3B8"), 0.7f);
        Button btnReload = makeNavBtn("↻ Reload", Color.parseColor("#1F2937"), Color.parseColor("#F1F5F9"), 1.0f);
        Button btnTrade = makeNavBtn("📈 Chart", Color.parseColor("#10B981"), Color.parseColor("#000000"), 1.0f);
        btnSheetToggle = makeNavBtn("🐱 HUD: Split", Color.parseColor("#38BDF8"), Color.parseColor("#000000"), 1.3f);

        btnNavBack.setOnClickListener(v -> {
            if (brokerWebView.canGoBack()) {
                brokerWebView.goBack();
                updateNavButtonsState();
            }
        });

        btnNavFwd.setOnClickListener(v -> {
            if (brokerWebView.canGoForward()) {
                brokerWebView.goForward();
                updateNavButtonsState();
            }
        });

        btnReload.setOnClickListener(v -> {
            brokerWebView.clearCache(true);
            brokerWebView.reload();
        });

        btnReload.setOnLongClickListener(v -> {
            WebStorage.getInstance().deleteAllData();
            brokerWebView.clearCache(true);
            brokerWebView.clearHistory();
            CookieManager.getInstance().removeAllCookies(null);
            CookieManager.getInstance().flush();
            brokerWebView.loadUrl("https://stockity.id/");
            Toast.makeText(MainActivity.this, "Sesi & Cache WebView direset!", Toast.LENGTH_SHORT).show();
            return true;
        });

        btnTrade.setOnClickListener(v -> {
            brokerWebView.evaluateJavascript(
                    "window.location.href = window.location.origin + '/trading';", null);
            applySheetMode("mini");
        });

        btnSheetToggle.setOnClickListener(v -> {
            if ("mini".equals(currentSheetMode)) {
                applySheetMode("half");
            } else if ("half".equals(currentSheetMode)) {
                applySheetMode("full");
            } else {
                applySheetMode("mini");
            }
        });

        bar.addView(btnNavBack);
        bar.addView(btnNavFwd);
        bar.addView(btnReload);
        bar.addView(btnTrade);
        bar.addView(btnSheetToggle);
        return bar;
    }

    private void applySheetMode(String mode) {
        currentSheetMode = mode;
        View rootView = getWindow().getDecorView().findViewById(android.R.id.content);
        int totalH = rootView != null ? rootView.getHeight() : getResources().getDisplayMetrics().heightPixels;
        if (totalH <= 0) totalH = getResources().getDisplayMetrics().heightPixels;

        int targetH;
        if ("mini".equals(mode)) {
            targetH = dp(112);
            if (btnSheetToggle != null) btnSheetToggle.setText("🐱 HUD: Mini");
        } else if ("full".equals(mode)) {
            // Keep top 12% exposed so Chromium NEVER throttles or freezes Stockity's canvas/WebSocket!
            targetH = (int) (totalH * 0.86f);
            if (btnSheetToggle != null) btnSheetToggle.setText("🐱 HUD: Full");
        } else {
            currentSheetMode = "half";
            targetH = (int) (totalH * 0.50f);
            if (btnSheetToggle != null) btnSheetToggle.setText("🐱 HUD: Split");
        }

        ViewGroup.LayoutParams lp = overlayContainer.getLayoutParams();
        if (lp != null) {
            lp.height = targetH;
            overlayContainer.setLayoutParams(lp);
        }
        overlayContainer.bringToFront();
        uiWebView.evaluateJavascript("if(window.onSheetModeChanged) window.onSheetModeChanged('" + currentSheetMode + "');", null);
        injectStockityHook();
    }

    private void updateNavButtonsState() {
        if (btnNavBack != null) {
            btnNavBack.setAlpha(brokerWebView != null && brokerWebView.canGoBack() ? 1.0f : 0.45f);
        }
        if (btnNavFwd != null) {
            btnNavFwd.setAlpha(brokerWebView != null && brokerWebView.canGoForward() ? 1.0f : 0.45f);
        }
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if ("full".equals(currentSheetMode)) {
                    applySheetMode("half");
                } else if ("half".equals(currentSheetMode)) {
                    applySheetMode("mini");
                } else if (brokerWebView.canGoBack()) {
                    brokerWebView.goBack();
                    updateNavButtonsState();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    setEnabled(true);
                }
            }
        });
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupBrokerWebView() {
        brokerWebView.clearCache(true);

        WebSettings ws = brokerWebView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setJavaScriptCanOpenWindowsAutomatically(true);
        ws.setSupportMultipleWindows(true);
        ws.setAllowFileAccess(true);
        ws.setAllowContentAccess(true);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        ws.setMediaPlaybackRequiresUserGesture(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }

        try {
            if (WebViewFeature.isFeatureSupported("REQUESTED_WITH_HEADER_ORIGIN_ALLOW_LIST")) {
                java.lang.reflect.Method m = WebSettingsCompat.class.getMethod(
                        "setRequestedWithHeaderOriginAllowList", WebSettings.class, java.util.Set.class);
                m.invoke(null, ws, Collections.<String>emptySet());
            }
        } catch (Throwable ignored) {}

        ws.setUserAgentString("Mozilla/5.0 (Linux; Android 13; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36");

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(brokerWebView, true);

        brokerWebView.addJavascriptInterface(new BrokerBridge(), "AndroidBroker");

        brokerWebView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView tempView = new WebView(MainActivity.this);
                tempView.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                        brokerWebView.loadUrl(req.getUrl().toString());
                        return true;
                    }
                });
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(tempView);
                resultMsg.sendToTarget();
                return true;
            }
        });

        brokerWebView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String u = request.getUrl().toString();
                return !(u.startsWith("http://") || u.startsWith("https://"));
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.proceed();
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                updateNavButtonsState();
                injectEarlyNetworkHook();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                CookieManager.getInstance().flush();
                updateNavButtonsState();
                injectStockityHook();
            }
        });

        brokerWebView.loadUrl("https://stockity.id/");
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupUiWebView() {
        WebSettings ws = uiWebView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        uiWebView.addJavascriptInterface(new UiBridge(), "AndroidUI");
        uiWebView.setWebChromeClient(new WebChromeClient());
        uiWebView.setWebViewClient(new WebViewClient());
        uiWebView.loadUrl("file:///android_asset/ui.html");
    }

    // Intercept Stockity WebSocket & Fetch API frames at page start without breaking native prototypes
    private void injectEarlyNetworkHook() {
        String netJs = "(() => {" +
                "  if (window.__skNetHookV3) return;" +
                "  window.__skNetHookV3 = true;" +
                "  window.__skWsState = {" +
                "    connected: false," +
                "    price: 0," +
                "    digits: 2," +
                "    priceTime: 0," +
                "    ric: ''," +
                "    demoBal: -1," +
                "    realBal: -1," +
                "    currency: ''" +
                "  };" +
                "  function inspectPayload(obj, depth) {" +
                "    if (!obj || depth > 6) return;" +
                "    if (Array.isArray(obj)) {" +
                "      for (let i = 0; i < obj.length; i++) inspectPayload(obj[i], depth + 1);" +
                "      return;" +
                "    }" +
                "    if (typeof obj === 'object') {" +
                "      const cand = obj.rate ?? obj.price ?? obj.quote ?? obj.bid ?? obj.ask ?? obj.close ?? obj.val;" +
                "      if (typeof cand === 'number' && cand > 0.00001 && cand < 10000000) {" +
                "        const s = String(cand);" +
                "        if (s.includes('.')) {" +
                "          window.__skWsState.price = cand;" +
                "          window.__skWsState.digits = Math.min(10, Math.max(1, s.split('.')[1].length));" +
                "          window.__skWsState.priceTime = Date.now();" +
                "          const sym = obj.ric || obj.symbol || obj.asset || obj.name;" +
                "          if (typeof sym === 'string' && sym.length >= 2 && sym.length <= 24) {" +
                "            window.__skWsState.ric = sym.toUpperCase();" +
                "          }" +
                "        }" +
                "      }" +
                "      if (typeof obj.demo_balance === 'number') window.__skWsState.demoBal = obj.demo_balance;" +
                "      if (typeof obj.real_balance === 'number') window.__skWsState.realBal = obj.real_balance;" +
                "      if (typeof obj.balance === 'number' && obj.balance >= 0 && obj.balance < 1e13) {" +
                "        if (obj.is_demo === true || obj.type === 'demo') window.__skWsState.demoBal = obj.balance;" +
                "        else if (obj.is_demo === false || obj.type === 'real') window.__skWsState.realBal = obj.balance;" +
                "      }" +
                "      if (typeof obj.currency === 'string' && /^[A-Z]{3}$/.test(obj.currency)) {" +
                "        window.__skWsState.currency = obj.currency;" +
                "      }" +
                "      for (const k in obj) {" +
                "        if (Object.prototype.hasOwnProperty.call(obj, k)) inspectPayload(obj[k], depth + 1);" +
                "      }" +
                "    }" +
                "  }" +
                "  const OrigWS = window.WebSocket;" +
                "  if (OrigWS && typeof Proxy !== 'undefined') {" +
                "    window.WebSocket = new Proxy(OrigWS, {" +
                "      construct(target, args, newTarget) {" +
                "        const ws = Reflect.construct(target, args, newTarget);" +
                "        ws.addEventListener('open', () => { window.__skWsState.connected = true; });" +
                "        ws.addEventListener('message', (ev) => {" +
                "          window.__skWsState.connected = true;" +
                "          try {" +
                "            if (typeof ev.data === 'string' && (ev.data.charCodeAt(0) === 123 || ev.data.charCodeAt(0) === 91)) {" +
                "              inspectPayload(JSON.parse(ev.data), 0);" +
                "            }" +
                "          } catch (e) {}" +
                "        });" +
                "        return ws;" +
                "      }" +
                "    });" +
                "  }" +
                "  if (window.fetch) {" +
                "    const origFetch = window.fetch;" +
                "    window.fetch = function(...args) {" +
                "      return origFetch.apply(this, args).then(resp => {" +
                "        try {" +
                "          const clone = resp.clone();" +
                "          clone.json().then(j => inspectPayload(j, 0)).catch(() => {});" +
                "        } catch (e) {}" +
                "        return resp;" +
                "      });" +
                "    };" +
                "  }" +
                "})();";
        brokerWebView.evaluateJavascript(netJs, null);
    }

    private void injectStockityHook() {
        injectEarlyNetworkHook();
        String js = "(() => {" +
                "  if (window.__skStockityV3Ready) return;" +
                "  window.__skStockityV3Ready = true;" +
                "  window.__skLastClick = 0;" +
                "  window.__skCanvasHooked = false;" +
                "  window.__skLastKnownBal = -1;" +
                "  window.__skLastKnownCurr = 'IDR';" +
                "  let lastSent = 0;" +
                "  function isLoginOrLanding() {" +
                "    const path = (location.pathname || '').toLowerCase();" +
                "    if (path.includes('/auth') || path.includes('/login') || path.includes('/signin') || path.includes('/register')) return true;" +
                "    const pwd = document.querySelector('input[type=\"password\"]');" +
                "    if (pwd && pwd.offsetParent !== null) return true;" +
                "    return false;" +
                "  }" +
                "  function isTradingArea() {" +
                "    if (isLoginOrLanding()) return false;" +
                "    const path = (location.pathname || '').toLowerCase();" +
                "    if (path.includes('/trading') || path.includes('/trade') || path.includes('/platform')) return true;" +
                "    return !!document.querySelector('canvas');" +
                "  }" +
                "  function parsePriceCandidate(raw) {" +
                "    let s = (raw || '').trim().replace(/\\s+/g, '');" +
                "    if (!s || s.includes('%') || s.includes(':')) return null;" +
                "    if (/^\\d{1,3}(?:,\\d{3})+\\.\\d{1,10}$/.test(s)) {" +
                "      s = s.replace(/,/g, '');" +
                "    } else if (/^\\d{1,3}(?:\\.\\d{3})+,\\d{1,10}$/.test(s)) {" +
                "      s = s.replace(/\\./g, '').replace(',', '.');" +
                "    } else {" +
                "      s = s.replace(',', '.');" +
                "    }" +
                "    if (/^\\d+\\.\\d{1,10}$/.test(s)) return s;" +
                "    return null;" +
                "  }" +
                "  function ensureCanvasHook() {" +
                "    if (window.__skCanvasHooked || !isTradingArea()) return;" +
                "    window.__skCanvasHooked = true;" +
                "    const origFill = CanvasRenderingContext2D.prototype.fillText;" +
                "    CanvasRenderingContext2D.prototype.fillText = function(text, x, y, ...args) {" +
                "      if (isTradingArea() && this.canvas && x > this.canvas.width * 0.62) {" +
                "        const clean = parsePriceCandidate(String(text));" +
                "        if (clean) { emitPriceTick(clean); }" +
                "      }" +
                "      return origFill.call(this, text, x, y, ...args);" +
                "    };" +
                "  }" +
                "  function parseSmartNum(raw) {" +
                "    let s = (raw || '').replace(/[^\\d.,]/g, '');" +
                "    if (!s) return -1;" +
                "    const hasComma = s.includes(',');" +
                "    const hasDot = s.includes('.');" +
                "    if (hasComma && hasDot) {" +
                "      if (s.lastIndexOf(',') > s.lastIndexOf('.')) {" +
                "        s = s.replace(/\\./g, '').replace(',', '.');" +
                "      } else {" +
                "        s = s.replace(/,/g, '');" +
                "      }" +
                "    } else if (hasComma) {" +
                "      if (/,\\d{1,2}$/.test(s) && (s.match(/,/g) || []).length === 1) {" +
                "        s = s.replace(',', '.');" +
                "      } else {" +
                "        s = s.replace(/,/g, '');" +
                "      }" +
                "    } else if (hasDot) {" +
                "      if ((s.match(/\\./g) || []).length > 1 || /\\.\\d{3}$/.test(s)) {" +
                "        s = s.replace(/\\./g, '');" +
                "      }" +
                "    }" +
                "    const v = parseFloat(s);" +
                "    return isNaN(v) ? -1 : v;" +
                "  }" +
                "  function extractCurrencyAndAmount(txt) {" +
                "    if (!txt || txt.length > 65 || txt.includes('%') || txt.includes(':') || txt.includes('...')) return null;" +
                "    const clean = txt.replace(/\\s+/g, ' ').trim();" +
                "    if (/\\b(?:FTT|OTC|IDX|VIP|EXP|Pendapatan|Profit|Stockens)\\b/i.test(clean)) return null;" +
                "    const rules = [" +
                "      { code: 'IDR', pre: /^(?:Rp\\.?|IDR)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*(?:Rp\\.?|IDR)$/i }," +
                "      { code: 'BRL', pre: /^(?:R\\$|BRL)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*BRL$/i }," +
                "      { code: 'MYR', pre: /^(?:RM|MYR)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*MYR$/i }," +
                "      { code: 'INR', pre: /^(?:₹|Rs\\.?|INR)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*INR$/i }," +
                "      { code: 'VND', pre: /^(?:₫|VND)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*(?:₫|VND)$/i }," +
                "      { code: 'THB', pre: /^(?:฿|THB)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*(?:฿|THB)$/i }," +
                "      { code: 'PHP', pre: /^(?:₱|PHP)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*(?:₱|PHP)$/i }," +
                "      { code: 'NGN', pre: /^(?:₦|NGN)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*(?:₦|NGN)$/i }," +
                "      { code: 'TRY', pre: /^(?:₺|TRY)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*(?:₺|TRY)$/i }," +
                "      { code: 'EUR', pre: /^(?:€|EUR)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*(?:€|EUR)$/i }," +
                "      { code: 'GBP', pre: /^(?:£|GBP)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*(?:£|GBP)$/i }," +
                "      { code: 'JPY', pre: /^(?:¥|JPY)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*(?:¥|JPY)$/i }," +
                "      { code: 'SGD', pre: /^(?:S\\$|SGD)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*SGD$/i }," +
                "      { code: 'AUD', pre: /^(?:A\\$|AUD)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*AUD$/i }," +
                "      { code: 'MXN', pre: /^(?:Mex\\$|MXN)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*MXN$/i }," +
                "      { code: 'USD', pre: /^(?:US\\$|\\$|USD)\\s*([\\d.,]+)$/i, post: /^([\\d.,]+)\\s*(?:\\$|USD)$/i }" +
                "    ];" +
                "    for (const r of rules) {" +
                "      let m = clean.match(r.pre) || clean.match(r.post);" +
                "      if (m) {" +
                "        const v = parseSmartNum(m[1]);" +
                "        if (v >= 0) return { currency: r.code, balance: v };" +
                "      }" +
                "    }" +
                "    return null;" +
                "  }" +
                "  function readAccountId() {" +
                "    try {" +
                "      const idEl = document.querySelector('[data-qa*=\"user-id\"], [data-qa*=\"account-id\"], [class*=\"user-id\"]');" +
                "      if (idEl) { const m0 = (idEl.innerText || '').match(/(\\d{6,12})/); if (m0) return m0[1]; }" +
                "      for (let i = 0; i < localStorage.length; i++) {" +
                "        const val = localStorage.getItem(localStorage.key(i)) || '';" +
                "        const m1 = val.match(/\"(?:user_id|uid|wallet_id|id)\"\\s*:\\s*\"?(\\d{6,12})\"?/i);" +
                "        if (m1) return m1[1];" +
                "      }" +
                "      for (let i = 0; i < sessionStorage.length; i++) {" +
                "        const val = sessionStorage.getItem(sessionStorage.key(i)) || '';" +
                "        const mS = val.match(/\"(?:user_id|uid|wallet_id|id)\"\\s*:\\s*\"?(\\d{6,12})\"?/i);" +
                "        if (mS) return mS[1];" +
                "      }" +
                "    } catch (e) {}" +
                "    return '';" +
                "  }" +
                "  function readAccountAndBalance() {" +
                "    let accType = 'UNKNOWN';" +
                "    let currency = window.__skLastKnownCurr || 'IDR';" +
                "    let balance = -1;" +
                "    const topEls = document.querySelectorAll('header div, header span, header button, [data-qa*=\"account\"], [data-qa*=\"balance\"]');" +
                "    for (const el of topEls) {" +
                "      const r = el.getBoundingClientRect();" +
                "      if (r.width === 0 || r.top > 110) continue;" +
                "      const txt = (el.textContent || '').trim();" +
                "      const low = txt.toLowerCase();" +
                "      if (low.length < 40) {" +
                "        if (/\\bdemo\\b/.test(low)) accType = 'DEMO';" +
                "        else if (/\\b(?:riil|real)\\b/.test(low)) accType = 'REAL';" +
                "      }" +
                "      if (balance < 0) {" +
                "        const p = extractCurrencyAndAmount(txt);" +
                "        if (p) { balance = p.balance; currency = p.currency; }" +
                "      }" +
                "    }" +
                "    const radios = document.querySelectorAll('input[type=\"radio\"]:checked, [aria-checked=\"true\"]');" +
                "    for (const rd of radios) {" +
                "      const row = rd.closest('div, label, li');" +
                "      if (row) {" +
                "        const rTxt = (row.textContent || '').toLowerCase();" +
                "        if (/\\bdemo\\b/.test(rTxt)) accType = 'DEMO';" +
                "        else if (/\\b(?:riil|real)\\b/.test(rTxt)) accType = 'REAL';" +
                "        const leaves = row.querySelectorAll('div, span, b, strong, p');" +
                "        for (const lf of leaves) {" +
                "          if (lf.children.length > 0) continue;" +
                "          const p = extractCurrencyAndAmount(lf.textContent || '');" +
                "          if (p) { balance = p.balance; currency = p.currency; break; }" +
                "        }" +
                "      }" +
                "    }" +
                "    const st = window.__skWsState;" +
                "    if (st) {" +
                "      if (st.currency) currency = st.currency;" +
                "      if (accType === 'DEMO' && st.demoBal >= 0) balance = st.demoBal;" +
                "      else if (accType === 'REAL' && st.realBal >= 0) balance = st.realBal;" +
                "      else if (balance < 0 && st.demoBal >= 0) { balance = st.demoBal; if (accType === 'UNKNOWN') accType = 'DEMO'; }" +
                "    }" +
                "    if (balance >= 0) {" +
                "      window.__skLastKnownBal = balance;" +
                "      window.__skLastKnownCurr = currency;" +
                "    } else if (window.__skLastKnownBal >= 0) {" +
                "      balance = window.__skLastKnownBal;" +
                "    }" +
                "    return { accType, balance, currency };" +
                "  }" +
                "  function findStakeInput() {" +
                "    const direct = document.querySelector('[data-qa*=\"amount\"] input, input[name=\"amount\"]');" +
                "    if (direct && direct.getBoundingClientRect().width > 0) return direct;" +
                "    const winH = window.innerHeight || 800;" +
                "    const inputs = document.querySelectorAll('input');" +
                "    for (const inp of inputs) {" +
                "      const r = inp.getBoundingClientRect();" +
                "      const tp = (inp.type || 'text').toLowerCase();" +
                "      if (r.width === 0 || r.top < winH * 0.45) continue;" +
                "      if (tp === 'hidden' || tp === 'checkbox' || tp === 'radio' || tp === 'password' || tp === 'email') continue;" +
                "      const cur = (inp.value || '').trim();" +
                "      if (cur.includes(':')) continue;" +
                "      if (/[\\d]/.test(cur)) return inp;" +
                "    }" +
                "    return null;" +
                "  }" +
                "  function findTradeButtons() {" +
                "    const winH = window.innerHeight || 800;" +
                "    const winW = window.innerWidth || 360;" +
                "    let upBtn = document.querySelector('[data-qa=\"deal-button-up\"], [data-qa=\"trade-button-up\"], [class*=\"button-up\"], [class*=\"btn-call\"]');" +
                "    let downBtn = document.querySelector('[data-qa=\"deal-button-down\"], [data-qa=\"trade-button-down\"], [class*=\"button-down\"], [class*=\"btn-put\"]');" +
                "    if (upBtn && upBtn.getBoundingClientRect().width < 30) upBtn = null;" +
                "    if (downBtn && downBtn.getBoundingClientRect().width < 30) downBtn = null;" +
                "    if (!upBtn || !downBtn) {" +
                "      const cands = Array.from(document.querySelectorAll('button, [role=\"button\"], a'));" +
                "      const bottomBtns = [];" +
                "      for (const el of cands) {" +
                "        const r = el.getBoundingClientRect();" +
                "        if (r.width < 65 || r.height < 32 || r.top < winH * 0.55) continue;" +
                "        const bg = window.getComputedStyle(el).backgroundColor || '';" +
                "        const m = bg.match(/rgba?\\((\\d+),\\s*(\\d+),\\s*(\\d+)\\)/);" +
                "        if (m) {" +
                "          const R = +m[1], G = +m[2], B = +m[3];" +
                "          if (!upBtn && G > R + 30 && G > B + 15) upBtn = el;" +
                "          else if (!downBtn && R > G + 30 && R > B + 15) downBtn = el;" +
                "        }" +
                "        bottomBtns.push({ el, r });" +
                "      }" +
                "      if ((!upBtn || !downBtn) && bottomBtns.length >= 2) {" +
                "        bottomBtns.sort((a, b) => a.r.left - b.r.left);" +
                "        if (!upBtn) upBtn = bottomBtns[0].el;" +
                "        if (!downBtn) downBtn = bottomBtns[bottomBtns.length - 1].el;" +
                "      }" +
                "    }" +
                "    return { upBtn, downBtn };" +
                "  }" +
                "  function readOrderPanel() {" +
                "    let expirySec = 60, expiryLabel = '1m', stakeAmt = 0;" +
                "    const winH = window.innerHeight || 800;" +
                "    const minTop = winH * 0.50;" +
                "    const inp = findStakeInput();" +
                "    if (inp && inp.value) {" +
                "      const sv = parseSmartNum(inp.value);" +
                "      if (sv >= 1 && sv <= 100000000) stakeAmt = sv;" +
                "    }" +
                "    let serverSecOfMin = new Date().getSeconds();" +
                "    let serverMinTotal = new Date().getHours() * 60 + new Date().getMinutes();" +
                "    const leaves = document.querySelectorAll('div, span, b, p, input');" +
                "    for (const el of leaves) {" +
                "      if (el.children && el.children.length > 0 && el.tagName !== 'INPUT') continue;" +
                "      const r = el.getBoundingClientRect();" +
                "      if (r.width === 0 || r.top < minTop) continue;" +
                "      const t = ((el.tagName === 'INPUT' ? el.value : el.textContent) || '').trim();" +
                "      const srvM = t.match(/^(\\d{2}):(\\d{2}):(\\d{2})\\s*GMT/i);" +
                "      if (srvM) {" +
                "        serverMinTotal = parseInt(srvM[1], 10) * 60 + parseInt(srvM[2], 10);" +
                "        serverSecOfMin = parseInt(srvM[3], 10);" +
                "      }" +
                "    }" +
                "    for (const el of leaves) {" +
                "      if (el.children && el.children.length > 0 && el.tagName !== 'INPUT') continue;" +
                "      const r = el.getBoundingClientRect();" +
                "      if (r.width === 0 || r.top < minTop) continue;" +
                "      const t = ((el.tagName === 'INPUT' ? el.value : el.textContent) || '').trim();" +
                "      if (/^\\d{2}:\\d{2}$/.test(t)) {" +
                "        const p = t.split(':');" +
                "        const tgtMin = parseInt(p[0], 10) * 60 + parseInt(p[1], 10);" +
                "        let diffMin = tgtMin - serverMinTotal;" +
                "        if (diffMin < -720) diffMin += 1440;" +
                "        if (diffMin >= 1 && diffMin <= 15) {" +
                "          expiryLabel = t;" +
                "          expirySec = Math.max(15, diffMin * 60 - serverSecOfMin);" +
                "          break;" +
                "        }" +
                "      } else if (/^(\\d{1,2})\\s*(?:m|menit|min)$/i.test(t)) {" +
                "        const m = parseInt(t, 10);" +
                "        if (m >= 1 && m <= 15) { expiryLabel = m + 'm'; expirySec = m * 60; break; }" +
                "      }" +
                "    }" +
                "    return { expirySec, expiryLabel, stakeAmt };" +
                "  }" +
                "  function readPairAndPayout() {" +
                "    let pair = (window.__skWsState && window.__skWsState.ric) ? window.__skWsState.ric : 'CRYPTO IDX';" +
                "    let payout = 82;" +
                "    const topNodes = document.querySelectorAll('header button, header div, header span, [data-qa*=\"asset\"]');" +
                "    for (const el of topNodes) {" +
                "      const r = el.getBoundingClientRect();" +
                "      if (r.width === 0 || r.top > 120) continue;" +
                "      const raw = (el.innerText || '').trim();" +
                "      const m = raw.match(/^([A-Za-z0-9\\/\\-\\s]{3,24})\\s+([6789]\\d)%$/);" +
                "      if (m) {" +
                "        pair = m[1].trim().toUpperCase();" +
                "        payout = parseInt(m[2], 10);" +
                "        break;" +
                "      }" +
                "    }" +
                "    return { pair, payout };" +
                "  }" +
                "  function emitPriceTick(strPrice, forcedDigits) {" +
                "    const now = Date.now();" +
                "    if (now - lastSent < 100) return;" +
                "    const val = parseFloat(strPrice);" +
                "    if (isNaN(val) || val <= 0) return;" +
                "    lastSent = now;" +
                "    const digits = forcedDigits || (strPrice.includes('.') ? strPrice.split('.')[1].length : 2);" +
                "    const acc = readAccountAndBalance();" +
                "    const meta = readPairAndPayout();" +
                "    const uid = readAccountId();" +
                "    const ord = readOrderPanel();" +
                "    const btns = findTradeButtons();" +
                "    const domReady = (btns.upBtn && btns.downBtn) ? 1 : 0;" +
                "    AndroidBroker.onTick(val, digits, acc.balance, meta.pair, meta.payout, acc.currency, uid, ord.expirySec, ord.expiryLabel, ord.stakeAmt, acc.accType, domReady);" +
                "  }" +
                "  setInterval(() => {" +
                "    if (!isTradingArea()) return;" +
                "    ensureCanvasHook();" +
                "    const now = Date.now();" +
                "    const st = window.__skWsState;" +
                "    if (st && st.price > 0 && (now - st.priceTime) < 4000) {" +
                "      emitPriceTick(st.price.toFixed(st.digits), st.digits);" +
                "      return;" +
                "    }" +
                "    const w = window.innerWidth;" +
                "    const els = document.querySelectorAll('div, span, b, p');" +
                "    for (const el of els) {" +
                "      if (el.children && el.children.length > 0) continue;" +
                "      const r = el.getBoundingClientRect();" +
                "      if (r.width === 0 || r.left < w * 0.50 || r.top < 70 || r.top > window.innerHeight * 0.65) continue;" +
                "      const clean = parsePriceCandidate(el.textContent || '');" +
                "      if (clean) { emitPriceTick(clean); break; }" +
                "    }" +
                "  }, 150);" +
                "  function fireRealisticClick(el) {" +
                "    const r = el.getBoundingClientRect();" +
                "    const cx = r.left + r.width / 2;" +
                "    const cy = r.top + r.height / 2;" +
                "    const opts = { bubbles: true, cancelable: true, view: window, clientX: cx, clientY: cy, button: 0 };" +
                "    try { el.dispatchEvent(new PointerEvent('pointerdown', opts)); } catch (e) {}" +
                "    try { el.dispatchEvent(new MouseEvent('mousedown', opts)); } catch (e) {}" +
                "    try { el.dispatchEvent(new PointerEvent('pointerup', opts)); } catch (e) {}" +
                "    try { el.dispatchEvent(new MouseEvent('mouseup', opts)); } catch (e) {}" +
                "    el.click();" +
                "  }" +
                "  window.__skSetStake = function(amount) {" +
                "    try {" +
                "      if (!amount || amount <= 0) return 'INVALID_STAKE';" +
                "      const strVal = (amount >= 100) ? String(Math.round(amount)) : String(Number(amount.toFixed(2)));" +
                "      const inp = findStakeInput();" +
                "      if (!inp) return 'STAKE_INPUT_NOT_FOUND';" +
                "      const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;" +
                "      inp.focus();" +
                "      setter.call(inp, strVal);" +
                "      inp.dispatchEvent(new Event('input', { bubbles: true }));" +
                "      inp.dispatchEvent(new Event('change', { bubbles: true }));" +
                "      inp.blur();" +
                "      return 'STAKE_OK_' + strVal;" +
                "    } catch (e) { return 'ERR_STAKE'; }" +
                "  };" +
                "  window.__skExecuteTrade = function(dir) {" +
                "    const now = Date.now();" +
                "    if (now - window.__skLastClick < 1500) return 'LOCKED_COOLDOWN';" +
                "    const btns = findTradeButtons();" +
                "    const target = dir === 'BUY' ? btns.upBtn : btns.downBtn;" +
                "    if (!target) return 'BTN_NOT_FOUND';" +
                "    window.__skLastClick = now;" +
                "    fireRealisticClick(target);" +
                "    return 'OK_' + dir;" +
                "  };" +
                "  window.__skDiagnose = function() {" +
                "    const btns = findTradeButtons();" +
                "    const inp = findStakeInput();" +
                "    const ord = readOrderPanel();" +
                "    const acc = readAccountAndBalance();" +
                "    const wsOk = !!(window.__skWsState && window.__skWsState.connected);" +
                "    return JSON.stringify({" +
                "      ws: wsOk," +
                "      upBtn: !!btns.upBtn," +
                "      downBtn: !!btns.downBtn," +
                "      stakeInp: !!inp," +
                "      stakeVal: ord.stakeAmt," +
                "      expLabel: ord.expiryLabel," +
                "      expSec: ord.expirySec," +
                "      accType: acc.accType," +
                "      bal: acc.balance," +
                "      curr: acc.currency" +
                "    });" +
                "  };" +
                "})();";
        brokerWebView.evaluateJavascript(js, null);
    }

    public class BrokerBridge {
        @JavascriptInterface
        public void onTick(double price, int digits, double balance, String pair, int payout,
                           String currency, String uid, int expirySec, String expiryLabel,
                           double stakeAmt, String accountType, int domReady) {
            runOnUiThread(() -> {
                String call = String.format(Locale.US,
                        "if(window.onBrokerTick) window.onBrokerTick(%f, %d, %f, '%s', %d, '%s', '%s', %d, '%s', %f, '%s', %d);",
                        price, digits, balance,
                        pair.replace("'", ""), payout, currency.replace("'", ""),
                        uid.replace("'", ""), expirySec, expiryLabel.replace("'", ""),
                        stakeAmt, accountType.replace("'", ""), domReady);
                uiWebView.evaluateJavascript(call, null);
            });
        }
    }

    public class UiBridge {
        @JavascriptInterface
        public void setSheetMode(String mode) {
            runOnUiThread(() -> applySheetMode(mode));
        }

        @JavascriptInterface
        public void openCustomUrl(String url) {
            runOnUiThread(() -> {
                brokerWebView.loadUrl(url);
                applySheetMode("mini");
            });
        }

        @JavascriptInterface
        public void setBrokerStake(double amount) {
            runOnUiThread(() -> {
                String call = String.format(Locale.US, "if(window.__skSetStake) window.__skSetStake(%f);", amount);
                brokerWebView.evaluateJavascript(call, null);
            });
        }

        @JavascriptInterface
        public void executeOrder(String dir) {
            runOnUiThread(() -> {
                brokerWebView.evaluateJavascript("window.__skExecuteTrade('" + dir + "');", res -> {
                    uiWebView.evaluateJavascript("if(window.onOrderAck) window.onOrderAck(" + res + ");", null);
                });
            });
        }

        @JavascriptInterface
        public void runDiagnostics() {
            runOnUiThread(() -> {
                injectStockityHook();
                brokerWebView.evaluateJavascript("window.__skDiagnose ? window.__skDiagnose() : '{}';", res -> {
                    uiWebView.evaluateJavascript("if(window.onDiagResult) window.onDiagResult(" + res + ");", null);
                });
            });
        }

        @JavascriptInterface
        public void setServiceState(boolean active, String statusText) {
            Intent svc = new Intent(MainActivity.this, BotForegroundService.class);
            if (active) {
                svc.putExtra("status", statusText);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(svc);
                } else {
                    startService(svc);
                }
            } else {
                stopService(svc);
            }
        }

        @JavascriptInterface
        public void saveConfig(String jsonStr) {
            prefs.edit().putString("config", jsonStr).apply();
        }

        @JavascriptInterface
        public String loadConfig() {
            return prefs.getString("config", "{}");
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }
}
