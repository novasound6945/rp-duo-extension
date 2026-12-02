package org.duo.swipehome;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 기능 스위치 (SharedPreferences "duo").
 *
 * 설정 화면·서비스·dump 명령이 모두 이 값을 읽고 쓴다. 서비스는 OnSharedPreferenceChangeListener 로
 * 값이 바뀌는 즉시 따라간다(같은 프로세스라 재시작이 필요 없다).
 *
 * 옮겨 오기: prefs_version 이 없을 때 한 번만 한다.
 *   - prefs 에 다른 키가 하나라도 있으면 기존 설치(예전 판은 기능이 모두 켜짐으로 고정)라서 다섯 개 모두 켜짐.
 *   - 비어 있으면 새 설치라서 NEW_INSTALL_DEFAULTS.
 */
final class Features {
    static final String PREFS = "duo";
    static final String KEY_VERSION = "prefs_version";
    static final int VERSION = 1;

    /** 아래 화면 아래쪽 제스처 띠와 홈 핸들(띠가 하는 일 전체). */
    static final String GESTURES = "feat_gestures";
    /** 아래 화면 최근 앱 패널. 끄면 '쓸고 멈춤'이 위 화면 시스템 최근 앱(GLOBAL_ACTION_RECENTS)을 띄운다. */
    static final String RECENTS_PANEL = "feat_recents_panel";
    /**
     * 두 화면 회전 통일: 아래 화면은 위 화면의 실제 회전을 따르고(띠 창의 screenOrientation),
     * 위 화면은 전체 화면 앱이 아니면 센서를 따른다(1px 감시 창의 FULL_SENSOR).
     * 끄면 우리 창은 방향을 요구하지 않는다. 회전 모드(강제 가로·세로)는 이 스위치와 따로 동작한다.
     */
    static final String ROTATION = "feat_rotation";
    /** 위 화면에 굳은 반투명 띠 자동 지우기. 1.24 부터 사용자용 수동 수단('띠 지우기' 아이콘)은 없다(dump heal 은 시험용). */
    static final String AUTO_HEAL = "feat_auto_heal";
    /** 아래 화면 PIP 창의 ✕ 버튼. */
    static final String PIP_CLOSE = "feat_pip_close";

    /**
     * 두 화면 앱은 위 화면에서 열기(1.26, 선택 기능): 두 화면을 함께 쓰는 앱(DualApps 가 기억)을 패널에서 고르면 위 화면에서 열고,
     * 아래 화면에만 뜨면 위로 옮기고, 그 앱을 아래로 내리는 맞바꾸기를 막는다. 새 설치·기존 설치 모두 기본 꺼짐(옮겨 오기에서도 켜지 않음).
     * 꺼져 있어도 두 화면을 쓴 앱의 기억은 계속한다.
     */
    static final String DUAL_TOP = "feat_dual_top";

    static final String[] KEYS = {GESTURES, RECENTS_PANEL, ROTATION, AUTO_HEAL, PIP_CLOSE, DUAL_TOP};
    /** 새 설치 기본값: 제스처 on, 패널 on, 회전 통일 off, 자동 지우기 on(1.24, 수동 아이콘을 없애서), PIP 닫기 off, 두 화면 앱 위에서 열기 off. */
    static final boolean[] NEW_INSTALL_DEFAULTS = {true, true, false, true, false, false};

    private Features() { }

    /** 옮겨 오기를 마친 prefs. */
    static SharedPreferences prefs(Context c) {
        SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        migrate(sp);
        migrateRotationMode(sp);
        return sp;
    }

    /** 옮겨 오기. 이번에 실제로 했으면 "existing" 또는 "new", 이미 했으면 null. */
    static synchronized String migrate(SharedPreferences sp) {
        if (sp.contains(KEY_VERSION)) return null;
        boolean existing = !sp.getAll().isEmpty();
        SharedPreferences.Editor e = sp.edit();
        // 기존 설치는 예전 판에 있던 기능을 모두 켜짐으로. 1.26 의 선택 기능(DUAL_TOP)은 예전에 없던 것이라 켜지 않는다.
        for (int i = 0; i < KEYS.length; i++) {
            e.putBoolean(KEYS[i], (existing && !DUAL_TOP.equals(KEYS[i])) || NEW_INSTALL_DEFAULTS[i]);
        }
        e.putInt(KEY_VERSION, VERSION);
        e.commit();
        return existing ? "existing" : "new";
    }

    /**
     * 회전 모드 옮겨 오기(1.23): rotation_mode 가 없으면 1.22 까지의 force_portrait_on 이 true 일 때 portrait, 아니면 auto.
     * 이번에 실제로 했으면 쓴 값, 이미 있으면 null.
     */
    static synchronized String migrateRotationMode(SharedPreferences sp) {
        if (sp.contains("rotation_mode")) return null;
        String m = sp.getBoolean("force_portrait_on", false) ? "portrait" : "auto";
        sp.edit().putString("rotation_mode", m).commit();
        return m;
    }

    static boolean isKey(String key) {
        for (String k : KEYS) if (k.equals(key)) return true;
        return false;
    }

    static boolean defaultOf(String key) {
        for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(key)) return NEW_INSTALL_DEFAULTS[i];
        return false;
    }

    static boolean get(Context c, String key) {
        return prefs(c).getBoolean(key, defaultOf(key));
    }

    static void set(Context c, String key, boolean on) {
        prefs(c).edit().putBoolean(key, on).apply();
    }

    /** "feat_gestures=on feat_recents_panel=on ..." */
    static String summary(Context c) {
        SharedPreferences sp = prefs(c);
        StringBuilder b = new StringBuilder();
        for (String k : KEYS) {
            if (b.length() > 0) b.append(' ');
            b.append(k).append('=').append(sp.getBoolean(k, defaultOf(k)) ? "on" : "off");
        }
        b.append(' ').append(KEY_VERSION).append('=').append(sp.getInt(KEY_VERSION, -1));
        return b.toString();
    }

    /** 새로 설치했을 때의 기본값 표. */
    static String defaultsTable() {
        StringBuilder b = new StringBuilder("new-install defaults:\n");
        for (int i = 0; i < KEYS.length; i++) {
            b.append("  ").append(KEYS[i]).append(" = ").append(NEW_INSTALL_DEFAULTS[i] ? "on" : "off").append('\n');
        }
        b.append("(existing install without ").append(KEY_VERSION).append(": all on except ").append(DUAL_TOP).append(")");
        return b.toString();
    }
}
