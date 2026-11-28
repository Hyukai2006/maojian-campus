package com.fengkao.timetable.data.permission

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * 权限状态的统一查询与跳转。
 *
 * 这个 App 涉及两类容易被静默拒绝的权限，任何一处「用不了」都应该引导用户去开，
 * 而不是默默失败：
 * 1. 通知权限（Android 13+ 的 POST_NOTIFICATIONS）：课程笔记提醒、学习通新通知
 * 2. 精确闹钟（Android 12+ 的 SCHEDULE_EXACT_ALARM）：零点刷新、笔记准时提醒
 *
 * 说明：精确闹钟不是运行时权限，只能跳系统设置页，不能用 requestPermission。
 */
object AppPermissions {

    // ---------------------------------------------------------------- 通知

    /** 是否已获得通知权限（Android 13+ 才有运行时权限，低版本视为已授权） */
    fun hasNotification(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        // 用户可能在系统里单独关掉了本应用的通知开关
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Android 13+ 才能在 App 内弹通知权限请求 */
    fun canRequestNotification(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    // ---------------------------------------------------------------- 精确闹钟

    /** 是否允许精确闹钟；Android 12 以下恒为 true */
    fun hasExactAlarm(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return am.canScheduleExactAlarms()
    }

    /** Android 12+ 且未授权时才需要引导 */
    fun shouldPromptExactAlarm(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasExactAlarm(context)

    // ---------------------------------------------------------------- 跳转

    /** 打开本应用的通知设置页 */
    fun openNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", context.packageName, null))
        }
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** 打开「闹钟和提醒」的精确闹钟授权页（Android 12+） */
    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            .setData(Uri.fromParts("package", context.packageName, null))
        val ok = runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (!ok) {
            // 个别 ROM 没有这个页面，退回应用详情页
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    /** 打开本应用详情页（兜底） */
    fun openAppSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    // ---------------------------------------------------------------- 桌面组件

    /**
     * 打开「允许创建桌面快捷方式 / 桌面组件」相关设置页。
     *
     * 说明：`requestPinAppWidget` 本身不需要危险权限，但小米/HyperOS、部分
     * ColorOS/OriginOS 会额外校验「桌面快捷方式」这类厂商私有开关，
     * 没开时调用会**静默返回 false**，用户只看到"点了没反应"。
     * 这不是标准权限，没有运行时申请接口，只能把用户带到设置页。
     *
     * 依次尝试多个候选入口，返回是否成功打开了某一页。
     */
    fun openWidgetPermissionSettings(context: Context): Boolean {
        val pkg = context.packageName
        val candidates = buildList {
            // 1. MIUI / HyperOS 的应用权限编辑页（能直接看到「桌面快捷方式」）
            add(
                Intent("miui.intent.action.APP_PERM_EDITOR")
                    .putExtra("extra_pkgname", pkg)
            )
            // 2. 小米新版权限中心
            add(
                Intent("miui.intent.action.OP_AUTO_START")
                    .putExtra("extra_package", pkg)
            )
            // 3. EMUI / HarmonyOS 权限页
            add(
                Intent("com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity")
            )
            // 4. OPPO / ColorOS 权限页
            add(Intent("com.coloros.safecenter.permission.startup.StartupAppListActivity"))
            // 5. vivo / OriginOS
            add(Intent("com.vivo.permissionmanager.activity.BgStartUpManagerActivity"))
            // 6. 标准：本应用权限管理页
            add(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", pkg, null))
            )
            // 7. 最后兜底：系统设置首页
            add(Intent(Settings.ACTION_SETTINGS))
        }
        for (intent in candidates) {
            val ok = runCatching {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
            if (ok) return true
        }
        return false
    }

    /** 是否是小米系（提示文案更精准） */
    fun isXiaomiLike(): Boolean {
        val brand = (Build.BRAND ?: "").lowercase()
        val manufacturer = (Build.MANUFACTURER ?: "").lowercase()
        return brand.contains("xiaomi") || brand.contains("redmi") ||
            brand.contains("poco") || manufacturer.contains("xiaomi")
    }
}
