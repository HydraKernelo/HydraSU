package com.rifsxd.ksunext.magica;

import static com.rifsxd.ksunext.magica.AppZygotePreload.TAG;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.rifsxd.ksunext.ui.util.KsuCliKt;
import com.rifsxd.ksunext.ui.util.SELinuxCheckerKt;

public class BootCompletedReceiver extends BroadcastReceiver {

    public static final String ACTION_LAUNCH = "io.hydra.kernel.magica.LAUNCH";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }
        String action = intent.getAction();
        if (!Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !ACTION_LAUNCH.equals(action)) {
            return;
        }
        if (KsuCliKt.rootAvailable()) {
            return;
        }
        if (!"Permissive".equals(SELinuxCheckerKt.getSELinuxStatusRaw())) {
            Log.i(TAG, "Skip auto Magica: SELinux is not Permissive");
            return;
        }
        try {
            context.startService(new Intent(context, MagicaService.class));
            Log.i(TAG, "MagicaService started from boot action: " + action);
        } catch (Throwable e) {
            Log.e(TAG, "Failed to start MagicaService from boot action: " + action, e);
        }
    }
}
