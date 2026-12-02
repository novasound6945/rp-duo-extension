package org.duo.swipehome;

import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import android.view.Display;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * 두 화면을 쓰는 앱 기억(1.26).
 *
 * 띠의 '같은 앱이 두 화면을 쓰는 중'(Strip.gameOff) 판정이 참이 된 앱 패키지를 prefs "dual_apps" 에 최근 순으로 둔다(최대 MAX).
 * 쓰는 곳:
 *   - 패널에서 그런 앱을 누르면 아래가 아니라 위 화면(display 0)에서 연다(RecentsPanel.open).
 *   - 그런 앱의 본 화면이 아래 화면에만 떠 있고 위 화면 앞 앱은 다른 것인 상태가 FIX_DELAY_MS 이어지면 위 화면으로 옮긴다
 *     (두 화면 앱은 본 화면이 아래에서 시작되면 위 화면을 쓰지 않고, 위 화면 최근 앱에서 골라도 태스크가 아래 화면에 있어 그 자리에서만 앞으로 온다 —
 *     1.25 사용자 보고, Azahar). 같은 앱은 FIX_REPEAT_MS 안에 다시 옮기지 않고, 옮기기가 확인되지 않으면 그만둔다.
 *     위 화면에 있던 다른 앱은 그대로 뒤로 간다(아래 화면은 두 화면 앱이 곧 쓰므로 내려 주지 않는다).
 *   - 맞바꾸기: 위 화면의 그런 앱을 아래로 내리는 방향은 막는다(ScreenSwap.state).
 */
final class DualApps {
    static final String PREF = "dual_apps";
    static final int MAX = 40;
    static final long FIX_DELAY_MS = 1000, FIX_REPEAT_MS = 30000;

    final SwipeHomeService svc;
    final List<String> list = new ArrayList<>();
    final HashMap<String, Long> lastFix = new HashMap<>();
    String lastResult = "-";
    /** 바로잡기를 기다리는 앱과 화면. */
    String pendingPkg;
    int pendingDisplay = -1;
    boolean fixing;

    DualApps(SwipeHomeService svc) { this.svc = svc; }

    void load() {
        list.clear();
        String v = Features.prefs(svc).getString(PREF, "");
        PackageManager pm = svc.getPackageManager();
        boolean dropped = false;
        for (String p : v.split(",")) {
            if (p.isEmpty() || list.contains(p)) continue;
            try {
                pm.getPackageInfo(p, 0);
                list.add(p);
            } catch (PackageManager.NameNotFoundException e) {
                dropped = true;   // 지워진 앱은 정리
            }
        }
        if (dropped) save();
    }

    void save() {
        Features.prefs(svc).edit().putString(PREF, String.join(",", list)).apply();
    }

    boolean contains(String pkg) { return pkg != null && list.contains(pkg); }

    /** 두 화면을 쓰는 것을 봤다(gameOff 가 참이 될 때). */
    void remember(String pkg) {
        if (pkg == null || pkg.equals(svc.getPackageName()) || pkg.equals(svc.defaultHomePackage())) return;
        if (!list.isEmpty() && list.get(0).equals(pkg)) return;
        boolean isNew = !list.remove(pkg);
        list.add(0, pkg);
        while (list.size() > MAX) list.remove(list.size() - 1);
        save();
        if (isNew) svc.L("dual-screen app remembered: " + pkg);
    }

    void remove(String pkg) {
        if (list.remove(pkg)) { save(); svc.L("dual-screen app removed: " + pkg); }
    }

    void clear() {
        list.clear();
        lastFix.clear();
        save();
        svc.L("dual-screen apps cleared");
    }

    /**
     * 창 평가 때(메인 스레드): 아래 화면 앞 앱 bottom 이 기억된 앱인데 위 화면 앞 앱이 다르고 두 화면을 쓰고 있지 않으면 바로잡기를 예약.
     * 조건이 풀리면 예약을 버린다.
     */
    void onEvaluated(int bottomDisplay, String top0, String bottom, boolean bothScreens) {
        boolean wrong = contains(bottom) && !bothScreens && !bottom.equals(top0);
        if (!wrong) {
            if (pendingPkg != null) {
                svc.handler.removeCallbacks(fixRun);
                pendingPkg = null;
            }
            return;
        }
        if (bottom.equals(pendingPkg) || fixing) return;
        Long t = lastFix.get(bottom);
        if (t != null && SystemClock.uptimeMillis() - t < FIX_REPEAT_MS) return;
        pendingPkg = bottom;
        pendingDisplay = bottomDisplay;
        svc.handler.removeCallbacks(fixRun);
        svc.handler.postDelayed(fixRun, FIX_DELAY_MS);
        svc.L("dual-screen app " + bottom + " only on d" + bottomDisplay + " (top=" + top0 + "), move up in " + FIX_DELAY_MS + "ms if it stays");
    }

    final Runnable fixRun = this::fix;

    void cancelPending(String why) {
        if (pendingPkg == null) return;
        svc.handler.removeCallbacks(fixRun);
        svc.L("dual-screen fix " + pendingPkg + " cancelled: " + why);
        pendingPkg = null;
    }

    void fix() {
        final String pkg = pendingPkg;
        final int d = pendingDisplay;
        pendingPkg = null;
        if (pkg == null || !svc.connected || !svc.featDualTop) return;
        if (svc.screenSwap.busy) { lastResult = "skipped: swap busy"; return; }
        // 그사이 앱이 스스로 두 화면을 잡았거나 상태가 바뀌었으면 그만
        String bottom = svc.screenSwap.front(d), top = svc.screenSwap.front(Display.DEFAULT_DISPLAY);
        if (!pkg.equals(bottom) || pkg.equals(top) || svc.screenSwap.usesBothScreens(d)) {
            lastResult = "not needed: d0=" + top + " d" + d + "=" + bottom;
            svc.L("dual-screen fix " + pkg + ": " + lastResult);
            return;
        }
        lastFix.put(pkg, SystemClock.uptimeMillis());
        fixing = true;
        svc.L("dual-screen fix: move " + pkg + " d" + d + " -> d0 (top was " + top + ")");
        if (!svc.screenSwap.launch(pkg, Display.DEFAULT_DISPLAY)) {
            fixing = false;
            lastResult = "failed: cannot launch " + pkg + " on d0";
            svc.L("dual-screen fix " + lastResult);
            return;
        }
        svc.screenSwap.waitFront(Display.DEFAULT_DISPLAY, pkg, ok -> {
            fixing = false;
            lastResult = (ok ? "ok: " : "failed (not confirmed): ") + pkg + " -> d0";
            svc.L("dual-screen fix " + lastResult);
        });
    }

    String summary() {
        return "dualapps(" + list.size() + ")=" + list + " dualTop=" + svc.featDualTop + " pending=" + (pendingPkg == null ? "-" : pendingPkg) + " last=" + lastResult;
    }
}
