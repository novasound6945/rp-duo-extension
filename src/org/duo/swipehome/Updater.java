package org.duo.swipehome;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.format.DateUtils;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.net.ssl.SSLException;

/**
 * 앱 내 업데이트 (GitHub 릴리즈).
 *
 * 통신은 두 가지뿐이다: 릴리즈 정보 GET(api.github.com) 과 APK 내려받기(릴리즈 자산 주소). 둘 다 백그라운드 스레드.
 *   자동 확인(prefs update_auto_check, 기본 켜짐)은 패널이 열릴 때 24시간, 설정 화면이 열릴 때 6시간이 지났을 때만 한다.
 *   꺼져 있으면 사용자가 '지금 확인'·'업데이트'를 누를 때(또는 dump 시험 명령) 말고는 접속하지 않는다.
 *
 * 저장(prefs "duo", 키는 모두 update_ 로 시작): 확인 결과·시각·오류, 설치 결과. 서비스와 설정 화면은 prefs 변경 알림으로 따라간다
 * (서비스: 패널 상태 줄의 "새 버전" 표시, 설정 화면: 업데이트 항목). '확인 중·내려받는 중'처럼 잠깐인 상태는 메모리(busy/progress)에만 두고
 * listeners 로 알린다.
 *
 * 설치: 앱 캐시 폴더(cache/update/)에 받고 → 크기 확인 → getPackageArchiveInfo 로 패키지 이름·versionCode·서명 확인 →
 * PackageInstaller 세션 커밋. 결과는 InstallResultReceiver(exported=false)가 받는다. 받은 파일은 세션에 쓴 뒤 바로 지우고,
 * 남은 것이 있으면 다음 시작 때 지운다.
 */
final class Updater {
    static final String TAG = "DuoUpdate";
    static final String REPO = "novasound6945/rp-duo-extension";
    static final String API = "https://api.github.com/repos/" + REPO + "/releases";
    static final String RELEASES_PAGE = "https://github.com/" + REPO + "/releases";
    static final int TIMEOUT_MS = 8000;
    /** 내려받기는 연결 8초, 읽기는 한 번에 20초까지 멈춰도 기다린다(APK 가 수백 KB 라 보통 몇 초). */
    static final int DOWNLOAD_READ_TIMEOUT_MS = 20000;
    static final long AUTO_PANEL_MS = 24L * 3600 * 1000;
    static final long AUTO_SETTINGS_MS = 6L * 3600 * 1000;
    static final int NOTES_MAX = 600;
    static final int BODY_MAX = 1 << 20;
    static final long APK_MAX = 64L << 20;

    // ---- prefs 키
    static final String K_AUTO = "update_auto_check";
    static final String K_LAST_CHECK = "update_last_check";       // 마지막 '성공한' 확인 시각
    static final String K_LAST_ATTEMPT = "update_last_attempt";   // 마지막 시도 시각(자동 확인 간격은 이것으로 잰다)
    static final String K_ERROR = "update_error";                 // "" 또는 network|rate|notfound|parse|http:<n>
    static final String K_SOURCE = "update_source";               // latest 또는 tag:<태그>
    static final String K_TAG = "update_tag";
    static final String K_NAME = "update_name";
    static final String K_NOTES = "update_notes";
    static final String K_HTML = "update_html_url";
    static final String K_APK_URL = "update_apk_url";
    static final String K_APK_SIZE = "update_apk_size";
    static final String K_APK_NAME = "update_apk_name";
    static final String K_FORCE = "update_force";                 // 0 / 1 = 같은·낮은 버전도 새 버전으로, 설치 검사는 '같음'까지 / 2 = 설치 검사도 건너뜀(시험용)
    static final String K_RESULT = "update_install_result";       // 결과 코드(아래 resultText)
    static final String K_RESULT_ARG = "update_install_arg";      // 결과 문구에 넣을 값(버전, 상태 번호 등)
    static final String K_RESULT_DETAIL = "update_install_detail"; // 시스템이 준 원문(dump 용)
    static final String K_RESULT_TIME = "update_install_time";
    static final String K_INSTALLING_CODE = "update_installing_code";  // 커밋한 APK 의 versionCode (다음 시작 때 성공 판정)
    static final String K_INSTALLING_NAME = "update_installing_name";
    static final String K_INSTALLING_AT = "update_installing_at";      // 커밋 시각(wall clock)
    static final String K_USER_ACTION = "update_user_action";          // 마지막 설치에서 확인 화면이 떴는지: yes|no|-
    static final String K_DL_BYTES = "update_dl_bytes";               // 마지막으로 받은 파일 크기(dump 용)

    static final String[] ALL_KEYS = {K_LAST_CHECK, K_LAST_ATTEMPT, K_ERROR, K_SOURCE, K_TAG, K_NAME, K_NOTES, K_HTML,
            K_APK_URL, K_APK_SIZE, K_APK_NAME, K_FORCE, K_RESULT, K_RESULT_ARG, K_RESULT_DETAIL, K_RESULT_TIME,
            K_INSTALLING_CODE, K_INSTALLING_NAME, K_INSTALLING_AT, K_USER_ACTION, K_DL_BYTES};

    static final String ACTION_RESULT = "org.duo.swipehome.UPDATE_INSTALL_RESULT";

    // ---- 잠깐인 상태 (메모리)
    static final String BUSY_CHECK = "checking", BUSY_DOWNLOAD = "downloading", BUSY_INSTALL = "installing";
    static volatile String busy;
    /** busy 가 installing 이 된 시각(uptime). 확인 화면을 띄운 채 잊은 경우 2분 뒤 다시 확인·설치할 수 있게. */
    static volatile long installingSince;
    static volatile int progress = -1;
    /** '이 출처에서 설치 허용' 화면에 보낸 뒤 돌아오기를 기다리는 중. */
    static volatile boolean awaitingPermission;
    /** 확인 화면(설치 확인)을 띄울 화면. 설정 화면이 보이는 화면, 없으면 -1(시스템 기본). */
    static volatile int uiDisplay = -1;

    static final Handler main = new Handler(Looper.getMainLooper());
    static final CopyOnWriteArrayList<Runnable> listeners = new CopyOnWriteArrayList<>();
    static final ArrayDeque<String> ring = new ArrayDeque<>();

    private Updater() { }

    // ------------------------------------------------------------------ 기록

    static void log(String msg) {
        Log.i(TAG, msg);
        synchronized (ring) {
            ring.addLast(DateUtils.formatElapsedTime(SystemClock.elapsedRealtime() / 1000) + " " + msg);
            while (ring.size() > 30) ring.removeFirst();
        }
        SwipeHomeService s = SwipeHomeService.instance;
        if (s != null) s.L("update " + msg);
    }

    static void notifyUi() {
        main.post(() -> { for (Runnable r : listeners) r.run(); });
    }

    static SharedPreferences sp(Context c) { return Features.prefs(c); }

    // ------------------------------------------------------------------ 버전

    static PackageInfo self(Context c, int flags) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), flags);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    /** 설치본 버전(프로세스 동안 바뀌지 않는다 — 업데이트되면 프로세스가 새로 뜬다). 패널을 열 때 binder 호출을 피하려고 기억해 둔다. */
    static volatile String cachedVersion;
    static volatile long cachedCode = -1;

    static String installedVersion(Context c) {
        if (cachedVersion == null) {
            PackageInfo pi = self(c, 0);
            if (pi == null) return "0";
            cachedCode = pi.getLongVersionCode();
            cachedVersion = pi.versionName != null ? pi.versionName : "0";
        }
        return cachedVersion;
    }

    static long installedCode(Context c) {
        if (cachedCode < 0) installedVersion(c);
        return Math.max(0, cachedCode);
    }

    /** "v1.24" → "1.24" */
    static String stripV(String tag) {
        if (tag == null) return "";
        String t = tag.trim();
        return t.length() > 1 && (t.charAt(0) == 'v' || t.charAt(0) == 'V') ? t.substring(1) : t;
    }

    /** 점으로 나눈 숫자 비교. 각 칸은 앞쪽 숫자만 본다("1.25-beta" → 1, 25). 없는 칸은 0. */
    static int compareVersions(String a, String b) {
        String[] x = stripV(a).split("\\."), y = stripV(b).split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            long p = i < x.length ? leadingNumber(x[i]) : 0;
            long q = i < y.length ? leadingNumber(y[i]) : 0;
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    static long leadingNumber(String s) {
        long n = 0;
        int i = 0;
        while (i < s.length() && Character.isDigit(s.charAt(i)) && i < 12) n = n * 10 + (s.charAt(i++) - '0');
        return n;
    }

    static boolean staleInstalling() {
        return BUSY_INSTALL.equals(busy) && SystemClock.uptimeMillis() - installingSince > 120_000;
    }

    static boolean autoEnabled(Context c) { return sp(c).getBoolean(K_AUTO, true); }

    static String latestTag(Context c) { return sp(c).getString(K_TAG, ""); }

    /** 저장된 최신 릴리즈가 설치본보다 높으면(또는 force) true. */
    static boolean available(Context c) {
        SharedPreferences p = sp(c);
        String tag = p.getString(K_TAG, "");
        if (tag.isEmpty()) return false;
        if (p.getInt(K_FORCE, 0) > 0) return true;
        return compareVersions(tag, installedVersion(c)) > 0;
    }

    // ------------------------------------------------------------------ 확인

    /** 자동 확인: 켜져 있고 마지막 시도가 interval 보다 오래됐을 때만. 메인 스레드에서 불러도 된다(prefs 읽기뿐). */
    static void autoCheck(Context c, long interval, String why) {
        if (!autoEnabled(c)) {
            log("auto (" + why + "): off, no request");
            return;
        }
        long last = sp(c).getLong(K_LAST_ATTEMPT, 0);
        long age = System.currentTimeMillis() - last;
        if (last > 0 && age >= 0 && age < interval) {
            log("auto (" + why + "): last attempt " + (age / 60000) + " min ago, not due");
            return;
        }
        check(c, null, "auto " + why);
    }

    /** 확인. tag 가 null 이면 latest, 아니면 releases/tags/<tag>. 이미 무언가 하는 중이면 넘어간다. */
    static void check(Context c, String tag, String why) {
        final Context app = c.getApplicationContext();
        synchronized (Updater.class) {
            if (busy != null && !staleInstalling()) {
                log("check (" + why + ") skipped: busy " + busy);
                return;
            }
            busy = BUSY_CHECK;
        }
        notifyUi();
        log("check start (" + why + ") " + (tag == null ? "latest" : "tag " + tag));
        new Thread(() -> {
            try {
                doCheck(app, tag);
            } finally {
                busy = null;
                notifyUi();
            }
        }, "update-check").start();
    }

    static void doCheck(Context app, String tag) {
        String url = tag == null ? API + "/latest" : API + "/tags/" + Uri.encode(tag);
        SharedPreferences p = sp(app);
        long now = System.currentTimeMillis();
        HttpURLConnection con = null;
        String err;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(TIMEOUT_MS);
            con.setReadTimeout(TIMEOUT_MS);
            con.setUseCaches(false);
            con.setRequestProperty("Accept", "application/vnd.github+json");
            con.setRequestProperty("User-Agent", "HomeExtension");
            int code = con.getResponseCode();
            if (code == 200) {
                String body = readAll(con.getInputStream(), BODY_MAX);
                JSONObject j = new JSONObject(body);
                String tagName = j.optString("tag_name", "");
                if (tagName.isEmpty()) throw new org.json.JSONException("no tag_name");
                String notes = j.optString("body", "");
                if (j.isNull("body")) notes = "";
                notes = plainNotes(notes);
                if (notes.length() > NOTES_MAX) notes = notes.substring(0, NOTES_MAX).trim() + "…";
                String apkUrl = "", apkName = "";
                long apkSize = 0;
                JSONArray assets = j.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.optJSONObject(i);
                        if (a == null) continue;
                        String n = a.optString("name", "");
                        if (n.toLowerCase(java.util.Locale.ROOT).endsWith(".apk")) {
                            apkName = n;
                            apkUrl = a.optString("browser_download_url", "");
                            apkSize = a.optLong("size", 0);
                            break;
                        }
                    }
                }
                p.edit()
                        .putLong(K_LAST_CHECK, now).putLong(K_LAST_ATTEMPT, now).putString(K_ERROR, "")
                        .putString(K_SOURCE, tag == null ? "latest" : "tag:" + tag)
                        .putString(K_TAG, tagName).putString(K_NAME, j.isNull("name") ? "" : j.optString("name", ""))
                        .putString(K_NOTES, notes).putString(K_HTML, j.optString("html_url", ""))
                        .putString(K_APK_URL, apkUrl).putLong(K_APK_SIZE, apkSize).putString(K_APK_NAME, apkName)
                        .putInt(K_FORCE, 0)
                        .commit();
                log("check ok: tag=" + tagName + " apk=" + (apkName.isEmpty() ? "-" : apkName + " " + apkSize + "B")
                        + " installed=" + installedVersion(app) + " -> " + (available(app) ? "NEW" : "up to date"));
                return;
            }
            // 403 은 요청 한도(X-RateLimit-Remaining: 0)일 때만 '한도', 아니면 HTTP 번호 그대로
            String remaining = con.getHeaderField("X-RateLimit-Remaining");
            err = code == 429 || (code == 403 && (remaining == null || "0".equals(remaining))) ? "rate"
                    : code == 404 ? "notfound" : "http:" + code;
            log("check failed: HTTP " + code + " (" + url + ") rateRemaining=" + remaining
                    + " reset=" + con.getHeaderField("X-RateLimit-Reset"));
        } catch (UnknownHostException | ConnectException | SocketTimeoutException | SSLException e) {
            err = "network";
            log("check failed: " + e);
        } catch (org.json.JSONException e) {
            err = "parse";
            log("check failed: " + e);
        } catch (IOException | RuntimeException e) {
            err = "network";
            log("check failed: " + e);
        } finally {
            if (con != null) con.disconnect();
        }
        p.edit().putLong(K_LAST_ATTEMPT, now).putString(K_ERROR, err).commit();
    }

    /**
     * 릴리즈 설명(마크다운)을 설정 화면에 보일 글로: 인용 '>', 제목 '#', 굵게 '**', 링크 [글](주소) → 글, 빈 줄 여러 개 → 하나.
     * 완전한 변환이 아니라 흔한 표시만 걷어 낸다.
     */
    static String plainNotes(String md) {
        String t = md.replace("\r\n", "\n");
        StringBuilder b = new StringBuilder();
        for (String line : t.split("\n", -1)) {
            String l = line;
            while (l.startsWith(">")) l = l.substring(1).trim();
            l = l.replaceFirst("^#{1,6}\\s*", "");
            l = l.replaceAll("\\*\\*(.+?)\\*\\*", "$1");
            l = l.replaceAll("!?\\[([^\\]]*)\\]\\([^)]*\\)", "$1");
            l = l.replaceAll("`([^`]*)`", "$1");
            b.append(l).append('\n');
        }
        return b.toString().replaceAll("\n{3,}", "\n\n").trim();
    }

    static String readAll(InputStream in, int max) throws IOException {
        try (InputStream is = in) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) {
                bo.write(buf, 0, n);
                if (bo.size() > max) throw new IOException("response too large");
            }
            return new String(bo.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    // ------------------------------------------------------------------ 내려받기·설치

    static void setResult(Context c, String code, String arg, String detail) {
        sp(c).edit().putString(K_RESULT, code).putString(K_RESULT_ARG, arg == null ? "" : arg)
                .putString(K_RESULT_DETAIL, detail == null ? "" : detail)
                .putLong(K_RESULT_TIME, System.currentTimeMillis()).commit();
        log("install result: " + code + (arg != null && !arg.isEmpty() ? " " + arg : "")
                + (detail != null && !detail.isEmpty() ? " (" + detail + ")" : ""));
    }

    static boolean canInstall(Context c) {
        try {
            return c.getPackageManager().canRequestPackageInstalls();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * 내려받아 설치. '이 출처에서 설치 허용' 확인은 부르는 쪽(설정 화면)이 먼저 한다. 여기서도 꺼져 있으면 결과만 남기고 멈춘다.
     */
    static void downloadAndInstall(Context c, String why) {
        final Context app = c.getApplicationContext();
        if (!available(app)) {
            log("install (" + why + "): no new version");
            return;
        }
        if (sp(app).getString(K_APK_URL, "").isEmpty()) {
            setResult(app, "no_apk", null, null);
            return;
        }
        if (!canInstall(app)) {
            setResult(app, "no_permission", null, "canRequestPackageInstalls=false");
            return;
        }
        synchronized (Updater.class) {
            if (busy != null && !staleInstalling()) {
                log("install (" + why + ") skipped: busy " + busy);
                return;
            }
            busy = BUSY_DOWNLOAD;
            progress = 0;
        }
        // 지난 결과는 지운다(이번 시도의 결과로 바뀔 때까지 '내려받는 중' 상태만 보이게)
        sp(app).edit().remove(K_RESULT).remove(K_RESULT_ARG).remove(K_RESULT_DETAIL).putString(K_USER_ACTION, "-").commit();
        notifyUi();
        log("install start (" + why + ")");
        new Thread(() -> {
            boolean committed = false;
            try {
                committed = doDownloadAndInstall(app);
            } catch (RuntimeException e) {
                setResult(app, "failed", "error", e.toString());
            } finally {
                progress = -1;
                if (!committed) busy = null;   // 커밋했으면 busy 는 installing 이고 결과 수신기가 푼다(이미 풀었을 수도 있다)
                notifyUi();
            }
        }, "update-install").start();
    }

    static File updateDir(Context c) { return new File(c.getCacheDir(), "update"); }

    static void deleteDownloads(Context c) {
        File[] fs = updateDir(c).listFiles();
        if (fs == null) return;
        int n = 0;
        for (File f : fs) if (f.delete()) n++;
        if (n > 0) log("deleted " + n + " downloaded file(s)");
    }

    /** true = 세션을 커밋함(결과는 수신기로). false = 그 전에 멈춤(결과 저장함). */
    static boolean doDownloadAndInstall(Context app) {
        SharedPreferences p = sp(app);
        String url = p.getString(K_APK_URL, "");
        long expected = p.getLong(K_APK_SIZE, 0);
        int force = p.getInt(K_FORCE, 0);
        String tag = p.getString(K_TAG, "");
        File dir = updateDir(app);
        deleteDownloads(app);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            setResult(app, "failed", "storage", "mkdir " + dir);
            return false;
        }
        File f = new File(dir, "update.apk");

        // 1) 내려받기
        long got = 0;
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(TIMEOUT_MS);
            con.setReadTimeout(DOWNLOAD_READ_TIMEOUT_MS);
            con.setUseCaches(false);
            con.setInstanceFollowRedirects(true);
            con.setRequestProperty("Accept", "application/octet-stream");
            con.setRequestProperty("User-Agent", "HomeExtension");
            int code = con.getResponseCode();
            if (code != 200) {
                setResult(app, "download", null, "HTTP " + code);
                return false;
            }
            long len = con.getContentLengthLong();
            long total = expected > 0 ? expected : len;
            if (total > APK_MAX || len > APK_MAX) {
                setResult(app, "bad_file", null, "too large " + total);
                return false;
            }
            long lastNotify = 0;
            try (InputStream in = con.getInputStream(); OutputStream out = new FileOutputStream(f)) {
                byte[] buf = new byte[32768];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    got += n;
                    if (got > APK_MAX) throw new IOException("too large");
                    long now = SystemClock.uptimeMillis();
                    if (total > 0 && now - lastNotify > 150) {
                        lastNotify = now;
                        progress = (int) Math.min(100, got * 100 / total);
                        notifyUi();
                    }
                }
            }
            progress = 100;
            notifyUi();
            p.edit().putLong(K_DL_BYTES, got).commit();
            log("downloaded " + got + "B (asset " + expected + "B, content-length " + len + ")");
            if ((expected > 0 && got != expected) || (len > 0 && got != len)) {
                setResult(app, "bad_file", null, "size " + got + " != " + (expected > 0 ? expected : len));
                f.delete();
                return false;
            }
        } catch (IOException | RuntimeException e) {
            setResult(app, "download", null, e.toString());
            f.delete();
            return false;
        } finally {
            if (con != null) con.disconnect();
        }

        // 2) 받은 파일 검사: 패키지 이름, versionCode, 서명
        PackageManager pm = app.getPackageManager();
        PackageInfo arc = pm.getPackageArchiveInfo(f.getPath(), PackageManager.GET_SIGNING_CERTIFICATES);
        if (arc == null) {
            setResult(app, "bad_file", null, "getPackageArchiveInfo null");
            f.delete();
            return false;
        }
        if (!app.getPackageName().equals(arc.packageName)) {
            setResult(app, "wrong_package", null, arc.packageName);
            f.delete();
            return false;
        }
        long cur = installedCode(app);
        long code = arc.getLongVersionCode();
        boolean versionOk = force >= 2 || code > cur || (force == 1 && code == cur);
        log("archive " + arc.packageName + " " + arc.versionName + " (" + code + "), installed " + cur + ", force=" + force
                + " -> " + (versionOk ? "ok" : "refuse"));
        if (!versionOk) {
            setResult(app, code < cur ? "older" : "same", arc.versionName, "versionCode " + code + " vs installed " + cur);
            f.delete();
            return false;
        }
        String sig = signatureCheck(app, arc);
        if (sig != null) {
            setResult(app, "signature", null, sig);
            f.delete();
            return false;
        }

        // 3) PackageInstaller 세션
        PackageInstaller inst = pm.getPackageInstaller();
        PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        sp.setAppPackageName(app.getPackageName());
        sp.setSize(f.length());
        if (Build.VERSION.SDK_INT >= 31) {
            // 이 앱이 '설치한 앱'(installer of record)이고 조건이 맞으면 확인 없이 업데이트된다(UPDATE_PACKAGES_WITHOUT_USER_ACTION).
            // 조건이 안 맞으면 시스템이 그냥 확인 화면(STATUS_PENDING_USER_ACTION)을 낸다.
            sp.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        }
        int sid = -1;
        try {
            sid = inst.createSession(sp);
            try (PackageInstaller.Session s = inst.openSession(sid)) {
                try (OutputStream out = s.openWrite("base.apk", 0, f.length()); InputStream in = new FileInputStream(f)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    s.fsync(out);
                }
                Intent ri = new Intent(app, InstallResultReceiver.class).setAction(ACTION_RESULT)
                        .putExtra("session", sid).putExtra("version", arc.versionName);
                PendingIntent pi = PendingIntent.getBroadcast(app, sid, ri,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
                p.edit().putLong(K_INSTALLING_CODE, code).putString(K_INSTALLING_NAME, arc.versionName)
                        .putLong(K_INSTALLING_AT, System.currentTimeMillis()).commit();
                busy = BUSY_INSTALL;
                installingSince = SystemClock.uptimeMillis();
                notifyUi();
                s.commit(pi.getIntentSender());
                log("session " + sid + " committed (" + tag + ", " + f.length() + "B)");
            }
            return true;
        } catch (IOException | RuntimeException e) {
            if (sid >= 0) {
                try { inst.abandonSession(sid); } catch (RuntimeException ignored) { }
            }
            setResult(app, "failed", "session", e.toString());
            return false;
        } finally {
            f.delete();   // 세션에 복사했으니 받은 파일은 필요 없다
        }
    }

    /** 받은 APK 의 서명이 설치본과 같으면 null, 다르면 이유. 읽을 수 없으면 null(시스템이 다시 검사한다). */
    static String signatureCheck(Context app, PackageInfo arc) {
        PackageInfo me = self(app, PackageManager.GET_SIGNING_CERTIFICATES);
        SigningInfo a = arc.signingInfo, b = me != null ? me.signingInfo : null;
        if (a == null || b == null) return null;
        Signature[] x = a.getApkContentsSigners(), y = b.getApkContentsSigners();
        if (x == null || y == null) return null;
        Set<Signature> sx = new HashSet<>(Arrays.asList(x)), sy = new HashSet<>(Arrays.asList(y));
        if (sx.equals(sy)) return null;
        // 키 교체(rotation) 이력이 있으면 받은 쪽이 설치본의 이전 키를 갖고 있는지까지는 시스템에 맡긴다
        if (a.hasPastSigningCertificates()) {
            for (Signature s : a.getSigningCertificateHistory()) if (sy.contains(s)) return null;
        }
        return "signer differs";
    }

    // ------------------------------------------------------------------ 결과 수신 (InstallResultReceiver 가 부름)

    static void onInstallStatus(Context c, int status, String msg, String version, Intent confirm) {
        Context app = c.getApplicationContext();
        log("status " + status + " " + statusName(status) + (msg != null ? " msg=" + msg : ""));
        switch (status) {
            case PackageInstaller.STATUS_PENDING_USER_ACTION: {
                sp(app).edit().putString(K_USER_ACTION, "yes").commit();
                if (confirm == null) {
                    busy = null;
                    setResult(app, "failed", "no confirm intent", msg);
                    break;
                }
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    android.os.Bundle opts = null;
                    int d = uiDisplay;
                    if (d >= 0) {
                        android.app.ActivityOptions o = android.app.ActivityOptions.makeBasic();
                        o.setLaunchDisplayId(d);
                        opts = o.toBundle();
                    }
                    app.startActivity(confirm, opts);
                    log("confirm screen started on d" + d);
                } catch (RuntimeException e) {
                    busy = null;
                    setResult(app, "failed", "confirm", e.toString());
                }
                break;
            }
            case PackageInstaller.STATUS_SUCCESS:
                busy = null;
                if ("-".equals(sp(app).getString(K_USER_ACTION, "-"))) sp(app).edit().putString(K_USER_ACTION, "no").commit();
                sp(app).edit().remove(K_INSTALLING_CODE).remove(K_INSTALLING_NAME).remove(K_INSTALLING_AT).putInt(K_FORCE, 0).commit();
                setResult(app, "success", version, msg);
                break;
            default: {
                busy = null;
                sp(app).edit().remove(K_INSTALLING_CODE).remove(K_INSTALLING_NAME).remove(K_INSTALLING_AT).commit();
                String code;
                String up = msg == null ? "" : msg.toUpperCase(java.util.Locale.ROOT);
                if (status == PackageInstaller.STATUS_FAILURE_ABORTED) code = "aborted";
                else if (up.contains("DOWNGRADE")) code = "older";
                else if (up.contains("UPDATE_INCOMPATIBLE") || up.contains("SIGNATURE")) code = "signature";
                else if (status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE) code = "incompatible";
                else if (status == PackageInstaller.STATUS_FAILURE_STORAGE) code = "storage";
                else if (status == PackageInstaller.STATUS_FAILURE_BLOCKED) code = "blocked";
                else if (status == PackageInstaller.STATUS_FAILURE_INVALID) code = "bad_file";
                else code = "failed";
                setResult(app, code, "older".equals(code) ? version : statusName(status), msg);
            }
        }
        notifyUi();
    }

    static String statusName(int s) {
        switch (s) {
            case PackageInstaller.STATUS_PENDING_USER_ACTION: return "PENDING_USER_ACTION";
            case PackageInstaller.STATUS_SUCCESS: return "SUCCESS";
            case PackageInstaller.STATUS_FAILURE: return "FAILURE";
            case PackageInstaller.STATUS_FAILURE_BLOCKED: return "FAILURE_BLOCKED";
            case PackageInstaller.STATUS_FAILURE_ABORTED: return "FAILURE_ABORTED";
            case PackageInstaller.STATUS_FAILURE_INVALID: return "FAILURE_INVALID";
            case PackageInstaller.STATUS_FAILURE_CONFLICT: return "FAILURE_CONFLICT";
            case PackageInstaller.STATUS_FAILURE_STORAGE: return "FAILURE_STORAGE";
            case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE: return "FAILURE_INCOMPATIBLE";
            default: return "STATUS_" + s;
        }
    }

    /**
     * 프로세스 시작 때(서비스 연결, 설정 화면): 남은 내려받은 파일을 지우고, 지난 커밋이 실제로 설치됐는지 맞춘다.
     * 자기 자신을 업데이트하면 프로세스가 끝나서 성공 방송을 못 받을 수 있다 → lastUpdateTime 이 커밋 뒤면 성공으로 본다.
     */
    static void onAppStart(Context c) {
        Context app = c.getApplicationContext();
        if (busy == null) deleteDownloads(app);
        SharedPreferences p = sp(app);
        long at = p.getLong(K_INSTALLING_AT, 0);
        if (at <= 0 || busy != null) return;
        PackageInfo me = self(app, 0);
        if (me != null && me.lastUpdateTime >= at) {
            if ("-".equals(p.getString(K_USER_ACTION, "-"))) p.edit().putString(K_USER_ACTION, "no").commit();
            p.edit().remove(K_INSTALLING_CODE).remove(K_INSTALLING_NAME).remove(K_INSTALLING_AT).putInt(K_FORCE, 0).commit();
            setResult(app, "success", me.versionName, "lastUpdateTime after commit");
        } else if (System.currentTimeMillis() - at > 10 * 60 * 1000L) {
            // 10분 넘게 결과가 없으면 커밋 기록만 지운다(확인 화면을 닫고 잊은 경우 등)
            p.edit().remove(K_INSTALLING_CODE).remove(K_INSTALLING_NAME).remove(K_INSTALLING_AT).commit();
            log("stale install record dropped");
        }
    }

    // ------------------------------------------------------------------ 문구

    static String when(Context c, long t) {
        return DateUtils.formatDateTime(c, t, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME
                | DateUtils.FORMAT_ABBREV_MONTH);
    }

    /** 설정 화면의 상태 한 줄. */
    static String statusText(Context c) {
        String b = busy;
        if (BUSY_CHECK.equals(b)) return c.getString(R.string.update_status_checking);
        if (BUSY_DOWNLOAD.equals(b)) return c.getString(R.string.update_status_downloading, Math.max(0, progress));
        if (BUSY_INSTALL.equals(b)) return c.getString(R.string.update_status_installing);
        SharedPreferences p = sp(c);
        String err = p.getString(K_ERROR, "");
        String line;
        if (!err.isEmpty()) line = errorText(c, err);
        else if (p.getString(K_TAG, "").isEmpty()) line = c.getString(R.string.update_status_never);
        else if (available(c)) line = c.getString(R.string.update_status_available, stripV(p.getString(K_TAG, "")));
        else line = c.getString(R.string.update_status_latest);
        long last = p.getLong(K_LAST_CHECK, 0);
        if (last > 0) line += "\n" + c.getString(R.string.update_last_checked, when(c, last));
        return line;
    }

    static String errorText(Context c, String err) {
        switch (err) {
            case "network": return c.getString(R.string.update_err_network);
            case "rate": return c.getString(R.string.update_err_rate);
            case "notfound": return c.getString(R.string.update_err_notfound);
            case "parse": return c.getString(R.string.update_err_parse);
            default:
                if (err.startsWith("http:")) {
                    try {
                        return c.getString(R.string.update_err_http, Integer.parseInt(err.substring(5)));
                    } catch (NumberFormatException ignored) { }
                }
                return c.getString(R.string.update_err_parse);
        }
    }

    /** 마지막 설치 시도의 결과 문구. 없으면 null. */
    static String resultText(Context c) {
        SharedPreferences p = sp(c);
        String r = p.getString(K_RESULT, "");
        String arg = p.getString(K_RESULT_ARG, "");
        switch (r) {
            case "": return null;
            case "success": return c.getString(R.string.update_res_success, arg);
            case "aborted": return c.getString(R.string.update_res_aborted);
            case "older": return c.getString(R.string.update_res_older);
            case "same": return c.getString(R.string.update_res_same);
            case "signature": return c.getString(R.string.update_res_signature);
            case "incompatible": return c.getString(R.string.update_res_incompatible);
            case "wrong_package": return c.getString(R.string.update_res_wrong_package);
            case "bad_file": return c.getString(R.string.update_res_bad_file);
            case "download": return c.getString(R.string.update_res_download);
            case "storage": return c.getString(R.string.update_res_storage);
            case "blocked": return c.getString(R.string.update_res_blocked);
            case "no_permission": return c.getString(R.string.update_res_no_permission);
            case "no_apk": return c.getString(R.string.update_no_apk);
            default: return c.getString(R.string.update_res_failed, arg.isEmpty() ? r : arg);
        }
    }

    /** dump 용 한 줄. */
    static String summary(Context c) {
        SharedPreferences p = sp(c);
        long last = p.getLong(K_LAST_CHECK, 0), att = p.getLong(K_LAST_ATTEMPT, 0);
        return "update auto=" + (autoEnabled(c) ? "on" : "off")
                + " installed=" + installedVersion(c) + "(" + installedCode(c) + ")"
                + " source=" + p.getString(K_SOURCE, "-")
                + " tag=" + p.getString(K_TAG, "-") + " apk=" + p.getString(K_APK_NAME, "-") + "/" + p.getLong(K_APK_SIZE, 0) + "B"
                + " available=" + available(c) + " force=" + p.getInt(K_FORCE, 0)
                + " error=" + (p.getString(K_ERROR, "").isEmpty() ? "-" : p.getString(K_ERROR, ""))
                + " lastCheck=" + (last > 0 ? ((System.currentTimeMillis() - last) / 1000) + "s ago" : "never")
                + " lastAttempt=" + (att > 0 ? ((System.currentTimeMillis() - att) / 1000) + "s ago" : "never")
                + " busy=" + (busy == null ? "-" : busy + (progress >= 0 ? " " + progress + "%" : ""))
                + " canInstall=" + canInstall(c)
                + " result=" + (p.getString(K_RESULT, "").isEmpty() ? "-" : p.getString(K_RESULT, "") + "/" + p.getString(K_RESULT_ARG, ""))
                + " userAction=" + p.getString(K_USER_ACTION, "-")
                + " dlBytes=" + p.getLong(K_DL_BYTES, 0);
    }

    static void dumpStatus(Context c, java.io.PrintWriter pw) {
        SharedPreferences p = sp(c);
        pw.println(summary(c));
        pw.println("  name=" + p.getString(K_NAME, "") + " html=" + p.getString(K_HTML, ""));
        pw.println("  apkUrl=" + p.getString(K_APK_URL, ""));
        pw.println("  result detail=" + p.getString(K_RESULT_DETAIL, "") + " text=" + resultText(c));
        pw.println("  status text=" + statusText(c).replace('\n', '|'));
        String notes = p.getString(K_NOTES, "");
        pw.println("  notes(" + notes.length() + ")=" + notes.replace('\n', '|'));
        File[] fs = updateDir(c).listFiles();
        StringBuilder fl = new StringBuilder();
        if (fs != null) for (File f : fs) fl.append(' ').append(f.getName()).append('/').append(f.length()).append('B');
        pw.println("  cacheFiles=" + (fl.length() == 0 ? " none" : fl.toString()) + " awaitingPermission=" + awaitingPermission
                + " uiDisplay=" + uiDisplay);
        synchronized (ring) {
            for (String l : ring) pw.println("  " + l);
        }
    }

    static void clear(Context c) {
        SharedPreferences.Editor e = sp(c).edit();
        for (String k : ALL_KEYS) e.remove(k);
        e.commit();
        deleteDownloads(c);
        log("state cleared");
    }
}
