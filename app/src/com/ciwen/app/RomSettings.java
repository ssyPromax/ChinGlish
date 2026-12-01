package com.ciwen.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

/** 国产 ROM 的自启动/后台限制无法查询，只能尽量跳到对应设置页，找不到就退回应用详情。 */
final class RomSettings {

    private RomSettings() {
    }

    private static final ComponentName[] AUTO_START_PAGES = new ComponentName[]{
            new ComponentName("com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            new ComponentName("com.huawei.systemmanager",
                    "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            new ComponentName("com.honor.systemmanager",
                    "com.honor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            new ComponentName("com.oplus.safecenter",
                    "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
            new ComponentName("com.coloros.safecenter",
                    "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            new ComponentName("com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            new ComponentName("com.meizu.safe",
                    "com.meizu.safe.permission.SmartBGActivity"),
    };

    static void openAutoStart(Context context) {
        for (ComponentName page : AUTO_START_PAGES) {
            Intent intent = new Intent().setComponent(page)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (context.getPackageManager().resolveActivity(intent, 0) != null) {
                try {
                    context.startActivity(intent);
                    return;
                } catch (Exception ignored) {
                    // try next
                }
            }
        }
        openAppDetails(context);
    }

    static void openAppDetails(Context context) {
        try {
            context.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + context.getPackageName()))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) {
        }
    }

    static void openNotificationSettings(Context context) {
        try {
            context.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            openAppDetails(context);
        }
    }
}
