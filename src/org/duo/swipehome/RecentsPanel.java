package org.duo.swipehome;

import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 아래 화면(보조 화면) '최근 앱' 패널 (1.13, 1.14).
 * 시스템 최근 앱 화면은 런처가 위 화면에만 그리므로, 서비스가 기록한 '최근 쓴 앱' 목록을 그 화면에 직접 그린다.
 * 항목을 누르면 그 앱을 이 화면에 연다(위 화면에서 돌던 태스크면 이 화면으로 옮겨 온다).
 * 1.14: 기능 버튼 줄(위 화면 최근 앱 / 포커스 위로 / 회전 모드), 게임패드 조작, 아래에서 올라오는 애니메이션.
 */
final class RecentsPanel {
    static final long IN_MS = 200;
    static final long OUT_MS = 150;

    final SwipeHomeService svc;
    final int displayId;
    final Context ctx;
    final WindowManager wm;
    final float density;

    PanelRoot root;
    View scrim;
    LinearLayout col;
    LinearLayout buttons;
    GridLayout grid;
    /** 1.23: 회전 모드 버튼 (1.22 까지는 강제 세로 토글) */
    /** 회전 모드 버튼(1.25: 글자 대신 모드별 아이콘, 글은 contentDescription 에만). */
    ImageView rotButton;
    String rotShownMode;
    /** 1.23: 맨 위 줄의 시계·와이파이·배터리 */
    PanelStatusBar status;
    /** 1.24: 가운데 '위아래 바꾸기' 카드 */
    LinearLayout swapCard;
    ImageView swapTopIcon, swapBottomIcon, swapButton;
    TextView swapTopName, swapBottomName;
    ScreenSwap.State swapState;
    /** 1.20: 볼륨 동기화 켬/끔 버튼 (1.21: 단독 앱 Duo Vol Sync 의 리모컨) */
    TextView vsButton;
    ImageView btnRecentsTop, btnFocusTop;
    /** (?) 버튼(1.25): 누르면 모든 아이콘 버튼 라벨을 한꺼번에 HELP_MS 동안. 다시 누르거나 다른 곳을 누르면 바로 지운다. */
    ImageView btnHelp;
    boolean helpShowing;
    static final long HELP_MS = 4000;
    /** 좌우 배치 때 항목·버튼을 절대 위치로 놓는 판 */
    FrameLayout side;
    View firstItem;
    /**
     * 게임패드 선택을 둘 곳(없으면 firstItem). 회전 버튼을 누른 뒤에는 그 버튼 — 다시 그리거나 회전 뒤 다시 열어도
     * 선택이 회전 버튼에 남아 연달아 누를 수 있게(1.25). 사용자가 패널을 닫거나 보통으로 열면 지운다.
     */
    View focusPref;
    /**
     * focusPref 바꾸기. 터치로 연 패널(터치 모드)에서 첫 D패드 입력은 ViewRootImpl 이 터치 모드를 빠져나가며 '기본 포커스'
     * (focusedByDefault)를 잡고 소비해 PanelRoot.dispatchKeyEvent 까지 오지 않는다(기기 확인: 첫 앱 칸으로 감) → 그 표시도 함께 건다.
     */
    void setFocusPref(View v) {
        if (focusPref == v) return;
        if (focusPref != null) focusPref.setFocusedByDefault(false);
        focusPref = v;
        if (v != null) v.setFocusedByDefault(true);
    }

    // ---- 1.25 아이콘 버튼 설명 라벨
    //   버튼 위에 뜨는 작은 말풍선(패널 창 안의 뷰, 터치 통과). 문구는 버튼의 contentDescription.
    //   (1) 게임패드 포커스가 오면 뜨고 떠나면 사라짐 (2) 길게 누르면(클릭 아님) 1.5초 (3) 회전 버튼을 누른 직후 새 모드 1.5초
    //   (돌아서 다시 연 경우 다시 연 뒤에) (4) 패널을 처음 세 번 열 때 모든 아이콘 라벨 2초(prefs panel_label_intro).
    //   패널이 닫히거나 다시 그려질 때 모두 지운다.
    static final long LABEL_FADE_MS = 150, LABEL_SHORT_MS = 1500, LABEL_INTRO_MS = 2000;
    static final int LABEL_INTRO_TIMES = 3;
    static final String PREF_LABEL_INTRO = "panel_label_intro";
    FrameLayout labelLayer;
    final java.util.HashMap<View, TextView> labels = new java.util.HashMap<>();
    final java.util.HashMap<View, Runnable> labelTimers = new java.util.HashMap<>();
    /** dump 용: 마지막으로 띄운 라벨 */
    String lastLabel = "-";

    void attachLabel(View b) {
        if (b == null) return;
        b.setOnFocusChangeListener((v, has) -> {
            if (has && root != null && !root.isInTouchMode()) showLabel(v, 0);
            else if (!has) hideLabel(v);
        });
        b.setOnLongClickListener(v -> { showLabel(v, LABEL_SHORT_MS); return true; });   // 길게 누름은 클릭이 아니다
    }

    boolean keyFocused(View b) {
        return b.isFocused() && root != null && !root.isInTouchMode();
    }

    /** b 위에 라벨을 띄운다. ms > 0 이면 그 뒤 사라진다(그때 게임패드 포커스가 b 에 있으면 남긴다). */
    void showLabel(View b, long ms) { showLabel(b, ms, 0); }

    /**
     * 버튼 레이아웃이 끝나지 않았으면(설정 변경 뒤 다시 그린 직후) 끝난 뒤에 놓는다. 1.28 사용자 보고: 화면이 돌지 않는 '→ 자동' 전환에서
     * 다시 그린 직후의 위치(버튼 하나만큼 아래)를 읽어 라벨이 화면 밖에 놓였다. 다음 프레임으로 미뤄 최대 LABEL_LAYOUT_TRIES 번.
     */
    static final int LABEL_LAYOUT_TRIES = 6;

    void showLabel(View b, long ms, int tries) {
        if (b == null || labelLayer == null || !showing || b.getVisibility() != View.VISIBLE || b.getWindowToken() == null) return;
        if ((b.isLayoutRequested() || !b.isLaidOut() || labelLayer.isLayoutRequested()) && tries < LABEL_LAYOUT_TRIES) {
            b.postOnAnimation(() -> showLabel(b, ms, tries + 1));
            return;
        }
        CharSequence text = b.getContentDescription();
        if (text == null || text.length() == 0) return;
        TextView t = labels.get(b);
        if (t == null) {
            t = new TextView(ctx);
            t.setTextColor(Color.WHITE);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            t.setSingleLine(true);
            t.setPadding(dp(10), dp(4), dp(10), dp(5));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xE6303030);
            bg.setCornerRadius(dp(12));
            bg.setStroke(Math.max(1, dp(0.75f)), 0x40FFFFFF);
            t.setBackground(bg);
            t.setClickable(false);
            t.setFocusable(View.NOT_FOCUSABLE);
            t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);   // 버튼의 설명과 겹쳐 읽히지 않게
            labels.put(b, t);
        }
        t.setText(text);
        t.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int w = t.getMeasuredWidth(), h = t.getMeasuredHeight();
        int[] bl = new int[2], ll = new int[2];
        // 버튼 자체의 회전·이동 효과는 빼고 잰다: 회전 버튼은 모드가 바뀔 때 -90도에서 돌아 들어오는데, getLocationInWindow 는
        // 돌아간 모서리를 돌려줘 라벨이 버튼 하나만큼 아래(화면 밖)로 갔다(1.28 '→ 자동' 라벨 안 뜸). 부모 위치 + 레이아웃 위치로.
        View parent = (View) b.getParent();
        parent.getLocationInWindow(bl);
        labelLayer.getLocationInWindow(ll);
        int bx = bl[0] + b.getLeft() - ll[0], by = bl[1] + b.getTop() - ll[1];
        int W = labelLayer.getWidth(), m = dp(4);
        int cx = bx + b.getWidth() / 2;
        int x, y;
        if (cx < W / 3 || cx > W * 2 / 3) {
            // 가장자리 버튼(아래 양쪽 모서리): 위아래로 버튼이 쌓여 있어 위에 띄우면 다른 버튼을 가린다 -> 화면 안쪽 옆, 세로 가운데
            x = cx < W / 3 ? bx + b.getWidth() + dp(8) : bx - w - dp(8);
            y = by + (b.getHeight() - h) / 2;
        } else {
            // 가운데(맞바꾸기) 버튼: 위아래에 두 화면 앱 아이콘이 있어 가리지 않게 오른쪽 옆(자리가 없으면 왼쪽)
            x = bx + b.getWidth() + dp(8);
            if (x + w > W - m) x = bx - w - dp(8);
            y = by + (b.getHeight() - h) / 2;
        }
        x = Math.max(m, Math.min(x, W - w - m));
        int LH = labelLayer.getHeight();
        if (LH > 0) y = Math.max(m, Math.min(y, LH - h - m));   // 화면 안으로
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.leftMargin = x;
        lp.topMargin = y;
        if (t.getParent() == null) {
            t.setAlpha(0f);
            labelLayer.addView(t, lp);
        } else {
            t.setLayoutParams(lp);
        }
        t.animate().cancel();
        t.animate().alpha(1f).setDuration(LABEL_FADE_MS).start();
        lastLabel = text.toString();
        svc.L("panel label: " + lastLabel + (ms > 0 ? " " + ms + "ms" : " (focus)") + " at " + x + "," + y);
        Runnable old = labelTimers.remove(b);
        if (old != null) svc.handler.removeCallbacks(old);
        if (ms > 0) {
            Runnable r = () -> { labelTimers.remove(b); if (!keyFocused(b)) hideLabel(b); };
            labelTimers.put(b, r);
            svc.handler.postDelayed(r, ms);
        }
    }

    void hideLabel(View b) {
        Runnable old = labelTimers.remove(b);
        if (old != null) svc.handler.removeCallbacks(old);
        final TextView t = labels.get(b);
        if (t == null || t.getParent() == null) return;
        t.animate().cancel();
        t.animate().alpha(0f).setDuration(LABEL_FADE_MS)
                .withEndAction(() -> { if (t.getAlpha() == 0f && t.getParent() != null) ((ViewGroup) t.getParent()).removeView(t); })
                .start();
    }

    /** 모두 바로 지운다(닫기·다시 그리기·회전). */
    void clearLabels() { clearLabels(null); }

    void clearLabels(String why) {
        if (why != null) {
            int n = 0;
            for (TextView t : labels.values()) if (t.getParent() != null) n++;
            if (n > 0) svc.L("panel labels cleared (" + why + ") n=" + n);
        }
        helpShowing = false;
        svc.handler.removeCallbacks(helpEnd);
        for (Runnable r : labelTimers.values()) svc.handler.removeCallbacks(r);
        labelTimers.clear();
        for (TextView t : labels.values()) {
            t.animate().cancel();
            if (t.getParent() != null) ((ViewGroup) t.getParent()).removeView(t);
        }
    }

    /** 라벨을 붙이는 아이콘 버튼들((?) 자신은 빼고). "볼륨 동기화"는 글자 버튼이라 없음. */
    View[] labeledButtons() { return new View[]{btnRecentsTop, btnFocusTop, rotButton, swapButton}; }

    /** (?) 버튼: 라벨이 떠 있으면 지우고, 아니면 모두 HELP_MS 동안. 패널은 닫지 않는다. */
    void toggleHelp() {
        if (helpShowing) {
            clearLabels();
            svc.L("panel help labels hidden (button)");
            return;
        }
        clearLabels();
        for (View b : labeledButtons()) showLabel(b, HELP_MS);
        helpShowing = true;
        svc.handler.removeCallbacks(helpEnd);
        svc.handler.postDelayed(helpEnd, HELP_MS);
        svc.L("panel help labels shown");
    }

    final Runnable helpEnd = () -> helpShowing = false;

    /** 패널을 처음 몇 번 열 때: 모든 아이콘 버튼 라벨을 잠깐(슬라이드 인이 끝난 뒤). */
    void maybeIntroLabels() {
        android.content.SharedPreferences p = Features.prefs(ctx);
        int n = p.getInt(PREF_LABEL_INTRO, 0);
        if (n >= LABEL_INTRO_TIMES) return;
        p.edit().putInt(PREF_LABEL_INTRO, n + 1).apply();
        svc.handler.postDelayed(() -> {
            if (!showing) return;
            for (View b : labeledButtons()) showLabel(b, LABEL_INTRO_MS);
            svc.L("panel intro labels " + (n + 1) + "/" + LABEL_INTRO_TIMES);
        }, IN_MS + 50);
    }

    float lastDownX, lastDownY;

    /**
     * 패널의 빈 곳 탭(1.27): 아래 버튼 둘레 BTN_SLOP_DP 안이면 가장 가까운 버튼을 누른 것으로 치고,
     * 그 밖이라도 아래 버튼 띠(위 줄 버튼 위쪽 - BTN_SLOP_DP 부터 화면 아래까지) 안이면 닫지 않는다. 나머지 빈 곳은 예전처럼 닫는다.
     */
    void onEmptyTap() {
        View[] vs = {btnRecentsTop, btnFocusTop, rotButton, vsButton, btnHelp};
        float slop = dp(BTN_SLOP_DP), best = Float.MAX_VALUE;
        View near = null;
        int bandTop = Integer.MAX_VALUE;
        boolean underGroup = false;   // 1.29: 버튼 묶음(위·아래로 쌓인 버튼, (?))의 가로 범위 아래쪽만 '닫지 않음'
        int[] l = new int[2];
        for (View v : vs) {
            if (v == null || v.getParent() == null || v.getVisibility() != View.VISIBLE) continue;
            v.getLocationOnScreen(l);
            bandTop = Math.min(bandTop, l[1]);
            if (lastDownX >= l[0] - slop && lastDownX <= l[0] + v.getWidth() + slop) underGroup = true;
            float dx = Math.max(Math.max(l[0] - lastDownX, lastDownX - (l[0] + v.getWidth())), 0);
            float dy = Math.max(Math.max(l[1] - lastDownY, lastDownY - (l[1] + v.getHeight())), 0);
            float d = (float) Math.hypot(dx, dy);
            if (d <= slop && d < best && v.isEnabled()) { best = d; near = v; }
        }
        if (near != null) {
            svc.L("panel near-miss tap (" + (int) lastDownX + "," + (int) lastDownY + ") -> " + near.getContentDescription());
            near.performClick();
            return;
        }
        if (bandTop != Integer.MAX_VALUE && lastDownY >= bandTop - slop && underGroup) {
            svc.L("panel tap in button band (" + (int) lastDownX + "," + (int) lastDownY + ") ignored");
            return;
        }
        hide("outside");
    }

    /** 화면 좌표 e 가 v 안인지. */
    static boolean hit(View v, android.view.MotionEvent e) {
        if (v == null || v.getParent() == null) return false;
        int[] l = new int[2];
        v.getLocationOnScreen(l);
        float x = e.getRawX(), y = e.getRawY();
        return x >= l[0] && x < l[0] + v.getWidth() && y >= l[1] && y < l[1] + v.getHeight();
    }

    /** 마지막으로 패널에 들어온 입력이 키(게임패드)였는지. 터치면 false. */
    boolean keyMode;

    /**
     * 키로 조작하던 패널의 선택 되살리기(1.25). 다른 창에 주입된 탭(정리의 포커스 되돌리기)이 이 화면을 터치 모드로 바꾸면
     * 회전 버튼 선택이 풀려 A 가 먹지 않았다(기기 확인). 열려 있고 키 조작 중이었을 때만.
     */
    boolean restoreKeyFocus() {
        if (!attached || !showing || !keyMode || root == null || !root.isInTouchMode()) return false;
        View f = focusPref != null ? focusPref : firstItem;
        return f != null && f.requestFocusFromTouch();
    }

    /** 다음 show() 를 슬라이드 인 없이 바로 보이게(회전 버튼으로 돈 뒤 다시 열 때, 1.25). */
    boolean instantNext;
    /** 창이 붙어 있고 닫는 중이 아님 */
    boolean showing;
    /** 창이 붙어 있음 (닫는 애니메이션 중 포함) */
    boolean attached;
    int shownRotation;

    RecentsPanel(SwipeHomeService svc, int displayId, Context winCtx, WindowManager wm) {
        this.svc = svc;
        this.displayId = displayId;
        this.ctx = winCtx;
        this.wm = wm;
        this.density = winCtx.getResources().getDisplayMetrics().density;
    }

    int dp(float v) { return Math.round(v * density); }

    int rotation() {
        try { return ctx.getDisplay().getRotation(); } catch (RuntimeException e) { return Surface.ROTATION_0; }
    }

    /**
     * 숨긴 내용을 내려 둘 거리: 화면의 긴 변. 숨긴 직후 화면이 돌아 높이가 커져도(가로 960 → 세로 1280)
     * 내용이 화면 안에 남지 않게 한다(1.23 기기 확인: 회전 버튼으로 세로가 되자 아래 320px 에 패널이 남아 보였다).
     */
    int parkOffset() {
        DisplayMetrics m = new DisplayMetrics();
        try { ctx.getDisplay().getRealMetrics(m); } catch (RuntimeException e) { return dp(1400); }
        return Math.max(m.widthPixels, m.heightPixels);
    }

    int screenHeight() {
        DisplayMetrics m = new DisplayMetrics();
        try { ctx.getDisplay().getRealMetrics(m); } catch (RuntimeException e) { return dp(800); }
        return m.heightPixels;
    }

    /** 키: BACK/ESC/B = 닫기, A = 누르기, 포커스가 없을 때 D패드 = 첫 항목에 포커스. */
    final class PanelRoot extends FrameLayout {
        PanelRoot(Context c) { super(c); }

        // ---- 1.29 아래로 쓸어 닫기: 어디서 시작하든 아래로 touchSlop 넘게(세로 우세) 끌면 가로채서 패널이 손가락을 따라 내려가고,
        //   놓을 때 CLOSE_DRAG_DP 이상(또는 빠르게 아래로 튕김)이면 닫고, 아니면 제자리로 되돌린다. 가로챈 터치는 자식에게 CANCEL 이 가서
        //   앱 칸·버튼 클릭이 되지 않는다. 짧은 탭·위·옆 움직임은 그대로 자식에게.
        float dDownX, dDownY;
        boolean dragging;
        android.view.VelocityTracker vt;
        final int slop = android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();

        /** 1.29: 이 터치가 화면 맨 아래 가장자리(EDGE_UP_DP 안)에서 시작했는지. */
        boolean fromBottomEdge;
        /** 이 터치는 쓸기로 처리됨(닫기) — 남은 이벤트는 먹는다. */
        boolean consumed;

        /** 자식들(버튼·앱 칸·바탕 클릭)에게 CANCEL 을 보내 이 터치가 클릭이 되지 않게 한다. */
        void cancelChildren(android.view.MotionEvent e) {
            android.view.MotionEvent c = android.view.MotionEvent.obtain(e);
            c.setAction(android.view.MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(c);
            c.recycle();
        }

        /**
         * 쓸기 판정은 dispatchTouchEvent 에서(매 이벤트 호출됨). onInterceptTouchEvent 는 빈 곳(자식 없음)에서 시작한 터치에는
         * 다음 이동부터 불리지 않아, 빈 곳에서 쓴 쓸기가 손을 뗄 때 바탕 클릭 → 빗나간 탭이 됐다(1.29 기기에서 발견).
         * 이동마다, 그리고 떼는 순간의 이동량으로도 한 번 더 판정한다(이동 표본이 적은 빠른 쓸기·주입된 쓸기).
         */
        @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
            int a = e.getActionMasked();
            if (a == android.view.MotionEvent.ACTION_DOWN) {
                lastDownX = e.getRawX();
                lastDownY = e.getRawY();
                keyMode = false;
                dDownX = e.getRawX(); dDownY = e.getRawY(); dragging = false; consumed = false;
                fromBottomEdge = e.getY() >= getHeight() - dp(EDGE_UP_DP);
                if (vt != null) vt.recycle();
                vt = android.view.VelocityTracker.obtain();
                vt.addMovement(e);
                // (?) 라벨이 떠 있을 때 다른 곳을 누르면 바로 지운다((?) 자신은 toggleHelp 가 처리). 누른 것의 동작은 그대로.
                if (helpShowing && !hit(btnHelp, e)) {
                    clearLabels();
                    svc.L("panel help labels hidden (touch)");
                }
                return super.dispatchTouchEvent(e);
            }
            if (consumed) {
                if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) consumed = false;
                return true;
            }
            if (vt != null) vt.addMovement(e);
            if (dragging) return dragEvent(e);
            if (a == android.view.MotionEvent.ACTION_MOVE || a == android.view.MotionEvent.ACTION_UP) {
                float dy = e.getRawY() - dDownY, dx = e.getRawX() - dDownX;
                boolean up = a == android.view.MotionEvent.ACTION_UP;
                // 맨 아래 가장자리(띠 자리, 가로 전체 — 버튼 아래쪽·바로 아래 포함)에서 위로 쓸면 닫기(1.26 까지의 동작:
                // 홈으로 가려고 쓸었는데 패널이 떠 버렸을 때 한 번 더 위로 쓸어 닫는 흐름). 버튼·빗나간 탭보다 먼저.
                if (showing && fromBottomEdge && -dy > slop && -dy > Math.abs(dx)) {
                    cancelChildren(e);
                    consumed = !up;
                    svc.L("panel swipe up from bottom edge (" + Math.round(-dy / density) + "dp" + (up ? ", at release" : "") + ") -> close");
                    hide("swipe up from edge");
                    return true;
                }
                // 아래로 쓸어 닫기
                if (showing && dy > slop && dy > Math.abs(dx)) {
                    cancelChildren(e);
                    col.animate().cancel();
                    if (up) {
                        boolean close = dy >= closeDist();
                        svc.L("panel drag-down " + Math.round(dy / density) + "dp at release -> " + (close ? "close" : "ignored"));
                        if (close) hide("swipe down");
                        return true;
                    }
                    dragging = true;
                    svc.L("panel drag-down start");
                    return dragEvent(e);
                }
                // 1.29: 그 밖으로 움직인 터치(위·옆)는 탭이 아니다 — 버튼·빗나간 탭·빈 곳 닫기로 처리하지 않고 아무 일도 하지 않는다.
                // (기기에서 발견: 맨 아래에서 위로 쓸었더니 바탕 클릭 → near-miss 로 버튼이 눌렸다.) 떼는 순간의 이동량으로도 본다.
                if (Math.hypot(dx, dy) > slop) {
                    cancelChildren(e);
                    consumed = !up;
                    svc.L("panel move " + Math.round(dx / density) + "," + Math.round(dy / density) + "dp" + (up ? " at release" : "")
                            + " -> not a tap, ignored");
                    return true;
                }
            }
            return super.dispatchTouchEvent(e);
        }

        /**
         * 아래로 쓸어 닫기 기준 거리: 보통 CLOSE_DRAG_DP. 시작점이 화면 아래와 가까우면(맨 아래 버튼 위 등) 남은 거리의 60%(최소 16dp) —
         * 아래 줄 버튼에서 화면 끝까지 40dp 남짓이라 48dp 를 넘길 수 없었다(기기 확인).
         */
        float closeDist() {
            int[] l = new int[2];
            getLocationOnScreen(l);
            float left = l[1] + getHeight() - dDownY;
            return Math.max(dp(16), Math.min(dp(CLOSE_DRAG_DP), left * 0.6f));
        }

        boolean dragEvent(android.view.MotionEvent e) {
            float dy = Math.max(0f, e.getRawY() - dDownY);
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_MOVE:
                    col.setTranslationY(dy);
                    scrim.setAlpha(Math.max(0.3f, 1f - dy / Math.max(1f, screenHeight())));
                    return true;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL: {
                    dragging = false;
                    float vy = 0;
                    if (vt != null) { vt.computeCurrentVelocity(1000); vy = vt.getYVelocity(); vt.recycle(); vt = null; }
                    boolean close = e.getActionMasked() == android.view.MotionEvent.ACTION_UP
                            && (dy >= closeDist() || (dy >= dp(16) && vy > dp(800)));
                    svc.L("panel drag-down " + Math.round(dy / density) + "dp v=" + Math.round(vy / density) + "dp/s -> " + (close ? "close" : "back"));
                    if (close) hide("swipe down");
                    else {
                        col.animate().translationY(0f).setDuration(IN_MS).setInterpolator(new DecelerateInterpolator(2f)).start();
                        scrim.animate().alpha(1f).setDuration(IN_MS).start();
                    }
                    return true;
                }
                default: return true;
            }
        }
        @Override public boolean dispatchKeyEvent(KeyEvent e) {
            keyMode = true;
            int k = e.getKeyCode();
            if (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE || k == KeyEvent.KEYCODE_BUTTON_B) {
                if (e.getAction() == KeyEvent.ACTION_UP) hide("back");
                return true;
            }
            if (k == KeyEvent.KEYCODE_BUTTON_A) {
                if (e.getAction() == KeyEvent.ACTION_UP) {
                    View f = findFocus();
                    if (f != null) f.performClick();
                }
                return true;
            }
            boolean dpad = k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
                    || k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT;
            View cur = findFocus();
            if (dpad && e.getAction() == KeyEvent.ACTION_DOWN && (cur == null || cur == this)) {
                View first = focusPref != null ? focusPref : firstItem != null ? firstItem : btnRecentsTop;
                // 터치로 연 패널(터치 모드)이면 requestFocusFromTouch 로 터치 모드를 벗어나며 첫 항목에 포커스
                if (first != null && first.requestFocusFromTouch()) return true;
            }
            return super.dispatchKeyEvent(e);
        }
    }

    /** 보이는 포커스 표시(흰 테두리)가 있는 배경. */
    Drawable focusBg(int normalColor, float radiusDp) {
        GradientDrawable focused = new GradientDrawable();
        focused.setColor(0x40FFFFFF);
        focused.setCornerRadius(dp(radiusDp));
        focused.setStroke(dp(3), Color.WHITE);
        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(0x55FFFFFF);
        pressed.setCornerRadius(dp(radiusDp));
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(normalColor);
        normal.setCornerRadius(dp(radiusDp));
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, focused);
        s.addState(new int[]{android.R.attr.state_pressed}, pressed);
        s.addState(new int[]{}, normal);
        return s;
    }

    TextView pillButton(String text, View.OnClickListener l) {
        TextView b = new TextView(ctx);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(18), dp(8), dp(18), dp(8));
        b.setMinHeight(dp(BTN_H_DP - 8));
        b.setBackground(focusBg(0x33FFFFFF, (BTN_H_DP - 8) / 2f));
        b.setFocusable(true);
        b.setClickable(true);
        b.setOnClickListener(l);
        return b;
    }

    /**
     * 둥근 아이콘 버튼(1.25 회전 모드): 맞바꾸기(⇅) 버튼과 같은 바탕·눌림·포커스 표시(focusBg). 지름은 옆 글자 버튼 높이
     * (BTN_H_DP - 8 = 40dp)와 같게 해 줄이 맞는다. 아이콘 24dp + 안쪽 여백 8dp.
     */
    ImageView iconButton(int icon, String desc, View.OnClickListener l) {
        ImageView b = new ImageView(ctx);
        b.setImageResource(icon);
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);   // 아이콘 24dp 그림을 28dp 로(버튼 52dp 에 비례)
        int d = dp(BTN_H_DP - 8);
        b.setMinimumWidth(d);
        b.setMinimumHeight(d);
        int p = (d - dp(28)) / 2;
        b.setPadding(p, p, p, p);
        b.setBackground(focusBg(0x33FFFFFF, (BTN_H_DP - 8) / 2f));
        b.setContentDescription(desc);
        b.setFocusable(true);
        b.setClickable(true);
        b.setOnClickListener(l);
        return b;
    }

    static final int IDLE_FLAGS = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
    // 포커스 가능: BACK·게임패드 키를 받는다.
    static final int ACTIVE_FLAGS = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
    WindowManager.LayoutParams wlp;

    /**
     * 띄우기. 창은 미리 붙여 둔 것(투명·터치 불가·포커스 불가로 대기)을 쓰고, 여기서는 속성만 바꿔 올린다.
     * 띄울 때 창을 새로 붙이면 창이 화면에 보이기까지의 지연 동안 애니메이션이 끝나 '툭' 나타났다(1.14 화면 녹화로 확인).
     */
    void show(String why) {
        if (!ensureWindow()) return;
        boolean wasClosing = attached && !showing && col.getTranslationY() < screenHeight() - 1;
        svc.volRemote.refresh(this::updateButtons);   // 1.21 비동기로 볼륨 동기화 상태 읽기
        if (showing) {
            updateButtons();
            if (status != null) status.refresh();
            updateSwap();
            rebuild();
            svc.L("recents panel refreshed d" + displayId + " (" + why + ")");
            return;
        }
        boolean instant = instantNext;
        instantNext = false;
        if (!instant) {
            setFocusPref(null);   // 보통으로 열 때는 첫 항목부터
            svc.cancelPanelReopen("panel shown");
        }
        showing = true;
        shownRotation = rotation();
        // 1.23: 미리 그려 둔 상태 줄 값을 보이기 직전에 한 번 맞추고, 보이는 동안만 실시간 갱신을 건다.
        if (status != null) { status.refresh(); status.startLive(); }
        updateSwap();   // 1.24: 맞바꾸기 카드도 보이기 직전에 지금 두 화면 앱으로
        setActive(true);
        updateButtons();
        // 대기 중에 미리 만들어 둔 목록을 그대로 쓴다. 띄울 때 아이콘을 새로 만들면 첫 프레임이 늦어
        // 200ms 애니메이션이 2~3 프레임만 그려지고 '툭' 나타났다(1.14 측정: frames=3).
        if (!contentKey().equals(builtKey)) rebuild();
        if (instant) {
            // 회전 버튼으로 돈 뒤 다시 열기: 슬라이드 없이 바로(방금까지 열려 있던 패널이라 다시 올라오는 움직임이 더 어색하다)
            col.animate().cancel();
            scrim.animate().cancel();
            col.setTranslationY(0f);
            scrim.setAlpha(1f);
        } else {
            if (!wasClosing) {
                col.setTranslationY(screenHeight());
                scrim.setAlpha(0f);
            }
            animateIn();
        }
        if (focusPref != null) {
            final View f = focusPref;
            root.post(() -> { if (showing && focusPref == f && !root.isInTouchMode()) f.requestFocus(); });
        }
        if (instant && focusPref == rotButton) {
            root.post(() -> showLabel(rotButton, LABEL_SHORT_MS));   // 회전 버튼으로 돈 뒤: 새 모드 이름
        } else if (!instant) {
            maybeIntroLabels();
        }
        svc.applyStrip(displayId);   // 패널이 열려 있는 동안 알약 숨김
        // 1.24 업데이트 자동 확인(켜져 있고 24시간 지났을 때만). 슬라이드 인이 끝난 뒤에, 통신은 백그라운드 스레드.
        svc.handler.removeCallbacks(autoUpdateCheck);
        svc.handler.postDelayed(autoUpdateCheck, IN_MS + 100);
        svc.L("recents panel shown d" + displayId + " (" + why + ") items=" + svc.recentPkgs.size()
                + (wasClosing ? " (was closing)" : ""));
    }

    void setActive(boolean active) {
        if (!attached || wlp == null) return;
        int f = active ? ACTIVE_FLAGS : IDLE_FLAGS;
        if (wlp.flags == f) return;
        wlp.flags = f;
        try { wm.updateViewLayout(root, wlp); } catch (RuntimeException e) { svc.L("W panel flags: " + e); }
    }

    /** 패널 창을 (없으면) 만들어 대기 상태로 붙인다. 띠가 붙을 때 미리 부른다. */
    boolean ensureWindow() {
        if (attached) return true;
        root = new PanelRoot(ctx);
        root.setClickable(true);
        root.setOnClickListener(v -> onEmptyTap());
        // 클릭 가능한 뷰는 기본(FOCUSABLE_AUTO)으로 포커스를 받아 D패드 첫 입력이 바탕에 걸린다 — 막는다.
        root.setFocusable(View.NOT_FOCUSABLE);

        scrim = new View(ctx);
        scrim.setBackgroundColor(0xFA101010);
        root.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(20), dp(16), dp(28));
        root.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView title = new TextView(ctx);
        title.setText(ctx.getString(R.string.panel_title));
        title.setTextColor(Color.WHITE);
        // 1.25: "위 화면 최근 앱"도 아이콘 버튼(두 화면 기기에서 위 화면만 굵게 + 겹친 카드). 글은 contentDescription 에만.
        ImageView recentsTop = iconButton(R.drawable.ic_recents_top, ctx.getString(R.string.panel_recents_top),
                v -> { svc.panelRecentsTop(); showLabel(v, LABEL_SHORT_MS); });
        // 1.25: "포커스 위로"도 아이콘 버튼(게임패드 + 위 화살표). 글은 contentDescription 에만.
        ImageView focusTop = iconButton(R.drawable.ic_focus_top, ctx.getString(R.string.panel_focus_top),
                v -> { svc.focusTopDisplay("panel"); showLabel(v, LABEL_SHORT_MS); });
        // 패널은 여기서 닫지 않는다. 화면이 실제로 돌면 회전 처리에서 닫히고, 방향이 그대로면(예: 이미 가로인데
        // 자동 → 강제 가로) 열린 채 글자만 바뀐다.
        // 1.25: 화면이 실제로 돌아 패널이 닫히면 회전이 자리 잡은 뒤 새 방향으로 다시 연다(svc.panelCycleRotation 의 예약).
        rotButton = iconButton(R.drawable.ic_rot_auto, ctx.getString(R.string.panel_rotation_auto),
                v -> {
                    setFocusPref(rotButton);
                    svc.panelCycleRotation(displayId);
                    // 새 모드 이름(돌면 이 패널은 닫히고 다시 연 뒤 show 에서 다시 띄운다)
                    if (showing) rotButton.post(() -> showLabel(rotButton, LABEL_SHORT_MS));
                });
        // 누르면 볼륨 동기화를 켜거나 끈다. 패널은 닫지 않고 글자만 바꾼다(상태를 바로 볼 수 있게).
        // 1.21: 실제 켜고 끄기는 단독 앱 Duo Vol Sync 가 한다. 리모컨 호출은 백그라운드에서, 결과로 글자만 갱신.
        vsButton = pillButton(ctx.getString(R.string.panel_volume_sync), v -> svc.volRemote.toggle(this::updateButtons));
        btnRecentsTop = recentsTop;
        btnFocusTop = focusTop;
        if (SwipeHomeService.PANEL_SIDE_LAYOUT) swapCard = makeSwapCard();

        if (SwipeHomeService.PANEL_SIDE_LAYOUT) {
            // 1.14 좌우 배치: 제목은 가운데 위에 작게, 항목·버튼은 rebuild 에서 좌우 가장자리에 놓는다.
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            title.setTextColor(0xFFBDBDBD);
            title.setGravity(Gravity.CENTER_HORIZONTAL);
            col.setPadding(0, dp(10), 0, 0);
            // 1.23: 제목 줄 양옆에 시계(왼쪽), 와이파이·배터리(오른쪽). 여백은 좌우 칸과 같은 EDGE_DP + 칸 안쪽 여백.
            status = new PanelStatusBar(svc, ctx, svc.handler);
            status.onUpdate = this::openUpdate;
            col.addView(status.build(title, dp(EDGE_DP + 6)), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            side = new FrameLayout(ctx);
            col.addView(side, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            updateButtons();
        } else {
        // 위쪽 줄: 제목
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        status = new PanelStatusBar(svc, ctx, svc.handler);
        status.onUpdate = this::openUpdate;
        col.addView(status.build(title, 0), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 기능 버튼 줄
        buttons = new LinearLayout(ctx);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(10), 0, 0);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.rightMargin = dp(10);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(dp(BTN_H_DP - 8), dp(BTN_H_DP - 8));
        tlp.rightMargin = dp(10);
        buttons.addView(recentsTop, tlp);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(dp(BTN_H_DP - 8), dp(BTN_H_DP - 8));
        flp.rightMargin = dp(10);
        buttons.addView(focusTop, flp);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(BTN_H_DP - 8), dp(BTN_H_DP - 8));
        rlp.rightMargin = dp(10);
        buttons.addView(rotButton, rlp);
        buttons.addView(vsButton, new LinearLayout.LayoutParams(blp));
        col.addView(buttons, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        updateButtons();

        ScrollView sv = new ScrollView(ctx);
        sv.setFillViewport(true);
        grid = new GridLayout(ctx);
        grid.setPadding(0, dp(12), 0, 0);
        sv.addView(grid, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        // 격자의 빈 곳(항목 밖)을 탭하면 닫는다. 항목은 자기 클릭이 먼저 받는다. 스크롤은 그대로.
        final android.view.GestureDetector tapDetector = new android.view.GestureDetector(ctx,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override public boolean onSingleTapUp(android.view.MotionEvent e) {
                        hide("outside");
                        return true;
                    }
                });
        sv.setOnTouchListener((v, e) -> { tapDetector.onTouchEvent(e); return false; });
        col.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        // 1.25: 아이콘 버튼 설명 라벨 레이어(맨 위, 터치를 받지 않음)와 각 버튼의 라벨 동작
        labelLayer = new FrameLayout(ctx);
        labelLayer.setClickable(false);
        labelLayer.setFocusable(View.NOT_FOCUSABLE);
        root.addView(labelLayer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        attachLabel(btnRecentsTop);
        attachLabel(btnFocusTop);
        attachLabel(rotButton);
        attachLabel(swapButton);
        btnHelp = iconButton(R.drawable.ic_help, ctx.getString(R.string.panel_help), v -> toggleHelp());
        btnHelp.setImageAlpha(180);   // 다른 버튼보다 덜 눈에 띄게(물음표만 흐리게, 바탕·포커스 표시는 같게)
        attachLabel(btnHelp);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                IDLE_FLAGS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.setFitInsetsTypes(0);
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        lp.setTitle("DuoRecents-" + displayId);
        lp.windowAnimations = 0;   // 시스템 창 애니메이션 없이 우리 애니메이션만

        // 대기 위치: 화면 아래 밖, 바탕 투명
        col.setTranslationY(parkOffset());
        scrim.setAlpha(0f);
        try {
            wm.addView(root, lp);
            wlp = lp;
            attached = true;
            showing = false;
            svc.L("recents panel window ready d" + displayId + " (idle)");
            root.post(this::rebuild);   // 대기 중에 미리 그려 둔다
            if (status != null) status.refresh();   // 상태 줄도 대기 중에 한 번 채워 둔다(보일 때 다시 맞춤)
            // 화면이 돌아 크기가 바뀌면 대기 중에 다시 그려 둔다
            root.addOnLayoutChangeListener((v, l, t, r2, b, ol, ot, or2, ob) -> {
                if ((r2 - l) != (or2 - ol) || (b - t) != (ob - ot)) {
                    v.post(() -> { if (!contentKey().equals(builtKey)) rebuild(); });
                }
            });
            return true;
        } catch (RuntimeException e) {
            svc.L("W recents panel attach failed d" + displayId + ": " + e);
            root = null;
            return false;
        }
    }

    void animateIn() {
        if (col == null) return;
        col.animate().cancel();
        scrim.animate().cancel();
        final long t0 = android.os.SystemClock.uptimeMillis();
        final int[] frames = {0};
        col.animate().translationY(0f).setDuration(IN_MS).setInterpolator(new DecelerateInterpolator(2f))
                .setUpdateListener(a -> frames[0]++)
                .withEndAction(() -> svc.L("panel in-anim done frames=" + frames[0] + " in "
                        + (android.os.SystemClock.uptimeMillis() - t0) + "ms"))
                .start();
        scrim.animate().alpha(1f).setDuration(IN_MS).start();
    }

    /** 아래로 내려가며 닫는다. 애니메이션이 끝나면 창을 대기 상태(터치·포커스 불가)로 돌린다. */
    void hide(String why) {
        if (!attached || !showing) return;
        showing = false;
        setFocusPref(null);
        clearLabels("hide");
        svc.cancelPanelReopen("panel closed (" + why + ")");
        if (status != null) status.stopLive();
        svc.L("recents panel hiding d" + displayId + " (" + why + ")");
        svc.applyStrip(displayId);
        final PanelRoot r = root;
        col.animate().cancel();
        scrim.animate().cancel();
        scrim.animate().alpha(0f).setDuration(OUT_MS).start();
        // 움직이는 거리는 지금 화면 높이까지(1.22 와 같은 속도), 끝난 뒤 화면의 긴 변 위치로 옮겨 둔다(그 뒤 세로로 돌아도 안 보이게).
        col.animate().translationY(Math.max(screenHeight(), dp(400))).setDuration(OUT_MS)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    if (!showing && root == r) {
                        col.setTranslationY(parkOffset());
                        setActive(false);
                        svc.L("recents panel idle d" + displayId);
                    }
                })
                .start();
    }

    /** 애니메이션 없이 바로 대기 상태로 (회전 등). */
    void hideNow(String why) {
        if (!attached) return;
        boolean was = showing;
        showing = false;
        clearLabels("hideNow");
        if (status != null) status.stopLive();
        col.animate().cancel();
        scrim.animate().cancel();
        col.setTranslationY(parkOffset());
        scrim.setAlpha(0f);
        setActive(false);
        svc.applyStrip(displayId);
        if (was) svc.L("recents panel hidden now d" + displayId + " (" + why + ")");
    }

    /** 창을 아예 뗀다 (띠 떼기). */
    void removeNow(String why) {
        if (!attached) return;
        svc.cancelPanelReopen("panel removed (" + why + ")");
        clearLabels("removeNow");
        labels.clear();
        labelLayer = null;
        attached = false;
        showing = false;
        if (col != null) col.animate().cancel();
        if (scrim != null) scrim.animate().cancel();
        try { wm.removeViewImmediate(root); } catch (RuntimeException ignored) { }
        root = null;
        grid = null;
        col = null;
        scrim = null;
        buttons = null;
        side = null;
        btnRecentsTop = null;
        btnFocusTop = null;
        btnHelp = null;
        if (status != null) status.stopLive();
        status = null;
        rotButton = null;
        swapCard = null;
        swapButton = null;
        vsButton = null;
        firstItem = null;
        svc.L("recents panel removed d" + displayId + " (" + why + ")");
    }

    void updateButtons() {
        if (rotButton == null) return;
        String mode = SwipeHomeService.rotationMode(ctx);
        boolean land = SwipeHomeService.MODE_LANDSCAPE.equals(mode), port = SwipeHomeService.MODE_PORTRAIT.equals(mode);
        rotButton.setImageResource(land ? R.drawable.ic_rot_landscape : port ? R.drawable.ic_rot_portrait : R.drawable.ic_rot_auto);
        rotButton.setContentDescription(ctx.getString(land ? R.string.panel_rotation_landscape
                : port ? R.string.panel_rotation_portrait : R.string.panel_rotation_auto));
        // 모드가 바뀌면 아이콘이 반대 방향에서 1/4 바퀴 돌아 들어온다(150ms, 동작은 기다리지 않음). 처음 그릴 때는 그대로.
        if (rotShownMode != null && !rotShownMode.equals(mode) && showing) {
            rotButton.animate().cancel();
            rotButton.setRotation(-90f);
            rotButton.animate().rotation(0f).setDuration(OUT_MS).setInterpolator(new DecelerateInterpolator()).start();
        }
        rotShownMode = mode;
        if (vsButton != null) {
            // 단독 앱이 없거나 Provider 가 안 잡히면 숨긴다. 읽기 전에는 마지막으로 알던 값.
            Boolean on = svc.volRemote.lastEnabled;
            vsButton.setVisibility(svc.volRemote.available ? View.VISIBLE : View.GONE);
            vsButton.setText(ctx.getString(on == null ? R.string.panel_volume_sync
                    : on ? R.string.panel_volume_sync_on : R.string.panel_volume_sync_off));
        }
    }

    String builtKey;
    final java.util.HashMap<String, Drawable> iconCache = new java.util.HashMap<>();

    String contentKey() {
        return svc.recentPkgs + "|" + (root == null ? 0 : root.getWidth()) + "x" + (root == null ? 0 : root.getHeight());
    }

    /** 목록으로 격자를 다시 그린다. */
    void rebuild() {
        if (!attached) return;
        builtKey = contentKey();
        if (side != null) { rebuildSide(); return; }
        if (grid == null) return;
        grid.removeAllViews();
        firstItem = null;
        int width = root.getWidth() - dp(32);
        if (width <= 0) width = ctx.getResources().getDisplayMetrics().widthPixels - dp(32);
        int cellW = dp(104);
        int cols = Math.max(3, width / cellW);
        cellW = width / cols;
        grid.setColumnCount(cols);
        List<String> pkgs = new ArrayList<>(svc.recentPkgs);
        PackageManager pm = ctx.getPackageManager();
        if (pkgs.isEmpty()) {
            TextView empty = new TextView(ctx);
            empty.setText(ctx.getString(R.string.panel_empty));
            empty.setTextColor(0xFFBDBDBD);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            empty.setPadding(0, dp(24), 0, 0);
            grid.addView(empty);
            return;
        }
        for (final String pkg : pkgs) {
            CharSequence label = pkg;
            Drawable icon = null;
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                label = pm.getApplicationLabel(ai);
                icon = pm.getApplicationIcon(ai);
            } catch (PackageManager.NameNotFoundException e) {
                continue;
            }
            FrameLayout cell = new FrameLayout(ctx);
            cell.setPadding(dp(3), dp(3), dp(3), dp(3));
            LinearLayout box = new LinearLayout(ctx);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER_HORIZONTAL);
            box.setPadding(dp(4), dp(11), dp(4), dp(8));
            box.setBackground(focusBg(0x00000000, 14));
            ImageView iv = new ImageView(ctx);
            iv.setImageDrawable(icon);
            box.addView(iv, new LinearLayout.LayoutParams(dp(56), dp(56)));
            TextView tv = new TextView(ctx);
            tv.setText(label);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setGravity(Gravity.CENTER_HORIZONTAL);
            tv.setPadding(0, dp(6), 0, 0);
            box.addView(tv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            box.setFocusable(true);
            box.setClickable(true);
            box.setOnClickListener(v -> open(pkg));
            cell.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (firstItem == null) firstItem = box;

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = cellW;
            glp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            grid.addView(cell, glp);
        }
        // 게임패드로 열었을 때(터치 모드가 아닐 때) 첫 항목에 포커스. 터치 모드면 첫 D패드 입력 때 준다.
        View f0 = focusPref != null ? focusPref : firstItem;
        if (f0 != null && !root.isInTouchMode()) f0.requestFocus();
    }

    /** 항목 하나(아이콘 + 이름). 포커스 표시 있음. */
    View makeItem(final String pkg, PackageManager pm) {
        CharSequence label;
        Drawable icon;
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            label = pm.getApplicationLabel(ai);
            icon = iconCache.get(pkg);
            if (icon == null) {
                icon = pm.getApplicationIcon(ai);
                iconCache.put(pkg, icon);
            }
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(4), dp(10), dp(4), dp(8));
        box.setBackground(focusBg(0x00000000, 14));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(icon);
        box.addView(iv, new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setGravity(Gravity.CENTER_HORIZONTAL);
        tv.setPadding(0, dp(6), 0, 0);
        box.addView(tv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.setFocusable(true);
        box.setClickable(true);
        box.setOnClickListener(v -> open(pkg));
        return box;
    }

    /** 1.29 아래로 쓸어 닫기 기준 거리. */
    static final int CLOSE_DRAG_DP = 48;
    /** 1.29 패널 맨 아래에서 위로 쓸어 닫기: 이 높이 안에서 시작한 터치가 위로 touchSlop 넘게(세로 우세) 움직이면 닫는다(띠 20dp, 맨 아래 버튼의 아래쪽 절반까지). */
    static final int EDGE_UP_DP = 40;   // 버튼(52dp, 바닥에서 14dp)의 아래쪽 절반까지
    static final int CELL_W_DP = 96, CELL_H_DP = 104, EDGE_DP = 10, BTN_H_DP = 60;
    /**
     * 아래 버튼(1.27): 지름·높이 BTN_H_DP - 8 = 52dp(1.26 까지 40dp — 작고 화면 끝에 붙어 빗나간 탭이 패널을 닫았다, 사용자 보고).
     * 화면 아래에서 BTN_BOTTOM_DP, 좌우 가장자리에서 BTN_EDGE_DP 띄우고, 위아래 두 줄 사이 BTN_GAP_DP.
     * 빗나간 탭: 버튼 둘레 BTN_SLOP_DP 안이면 가장 가까운 버튼을 누른 것으로, 그 밖이라도 아래 버튼 띠 안이면 닫지 않는다(onEmptyTap).
     */
    static final int BTN_BOTTOM_DP = 14, BTN_EDGE_DP = 16, BTN_GAP_DP = 10, BTN_SLOP_DP = 12;
    /** 좌우 배치 때 실제로 놓은 칸 수(dump 용) */
    int sideSlots, sideCols, sideRows;

    /**
     * 좌우 배치 (1.14, 기기를 쥐었을 때 가운데는 엄지가 닿기 어렵다).
     * 가운데 폭(화면 너비의 약 1/3)을 비우고 양쪽 가장자리에 칸을 만든다. 엄지 기준점(각 가장자리, 높이 55%)에서
     * 가까운 칸부터 정렬해, 최근 앱 순서대로 왼쪽·오른쪽을 번갈아 채운다. 넘치는 앱은 보이지 않는다(칸 수까지만).
     * 기능 버튼: 왼쪽 아래 = 위 화면 최근 앱, 포커스 위로 (둘 다 위 화면으로 가는 버튼, 왼쪽 D패드 쪽),
     *           오른쪽 아래 = 회전 모드, 볼륨 동기화.
     */
    void rebuildSide() {
        clearLabels("rebuildSide");
        side.removeAllViews();
        firstItem = null;
        int W = side.getWidth(), H = side.getHeight();
        if (W <= 0 || H <= 0) { side.post(this::rebuildSide); return; }
        int cw = dp(CELL_W_DP), ch = dp(CELL_H_DP), edge = dp(EDGE_DP), bh = dp(BTN_H_DP);
        int sideW = (W - W / 3) / 2 - edge;
        int cols = Math.max(1, Math.min(3, sideW / cw));
        // 버튼 자리: 왼쪽 2개, 오른쪽 1개를 아래에 세로로 쌓는다.
        int btnArea = dp(BTN_BOTTOM_DP + 2 * (BTN_H_DP - 8) + BTN_GAP_DP);
        int leftBtnH = btnArea, rightBtnH = btnArea;
        int rowsL = Math.max(1, (H - leftBtnH - dp(4)) / ch);
        int rowsR = Math.max(1, (H - rightBtnH - dp(4)) / ch);
        sideCols = cols;
        sideRows = Math.max(rowsL, rowsR);
        // 칸 목록 (중심 좌표)
        List<int[]> left = new ArrayList<>(), right = new ArrayList<>();
        float thumbY = (H + side.getTop()) * 0.55f - side.getTop();   // 화면 높이 55% (판 기준 좌표로)
        for (int c = 0; c < cols; c++) {
            for (int r = 0; r < rowsL; r++) left.add(new int[]{edge + c * cw, r * ch});
            for (int r = 0; r < rowsR; r++) right.add(new int[]{W - edge - (c + 1) * cw, r * ch});
        }
        final float ty = thumbY;
        java.util.Comparator<int[]> byL = (a, b) -> Float.compare(dist(a[0] + cw / 2f, a[1] + ch / 2f, 0, ty),
                dist(b[0] + cw / 2f, b[1] + ch / 2f, 0, ty));
        java.util.Comparator<int[]> byR = (a, b) -> Float.compare(dist(a[0] + cw / 2f, a[1] + ch / 2f, W, ty),
                dist(b[0] + cw / 2f, b[1] + ch / 2f, W, ty));
        java.util.Collections.sort(left, byL);
        java.util.Collections.sort(right, byR);
        sideSlots = left.size() + right.size();

        PackageManager pm = ctx.getPackageManager();
        int li = 0, ri = 0, n = 0;
        for (String pkg : new ArrayList<>(svc.recentPkgs)) {
            boolean toLeft = (n % 2 == 0) ? li < left.size() : ri >= right.size();
            View item = makeItem(pkg, pm);
            if (item == null) continue;
            int[] slot;
            if (toLeft && li < left.size()) slot = left.get(li++);
            else if (ri < right.size()) slot = right.get(ri++);
            else if (li < left.size()) slot = left.get(li++);
            else break;
            FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(cw, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.leftMargin = slot[0];
            flp.topMargin = slot[1];
            side.addView(item, flp);
            if (firstItem == null) firstItem = item;
            n++;
        }
        if (n == 0) {
            TextView empty = new TextView(ctx);
            empty.setText(ctx.getString(R.string.panel_empty));
            empty.setTextColor(0xFFBDBDBD);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            FrameLayout.LayoutParams elp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            // 1.24: 가운데에는 맞바꾸기 카드가 오므로 빈 목록 안내는 위쪽 가운데에
            elp.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
            elp.topMargin = dp(8);
            side.addView(empty, elp);
        }
        placeSwapCard(W, H, edge + cols * cw, W - edge - cols * cw);
        // 버튼: 아래 좌우 모서리
        int bEdge = dp(BTN_EDGE_DP), b1 = dp(BTN_BOTTOM_DP), b2 = dp(BTN_BOTTOM_DP + BTN_H_DP - 8 + BTN_GAP_DP);
        addSideButton(btnFocusTop, Gravity.LEFT | Gravity.BOTTOM, bEdge, b1);
        addSideButton(btnRecentsTop, Gravity.LEFT | Gravity.BOTTOM, bEdge, b2);
        addSideButton(rotButton, Gravity.RIGHT | Gravity.BOTTOM, bEdge, b1);
        addSideButton(vsButton, Gravity.RIGHT | Gravity.BOTTOM, bEdge, b2);
        addSideButton(btnHelp, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM, 0, b1);   // 1.25 (?) 맨 아래 줄 가운데
        View f0 = focusPref != null ? focusPref : firstItem;
        if (f0 != null && !root.isInTouchMode()) f0.requestFocus();
    }

    void addSideButton(View b, int gravity, int sideMargin, int bottom) {
        if (b == null) return;
        if (b.getParent() != null) ((ViewGroup) b.getParent()).removeView(b);
        int h = dp(BTN_H_DP - 8);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(b instanceof ImageView ? h : ViewGroup.LayoutParams.WRAP_CONTENT, h);
        lp.gravity = gravity;
        if ((gravity & Gravity.LEFT) == Gravity.LEFT) lp.leftMargin = sideMargin; else lp.rightMargin = sideMargin;
        lp.bottomMargin = bottom;
        side.addView(b, lp);
    }

    // ---- 1.24 화면 맞바꾸기 카드: 실제 화면 배치처럼 세로로 [위 화면 앱] [교환 버튼] [아래 화면 앱]. 글자 버튼·설명 문구 없음.

    static final int SWAP_MAX_W_DP = 200, SWAP_MIN_W_DP = 120, SWAP_BTN_DP = 56;

    /** 카드 자체는 포커스 대상이 아니고 교환 버튼만 포커스를 받는다(좌우 앱 칸 사이에서 D패드로 닿는다). */
    LinearLayout makeSwapCard() {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(8), dp(8), dp(8), dp(8));
        card.setClickable(true);   // 카드 안 빈 곳을 눌러도 패널이 닫히지 않게
        card.setFocusable(View.NOT_FOCUSABLE);

        LinearLayout.LayoutParams wrap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        card.addView(swapApp(true), wrap);

        swapButton = new ImageView(ctx);
        swapButton.setImageResource(R.drawable.ic_swap);
        swapButton.setScaleType(ImageView.ScaleType.CENTER);
        swapButton.setBackground(focusBg(0x33FFFFFF, SWAP_BTN_DP / 2f));
        swapButton.setContentDescription(ctx.getString(R.string.panel_swap));
        swapButton.setFocusable(true);
        swapButton.setClickable(true);
        swapButton.setOnClickListener(v -> {
            if (swapState == null || !swapState.enabled()) return;
            // 반 바퀴 도는 짧은 움직임. 맞바꾸기와 패널 닫힘은 기다리지 않고 바로 시작한다.
            v.animate().cancel();
            v.setRotation(0f);
            v.animate().rotation(180f).setDuration(OUT_MS).start();
            hide("button swap");
            svc.screenSwap.swap("panel");
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(SWAP_BTN_DP), dp(SWAP_BTN_DP));
        blp.gravity = Gravity.CENTER_HORIZONTAL;
        blp.topMargin = dp(10);
        blp.bottomMargin = dp(10);
        card.addView(swapButton, blp);

        card.addView(swapApp(false), new LinearLayout.LayoutParams(wrap));
        return card;
    }

    /** 앱 아이콘(좌우 앱 칸과 같은 56dp) + 그 아래 작은 이름 한 줄. */
    LinearLayout swapApp(boolean top) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView iv = new ImageView(ctx);
        TextView name = new TextView(ctx);
        name.setTextColor(Color.WHITE);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER_HORIZONTAL);
        // 위 화면 앱은 이름 → 아이콘, 아래 화면 앱은 아이콘 → 이름: 두 아이콘이 바꾸기 버튼에 붙고 이름이 바깥에 온다.
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(56), dp(56));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (top) {
            name.setPadding(0, 0, 0, dp(6));
            box.addView(name, nlp);
            box.addView(iv, ilp);
        } else {
            name.setPadding(0, dp(6), 0, 0);
            box.addView(iv, ilp);
            box.addView(name, nlp);
        }
        if (top) { swapTopIcon = iv; swapTopName = name; swapTopBox = box; }
        else { swapBottomIcon = iv; swapBottomName = name; swapBottomBox = box; }
        return box;
    }

    LinearLayout swapTopBox, swapBottomBox;

    /** 지금 두 화면 앱으로 카드 값을 맞춘다(보이기 직전, 그리고 열려 있는 동안 창이 바뀔 때). */
    void updateSwap() {
        if (swapCard == null) return;
        swapState = svc.screenSwap.state();
        fillSwapApp(swapTopIcon, swapTopName, swapState.top, swapState.topHome);
        fillSwapApp(swapBottomIcon, swapBottomName, swapState.bottom, swapState.bottomHome);
        // 비활성(둘 다 홈, 두 화면을 함께 쓰는 앱)은 글자 없이 흐리게만.
        boolean en = swapState.enabled();
        swapButton.setEnabled(en);
        swapButton.setFocusable(en);
        swapButton.setRotation(0f);
        float a = en ? 1f : 0.35f;
        swapButton.setAlpha(a);
        swapTopBox.setAlpha(a);
        swapBottomBox.setAlpha(a);
    }

    void fillSwapApp(ImageView iv, TextView name, String pkg, boolean isHome) {
        if (isHome) {
            iv.setImageResource(R.drawable.ic_swap_home);
            name.setText(ctx.getString(R.string.swap_home));
            return;
        }
        PackageManager pm = ctx.getPackageManager();
        Drawable icon = null;
        CharSequence label = pkg;
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            icon = iconCache.get(pkg);
            if (icon == null) { icon = pm.getApplicationIcon(ai); iconCache.put(pkg, icon); }
            label = pm.getApplicationLabel(ai);
        } catch (PackageManager.NameNotFoundException ignored) { }
        iv.setImageDrawable(icon);
        name.setText(label);
    }

    /** 좌우 앱 칸 사이 가운데(leftEnd..rightStart)에 카드를 놓는다. 자리가 모자라면 숨긴다. */
    void placeSwapCard(int W, int H, int leftEnd, int rightStart) {
        if (swapCard == null) return;
        if (swapCard.getParent() != null) ((ViewGroup) swapCard.getParent()).removeView(swapCard);
        int mid = rightStart - leftEnd;
        int cardW = Math.min(mid - dp(16), dp(SWAP_MAX_W_DP));
        if (cardW < dp(SWAP_MIN_W_DP)) { swapCard.setVisibility(View.GONE); swapPlaced = "hidden (narrow " + mid + "px)"; return; }
        swapCard.setVisibility(View.VISIBLE);
        swapCard.measure(View.MeasureSpec.makeMeasureSpec(cardW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = swapCard.getMeasuredHeight();
        // 1.25: 맨 아래 줄 가운데에 (?) 버튼이 오므로 그 줄 높이를 비우고 남은 높이의 가운데에
        H = H - dp(BTN_BOTTOM_DP + BTN_H_DP - 8 + 6);
        if (h > H - dp(8)) { swapCard.setVisibility(View.GONE); swapPlaced = "hidden (short " + H + "px)"; return; }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = leftEnd + (mid - cardW) / 2;
        lp.topMargin = Math.max(0, (H - h) / 2);
        side.addView(swapCard, lp);
        swapPlaced = lp.leftMargin + "," + lp.topMargin + " " + cardW + "x" + h;
    }

    /** dump 용: 아래 버튼들의 화면 좌표(left,top-right,bottom). */
    String buttonBounds() {
        StringBuilder b = new StringBuilder();
        String[] names = {"recentsTop", "focusTop", "rotation", "volume", "help"};
        View[] vs = {btnRecentsTop, btnFocusTop, rotButton, vsButton, btnHelp};
        for (int i = 0; i < vs.length; i++) {
            View v = vs[i];
            if (v == null || v.getParent() == null || v.getVisibility() != View.VISIBLE) continue;
            int[] l = new int[2];
            v.getLocationOnScreen(l);
            b.append(' ').append(names[i]).append('=').append(l[0]).append(',').append(l[1]).append('-')
                    .append(l[0] + v.getWidth()).append(',').append(l[1] + v.getHeight());
        }
        return b.toString();
    }

    /** dump 용: 카드 자리 */
    String swapPlaced = "-";

    static float dist(float x, float y, float x0, float y0) {
        float dx = x - x0, dy = y - y0;
        return dx * dx + dy * dy;
    }

    final Runnable autoUpdateCheck = this::autoUpdateCheck;

    void autoUpdateCheck() { Updater.autoCheck(ctx, Updater.AUTO_PANEL_MS, "panel"); }

    /** 상태 줄의 "새 버전" 표시: 패널을 닫고 이 화면에 설정 화면을 열어 업데이트 항목을 보인다. */
    void openUpdate() {
        hide("update badge");
        svc.openSettingsUpdate(displayId, "update");
    }

    /** 그 앱을 이 화면에 연다. 위 화면에서 돌던 태스크면 이 화면으로 옮겨 온다. */
    void open(String pkg) {
        Intent i = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) {
            svc.L("recents open " + pkg + ": no launch intent");
            return;
        }
        // NO_USER_ACTION: 지금 이 화면 앞 앱이 userLeaving 으로 PIP 에 들어가지 않게(아래 화면 PIP 는 다루기 어렵다, 1.8 참고).
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        // 1.26: 두 화면을 쓰는 앱은 본 화면이 위에 있어야 두 화면을 다 쓴다 → 위 화면에서 연다
        boolean dual = svc.featDualTop && svc.dualApps.contains(pkg);
        int target = dual ? android.view.Display.DEFAULT_DISPLAY : displayId;
        ActivityOptions o = ActivityOptions.makeBasic();
        o.setLaunchDisplayId(target);
        try {
            svc.startActivity(i, o.toBundle());
            svc.L("recents open " + pkg + " on d" + target + (dual ? " (dual-screen app)" : ""));
        } catch (RuntimeException e) {
            svc.L("W recents open " + pkg + " failed: " + e);
        }
        hide("open " + pkg);
    }
}
