package org.duo.swipehome;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.ActivityOptions;
import android.content.Intent;
import android.graphics.Path;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.SparseArray;
import android.view.Display;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.List;

/**
 * 회전 뒤 예전 방향 자리에 남는 시스템 보조 핸들(SecondaryHomeHandle0/2) 정리 (1.24).
 *
 * 현상: 위 화면 핸들에서 빠른 전환이 시작됐다 취소되면(런처 setEndTarget NEW_TASK → LAST_TASK) 런처는 multipleRegionsEnabled=true,
 * SystemUI 두 내비 바는 mStartingQuickSwitchRotation 을 그대로 남긴다. 그 뒤 화면이 돌면 예전 방향 자리에 보조 핸들이 그려진다.
 * 위 화면이 홈인 채로 핸들을 쓸어도 런처가 제스처를 기록하지 않아 안 풀리고, 앱이 떠 있는 상태에서 똑바로 쓸어 홈으로 가면
 * (setEndTarget HOME) 풀린다. 이 상태는 우리 앱에서 볼 수 없어서 감지 없이 정해진 때에 이 정리를 한다.
 *
 * 동작: 위 화면에 전용 반투명 화면(HandleFixActivity)을 띄움 → 앞에 온 것 확인 → 지금 회전 기준 아래 가장자리 가운데에서
 * x 를 고정한 채 화면 높이의 절반만큼 위로 200ms 쓸기 주입(좌우로 움직이는 쓸기는 절대 넣지 않는다: 빠른 전환이 되어 다른 앱이 뜬다)
 * → 위 화면 앞이 홈이 된 것 확인(최대 1.5초) → 전용 화면이 남아 있으면 닫음 → (restore) 정리 전에 위 화면에 있던 앱을 다시 앞으로
 * → 입력 포커스가 아래 화면에 있었다면 아래 화면으로 되돌림(우리 투명 창에 탭, 아래 앱은 건드리지 않음). 전체 3초 제한.
 */
final class HandleFix {
    static final long FRONT_WAIT_MS = 800;
    static final long HOME_WAIT_MS = 1500;
    static final long RESTORE_WAIT_MS = 1200;
    static final long TOTAL_MS = 3000;
    static final long SWIPE_MS = 200;
    static final long POLL_MS = 50;

    final SwipeHomeService svc;
    boolean busy;
    /** 회전 모드를 바꿨는데 위 화면에 앱이 떠 있어 미뤄 둔 정리. 위 화면이 홈이 되면 한 번 실행. */
    boolean pending;
    String pendingWhy;
    String lastResult = "-";
    long startedAt;
    int runId;

    HandleFix(SwipeHomeService svc) { this.svc = svc; }

    String home() { return svc.defaultHomePackage(); }

    /**
     * 위 화면이 '진짜 홈 화면'인지. 런처 패키지인 것만으로는 부족하다: 런처의 최근 앱(overview) 화면도 같은 패키지라,
     * 보류 중에 최근 앱을 열면 0.5초 만에 정리가 돌아 최근 앱이 닫혔다(1.24 시험 중 발견).
     * 런처 창의 노드에 홈 작업공간(…:id/workspace)이 보이고 최근 앱 목록(…:id/overview_panel)이 안 보일 때만 홈으로 본다
     * (기기에서 두 화면의 노드를 찍어 정함. view id 는 접근성 설정의 flagReportViewIds 가 있어야 읽힌다).
     * 판정이 애매하면(id 를 못 읽음 등) 홈이 아닌 것으로 본다 — 정리를 하지 않는 쪽.
     */
    boolean topIsHome() {
        String home = home();
        try {
            List<AccessibilityWindowInfo> wd = svc.getWindowsOnAllDisplays().get(Display.DEFAULT_DISPLAY);
            if (wd == null || home == null) return false;
            for (AccessibilityWindowInfo w : wd) {
                if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || w.isInPictureInPictureMode()) continue;
                String p = SwipeHomeService.rootPackage(w);
                if (p == null) continue;
                if (!p.equals(home)) return false;
                return launcherShowsWorkspace(w);
            }
        } catch (RuntimeException e) {
            svc.L("W handlefix home check: " + e);
        }
        return false;
    }

    /** 노드를 얕게(깊이 2, 최대 60개) 훑어 workspace 가 보이고 overview_panel 이 안 보이면 true. */
    static boolean launcherShowsWorkspace(AccessibilityWindowInfo w) {
        android.view.accessibility.AccessibilityNodeInfo root = w.getRoot();
        if (root == null) return false;
        boolean workspace = false, overview = false;
        java.util.ArrayDeque<android.view.accessibility.AccessibilityNodeInfo> q = new java.util.ArrayDeque<>();
        java.util.ArrayDeque<Integer> dq = new java.util.ArrayDeque<>();
        q.add(root); dq.add(0);
        int n = 0;
        while (!q.isEmpty() && n++ < 60) {
            android.view.accessibility.AccessibilityNodeInfo x = q.poll();
            int d = dq.poll();
            String id = x.getViewIdResourceName();
            if (id != null && x.isVisibleToUser()) {
                if (id.endsWith(":id/workspace")) workspace = true;
                if (id.endsWith(":id/overview_panel")) overview = true;
            }
            if (d < 2) {
                for (int i = 0; i < x.getChildCount(); i++) {
                    android.view.accessibility.AccessibilityNodeInfo c = x.getChild(i);
                    if (c != null) { q.add(c); dq.add(d + 1); }
                }
            }
        }
        return workspace && !overview;
    }

    /** 위·아래가 같은 앱(두 화면을 함께 쓰는 앱)이거나 맞바꾸기 중이면 자동 실행하지 않는다. */
    String autoBlocked() {
        if (busy) return "busy";
        if (svc.screenSwap.busy) return "swap in progress";
        ScreenSwap.State s = svc.screenSwap.state();
        if (!s.topHome && !s.bottomHome && s.top != null && s.top.equals(s.bottom)) return "same app on both screens";
        if (svc.screenSwap.usesBothScreens(s.bottomDisplay)) return "app uses both screens";
        return null;
    }

    // ---- 언제 실행하나

    /** 우리 쪽에서 회전 모드를 바꾼 뒤(패널·타일·설정 화면·dump). 화면 회전이 자리 잡은 뒤 판단한다. */
    void onRotationModeChanged(String why) {
        svc.handler.removeCallbacks(afterRotation);
        afterRotationWhy = why;
        afterRotationTries = 0;
        svc.handler.postDelayed(afterRotation, 1200);
    }

    String afterRotationWhy;
    int afterRotationTries;
    final Runnable afterRotation = new Runnable() {
        @Override public void run() {
            if (!svc.connected) return;
            long since = SystemClock.uptimeMillis() - svc.lastTopRotationChange;
            if (since < 800 && afterRotationTries++ < 4) {   // 아직 도는 중이면 조금 더 기다림
                svc.handler.postDelayed(this, 800 - since + 100);
                return;
            }
            String why = "rotation mode (" + afterRotationWhy + ")";
            if (busy) {
                // 이미 정리 중이면 그 정리가 이 계기도 맡는다. 다시 보류하면 끝난 뒤 한 번 더 돌았다(1.24 시험 중 발견, 0.6초 간격 두 번).
                svc.L("handlefix: already running, not queued again (" + why + ")");
                return;
            }
            String blocked = autoBlocked();
            if (blocked != null) {
                pending = true;
                pendingWhy = why;
                svc.L("handlefix pending: " + blocked + " (" + why + ")");
            } else if (topIsHome()) {
                pending = false;
                HandleFix.this.run(false, why);
            } else {
                pending = true;
                pendingWhy = why;
                svc.L("handlefix pending: app on top screen (" + svc.screenSwap.front(Display.DEFAULT_DISPLAY) + ") (" + why + ")");
            }
        }
    };

    /** 창 목록 평가 때마다(디바운스 뒤). 보류 중이고 위 화면이 홈이 되었으면 한 번 실행. */
    void onWindowsEvaluated() {
        if (!pending || busy) return;
        if (autoBlocked() != null) return;
        if (!topIsHome()) return;
        // 홈이 된 뒤 잠깐(0.5초) 그대로인지 한 번 더 보고 실행한다(홈을 거쳐 다른 화면으로 가는 중이면 건드리지 않게).
        svc.handler.removeCallbacks(confirmPending);
        svc.handler.postDelayed(confirmPending, 500);
    }

    final Runnable confirmPending = new Runnable() {
        @Override public void run() {
            if (!pending || busy || !svc.connected) return;
            if (autoBlocked() != null || !topIsHome()) return;
            pending = false;
            HandleFix.this.run(false, "pending: " + pendingWhy + ", top screen is home now");
        }
    };

    // ---- 정리 동작

    /** restore: 정리 전에 위 화면에 앱이 있었으면 끝난 뒤 다시 앞으로. */
    void run(boolean restore, String why) {
        if (busy) { svc.L("handlefix (" + why + ") ignored: busy"); return; }
        busy = true;
        pending = false;   // 어떤 경로로든 정리를 하면 미뤄 둔 정리는 필요 없다
        final int id = ++runId;
        startedAt = SystemClock.uptimeMillis();
        final String home = home();
        final String prevTop = svc.screenSwap.front(Display.DEFAULT_DISPLAY);
        final boolean prevTopIsApp = prevTop != null && !prevTop.equals(home) && !prevTop.equals(svc.getPackageName());
        final int prevFocus = focusedDisplay();
        svc.L("handlefix start (" + why + ") top=" + prevTop + " focus=d" + prevFocus + " restore=" + restore);
        svc.handler.postDelayed(() -> { if (busy && runId == id) finish(id, "timeout " + TOTAL_MS + "ms", restore && prevTopIsApp ? prevTop : null, prevFocus); },
                TOTAL_MS);

        Intent i = new Intent(svc, HandleFixActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        ActivityOptions o = ActivityOptions.makeBasic();
        o.setLaunchDisplayId(Display.DEFAULT_DISPLAY);
        try {
            svc.startActivity(i, o.toBundle());
        } catch (RuntimeException e) {
            finish(id, "cannot start fix activity: " + e, null, prevFocus);
            return;
        }
        final String restorePkg = restore && prevTopIsApp ? prevTop : null;
        poll(id, FRONT_WAIT_MS, () -> HandleFixActivity.instance != null && HandleFixActivity.instance.resumed
                && svc.getPackageName().equals(svc.screenSwap.front(Display.DEFAULT_DISPLAY)), ok -> {
            if (!ok) { finish(id, "fix activity not in front", restorePkg, prevFocus); return; }
            if (!swipeHome()) { finish(id, "gesture not dispatched", restorePkg, prevFocus); return; }
            poll(id, HOME_WAIT_MS, this::topIsHome, okHome -> {
                if (!okHome) { finish(id, "top screen did not go home", restorePkg, prevFocus); return; }
                svc.L("handlefix: top screen home after " + (SystemClock.uptimeMillis() - startedAt) + "ms");
                finish(id, "ok", restorePkg, prevFocus);
            });
        });
    }

    /** 위 화면에 '쓸어 홈': 지금 회전 기준 아래 가장자리 가운데에서 x 고정, 화면 높이 절반만큼 위로. */
    boolean swipeHome() {
        try {
            DisplayMetrics m = new DisplayMetrics();
            svc.displayManager.getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(m);
            float x = m.widthPixels / 2f;
            float y0 = m.heightPixels - 2;
            float y1 = m.heightPixels / 2f;
            Path p = new Path();
            p.moveTo(x, y0);
            p.lineTo(x, y1);   // x 를 바꾸지 않는다(좌우로 움직이면 빠른 전환이 된다)
            GestureDescription g = new GestureDescription.Builder()
                    .addStroke(new GestureDescription.StrokeDescription(p, 0, SWIPE_MS))
                    .setDisplayId(Display.DEFAULT_DISPLAY)
                    .build();
            boolean ok = svc.dispatchGesture(g, null, svc.handler);
            svc.L("handlefix swipe d0 (" + (int) x + "," + (int) y0 + ")->(" + (int) x + "," + (int) y1 + ") " + SWIPE_MS + "ms dispatched=" + ok);
            return ok;
        } catch (RuntimeException e) {
            svc.L("W handlefix swipe: " + e);
            return false;
        }
    }

    /** 끝내기: 전용 화면 닫기 → (restore) 앱 되돌리기 → 포커스 되돌리기. 어느 경로로 와도 전용 화면이 남지 않게. */
    void finish(int id, String result, String restorePkg, int prevFocus) {
        if (runId != id || !busy) return;
        HandleFixActivity a = HandleFixActivity.instance;
        if (a != null) a.finishNow();
        if (restorePkg != null) {
            svc.screenSwap.launch(restorePkg, Display.DEFAULT_DISPLAY);
            final String r = result;
            poll(id, RESTORE_WAIT_MS, () -> restorePkg.equals(svc.screenSwap.front(Display.DEFAULT_DISPLAY)), ok ->
                    done(id, r + ", restored " + restorePkg + (ok ? "" : " (not confirmed)"), prevFocus));
        } else {
            done(id, result, prevFocus);
        }
    }

    void done(int id, String result, int prevFocus) {
        if (runId != id || !busy) return;
        // 정리 전 입력 포커스가 아래 화면이었는데 지금 다른 화면이면 아래 화면으로 되돌린다(우리 투명 창에 탭).
        int now = focusedDisplay();
        String focusNote = "";
        int bottom = svc.screenSwap.bottomDisplay();
        if (prevFocus >= 0 && prevFocus == bottom && now != prevFocus) {
            svc.focusDisplay(prevFocus, "handlefix");
            focusNote = ", focus d" + now + " -> d" + prevFocus;
            // 되돌리기 탭이 그 화면을 터치 모드로 바꿔 패널의 게임패드 선택이 풀린다 → 탭이 끝난 뒤 되살린다(1.25)
            final int d = prevFocus;
            svc.handler.postDelayed(() -> svc.restorePanelKeyFocus(d), 450);
        }
        busy = false;
        lastResult = result + focusNote + " in " + (SystemClock.uptimeMillis() - startedAt) + "ms";
        svc.L("handlefix " + lastResult);
        // 정리 중에 끝나지 않은 전용 화면이 다시 뜨는 일이 없게 한 번 더
        svc.handler.postDelayed(() -> {
            HandleFixActivity a = HandleFixActivity.instance;
            if (a != null && !busy) { a.finishNow(); svc.L("handlefix: closed leftover fix activity"); }
        }, 300);
    }

    /**
     * 지금 입력(키·게임패드)이 가는 화면(모르면 -1). 이 기기는 화면마다 포커스 창이 따로 있어 FOCUSED 가 두 화면에 다 붙는다.
     * 접근성의 active 창이 있는 화면이 실제 맨 위 포커스 화면(mTopFocusedDisplayId)과 같았다(기기 확인).
     */
    int focusedDisplay() {
        try {
            SparseArray<List<AccessibilityWindowInfo>> all = svc.getWindowsOnAllDisplays();
            for (int i = 0; i < all.size(); i++) {
                for (AccessibilityWindowInfo w : all.valueAt(i)) if (w.isActive()) return all.keyAt(i);
            }
        } catch (RuntimeException ignored) { }
        return -1;
    }

    interface Cond { boolean ok(); }
    interface Done { void run(boolean ok); }

    void poll(int id, long maxMs, Cond c, Done d) {
        final long t0 = SystemClock.uptimeMillis();
        svc.handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (runId != id || !busy) return;
                if (c.ok()) { d.run(true); return; }
                if (SystemClock.uptimeMillis() - t0 >= maxMs) { d.run(false); return; }
                svc.handler.postDelayed(this, POLL_MS);
            }
        }, POLL_MS);
    }

    String status() {
        return "handlefix busy=" + busy + " pending=" + pending + (pending ? " (" + pendingWhy + ")" : "") + " last=" + lastResult;
    }

    /** 시험용: 접근성 창 목록 전체(화면, 종류, bounds, 제목, 패키지, 포커스). */
    static String typeName(int t) {
        switch (t) {
            case AccessibilityWindowInfo.TYPE_APPLICATION: return "APPLICATION";
            case AccessibilityWindowInfo.TYPE_INPUT_METHOD: return "INPUT_METHOD";
            case AccessibilityWindowInfo.TYPE_SYSTEM: return "SYSTEM";
            case AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY: return "ACCESSIBILITY_OVERLAY";
            case AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER: return "SPLIT_SCREEN_DIVIDER";
            default: return String.valueOf(t);
        }
    }

    /** 시험용: 그 화면 맨 앞 앱 창의 노드(view id·클래스·보임)를 너비 우선으로 최대 max 개. */
    static void dumpNodes(AccessibilityService s, int displayId, int max, java.io.PrintWriter pw) {
        try {
            List<AccessibilityWindowInfo> wd = s.getWindowsOnAllDisplays().get(displayId);
            if (wd == null) { pw.println("no windows on d" + displayId); return; }
            for (AccessibilityWindowInfo w : wd) {
                if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || w.isInPictureInPictureMode()) continue;
                android.view.accessibility.AccessibilityNodeInfo root = w.getRoot();
                if (root == null) { pw.println("no root"); return; }
                java.util.ArrayDeque<android.view.accessibility.AccessibilityNodeInfo> q = new java.util.ArrayDeque<>();
                java.util.ArrayDeque<Integer> dq = new java.util.ArrayDeque<>();
                q.add(root); dq.add(0);
                int n = 0;
                while (!q.isEmpty() && n < max) {
                    android.view.accessibility.AccessibilityNodeInfo x = q.poll();
                    int d = dq.poll();
                    n++;
                    pw.println("node d" + d + " id=" + x.getViewIdResourceName() + " cls=" + x.getClassName()
                            + (x.isVisibleToUser() ? " visible" : " hidden") + " desc=" + x.getContentDescription());
                    for (int i = 0; i < x.getChildCount(); i++) {
                        android.view.accessibility.AccessibilityNodeInfo c = x.getChild(i);
                        if (c != null) { q.add(c); dq.add(d + 1); }
                    }
                }
                return;
            }
        } catch (RuntimeException e) {
            pw.println("nodes: " + e);
        }
    }

    static void dumpWindows(AccessibilityService s, java.io.PrintWriter pw) {
        try {
            SparseArray<List<AccessibilityWindowInfo>> all = s.getWindowsOnAllDisplays();
            for (int i = 0; i < all.size(); i++) {
                for (AccessibilityWindowInfo w : all.valueAt(i)) {
                    android.graphics.Rect r = new android.graphics.Rect();
                    w.getBoundsInScreen(r);
                    pw.println("a11y d" + all.keyAt(i) + " type=" + typeName(w.getType()) + " layer=" + w.getLayer()
                            + " bounds=" + r.toShortString() + " title=" + w.getTitle()
                            + " pkg=" + SwipeHomeService.rootPackage(w)
                            + (w.isFocused() ? " FOCUSED" : "") + (w.isActive() ? " active" : "")
                            + (w.isInPictureInPictureMode() ? " PIP" : ""));
                }
            }
        } catch (RuntimeException e) {
            pw.println("a11y windows: " + e);
        }
    }
}
