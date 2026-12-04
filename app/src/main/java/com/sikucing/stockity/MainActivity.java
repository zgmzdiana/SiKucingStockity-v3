package com.sikucing.stockity;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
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
import android.util.Base64;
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
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Locale;
import org.json.JSONObject;

public class MainActivity extends AppCompatActivity {
    private WebView brokerWebView;
    private WebView uiWebView;
    private FrameLayout overlayContainer;
    private Button btnNavBack;
    private Button btnNavFwd;
    private Button btnSheetToggle;
    private SharedPreferences prefs;
    private String currentSheetMode = "half";

    private static final String DEFAULT_WHITELIST_FALLBACK =
            "{\"ib_link\":\"https://stockity-invitefriend.com/auth?invite_code401e0dd8303e9c80f2b5623e959ba060#SignUp\"," +
            "\"contact\":\"@SiKucingAdmST\"," +
            "\"demo_max_trades\":18," +
            "\"members\":[" +
            "{\"id\":\"184282919\",\"email\":\"aldieyana42@gmail.com\",\"name\":\"Aldiyana (Admin)\",\"role\":\"admin\",\"exp\":\"2099-12-31\"}," +
            "{\"id\":\"87654321\",\"email\":\"member1@gmail.com\",\"name\":\"Member Stockity 1\",\"role\":\"member\",\"exp\":\"2026-12-31\"}" +
            "]}";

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

    @SuppressLint({"SetJavaScriptEnabled", "AllowUniversalAccessFromFileURLs"})
    private void setupUiWebView() {
        WebSettings ws = uiWebView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(true);
        try {
            ws.setAllowFileAccessFromFileURLs(true);
            ws.setAllowUniversalAccessFromFileURLs(true);
        } catch (Throwable ignored) {}
        uiWebView.addJavascriptInterface(new UiBridge(), "AndroidUI");
        uiWebView.setWebChromeClient(new WebChromeClient());
        uiWebView.setWebViewClient(new WebViewClient());
        uiWebView.loadUrl("file:///android_asset/ui.html");
    }

    private String httpGetPlain(String urlStr, String acceptHeader) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(7000);
        conn.setReadTimeout(7000);
        conn.setUseCaches(false);
        conn.setRequestProperty("User-Agent", "SiKucingStockity-Android/3.1.1");
        conn.setRequestProperty("Cache-Control", "no-cache");
        if (acceptHeader != null) {
            conn.setRequestProperty("Accept", acceptHeader);
        }
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            conn.disconnect();
            throw new Exception("HTTP " + code);
        }
        BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) {
            sb.append(line).append('\n');
        }
        br.close();
        conn.disconnect();
        return sb.toString();
    }

    private String resolveWhitelistFromMirrors() {
        long ts = System.currentTimeMillis();
        String[] rawMirrors = new String[]{
                "https://raw.githubusercontent.com/zgmzdiana/SiKucingStockity-APK/main/whitelist.json?t=" + ts,
                "https://cdn.jsdelivr.net/gh/zgmzdiana/SiKucingStockity-APK@main/whitelist.json?t=" + ts
        };
        for (String url : rawMirrors) {
            try {
                String body = httpGetPlain(url, "application/json, text/plain, */*");
                JSONObject obj = new JSONObject(body);
                if (obj.has("members")) {
                    prefs.edit().putString("cached_whitelist_json", body).apply();
                    return body;
                }
            } catch (Exception ignored) {}
        }

        // Mirror 3: GitHub REST Contents API (works even when raw.githubusercontent.com is DNS-blocked)
        try {
            String apiResp = httpGetPlain(
                    "https://api.github.com/repos/zgmzdiana/SiKucingStockity-APK/contents/whitelist.json",
                    "application/vnd.github+json"
            );
            JSONObject meta = new JSONObject(apiResp);
            String b64 = meta.optString("content", "").replaceAll("\\s+", "");
            if (!b64.isEmpty()) {
                byte[] decoded = Base64.decode(b64, Base64.DEFAULT);
                String decodedJson = new String(decoded, StandardCharsets.UTF_8);
                JSONObject obj = new JSONObject(decodedJson);
                if (obj.has("members")) {
                    prefs.edit().putString("cached_whitelist_json", decodedJson).apply();
                    return decodedJson;
                }
            }
        } catch (Exception ignored) {}

        // Mirror 4: Local cached whitelist or built-in fallback if ISP blocks all GitHub hosts
        String cached = prefs.getString("cached_whitelist_json", "");
        if (cached != null && cached.contains("\"members\"")) {
            return cached;
        }
        return DEFAULT_WHITELIST_FALLBACK;
    }

    private void injectEarlyNetworkHook() {
        String netJs = "(() => {" +
                "  if (window.__skNetHookV31) return;" +
                "  window.__skNetHookV31 = true;" +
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
                "  function normNetBalance(rawVal, curr) {" +
                "    if (typeof rawVal !== 'number' || rawVal < 0) return -1;" +
                "    const c = (curr || window.__skWsState.currency || 'IDR').toUpperCase();" +
                "    if ((c === 'IDR' || c === 'VND' || c === 'JPY' || c === 'KRW') && Number.isInteger(rawVal) && rawVal >= 100000) {" +
                "      return rawVal / 100;" +
                "    }" +
                "    return rawVal;" +
                "  }" +
                "  function inspectPayload(obj, depth) {" +
                "    if (!obj || depth > 7) return;" +
                "    if (Array.isArray(obj)) {" +
                "      if (obj.length >= 2 && typeof obj[0] === 'string' && typeof obj[1] === 'number' && obj[1] > 0.00001 && obj[1] < 10000000) {" +
                "        const sArr = String(obj[1]);" +
                "        if (sArr.includes('.')) {" +
                "          window.__skWsState.price = obj[1];" +
                "          window.__skWsState.digits = Math.min(10, Math.max(1, sArr.split('.')[1].length));" +
                "          window.__skWsState.priceTime = Date.now();" +
                "          if (obj[0].length >= 2 && obj[0].length <= 24) window.__skWsState.ric = obj[0].toUpperCase();" +
                "        }" +
                "      }" +
                "      for (let i = 0; i < obj.length; i++) inspectPayload(obj[i], depth + 1);" +
                "      return;" +
                "    }" +
                "    if (typeof obj === 'object') {" +
                "      if (typeof obj.currency === 'string' && /^[A-Z]{3}$/.test(obj.currency)) {" +
                "        window.__skWsState.currency = obj.currency;" +
                "      }" +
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
                "      if (typeof obj.demo_balance === 'number') window.__skWsState.demoBal = normNetBalance(obj.demo_balance, obj.currency);" +
                "      if (typeof obj.real_balance === 'number') window.__skWsState.realBal = normNetBalance(obj.real_balance, obj.currency);" +
                "      if (typeof obj.balance === 'number' && obj.balance >= 0 && obj.balance < 1e14) {" +
                "        const nb = normNetBalance(obj.balance, obj.currency);" +
                "        if (obj.is_demo === true || obj.type === 'demo' || obj.account_type === 'demo') window.__skWsState.demoBal = nb;" +
                "        else if (obj.is_demo === false || obj.type === 'real' || obj.account_type === 'real') window.__skWsState.realBal = nb;" +
                "      }" +
                "      for (const k in obj) {" +
                "        if (Object.prototype.hasOwnProperty.call(obj, k)) inspectPayload(obj[k], depth + 1);" +
                "      }" +
                "    }" +
                "  }" +
                "  function tryParseText(raw) {" +
                "    if (typeof raw !== 'string' || raw.length < 2) return;" +
                "    const idxObj = raw.indexOf('{');" +
                "    const idxArr = raw.indexOf('[');" +
                "    let start = -1;" +
                "    if (idxObj >= 0 && idxArr >= 0) start = Math.min(idxObj, idxArr);" +
                "    else start = Math.max(idxObj, idxArr);" +
                "    if (start >= 0 && start <= 8) {" +
                "      try { inspectPayload(JSON.parse(raw.slice(start)), 0); } catch (e) {}" +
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
                "            if (typeof ev.data === 'string') {" +
                "              tryParseText(ev.data);" +
                "            } else if (ev.data instanceof ArrayBuffer && typeof TextDecoder !== 'undefined') {" +
                "              tryParseText(new TextDecoder('utf-8').decode(ev.data));" +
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
                "          clone.text().then(t => tryParseText(t)).catch(() => {});" +
                "        } catch (e) {}" +
                "        return resp;" +
                "      });" +
                "    };" +
                "  }" +
                "  if (window.XMLHttpRequest) {" +
                "    const origOpen = XMLHttpRequest.prototype.open;" +
                "    XMLHttpRequest.prototype.open = function(...args) {" +
                "      this.addEventListener('load', function() {" +
                "        try {" +
                "          if (!this.responseType || this.responseType === 'text') {" +
                "            tryParseText(this.responseText);" +
                "          }" +
                "        } catch (e) {}" +
                "      });" +
                "      return origOpen.apply(this, args);" +
                "    };" +
                "  }" +
                "})();";
        brokerWebView.evaluateJavascript(netJs, null);
    }

    private void injectStockityHook() {
        injectEarlyNetworkHook();
        String js = "(() => {" +
                "  if (window.__skStockityV31Ready) return;" +
                "  window.__skStockityV31Ready = true;" +
                "  window.__skLastClick = 0;" +
                "  window.__skCanvasHooked = false;" +
                "  window.__skCanvasBestPrice = '';" +
                "  window.__skCanvasBestDec = 0;" +
                "  window.__skCanvasFrameTs = 0;" +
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
                "      try {" +
                "        if (this.canvas && this.canvas.width > 220 && x > this.canvas.width * 0.68) {" +
                "          const clean = parsePriceCandidate(String(text));" +
                "          if (clean) {" +
                "            const dec = clean.includes('.') ? clean.split('.')[1].length : 0;" +
                "            const now = Date.now();" +
                "            if (now - window.__skCanvasFrameTs > 70) {" +
                "              window.__skCanvasFrameTs = now;" +
                "              window.__skCanvasBestDec = dec;" +
                "              window.__skCanvasBestPrice = clean;" +
                "            } else if (dec >= window.__skCanvasBestDec) {" +
                "              window.__skCanvasBestDec = dec;" +
                "              window.__skCanvasBestPrice = clean;" +
                "            }" +
                "          }" +
                "        }" +
                "      } catch (e) {}" +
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
                "    if (!txt || txt.length > 80 || txt.includes('%') || txt.includes(':')) return null;" +
                "    const clean = txt.replace(/[\\u00A0\\s]+/g, ' ').trim();" +
                "    if (/\\b(?:FTT|OTC|IDX|VIP|EXP|Pendapatan|Profit|Stockens)\\b/i.test(clean)) return null;" +
                "    const rules = [" +
                "      { code: 'IDR', re: /(?:Rp\\.?|IDR)\\s*([\\d.,]+)/i }," +
                "      { code: 'BRL', re: /(?:R\\$|BRL)\\s*([\\d.,]+)/i }," +
                "      { code: 'MYR', re: /(?:RM|MYR)\\s*([\\d.,]+)/i }," +
                "      { code: 'INR', re: /(?:₹|Rs\\.?|INR)\\s*([\\d.,]+)/i }," +
                "      { code: 'VND', re: /(?:₫|VND)\\s*([\\d.,]+)/i }," +
                "      { code: 'THB', re: /(?:฿|THB)\\s*([\\d.,]+)/i }," +
                "      { code: 'PHP', re: /(?:₱|PHP)\\s*([\\d.,]+)/i }," +
                "      { code: 'NGN', re: /(?:₦|NGN)\\s*([\\d.,]+)/i }," +
                "      { code: 'TRY', re: /(?:₺|TRY)\\s*([\\d.,]+)/i }," +
                "      { code: 'EUR', re: /(?:€|EUR)\\s*([\\d.,]+)/i }," +
                "      { code: 'GBP', re: /(?:£|GBP)\\s*([\\d.,]+)/i }," +
                "      { code: 'JPY', re: /(?:¥|JPY)\\s*([\\d.,]+)/i }," +
                "      { code: 'SGD', re: /(?:S\\$|SGD)\\s*([\\d.,]+)/i }," +
                "      { code: 'AUD', re: /(?:A\\$|AUD)\\s*([\\d.,]+)/i }," +
                "      { code: 'MXN', re: /(?:Mex\\$|MXN)\\s*([\\d.,]+)/i }," +
                "      { code: 'USD', re: /(?:US\\$|\\$|USD)\\s*([\\d.,]+)/i }" +
                "    ];" +
                "    for (const r of rules) {" +
                "      const m = clean.match(r.re);" +
                "      if (m && m[1]) {" +
                "        const rawDigits = m[1].replace(/[^\\d]/g, '');" +
                "        if (!rawDigits) continue;" +
                "        const v = parseSmartNum(m[1]);" +
                "        if (v >= 0) return { currency: r.code, balance: v };" +
                "      }" +
                "    }" +
                "    return null;" +
                "  }" +
                "  function readAccountId() {" +
                "    try {" +
                "      const idEl = document.querySelector('[data-qa*=\"user-id\"], [data-qa*=\"account-id\"], [class*=\"user-id\"]');" +
                "      if (idEl) { const m0 = (idEl.textContent || '').match(/(\\d{6,12})/); if (m0) return m0[1]; }" +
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
                "    const allTop = document.querySelectorAll('header *, [data-qa*=\"account\"] *, [data-qa*=\"balance\"] *, div, span, b, strong, p, button');" +
                "    for (const el of allTop) {" +
                "      const r = el.getBoundingClientRect();" +
                "      if (r.width === 0 || r.top < 0 || r.top > 125) continue;" +
                "      const txt = (el.textContent || '').trim();" +
                "      if (!txt || txt.length > 80) continue;" +
                "      const low = txt.toLowerCase();" +
                "      if (accType === 'UNKNOWN' && low.length < 45) {" +
                "        if (/\\bdemo\\b/.test(low)) accType = 'DEMO';" +
                "        else if (/\\b(?:riil|real)\\b/.test(low)) accType = 'REAL';" +
                "      }" +
                "      if (balance < 0 && el.children.length <= 1) {" +
                "        const p = extractCurrencyAndAmount(txt);" +
                "        if (p) { balance = p.balance; currency = p.currency; }" +
                "      }" +
                "    }" +
                "    const st = window.__skWsState;" +
                "    if (st) {" +
                "      if (st.currency) currency = st.currency;" +
                "      if (balance < 0) {" +
                "        if (accType === 'DEMO' && st.demoBal >= 0) balance = st.demoBal;" +
                "        else if (accType === 'REAL' && st.realBal >= 0) balance = st.realBal;" +
                "        else if (st.demoBal >= 0) { balance = st.demoBal; if (accType === 'UNKNOWN') accType = 'DEMO'; }" +
                "        else if (st.realBal >= 0) { balance = st.realBal; if (accType === 'UNKNOWN') accType = 'REAL'; }" +
                "      }" +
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
                "    const topNodes = document.querySelectorAll('header button, header div, header span, [data-qa*=\"asset\"], div, span');" +
                "    for (const el of topNodes) {" +
                "      const r = el.getBoundingClientRect();" +
                "      if (r.width === 0 || r.top > 150) continue;" +
                "      const raw = (el.textContent || '').replace(/\\s+/g, ' ').trim();" +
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
                "    if (st && st.price > 0 && (now - st.priceTime) < 3500) {" +
                "      emitPriceTick(st.price.toFixed(st.digits), st.digits);" +
                "      return;" +
                "    }" +
                "    if (window.__skCanvasBestPrice && (now - window.__skCanvasFrameTs) < 2500) {" +
                "      emitPriceTick(window.__skCanvasBestPrice, window.__skCanvasBestDec);" +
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
                "  }, 130);" +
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
        public void requestWhitelistAsync() {
            new Thread(() -> {
                final String jsonPayload = resolveWhitelistFromMirrors();
                final String b64 = Base64.encodeToString(jsonPayload.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
                runOnUiThread(() -> uiWebView.evaluateJavascript(
                        "if(window.onWhitelistLoadedB64) window.onWhitelistLoadedB64('" + b64 + "');", null));
            }).start();
        }

        @JavascriptInterface
        public void syncGithubWhitelist(String token, String contentJson, String commitMessage) {
            new Thread(() -> {
                boolean ok = false;
                String msg;
                try {
                    String apiUrl = "https://api.github.com/repos/zgmzdiana/SiKucingStockity-APK/contents/whitelist.json";
                    String metaStr = httpGetPlain(apiUrl, "application/vnd.github+json");
                    JSONObject meta = new JSONObject(metaStr);
                    String sha = meta.getString("sha");

                    JSONObject bodyObj = new JSONObject();
                    bodyObj.put("message", commitMessage);
                    bodyObj.put("content", Base64.encodeToString(contentJson.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP));
                    bodyObj.put("sha", sha);

                    HttpURLConnection putConn = (HttpURLConnection) new URL(apiUrl).openConnection();
                    putConn.setRequestMethod("PUT");
                    putConn.setConnectTimeout(10000);
                    putConn.setReadTimeout(10000);
                    putConn.setDoOutput(true);
                    putConn.setRequestProperty("Authorization", "Bearer " + token);
                    putConn.setRequestProperty("Accept", "application/vnd.github+json");
                    putConn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                    putConn.setRequestProperty("User-Agent", "SiKucingStockity-Android/3.1.1");

                    byte[] payloadBytes = bodyObj.toString().getBytes(StandardCharsets.UTF_8);
                    try (OutputStream os = putConn.getOutputStream()) {
                        os.write(payloadBytes);
                    }

                    int respCode = putConn.getResponseCode();
                    if (respCode >= 200 && respCode < 300) {
                        prefs.edit().putString("cached_whitelist_json", contentJson).apply();
                        ok = true;
                        msg = "Berhasil! Kuota Demo Member sudah live di GitHub untuk semua member.";
                    } else {
                        InputStream errStream = putConn.getErrorStream();
                        String errTxt = "";
                        if (errStream != null) {
                            BufferedReader br = new BufferedReader(new InputStreamReader(errStream, StandardCharsets.UTF_8));
                            String l;
                            while ((l = br.readLine()) != null) errTxt += l;
                            br.close();
                        }
                        msg = "Gagal commit HTTP " + respCode + (errTxt.isEmpty() ? "" : ": " + errTxt);
                    }
                    putConn.disconnect();
                } catch (Exception e) {
                    msg = e.getMessage() != null ? e.getMessage() : "Error koneksi GitHub";
                }

                final boolean finalOk = ok;
                final String finalMsgB64 = Base64.encodeToString(msg.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
                runOnUiThread(() -> uiWebView.evaluateJavascript(
                        "if(window.onAdminGithubSyncResult) window.onAdminGithubSyncResult(" + finalOk + ", '" + finalMsgB64 + "');", null));
            }).start();
        }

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
        public void copyText(String label, String text) {
            runOnUiThread(() -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText(label, text));
                    Toast.makeText(MainActivity.this, label + " disalin!", Toast.LENGTH_SHORT).show();
                }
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
