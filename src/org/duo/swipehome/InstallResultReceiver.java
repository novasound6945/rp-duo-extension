package org.duo.swipehome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

/**
 * 앱 내 업데이트의 PackageInstaller 세션 결과 (exported=false: 시스템이 우리 PendingIntent 로만 보낸다).
 * 처리는 Updater.onInstallStatus 가 한다(확인 화면 띄우기, 결과 저장).
 */
public class InstallResultReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (i == null || !Updater.ACTION_RESULT.equals(i.getAction())) return;
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        String msg = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        Intent confirm = status == PackageInstaller.STATUS_PENDING_USER_ACTION
                ? i.getParcelableExtra(Intent.EXTRA_INTENT) : null;
        Updater.onInstallStatus(c, status, msg, i.getStringExtra("version"), confirm);
    }
}
