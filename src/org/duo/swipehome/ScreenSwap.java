package org.duo.swipehome;

import android.app.ActivityOptions;
import android.content.Intent;
import android.os.SystemClock;
import android.util.SparseArray;
import android.view.Display;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.List;

/**
 * 화면 맞바꾸기 (1.24): 위 화면(display 0) 맨 앞 앱과 아래 화면 맨 앞 앱의 자리를 바꾼다.
 *
 * 옮기는 방법은 최근 앱 패널이 앱을 여는 방식과 같다: 그 앱의 실행 인텐트 + NEW_TASK + NO_USER_ACTION + setLaunchDisplayId.
 * 이미 돌고 있는 태스크면 시스템이 그 태스크를 지정한 화면으로 옮겨 앞에 세운다.
 *
 * 순서와 되돌리기:
 *   두 앱 A(위)·B(아래): A 를 아래로 → 아래 맨 앞이 A 가 될 때까지 기다림 → B 를 위로 → 위 맨 앞이 B 가 될 때까지 기다림.
 *     A 가 안 옮겨지면 거기서 멈춘다(아무것도 바뀌지 않음). B 가 안 옮겨지면 A 를 위로 되돌린다(처음 모습으로).
 *   한쪽이 홈: 앱만 반대쪽으로 옮기고(확인), 앱이 있던 화면에 홈을 띄운다. 안 옮겨지면 홈을 띄우지 않는다.
 * 결과는 기록(L)과 lastResult 에 남긴다.
 */
final class ScreenSwap {
    static final long WAIT_MS = 2500;
    static final long POLL_MS = 100;

    final SwipeHomeService svc;
    boolean busy;
    String lastResult = "-";

    ScreenSwap(SwipeHomeService svc) { this.svc = svc; }

    /** 지금 두 화면 상태. */
    static final class State {
        String top, bottom;       // 맨 앞 앱 패키지(모르면 null)
        boolean topHome, bottomHome;
        int bottomDisplay = -1;
        /** null = 바꿀 수 있음, 그 밖은 비활성 이유("both home", "same app", "no lower screen") */
        String disabledReason;
        boolean enabled() { return disabledReason == null; }
        @Override public String toString() {
            return "top=" + top + (topHome ? "(home)" : "") + " bottom=" + bottom + (bottomHome ? "(home)" : "")
                    + " enabled=" + enabled() + (enabled() ? "" : " (" + disabledReason + ")");
        }
    }

    /** 그 화면의 맨 앞 앱 창 패키지(PIP·접근성 오버레이 제외, 이 앱 포함). SwipeHomeService.frontPackage 와 같은 기준. */
    String front(int displayId) {
        try {
            SparseArray<List<AccessibilityWindowInfo>> all = svc.getWindowsOnAllDisplays();
            return SwipeHomeService.frontPackage(all.get(displayId), null);
        } catch (RuntimeException e) {
            svc.L("W swap front d" + displayId + ": " + e);
            return null;
        }
    }

    /**
     * 위 화면 앞 앱이 아래 화면에도 창(Presentation 등)을 띄워 두 화면을 함께 쓰는 중인지. 띠가 터치를 끄는 판정(gameOff)과 같은 기준.
     * 앱 창만 보면 아래 화면의 Presentation 창을 놓쳐(ARMSX2·SKULL 등) 맞바꾸기가 켜지고 화면이 꼬였다(1.24 시험 중 발견).
     */
    boolean usesBothScreens(int bottomDisplay) {
        SwipeHomeService.Strip st = svc.strips.get(bottomDisplay);
        return st != null && st.gameOff;
    }

    int bottomDisplay() {
        return svc.strips.size() > 0 ? svc.strips.keyAt(0) : -1;
    }

    State state() {
        State s = new State();
        s.bottomDisplay = bottomDisplay();
        String home = svc.defaultHomePackage();
        s.top = front(Display.DEFAULT_DISPLAY);
        s.bottom = s.bottomDisplay >= 0 ? front(s.bottomDisplay) : null;
        s.topHome = s.top == null || s.top.equals(home);
        s.bottomHome = s.bottom == null || s.bottom.equals(home);
        if (s.bottomDisplay < 0) s.disabledReason = "no lower screen";
        else if (s.topHome && s.bottomHome) s.disabledReason = "both home";
        else if (!s.topHome && !s.bottomHome && s.top.equals(s.bottom)) s.disabledReason = "same app";
        else if (usesBothScreens(s.bottomDisplay)) s.disabledReason = "app uses both screens";
        // 1.26: 기억된 두 화면 앱을 아래로 내리는 방향은 막는다(아래에만 뜬 그런 앱을 위로 올리는 방향은 허용)
        else if (svc.featDualTop && !s.topHome && svc.dualApps.contains(s.top)) s.disabledReason = "dual-screen app stays on top";
        return s;
    }

    /** 버튼·dump 에서 부른다. 메인 스레드. */
    void swap(String why) {
        if (busy) { svc.L("swap (" + why + ") ignored: busy"); return; }
        final State s = state();
        svc.L("swap start (" + why + ") " + s);
        if (!s.enabled()) {
            finish("not swapped: " + s.disabledReason);
            return;
        }
        busy = true;
        final int d0 = Display.DEFAULT_DISPLAY, d2 = s.bottomDisplay;
        if (s.bottomHome) {
            // 위 앱 → 아래, 위 화면은 홈
            if (!launch(s.top, d2)) { finish("failed: cannot launch " + s.top + " on d" + d2); return; }
            waitFront(d2, s.top, ok -> {
                if (!ok) { finish("failed: " + s.top + " did not move to d" + d2); return; }
                launchHome(d0);
                verifyAndFinish("ok: " + s.top + " -> d" + d2 + ", d0 home", d0, d2, d2);
            });
        } else if (s.topHome) {
            // 아래 앱 → 위, 아래 화면은 홈
            if (!launch(s.bottom, d0)) { finish("failed: cannot launch " + s.bottom + " on d0"); return; }
            waitFront(d0, s.bottom, ok -> {
                if (!ok) { finish("failed: " + s.bottom + " did not move to d0"); return; }
                svc.launchHome(d2);
                verifyAndFinish("ok: " + s.bottom + " -> d0, d" + d2 + " home", d0, d2, d0);
            });
        } else {
            // 두 앱: 위 → 아래, 그다음 아래 → 위. 두 번째가 안 되면 첫 번째를 되돌린다.
            if (!launch(s.top, d2)) { finish("failed: cannot launch " + s.top + " on d" + d2); return; }
            waitFront(d2, s.top, ok1 -> {
                if (!ok1) { finish("failed: " + s.top + " did not move to d" + d2 + " (nothing changed)"); return; }
                if (!launch(s.bottom, d0)) { rollback(s, "cannot launch " + s.bottom + " on d0"); return; }
                waitFront(d0, s.bottom, ok2 -> {
                    if (!ok2) { rollback(s, s.bottom + " did not move to d0"); return; }
                    verifyAndFinish("ok: swapped " + s.top + " <-> " + s.bottom, d0, d2, -1);
                });
            });
        }
    }

    void rollback(State s, String reason) {
        svc.L("swap: " + reason + " -> move " + s.top + " back to d0");
        launch(s.top, Display.DEFAULT_DISPLAY);
        waitFront(Display.DEFAULT_DISPLAY, s.top, ok ->
                finish("failed: " + reason + "; rolled back " + (ok ? "ok" : "(top app not confirmed)")));
    }

    /**
     * focusTo: 한쪽이 홈인 맞바꾸기는 앱을 옮긴 다음 빈 쪽에 홈을 띄우므로 입력 포커스가 홈 쪽으로 간다(1.24 시험 중 발견, 6/6).
     * 홈이 뜬 뒤 옮긴 앱이 있는 화면으로 포커스를 보낸다(우리 투명 창에 탭, 앱은 건드리지 않음). -1 이면 그대로
     * (두 앱 맞바꾸기는 마지막으로 옮긴 위 화면 앱에 포커스가 간다).
     */
    void verifyAndFinish(String msg, int d0, int d2, int focusTo) {
        svc.handler.postDelayed(() -> {
            if (focusTo >= 0) svc.focusDisplay(focusTo, "swap");
            svc.handler.postDelayed(() -> finish(msg + " [now d0=" + front(d0) + " d" + d2 + "=" + front(d2) + "]"
                    + (focusTo >= 0 ? " focus->d" + focusTo : "")), 350);
        }, 400);
    }

    void finish(String result) {
        busy = false;
        lastResult = result;
        svc.L("swap " + result);
    }

    interface Done { void run(boolean ok); }

    /** displayId 의 맨 앞 앱이 pkg 가 될 때까지 기다린다(최대 WAIT_MS). */
    void waitFront(int displayId, String pkg, Done done) {
        final long t0 = SystemClock.uptimeMillis();
        Runnable check = new Runnable() {
            @Override public void run() {
                if (!svc.connected) { busy = false; return; }
                if (pkg.equals(front(displayId))) {
                    svc.L("swap: " + pkg + " front on d" + displayId + " after " + (SystemClock.uptimeMillis() - t0) + "ms");
                    done.run(true);
                } else if (SystemClock.uptimeMillis() - t0 >= WAIT_MS) {
                    done.run(false);
                } else {
                    svc.handler.postDelayed(this, POLL_MS);
                }
            }
        };
        svc.handler.postDelayed(check, POLL_MS);
    }

    /** 실행 인텐트로 그 화면에 띄운다(돌고 있는 태스크면 옮겨 온다). */
    boolean launch(String pkg, int displayId) {
        Intent i = svc.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) { svc.L("swap: no launch intent for " + pkg); return false; }
        // NO_USER_ACTION: 지금 그 화면 앞 앱이 userLeaving 으로 PIP 에 들어가지 않게(아래 화면 PIP 는 다루기 어렵다).
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        ActivityOptions o = ActivityOptions.makeBasic();
        o.setLaunchDisplayId(displayId);
        try {
            svc.startActivity(i, o.toBundle());
            svc.L("swap: launch " + pkg + " on d" + displayId);
            return true;
        } catch (RuntimeException e) {
            svc.L("W swap: launch " + pkg + " on d" + displayId + " failed: " + e);
            return false;
        }
    }

    /** 위 화면에 홈. */
    void launchHome(int displayId) {
        Intent h = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        ActivityOptions o = ActivityOptions.makeBasic();
        o.setLaunchDisplayId(displayId);
        try {
            svc.startActivity(h, o.toBundle());
            svc.L("swap: home on d" + displayId);
        } catch (RuntimeException e) {
            boolean ok = svc.performGlobalAction(SwipeHomeService.GLOBAL_ACTION_HOME);
            svc.L("swap: home intent failed (" + e + "), GLOBAL_ACTION_HOME ok=" + ok);
        }
    }
}
