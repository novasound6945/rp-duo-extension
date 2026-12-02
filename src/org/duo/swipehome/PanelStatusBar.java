package org.duo.swipehome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.BatteryManager;
import android.os.Handler;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Date;
import java.util.HashSet;
import java.util.Set;

/**
 * 최근 앱 패널 맨 위 줄 (1.23): 가운데 제목은 그대로 두고, 왼쪽에 시계, 오른쪽에 와이파이와 배터리.
 *
 * 패널은 숨어 있는 동안 미리 그려 두는 구조라서, 보이기 직전에 refresh() 로 값을 한 번 맞추고
 * 보이는 동안만 startLive() 로 실시간 갱신(TIME_TICK, 배터리 방송, 와이파이 네트워크 콜백)을 등록한다. 닫히면 stopLive().
 * 와이파이는 TRANSPORT_WIFI 네트워크가 하나라도 있는지로 본다(기본 네트워크가 VPN 이어도 맞게). SSID 는 위치 권한이 필요해 표시하지 않는다.
 * 모든 뷰는 포커스 대상이 아니다(게임패드 이동에 끼어들지 않게).
 *
 * 1.24: 시계 오른쪽에 작은 "새 버전" 표시(Updater 가 저장한 최신 릴리즈가 설치본보다 높을 때만). 터치로만 누른다(포커스 불가 —
 * 게임패드 이동 순서를 바꾸지 않으려고). 누르면 onUpdate(패널 닫고 아래 화면에 설정 화면).
 */
final class PanelStatusBar {
    static final int TEXT_COLOR = 0xFFBDBDBD;
    static final float TEXT_SP = 14;
    /** 잔량 칸이 그림 너비(26) 중 차지하는 가로 범위 3..21 (ic_panel_battery_fill.xml 과 같아야 함). */
    static final float FILL_L = 3f, FILL_W = 18f, VIEW_W = 26f;

    final SwipeHomeService svc;
    final Context ctx;
    final Handler handler;
    final float density;

    FrameLayout header;
    TextView clock, percent, updateBadge;
    /** "새 버전" 표시를 눌렀을 때 (RecentsPanel 이 넣는다). */
    Runnable onUpdate;
    ImageView wifi, bolt, battery;
    LayerDrawable batteryDrawable;

    boolean live;
    final Set<Network> wifiNetworks = new HashSet<>();
    boolean wifiConnected;
    /** dump 용 마지막 값 */
    String lastText = "-";

    PanelStatusBar(SwipeHomeService svc, Context ctx, Handler handler) {
        this.svc = svc;
        this.ctx = ctx;
        this.handler = handler;
        this.density = ctx.getResources().getDisplayMetrics().density;
    }

    int dp(float v) { return Math.round(v * density); }

    /** 제목을 가운데 두고 양옆에 시계·상태를 놓은 줄을 만든다. sideMargin 은 좌우 여백. */
    View build(TextView title, int sideMargin) {
        header = new FrameLayout(ctx);
        noFocus(header);
        header.addView(title, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL));

        // 왼쪽: 시계 + (있으면) "새 버전" 표시
        LinearLayout left = new LinearLayout(ctx);
        left.setOrientation(LinearLayout.HORIZONTAL);
        left.setGravity(Gravity.CENTER_VERTICAL);
        noFocus(left);
        clock = text();
        left.addView(clock, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        updateBadge = new TextView(ctx);
        updateBadge.setText(ctx.getString(R.string.panel_update_badge));
        updateBadge.setTextColor(0xFFFFFFFF);
        updateBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        updateBadge.setSingleLine(true);
        updateBadge.setPadding(dp(7), dp(1), dp(7), dp(2));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF2E7D32);
        bg.setCornerRadius(dp(9));
        updateBadge.setBackground(bg);
        noFocus(updateBadge);
        updateBadge.setOnClickListener(v -> { if (onUpdate != null) onUpdate.run(); });
        updateBadge.setVisibility(View.GONE);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.leftMargin = dp(8);
        left.addView(updateBadge, ulp);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.LEFT | Gravity.CENTER_VERTICAL);
        clp.leftMargin = sideMargin;
        header.addView(left, clp);

        LinearLayout right = new LinearLayout(ctx);
        right.setOrientation(LinearLayout.HORIZONTAL);
        right.setGravity(Gravity.CENTER_VERTICAL);
        noFocus(right);
        wifi = icon(R.drawable.ic_panel_wifi);
        right.addView(wifi, new LinearLayout.LayoutParams(dp(16), dp(16)));
        bolt = icon(R.drawable.ic_panel_bolt);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(8), dp(12));
        blp.leftMargin = dp(10);
        right.addView(bolt, blp);
        battery = new ImageView(ctx);
        noFocus(battery);
        Drawable d = ctx.getDrawable(R.drawable.ic_panel_battery);
        if (d instanceof LayerDrawable) {
            batteryDrawable = (LayerDrawable) d.mutate();
            battery.setImageDrawable(batteryDrawable);
        }
        LinearLayout.LayoutParams balp = new LinearLayout.LayoutParams(dp(22), dp(12));
        balp.leftMargin = dp(3);
        right.addView(battery, balp);
        percent = text();
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.leftMargin = dp(5);
        right.addView(percent, plp);
        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        rlp.rightMargin = sideMargin;
        header.addView(right, rlp);
        return header;
    }

    TextView text() {
        TextView t = new TextView(ctx);
        t.setTextColor(TEXT_COLOR);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_SP);
        t.setSingleLine(true);
        noFocus(t);
        return t;
    }

    ImageView icon(int res) {
        ImageView v = new ImageView(ctx);
        v.setImageResource(res);
        noFocus(v);
        return v;
    }

    static void noFocus(View v) {
        v.setFocusable(View.NOT_FOCUSABLE);
        v.setFocusableInTouchMode(false);
    }

    // ---- 값 읽기

    /** 보이기 직전: 지금 값을 동기적으로 읽어 한 번 그린다. */
    void refresh() {
        if (header == null) return;
        updateClock();
        Intent b = null;
        try {
            b = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        } catch (RuntimeException ignored) { }
        updateBattery(b);
        wifiConnected = wifiNow();
        updateWifi();
        updateBadge();
    }

    /** "새 버전" 표시를 저장된 확인 결과에 맞춘다(prefs 읽기뿐이라 보이기 직전에 불러도 된다). */
    void updateBadge() {
        if (updateBadge == null) return;
        boolean on = Updater.available(ctx);
        updateBadge.setVisibility(on ? View.VISIBLE : View.GONE);
        remember();
    }

    void updateClock() {
        if (clock == null) return;
        clock.setText(DateFormat.getTimeFormat(ctx).format(new Date()));
        remember();
    }

    void updateBattery(Intent b) {
        if (percent == null || b == null) return;
        int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int plugged = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        int status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        if (level < 0 || scale <= 0) return;
        int pct = Math.round(level * 100f / scale);
        percent.setText(pct + "%");
        if (batteryDrawable != null) {
            Drawable fill = batteryDrawable.findDrawableByLayerId(R.id.battery_level);
            if (fill != null) fill.setLevel(Math.round((FILL_L + FILL_W * pct / 100f) / VIEW_W * 10000f));
        }
        // 시스템 상태 표시줄처럼 전원이 꽂혀 있으면 번개(기기 확인: 꽂혀 있어도 status 가 DISCHARGING(3)으로 오는 때가 있다).
        boolean charging = plugged != 0 || status == BatteryManager.BATTERY_STATUS_CHARGING;
        bolt.setVisibility(charging ? View.VISIBLE : View.GONE);
        remember();
    }

    void updateWifi() {
        if (wifi == null) return;
        wifi.setImageResource(wifiConnected ? R.drawable.ic_panel_wifi : R.drawable.ic_panel_wifi_off);
        wifi.setAlpha(wifiConnected ? 1f : 0.4f);
        remember();
    }

    void remember() {
        lastText = (clock != null ? clock.getText() : "") + " wifi=" + wifiConnected
                + " battery=" + (percent != null ? percent.getText() : "")
                + (bolt != null && bolt.getVisibility() == View.VISIBLE ? " charging" : "")
                + (updateBadge != null && updateBadge.getVisibility() == View.VISIBLE ? " updateBadge" : "");
    }

    /** 지금 와이파이 네트워크가 있는지(동기). VPN 이 기본 네트워크여도 밑의 와이파이를 찾는다. */
    boolean wifiNow() {
        ConnectivityManager cm = ctx.getSystemService(ConnectivityManager.class);
        if (cm == null) return false;
        try {
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities c = cm.getNetworkCapabilities(n);
                if (c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        && !c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return true;
            }
        } catch (RuntimeException e) {
            svc.L("W status wifi check: " + e);
        }
        return false;
    }

    // ---- 실시간 갱신 (보이는 동안만)

    final BroadcastReceiver timeReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateClock(); }
    };
    final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateBattery(i); }
    };
    final ConnectivityManager.NetworkCallback wifiCallback = new ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(Network n) {
            wifiNetworks.add(n);
            setWifi(true);
        }
        @Override public void onLost(Network n) {
            wifiNetworks.remove(n);
            setWifi(!wifiNetworks.isEmpty());
        }
    };

    void setWifi(boolean on) {
        if (on == wifiConnected) return;
        wifiConnected = on;
        updateWifi();
    }

    void startLive() {
        if (live || header == null) return;
        live = true;
        IntentFilter tf = new IntentFilter(Intent.ACTION_TIME_TICK);
        tf.addAction(Intent.ACTION_TIME_CHANGED);
        tf.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        try {
            svc.registerReceiver(timeReceiver, tf, null, handler);
            svc.registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED), null, handler);
        } catch (RuntimeException e) {
            svc.L("W status receivers: " + e);
        }
        ConnectivityManager cm = ctx.getSystemService(ConnectivityManager.class);
        if (cm != null) {
            wifiNetworks.clear();
            try {
                NetworkRequest req = new NetworkRequest.Builder()
                        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                        .build();
                cm.registerNetworkCallback(req, wifiCallback, handler);
            } catch (RuntimeException e) {
                svc.L("W status wifi callback: " + e);
            }
        }
    }

    void stopLive() {
        if (!live) return;
        live = false;
        try { svc.unregisterReceiver(timeReceiver); } catch (RuntimeException ignored) { }
        try { svc.unregisterReceiver(batteryReceiver); } catch (RuntimeException ignored) { }
        ConnectivityManager cm = ctx.getSystemService(ConnectivityManager.class);
        if (cm != null) {
            try { cm.unregisterNetworkCallback(wifiCallback); } catch (RuntimeException ignored) { }
        }
    }
}
