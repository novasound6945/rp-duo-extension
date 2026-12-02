package org.duo.swipehome;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 설정 화면 (1.22): 접근성 서비스 상태, 기능 스위치 다섯 개, 회전 모드(1.23), 배경화면, 업데이트(1.24, 버전 줄 자리).
 *
 * 스위치 값은 Features(prefs "duo")에 쓰기만 한다. 서비스는 같은 프로세스에서 prefs 변경 알림을 받아 바로 따라간다.
 * 이 화면도 prefs 변경을 듣고 있어서, 타일·패널·dump 로 바뀐 값(회전 모드 포함)을 열려 있는 동안 따라 보여 준다.
 */
public class SettingsActivity extends Activity implements SharedPreferences.OnSharedPreferenceChangeListener {
    static final int[][] FEATURE_TEXT = {
            {R.string.feat_gestures_title, R.string.feat_gestures_desc},
            {R.string.feat_recents_panel_title, R.string.feat_recents_panel_desc},
            {R.string.feat_rotation_title, R.string.feat_rotation_desc},
            {R.string.feat_auto_heal_title, R.string.feat_auto_heal_desc},
            {R.string.feat_pip_close_title, R.string.feat_pip_close_desc},
            {R.string.feat_dual_top_title, R.string.feat_dual_top_desc},
    };

    SharedPreferences sp;
    TextView serviceState, serviceHelp;
    final Switch[] featureSwitches = new Switch[Features.KEYS.length];
    static final String[] ROTATION_MODES = {
            SwipeHomeService.MODE_AUTO, SwipeHomeService.MODE_LANDSCAPE, SwipeHomeService.MODE_PORTRAIT};
    RadioGroup rotationGroup;
    final RadioButton[] rotationButtons = new RadioButton[ROTATION_MODES.length];
    /** 화면을 값에 맞추는 중(이때 스위치 리스너는 아무것도 쓰지 않는다). */
    boolean updating;

    // ---- 업데이트 항목 (Updater)
    /** 이 extra 가 있으면 업데이트 항목으로 스크롤(패널의 "새 버전" 표시). "install" 이면 업데이트 버튼을 누른 것처럼(dump update install). */
    static final String EXTRA_UPDATE = "org.duo.swipehome.extra.UPDATE";
    ScrollView scroll;
    LinearLayout updateSection;
    TextView updStatus, updNotes, updResult;
    Button updCheck, updInstall;
    Switch updAuto;
    final Runnable updListener = this::refreshUpdate;

    final Handler handler = new Handler(Looper.getMainLooper());
    final ContentObserver a11yObserver = new ContentObserver(handler) {
        @Override public void onChange(boolean selfChange) { refreshService(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = Features.prefs(this);
        int pad = dp(20);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(pad, dp(12), pad, pad);

        // 1) 접근성 서비스
        serviceState = new TextView(this);
        serviceState.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        col.addView(serviceState, matchWrap());

        serviceHelp = new TextView(this);
        serviceHelp.setText(R.string.settings_service_help);
        serviceHelp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        serviceHelp.setLineSpacing(0, 1.15f);
        serviceHelp.setAlpha(0.8f);
        LinearLayout.LayoutParams hlp = matchWrap();
        hlp.topMargin = dp(6);
        col.addView(serviceHelp, hlp);

        Button openA11y = new Button(this);
        openA11y.setText(R.string.settings_open_accessibility);
        openA11y.setAllCaps(false);   // 테마 기본값이 대문자라 "Duo" 가 "DUO" 로 보였다
        openA11y.setOnClickListener(v -> open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), 0));
        LinearLayout.LayoutParams alp = wrapWrap();
        alp.topMargin = dp(8);
        col.addView(openA11y, alp);

        // 2) 기능 스위치
        col.addView(header(R.string.settings_features_header));
        for (int i = 0; i < Features.KEYS.length; i++) {
            final String key = Features.KEYS[i];
            Switch sw = addSwitch(col, FEATURE_TEXT[i][0], FEATURE_TEXT[i][1]);
            sw.setOnCheckedChangeListener((CompoundButton v, boolean on) -> {
                if (!updating) Features.set(this, key, on);
            });
            featureSwitches[i] = sw;
        }

        // 3) 회전 모드 (타일·패널 버튼과 같은 상태. 서비스가 꺼져 있거나, 강제 세로인데 레트로이드 '강제 가로'가 켜져 있으면 거부)
        TextView rmTitle = new TextView(this);
        rmTitle.setText(R.string.rotation_mode_title);
        rmTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        LinearLayout.LayoutParams rtlp = matchWrap();
        rtlp.topMargin = dp(18);
        col.addView(rmTitle, rtlp);
        TextView rmDesc = new TextView(this);
        rmDesc.setText(R.string.rotation_mode_desc);
        rmDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        rmDesc.setAlpha(0.7f);
        rmDesc.setPadding(0, 0, dp(64), 0);
        col.addView(rmDesc, matchWrap());
        rotationGroup = new RadioGroup(this);
        rotationGroup.setOrientation(RadioGroup.VERTICAL);
        for (int i = 0; i < ROTATION_MODES.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(View.generateViewId());
            rb.setText(SwipeHomeService.rotationModeLabel(this, ROTATION_MODES[i]));
            rb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            rb.setMinHeight(dp(44));
            rotationGroup.addView(rb, matchWrap());
            rotationButtons[i] = rb;
        }
        rotationGroup.setOnCheckedChangeListener((RadioGroup g, int id) -> {
            if (updating) return;
            String mode = null;
            for (int i = 0; i < ROTATION_MODES.length; i++) if (rotationButtons[i].getId() == id) mode = ROTATION_MODES[i];
            if (mode == null) return;
            SwipeHomeService s = SwipeHomeService.instance;
            String refused = s == null ? getString(R.string.enable_service_first) : s.setRotationMode(mode, "settings");
            if (refused != null) {
                Toast.makeText(getApplicationContext(), refused, Toast.LENGTH_LONG).show();
                refreshSwitches();
            }
        });
        LinearLayout.LayoutParams rglp = matchWrap();
        rglp.topMargin = dp(4);
        col.addView(rotationGroup, rglp);

        // 4) 배경화면
        Button wp = new Button(this);
        wp.setText(R.string.settings_wallpaper_button);
        wp.setAllCaps(false);
        wp.setOnClickListener(v -> open(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                        .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                                new ComponentName(this, DuoWallpaperService.class)),
                R.string.settings_wallpaper_unavailable));
        LinearLayout.LayoutParams wlp = wrapWrap();
        wlp.topMargin = dp(24);
        col.addView(wp, wlp);

        // 5) 업데이트 (버전 줄 자리)
        buildUpdateSection(col);

        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        setContentView(sv);
        scroll = sv;
        Updater.onAppStart(this);
        // 다시 만들어질 때(회전 등)는 처음 인텐트의 extra 가 그대로 오므로 처음 한 번만
        if (b == null) {
            handleUpdateIntent(getIntent());
        } else {
            // 다시 만들어짐(다른 화면으로 옮겨짐·회전): 아직 못 한 요청은 한 번만 이어서 한다.
            pendingUpdate = b.getString(STATE_PENDING);
            updateScrolledAt = b.getLong(STATE_SCROLLED_AT, 0);
            if (pendingUpdate == null && SystemClock.uptimeMillis() - updateScrolledAt < RESCROLL_MS) {
                // 요청은 이미 했지만 그 직후 다시 만들어져 스크롤 위치를 잃은 경우: 스크롤만 다시(설치는 다시 안 함)
                scroll.post(this::scrollToUpdate);
            }
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleUpdateIntent(intent);
    }

    // ---- 업데이트 항목 요청(패널 "새 버전" 표시 = update, dump update install = install)
    //   이미 다른 화면에 떠 있던 설정 화면은 onNewIntent 로 요청을 받은 직후 새 화면으로 옮겨지며 다시 만들어진다.
    //   다시 만들 때는 처음 인텐트를 쓰므로 extra 가 없다(1.25 기기 확인: 스크롤 안 됨) → 요청을 필드에 들고 저장 상태로 넘겨,
    //   자리 잡은 뒤 한 번만 실행하고 지운다. 회전 등으로 나중에 다시 만들어져도 되풀이하지 않는다.
    static final String STATE_PENDING = "pending_update", STATE_SCROLLED_AT = "update_scrolled_at";
    static final long PENDING_DELAY_MS = 250, RESCROLL_MS = 2000;
    String pendingUpdate;
    long updateScrolledAt;
    final Runnable runPending = this::runPendingUpdate;

    void handleUpdateIntent(Intent i) {
        String what = i != null ? i.getStringExtra(EXTRA_UPDATE) : null;
        if (what == null) return;
        i.removeExtra(EXTRA_UPDATE);
        pendingUpdate = what;
        schedulePending();
    }

    void schedulePending() {
        handler.removeCallbacks(runPending);
        handler.postDelayed(runPending, PENDING_DELAY_MS);
    }

    void runPendingUpdate() {
        String what = pendingUpdate;
        if (what == null || isFinishing()) return;
        pendingUpdate = null;
        scrollToUpdate();
        updateScrolledAt = SystemClock.uptimeMillis();
        Updater.log("settings request " + what + " done");
        if ("install".equals(what)) onUpdateClicked();
    }

    void scrollToUpdate() {
        if (scroll != null && updateSection != null) scroll.smoothScrollTo(0, Math.max(0, updateSection.getTop() - dp(8)));
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString(STATE_PENDING, pendingUpdate);
        out.putLong(STATE_SCROLLED_AT, updateScrolledAt);
    }

    @Override
    protected void onStart() {
        super.onStart();
        sp.registerOnSharedPreferenceChangeListener(this);
        getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, a11yObserver);
        refreshService();
        refreshSwitches();
        Updater.listeners.add(updListener);
        refreshUpdate();
        Updater.autoCheck(this, Updater.AUTO_SETTINGS_MS, "settings");
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 접근성 설정에서 돌아왔을 때 (서비스 연결은 설정 값보다 조금 늦을 수 있다)
        refreshService();
        handler.postDelayed(this::refreshService, 500);
        if (pendingUpdate != null) schedulePending();   // onStop 이 예약을 지웠을 수 있다
        if (getDisplay() != null) Updater.uiDisplay = getDisplay().getDisplayId();
        // '이 출처에서 설치 허용' 화면에서 돌아옴: 켜졌으면 이어서, 아니면 그 사유를 남긴다
        if (Updater.awaitingPermission) {
            Updater.awaitingPermission = false;
            if (Updater.canInstall(this)) {
                Updater.log("install permission granted, continuing");
                Updater.downloadAndInstall(this, "settings (after permission)");
            } else {
                Updater.setResult(this, "no_permission", null, "still not allowed after settings");
            }
        }
    }

    @Override
    protected void onStop() {
        sp.unregisterOnSharedPreferenceChangeListener(this);
        getContentResolver().unregisterContentObserver(a11yObserver);
        handler.removeCallbacksAndMessages(null);
        Updater.listeners.remove(updListener);
        super.onStop();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (key != null && key.startsWith("update_")) {
            refreshUpdate();
            return;
        }
        refreshSwitches();
        refreshUpdate();
    }

    // ------------------------------------------------------------------ 업데이트 항목

    void buildUpdateSection(LinearLayout col) {
        updateSection = new LinearLayout(this);
        updateSection.setOrientation(LinearLayout.VERTICAL);
        updateSection.addView(header(R.string.settings_update_header));

        TextView ver = new TextView(this);
        ver.setText(versionText());
        ver.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        updateSection.addView(ver, matchWrap());

        updStatus = new TextView(this);
        updStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        updStatus.setLineSpacing(0, 1.15f);
        LinearLayout.LayoutParams slp = matchWrap();
        slp.topMargin = dp(4);
        updateSection.addView(updStatus, slp);

        updResult = new TextView(this);
        updResult.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        updResult.setTextColor(0xFFFFB74D);
        LinearLayout.LayoutParams rlp = matchWrap();
        rlp.topMargin = dp(6);
        updateSection.addView(updResult, rlp);

        updNotes = new TextView(this);
        updNotes.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        updNotes.setAlpha(0.8f);
        updNotes.setLineSpacing(0, 1.1f);
        updNotes.setMaxLines(8);   // 버튼이 화면 밖으로 밀리지 않게(전체는 '릴리즈 페이지 열기')
        updNotes.setEllipsize(android.text.TextUtils.TruncateAt.END);
        int p = dp(10);
        updNotes.setPadding(p, p, p, p);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x14FFFFFF);
        bg.setCornerRadius(dp(6));
        updNotes.setBackground(bg);
        LinearLayout.LayoutParams nlp = matchWrap();
        nlp.topMargin = dp(8);
        updateSection.addView(updNotes, nlp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        updCheck = new Button(this);
        updCheck.setText(R.string.update_check_now);
        updCheck.setAllCaps(false);
        updCheck.setOnClickListener(v -> Updater.check(this, null, "button"));
        row.addView(updCheck, wrapWrap());
        updInstall = new Button(this);
        updInstall.setText(R.string.update_install);
        updInstall.setAllCaps(false);
        updInstall.setOnClickListener(v -> onUpdateClicked());
        LinearLayout.LayoutParams ilp = wrapWrap();
        ilp.leftMargin = dp(8);
        row.addView(updInstall, ilp);
        LinearLayout.LayoutParams rowlp = matchWrap();
        rowlp.topMargin = dp(8);
        updateSection.addView(row, rowlp);

        Button page = new Button(this);
        page.setText(R.string.update_open_page);
        page.setAllCaps(false);
        page.setOnClickListener(v -> {
            String url = sp.getString(Updater.K_HTML, "");
            if (url.isEmpty() || !Updater.available(this)) url = Updater.RELEASES_PAGE;
            open(new Intent(Intent.ACTION_VIEW, Uri.parse(url)), R.string.update_page_unavailable);
        });
        updateSection.addView(page, wrapWrap());

        updAuto = addSwitch(updateSection, R.string.update_auto_title, R.string.update_auto_desc);
        updAuto.setOnCheckedChangeListener((CompoundButton v, boolean on) -> {
            if (!updating) {
                sp.edit().putBoolean(Updater.K_AUTO, on).apply();
                Updater.log("auto check " + (on ? "on" : "off") + " (settings)");
            }
        });

        LinearLayout.LayoutParams ulp = matchWrap();
        ulp.topMargin = dp(8);
        col.addView(updateSection, ulp);
    }

    void refreshUpdate() {
        if (updStatus == null) return;
        boolean busy = Updater.busy != null;
        boolean avail = Updater.available(this);
        updStatus.setText(Updater.statusText(this));
        String res = busy ? null : Updater.resultText(this);
        updResult.setText(res == null ? "" : res);
        updResult.setVisibility(res == null ? View.GONE : View.VISIBLE);
        String notes = sp.getString(Updater.K_NOTES, "");
        if (avail && !notes.isEmpty()) {
            updNotes.setText(getString(R.string.update_notes_title, Updater.stripV(Updater.latestTag(this))) + "\n\n" + notes);
            updNotes.setVisibility(View.VISIBLE);
        } else {
            updNotes.setVisibility(View.GONE);
        }
        updCheck.setEnabled(!busy);
        updInstall.setVisibility(avail ? View.VISIBLE : View.GONE);
        updInstall.setEnabled(!busy && !sp.getString(Updater.K_APK_URL, "").isEmpty());
        updating = true;
        updAuto.setChecked(Updater.autoEnabled(this));
        updating = false;
    }

    /** "업데이트" 버튼: '이 출처에서 설치 허용'이 꺼져 있으면 그 화면으로 보내고, 돌아오면(onResume) 이어서 한다. */
    void onUpdateClicked() {
        if (!Updater.available(this)) {
            Updater.log("install (settings): no new version");
            return;
        }
        if (!Updater.canInstall(this)) {
            Updater.log("install permission off -> opening 'install unknown apps' settings");
            Updater.awaitingPermission = true;
            Toast.makeText(getApplicationContext(), R.string.update_permission_hint, Toast.LENGTH_LONG).show();
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            } catch (ActivityNotFoundException | SecurityException e) {
                Updater.awaitingPermission = false;
                Updater.setResult(this, "no_permission", null, e.toString());
            }
            return;
        }
        Updater.downloadAndInstall(this, "settings");
    }

    void refreshSwitches() {
        updating = true;
        for (int i = 0; i < Features.KEYS.length; i++) {
            featureSwitches[i].setChecked(sp.getBoolean(Features.KEYS[i], Features.defaultOf(Features.KEYS[i])));
        }
        String mode = SwipeHomeService.rotationMode(this);
        for (int i = 0; i < ROTATION_MODES.length; i++) {
            if (ROTATION_MODES[i].equals(mode)) rotationGroup.check(rotationButtons[i].getId());
        }
        updating = false;
    }

    void refreshService() {
        boolean on = serviceEnabled(this);
        serviceState.setText(on ? R.string.settings_service_on : R.string.settings_service_off);
        serviceHelp.setVisibility(on ? View.GONE : View.VISIBLE);
    }

    /** 접근성 설정에 이 서비스가 켜져 있거나, 이미 연결돼 있으면 true. */
    static boolean serviceEnabled(Context c) {
        if (SwipeHomeService.instance != null) return true;
        String v = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (v == null || v.isEmpty()) return false;
        ComponentName me = new ComponentName(c, SwipeHomeService.class);
        for (String s : v.split(":")) {
            if (me.equals(ComponentName.unflattenFromString(s))) return true;
        }
        return false;
    }

    String versionText() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return getString(R.string.update_current, pi.versionName, (int) pi.getLongVersionCode());
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    void open(Intent i, int failMsg) {
        try {
            startActivity(i);
        } catch (ActivityNotFoundException | SecurityException e) {
            if (failMsg != 0) Toast.makeText(this, failMsg, Toast.LENGTH_LONG).show();
        }
    }

    Switch addSwitch(LinearLayout col, int title, int desc) {
        Switch sw = new Switch(this);
        sw.setText(title);
        sw.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        sw.setMinHeight(dp(48));
        LinearLayout.LayoutParams slp = matchWrap();
        slp.topMargin = dp(10);
        col.addView(sw, slp);
        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        d.setAlpha(0.7f);
        d.setPadding(0, 0, dp(64), 0);
        col.addView(d, matchWrap());
        return sw;
    }

    TextView header(int text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setAllCaps(true);
        t.setAlpha(0.6f);
        t.setPadding(0, dp(28), 0, dp(2));
        t.setLayoutParams(matchWrap());
        return t;
    }

    LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
