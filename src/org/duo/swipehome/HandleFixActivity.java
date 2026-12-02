package org.duo.swipehome;

import android.app.Activity;
import android.os.Bundle;

/**
 * 보조 핸들 정리(HandleFix, 1.24)용 전용 화면. 반투명·최근 앱 목록 제외·기록 안 남김·외부에서 못 띄움(exported=false).
 * 서비스가 위 화면에 이 화면을 띄운 뒤 '쓸어 홈' 제스처를 주입하면, 런처가 앱에서 홈으로 가는 제스처로 받아
 * setEndTarget HOME 을 기록하고 '빠른 전환 회전'이 남은 상태를 푼다(위 화면이 홈인 채로 쓸면 런처가 제스처를 기록하지 않는다).
 * 아무것도 그리지 않고, 서비스가 끝나면 finishNow() 로 닫는다.
 */
public class HandleFixActivity extends Activity {
    /** 지금 떠 있는 인스턴스(메인 스레드). */
    static HandleFixActivity instance;
    boolean resumed;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        instance = this;
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
    }

    @Override
    protected void onPause() {
        resumed = false;
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (instance == this) instance = null;
        super.onDestroy();
    }

    void finishNow() {
        if (isFinishing()) return;
        finish();
        overridePendingTransition(0, 0);
    }
}
