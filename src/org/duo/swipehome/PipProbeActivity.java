package org.duo.swipehome;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Rational;
import android.view.Gravity;
import android.widget.TextView;

/**
 * 아래 화면 PIP 시험용 (adb 로만 띄움). 실제 영상 앱의 두 PIP 진입 경로를 흉내 낸다:
 *   - PictureInPictureParams.setAutoEnterEnabled(true)  (홈 등으로 나갈 때 시스템이 자동 진입)
 *   - onUserLeaveHint() 에서 enterPictureInPictureMode()
 * extra:  --ez pip true     띄우자마자 PIP 로
 *         --ez finish true  (이미 떠 있으면) 닫기
 */
public class PipProbeActivity extends Activity {
    PictureInPictureParams params;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView t = new TextView(this);
        t.setText("PIP");
        t.setTextSize(64);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setBackgroundColor(0xFF2E7D32);
        setContentView(t);
        params = new PictureInPictureParams.Builder()
                .setAspectRatio(new Rational(16, 9))
                .setAutoEnterEnabled(true)
                .build();
        setPictureInPictureParams(params);
        handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        handle(i);
    }

    void handle(Intent i) {
        if (i == null) return;
        if (i.getBooleanExtra("finish", false)) {
            finish();
            return;
        }
        if (i.getBooleanExtra("pip", false)) {
            getWindow().getDecorView().post(() -> {
                try { enterPictureInPictureMode(params); } catch (RuntimeException ignored) { }
            });
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        try { enterPictureInPictureMode(params); } catch (RuntimeException ignored) { }
    }
}
