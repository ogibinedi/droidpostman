package com.icl.droidpostman.presentation;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import com.icl.droidpostman.data.HttpUrlConnectionGateway;
import com.icl.droidpostman.di.AppContainer;
import com.icl.droidpostman.domain.gateway.HttpGateway;
import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.ApiResponse;
import com.icl.droidpostman.domain.model.AuthType;
import com.icl.droidpostman.domain.model.BodyType;
import com.icl.droidpostman.domain.model.KeyValue;
import com.icl.droidpostman.domain.model.NetworkConfig;
import com.icl.droidpostman.domain.model.RequestCollection;
import com.icl.droidpostman.domain.usecase.CurlParser;
import com.icl.droidpostman.domain.usecase.JsonFormatter;
import com.icl.droidpostman.domain.usecase.OAuth2TokenHelper;
import com.icl.droidpostman.domain.usecase.RequestAssembler;
import com.icl.droidpostman.domain.usecase.VariableResolver;
import com.icl.droidpostman.presentation.ui.Dialogs;
import com.icl.droidpostman.presentation.ui.JsonHighlighter;
import com.icl.droidpostman.presentation.ui.KeyValueEditor;
import com.icl.droidpostman.presentation.ui.Tabs;
import com.icl.droidpostman.presentation.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;

final class RequestScreen implements Screen {
    private final Context ctx;
    private final AppContainer app;
    private final FilePickerHost picker;
    private final Runnable onEnvChanged;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ScrollView root;

    private final Spinner method, authType, bodyType;
    private final EditText url, authA, authB, body, timeoutInput, assertionsInput;
    private final CheckBox showAuthSecrets, followRedirects, persistCookies;
    private final KeyValueEditor params, headers, formEditor, multipartEditor;
    private final TextView bodyNoneHint;
    private final LinearLayout bodyTextBox;
    private final View[] panels;
    private final Button sendButton, prettyToggle, cookiesBtn, networkBtn;
    private final LinearLayout findBar;
    private final EditText findInput;
    private final TextView findCount;

    private final TextView statusBadge, meta, responseText;
    private final Tabs responseTabs;
    private final HorizontalScrollView codeScroll;
    private final FrameLayout previewHost;
    private WebView previewWebView;
    private ApiResponse lastResponse;
    private int respTab;
    private int activePanelIndex = -1;
    private boolean prettyMode = true;
    private boolean fullPreview;
    private String findQuery = "";

    private static final int MAX_TABS = 10;

    private static final class TabState {
        ApiRequest request = new ApiRequest();
        ApiResponse response;
        int respTab;
        boolean prettyMode = true;
    }

    private final List<TabState> tabs = new ArrayList<>();
    private int activeTabIndex;
    private final LinearLayout tabStrip;
    private boolean tabRenderQueued;

    private ApiRequest current = new ApiRequest();
    private HttpGateway.Cancellation activeCancel;
    private Future<?> activeTask;

    RequestScreen(Context ctx, AppContainer app, FilePickerHost picker, Runnable onEnvChanged) {
        this.ctx = ctx;
        this.app = app;
        this.picker = picker;
        this.onEnvChanged = onEnvChanged;
        root = new ScrollView(ctx);
        root.setFillViewport(true);
        root.setBackgroundColor(Ui.BG);
        root.setDescendantFocusability(ScrollView.FOCUS_BEFORE_DESCENDANTS);

        LinearLayout col = Ui.column(ctx);
        Ui.pad(col, 12);

        // Multi-tab request strip
        HorizontalScrollView tabScroll = new HorizontalScrollView(ctx);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabStrip = Ui.row(ctx);
        tabScroll.addView(tabStrip, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(tabScroll, Ui.fill());
        tabs.add(new TabState());

        // Request composer card
        LinearLayout composer = Ui.card(ctx);
        method = Ui.spinner(ctx, ApiRequest.METHODS);
        url = Ui.input(ctx, "https://api.example.com/users");
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        LinearLayout top = Ui.row(ctx);
        LinearLayout.LayoutParams mLp = Ui.wrap();
        mLp.rightMargin = Ui.dp(ctx, 8);
        top.addView(method, mLp);
        top.addView(url, Ui.weight(1));
        composer.addView(top, Ui.fill());

        LinearLayout actions = Ui.row(ctx);
        sendButton = Ui.button(ctx, "Send", true, v -> send());
        actions.addView(sendButton, Ui.weight(ctx, 2, 0, 0, 4, 0));
        actions.addView(Ui.button(ctx, "Save", false, v -> save()), Ui.weight(ctx, 1, 4, 0, 4, 0));
        actions.addView(Ui.button(ctx, "New", false, v -> {
            load(new ApiRequest());
            lastResponse = null;
            resetResponseView();
        }), Ui.weight(ctx, 1, 4, 0, 0, 0));
        composer.addView(actions, Ui.fillWithTop(ctx, 10));

        LinearLayout curlRow = Ui.row(ctx);
        curlRow.addView(Ui.subtleButton(ctx, "Import cURL", v -> importCurl()),
                Ui.weight(ctx, 1, 0, 0, 4, 0));
        curlRow.addView(Ui.subtleButton(ctx, "Copy cURL", v -> copyCurl()),
                Ui.weight(ctx, 1, 4, 0, 0, 0));
        composer.addView(curlRow, Ui.fillWithTop(ctx, 8));

        col.addView(composer, Ui.fillWithTop(ctx, 8));

        // Request config tabs card
        LinearLayout configCard = Ui.card(ctx);
        configCard.setPadding(0, 0, 0, Ui.dp(ctx, 12));

        params = new KeyValueEditor(ctx);
        headers = new KeyValueEditor(ctx);
        headers.setSecretsEnabled(true);
        authType = Ui.spinner(ctx, AuthType.labels());
        authA = Ui.input(ctx, "");
        authB = Ui.input(ctx, "");
        authB.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        showAuthSecrets = new CheckBox(ctx);
        showAuthSecrets.setText("Show secret value");
        showAuthSecrets.setTextColor(Ui.MUTED);
        showAuthSecrets.setTextSize(12);
        showAuthSecrets.setOnCheckedChangeListener((btn, checked) -> updateAuthHints());
        bodyType = Ui.spinner(ctx, BodyType.labels());
        bodyNoneHint = Ui.text(ctx, "This request does not have a body.", 13, Ui.MUTED);
        body = Ui.input(ctx, "{\n  \"key\": \"value\"\n}");
        body.setSingleLine(false);
        body.setMinLines(6);
        body.setGravity(Gravity.TOP | Gravity.START);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextSize(12);
        body.setTextColor(Ui.CODE_TEXT);
        body.setHintTextColor(0xFF6B7280);
        body.setBackground(Ui.rounded(ctx, Ui.CODE_BG, Ui.LINE, 8));
        Ui.pad(body, 10);

        bodyTextBox = Ui.column(ctx);
        bodyTextBox.addView(body, Ui.fill());
        LinearLayout.LayoutParams fmtLp = Ui.wrap();
        fmtLp.topMargin = Ui.dp(ctx, 8);
        bodyTextBox.addView(Ui.subtleButton(ctx, "Format JSON", v -> {
            String pretty = JsonFormatter.pretty(body.getText().toString());
            if (pretty != null) body.setText(pretty);
            else Toast.makeText(ctx, "Not valid JSON", Toast.LENGTH_SHORT).show();
        }), fmtLp);

        formEditor = new KeyValueEditor(ctx);
        multipartEditor = new KeyValueEditor(ctx);
        multipartEditor.setFileChooser(cb -> picker.pickAttachment(cb::onPicked));

        timeoutInput = Ui.input(ctx, "30");
        timeoutInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        assertionsInput = Ui.input(ctx, "status == 200\njson $.ok == true\ntime < 1000");
        assertionsInput.setSingleLine(false);
        assertionsInput.setMinLines(3);
        assertionsInput.setGravity(Gravity.TOP | Gravity.START);
        assertionsInput.setTypeface(Typeface.MONOSPACE);
        assertionsInput.setTextSize(11);
        followRedirects = new CheckBox(ctx);
        followRedirects.setText("Follow HTTP redirects (301/302/303/307/308)");
        followRedirects.setTextColor(Ui.TEXT);
        followRedirects.setTextSize(13);
        persistCookies = new CheckBox(ctx);
        persistCookies.setText("Persist cookies across restarts (encrypted)");
        persistCookies.setTextColor(Ui.TEXT);
        persistCookies.setTextSize(13);
        persistCookies.setChecked(app.cookies.isPersistent());
        persistCookies.setOnCheckedChangeListener((btn, checked) -> app.cookies.setPersistent(checked));
        cookiesBtn = Ui.subtleButton(ctx, "Cookies (0)", v -> manageCookies());
        networkBtn = Ui.subtleButton(ctx, "Proxy & SSL…", v -> manageNetwork());
        updateNetworkBtnLabel();

        panels = new View[]{params, headers, authPanel(), bodyPanel(), optionsPanel()};
        Tabs requestTabs = new Tabs(ctx, new String[]{"Params", "Headers", "Auth", "Body", "Opts"}, this::showPanel);
        configCard.addView(requestTabs, Ui.fill());
        configCard.addView(Ui.divider(ctx));

        LinearLayout panelHost = Ui.column(ctx);
        Ui.pad(panelHost, 12, 10);
        for (View p : panels) panelHost.addView(p, Ui.fill());
        configCard.addView(panelHost, Ui.fill());
        showPanel(0);
        requestTabs.select(0, false);

        col.addView(configCard, Ui.fillWithTop(ctx, 10));

        // Response card
        LinearLayout respCard = Ui.card(ctx);
        LinearLayout respHead = Ui.row(ctx);
        statusBadge = Ui.badge(ctx, "IDLE", Ui.MUTED, Ui.SURFACE);
        respHead.addView(statusBadge, Ui.wrap());
        meta = Ui.text(ctx, "Response will appear here", 12, Ui.MUTED);
        meta.setPadding(Ui.dp(ctx, 10), 0, 0, 0);
        respHead.addView(meta, Ui.weight(1));
        respCard.addView(respHead, Ui.fill());

        responseTabs = new Tabs(ctx, new String[]{"Body", "Headers", "Preview"}, this::onResponseTabSelected);
        responseTabs.select(0, false);
        respCard.addView(responseTabs, Ui.fillWithTop(ctx, 8));

        prettyToggle = Ui.subtleButton(ctx, "Pretty", v -> {
            prettyMode = !prettyMode;
            ((Button) v).setText(prettyMode ? "Pretty" : "Raw");
            renderResponse();
        });
        findBar = Ui.row(ctx);
        findBar.setVisibility(View.GONE);
        findInput = Ui.input(ctx, "Find in response…");
        findInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                findQuery = s.toString();
                renderResponse();
            }
        });
        findCount = Ui.text(ctx, "", 11, Ui.MUTED);
        findCount.setPadding(Ui.dp(ctx, 8), 0, 0, 0);
        findBar.addView(findInput, Ui.weight(1));
        findBar.addView(findCount, Ui.wrap());

        LinearLayout respBar = Ui.row(ctx);
        respBar.addView(prettyToggle, Ui.weight(ctx, 1, 0, 0, 4, 0));
        respBar.addView(Ui.subtleButton(ctx, "Find", v -> {
            boolean show = findBar.getVisibility() != View.VISIBLE;
            findBar.setVisibility(show ? View.VISIBLE : View.GONE);
            if (!show) {
                findInput.setText("");
                findQuery = "";
            }
            renderResponse();
        }), Ui.weight(ctx, 1, 4, 0, 4, 0));
        respBar.addView(Ui.subtleButton(ctx, "Save", v -> saveResponse()),
                Ui.weight(ctx, 1, 4, 0, 4, 0));
        respBar.addView(Ui.subtleButton(ctx, "Copy", v -> copyBody()),
                Ui.weight(ctx, 1, 4, 0, 0, 0));
        respCard.addView(respBar, Ui.fillWithTop(ctx, 8));
        respCard.addView(findBar, Ui.fillWithTop(ctx, 6));

        codeScroll = new HorizontalScrollView(ctx);
        codeScroll.setBackground(Ui.rounded(ctx, Ui.CODE_BG, Ui.LINE, 8));
        codeScroll.setFillViewport(true);
        responseText = Ui.mono(ctx, 12);
        Ui.pad(responseText, 12);
        codeScroll.addView(responseText, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams codeLp = Ui.fillWithTop(ctx, 8);
        codeScroll.setMinimumHeight(Ui.dp(ctx, 160));
        respCard.addView(codeScroll, codeLp);

        previewHost = new FrameLayout(ctx);
        previewHost.setBackground(Ui.rounded(ctx, Ui.CODE_BG, Ui.LINE, 8));
        previewHost.setVisibility(View.GONE);
        LinearLayout.LayoutParams prevLp = Ui.fillWithTop(ctx, 8);
        previewHost.setMinimumHeight(Ui.dp(ctx, 200));
        respCard.addView(previewHost, prevLp);

        col.addView(respCard, Ui.fillWithTop(ctx, 10));
        root.addView(col);
        load(current, false);
        resetResponseView();
        renderTabStrip();
    }

    private void scheduleTabStripRender() {
        if (tabStrip == null || tabRenderQueued) return;
        tabRenderQueued = true;
        tabStrip.post(() -> {
            tabRenderQueued = false;
            renderTabStrip();
        });
    }

    private void renderTabStrip() {
        if (tabStrip == null) return;
        tabStrip.removeAllViews();
        if (tabs.isEmpty()) tabs.add(new TabState());
        if (activeTabIndex < 0 || activeTabIndex >= tabs.size()) activeTabIndex = 0;
        for (int i = 0; i < tabs.size(); i++) {
            final TabState st = tabs.get(i);
            ApiRequest r = i == activeTabIndex ? current : st.request;
            if (r == null) r = new ApiRequest();
            boolean active = i == activeTabIndex;
            LinearLayout chip = Ui.row(ctx);
            chip.setBackground(Ui.ripple(ctx,
                    active ? Ui.ACCENT_SOFT : Ui.CARD,
                    active ? Ui.ACCENT : Ui.LINE,
                    8, 0x22D84E1B));
            Ui.pad(chip, 10, 4);
            TextView tv = Ui.bold(ctx, tabLabel(r, i), 11, active ? Ui.ACCENT : Ui.MUTED);
            tv.setSingleLine(true);
            tv.setPadding(0, Ui.dp(ctx, 4), 0, Ui.dp(ctx, 4));
            chip.addView(tv, Ui.wrap());
            if (tabs.size() > 1) {
                TextView close = Ui.bold(ctx, "×", 14, Ui.MUTED);
                close.setGravity(Gravity.CENTER);
                close.setMinWidth(Ui.dp(ctx, 28));
                close.setMinHeight(Ui.dp(ctx, 28));
                close.setPadding(Ui.dp(ctx, 6), Ui.dp(ctx, 2), Ui.dp(ctx, 2), Ui.dp(ctx, 2));
                close.setBackground(Ui.ripple(ctx, 0x00000000, 0, 12, 0x1A991B1B));
                close.setOnClickListener(v -> closeTab(tabs.indexOf(st)));
                chip.addView(close, Ui.wrap());
            }
            chip.setOnClickListener(v -> switchTab(tabs.indexOf(st)));
            LinearLayout.LayoutParams lp = Ui.wrap();
            lp.rightMargin = Ui.dp(ctx, 6);
            tabStrip.addView(chip, lp);
        }
        if (tabs.size() < MAX_TABS) {
            TextView add = Ui.bold(ctx, "+", 14, Ui.ACCENT);
            add.setBackground(Ui.ripple(ctx, Ui.SURFACE, Ui.LINE, 8, 0x1A1E2430));
            Ui.pad(add, 12, 5);
            add.setOnClickListener(v -> addTab());
            tabStrip.addView(add, Ui.wrap());
        }
    }

    private static String tabLabel(ApiRequest r, int idx) {
        String method = r.method == null || r.method.isEmpty() ? "GET" : r.method;
        String name = r.name != null && !r.name.trim().isEmpty() ? r.name.trim() : "Tab " + (idx + 1);
        if (name.length() > 14) name = name.substring(0, 13) + "…";
        return method + " " + name;
    }

    private void saveActiveTabState() {
        if (activeTabIndex < 0 || activeTabIndex >= tabs.size()) return;
        TabState st = tabs.get(activeTabIndex);
        st.request = collect();
        st.response = lastResponse;
        st.respTab = respTab;
        st.prettyMode = prettyMode;
    }

    private void switchTab(int idx) {
        if (idx == activeTabIndex || idx < 0 || idx >= tabs.size()) return;
        saveActiveTabState();
        activeTabIndex = idx;
        TabState st = tabs.get(idx);
        load(st.request == null ? new ApiRequest() : st.request, false);
        lastResponse = st.response;
        respTab = st.respTab;
        prettyMode = st.prettyMode;
        responseTabs.select(respTab, false);
        prettyToggle.setText(prettyMode ? "Pretty" : "Raw");
        if (lastResponse == null) resetResponseView();
        else renderResponse();
        scheduleTabStripRender();
    }

    private void addTab() {
        if (tabs.size() >= MAX_TABS) return;
        saveActiveTabState();
        TabState st = new TabState();
        tabs.add(st);
        activeTabIndex = tabs.size() - 1;
        load(st.request, false);
        lastResponse = null;
        respTab = 0;
        responseTabs.select(0, false);
        resetResponseView();
        scheduleTabStripRender();
    }

    private void closeTab(int idx) {
        if (tabs.size() <= 1 || idx < 0 || idx >= tabs.size()) return;
        if (idx == activeTabIndex && activeCancel != null) cancelSend();
        tabs.remove(idx);
        if (activeTabIndex >= tabs.size()) activeTabIndex = tabs.size() - 1;
        else if (idx < activeTabIndex) activeTabIndex--;
        TabState st = tabs.get(activeTabIndex);
        load(st.request == null ? new ApiRequest() : st.request, false);
        lastResponse = st.response;
        respTab = st.respTab;
        prettyMode = st.prettyMode;
        responseTabs.select(respTab, false);
        prettyToggle.setText(prettyMode ? "Pretty" : "Raw");
        if (lastResponse == null) resetResponseView();
        else renderResponse();
        scheduleTabStripRender();
    }

    @Override public View view() { return root; }

    @Override public void onShow() {
        onEnvChanged.run();
    }

    ApiRequest snapshot() {
        current = collect();
        return current.copy();
    }

    void load(ApiRequest r) {
        load(r, true);
    }

    private void load(ApiRequest r, boolean refreshTabs) {
        current = r == null ? new ApiRequest() : r.copy();
        if (current.method == null) current.method = "GET";
        if (current.authType == null) current.authType = AuthType.NONE;
        if (current.bodyType == null) current.bodyType = BodyType.NONE;
        method.setSelection(indexOf(ApiRequest.METHODS, current.method));
        url.setText(current.url == null ? "" : current.url);
        params.setItems(current.params);
        headers.setItems(current.headers);
        authType.setSelection(current.authType.ordinal());
        authA.setText(current.authA == null ? "" : current.authA);
        authB.setText(current.authB == null ? "" : current.authB);
        bodyType.setSelection(current.bodyType.ordinal());
        body.setText(current.body == null ? "" : current.body);
        if (current.bodyType == BodyType.MULTIPART) {
            multipartEditor.setItems(current.form);
            formEditor.setItems(new ArrayList<>());
        } else {
            formEditor.setItems(current.form);
            multipartEditor.setItems(new ArrayList<>());
        }
        timeoutInput.setText(String.valueOf(Math.max(1, current.timeoutSec)));
        assertionsInput.setText(current.assertions == null ? "" : current.assertions);
        followRedirects.setChecked(current.followRedirects);
        updateAuthHints();
        updateBodyPanel();
        if (refreshTabs) scheduleTabStripRender();
    }

    private ApiRequest collect() {
        ApiRequest r = current.copy();
        r.method = ApiRequest.METHODS[safeIndex(method, ApiRequest.METHODS.length)];
        r.url = url.getText().toString().trim();
        r.params = params.getItems();
        r.headers = headers.getItems();
        r.authType = AuthType.values()[safeIndex(authType, AuthType.values().length)];
        r.authA = authA.getText().toString();
        r.authB = authB.getText().toString();
        r.bodyType = BodyType.values()[safeIndex(bodyType, BodyType.values().length)];
        r.body = body.getText().toString();
        r.form = r.bodyType == BodyType.MULTIPART ? multipartEditor.getItems() : formEditor.getItems();
        try {
            r.timeoutSec = Math.max(1, Integer.parseInt(timeoutInput.getText().toString().trim()));
        } catch (NumberFormatException e) {
            r.timeoutSec = 30;
        }
        r.followRedirects = followRedirects.isChecked();
        r.assertions = assertionsInput.getText().toString();
        return r;
    }

    private View authPanel() {
        LinearLayout l = Ui.column(ctx);
        l.addView(authType, Ui.fill());
        l.addView(authA, Ui.fillWithTop(ctx, 8));
        l.addView(authB, Ui.fillWithTop(ctx, 8));
        l.addView(showAuthSecrets, Ui.fillWithTop(ctx, 6));
        l.addView(Ui.subtleButton(ctx, "Get OAuth 2.0 Token…", v -> openOAuthDialog()), Ui.fillWithTop(ctx, 8));
        authType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { updateAuthHints(); }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
        return l;
    }

    private void openOAuthDialog() {
        LinearLayout box = Ui.column(ctx);
        Ui.pad(box, 16);
        Spinner grant = Ui.spinner(ctx, OAuth2TokenHelper.GRANTS);
        EditText tokenUrl = Ui.input(ctx, "Token URL (https://auth.example.com/oauth/token)");
        tokenUrl.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        EditText clientId = Ui.input(ctx, "Client ID");
        EditText clientSecret = Ui.input(ctx, "Client Secret");
        clientSecret.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText scope = Ui.input(ctx, "Scope (optional)");
        EditText username = Ui.input(ctx, "Username");
        EditText password = Ui.input(ctx, "Password");
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText refreshToken = Ui.input(ctx, "Refresh token");
        username.setVisibility(View.GONE);
        password.setVisibility(View.GONE);
        refreshToken.setVisibility(View.GONE);

        grant.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                boolean isPw = pos == 1;
                boolean isRt = pos == 2;
                username.setVisibility(isPw ? View.VISIBLE : View.GONE);
                password.setVisibility(isPw ? View.VISIBLE : View.GONE);
                refreshToken.setVisibility(isRt ? View.VISIBLE : View.GONE);
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });

        box.addView(grant, Ui.fill());
        box.addView(tokenUrl, Ui.fillWithTop(ctx, 8));
        box.addView(clientId, Ui.fillWithTop(ctx, 6));
        box.addView(clientSecret, Ui.fillWithTop(ctx, 6));
        box.addView(scope, Ui.fillWithTop(ctx, 6));
        box.addView(username, Ui.fillWithTop(ctx, 6));
        box.addView(password, Ui.fillWithTop(ctx, 6));
        box.addView(refreshToken, Ui.fillWithTop(ctx, 6));

        Dialogs.custom(ctx, "OAuth 2.0 Token", box, () -> {
            OAuth2TokenHelper.TokenRequest tr = new OAuth2TokenHelper.TokenRequest();
            tr.grantType = OAuth2TokenHelper.GRANTS[grant.getSelectedItemPosition()];
            tr.tokenUrl = tokenUrl.getText().toString().trim();
            tr.clientId = clientId.getText().toString().trim();
            tr.clientSecret = clientSecret.getText().toString();
            tr.scope = scope.getText().toString().trim();
            tr.username = username.getText().toString();
            tr.password = password.getText().toString();
            tr.refreshToken = refreshToken.getText().toString().trim();
            Toast.makeText(ctx, "Requesting token…", Toast.LENGTH_SHORT).show();
            app.io.submit(() -> {
                OAuth2TokenHelper.TokenResult res = OAuth2TokenHelper.fetch(app.httpGateway, tr);
                main.post(() -> {
                    if (res.isError()) {
                        Toast.makeText(ctx, "OAuth failed: " + res.error, Toast.LENGTH_LONG).show();
                        return;
                    }
                    authType.setSelection(AuthType.BEARER.ordinal());
                    authA.setText(res.accessToken);
                    updateAuthHints();
                    String info = "Bearer token applied"
                            + (res.expiresIn != null ? " (expires in " + res.expiresIn + "s)" : "");
                    Toast.makeText(ctx, info, Toast.LENGTH_LONG).show();
                });
            });
        });
    }

    private static int safeIndex(Spinner s, int len) {
        int pos = s == null ? 0 : s.getSelectedItemPosition();
        return pos >= 0 && pos < len ? pos : 0;
    }

    private void updateAuthHints() {
        AuthType t = AuthType.values()[safeIndex(authType, AuthType.values().length)];
        boolean show = showAuthSecrets.isChecked();
        authA.setVisibility(t == AuthType.NONE ? View.GONE : View.VISIBLE);
        authB.setVisibility(t == AuthType.BASIC || t == AuthType.API_KEY ? View.VISIBLE : View.GONE);
        showAuthSecrets.setVisibility(t == AuthType.NONE ? View.GONE : View.VISIBLE);
        switch (t) {
            case BEARER:
                authA.setHint("Token");
                setMasked(authA, !show);
                break;
            case BASIC:
                authA.setHint("Username");
                authB.setHint("Password");
                setMasked(authA, false);
                setMasked(authB, !show);
                break;
            case API_KEY:
                authA.setHint("Header name (e.g. X-API-Key)");
                authB.setHint("Value");
                setMasked(authA, false);
                setMasked(authB, !show);
                break;
            default:
                break;
        }
    }

    private static void setMasked(EditText e, boolean mask) {
        int pos = e.getSelectionEnd();
        e.setTransformationMethod(mask
                ? android.text.method.PasswordTransformationMethod.getInstance()
                : null);
        if (pos >= 0 && pos <= e.getText().length()) e.setSelection(pos);
    }

    private View bodyPanel() {
        LinearLayout l = Ui.column(ctx);
        l.addView(bodyType, Ui.fill());
        l.addView(bodyNoneHint, Ui.fillWithTop(ctx, 8));
        l.addView(bodyTextBox, Ui.fillWithTop(ctx, 8));
        l.addView(formEditor, Ui.fillWithTop(ctx, 8));
        l.addView(multipartEditor, Ui.fillWithTop(ctx, 8));
        bodyType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { updateBodyPanel(); }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
        return l;
    }

    private void updateBodyPanel() {
        BodyType t = BodyType.values()[safeIndex(bodyType, BodyType.values().length)];
        bodyNoneHint.setVisibility(t == BodyType.NONE ? View.VISIBLE : View.GONE);
        bodyTextBox.setVisibility(t == BodyType.JSON || t == BodyType.TEXT ? View.VISIBLE : View.GONE);
        formEditor.setVisibility(t == BodyType.FORM ? View.VISIBLE : View.GONE);
        multipartEditor.setVisibility(t == BodyType.MULTIPART ? View.VISIBLE : View.GONE);
    }

    private View optionsPanel() {
        LinearLayout l = Ui.column(ctx);
        l.addView(Ui.bold(ctx, "Timeout (seconds)", 12, Ui.MUTED));
        l.addView(timeoutInput, Ui.fillWithTop(ctx, 4));
        l.addView(followRedirects, Ui.fillWithTop(ctx, 10));
        l.addView(Ui.divider(ctx), Ui.fillWithTop(ctx, 10));
        l.addView(cookiesBtn, Ui.fillWithTop(ctx, 10));
        l.addView(persistCookies, Ui.fillWithTop(ctx, 6));
        l.addView(networkBtn, Ui.fillWithTop(ctx, 8));
        l.addView(Ui.bold(ctx, "Assertions (one per line)", 12, Ui.MUTED), Ui.fillWithTop(ctx, 10));
        l.addView(assertionsInput, Ui.fillWithTop(ctx, 4));
        TextView hint = Ui.text(ctx, "Supports: status == 200, time < 1000, body contains ok, json $.a.b == val.", 11, Ui.MUTED);
        hint.setPadding(0, Ui.dp(ctx, 6), 0, 0);
        l.addView(hint);
        return l;
    }

    private void updateCookieCount() {
        cookiesBtn.setText("Cookies (" + app.cookies.count() + ")");
    }

    private void updateNetworkBtnLabel() {
        NetworkConfig cfg = app.networkSettings.load();
        networkBtn.setText(cfg.isCustomized() ? "Proxy & SSL (active)" : "Proxy & SSL…");
    }

    private void manageNetwork() {
        final NetworkConfig cfg = app.networkSettings.load();
        LinearLayout box = Ui.column(ctx);
        Ui.pad(box, 16);

        CheckBox proxyOn = new CheckBox(ctx);
        proxyOn.setText("Use HTTP/HTTPS proxy");
        proxyOn.setTextColor(Ui.TEXT);
        proxyOn.setChecked(cfg.proxyEnabled);

        EditText host = Ui.input(ctx, "Proxy host (e.g. 127.0.0.1)");
        host.setText(cfg.proxyHost);
        EditText port = Ui.input(ctx, "Port (e.g. 8888)");
        port.setInputType(InputType.TYPE_CLASS_NUMBER);
        port.setText(String.valueOf(cfg.proxyPort > 0 ? cfg.proxyPort : 8080));

        CheckBox insecureSsl = new CheckBox(ctx);
        insecureSsl.setText("Allow self-signed / insecure SSL (staging only)");
        insecureSsl.setTextColor(Ui.WARN);
        insecureSsl.setChecked(cfg.allowInsecureSsl);
        insecureSsl.setOnCheckedChangeListener((btn, checked) -> {
            if (checked) {
                Toast.makeText(ctx, "Warning: disables TLS certificate verification!", Toast.LENGTH_LONG).show();
            }
        });

        final String[] pendingCa = new String[]{cfg.customCaPem};
        int certCount = HttpUrlConnectionGateway.countPemCertificates(pendingCa[0]);
        TextView caStatus = Ui.text(ctx,
                certCount > 0 ? certCount + " custom CA certificate(s) loaded" : "No custom CA certificate loaded",
                12, Ui.MUTED);

        LinearLayout caRow = Ui.row(ctx);
        caRow.addView(Ui.subtleButton(ctx, "Import CA (.pem)", v ->
                picker.openJsonFile(pem -> {
                    int n = HttpUrlConnectionGateway.countPemCertificates(pem);
                    if (n <= 0) {
                        Toast.makeText(ctx, "No valid X.509 PEM certificate found", Toast.LENGTH_LONG).show();
                        return;
                    }
                    pendingCa[0] = pem;
                    caStatus.setText(n + " custom CA certificate(s) loaded (tap OK to save)");
                })), Ui.weight(ctx, 1, 0, 0, 4, 0));
        caRow.addView(Ui.subtleButton(ctx, "Clear CA", v -> {
            pendingCa[0] = "";
            caStatus.setText("No custom CA certificate loaded");
        }), Ui.weight(ctx, 1, 4, 0, 0, 0));

        box.addView(proxyOn, Ui.fill());
        box.addView(host, Ui.fillWithTop(ctx, 6));
        box.addView(port, Ui.fillWithTop(ctx, 6));
        box.addView(Ui.divider(ctx), Ui.fillWithTop(ctx, 10));
        box.addView(insecureSsl, Ui.fillWithTop(ctx, 8));
        box.addView(Ui.bold(ctx, "Custom CA (PEM)", 12, Ui.MUTED), Ui.fillWithTop(ctx, 8));
        box.addView(caStatus, Ui.fillWithTop(ctx, 4));
        box.addView(caRow, Ui.fillWithTop(ctx, 6));

        Dialogs.custom(ctx, "Proxy & SSL settings", box, () -> {
            cfg.proxyEnabled = proxyOn.isChecked();
            cfg.proxyHost = host.getText().toString().trim();
            try {
                cfg.proxyPort = Integer.parseInt(port.getText().toString().trim());
            } catch (NumberFormatException e) {
                cfg.proxyPort = 8080;
            }
            cfg.allowInsecureSsl = insecureSsl.isChecked();
            cfg.customCaPem = pendingCa[0];
            app.networkSettings.save(cfg);
            updateNetworkBtnLabel();
            Toast.makeText(ctx, "Network settings saved", Toast.LENGTH_SHORT).show();
        });
    }

    private void manageCookies() {
        List<String> lines = app.cookies.summary();
        String msg = lines.isEmpty() ? "No cookies stored yet." : String.join("\n", lines);
        TextView tv = Ui.text(ctx, msg, 12, Ui.TEXT);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextIsSelectable(true);
        Ui.pad(tv, 16);
        ScrollView sv = new ScrollView(ctx);
        sv.addView(tv);
        new android.app.AlertDialog.Builder(ctx)
                .setTitle("Session cookies (" + lines.size() + ")")
                .setView(sv)
                .setPositiveButton("Close", null)
                .setNeutralButton("Clear all", (d, w) -> {
                    app.cookies.clear();
                    updateCookieCount();
                    Toast.makeText(ctx, "Cookies cleared", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void onResponseTabSelected(int i) {
        int prev = respTab;
        respTab = i;
        renderResponse();
        if (prev != i && lastResponse != null) {
            View target = i == 2 ? previewHost : codeScroll;
            Ui.animateTabEnter(target, i > prev ? 1 : -1);
        }
    }

    private void showPanel(int index) {
        int prev = activePanelIndex;
        activePanelIndex = index;
        for (int i = 0; i < panels.length; i++) {
            panels[i].setVisibility(i == index ? View.VISIBLE : View.GONE);
        }
        if (prev >= 0 && prev != index && index >= 0 && index < panels.length) {
            Ui.animateTabEnter(panels[index], index > prev ? 1 : -1);
        }
    }

    private void send() {
        if (activeCancel != null) {
            cancelSend();
            return;
        }
        final ApiRequest req = collect();
        current = req;
        ApiRequest resolved = new VariableResolver().resolve(req, app.environments.active());
        if (RequestAssembler.isInsecureAuth(resolved)) {
            Dialogs.confirm(ctx,
                    "This request sends auth credentials over plain HTTP (non-local). Continue?",
                    () -> dispatchSend(req));
            return;
        }
        dispatchSend(req);
    }

    private void cancelSend() {
        HttpGateway.Cancellation c = activeCancel;
        Future<?> f = activeTask;
        activeCancel = null;
        activeTask = null;
        if (c != null) c.cancel();
        if (f != null) f.cancel(true);
        sendButton.setText("Send");
        statusBadge.setText("CANCEL");
        statusBadge.setTextColor(Ui.WARN);
        statusBadge.setBackground(Ui.rounded(ctx, Ui.WARN_SOFT, 0, 6));
        meta.setText("Request cancelled");
    }

    private void dispatchSend(final ApiRequest req) {
        fullPreview = false;
        final HttpGateway.Cancellation cancel = new HttpGateway.Cancellation();
        activeCancel = cancel;
        sendButton.setText("Cancel");
        statusBadge.setText("WAIT");
        statusBadge.setTextColor(Ui.INFO);
        statusBadge.setBackground(Ui.rounded(ctx, Ui.INFO_SOFT, 0, 6));
        meta.setText("Sending request…");
        responseText.setText("");
        activeTask = app.io.submit(() -> {
            ApiResponse res = app.sendRequest.execute(req, cancel);
            main.post(() -> {
                if (activeCancel != cancel) return;
                activeCancel = null;
                activeTask = null;
                sendButton.setText("Send");
                lastResponse = res;
                updateCookieCount();
                renderResponse();
            });
        });
    }

    private void resetResponseView() {
        fullPreview = false;
        statusBadge.setText("IDLE");
        statusBadge.setTextColor(Ui.MUTED);
        statusBadge.setBackground(Ui.rounded(ctx, Ui.SURFACE, Ui.LINE, 6));
        meta.setTextColor(Ui.MUTED);
        meta.setText("Response will appear here");
        responseText.setText("");
        findCount.setText("");
        clearPreview();
        codeScroll.setVisibility(View.VISIBLE);
        previewHost.setVisibility(View.GONE);
    }

    private void renderResponse() {
        ApiResponse r = lastResponse;
        if (r == null) return;
        if (r.isError()) {
            statusBadge.setText("ERR");
            statusBadge.setTextColor(Ui.ERR);
            statusBadge.setBackground(Ui.rounded(ctx, Ui.ERR_SOFT, 0, 6));
            meta.setTextColor(Ui.MUTED);
            meta.setText(r.timeMs + " ms");
            codeScroll.setVisibility(View.VISIBLE);
            previewHost.setVisibility(View.GONE);
            findCount.setText("");
            responseText.setText(r.error);
            return;
        }
        String label = r.code + (r.message.isEmpty() ? "" : " " + r.message);
        statusBadge.setText(label);
        statusBadge.setTextColor(Ui.statusColor(r.code));
        statusBadge.setBackground(Ui.rounded(ctx, Ui.statusBg(r.code), 0, 6));
        String metaText = r.timeMs + " ms  ·  " + formatSize(r.size)
                + (r.truncated ? "  ·  truncated (>5 MB)" : "");
        meta.setText(metaText);
        meta.setTextColor(r.truncated ? Ui.WARN : Ui.MUTED);

        if (respTab == 2) {
            codeScroll.setVisibility(View.GONE);
            previewHost.setVisibility(View.VISIBLE);
            findCount.setText("");
            renderPreview(r);
            return;
        }

        codeScroll.setVisibility(View.VISIBLE);
        previewHost.setVisibility(View.GONE);
        if (respTab == 1) {
            setResponseContent(headersText(r));
            return;
        }
        if (r.isImage()) {
            findCount.setText("");
            responseText.setText("Image response (" + r.contentType() + ", "
                    + formatSize(r.size) + ").\nSwitch to the Preview tab to view.");
            return;
        }
        if (r.isBinary()) {
            findCount.setText("");
            responseText.setText("Binary response (" + r.mimeType() + ", "
                    + formatSize(r.size) + (r.truncated ? ", truncated at 5 MB" : "")
                    + ").\nTap Save to download the raw file.");
            return;
        }
        if (r.body == null || r.body.isEmpty()) {
            findCount.setText("");
            responseText.setText("(empty body)");
            return;
        }
        if (prettyMode) {
            String pretty = JsonFormatter.pretty(r.body);
            if (pretty != null) {
                setResponseContent(JsonHighlighter.highlight(pretty));
                return;
            }
        }
        setResponseContent(r.body);
    }

    private void renderPreview(ApiResponse r) {
        clearPreview();
        if (r.isImage()) {
            Bitmap bmp = BitmapFactory.decodeByteArray(r.rawBytes, 0, r.rawBytes.length);
            if (bmp == null) {
                addPreviewHint("Could not decode image (" + r.contentType() + ").");
                return;
            }
            LinearLayout box = Ui.column(ctx);
            Ui.pad(box, 12);
            ImageView iv = new ImageView(ctx);
            iv.setImageBitmap(bmp);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setBackgroundColor(Ui.SURFACE);
            box.addView(iv, Ui.fill());
            TextView dims = Ui.text(ctx,
                    bmp.getWidth() + " × " + bmp.getHeight() + " px  ·  " + r.contentType(),
                    11, Ui.MUTED);
            dims.setPadding(0, Ui.dp(ctx, 8), 0, 0);
            dims.setGravity(Gravity.CENTER);
            box.addView(dims, Ui.fill());
            previewHost.addView(box, Ui.fill());
            return;
        }
        if (r.isHtml()) {
            LinearLayout box = Ui.column(ctx);
            LinearLayout bar = Ui.row(ctx);
            bar.setBackgroundColor(fullPreview ? Ui.WARN_SOFT : Ui.SURFACE);
            Ui.pad(bar, 10, 6);
            TextView modeBadge = Ui.badge(ctx,
                    fullPreview ? "FULL PREVIEW" : "SANDBOX",
                    fullPreview ? Ui.WARN : Ui.OK,
                    fullPreview ? Ui.CARD : Ui.OK_SOFT);
            bar.addView(modeBadge, Ui.wrap());
            TextView modeHint = Ui.text(ctx,
                    fullPreview ? "  CSS/JS enabled" : "  CSS/JS blocked",
                    11, Ui.MUTED);
            bar.addView(modeHint, Ui.weight(1));

            Switch toggle = new Switch(ctx);
            toggle.setChecked(fullPreview);
            toggle.setText("Full ");
            toggle.setTextColor(Ui.TEXT);
            toggle.setTextSize(12);
            toggle.setOnCheckedChangeListener((btn, checked) -> {
                if (checked && !fullPreview) {
                    new android.app.AlertDialog.Builder(ctx)
                            .setTitle("Enable full preview?")
                            .setMessage("This loads external CSS/images and executes JavaScript from this response. "
                                    + "Only enable for trusted URLs. Local file access remains disabled.")
                            .setPositiveButton("Enable", (d, w) -> {
                                fullPreview = true;
                                renderPreview(r);
                            })
                            .setNegativeButton("Cancel", (d, w) -> btn.setChecked(false))
                            .setOnCancelListener(d -> btn.setChecked(false))
                            .show();
                } else if (!checked && fullPreview) {
                    fullPreview = false;
                    renderPreview(r);
                }
            });
            bar.addView(toggle, Ui.wrap());
            box.addView(bar, Ui.fill());
            box.addView(Ui.divider(ctx));

            previewWebView = new WebView(ctx);
            previewWebView.setVerticalScrollBarEnabled(true);
            previewWebView.setOnTouchListener((v, event) -> {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                }
                return false;
            });
            WebSettings s = previewWebView.getSettings();
            s.setAllowFileAccess(false);
            s.setAllowContentAccess(false);
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            s.setLoadWithOverviewMode(true);
            s.setUseWideViewPort(true);
            s.setBuiltInZoomControls(true);
            s.setDisplayZoomControls(false);
            if (fullPreview) {
                s.setJavaScriptEnabled(true);
                s.setDomStorageEnabled(true);
                s.setBlockNetworkLoads(false);
            } else {
                s.setJavaScriptEnabled(false);
                s.setDomStorageEnabled(false);
                s.setBlockNetworkLoads(true);
            }
            previewWebView.setWebViewClient(new WebViewClient() {
                @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                    String scheme = req.getUrl() != null ? req.getUrl().getScheme() : "";
                    if ("file".equalsIgnoreCase(scheme) || "content".equalsIgnoreCase(scheme)) return true;
                    return !fullPreview;
                }
            });
            String baseUrl = fullPreview && r.url != null && !r.url.isEmpty() ? r.url : null;
            previewWebView.loadDataWithBaseURL(baseUrl, r.body, "text/html", "UTF-8", null);
            box.addView(previewWebView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 460)));
            previewHost.addView(box, Ui.fill());
            return;
        }
        addPreviewHint("Preview supports HTML and image responses.\nDetected: "
                + (r.contentType().isEmpty() ? "unknown" : r.contentType()));
    }

    private void addPreviewHint(String msg) {
        TextView t = Ui.text(ctx, msg, 13, Ui.MUTED);
        t.setGravity(Gravity.CENTER);
        Ui.pad(t, 20);
        previewHost.addView(t, Ui.fill());
    }

    private void clearPreview() {
        previewHost.removeAllViews();
        if (previewWebView != null) {
            previewWebView.stopLoading();
            previewWebView.destroy();
            previewWebView = null;
        }
    }

    void destroy() {
        if (activeCancel != null) activeCancel.cancel();
        if (activeTask != null) activeTask.cancel(true);
        activeCancel = null;
        activeTask = null;
        clearPreview();
    }

    private void setResponseContent(CharSequence content) {
        String needle = findQuery == null ? "" : findQuery.trim().toLowerCase(java.util.Locale.US);
        if (needle.isEmpty()) {
            findCount.setText("");
            responseText.setText(content);
            return;
        }
        SpannableStringBuilder sb = content instanceof SpannableStringBuilder
                ? (SpannableStringBuilder) content
                : new SpannableStringBuilder(content);
        String hay = sb.toString().toLowerCase(java.util.Locale.US);
        int count = 0;
        int idx = 0;
        while ((idx = hay.indexOf(needle, idx)) >= 0) {
            sb.setSpan(new BackgroundColorSpan(0xFFFEF08A), idx, idx + needle.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            count++;
            idx += needle.length();
        }
        findCount.setText(count == 0 ? "0" : count + " match" + (count == 1 ? "" : "es"));
        responseText.setText(sb);
    }

    private void saveResponse() {
        if (lastResponse == null) return;
        if (lastResponse.truncated) {
            Toast.makeText(ctx, "Warning: response was truncated at 5 MB", Toast.LENGTH_LONG).show();
        }
        if (respTab != 1 && (lastResponse.isImage() || lastResponse.isBinary())) {
            String mime = lastResponse.mimeType();
            if (mime.isEmpty()) mime = "application/octet-stream";
            picker.saveBytes("response" + extensionForMime(mime), lastResponse.rawBytes, mime);
            return;
        }
        boolean showHeaders = respTab == 1;
        String text = showHeaders ? headersText(lastResponse) : plainBodyText(lastResponse);
        boolean isJson = !showHeaders && JsonFormatter.pretty(lastResponse.body) != null;
        boolean isHtml = !showHeaders && lastResponse.isHtml();
        String ext = isJson ? ".json" : (isHtml ? ".html" : ".txt");
        String mime = isJson ? "application/json" : (isHtml ? "text/html" : "text/plain");
        picker.saveFile("response" + ext, text, mime);
    }

    private static String extensionForMime(String mime) {
        if (mime.contains("png")) return ".png";
        if (mime.contains("jpeg") || mime.contains("jpg")) return ".jpg";
        if (mime.contains("webp")) return ".webp";
        if (mime.contains("gif")) return ".gif";
        if (mime.contains("pdf")) return ".pdf";
        if (mime.contains("zip")) return ".zip";
        if (mime.contains("gzip")) return ".gz";
        if (mime.equals("audio/mpeg")) return ".mp3";
        if (mime.equals("video/mp4")) return ".mp4";
        return ".bin";
    }

    private String plainBodyText(ApiResponse r) {
        if (prettyMode) {
            String pretty = JsonFormatter.pretty(r.body);
            if (pretty != null) return pretty;
        }
        return r.body;
    }

    private static String headersText(ApiResponse r) {
        StringBuilder sb = new StringBuilder();
        for (KeyValue kv : r.headers) sb.append(kv.key).append(": ").append(kv.value).append('\n');
        return sb.length() == 0 ? "(no headers)" : sb.toString();
    }

    private static String formatSize(long b) {
        return b < 1024 ? b + " B" : String.format(java.util.Locale.US, "%.1f KB", b / 1024.0);
    }

    private void copyBody() {
        if (lastResponse == null) return;
        boolean showHeaders = respTab == 1;
        String text = showHeaders ? headersText(lastResponse) : plainBodyText(lastResponse);
        copyToClipboard("response", text, showHeaders ? "Headers copied" : "Body copied");
    }

    void importCurl() {
        Dialogs.multiline(ctx, "Import cURL", "curl -X POST https://api.example.com/items ...", "Import", text -> {
            try {
                CurlParser.ParseResult res = app.curlParser.parseDetailed(text);
                load(res.request);
                Toast.makeText(ctx, "Imported " + res.request.method + " request", Toast.LENGTH_SHORT).show();
                if (!res.warnings.isEmpty()) {
                    new android.app.AlertDialog.Builder(ctx)
                            .setTitle("Import warnings")
                            .setMessage(String.join("\n\n", res.warnings))
                            .setPositiveButton("OK", null)
                            .show();
                }
            } catch (Exception e) {
                Toast.makeText(ctx, "Import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    void copyCurl() {
        ApiRequest req = collect();
        if (req.url.trim().isEmpty()) {
            Toast.makeText(ctx, "URL is empty", Toast.LENGTH_SHORT).show();
            return;
        }
        String curl = app.exportCurl.execute(req);
        copyToClipboard("curl", curl, "cURL command copied");
    }

    private void copyToClipboard(String label, String text, String toast) {
        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText(label, text));
        Toast.makeText(ctx, toast, Toast.LENGTH_SHORT).show();
    }

    private void save() {
        final ApiRequest req = collect();
        final List<RequestCollection> cols = app.collections.all();
        List<String> names = new ArrayList<>();
        for (RequestCollection c : cols) names.add(c.name);
        names.add("+ New collection…");

        LinearLayout box = Ui.column(ctx);
        Ui.pad(box, 16);
        final EditText name = Ui.input(ctx, "Request name");
        name.setText(req.name);
        final Spinner target = Ui.spinner(ctx, names.toArray(new String[0]));
        final EditText newName = Ui.input(ctx, "New collection name");
        newName.setVisibility(cols.isEmpty() ? View.VISIBLE : View.GONE);
        target.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                newName.setVisibility(pos == cols.size() ? View.VISIBLE : View.GONE);
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
        box.addView(name, Ui.fill());
        box.addView(target, Ui.fillWithTop(ctx, 8));
        box.addView(newName, Ui.fillWithTop(ctx, 8));

        Dialogs.custom(ctx, "Save request", box, () -> {
            RequestCollection col;
            int pos = target.getSelectedItemPosition();
            if (pos < cols.size()) {
                col = cols.get(pos);
            } else {
                String n = newName.getText().toString().trim();
                if (n.isEmpty()) {
                    Toast.makeText(ctx, "Collection name required", Toast.LENGTH_SHORT).show();
                    return;
                }
                col = new RequestCollection(n);
            }
            req.name = name.getText().toString().trim();
            col.upsert(req);
            app.collections.save(col);
            current = req;
            scheduleTabStripRender();
            Toast.makeText(ctx, "Saved to " + col.name, Toast.LENGTH_SHORT).show();
        });
    }

    private static int indexOf(String[] arr, String v) {
        for (int i = 0; i < arr.length; i++) if (arr[i].equals(v)) return i;
        return 0;
    }
}
