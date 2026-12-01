package org.duo.swipehome;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

/**
 * 시스템 바를 숨긴 검은 전체 화면. 위 화면 내비 바가 '잠깐 보이기' 상태로 굳는
 * 펌웨어 버그를 재현하고 푸는 데 쓴다. adb 로만 띄운다.
 */
public class ImmersiveProbeActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        View v = new View(this);
        v.setBackgroundColor(Color.BLACK);
        setContentView(v);
        getWindow().setDecorFitsSystemWindows(false);
        WindowInsetsController c = getWindow().getDecorView().getWindowInsetsController();
        if (c != null) {
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            // 시험용: --ei delayhide <ms> → 처음엔 바를 보이다가 그 시간 뒤 같은 창에서 숨김(영상 앱이 전체 화면으로 바뀌는 흉내)
            int delay = getIntent().getIntExtra("delayhide", 0);
            if (delay > 0) v.postDelayed(() -> c.hide(WindowInsets.Type.systemBars()), delay);
            else c.hide(WindowInsets.Type.systemBars());
        }
        // 시험용: --es orient landscape|portrait  → 그 방향을 요구 (강제 세로 타일 시험)
        String o = getIntent().getStringExtra("orient");
        if ("landscape".equals(o)) setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        else if ("portrait".equals(o)) setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        if (getIntent().getBooleanExtra("finish", false)) finish();
    }

    @Override
    protected void onNewIntent(android.content.Intent i) {
        super.onNewIntent(i);
        if (i.getBooleanExtra("finish", false)) finish();
    }
}
