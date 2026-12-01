package org.duo.swipehome;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Toast;

/**
 * 런처 아이콘 "띠 지우기". 화면 없이 바로 끝나는 트램펄린.
 * 서비스가 켜져 있으면 위 화면 굳은 띠 풀기를 한 번 실행한다.
 */
public class HealActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        SwipeHomeService s = SwipeHomeService.instance;
        if (s != null) {
            s.healFromIcon();
        } else {
            Toast.makeText(getApplicationContext(), getString(R.string.enable_service_first), Toast.LENGTH_LONG).show();
        }
        finish();
        overridePendingTransition(0, 0);
    }
}
