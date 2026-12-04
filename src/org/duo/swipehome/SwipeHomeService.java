package org.duo.swipehome;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.ActivityOptions;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.database.ContentObserver;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.display.DisplayManager;
import android.provider.Settings;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.SparseArray;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.List;

/**
 * 보조 화면(display 0 이 아닌 화면) 아래쪽에 얇은 띠를 붙이고,
 * 띠에서 위로 쓸어올리면 그 화면의 홈(SECONDARY_HOME)을 띄운다.
 */
public class SwipeHomeService extends AccessibilityService {
    static final String TAG = "DuoSwipe";

    // ---- 기능 스위치 (1.22, Features 참고). 메인 스레드에서만 읽고 쓴다. prefs 가 바뀌면 바로 다시 읽는다.
    //
    //   gestures      아래 화면 아래쪽 띠와 홈 핸들. 끄면 띠 창을 뗀다(회전 요구가 필요하면 1px 창 DuoOrient-N 이 대신 한다).
    //   recentsPanel  아래 화면 띠의 '쓸고 멈춤'과 '아래 화면이 홈일 때 빠른 쓸기'가 아래 화면에 우리 '최근 앱'
    //                 패널(RecentsPanel)을 띄운다. 끄면 위 화면 시스템 최근 앱(GLOBAL_ACTION_RECENTS).
    //   rotation      아래 화면은 위 화면(display 0)의 실제 회전과 같은 방향으로 맞추고(띠 창의 screenOrientation),
    //                 위 화면은 전체 화면(몰입) 앱이 아닐 때 센서를 따라 돌린다(1px 감시 창의 FULL_SENSOR).
    //                 홈뿐 아니라 일반 앱에서도 계속 요구해서, 홈으로 돌아올 때 런처가 잠깐 가로로 돌리는 일이 없다.
    //                 전체 화면 앱(게임·전체 화면 영상)에서는 요구를 풀어 앱이 정한 방향을 따른다.
    //                 끄면 우리 창은 방향을 요구하지 않는다. 회전 모드가 강제 가로·세로면 이 스위치와 상관없이 그 방향으로 맞춘다.
    //   autoHeal      위 화면 내비 바가 '숨김 → 보임'으로 바뀔 때 굳은 띠 풀기를 자동으로 한 번 실행. 끄면 dump heal(시험용)로만.
    //   pipClose      아래 화면(display 0 이 아닌 화면)에 PIP 창이 보이면 그 오른쪽 위 모서리 안쪽에 작은 ✕ 버튼을 붙인다.
    //                 이 펌웨어는 PIP 터치 처리(WMShell PipTouchHandler / pip_input_consumer / pip-resize 제스처 모니터)가
    //                 기본 화면에만 붙어서, 아래 화면 PIP 는 눌러도 메뉴가 안 뜨고 닫을 수 없다.
    boolean featGestures = true;
    boolean featRecentsPanel = true;
    boolean featRotation;
    boolean featAutoHeal;
    boolean featPipClose;
    /** 1.26 두 화면 앱은 위 화면에서 열기(선택 기능, 기본 꺼짐). DualApps 참고. */
    boolean featDualTop;

    /** prefs 가 이 리스너를 약하게 잡으므로 필드로 붙들어 둔다. 알림은 메인 스레드로 온다. */
    final android.content.SharedPreferences.OnSharedPreferenceChangeListener featListener = (sp, key) -> {
        if (key != null && Features.isKey(key)) onFeatureChanged(key);
        if (key == null || key.startsWith("update_")) refreshUpdateBadges();
        if (PREF_HOLD_MS.equals(key) || PREF_HOLD_SLOP_DP.equals(key) || PREF_LONG_DP.equals(key) || key == null
                || PREF_DUAL_THIN_DP.equals(key) || PREF_DUAL_REVEAL_DP.equals(key) || PREF_DUAL_SHOW_MS.equals(key)) {
            readGesture();
            L("gesture changed: " + gestureSummary());
        }
    };

    void readFeatures() {
        android.content.SharedPreferences sp = Features.prefs(this);
        featGestures = sp.getBoolean(Features.GESTURES, Features.defaultOf(Features.GESTURES));
        featRecentsPanel = sp.getBoolean(Features.RECENTS_PANEL, Features.defaultOf(Features.RECENTS_PANEL));
        featRotation = sp.getBoolean(Features.ROTATION, Features.defaultOf(Features.ROTATION));
        featAutoHeal = sp.getBoolean(Features.AUTO_HEAL, Features.defaultOf(Features.AUTO_HEAL));
        featPipClose = sp.getBoolean(Features.PIP_CLOSE, Features.defaultOf(Features.PIP_CLOSE));
        featDualTop = sp.getBoolean(Features.DUAL_TOP, Features.defaultOf(Features.DUAL_TOP));
    }

    /** 업데이트 확인 결과가 바뀜: 패널 상태 줄의 "새 버전" 표시를 맞춘다(열려 있든 대기 중이든). */
    void refreshUpdateBadges() {
        for (int i = 0; i < strips.size(); i++) {
            Strip st = strips.valueAt(i);
            if (st.panel != null && st.panel.status != null) st.panel.status.updateBadge();
        }
    }

    /**
     * 설정 화면을 그 화면에 열고 업데이트 항목으로 스크롤한다. what = "update"(보이기만) 또는 "install"(업데이트 버튼과 같은 동작).
     * 실행 아이콘과 같은 인텐트(+ CLEAR_TOP|SINGLE_TOP)라서 이미 떠 있는 설정 화면은 그 태스크째 이 화면으로 오고 onNewIntent 를 받는다.
     */
    void openSettingsUpdate(int displayId, String what) {
        Intent i = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (i == null) i = new Intent(this, SettingsActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra(SettingsActivity.EXTRA_UPDATE, what);
        ActivityOptions o = ActivityOptions.makeBasic();
        o.setLaunchDisplayId(displayId);
        try {
            startActivity(i, o.toBundle());
            L("settings (" + what + ") opened on d" + displayId);
        } catch (RuntimeException e) {
            L("W settings (" + what + ") open failed: " + e);
        }
    }

    /** 스위치 하나가 바뀜: 다시 읽고 창·방향 요구·예약 작업을 지금 값에 맞춘다(모두 멱등). */
    void onFeatureChanged(String key) {
        if (!connected) return;
        readFeatures();
        L("feature " + key + " changed: " + Features.summary(this));
        if (!featAutoHeal && healer != null) handler.removeCallbacks(healer.autoRun);
        if (!featDualTop) dualApps.cancelPending("feature off");
        for (int i = 0; i < strips.size(); i++) {
            Strip st = strips.valueAt(i);
            if (!featPipClose) st.removePipButton();
            if (!featRecentsPanel && st.panel != null) st.panel.removeNow("feature off");
        }
        applyAllStrips();   // 띠 창 붙이기/떼기, 1px 방향 창, 두 화면 방향 요구
        scheduleEval();     // PIP 버튼 등 창 목록 기반 상태를 다시 평가
    }

    /** 패널 배치: true = 가운데를 비우고 좌우 가장자리에 몰기(1.14, 엄지 닿는 곳), false = 한 덩어리 격자(1.13). */
    static final boolean PANEL_SIDE_LAYOUT = true;

    /**
     * 아래 화면 앞 앱이 같은 창 안에서 전체 화면으로 바뀌는 것(영상 앱의 전체 화면 버튼 등)은 창 변경 이벤트가 없다.
     * 그래서 아래 화면 앞 앱이 홈이 아닐 때만 이 간격으로 내비 바 상태를 다시 읽는다(1.15). 0 이면 끔(창 변경 때만 읽음).
     */
    static final long PILL_FULLSCREEN_RECHECK_MS = 2000;

    static final int RECENT_MAX = 24;
    static final String PREF_RECENT = "recent_pkgs";
    static final int PIP_BTN_DP = 36;
    static final int PIP_BTN_MARGIN_DP = 6;

    // ---- 회전 모드 (1.23): 자동 → 강제 가로 → 강제 세로. 1.8~1.22 의 '강제 세로' 토글을 넓힌 것.
    //   조작하는 곳(패널 버튼, 빠른 설정 타일 ForcePortraitTileService, 설정 화면, dump)은 모두 prefs 의 rotation_mode 를 쓴다.
    //   강제 모드는 우리 오버레이 창의 방향 요구로 위 화면을 고정하고(1px 감시 창), 아래 화면은 위 화면 회전을 따른다.
    //   회전 통일 스위치와 상관없이 적용된다.
    static final String PREFS = Features.PREFS;
    static final String PREF_ROT_MODE = "rotation_mode";
    static final String MODE_AUTO = "auto";
    static final String MODE_LANDSCAPE = "landscape";
    static final String MODE_PORTRAIT = "portrait";
    /** 1.22 까지의 강제 세로 켜짐 여부(옮겨 오기용, 이후에도 강제 세로 여부와 같게 써 둔다). */
    static final String PREF_FP_ON = "force_portrait_on";
    /** 강제 세로 방향(PORTRAIT / REVERSE_PORTRAIT). 강제 세로로 바꾸는 순간의 자세로 정한다. */
    static final String PREF_FP_ORIENT = "force_portrait_orient";

    static boolean isRotationMode(String m) {
        return MODE_AUTO.equals(m) || MODE_LANDSCAPE.equals(m) || MODE_PORTRAIT.equals(m);
    }

    /** 저장된 회전 모드. 키가 없으면 force_portrait_on 에서 옮겨 온다(Features.migrateRotationMode). */
    static String rotationMode(Context c) {
        android.content.SharedPreferences sp = Features.prefs(c);
        String m = sp.getString(PREF_ROT_MODE, MODE_AUTO);
        return isRotationMode(m) ? m : MODE_AUTO;
    }

    /** 회전 모드가 강제하는 위 화면 방향. 자동이면 -100. */
    static int forcedOrientation(Context c) {
        String m = rotationMode(c);
        if (MODE_LANDSCAPE.equals(m)) return ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
        if (MODE_PORTRAIT.equals(m)) {
            return Features.prefs(c).getInt(PREF_FP_ORIENT, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        }
        return -100;
    }

    /** 레트로이드 자체 '강제 가로'(Settings.System force_landscape) 값. */
    int retroidForceLandscape() {
        return Settings.System.getInt(getContentResolver(), "force_landscape", 0);
    }

    /**
     * 회전 모드를 바꾼다. 강제 세로는 레트로이드 '강제 가로'가 켜져 있으면 거부(두 요구가 부딪힌다).
     * 강제 가로·자동은 늘 허용. 강제 세로 방향은 바꾸는 순간 자세로: 센서 2(반대로 세움) → REVERSE_PORTRAIT, 그 밖 → PORTRAIT.
     * 반환: 사용자에게 보일 거부 사유, 성공이면 null.
     */
    String setRotationMode(String mode, String why) {
        if (!isRotationMode(mode)) return null;
        android.content.SharedPreferences.Editor e = Features.prefs(this).edit();
        if (MODE_PORTRAIT.equals(mode)) {
            int fl = retroidForceLandscape();
            if (fl != 0) {
                L("rotation mode portrait refused: force_landscape=" + fl + " (" + why + ")");
                return getString(R.string.force_landscape_first);
            }
            int orient = posture.sensorValue == 2
                    ? ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
            e.putInt(PREF_FP_ORIENT, orient);
        }
        e.putString(PREF_ROT_MODE, mode).putBoolean(PREF_FP_ON, MODE_PORTRAIT.equals(mode)).apply();
        forcedOrient = forcedOrientation(this);
        L("rotation mode " + mode + " -> " + (forcedOrient == -100 ? "no forced orientation" : orientationName(forcedOrient))
                + " sensor=" + posture.sensorValue + " (" + why + ")");
        if (healer != null) healer.applyHomeRotation();
        applyAllStrips();
        try {
            android.service.quicksettings.TileService.requestListeningState(this,
                    new ComponentName(this, ForcePortraitTileService.class));
        } catch (RuntimeException ignored) { }
        refreshPanels();
        handleFix.onRotationModeChanged(why);   // 1.24: 회전이 자리 잡은 뒤 보조 핸들 정리(위 화면이 홈이면 바로, 아니면 보류)
        return null;
    }

    /**
     * 다음 모드로: 자동 → 강제 가로 → 강제 세로 → 자동. 레트로이드 '강제 가로'가 켜져 있으면 강제 세로를 건너뛰고 자동으로.
     * 반환: 사용자에게 보일 안내(건너뜀·거부), 없으면 null.
     */
    String cycleRotationMode(String why) {
        String cur = rotationMode(this);
        String next = MODE_AUTO.equals(cur) ? MODE_LANDSCAPE : MODE_LANDSCAPE.equals(cur) ? MODE_PORTRAIT : MODE_AUTO;
        if (MODE_PORTRAIT.equals(next) && retroidForceLandscape() != 0) {
            L("rotation mode cycle: skip portrait (force_landscape on) (" + why + ")");
            String r = setRotationMode(MODE_AUTO, why);
            return r != null ? r : getString(R.string.rotation_skip_portrait);
        }
        return setRotationMode(next, why);
    }

    /** 모드 이름(화면 표시용). */
    static String rotationModeLabel(Context c, String mode) {
        return c.getString(MODE_LANDSCAPE.equals(mode) ? R.string.rotation_landscape
                : MODE_PORTRAIT.equals(mode) ? R.string.rotation_portrait : R.string.rotation_auto);
    }

    /** 1.24 화면 맞바꾸기 (패널 가운데 카드, dump panel swap). */
    final ScreenSwap screenSwap = new ScreenSwap(this);
    /** 1.26 두 화면을 쓰는 앱 기억(DualApps). */
    final DualApps dualApps = new DualApps(this);
    /** 1.24 회전 뒤 남는 시스템 보조 핸들 정리 (dump handlefix). */
    final HandleFix handleFix = new HandleFix(this);

    /** 지금 적용 중인 강제 방향(-100 = 자동). 메인 스레드. */
    int forcedOrient = -100;

    /** 시험용: am broadcast -a org.duo.swipehome.DEBUG_POSTURE --ei sensor 0~3 (-1 해제). DUMP 권한(셸)만 보낼 수 있음. */
    static final String ACTION_DEBUG_POSTURE = "org.duo.swipehome.DEBUG_POSTURE";

    static final int STRIP_DP = 20;
    /** 새 창이 그려진 뒤 옛 창을 떼기까지의 여유와, 그려짐을 못 받았을 때의 최대 대기(1.23). */
    static final long DRAWN_SETTLE_MS = 150;
    static final long DRAWN_FALLBACK_MS = 1000;
    static final int PILL_W_DP = 100;
    static final int PILL_H_DP = 4;
    static final int SWIPE_DP = 48;
    static final long TAP_MAX_MS = 300;
    static final long EVAL_DEBOUNCE_MS = 300;
    // ---- 쓸고 멈춤 → 최근 앱 (1.24): 48dp 넘게 쓸어올린 뒤, 기준점에서 holdSlopDp 안에 holdMs 동안 머물면 '최근 앱'
    //   (손을 떼면 '홈'). 기준점에서 holdSlopDp 넘게 벗어나면 기준점을 옮기고 타이머를 다시 잰다.
    //   1.23 까지는 250ms / touchSlop(약 8dp)이라 손가락을 거의 완전히 멈춘 채 오래 버텨야 했다.
    //   값은 prefs duo 의 gesture_hold_ms / gesture_hold_slop_dp (없으면 기본값). 바뀌면 바로 반영(featListener).
    static final String PREF_HOLD_MS = "gesture_hold_ms";
    static final String PREF_HOLD_SLOP_DP = "gesture_hold_slop_dp";
    static final int HOLD_MS_DEFAULT = 120, HOLD_MS_MIN = 60, HOLD_MS_MAX = 600;
    static final int HOLD_SLOP_DP_DEFAULT = 12, HOLD_SLOP_DP_MIN = 4, HOLD_SLOP_DP_MAX = 40;
    // 길게 쓸어올림 → 최근 앱 (1.24): 쓸어올린 거리가 이 값 이상이 되는 순간(속도와 상관없이) 손을 떼기 전에 최근 앱.
    //   손을 뗄 때 아직 아무것도 안 했으면 떼는 순간의 거리로 한 번 더 본다(MOVE 표본이 드문 빠른 쓸기를 놓치지 않게).
    //   prefs gesture_long_dp, 0 이면 끔, 그 밖은 80~400.
    static final String PREF_LONG_DP = "gesture_long_dp";
    static final int LONG_DP_DEFAULT = 180, LONG_DP_MIN = 80, LONG_DP_MAX = 400;
    int holdMs = HOLD_MS_DEFAULT;
    int holdSlopDp = HOLD_SLOP_DP_DEFAULT;
    int longDp = LONG_DP_DEFAULT;

    // 두 단계 쓸기 (1.26): 같은 앱이 두 화면을 쓰는 동안(gameOff) 띠를 맨 아래 얇은 줄(THIN_DP)로 줄인다.
    //   그 줄에서 REVEAL_DP 이상 위로 쓸면 핸들만 나타나고(동작 없음) 띠가 평소 높이로 돌아간다. 핸들이 보이는 SHOW_MS 동안
    //   다시 쓸면 평소 제스처(길게·멈춤 = 패널, 짧게 = 두 화면 모두 홈). 줄에서 시작한 탭·드래그는 게임에 다시 주입한다.
    static final String PREF_DUAL_THIN_DP = "gesture_dual_thin_dp";
    static final String PREF_DUAL_REVEAL_DP = "gesture_dual_reveal_dp";
    static final String PREF_DUAL_SHOW_MS = "gesture_dual_show_ms";
    static final int DUAL_THIN_DP_DEFAULT = 6, DUAL_THIN_DP_MIN = 2, DUAL_THIN_DP_MAX = 20;
    static final int DUAL_REVEAL_DP_DEFAULT = 24, DUAL_REVEAL_DP_MIN = 8, DUAL_REVEAL_DP_MAX = 120;
    static final long DUAL_GUARD_MS = 300;
    static final int DUAL_SHOW_MS_DEFAULT = 2500, DUAL_SHOW_MS_MIN = 800, DUAL_SHOW_MS_MAX = 10000;
    int dualThinDp = DUAL_THIN_DP_DEFAULT;
    int dualRevealDp = DUAL_REVEAL_DP_DEFAULT;
    int dualShowMs = DUAL_SHOW_MS_DEFAULT;

    static int clampLong(int v) { return v <= 0 ? 0 : clamp(v, LONG_DP_MIN, LONG_DP_MAX); }

    static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    void readGesture() {
        android.content.SharedPreferences sp = Features.prefs(this);
        holdMs = clamp(sp.getInt(PREF_HOLD_MS, HOLD_MS_DEFAULT), HOLD_MS_MIN, HOLD_MS_MAX);
        holdSlopDp = clamp(sp.getInt(PREF_HOLD_SLOP_DP, HOLD_SLOP_DP_DEFAULT), HOLD_SLOP_DP_MIN, HOLD_SLOP_DP_MAX);
        longDp = clampLong(sp.getInt(PREF_LONG_DP, LONG_DP_DEFAULT));
        dualThinDp = clamp(sp.getInt(PREF_DUAL_THIN_DP, DUAL_THIN_DP_DEFAULT), DUAL_THIN_DP_MIN, DUAL_THIN_DP_MAX);
        dualRevealDp = clamp(sp.getInt(PREF_DUAL_REVEAL_DP, DUAL_REVEAL_DP_DEFAULT), DUAL_REVEAL_DP_MIN, DUAL_REVEAL_DP_MAX);
        dualShowMs = clamp(sp.getInt(PREF_DUAL_SHOW_MS, DUAL_SHOW_MS_DEFAULT), DUAL_SHOW_MS_MIN, DUAL_SHOW_MS_MAX);
        for (int i = 0; i < strips.size(); i++) strips.valueAt(i).apply();
    }

    String gestureSummary() {
        return "gesture holdMs=" + holdMs + " holdSlopDp=" + holdSlopDp + " longDp=" + longDp + (longDp == 0 ? "(off)" : "")
                + " (defaults " + HOLD_MS_DEFAULT + "/" + HOLD_SLOP_DP_DEFAULT + "/" + LONG_DP_DEFAULT + ", swipe " + SWIPE_DP + "dp)"
                + " dual thinDp=" + dualThinDp + " revealDp=" + dualRevealDp + " showMs=" + dualShowMs
                + " (defaults " + DUAL_THIN_DP_DEFAULT + "/" + DUAL_REVEAL_DP_DEFAULT + "/" + DUAL_SHOW_MS_DEFAULT + ")";
    }

    /** 지금 연결된 서비스(같은 프로세스의 설정 화면·타일이 씀). 메인 스레드에서만 읽고 쓴다. */
    static SwipeHomeService instance;

    final Handler handler = new Handler(Looper.getMainLooper());
    final SparseArray<Strip> strips = new SparseArray<>();
    DisplayManager displayManager;
    /** 위 화면(display 0)의 마지막 회전과 그것이 바뀐 시각. 회전 직후에는 몰입 판정을 미룬다. */
    int lastTopRotation = -1;
    long lastTopRotationChange;
    boolean connected;

    final Runnable evalRunnable = this::evaluateGameMode;
    NavHealer healer;

    // ------------------------------------------------------------------ 기록 (dumpsys 로 읽음)
    //   이 기기는 logcat 으로 앱 로그가 잘 안 보여서, 최근 기록을 메모리에 두고
    //   adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService 로 읽는다.
    final ArrayDeque<String> ring = new ArrayDeque<>();
    final SimpleDateFormat tsFmt = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);

    void L(String msg) {
        Log.i(TAG, msg);
        synchronized (ring) {
            ring.addLast(tsFmt.format(new Date()) + " " + msg);
            while (ring.size() > 80) ring.removeFirst();
        }
    }

    final DisplayManager.DisplayListener displayListener = new DisplayWatcher();

    final class DisplayWatcher implements DisplayManager.DisplayListener {
        @Override public void onDisplayAdded(int displayId) {
            L("display added " + displayId);
            maybeAttach(displayId);
            scheduleEval();
        }
        @Override public void onDisplayRemoved(int displayId) {
            L("display removed " + displayId);
            detach(displayId, "display removed");
        }
        @Override public void onDisplayChanged(int displayId) {
            // 회전 등은 WindowContext 가 따라가므로 없는 경우만 새로 만들고, 있으면 창 상태만 맞춘다
            // (띠 창 붙이기에 실패했던 경우 여기서 다시 시도된다).
            if (strips.get(displayId) == null) maybeAttach(displayId);
            else strips.get(displayId).syncWindows();
            Strip ps = strips.get(displayId);
            boolean hiddenNow = false;
            if (ps != null && ps.panel != null && ps.panel.showing && ps.panel.rotation() != ps.panel.shownRotation) {
                ps.panel.hideNow("rotation");   // 잔상이 남지 않게 바로 닫는다(회전 버튼으로 돈 경우 자리 잡은 뒤 다시 연다)
                hiddenNow = true;
            }
            onDisplayChangedForReopen(displayId, hiddenNow);
            if (displayId == Display.DEFAULT_DISPLAY) {
                int r = posture.topRotation();
                if (r != lastTopRotation) {
                    lastTopRotation = r;
                    lastTopRotationChange = SystemClock.uptimeMillis();
                }
                applyAllStrips();   // 아래 화면을 위 화면 회전에 맞춘다
            }
            scheduleEval();
        }
    }

    // ------------------------------------------------------------------ 수명주기

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        connected = true;
        // 기능 스위치와 회전 모드는 띠를 붙이기 전에 읽는다(어떤 창을 붙일지, 어느 방향을 요구할지가 여기서 정해진다).
        android.content.SharedPreferences sp = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String migrated = Features.migrate(sp);
        String rmMigrated = Features.migrateRotationMode(sp);   // Features.prefs() 를 부르기 전에(기록을 남기려고)
        if (migrated != null) L("prefs migrated (" + migrated + " install): " + Features.summary(this));
        if (rmMigrated != null) L("rotation mode migrated: " + rmMigrated);
        readFeatures();
        readGesture();
        sp.registerOnSharedPreferenceChangeListener(featListener);
        forcedOrient = forcedOrientation(this);
        displayManager = getSystemService(DisplayManager.class);
        displayManager.registerDisplayListener(displayListener, handler);
        for (Display d : displayManager.getDisplays()) {
            maybeAttach(d.getDisplayId());
        }
        scheduleEval();
        instance = this;
        healer = new NavHealer();
        healer.attachMonitor();
        posture.start();
        loadRecent();
        dualApps.load();
        Updater.onAppStart(this);
        if (forcedOrient != -100) L("rotation mode restored " + rotationMode(this) + " " + orientationName(forcedOrient));
        L("service connected, strips=" + strips.size() + " " + Features.summary(this));
    }


    /**
     * adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService [명령]
     *   명령 없음: 상태와 최근 기록
     *   heal: 풀기 동작 한 번 / h1: 임시 창 붙이고 내비 숨김 / h2: 쓸기만 / h3: 임시 창 떼기
     *   set <키> on|off: 기능 스위치 (키는 feat_gestures 등, feat_ 는 빼도 됨) / defaults: 새 설치 기본값 표
     */
    @Override
    protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        if (args != null && args.length > 0 && "defaults".equals(args[0])) {
            pw.println(Features.defaultsTable());
            return;
        }
        if (args != null && args.length > 0 && "a11y-nodes".equals(args[0])) {
            // 시험용: a11y-nodes <displayId> [max] — 런처 홈/최근 앱 화면 구별 기준을 정하려고
            HandleFix.dumpNodes(this, args.length > 1 ? Integer.parseInt(args[1]) : 0, args.length > 2 ? Integer.parseInt(args[2]) : 120, pw);
            return;
        }
        if (args != null && args.length > 0 && "a11y-windows".equals(args[0])) {
            HandleFix.dumpWindows(this, pw);   // 1.24 시험용: 보조 핸들이 접근성 창 목록에 잡히는지 보려고
            return;
        }
        if (args != null && args.length > 0 && "gesture".equals(args[0])) {
            // gesture hold <ms> | gesture slop <dp> | gesture long <dp> | gesture reset  (1.24, 최근 앱 판정 값)
            String sub = args.length > 1 ? args[1] : "";
            android.content.SharedPreferences.Editor e = Features.prefs(this).edit();
            try {
                if ("reset".equals(sub)) {
                    e.remove(PREF_HOLD_MS).remove(PREF_HOLD_SLOP_DP).remove(PREF_LONG_DP)
                            .remove(PREF_DUAL_THIN_DP).remove(PREF_DUAL_REVEAL_DP).remove(PREF_DUAL_SHOW_MS);
                } else if ("thin".equals(sub) && args.length > 2) {
                    e.putInt(PREF_DUAL_THIN_DP, clamp(Integer.parseInt(args[2]), DUAL_THIN_DP_MIN, DUAL_THIN_DP_MAX));
                } else if ("reveal".equals(sub) && args.length > 2) {
                    e.putInt(PREF_DUAL_REVEAL_DP, clamp(Integer.parseInt(args[2]), DUAL_REVEAL_DP_MIN, DUAL_REVEAL_DP_MAX));
                } else if ("show".equals(sub) && args.length > 2) {
                    e.putInt(PREF_DUAL_SHOW_MS, clamp(Integer.parseInt(args[2]), DUAL_SHOW_MS_MIN, DUAL_SHOW_MS_MAX));
                } else if ("hold".equals(sub) && args.length > 2) {
                    e.putInt(PREF_HOLD_MS, clamp(Integer.parseInt(args[2]), HOLD_MS_MIN, HOLD_MS_MAX));
                } else if ("long".equals(sub) && args.length > 2) {
                    e.putInt(PREF_LONG_DP, clampLong(Integer.parseInt(args[2])));
                } else if ("slop".equals(sub) && args.length > 2) {
                    e.putInt(PREF_HOLD_SLOP_DP, clamp(Integer.parseInt(args[2]), HOLD_SLOP_DP_MIN, HOLD_SLOP_DP_MAX));
                } else {
                    pw.println("usage: gesture hold <" + HOLD_MS_MIN + "-" + HOLD_MS_MAX + " ms> | gesture slop <"
                            + HOLD_SLOP_DP_MIN + "-" + HOLD_SLOP_DP_MAX + " dp> | gesture long <0 or "
                            + LONG_DP_MIN + "-" + LONG_DP_MAX + " dp> | gesture thin <" + DUAL_THIN_DP_MIN + "-" + DUAL_THIN_DP_MAX
                            + " dp> | gesture reveal <" + DUAL_REVEAL_DP_MIN + "-" + DUAL_REVEAL_DP_MAX + " dp> | gesture show <"
                            + DUAL_SHOW_MS_MIN + "-" + DUAL_SHOW_MS_MAX + " ms> | gesture reset");
                    return;
                }
            } catch (NumberFormatException ex) {
                pw.println("bad number: " + ex.getMessage());
                return;
            }
            e.commit();   // 변경 알림(featListener)은 메인 스레드로 와서 값을 다시 읽는다
            L("gesture " + sub + (args.length > 2 ? " " + args[2] : "") + " (dumpsys)");
            pw.println(gestureSummary());
            pw.println("gesture prefs hold=" + Features.prefs(this).getInt(PREF_HOLD_MS, HOLD_MS_DEFAULT)
                    + " slop=" + Features.prefs(this).getInt(PREF_HOLD_SLOP_DP, HOLD_SLOP_DP_DEFAULT)
                    + " long=" + Features.prefs(this).getInt(PREF_LONG_DP, LONG_DP_DEFAULT));
            return;
        }
        if (args != null && args.length > 0 && "dualapps".equals(args[0])) {
            // dualapps | dualapps clear  (1.26 두 화면 앱 기억)
            // dualapps add|remove <pkg> 는 시험용(보통 앱을 잠깐 두 화면 앱으로 취급해 맞바꾸기·패널·바로잡기 동작을 본다)
            if (args.length > 1 && "clear".equals(args[1])) handler.post(dualApps::clear);
            else if (args.length > 2 && "add".equals(args[1])) handler.post(() -> dualApps.remember(args[2]));
            else if (args.length > 2 && "remove".equals(args[1])) handler.post(() -> dualApps.remove(args[2]));
            else pw.println(dualApps.summary());
            return;
        }
        if (args != null && args.length > 0 && "update".equals(args[0])) {
            dumpUpdate(args, pw);
            return;
        }
        if (args != null && args.length > 0 && "set".equals(args[0])) {
            // prefs 쓰기는 스레드 안전하고, 변경 알림(featListener)은 메인 스레드로 온다.
            String key = args.length > 1 ? args[1] : "";
            if (!key.startsWith("feat_")) key = "feat_" + key;
            String v = args.length > 2 ? args[2] : "";
            if (!Features.isKey(key) || !("on".equals(v) || "off".equals(v))) {
                pw.println("usage: set <" + String.join("|", Features.KEYS) + "> on|off");
                return;
            }
            Features.set(this, key, "on".equals(v));
            L("set " + key + "=" + v + " (dumpsys)");
            pw.println("set " + key + "=" + v);
            pw.println("features " + Features.summary(this));
            return;
        }
        if (args != null && args.length > 0 && healer != null) {
            final String cmd = args[0];
            handler.post(() -> {
                if (healer == null) return;
                switch (cmd) {
                    case "heal": healer.heal("dumpsys"); break;
                    case "handlefix": handleFix.run(true, "dumpsys"); break;   // 위 화면에 앱이 있으면 끝난 뒤 되돌림
                    case "h1": healer.stepAttach(); break;
                    case "h2": healer.stepSwipe(); break;
                    case "h3": healer.stepRemove(); break;
                    case "pipact": {   // pipact <displayId> <actionId>: PIP 창 루트에 접근성 액션 실행 (시험용)
                        int d = Integer.parseInt(args[1]);
                        int act = Integer.parseInt(args[2]);
                        boolean ok = performPipAction(d, act);
                        L("pipact d" + d + " " + act + " -> " + ok);
                        break;
                    }
                    case "forceportrait": {   // 1.22 까지의 명령: on = portrait, off = (지금 portrait 일 때만) auto
                        boolean on = args.length > 1 && "on".equals(args[1]);
                        if (!on && !MODE_PORTRAIT.equals(rotationMode(this))) {
                            L("forceportrait off: mode is " + rotationMode(this) + ", nothing to do");
                            break;
                        }
                        String r = setRotationMode(on ? MODE_PORTRAIT : MODE_AUTO, "dumpsys");
                        if (r != null) L("forceportrait: " + r);
                        break;
                    }
                    case "rotmode": {   // rotmode auto|landscape|portrait|next
                        String m = args.length > 1 ? args[1] : "";
                        String r = "next".equals(m) ? cycleRotationMode("dumpsys")
                                : isRotationMode(m) ? setRotationMode(m, "dumpsys") : "usage: rotmode auto|landscape|portrait|next";
                        if (r != null) L("rotmode: " + r);
                        break;
                    }
                    case "panel": {   // panel show|hide|open <pkg>|focus-top|recents-top|rotation
                        Strip st = strips.size() > 0 ? strips.valueAt(0) : null;
                        String sub = args.length > 1 ? args[1] : "show";
                        if (st == null) { L("panel: no secondary display"); break; }
                        // 패널은 띠 창이 있고 패널 스위치가 켜져 있을 때만 연다. 아니면 다음 syncWindows 때 곧바로 닫혀 버린다.
                        if (("show".equals(sub) || "open".equals(sub)) && !(featGestures && featRecentsPanel && st.attached)) {
                            L("panel " + sub + ": panel disabled (recentsPanel=" + featRecentsPanel + " gestures=" + featGestures + ")");
                            break;
                        }
                        switch (sub) {
                            case "show": st.panel().show("dumpsys"); break;
                            case "hide": st.panel().hide("dumpsys"); break;
                            case "open": st.panel().show("dumpsys"); st.panel().open(args[2]); break;
                            case "focus-top": focusTopDisplay("dumpsys"); break;
                            case "recents-top": panelRecentsTop(); break;
                            case "recents-top-raw": L("recents-top-raw ok=" + performGlobalAction(GLOBAL_ACTION_RECENTS)); break;
                            case "rotation": case "force-portrait": panelCycleRotation(st.displayId); break;   // 패널 버튼과 같음(열려 있으면 돈 뒤 다시 엶)
                            case "swap": screenSwap.swap("dumpsys"); break;   // 1.24 패널 '위아래 바꾸기'와 같은 동작
                            case "labels-reset":   // 1.25 시험용: 처음 세 번 보여 주는 아이콘 라벨 횟수를 0 으로
                                Features.prefs(this).edit().remove(RecentsPanel.PREF_LABEL_INTRO).apply();
                                L("panel label intro count reset");
                                break;
                            case "seed": seedRecent(args.length > 2 ? Integer.parseInt(args[2]) : 8); break;
                            case "unseed": unseedRecent(); break;
                            default: L("panel: unknown " + sub);
                        }
                        break;
                    }
                    case "dualtest": {   // 1.26 시험용: dualtest <gapMs> — 아래 화면 맨 끝 나타내기 쓸기(150ms) 뒤 gapMs 지나 짧게 쓸기(150ms) 한 번에 주입
                        Strip st = strips.size() > 0 ? strips.valueAt(0) : null;
                        if (st == null) break;
                        long gap = args.length > 1 ? Long.parseLong(args[1]) : 150;
                        DisplayMetrics m = new DisplayMetrics();
                        displayManager.getDisplay(st.displayId).getRealMetrics(m);
                        float x = m.widthPixels / 2f, b = m.heightPixels;
                        Path p1 = new Path(); p1.moveTo(x, b - 3); p1.lineTo(x, b - 3 - 40 * st.density);
                        Path p2 = new Path(); p2.moveTo(x, b - 8); p2.lineTo(x, b - 8 - 80 * st.density);
                        GestureDescription g = new GestureDescription.Builder()
                                .addStroke(new GestureDescription.StrokeDescription(p1, 0, 150))
                                .addStroke(new GestureDescription.StrokeDescription(p2, 150 + gap, 150))
                                .setDisplayId(st.displayId).build();
                        L("dualtest gap=" + gap + "ms dispatched=" + dispatchGesture(g, null, handler));
                        break;
                    }
                    case "probe2": probeImmersive(args.length > 1 ? Integer.parseInt(args[1]) : 2); break;
                    case "posture":
                        posture.setOverride(args.length > 1 ? Integer.parseInt(args[1]) : -1);
                        break;
                    default: L("unknown dump cmd " + cmd);
                }
            });
            pw.println("posted " + cmd);
            return;
        }
        pw.println("DuoSwipe connected=" + connected + " strips=" + strips.size());
        pw.println("features " + Features.summary(this)
                + " (live: gestures=" + featGestures + " recentsPanel=" + featRecentsPanel + " rotation=" + featRotation
                + " autoHeal=" + featAutoHeal + " pipClose=" + featPipClose + " dualTop=" + featDualTop + ")");
        if (healer != null) healer.dumpState(pw);
        pw.println(gestureSummary());
        pw.println(Updater.summary(this));
        pw.println(dualApps.summary());
        pw.println(handleFix.status());
        pw.println("rotationMode=" + rotationMode(this) + " forced=" + (forcedOrient == -100 ? "-" : orientationName(forcedOrient))
                + " force_landscape=" + retroidForceLandscape());
        posture.dumpState(pw);
        volRemote.dumpState(pw);
        pw.println("recents panel=" + featRecentsPanel
                + " list(" + recentPkgs.size() + ")=" + recentPkgs);
        for (int i = 0; i < strips.size(); i++) {
            Strip st = strips.valueAt(i);
            pw.println("strip d" + st.displayId + " stripWindow=" + st.attached + " gameOff=" + st.gameOff + " pillHidden=" + st.pillHidden
                    + " (fullscreenFront=" + st.fullscreenFront + " navVisible=" + st.lastNavVisible + ")"
                    + " screenOrientation=" + (st.attached ? orientationName(st.lp.screenOrientation) : "-")
                    + " orientWindow=" + (st.orientView != null ? orientationName(st.orientLp.screenOrientation) : "none")
                    + " -> wanted " + orientationName(posture.secondaryOrientation()));
            pw.println("  panel PANEL_SIDE_LAYOUT=" + PANEL_SIDE_LAYOUT
                    + (st.panel != null ? " slots=" + st.panel.sideSlots + " cols/side=" + st.panel.sideCols + " rows=" + st.panel.sideRows : "")
                    + " seeded=" + seededPkgs.size());
            if (st.panel != null && st.panel.attached) pw.println("  panel buttons" + st.panel.buttonBounds());
            pw.println("  panel showing=" + (st.panel != null && st.panel.showing) + " attached=" + (st.panel != null && st.panel.attached)
                    + " focusTop=" + focusTopResult);
            pw.println("  swap " + screenSwap.state() + " busy=" + screenSwap.busy + " card=" + (st.panel != null ? st.panel.swapPlaced : "-")
                    + " last=" + screenSwap.lastResult);
            if (st.panel != null && st.panel.status != null) {
                pw.println("  panel status " + st.panel.status.lastText + " live=" + st.panel.status.live);
            }
            pw.println("  pip closeButton=" + featPipClose + " pkg=" + st.pipPkg + " bounds=" + st.pipBounds.toShortString()
                    + " button=" + (st.pipBtn != null ? (st.pipLp.x + "," + st.pipLp.y) : "none")
                    + " closing=" + st.pipClosing + " closes=" + st.pipCloses + " last=" + st.pipLastResult);
        }
        try {
            SparseArray<List<AccessibilityWindowInfo>> all = getWindowsOnAllDisplays();
            for (int i = 0; i < all.size(); i++) {
                for (AccessibilityWindowInfo w : all.valueAt(i)) {
                    android.graphics.Rect r = new android.graphics.Rect();
                    w.getBoundsInScreen(r);
                    pw.println(" win d" + all.keyAt(i) + " type=" + w.getType() + " title=" + w.getTitle() + " " + r.toShortString()
                            + (w.isInPictureInPictureMode() ? " PIP" : ""));
                    if (w.isInPictureInPictureMode()) {
                        AccessibilityNodeInfo root = w.getRoot();
                        if (root != null) {
                            StringBuilder sb = new StringBuilder();
                            for (AccessibilityNodeInfo.AccessibilityAction a : root.getActionList()) {
                                sb.append(' ').append(a.getId()).append('/').append(a.getLabel());
                            }
                            pw.println("   pip root pkg=" + root.getPackageName() + " actions:" + sb);
                        }
                    }
                }
            }
        } catch (RuntimeException e) { pw.println(" windows: " + e); }
        synchronized (ring) {
            for (String line : ring) pw.println("  " + line);
        }
    }

    /**
     * update check | check tag <태그> | force [any] | install | status | clear  (1.24 앱 내 업데이트 시험)
     *   force: 방금 확인한 릴리즈를 버전과 상관없이 '새 버전'으로, 설치 전 versionCode 검사는 '같음'까지 허용.
     *   force any: 설치 전 versionCode 검사도 건너뜀(낮은 판을 세션에 넣어 시스템의 거부 경로를 시험할 때).
     */
    void dumpUpdate(String[] args, PrintWriter pw) {
        String sub = args.length > 1 ? args[1] : "status";
        switch (sub) {
            case "check":
                if (args.length > 3 && "tag".equals(args[2])) Updater.check(this, args[3], "dumpsys");
                else Updater.check(this, null, "dumpsys");
                pw.println("checking (see: update status)");
                return;
            case "force": {
                int level = args.length > 2 && "any".equals(args[2]) ? 2 : 1;
                if (Updater.latestTag(this).isEmpty()) {
                    pw.println("nothing checked yet");
                    return;
                }
                Features.prefs(this).edit().putInt(Updater.K_FORCE, level).commit();
                Updater.log("force=" + level + " (dumpsys)");
                break;
            }
            case "install": {
                Strip st = strips.size() > 0 ? strips.valueAt(0) : null;
                final int d = st != null ? st.displayId : Display.DEFAULT_DISPLAY;
                handler.post(() -> openSettingsUpdate(d, "install"));
                pw.println("opening settings on d" + d + " and pressing Update");
                return;
            }
            case "clear":
                Updater.clear(this);
                break;
            case "status":
                break;
            default:
                pw.println("usage: update check [tag <tag>] | force [any] | install | status | clear");
                return;
        }
        Updater.dumpStatus(this, pw);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        int t = event.getEventType();
        if (t == AccessibilityEvent.TYPE_WINDOWS_CHANGED
                || t == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            scheduleEval();
        }
    }

    @Override
    public void onInterrupt() { }

    @Override
    public boolean onUnbind(Intent intent) {
        teardown("unbind");
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        teardown("destroy");
        super.onDestroy();
    }

    void teardown(String why) {
        if (!connected) return;
        connected = false;
        try {
            getSharedPreferences(PREFS, Context.MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(featListener);
        } catch (RuntimeException ignored) { }
        handler.removeCallbacksAndMessages(null);
        if (instance == this) instance = null;
        if (HandleFixActivity.instance != null) HandleFixActivity.instance.finishNow();
        if (healer != null) { healer.teardown(); healer = null; }
        posture.stop();
        if (displayManager != null) displayManager.unregisterDisplayListener(displayListener);
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < strips.size(); i++) ids.add(strips.keyAt(i));
        for (int id : ids) detach(id, why);
    }

    /** displayId 화면의 PIP 창 루트 노드에 접근성 액션을 실행. PIP 창이 없으면 false. */
    boolean performPipAction(int displayId, int actionId) {
        try {
            List<AccessibilityWindowInfo> wd = getWindowsOnAllDisplays().get(displayId);
            if (wd == null) return false;
            for (AccessibilityWindowInfo w : wd) {
                if (!w.isInPictureInPictureMode()) continue;
                AccessibilityNodeInfo root = w.getRoot();
                if (root == null) return false;
                return root.performAction(actionId);
            }
        } catch (RuntimeException e) {
            L("W pip action failed: " + e);
        }
        return false;
    }

    // ------------------------------------------------------------------ 띠 붙이기/떼기

    void maybeAttach(int displayId) {
        if (!connected || displayId == Display.DEFAULT_DISPLAY) return;
        if (strips.get(displayId) != null) return;
        Display d = displayManager.getDisplay(displayId);
        if (d == null) return;
        if ((d.getFlags() & Display.FLAG_PRIVATE) != 0) return;
        // Strip 은 그 화면에 붙는 우리 창 전체(띠, 1px 방향 창, 최근 앱 패널, PIP ✕)를 맡는다.
        // 어떤 창을 붙일지는 기능 스위치에 따라 syncWindows 가 정한다.
        Strip s = new Strip(d);
        strips.put(displayId, s);
        s.syncWindows();
    }

    void detach(int displayId, String why) {
        Strip s = strips.get(displayId);
        if (s == null) return;
        strips.remove(displayId);
        s.detach(why);
    }

    // ------------------------------------------------------------------ 듀얼 화면 게임 판정

    void scheduleEval() {
        handler.removeCallbacks(evalRunnable);
        handler.postDelayed(evalRunnable, EVAL_DEBOUNCE_MS);
    }

    /**
     * 화면 하나의 창 목록에서 '앞 앱' 패키지: 위에서부터 첫 TYPE_APPLICATION 창(PIP 창 제외, skipPkg 제외).
     * 앞 앱을 정하는 곳(위 화면 앞 앱, 굳은 띠·회전 판단, 아래 화면 전체 화면 판단, 맞바꾸기)은 모두 이것을 쓴다.
     * 1.24 시험 중 발견: PIP 창을 빼지 않으면 위 화면에 PIP 가 떠 있을 때 그 PIP 앱이 앞 앱으로 잡혀
     * 두 화면 게임에서 띠가 살아나거나 전체 화면 게임의 방향 요구를 안 풀었다.
     */
    static String frontPackage(List<AccessibilityWindowInfo> wd, String skipPkg) {
        if (wd == null) return null;
        for (AccessibilityWindowInfo w : wd) {
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            if (w.isInPictureInPictureMode()) continue;
            String p = rootPackage(w);
            if (p == null) continue;
            if (skipPkg != null && p.equals(skipPkg)) continue;
            return p;
        }
        // 1.30: 앱 창(TYPE_APPLICATION)이 없으면 종류를 모르는 창(-1: Presentation·특수 SurfaceView 창 등) 가운데 일반 앱의 것을 앞 앱으로.
        //   StarDroid Duo 는 아래 화면에서 자기 앱 창 위에 전체 화면 Presentation 창(-1)을 띄워, 패널이 열려 있으면 목록에 그 창만 남았다
        //   → '앱 없음 = 홈'으로 판정돼 맞바꾸기 카드가 홈으로 바뀌었다(사용자 보고). 일반 앱 = 실행 아이콘이 있고 systemui·이 앱이 아님
        //   (예: 기기의 게임 도우미 오버레이는 실행 아이콘이 없어 제외). 위 화면 앱이 아래에 띄운 Presentation 은 이 값이 위 화면 앞 앱과 같아
        //   '같은 앱'(두 화면 앱)으로 판정된다.
        for (AccessibilityWindowInfo w : wd) {
            int t = w.getType();
            if (t == AccessibilityWindowInfo.TYPE_APPLICATION || t == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY
                    || t == AccessibilityWindowInfo.TYPE_SYSTEM || t == AccessibilityWindowInfo.TYPE_INPUT_METHOD
                    || t == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER || t == 6 /* TYPE_MAGNIFICATION_OVERLAY (API 33) */) continue;
            if (w.isInPictureInPictureMode()) continue;
            String p = rootPackage(w);
            if (p == null || (skipPkg != null && p.equals(skipPkg))) continue;
            if (isUserFacingApp(p)) return p;
        }
        return null;
    }

    static final java.util.HashMap<String, Boolean> userAppCache = new java.util.HashMap<>();

    /** 실행 아이콘이 있는 일반 앱인지(systemui·이 앱 제외). 메인 스레드 캐시. */
    static boolean isUserFacingApp(String pkg) {
        SwipeHomeService s = instance;
        if (s == null || pkg.equals(s.getPackageName()) || pkg.equals("com.android.systemui")) return false;
        Boolean b = userAppCache.get(pkg);
        if (b == null) {
            try {
                b = s.getPackageManager().getLaunchIntentForPackage(pkg) != null;
            } catch (RuntimeException e) {
                b = false;
            }
            userAppCache.put(pkg, b);
        }
        return b;
    }

    static String rootPackage(AccessibilityWindowInfo w) {
        AccessibilityNodeInfo root = null;
        try {
            root = w.getRoot();
            if (root == null) return null;
            CharSequence p = root.getPackageName();
            return p == null ? null : p.toString();
        } catch (RuntimeException e) {
            return null;
        } finally {
            if (root != null) {
                try { root.recycle(); } catch (RuntimeException ignored) { }
            }
        }
    }

    void evaluateGameMode() {
        if (!connected) return;
        SparseArray<List<AccessibilityWindowInfo>> all;
        try {
            all = getWindowsOnAllDisplays();
        } catch (RuntimeException e) {
            L("W " + "getWindowsOnAllDisplays failed: " + e);
            return;
        }
        String me = getPackageName();

        // display 0 의 가장 위 앱 창 패키지(이 앱 제외, PIP 제외)
        List<AccessibilityWindowInfo> w0 = all.get(Display.DEFAULT_DISPLAY);
        String top0 = frontPackage(w0, me);
        frontChanged(Display.DEFAULT_DISPLAY, top0);
        if (healer != null) {
            // 굳은 띠 판정용 맨 앞 앱은 이 앱(시험용 ImmersiveProbeActivity)도 포함한다.
            String front0 = frontPackage(w0, null);
            // 위 화면 시스템 바가 보이는지: 접근성 창 목록에 상태 표시줄(TYPE_SYSTEM) 창이 있는지로 본다.
            boolean bars = false;
            List<AccessibilityWindowInfo> d0 = all.get(Display.DEFAULT_DISPLAY);
            if (d0 != null) {
                for (AccessibilityWindowInfo w : d0) {
                    if (w.getType() == AccessibilityWindowInfo.TYPE_SYSTEM) { bars = true; break; }
                }
            }
            healer.onBarsState(bars, front0);
            healer.updateHomeRotation(front0);
        }
        if (strips.size() == 0) return;

        for (int i = 0; i < strips.size(); i++) {
            int id = strips.keyAt(i);
            Strip s = strips.valueAt(i);
            List<AccessibilityWindowInfo> wd = all.get(id);
            s.updatePip(wd);
            String topD = null;
            boolean same = false;
            if (wd != null) {
                for (AccessibilityWindowInfo w : wd) {
                    int type = w.getType();
                    if (type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) continue;
                    if (w.isInPictureInPictureMode()) continue;   // 1.24: PIP 창은 그 화면의 앞 앱이 아니다
                    String p = rootPackage(w);
                    if (p == null || p.equals(me)) continue;
                    if (topD == null && type == AccessibilityWindowInfo.TYPE_APPLICATION) topD = p;
                    // 앱 창뿐 아니라 Presentation 등 그 화면의 어떤 창이든
                    // display 0 앞 앱과 같은 패키지면 같은 앱이 두 화면을 쓰는 것으로 본다.
                    if (top0 != null && p.equals(top0)) { same = true; if (topD == null) topD = p; break; }
                }
            }
            // 홈(런처)이 위·아래에 같이 떠 있는 것은 듀얼 화면 게임이 아니다.
            // 이때도 띠와 아래 화면 회전을 그대로 둔다(이렇게 하지 않으면 홈으로 돌아갈 때
            // 아래 화면이 가로로 되돌아갔다).
            if (same && top0 != null && top0.equals(defaultHomePackage())) same = false;
            // 1.30: 앞 앱은 frontPackage 한 곳에서(앱 창이 없으면 일반 앱의 -1 창). 위 화면 앱의 Presentation 은 same 으로 위에서 처리됨.
            if (topD == null) topD = frontPackage(wd, me);
            s.frontPkg = topD;
            // 전체 화면 판정은 이 앱의 시험 화면(ImmersiveProbeActivity)도 앞 앱으로 친다.
            String frontAny = frontPackage(wd, null);
            s.updateFullscreen(frontAny);
            frontChanged(id, topD);
            s.setGameOff(same, "d0=" + top0 + " d" + id + "=" + topD);
            // 1.26: 두 화면을 쓰는 앱 기억, 그런 앱이 아래 화면에만 떠 있으면 위로 옮기기 예약
            if (same) dualApps.remember(top0);   // 기억은 스위치와 상관없이
            if (featDualTop) dualApps.onEvaluated(id, top0, topD, same);
            if (s.panel != null && s.panel.showing) s.panel.updateSwap();   // 1.24: 열려 있는 동안 앞 앱이 바뀌면 카드도 따라감
        }
        handleFix.onWindowsEvaluated();   // 1.24: 보류된 보조 핸들 정리(위 화면이 홈이 되면 한 번)
    }

    // ------------------------------------------------------------------ 홈 실행

    void launchHome(int displayId) {
        PackageManager pm = getPackageManager();
        String homePkg = null;
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo ri = pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null && !"android".equals(ri.activityInfo.packageName)) {
                homePkg = ri.activityInfo.packageName;
            }
        } catch (RuntimeException e) {
            L("W " + "resolve HOME failed: " + e);
        }

        ComponentName target = null;
        int inSamePkg = 0;
        String how = null;
        try {
            Intent sec = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_SECONDARY_HOME);
            List<ResolveInfo> list = pm.queryIntentActivities(sec, PackageManager.MATCH_DEFAULT_ONLY);
            for (ResolveInfo r : list) {
                if (homePkg != null && homePkg.equals(r.activityInfo.packageName)) {
                    inSamePkg++;
                    if (target == null) {
                        target = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
                        how = "secondary-home of default home pkg";
                    }
                }
            }
            if (target == null && !list.isEmpty()) {
                ResolveInfo r = list.get(0);
                target = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
                how = "first secondary-home";
            }
        } catch (RuntimeException e) {
            L("W " + "query SECONDARY_HOME failed: " + e);
        }

        // FLAG_ACTIVITY_NO_USER_ACTION: 앞 앱 쪽에서 userLeaving=false → onUserLeaveHint·자동 PIP 진입이 안 일어난다.
        //   (영상 앱이 아래 화면에서 홈으로 갈 때 PIP 가 되면, 이 펌웨어에서는 아래 화면 PIP 를 끌 수 없다.)
        if (target != null) {
            ActivityOptions opts = ActivityOptions.makeBasic();
            opts.setLaunchDisplayId(displayId);
            // 1순위: 컴포넌트를 지정하지 않고 패키지만 지정한 SECONDARY_HOME 인텐트.
            //   시스템이 HOME 키로 띄우는 것과 같은 모양이라 기존 홈 태스크를 재사용할 가능성이 크다.
            //   (그 패키지에 SECONDARY_HOME 이 하나뿐일 때만 — 둘 이상이면 선택창이 뜰 수 있음)
            if (inSamePkg == 1) {
                try {
                    Intent i = new Intent(Intent.ACTION_MAIN)
                            .addCategory(Intent.CATEGORY_SECONDARY_HOME)
                            .setPackage(target.getPackageName())
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
                    startActivity(i, opts.toBundle());
                    L("home d" + displayId + " via package intent " + target.getPackageName() + " (" + how + ")");
                    return;
                } catch (RuntimeException e) {
                    L("W " + "package intent failed: " + e);
                }
            }
            // 2순위: 컴포넌트 지정
            try {
                Intent i = new Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_SECONDARY_HOME)
                        .setComponent(target)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
                startActivity(i, opts.toBundle());
                L("home d" + displayId + " via component " + target.flattenToShortString() + " (" + how + ")");
                return;
            } catch (RuntimeException e) {
                L("W " + "component start failed: " + e);
            }
        }
        boolean ok = performGlobalAction(GLOBAL_ACTION_HOME);
        L("home d" + displayId + " via GLOBAL_ACTION_HOME ok=" + ok);
    }

    // ------------------------------------------------------------------ 띠 하나

    final class Strip {
        /** 이 화면 맨 앞 앱의 패키지(창 목록 평가 때 갱신). 홈이면 빠른 쓸기를 최근 앱으로 바꾼다. */
        String frontPkg;
        RecentsPanel panel;
        final int displayId;
        final Context winCtx;
        final WindowManager wm;
        final PillView view;
        final WindowManager.LayoutParams lp;
        final float density;
        final float swipePx;
        final int touchSlop;

        /** 이 화면을 아직 맡고 있음(화면이 빠지거나 서비스가 끝나면 false). */
        boolean alive = true;
        /** 띠 창(제스처 + 홈 핸들)이 붙어 있음. 제스처 스위치를 끄면 false. */
        boolean attached;
        /**
         * 띠 창이 없을 때 방향 요구만 맡는 1px 창(터치·포커스 불가, 투명). 띠 창이 있으면 띠 창이 요구한다.
         * 방향 요구가 필요 없으면(회전 통일 꺼짐, 회전 모드 자동) 붙이지 않는다.
         */
        View orientView;
        WindowManager.LayoutParams orientLp;
        boolean panelPending;
        /** 띠 창 / 1px 방향 창이 붙은 뒤 한 번 그려졌는지(그 뒤라야 WMS 가 그 창의 방향 요구를 센다). */
        boolean stripDrawn, orientDrawn;
        int stripGen, orientGen;
        boolean gameOff;
        /** 앞 앱이 전체 화면(내비 바 숨김)인지 — 알약만 숨긴다. 띠 제스처는 그대로. */
        boolean fullscreenFront;
        Boolean lastNavVisible;
        boolean pillHidden;
        /** 이 화면의 내비 바 보임 여부를 읽는 창 컨텍스트(창은 붙이지 않음). 1.15 */
        WindowManager navProbeWm;
        boolean passthrough;

        // ---- 1.26 두 단계 쓸기 상태
        /** 얇은 줄에서 쓸어 핸들을 나타낸 상태(평소 높이·평소 제스처). dualShowMs 동안 손대지 않으면 다시 얇은 줄. */
        boolean dualRevealed;
        /** 핸들이 나타난 시각. 그 뒤 DUAL_GUARD_MS 안에 시작한 터치는 무시한다(나타내기 쓸기를 이어서 한 번 더 해 바로 홈으로 가는 실수 방지). */
        long dualRevealedAt;
        /** 지금 터치를 통째로 무시 중. */
        boolean ignoreTouch;
        int dualGuarded;
        /** 지금 터치가 얇은 줄에서 시작됐는지(이 터치는 나타내기·게임 전달만 한다). */
        boolean thinTouch;
        /** 얇은 줄에서 시작한 터치의 궤적(rawX, rawY, eventTime) — 나타내기가 아니면 그대로 게임에 다시 주입. */
        final ArrayList<float[]> thinPath = new ArrayList<>();
        int dualReveals;
        final Runnable dualHide = this::dualHideRun;

        void dualHideRun() {
            if (!dualRevealed) return;
            if (tracking) { handler.postDelayed(dualHide, dualShowMs); return; }   // 만지는 중이면 미룸
            dualRevealed = false;
            L("dual d" + displayId + " handle hidden (timeout)");
            apply();
        }

        /** 두 단계 쓸기 중(같은 앱이 두 화면을 쓰고, 제스처 스위치가 켜져 있음). */
        boolean dualMode() { return gameOff && featGestures; }

        // 터치 상태
        boolean tracking;
        boolean fired;
        boolean armed;          // 48dp 넘게 쓸어올림: 떼면 홈, 멈추면 최근 앱
        float downX, downY;
        float holdX, holdY;     // 멈춤 판정 기준점(움직이면 갱신)
        long downTime;

        final Runnable holdRunnable = () -> {
            if (!tracking || !armed || fired) return;
            fired = true;
            // 쓸어올린 채 멈춤 → 최근 앱 (이 화면에 패널. 최근 앱 패널 스위치가 꺼져 있으면 위 화면 시스템 최근 앱)
            showRecents("hold");
        };

        final Runnable restoreTouch = () -> {
            if (passthrough) {
                passthrough = false;
                apply();
            }
        };

        Strip(Display d) {
            displayId = d.getDisplayId();
            Context dc = createDisplayContext(d);
            winCtx = dc.createWindowContext(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, null);
            wm = winCtx.getSystemService(WindowManager.class);
            density = winCtx.getResources().getDisplayMetrics().density;
            swipePx = SWIPE_DP * density;
            touchSlop = ViewConfiguration.get(winCtx).getScaledTouchSlop();

            view = new PillView(winCtx, density);
            view.setOnTouchListener((v, e) -> onTouch(e));
            // 접근성 오버레이 창은 내비 바보다 위 층이라 자기 인셋으로는 내비 바 상태를 못 읽는다.
            // 대신 같은 화면의 TYPE_APPLICATION 창 컨텍스트의 현재 창 지표(WindowMetrics)를 읽는다(창은 붙이지 않음).
            // 기기 확인(1.15): 시계 앱 → navVisible=true, ImmersiveProbe → false, 아래 화면 홈(SecondaryDisplayLauncher) → false.
            try {
                navProbeWm = dc.createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION, null)
                        .getSystemService(WindowManager.class);
            } catch (RuntimeException e) {
                L("W nav probe context d" + displayId + ": " + e);
            }

            lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    Math.round(STRIP_DP * density),
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.BOTTOM;
            // 내비게이션 바 인셋만큼 위로 밀리지 않게
            lp.setFitInsetsTypes(0);
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            lp.setTitle("DuoSwipeStrip-" + displayId);
            lp.screenOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
        }

        // ---- 아래 화면 PIP 닫기 버튼
        View pipBtn;
        WindowManager.LayoutParams pipLp;
        String pipPkg;
        final android.graphics.Rect pipBounds = new android.graphics.Rect();
        boolean pipClosing;
        int pipCloses;
        String pipLastResult;

        /** 그 화면 창 목록에서 PIP 창을 찾아 ✕ 버튼을 붙이거나 옮기거나 뗀다. */
        void updatePip(List<AccessibilityWindowInfo> wd) {
            String pkg = null;
            android.graphics.Rect r = new android.graphics.Rect();
            if (wd != null) {
                for (AccessibilityWindowInfo w : wd) {
                    if (w.getType() == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) continue;
                    if (!w.isInPictureInPictureMode()) continue;
                    w.getBoundsInScreen(r);
                    pkg = rootPackage(w);
                    if (pkg == null) pkg = "?";
                    break;
                }
            }
            if (pkg == null) {
                if (pipPkg != null) L("pip gone d" + displayId + " (" + pipPkg + ")");
                pipPkg = null;
                pipBounds.setEmpty();
                removePipButton();
                return;
            }
            if (!pkg.equals(pipPkg) || !r.equals(pipBounds)) {
                L("pip d" + displayId + " " + pkg + " " + r.toShortString());
            }
            pipPkg = pkg;
            pipBounds.set(r);
            if (!featPipClose) removePipButton();
            else if (!pipClosing) placePipButton();
        }

        void placePipButton() {
            int size = Math.round(PIP_BTN_DP * density);
            int margin = Math.round(PIP_BTN_MARGIN_DP * density);
            int x = Math.max(pipBounds.left, pipBounds.right - size - margin);
            int y = Math.min(pipBounds.top + margin, Math.max(pipBounds.top, pipBounds.bottom - size));
            if (pipBtn == null) {
                pipBtn = new CloseButtonView(winCtx);
                pipBtn.setOnClickListener(v -> closePip());
                pipBtn.setContentDescription(winCtx.getString(R.string.pip_close));
                pipLp = new WindowManager.LayoutParams(
                        size, size,
                        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                        PixelFormat.TRANSLUCENT);
                pipLp.gravity = Gravity.TOP | Gravity.LEFT;
                pipLp.setFitInsetsTypes(0);
                pipLp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
                pipLp.setTitle("DuoPipClose-" + displayId);
                pipLp.x = x;
                pipLp.y = y;
                try {
                    wm.addView(pipBtn, pipLp);
                    L("pip close button d" + displayId + " at " + x + "," + y);
                } catch (RuntimeException e) {
                    L("W pip button attach failed d" + displayId + ": " + e);
                    pipBtn = null;
                }
            } else if (pipLp.x != x || pipLp.y != y) {
                pipLp.x = x;
                pipLp.y = y;
                try { wm.updateViewLayout(pipBtn, pipLp); } catch (RuntimeException e) {
                    L("W pip button move failed d" + displayId + ": " + e);
                }
            }
        }

        void removePipButton() {
            if (pipBtn == null) return;
            try { wm.removeViewImmediate(pipBtn); } catch (RuntimeException ignored) { }
            pipBtn = null;
            L("pip close button removed d" + displayId);
        }

        /**
         * ✕: PIP 앱을 그 화면에 다시 띄워 전체 화면으로 되돌린 뒤(창 목록에서 PIP 가 사라질 때까지 최대 1초),
         * 그 화면 홈을 NO_USER_ACTION 으로 띄워 앱을 PIP 없이 뒤로 보낸다.
         * 먼저 시스템 PIP 접근성 액션 DISMISS 를 시도하고, 안 되면 위 방법.
         */
        void closePip() {
            final String pkg = pipPkg;
            if (pkg == null || pipClosing) return;
            pipClosing = true;
            pipCloses++;
            removePipButton();
            // 1순위: PIP 창 루트의 시스템 접근성 액션 DISMISS. 아래 화면 PIP 에도 먹는다(1.8 확인):
            //   pinned 태스크가 사라지고 앱은 뒤로 가서 멈춤(STOPPED, 종료 아님). 전체 화면으로 번쩍이지 않는다.
            if (performPipAction(displayId, AccessibilityNodeInfo.AccessibilityAction.ACTION_DISMISS.getId())) {
                pipLastResult = "ok: dismiss action";
                L("pip close d" + displayId + " " + pkg + ": " + pipLastResult);
                handler.postDelayed(() -> { pipClosing = false; scheduleEval(); }, 600);
                return;
            }
            // 2순위: 앱을 다시 띄워 전체 화면으로 되돌린 뒤 그 화면 홈 (NO_USER_ACTION).
            Intent i;
            if (pkg.equals(getPackageName())) {
                i = new Intent().setClassName(pkg, PipProbeActivity.class.getName());   // 시험용 액티비티
            } else {
                i = getPackageManager().getLaunchIntentForPackage(pkg);
            }
            if (i == null) {
                pipLastResult = "no launch intent for " + pkg;
                L("pip close d" + displayId + ": " + pipLastResult);
                pipClosing = false;
                scheduleEval();
                return;
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ActivityOptions o = ActivityOptions.makeBasic();
            o.setLaunchDisplayId(displayId);
            try {
                startActivity(i, o.toBundle());
                L("pip close d" + displayId + ": relaunch " + pkg);
            } catch (RuntimeException e) {
                pipLastResult = "relaunch failed " + e;
                L("pip close d" + displayId + ": " + pipLastResult);
                pipClosing = false;
                scheduleEval();
                return;
            }
            waitPipGone(pkg, SystemClock.uptimeMillis());
        }

        void waitPipGone(String pkg, long start) {
            handler.postDelayed(() -> {
                if (!alive) { pipClosing = false; return; }
                boolean still = false;
                try {
                    List<AccessibilityWindowInfo> wd = getWindowsOnAllDisplays().get(displayId);
                    if (wd != null) {
                        for (AccessibilityWindowInfo w : wd) {
                            if (w.isInPictureInPictureMode()) { still = true; break; }
                        }
                    }
                } catch (RuntimeException e) {
                    still = false;
                }
                long waited = SystemClock.uptimeMillis() - start;
                if (still && waited < 1000) {
                    waitPipGone(pkg, start);
                    return;
                }
                if (still) {
                    pipLastResult = "still pip after " + waited + "ms (home not launched)";
                } else {
                    launchHome(displayId);
                    pipLastResult = "ok: fullscreen after " + waited + "ms, home d" + displayId;
                }
                L("pip close d" + displayId + " " + pkg + ": " + pipLastResult);
                pipClosing = false;
                scheduleEval();
            }, 100);
        }

        /**
         * 기능 스위치·회전 모드에 맞춰 이 화면의 우리 창을 붙이거나 뗀다(멱등). 마지막에 apply().
         *   띠 창      : 제스처 켜짐일 때
         *   1px 방향 창: 띠 창이 없고 방향 요구가 필요할 때(회전 통일 또는 회전 모드 강제)
         *   패널 대기 창: 띠 창이 있고 최근 앱 패널 켜짐일 때 (띠가 없으면 패널을 열 길이 없다)
         */
        void syncWindows() {
            if (!alive) return;
            // 순서: 방향을 요구하는 창이 하나도 없는 틈이 생기지 않게, 새로 요구할 창을 먼저 붙이고
            // 그 창이 '한 번 그려진 뒤'에 옛 창을 뗀다. WMS 는 아직 그려지지 않은 새 창의 방향 요구를 세지 않아서,
            // 붙인 직후 옛 창을 떼면 그사이 아래 화면 홈(UNSPECIFIED)이 방향을 정해 한 번 돌았다가 돌아왔다(1.23 기기 확인).
            //   제스처 끔: 1px 방향 창 붙임 → (그려짐) → 띠 창 뗌. 그동안 띠는 터치를 받지 않고 핸들도 숨긴다(enabled()).
            //   제스처 켬: 띠 창 붙임 → (그려짐) → 1px 방향 창 뗌.
            boolean needOrient = posture.secondaryOrientation() != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
            if (featGestures) {
                if (!attached) attachStrip();
                boolean keepOrient = needOrient && (!attached || !stripDrawn);
                if (keepOrient && orientView == null && !attached) attachOrient();
                else if (!keepOrient && orientView != null) removeOrient();
            } else {
                if (needOrient && orientView == null) {
                    attachOrient();
                    if (orientView == null && attached) {
                        // 방향 창을 못 붙였으면 기다릴 창이 없다: 1.22 처럼 띠 창을 바로 뗀다(띠 창이 영영 남지 않게).
                        L("orient window attach failed d" + displayId + ": remove strip without waiting");
                        removeStrip("gestures off");
                    }
                }
                if (attached && (!needOrient || orientDrawn)) removeStrip("gestures off");
                if (!needOrient && orientView != null) removeOrient();
            }

            boolean wantPanel = attached && featGestures && featRecentsPanel;
            if (!wantPanel && panel != null && panel.attached) {
                panel.removeNow(attached ? "recents panel off" : "gestures off");
            } else if (wantPanel && (panel == null || !panel.attached) && !panelPending) {
                // 최근 앱 패널 창을 미리 대기 상태로 붙여 둔다(띄울 때 바로 애니메이션되게).
                panelPending = true;
                handler.post(() -> {
                    panelPending = false;
                    if (alive && attached && featGestures && featRecentsPanel) panel().ensureWindow();
                });
            }
            if (!featPipClose) removePipButton();
            apply();
        }

        boolean attachStrip() {
            try {
                passthrough = false;
                tracking = false;
                armed = false;
                lp.screenOrientation = posture.secondaryOrientation();
                wm.addView(view, lp);
                attached = true;
                stripDrawn = false;
                final int gen = ++stripGen;
                whenDrawn(view, () -> {
                    if (alive && attached && gen == stripGen && !stripDrawn) { stripDrawn = true; syncWindows(); }
                });
                L("strip attached d" + displayId + " h=" + lp.height + "px");
                return true;
            } catch (RuntimeException e) {
                L("W " + "strip attach failed d" + displayId + ": " + e);
                return false;
            }
        }

        /** 띠 창만 뗀다(이 화면은 계속 맡음). */
        void removeStrip(String why) {
            handler.removeCallbacks(fullscreenRecheck);
            handler.removeCallbacks(restoreTouch);
            handler.removeCallbacks(holdRunnable);
            tracking = false;
            armed = false;
            passthrough = false;
            if (!attached) return;
            attached = false;
            stripDrawn = false;
            try {
                wm.removeViewImmediate(view);
            } catch (RuntimeException e) {
                L("W " + "strip remove failed d" + displayId + ": " + e);
            }
            L("strip detached d" + displayId + " (" + why + ")");
        }

        void attachOrient() {
            View v = new View(winCtx);
            WindowManager.LayoutParams l = new WindowManager.LayoutParams(
                    1, 1,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            l.gravity = Gravity.TOP | Gravity.START;
            l.setFitInsetsTypes(0);
            l.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            l.setTitle("DuoOrient-" + displayId);
            l.screenOrientation = posture.secondaryOrientation();
            try {
                wm.addView(v, l);
                orientView = v;
                orientLp = l;
                orientDrawn = false;
                final int gen = ++orientGen;
                whenDrawn(v, () -> {
                    if (alive && orientView == v && gen == orientGen && !orientDrawn) { orientDrawn = true; syncWindows(); }
                });
                L("orient window attached d" + displayId + " " + orientationName(l.screenOrientation));
            } catch (RuntimeException e) {
                L("W orient window attach failed d" + displayId + ": " + e);
            }
        }

        void removeOrient() {
            if (orientView == null) return;
            try { wm.removeViewImmediate(orientView); } catch (RuntimeException ignored) { }
            orientView = null;
            orientLp = null;
            orientDrawn = false;
            L("orient window removed d" + displayId);
        }

        /**
         * 붙인 창이 처음 그려져 화면에 나간 뒤(프레임 커밋 + 여유 DRAWN_SETTLE_MS) r 을 메인 스레드에서 부른다.
         * 그려질 일이 없어도 DRAWN_FALLBACK_MS 뒤에는 부른다(옛 창이 영영 안 떨어지는 일이 없게).
         */
        void whenDrawn(View v, Runnable r) {
            final boolean[] done = {false};
            final Runnable once = () -> { if (!done[0]) { done[0] = true; r.run(); } };
            try {
                v.getViewTreeObserver().registerFrameCommitCallback(() -> handler.postDelayed(once, DRAWN_SETTLE_MS));
            } catch (RuntimeException e) {
                L("W frame commit callback d" + displayId + ": " + e);
            }
            handler.postDelayed(once, DRAWN_FALLBACK_MS);
        }

        RecentsPanel panel() {
            if (panel == null) panel = new RecentsPanel(SwipeHomeService.this, displayId, winCtx, wm);
            return panel;
        }

        void showRecents(String why) {
            if (featRecentsPanel) {
                L(why + " d" + displayId + " -> recents panel");
                panel().show(why);
            } else {
                boolean ok = performGlobalAction(GLOBAL_ACTION_RECENTS);
                L(why + " d" + displayId + " -> GLOBAL_ACTION_RECENTS ok=" + ok);
            }
        }

        /** 이 화면을 그만 맡는다(화면 빠짐·서비스 끝): 우리 창을 모두 뗀다. */
        void detach(String why) {
            alive = false;
            removePipButton();
            if (panel != null) panel.removeNow("strip detach");
            removeOrient();
            removeStrip(why);
        }

        void setGameOff(boolean off, String why) {
            if (off == gameOff) return;
            gameOff = off;
            L("d" + displayId + (off ? " OFF (same app on both screens) " : " ON (different apps) ") + why
                    + (off && featGestures ? " -> thin strip (two-step swipe)" : ""));
            dualRevealed = false;
            handler.removeCallbacks(dualHide);
            apply();
        }

        /** 창 목록 평가 때 부른다: 앞 앱이 전체 화면이면 알약을 숨긴다. */
        String lastFrontAny;
        final Runnable fullscreenRecheck = () -> updateFullscreen(lastFrontAny);

        void updateFullscreen(String front) {
            lastFrontAny = front;
            handler.removeCallbacks(fullscreenRecheck);
            if (PILL_FULLSCREEN_RECHECK_MS > 0 && attached && front != null && !front.equals(defaultHomePackage())) {
                handler.postDelayed(fullscreenRecheck, PILL_FULLSCREEN_RECHECK_MS);
            }
            Boolean vis = null;
            if (navProbeWm != null) {
                try {
                    WindowInsets in = navProbeWm.getCurrentWindowMetrics().getWindowInsets();
                    int nav = WindowInsets.Type.navigationBars();
                    // 내비 바 소스가 아예 없는 경우(가려진 게 아니라 없는 것)는 전체 화면으로 보지 않는다.
                    if (!Insets.NONE.equals(in.getInsetsIgnoringVisibility(nav))) vis = in.isVisible(nav);
                } catch (RuntimeException e) {
                    vis = null;
                }
            }
            lastNavVisible = vis;
            // 아래 화면 홈(SecondaryDisplayLauncher)은 내비 바를 숨긴 채로 떠 있어서 홈은 전체 화면으로 치지 않는다.
            boolean fs = vis != null && !vis && front != null && !front.equals(defaultHomePackage());
            if (fs != fullscreenFront) {
                fullscreenFront = fs;
                L("d" + displayId + (fs ? " fullscreen front (" + front + "): hide pill" : " not fullscreen: show pill"));
                apply();
            }
        }

        /** 띠가 터치를 받는지(듀얼 화면 게임이면 끔). */
        boolean enabled() {
            return !gameOff && featGestures;
        }

        void apply() {
            int orient = posture.secondaryOrientation();
            if (orientView != null && orientLp.screenOrientation != orient) {
                L("d" + displayId + " orient window " + orientationName(orientLp.screenOrientation) + " -> " + orientationName(orient));
                orientLp.screenOrientation = orient;
                try {
                    wm.updateViewLayout(orientView, orientLp);
                } catch (RuntimeException e) {
                    L("W orient window update failed d" + displayId + ": " + e);
                }
            }
            if (!attached) return;
            boolean dual = dualMode();
            // 두 단계 쓸기: 핸들이 숨은 동안은 맨 아래 얇은 줄, 나타난 동안은 평소 높이
            int h = Math.round((dual && !dualRevealed ? dualThinDp : STRIP_DP) * density);
            boolean heightChanged = h != lp.height;
            if (heightChanged) lp.height = h;
            boolean touchable = (enabled() || dual) && !passthrough;
            int flags = lp.flags;
            if (touchable) flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            else flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            if (orient != lp.screenOrientation) {
                L("d" + displayId + " orientation " + orientationName(lp.screenOrientation) + " -> " + orientationName(orient));
            }
            if (flags != lp.flags || orient != lp.screenOrientation || heightChanged) {
                lp.flags = flags;
                lp.screenOrientation = orient;
                try {
                    wm.updateViewLayout(view, lp);
                } catch (RuntimeException e) {
                    L("W " + "update failed d" + displayId + ": " + e);
                }
            }
            boolean hide = dual ? (!dualRevealed || (panel != null && panel.showing))
                    : (!enabled() || fullscreenFront || (panel != null && panel.showing));
            pillHidden = hide;
            view.setPillVisible(!hide);
        }

        boolean onTouch(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                thinTouch = dualMode() && !dualRevealed;
                ignoreTouch = dualMode() && dualRevealed && SystemClock.uptimeMillis() - dualRevealedAt < DUAL_GUARD_MS;
                if (ignoreTouch) {
                    dualGuarded++;
                    L("dual d" + displayId + " touch ignored (" + (SystemClock.uptimeMillis() - dualRevealedAt) + "ms after reveal)");
                }
            }
            if (ignoreTouch) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    ignoreTouch = false;
                    handler.removeCallbacks(dualHide);
                    handler.postDelayed(dualHide, dualShowMs);
                }
                return true;
            }
            if (thinTouch) return onThinTouch(e);
            if (dualMode() && dualRevealed) {
                // 핸들이 보이는 동안 만지면 유지 시간을 늘린다(뗄 때 다시 잰다)
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) handler.removeCallbacks(dualHide);
                else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    handler.removeCallbacks(dualHide);
                    handler.postDelayed(dualHide, dualShowMs);
                }
            }
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    handler.removeCallbacks(holdRunnable);
                    tracking = true;
                    fired = false;
                    armed = false;
                    downX = e.getRawX();
                    downY = e.getRawY();
                    downTime = SystemClock.uptimeMillis();
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    if (!tracking || fired) return true;
                    float x = e.getRawX(), y = e.getRawY();
                    if (!armed) {
                        float dx = x - downX;
                        float dy = downY - y;   // 위로 갈수록 양수
                        if (dy >= swipePx && dy > Math.abs(dx)) {
                            armed = true;
                            holdX = x;
                            holdY = y;
                            handler.removeCallbacks(holdRunnable);
                            handler.postDelayed(holdRunnable, holdMs);
                        }
                    }
                    if (armed && isLongSwipe(downY - y, x - downX)) {
                        // 길게 쓸어올림: 기준 거리를 넘는 순간 바로 최근 앱(속도와 상관없이)
                        handler.removeCallbacks(holdRunnable);
                        fired = true;
                        showRecents("long swipe");
                        return true;
                    }
                    if (armed && Math.hypot(x - holdX, y - holdY) > holdSlopDp * density) {
                        // 기준점에서 허용 반경을 넘게 움직임: 아직 쓸고 있는 중이라 보고 기준점을 옮겨 타이머를 다시 잰다.
                        holdX = x;
                        holdY = y;
                        handler.removeCallbacks(holdRunnable);
                        handler.postDelayed(holdRunnable, holdMs);
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    handler.removeCallbacks(holdRunnable);
                    if (tracking && !fired) {
                        if (isLongSwipe(downY - e.getRawY(), e.getRawX() - downX)) {
                            // 떼는 순간의 거리가 긴 쓸기 기준 이상(MOVE 표본이 드문 빠른 쓸기) → 최근 앱
                            fired = true;
                            showRecents("long swipe");
                        } else if (armed) {
                            // 쓸어올리고 바로 뗌 → 이 화면의 홈
                            fired = true;
                            String home = defaultHomePackage();
                            if (frontPkg != null && frontPkg.equals(home)) {
                                // 이 화면이 이미 홈이면 홈으로 보낼 것이 없다. 대신 최근 앱을 띄운다
                                // (홈에서 위로 쓸면 최근 앱이 나오는 위 화면 시스템 제스처와 같은 기대).
                                showRecents("flick at home");
                            } else if (dualMode()) {
                                // 두 화면 앱에서 나가기: 위·아래 모두 홈
                                L("flick d" + displayId + " (two-step) -> home on both screens");
                                dualRevealed = false;
                                handler.removeCallbacks(dualHide);
                                launchHome(displayId);
                                screenSwap.launchHome(Display.DEFAULT_DISPLAY);
                                apply();
                            } else {
                                L("flick d" + displayId + " -> home");
                                launchHome(displayId);
                            }
                        } else {
                            float mx = Math.abs(e.getRawX() - downX);
                            float my = Math.abs(e.getRawY() - downY);
                            long dt = SystemClock.uptimeMillis() - downTime;
                            if (dt <= TAP_MAX_MS && mx <= touchSlop && my <= touchSlop) {
                                forwardTap(downX, downY);
                            }
                        }
                    }
                    tracking = false;
                    armed = false;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    handler.removeCallbacks(holdRunnable);
                    tracking = false;
                    armed = false;
                    return true;
                default:
                    return true;
            }
        }

        /**
         * 두 단계 쓸기의 얇은 줄 터치: 위로 dualRevealDp 이상 쓸면 핸들만 나타낸다(동작 없음).
         * 아니면 이 터치는 게임 것이다: 짧은 탭은 기존 탭 전달, 그 밖(옆으로 긋기·드래그)은 기록한 궤적 그대로 다시 주입.
         */
        boolean onThinTouch(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    tracking = true;
                    fired = false;
                    downX = e.getRawX();
                    downY = e.getRawY();
                    downTime = SystemClock.uptimeMillis();
                    thinPath.clear();
                    thinPath.add(new float[]{downX, downY, e.getEventTime()});
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    if (!tracking) return true;
                    float x = e.getRawX(), y = e.getRawY();
                    if (!fired) thinPath.add(new float[]{x, y, e.getEventTime()});
                    float dy = downY - y, dx = x - downX;
                    if (!fired && dy >= dualRevealDp * density && dy > Math.abs(dx)) {
                        fired = true;
                        dualRevealed = true;
                        dualRevealedAt = SystemClock.uptimeMillis();
                        dualReveals++;
                        L("dual d" + displayId + " handle revealed (swipe " + Math.round(dy / density) + "dp)");
                        handler.removeCallbacks(dualHide);
                        handler.postDelayed(dualHide, dualShowMs);
                        apply();
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (tracking && !fired) {
                        thinPath.add(new float[]{e.getRawX(), e.getRawY(), e.getEventTime()});
                        float mx = Math.abs(e.getRawX() - downX), my = Math.abs(e.getRawY() - downY);
                        long dt = SystemClock.uptimeMillis() - downTime;
                        if (dt <= TAP_MAX_MS && mx <= touchSlop && my <= touchSlop) forwardTap(downX, downY);
                        else replayStroke();
                    }
                    if (fired && dualRevealed) {
                        handler.removeCallbacks(dualHide);
                        handler.postDelayed(dualHide, dualShowMs);
                    }
                    tracking = false;
                    thinTouch = false;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    tracking = false;
                    thinTouch = false;
                    return true;
                default:
                    return true;
            }
        }

        /** 얇은 줄에서 시작한 드래그를 띠를 잠깐 통과시키고 같은 궤적·시간으로 다시 주입한다(게임의 드래그를 가로채지 않게). */
        void replayStroke() {
            if (passthrough || thinPath.size() < 2) return;
            final ArrayList<float[]> pts = new ArrayList<>(thinPath);
            long dur = (long) Math.max(1, pts.get(pts.size() - 1)[2] - pts.get(0)[2]);
            dur = Math.min(dur, 10000);
            passthrough = true;
            apply();
            handler.removeCallbacks(restoreTouch);
            handler.postDelayed(restoreTouch, dur + 1000);
            final long fdur = dur;
            handler.postDelayed(() -> {
                if (!attached) return;
                try {
                    Path p = new Path();
                    p.moveTo(Math.max(0f, pts.get(0)[0]), Math.max(0f, pts.get(0)[1]));
                    for (int i = 1; i < pts.size(); i++) p.lineTo(Math.max(0f, pts.get(i)[0]), Math.max(0f, pts.get(i)[1]));
                    GestureDescription g = new GestureDescription.Builder()
                            .addStroke(new GestureDescription.StrokeDescription(p, 0, fdur))
                            .setDisplayId(displayId)
                            .build();
                    boolean ok = dispatchGesture(g, new TapCallback(this), handler);
                    L("dual d" + displayId + " stroke forward " + pts.size() + "pts " + fdur + "ms dispatched=" + ok);
                    if (!ok) { handler.removeCallbacks(restoreTouch); handler.post(restoreTouch); }
                } catch (RuntimeException ex) {
                    L("W dual stroke forward failed d" + displayId + ": " + ex);
                    handler.removeCallbacks(restoreTouch);
                    handler.post(restoreTouch);
                }
            }, 50);
        }

        /** 위로 쓸어올린 거리 dy(px)가 긴 쓸기 기준 이상이고 세로가 가로보다 크면 true. 기준 0 이면 늘 false. */
        boolean isLongSwipe(float dy, float dx) {
            return longDp > 0 && dy >= longDp * density && dy > Math.abs(dx);
        }

        void forwardTap(float x, float y) {
            if (passthrough) return;
            passthrough = true;
            apply();   // 띠를 잠깐 NOT_TOUCHABLE 로
            handler.removeCallbacks(restoreTouch);
            handler.postDelayed(restoreTouch, 1000);   // 안전장치: 콜백이 안 와도 1초 뒤 복구
            final float fx = Math.max(0f, x);
            final float fy = Math.max(0f, y);
            // 창 갱신이 입력 쪽에 반영될 시간을 조금 준 뒤 탭 주입
            handler.postDelayed(() -> {
                if (!attached) return;
                try {
                    Path p = new Path();
                    p.moveTo(fx, fy);
                    GestureDescription g = new GestureDescription.Builder()
                            .addStroke(new GestureDescription.StrokeDescription(p, 0, 40))
                            .setDisplayId(displayId)
                            .build();
                    boolean ok = dispatchGesture(g, new TapCallback(this), handler);
                    L("tap forward d" + displayId + " (" + (int) fx + "," + (int) fy + ") dispatched=" + ok);
                    if (!ok) {
                        handler.removeCallbacks(restoreTouch);
                        handler.post(restoreTouch);
                    }
                } catch (RuntimeException ex) {
                    L("W " + "tap forward failed d" + displayId + ": " + ex);
                    handler.removeCallbacks(restoreTouch);
                    handler.post(restoreTouch);
                }
            }, 50);
        }
    }

    final class TapCallback extends GestureResultCallback {
        final Strip strip;
        TapCallback(Strip s) { strip = s; }
        @Override public void onCompleted(GestureDescription gd) {
            handler.removeCallbacks(strip.restoreTouch);
            handler.postDelayed(strip.restoreTouch, 60);
        }
        @Override public void onCancelled(GestureDescription gd) {
            L("tap forward cancelled d" + strip.displayId);
            handler.removeCallbacks(strip.restoreTouch);
            handler.postDelayed(strip.restoreTouch, 60);
        }
    }

    // ------------------------------------------------------------------ 위 화면 굳은 띠 풀기

    // 1.12: 임시 창과 쓸기를 화면 '위쪽' 가장자리로 옮겼다. 아래쪽 가장자리에서 쓸면 런처의 쓸어올리기 감시가
    // 그것을 앱 빠른 전환(NEW_TASK)으로 받아들여 '빠른 전환 회전' 상태가 걸리고, 그 상태가 안 풀리면
    // SystemUI 가 두 화면 왼쪽에 보조 홈 핸들(SecondaryHomeHandle0/2)을 계속 띄운다(기기에서 재현·확인).
    static final int HEAL_H_PX = 320;          // 임시 창 높이 (위 화면 위쪽)
    static final long HEAL_SWIPE_DELAY_MS = 250;
    static final long HEAL_SWIPE_MS = 100;
    static final int HEAL_SWIPE_PX = 220;
    static final long HEAL_REMOVE_AFTER_MS = 300;  // 쓸기가 끝난 뒤 임시 창을 떼기까지
    static final long AUTO_DELAY_MS = 250;      // 바가 다시 보인 뒤 기다림 (창 변경 판정 300ms 뒤라 합쳐서 약 0.55초)
    static final long AUTO_QUIET_MS = 500;      // 최근 이만큼 터치가 있었으면 미룸
    static final long AUTO_COOLDOWN_MS = 3000;  // 마지막 실행 뒤 이 안에는 다시 안 함

    /**
     * 위 화면(display 0) 내비 바가 SystemUI 쪽에서 '잠깐 보이기'로 굳는 펌웨어 버그를 푼다.
     *
     * 풀기(방식 H): display 0 에 포커스 가능한 투명 임시 창을 붙여 그 창이 내비 바를 숨기게 하고,
     * 화면 맨 아래에서 위로 짧게 쓸어 바를 '잠깐 보이기'로 꺼낸 다음 임시 창을 뗀다.
     * 포커스 창이 바뀌면 WMS 가 abortTransient 를 보내고, 그때 SystemUI 의 굳은 상태가 같이 풀린다.
     *
     * 감시: 바 보임 여부는 접근성 창 목록의 상태 표시줄 창으로 읽는다(onBarsState).
     *   접근성 오버레이 창은 시스템 바보다 위 층이라 WindowInsets 에 내비 바 소스가 아예 실리지 않는다
     *   (안드로이드 13+ 는 자기보다 위에 있는 창이 낸 인셋만 받음) — 그래서 인셋으로는 못 읽는다.
     *   display 0 의 1px 투명 창(터치·포커스 불가)은 FLAG_WATCH_OUTSIDE_TOUCH 로 화면 터치 시작 시각만 읽는다.
     */
    final class NavHealer {
        final Context ctx;
        final WindowManager wm;

        View monitor;
        WindowManager.LayoutParams monLp;
        String lastFront0;
        String homePkg;
        String homeOverride;   // 시험용: portrait / landscape / sensor, null 이면 실제 동작
        boolean monAttached;
        boolean navKnown, navVisible = true;
        /** 위 화면 앞 앱이 전체 화면(상태 표시줄 숨김)인지. 이때는 위 화면 방향 요구를 푼다. */
        boolean immersiveTop;
        static final long IMMERSIVE_CONFIRM_MS = 1200;
        static final long LOOP_WINDOW_MS = 4000;
        /** 전체 화면이어도 방향 요구를 풀지 않을 앱(풀면 회전이 왕복하는 것이 관찰된 앱). SharedPreferences 에 저장. */
        final java.util.Set<String> stickyPkgs = new java.util.HashSet<>();
        boolean stickyLoaded;
        String releasePkg;
        long releaseTime;
        void loadSticky() {
            if (stickyLoaded) return;
            stickyLoaded = true;
            try {
                stickyPkgs.addAll(getSharedPreferences("duo", MODE_PRIVATE)
                        .getStringSet("sticky_pkgs", new java.util.HashSet<String>()));
                // 1.14: 이 앱(시험 화면)은 sticky 에 넣지 않는다. 예전에 들어간 것은 뺀다.
                if (stickyPkgs.remove(getPackageName())) {
                    saveSticky();
                    L("sticky: removed own package");
                }
            } catch (RuntimeException ignored) { }
        }
        void saveSticky() {
            try {
                getSharedPreferences("duo", MODE_PRIVATE).edit()
                        .putStringSet("sticky_pkgs", new java.util.HashSet<String>(stickyPkgs)).apply();
            } catch (RuntimeException ignored) { }
        }
        static final long ROTATION_SETTLE_MS = 1500;
        final Runnable immersiveConfirm = new Runnable() {
            @Override public void run() {
                if (!navKnown || navVisible || healing) return;
                long since = SystemClock.uptimeMillis() - lastTopRotationChange;
                if (since < ROTATION_SETTLE_MS) {
                    handler.postDelayed(this, ROTATION_SETTLE_MS - since + 100);
                    return;
                }
                if (!immersiveTop) {
                    loadSticky();
                    if (lastFront0 != null && stickyPkgs.contains(lastFront0)) {
                        L("d0 immersive but " + lastFront0 + " is sticky: keep sensor");
                        return;
                    }
                    immersiveTop = true;
                    releasePkg = lastFront0;
                    releaseTime = SystemClock.uptimeMillis();
                    L("d0 immersive confirmed (bars hidden, rotation settled) pkg=" + releasePkg);
                    applyHomeRotation();
                }
            }
        };
        String hiddenPkg;   // 바가 숨겨질 때 위 화면 맨 앞 앱
        long lastTouch = -100000;
        int outsideCount;

        View healView;
        boolean healAttached;
        boolean healing;
        long lastHeal = -100000;
        int healCount, autoCount;
        String lastHealWhy;

        final Runnable autoRun = this::autoTry;
        final Runnable swipeRun = this::stepSwipe;
        final Runnable finishRun = this::finishHeal;

        NavHealer() {
            Display d = displayManager.getDisplay(Display.DEFAULT_DISPLAY);
            Context dc = createDisplayContext(d);
            ctx = dc.createWindowContext(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, null);
            wm = ctx.getSystemService(WindowManager.class);
        }

        void attachMonitor() {
            monitor = new View(ctx);
            monitor.setOnTouchListener((v, e) -> {
                if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) {
                    lastTouch = SystemClock.uptimeMillis();
                    outsideCount++;
                }
                return false;
            });
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    1, 1,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.setFitInsetsTypes(0);
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            lp.setTitle("DuoNavWatch-0");
            lp.screenOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
            monLp = lp;
            homePkg = defaultHomePackage();
            try {
                wm.addView(monitor, lp);
                monAttached = true;
                L("nav watch attached d0");
            } catch (RuntimeException e) {
                L("W nav watch attach failed: " + e);
            }
        }

        /**
         * 위 화면 시스템 바 보임 여부(접근성 창 목록 기준, 창 변경 뒤 300ms 디바운스).
         * 전체 화면 앱에서는 상태 표시줄 창이 목록에서 빠지고, 가장자리 쓸기로 바를 잠깐 꺼낸 동안에도
         * 빠진 채로 있다. 앱을 나가 바가 정말 돌아올 때만 '숨김 → 보임'이 된다.
         */
        void onBarsState(boolean vis, String top0) {
            if (!vis) hiddenPkg = top0;
            if (!navKnown) {
                navKnown = true;
                navVisible = vis;
                immersiveTop = false;
                applyHomeRotation();
                if (!vis) handler.postDelayed(immersiveConfirm, IMMERSIVE_CONFIRM_MS);
                L("d0 bars " + (vis ? "visible" : "hidden") + " (initial)");
                return;
            }
            if (vis == navVisible) return;
            navVisible = vis;
            // 풀기 동작이 잠깐 바를 숨기는 동안은 몰입으로 치지 않는다(그사이 방향 요구가 풀려 화면이 돌면 안 됨).
            if (!healing) {
                handler.removeCallbacks(immersiveConfirm);
                if (vis) {
                    if (immersiveTop) {
                        // 요구를 풀자마자 같은 앱에서 바가 돌아왔다면, 그 앱은 '가로면 전체 화면, 아니면 세로 요구' 식이라
                        // 풀기와 걸기가 끝없이 반복된다(유튜브). 그런 앱은 전체 화면이어도 계속 센서를 따르게 기억해 둔다.
                        // 회전 통일이 꺼져 있으면 우리가 방향을 요구하지 않으므로 왕복도 우리 탓이 아니다 — 기억하지 않는다.
                        if (featRotation && releasePkg != null && releasePkg.equals(top0) && !releasePkg.equals(getPackageName())
                                && SystemClock.uptimeMillis() - releaseTime < LOOP_WINDOW_MS) {
                            loadSticky();
                            if (stickyPkgs.add(releasePkg)) {
                                saveSticky();
                                L("d0 loop detected: " + releasePkg + " keeps following sensor even when fullscreen");
                            }
                        }
                        immersiveTop = false;
                        applyHomeRotation();
                    }
                } else {
                    // 화면이 도는 동안에는 시스템이 상태 표시줄 창을 잠깐 숨긴다. 그걸 몰입으로 보고 방향 요구를 풀면
                    // 앱 요구와 우리 요구가 번갈아 먹어 화면이 계속 돈다(1.7~1.8 버그). 가라앉은 뒤 다시 확인한다.
                    handler.postDelayed(immersiveConfirm, IMMERSIVE_CONFIRM_MS);
                }
            }
            L("d0 bars " + (vis ? "visible" : "hidden") + (healing ? " (during heal)" : "") + " front=" + top0 + " hiddenPkg=" + hiddenPkg);
            if (!vis) {
                handler.removeCallbacks(autoRun);
            } else if (featAutoHeal && !healing) {
                // 같은 앱 안에서 바가 돌아온 것(가장자리 쓸기로 잠깐 꺼냄 등)은 건드리지 않는다.
                // 그때 풀기를 하면 사용자가 꺼낸 바를 도로 숨기고 진행 중인 쓸기를 끊을 수 있다.
                // 앱을 나가 다른 창(홈 등)이 앞에 왔을 때만 실행한다.
                if (top0 != null && top0.equals(hiddenPkg)) {
                    L("auto heal not needed: same app " + top0);
                    return;
                }
                handler.removeCallbacks(autoRun);
                handler.postDelayed(autoRun, AUTO_DELAY_MS);
            }
        }

        /** 위 화면 앞 앱이 기본 홈이면 감시 창으로 방향을 요구한다(런처가 NOSENSOR 를 요구해 홈만 안 도는 문제). */
        void updateHomeRotation(String front0) {
            if (front0 != null) lastFront0 = front0;
            applyHomeRotation();
        }

        int homeOrientation() {
            // 회전 모드 강제 가로·세로: 몰입 앱이든, 자동 회전 설정이 꺼져 있든 그 방향으로 고정.
            if (forcedOrient != -100) return forcedOrient;
            if (!featRotation) return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
            if (!posture.autoRotateSetting && homeOverride == null) return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
            if (immersiveTop && homeOverride == null) return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
            if ("portrait".equals(homeOverride)) return ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
            if ("landscape".equals(homeOverride)) return ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
            return ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR;
        }

        void applyHomeRotation() {
            if (!monAttached || monLp == null) return;
            int o = homeOrientation();
            if (o == monLp.screenOrientation) return;
            L("d0 home rotation " + orientationName(monLp.screenOrientation) + " -> " + orientationName(o) + " front=" + lastFront0);
            monLp.screenOrientation = o;
            try {
                wm.updateViewLayout(monitor, monLp);
            } catch (RuntimeException e) {
                L("W d0 orientation update failed: " + e);
            }
        }

        void setHomeOverride(String v) {
            homeOverride = ("portrait".equals(v) || "landscape".equals(v) || "sensor".equals(v)) ? v : null;
            homePkg = defaultHomePackage();
            L("home override " + homeOverride);
            applyHomeRotation();
        }

        void autoTry() {
            if (healing || !navVisible || !connected) return;
            long now = SystemClock.uptimeMillis();
            if (now - lastHeal < AUTO_COOLDOWN_MS) {
                L("auto heal skipped (cooldown " + (now - lastHeal) + "ms)");
                return;
            }
            long sinceTouch = now - lastTouch;
            if (sinceTouch < AUTO_QUIET_MS) {
                handler.postDelayed(autoRun, AUTO_QUIET_MS - sinceTouch + 50);
                return;
            }
            autoCount++;
            heal("auto");
        }

        /** 풀기 동작 한 번 (임시 창 → 숨김 → 쓸기 → 떼기). */
        void heal(String why) {
            if (healing) {
                L("heal(" + why + ") ignored: already healing");
                return;
            }
            healCount++;
            lastHealWhy = why;
            L("heal start (" + why + ")");
            handler.removeCallbacks(autoRun);
            if (!stepAttach()) {
                healing = false;
                return;
            }
            handler.postDelayed(swipeRun, HEAL_SWIPE_DELAY_MS);
            handler.postDelayed(finishRun, HEAL_SWIPE_DELAY_MS + HEAL_SWIPE_MS + HEAL_REMOVE_AFTER_MS);
        }

        void finishHeal() {
            stepRemove();
            L("heal done");
        }

        boolean stepAttach() {
            if (healAttached) return true;
            healing = true;
            healView = new View(ctx);
            healView.setOnTouchListener((v, e) -> true);   // 쓸기를 받아 아래 앱에 안 넘김
            final View hv = healView;
            healView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) {
                    WindowInsetsController c = v.getWindowInsetsController();
                    if (c == null) {
                        L("W heal window: no insets controller");
                        return;
                    }
                    c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    c.hide(WindowInsets.Type.navigationBars());
                    L("heal window attached, nav hide requested");
                }
                @Override public void onViewDetachedFromWindow(View v) { }
            });
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    HEAL_H_PX,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    // NOT_FOCUSABLE 없음: 이 창이 포커스를 받아 내비 바를 제어해야 한다.
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP;
            lp.setFitInsetsTypes(0);
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            lp.setTitle("DuoNavHeal-0");
            try {
                wm.addView(hv, lp);
                healAttached = true;
                return true;
            } catch (RuntimeException e) {
                L("W heal window attach failed: " + e);
                healView = null;
                healing = false;
                return false;
            }
        }

        void stepSwipe() {
            try {
                DisplayMetrics m = new DisplayMetrics();
                ctx.getDisplay().getRealMetrics(m);
                float x = m.widthPixels / 2f;
                float y0 = 1;                       // 위쪽 가장자리에서 아래로 (런처의 쓸어올리기 구역 밖)
                float y1 = y0 + HEAL_SWIPE_PX;
                Path p = new Path();
                p.moveTo(x, y0);
                p.lineTo(x, y1);
                GestureDescription g = new GestureDescription.Builder()
                        .addStroke(new GestureDescription.StrokeDescription(p, 0, HEAL_SWIPE_MS))
                        .setDisplayId(Display.DEFAULT_DISPLAY)
                        .build();
                boolean ok = dispatchGesture(g, null, handler);
                L("heal swipe d0 (" + (int) x + "," + (int) y0 + ")->(" + (int) x + "," + (int) y1 + ") dispatched=" + ok);
            } catch (RuntimeException e) {
                L("W heal swipe failed: " + e);
            }
        }

        void stepRemove() {
            handler.removeCallbacks(swipeRun);
            handler.removeCallbacks(finishRun);
            if (healAttached && healView != null) {
                try {
                    wm.removeViewImmediate(healView);
                } catch (RuntimeException e) {
                    L("W heal window remove failed: " + e);
                }
            }
            healAttached = false;
            healView = null;
            if (healing) lastHeal = SystemClock.uptimeMillis();
            healing = false;
        }

        void teardown() {
            handler.removeCallbacks(autoRun);
            stepRemove();
            if (monAttached) {
                try { wm.removeViewImmediate(monitor); } catch (RuntimeException ignored) { }
                monAttached = false;
            }
        }

        void dumpState(PrintWriter pw) {
            long now = SystemClock.uptimeMillis();
            loadSticky();
            pw.println("sticky(no release)=" + stickyPkgs);
            pw.println("top rotation feature=" + featRotation + " immersiveTop=" + immersiveTop + " d0rot=" + posture.topRotation() + " front0=" + lastFront0
                    + " override=" + homeOverride + " -> d0 " + (monLp == null ? "-" : orientationName(monLp.screenOrientation)));
            pw.println("healer monitor=" + monAttached + " barsKnown=" + navKnown + " barsVisible=" + navVisible
                    + " outsideTouches=" + outsideCount + " sinceTouch=" + (now - lastTouch) + "ms"
                    + " healing=" + healing + " healWin=" + healAttached
                    + " heals=" + healCount + " auto=" + autoCount + " last=" + lastHealWhy + " sinceHeal=" + (now - lastHeal) + "ms");
        }
    }

    // ------------------------------------------------------------------ 아래 화면 회전 (기기 자세)

    void applyStrip(int displayId) {
        Strip st = strips.get(displayId);
        if (st != null) st.apply();
    }

    /** 모든 아래 화면의 창을 스위치에 맞추고(syncWindows → apply) 위 화면 방향 요구도 다시 정한다. */
    void applyAllStrips() {
        for (int i = 0; i < strips.size(); i++) strips.valueAt(i).syncWindows();
        if (healer != null) healer.applyHomeRotation();
    }

    String defaultHomePackage() {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo ri = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null && !"android".equals(ri.activityInfo.packageName)) {
                return ri.activityInfo.packageName;
            }
        } catch (RuntimeException e) {
            L("W resolve HOME failed: " + e);
        }
        return null;
    }

    static String orientationName(int o) {
        switch (o) {
            case ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED: return "UNSPECIFIED";
            case ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR: return "FULL_SENSOR";
            case ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE: return "LANDSCAPE";
            case ActivityInfo.SCREEN_ORIENTATION_PORTRAIT: return "PORTRAIT";
            case ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE: return "REVERSE_LANDSCAPE";
            case ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT: return "REVERSE_PORTRAIT";
            default: return String.valueOf(o);
        }
    }

    final Posture posture = new Posture();

    /**
     * 기기 자세를 읽어 아래 화면에 강제할 방향을 정한다.
     *
     * 센서 값(0~3)은 시스템이 위 화면(display 0)에 쓰는 것과 같은 TYPE_DEVICE_ORIENTATION(27) 값.
     * 이 기기에서 평소 자세 = 90, 책처럼 세워 쥔 자세(위 화면이 오른쪽) = 0.
     * 아래 화면 회전 = (센서 + 3) % 4 :  0 → LANDSCAPE, 270 → PORTRAIT, 90 → REVERSE_PORTRAIT, 180 → REVERSE_LANDSCAPE.
     * (자세와 센서 값의 대응은 위 화면 동작에서 옮겨 온 것. 실물로 돌려 보며 확인 필요.)
     */
    final class Posture implements SensorEventListener {
        static final int TYPE_DEVICE_ORIENTATION = 27;   // Sensor.TYPE_DEVICE_ORIENTATION (숨은 상수)

        SensorManager sm;
        Sensor sensor;
        boolean accelFallback;
        int sensorValue = -1;      // 마지막 자세 값(0~3), 모르면 -1
        int override = -1;         // 시험용 강제 값
        boolean ignoreSettingForTest;  // 시험용: 자동 회전 설정이 꺼져 있어도 강제 (override 해제 때 같이 풀림)
        boolean autoRotateSetting = true;
        long lastSensorTime;

        // 가속도 대체 경로
        int accelCandidate = -1;
        long accelCandidateSince;

        final ContentObserver rotObserver = new ContentObserver(handler) {
            @Override public void onChange(boolean selfChange) {
                readAutoRotate();
                applyAllStrips();
            }
        };

        final BroadcastReceiver debugReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                if (i.hasExtra("home")) {
                    // 위 화면 홈 회전 시험 값만 바꿀 때: --es home portrait|landscape|sensor|off
                    if (healer != null) healer.setHomeOverride(i.getStringExtra("home"));
                    if (!i.hasExtra("sensor")) return;
                }
                ignoreSettingForTest = i.getBooleanExtra("ignore_setting", false);
                setOverride(i.getIntExtra("sensor", -1));
            }
        };

        void start() {
            sm = getSystemService(SensorManager.class);
            if (sm != null) {
                sensor = sm.getDefaultSensor(TYPE_DEVICE_ORIENTATION, true);
                if (sensor == null) sensor = sm.getDefaultSensor(TYPE_DEVICE_ORIENTATION);
                if (sensor == null) {
                    sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
                    accelFallback = sensor != null;
                }
                if (sensor != null) {
                    boolean ok = sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL, handler);
                    L("posture sensor " + sensor.getName() + " type=" + sensor.getType() + " fallback=" + accelFallback + " registered=" + ok);
                } else {
                    L("W posture: no sensor");
                }
            }
            getContentResolver().registerContentObserver(
                    Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION), false, rotObserver);
            readAutoRotate();
            registerReceiver(debugReceiver, new IntentFilter(ACTION_DEBUG_POSTURE), "android.permission.DUMP", handler);
        }

        void stop() {
            if (sm != null) sm.unregisterListener(this);
            try { getContentResolver().unregisterContentObserver(rotObserver); } catch (RuntimeException ignored) { }
            try { unregisterReceiver(debugReceiver); } catch (RuntimeException ignored) { }
        }

        void readAutoRotate() {
            boolean v;
            try {
                v = Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION) != 0;
            } catch (Settings.SettingNotFoundException e) {
                v = true;
            }
            if (v != autoRotateSetting) L("auto-rotate setting " + (v ? "on" : "off"));
            autoRotateSetting = v;
        }

        void setOverride(int v) {
            override = (v >= 0 && v <= 3) ? v : -1;
            if (override < 0) ignoreSettingForTest = false;
            L("posture override " + override + (ignoreSettingForTest ? " (ignore auto-rotate setting)" : ""));
            applyAllStrips();
        }

        int effective() {
            return override >= 0 ? override : sensorValue;
        }

        /** 위 화면(display 0)의 현재 회전(0~3). 모르면 -1. */
        int topRotation() {
            try {
                Display d0 = displayManager != null ? displayManager.getDisplay(Display.DEFAULT_DISPLAY) : null;
                return d0 != null ? d0.getRotation() : -1;
            } catch (RuntimeException e) {
                return -1;
            }
        }

        /** 아래 화면 띠 창에 줄 screenOrientation. 강제하지 않으면 UNSPECIFIED. */
        int secondaryOrientation() {
            // 회전 통일이 꺼져 있어도 회전 모드가 강제 가로·세로면 위 화면(고정됨)을 따라 맞춘다.
            if (!featRotation && forcedOrient == -100) return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
            // 위 화면의 실제 회전을 따라간다(센서 값과 같은 기준: 평소 자세 = 1). 시험용 강제 값이 있으면 그 값.
            int s = override >= 0 ? override : topRotation();
            if (s < 0) s = 1;   // 모르면 평소 자세(위 화면 회전 1 → 아래 화면 0)
            switch ((s + 3) % 4) {
                case 0: return ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
                case 3: return ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
                case 1: return ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT;
                default: return ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE;
            }
        }

        @Override public void onSensorChanged(SensorEvent e) {
            lastSensorTime = SystemClock.uptimeMillis();
            int v;
            if (!accelFallback) {
                v = Math.round(e.values[0]);
                if (v < 0 || v > 3) return;
            } else {
                v = accelRotation(e.values[0], e.values[1], e.values[2]);
                if (v < 0) return;
            }
            if (v == sensorValue) return;
            sensorValue = v;
            L("posture sensor value " + v);
            applyAllStrips();
        }

        /**
         * 가속도로 4방향 판정 (WindowOrientationListener 와 같은 각도 정의: atan2(-x, y)).
         * 히스테리시스: 후보 방향 중심에서 ±30° 안, 기울기가 너무 눕지 않았을 때(수평 성분 ≥ 4m/s²),
         * 같은 후보가 300ms 넘게 이어질 때만 바꾼다.
         */
        int accelRotation(float x, float y, float z) {
            double planar = Math.sqrt(x * x + y * y);
            if (planar < 4.0) { accelCandidate = -1; return -1; }
            double angle = Math.toDegrees(Math.atan2(-x, y));
            if (angle < 0) angle += 360;
            int cand = ((int) Math.round(angle / 90.0)) % 4;
            double off = Math.abs(angle - cand * 90.0);
            if (off > 180) off = 360 - off;
            if (off > 30) { accelCandidate = -1; return -1; }
            long now = SystemClock.uptimeMillis();
            if (cand != accelCandidate) {
                accelCandidate = cand;
                accelCandidateSince = now;
                return -1;
            }
            return (now - accelCandidateSince >= 300) ? cand : -1;
        }

        @Override public void onAccuracyChanged(Sensor s, int a) { }

        void dumpState(PrintWriter pw) {
            pw.println("posture sensor=" + (sensor == null ? "none" : sensor.getName() + "(type " + sensor.getType() + ")")
                    + " fallback=" + accelFallback + " value=" + sensorValue + " override=" + override + (ignoreSettingForTest ? "(ignoreSetting)" : "")
                    + " sinceSensor=" + (lastSensorTime == 0 ? "never" : (SystemClock.uptimeMillis() - lastSensorTime) + "ms")
                    + " autoRotateSetting=" + autoRotateSetting + " rotationFeature=" + featRotation + " rotationMode=" + rotationMode(SwipeHomeService.this)
                    + " -> secondary " + orientationName(secondaryOrientation()));
        }
    }

    // ------------------------------------------------------------------ 최근 앱 목록 (1.13)

    final ArrayList<String> recentPkgs = new ArrayList<>();

    void loadRecent() {
        recentPkgs.clear();
        String v = getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PREF_RECENT, "");
        for (String p : v.split(",")) if (!p.isEmpty() && !recentPkgs.contains(p)) recentPkgs.add(p);
    }

    void saveRecent() {
        ArrayList<String> keep = new ArrayList<>(recentPkgs);
        keep.removeAll(seededPkgs);   // 시험용으로 넣은 항목은 저장하지 않는다
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(PREF_RECENT, android.text.TextUtils.join(",", keep)).apply();
    }

    /** 시험용: 설치된 실행 가능 앱 n 개를 목록 끝에 임시로 넣는다(저장 안 함, 실행 안 함). */
    final java.util.Set<String> seededPkgs = new java.util.HashSet<>();

    void seedRecent(int n) {
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        int added = 0;
        for (ResolveInfo ri : getPackageManager().queryIntentActivities(q, 0)) {
            if (added >= n || recentPkgs.size() >= RECENT_MAX) break;
            String p = ri.activityInfo.packageName;
            if (recentPkgs.contains(p) || p.equals(getPackageName())) continue;
            recentPkgs.add(p);
            seededPkgs.add(p);
            added++;
        }
        L("seed: added " + added + " test items (not saved)");
        refreshPanels();
    }

    void unseedRecent() {
        recentPkgs.removeAll(seededPkgs);
        L("unseed: removed " + seededPkgs.size());
        seededPkgs.clear();
        refreshPanels();
    }

    /** 앞에 보인 앱을 최근 목록 맨 앞으로. 우리·홈·systemui·실행 인텐트 없는 앱은 뺀다. */
    void touchRecent(String pkg) {
        if (pkg == null) return;
        if (!recentPkgs.isEmpty() && recentPkgs.get(0).equals(pkg)) return;
        if (pkg.equals(getPackageName()) || pkg.equals("com.android.systemui") || pkg.equals(defaultHomePackage())) return;
        if (getPackageManager().getLaunchIntentForPackage(pkg) == null) return;
        recentPkgs.remove(pkg);
        recentPkgs.add(0, pkg);
        while (recentPkgs.size() > RECENT_MAX) recentPkgs.remove(recentPkgs.size() - 1);
        saveRecent();
        refreshPanels();
    }

    /** 화면별 마지막 앞 앱. 앞 앱이 바뀐 화면만 최근 목록에 올린다(두 화면 앱이 번갈아 맨 앞을 다투지 않게). */
    final SparseArray<String> lastFront = new SparseArray<>();

    void frontChanged(int displayId, String pkg) {
        if (pkg == null) return;
        if (pkg.equals(lastFront.get(displayId))) return;
        lastFront.put(displayId, pkg);
        touchRecent(pkg);
    }

    void refreshPanels() {
        for (int i = 0; i < strips.size(); i++) {
            Strip st = strips.valueAt(i);
            // 떠 있든 대기 중이든 바로 다시 그려 둔다(띄울 때 지연 없게)
            if (st.panel != null && st.panel.attached) { st.panel.updateButtons(); st.panel.rebuild(); }
        }
    }

    // ------------------------------------------------------------------ 패널 기능 버튼 (1.14)

    // ---- 1.25 회전 버튼으로 돈 뒤 패널 다시 열기
    //   버튼을 누르면 reopenDisplay 에 예약. 1.5초 안에 그 화면이 돌아 패널이 닫히면(hideNow "rotation") reopenHidden,
    //   그 뒤 화면 변경이 REOPEN_SETTLE_MS 동안 없으면 새 방향 배치로 바로(슬라이드 없이) 다시 연다(닫힌 뒤 최대 3초).
    //   1.5초 안에 안 돌면 예약을 버린다(방향이 그대로인 전환: 패널은 열린 채 글자만 바뀜).
    //   사용자가 패널을 닫거나(hide) 다른 경로로 열면 예약을 버린다. 기기 회전·타일·설정 화면으로 바뀐 회전은 예약이 없어 닫힌 채.
    static final long REOPEN_ROTATE_WAIT_MS = 1500, REOPEN_SETTLE_MS = 250, REOPEN_MAX_MS = 3000;
    int reopenDisplay = -1;
    long reopenArmedAt, reopenHiddenAt;
    boolean reopenHidden;
    /** 예약할 때 그 화면의 앞 앱. 다시 열 때 다르면(그사이 앱을 열거나 홈으로 감) 다시 열지 않는다. */
    String reopenFront;

    String frontOn(int displayId) {
        try {
            return frontPackage(getWindowsOnAllDisplays().get(displayId), null);
        } catch (RuntimeException e) {
            return null;
        }
    }
    final Runnable reopenExpire = () -> {
        if (reopenDisplay >= 0 && !reopenHidden) {
            L("panel reopen dropped: no rotation in " + REOPEN_ROTATE_WAIT_MS + "ms (panel stays open)");
            reopenDisplay = -1;
        }
    };
    final Runnable reopenRun = this::reopenPanel;

    /** 정리(HandleFix)의 포커스 되돌리기 탭 뒤: 패널이 키로 조작되던 중이면 선택을 되살린다. */
    void restorePanelKeyFocus(int displayId) {
        Strip st = strips.get(displayId);
        if (st != null && st.panel != null && st.panel.restoreKeyFocus()) L("panel key focus restored d" + displayId);
    }

    void cancelPanelReopen(String why) {
        if (reopenDisplay < 0) return;
        L("panel reopen cancelled: " + why);
        reopenDisplay = -1;
        reopenHidden = false;
        handler.removeCallbacks(reopenExpire);
        handler.removeCallbacks(reopenRun);
    }

    /** onDisplayChanged 에서: 예약된 화면이 회전으로 닫혔거나(hiddenNow) 아직 회전 중이면 다시 열기를 미룬다. */
    void onDisplayChangedForReopen(int displayId, boolean hiddenNow) {
        if (reopenDisplay < 0) return;
        long now = SystemClock.uptimeMillis();
        if (hiddenNow && displayId == reopenDisplay && !reopenHidden && now - reopenArmedAt <= REOPEN_ROTATE_WAIT_MS) {
            reopenHidden = true;
            reopenHiddenAt = now;
            handler.removeCallbacks(reopenExpire);
            L("panel reopen: closed by rotation " + (now - reopenArmedAt) + "ms after button, waiting to settle");
        }
        if (reopenHidden) {
            handler.removeCallbacks(reopenRun);
            handler.postDelayed(reopenRun, REOPEN_SETTLE_MS);
        }
    }

    void reopenPanel() {
        int d = reopenDisplay;
        boolean hidden = reopenHidden;
        long since = SystemClock.uptimeMillis() - reopenHiddenAt;
        reopenDisplay = -1;
        reopenHidden = false;
        handler.removeCallbacks(reopenExpire);
        if (d < 0 || !hidden) return;
        Strip st = strips.get(d);
        if (since > REOPEN_MAX_MS || st == null || st.panel == null || !st.attached || !featGestures || !featRecentsPanel) {
            L("panel reopen skipped d" + d + " (since=" + since + "ms attached=" + (st != null && st.attached) + ")");
            return;
        }
        if (st.panel.showing) return;
        String front = frontOn(d);
        // 회전 직후에는 창 목록에서 앞 앱이 잠깐 안 잡힐 수 있다(기기: launcher3 -> null) → 둘 다 알 때만 비교
        if (front != null && reopenFront != null && !front.equals(reopenFront)) {
            L("panel reopen skipped d" + d + ": front app changed " + reopenFront + " -> " + front);
            return;
        }
        st.panel.instantNext = true;
        st.panel.show("reopen after rotation " + since + "ms");
    }

    /** "회전: …" 버튼: 타일과 같은 순환(건너뜀·거부 안내는 토스트). displayId = 패널이 있는 화면(돌면 다시 연다). */
    void panelCycleRotation(int displayId) {
        handler.removeCallbacks(reopenRun);
        handler.removeCallbacks(reopenExpire);
        reopenDisplay = displayId;
        reopenHidden = false;
        reopenArmedAt = SystemClock.uptimeMillis();
        reopenFront = frontOn(displayId);
        handler.postDelayed(reopenExpire, REOPEN_ROTATE_WAIT_MS);
        panelCycleRotation();
    }

    void panelCycleRotation() {
        String r = cycleRotationMode("panel");   // 패널 다시 그리기는 setRotationMode 끝에서 한다
        if (r != null) android.widget.Toast.makeText(getApplicationContext(), r, android.widget.Toast.LENGTH_LONG).show();
    }

    /**
     * "위 화면 최근 앱" 버튼: 위 화면에 시스템 최근 앱을 띄우고, 게임패드로 카드를 고를 수 있게 위 화면을 포커스 화면으로 만든다.
     * 그 뒤 최근 앱 화면은 사용자가 위에서 직접 닫는다(자동으로 닫지 않음).
     */
    void panelRecentsTop() {
        boolean ok = performGlobalAction(GLOBAL_ACTION_RECENTS);
        L("recents-top: GLOBAL_ACTION_RECENTS ok=" + ok);
        if (ok && RECENTS_TOP_MOVES_FOCUS) handler.postDelayed(() -> focusTopDisplay("recents-top"), 450);
    }

    /** 최근 앱을 띄운 뒤 위 화면으로 포커스 화면을 옮긴다(최근 앱만으로는 안 옮겨짐 — 1.14 확인). */
    static final boolean RECENTS_TOP_MOVES_FOCUS = true;

    View focusView;
    String focusTopResult;

    /**
     * "포커스 위로": 위 화면(display 0)을 포커스 화면(mTopFocusedDisplayId)으로 만든다.
     * 위 화면 위쪽 가장자리 근처에 24px 짜리 포커스 가능·터치 가능 투명 오버레이를 잠깐 붙이고, 그 한가운데에 짧은 탭을
     * 주입한다(탭은 오버레이가 먹어서 아래 앱·최근 앱 카드에 안 간다). 실제 탭이 들어간 화면이 포커스 화면이 되는 것을 이용.
     * 150ms 뒤 오버레이를 떼면 창 포커스는 위 화면 앱으로 돌아가고 포커스 화면은 0 으로 남는다.
     * 화면 아래쪽은 런처 쓸어올리기 구역이라 피하고, 인셋 조작은 하지 않는다.
     */
    void focusTopDisplay(String why) {
        focusDisplay(Display.DEFAULT_DISPLAY, why);
    }

    /**
     * 그 화면을 입력 포커스 화면으로(1.24 에서 화면 번호를 받게 넓힘). 위 화면은 예전처럼 healer 의 창 컨텍스트,
     * 아래 화면은 그 띠(Strip)의 창 컨텍스트에 24px 투명 창을 붙이고 그 한가운데에 탭(탭은 우리 창이 먹는다).
     */
    void focusDisplay(final int displayId, String why) {
        if (focusView != null) return;
        final Context fctx;
        final WindowManager fwm;
        if (displayId == Display.DEFAULT_DISPLAY) {
            if (healer == null) return;
            fctx = healer.ctx;
            fwm = healer.wm;
        } else {
            Strip st = strips.get(displayId);
            if (st == null) return;
            fctx = st.winCtx;
            fwm = st.wm;
        }
        final int size = 24;
        DisplayMetrics m = new DisplayMetrics();
        displayManager.getDisplay(displayId).getRealMetrics(m);
        final int x = m.widthPixels / 2 - size / 2;
        final int y = 70;   // 위 화면 상태 표시줄(55px) 바로 아래. 아래 화면도 같은 자리(가장자리 제스처 구역 밖)
        final View v = new View(fctx);
        v.setOnTouchListener((vv, e) -> true);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                size, size,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.x = x;
        lp.y = y;
        lp.setFitInsetsTypes(0);
        lp.setTitle(displayId == Display.DEFAULT_DISPLAY ? "DuoFocusTop-0" : "DuoFocus-" + displayId);
        try {
            fwm.addView(v, lp);
        } catch (RuntimeException e) {
            focusTopResult = "attach failed " + e;
            L("focus-top (" + why + "): " + focusTopResult);
            return;
        }
        focusView = v;
        final Runnable remove = () -> {
            if (focusView != v) return;
            try { fwm.removeViewImmediate(v); } catch (RuntimeException ignored) { }
            focusView = null;
        };
        handler.postDelayed(remove, 1500);   // 안전장치
        handler.postDelayed(() -> {
            if (focusView != v) return;
            Path p = new Path();
            p.moveTo(x + size / 2f, y + size / 2f);
            GestureDescription g = new GestureDescription.Builder()
                    .addStroke(new GestureDescription.StrokeDescription(p, 0, 40))
                    .setDisplayId(displayId)
                    .build();
            boolean ok = dispatchGesture(g, new GestureResultCallback() {
                @Override public void onCompleted(GestureDescription gd) { handler.postDelayed(remove, 150); }
                @Override public void onCancelled(GestureDescription gd) { handler.postDelayed(remove, 150); }
            }, handler);
            focusTopResult = "d" + displayId + " tap (" + (x + size / 2) + "," + (y + size / 2) + ") dispatched=" + ok + " (" + why + ")";
            L("focus: " + focusTopResult);
            if (!ok) handler.post(remove);
        }, 100);
    }

    /** 시험용: 그 화면 내비 바 보임 여부를 여러 방법으로 읽어 기록에 찍는다. */
    void probeImmersive(int displayId) {
        Display d = displayManager.getDisplay(displayId);
        if (d == null) { L("probe2: no display " + displayId); return; }
        int[] types = {WindowManager.LayoutParams.TYPE_APPLICATION,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.TYPE_WALLPAPER};
        for (int t : types) {
            try {
                Context wc = createDisplayContext(d).createWindowContext(t, null);
                WindowInsets in = wc.getSystemService(WindowManager.class).getCurrentWindowMetrics().getWindowInsets();
                int nav = WindowInsets.Type.navigationBars();
                L("probe2 d" + displayId + " type=" + t + " navVisible=" + in.isVisible(nav) + " nav=" + in.getInsets(nav)
                        + " navIgnVis=" + in.getInsetsIgnoringVisibility(nav)
                        + " sysGest=" + in.getInsets(WindowInsets.Type.systemGestures()));
            } catch (RuntimeException e) {
                L("probe2 d" + displayId + " type=" + t + " failed: " + e);
            }
        }
    }

    // ------------------------------------------------------------------ 볼륨 동기화 리모컨 (1.21)

    final VolRemote volRemote = new VolRemote();

    /**
     * 1.21 볼륨 동기화는 단독 앱 Duo Vol Sync(org.duo.volsync 2.0)로 옮겼다. 여기는 패널 버튼용 얇은 리모컨.
     * content://org.duo.volsync 의 call("state") / call("set_enabled") 를 부른다.
     * 상대 프로세스가 죽어 있으면 띄우느라 수백 ms 걸리므로 UI 스레드에서 부르지 않는다:
     * 백그라운드 스레드 하나에서 부르고 결과는 handler(메인)로 넘긴다.
     */
    final class VolRemote {
        final android.net.Uri uri = android.net.Uri.parse("content://org.duo.volsync");
        final java.util.concurrent.ExecutorService exec = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "volremote");
            t.setDaemon(true);
            return t;
        });
        /** 마지막으로 읽은 켜짐 여부(null = 아직 모름). 메인 스레드에서만 바꾼다. */
        Boolean lastEnabled;
        /** false 면 단독 앱이 없거나 Provider 를 못 부름 → 버튼 숨김. */
        boolean available = true;
        String lastError;
        long lastMs;

        /** 백그라운드: 지금 상태. 실패하면 예외. */
        boolean callState() {
            Bundle b = getContentResolver().call(uri, "state", null, null);
            if (b == null || !b.containsKey("enabled")) throw new IllegalStateException("bad state reply " + b);
            return b.getBoolean("enabled");
        }

        /** 상태를 읽어 lastEnabled/available 을 갱신하고 done 을 메인에서 부른다. */
        void refresh(Runnable done) {
            exec.execute(() -> {
                long t0 = SystemClock.uptimeMillis();
                Boolean r = null;
                String err = null;
                try { r = callState(); } catch (RuntimeException e) { err = String.valueOf(e); }
                post(r, err, SystemClock.uptimeMillis() - t0, done);
            });
        }

        /** 지금 상태를 다시 읽고 반대로 set_enabled. */
        void toggle(Runnable done) {
            exec.execute(() -> {
                long t0 = SystemClock.uptimeMillis();
                Boolean r = null;
                String err = null;
                try {
                    boolean cur = callState();
                    Bundle ex = new Bundle();
                    ex.putBoolean("enabled", !cur);
                    Bundle b = getContentResolver().call(uri, "set_enabled", null, ex);
                    if (b == null || !b.containsKey("enabled")) throw new IllegalStateException("bad set_enabled reply " + b);
                    r = b.getBoolean("enabled");
                } catch (RuntimeException e) { err = String.valueOf(e); }
                post(r, err, SystemClock.uptimeMillis() - t0, done);
            });
        }

        void post(Boolean r, String err, long ms, Runnable done) {
            handler.post(() -> {
                lastMs = ms;
                if (r != null) { lastEnabled = r; available = true; lastError = null; }
                else { available = false; lastError = err; L("volremote unavailable: " + err); }
                if (done != null) done.run();
            });
        }

        void dumpState(PrintWriter pw) {
            pw.println("volremote available=" + available + " lastEnabled=" + lastEnabled + " lastMs=" + lastMs
                    + " lastError=" + lastError);
        }
    }

    // ------------------------------------------------------------------ PIP ✕ 버튼 그리기

    static final class CloseButtonView extends View {
        final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);

        CloseButtonView(Context c) {
            super(c);
            bg.setColor(0xB3000000);
            fg.setColor(0xFFFFFFFF);
            fg.setStyle(Paint.Style.STROKE);
            fg.setStrokeCap(Paint.Cap.ROUND);
            fg.setStrokeWidth(2.5f * c.getResources().getDisplayMetrics().density);
            setClickable(true);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float r = Math.min(w, h) / 2f;
            canvas.drawCircle(w / 2f, h / 2f, r, bg);
            float a = r * 0.42f;
            canvas.drawLine(w / 2f - a, h / 2f - a, w / 2f + a, h / 2f + a, fg);
            canvas.drawLine(w / 2f + a, h / 2f - a, w / 2f - a, h / 2f + a, fg);
        }
    }

    // ------------------------------------------------------------------ 알약 그리기

    static final class PillView extends View {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF rect = new RectF();
        final float pillW, pillH;
        boolean pillVisible = true;

        PillView(Context c, float density) {
            super(c);
            pillW = PILL_W_DP * density;
            pillH = PILL_H_DP * density;
            paint.setColor(0xF2FFFFFF);   // 위 화면 시스템 핸들처럼 흰색
        }

        /** 150ms 동안 서서히 사라지거나 나타난다. */
        void setPillVisible(boolean v) {
            if (v == pillVisible) return;
            pillVisible = v;
            animate().cancel();
            animate().alpha(v ? 1f : 0f).setDuration(150).start();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = Math.min(pillW, getWidth() * 0.5f);
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            rect.set(cx - w / 2f, cy - pillH / 2f, cx + w / 2f, cy + pillH / 2f);
            canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, paint);
        }
    }
}
