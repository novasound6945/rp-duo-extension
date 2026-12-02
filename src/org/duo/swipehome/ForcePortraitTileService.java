package org.duo.swipehome;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

/**
 * 빠른 설정 타일 "회전 모드" (1.23, 1.22 까지는 "강제 세로").
 * 누를 때마다 자동 → 강제 가로 → 강제 세로 → 자동. 부제에 지금 모드, 강제 모드면 ACTIVE.
 * 클래스 이름은 그대로 둔다(사용자가 이미 추가해 둔 타일이 남아 있게).
 * 상태는 SharedPreferences(rotation_mode)에 저장되어 서비스 재시작·재부팅 뒤에도 유지된다.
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
        String msg = s.cycleRotationMode("tile");
        if (msg != null) {
            Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_LONG).show();
        }
        refresh();
    }

    void refresh() {
        Tile t = getQsTile();
        if (t == null) return;
        String mode = SwipeHomeService.rotationMode(this);
        t.setState(SwipeHomeService.MODE_AUTO.equals(mode) ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE);
        t.setLabel(getString(R.string.tile_rotation));
        t.setSubtitle(SwipeHomeService.rotationModeLabel(this, mode));
        t.updateTile();
    }
}
