package org.duo.swipehome;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

/**
 * 빠른 설정 타일 "강제 세로" (레트로이드 '강제 가로'의 세로 판).
 * 켜면 위 화면을 세로로 고정하고(접근성 서비스의 1px 감시 창 screenOrientation), 아래 화면은 위 화면을 따라온다.
 * 상태는 SharedPreferences 에 저장되어 서비스 재시작·재부팅 뒤에도 유지된다.
 */
public class ForcePortraitTileService extends TileService {
    @Override
    public void onStartListening() {
        refresh();
    }

    @Override
    public void onClick() {
        SwipeHomeService s = SwipeHomeService.instance;
        if (s == null) {
            Toast.makeText(getApplicationContext(), getString(R.string.enable_service_first), Toast.LENGTH_LONG).show();
            refresh();
            return;
        }
        boolean on = SwipeHomeService.forcePortraitOrientation(this) == -100;
        String refused = s.setForcePortrait(on, "tile");
        if (refused != null) {
            Toast.makeText(getApplicationContext(), refused, Toast.LENGTH_LONG).show();
        }
        refresh();
    }

    void refresh() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean on = SwipeHomeService.forcePortraitOrientation(this) != -100;
        t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.updateTile();
    }
}
