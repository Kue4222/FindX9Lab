package com.findx9.touchbooster

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * รับสัญญาณหลังรีบูตเครื่องเพื่อกู้คืนโปรไฟล์ HBP5 ล่าสุด และ/หรือ Pro Tweaks ที่ผู้ใช้เปิดไว้
 * หน่วงเวลา 10 วินาทีเพื่อให้ไดรเวอร์ HBP5 และระบบ ColorOS พร้อมทำงานก่อน
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) {
            return
        }

        val bootHbp = TouchBoosterPrefs.isBootAutoStartEnabled(context)
        val bootPro = TouchBoosterPrefs.isBootAutoStartProTweaksEnabled(context)
        if (!bootHbp && !bootPro) return

        val lastCommandId = if (bootHbp) TouchBoosterPrefs.getLastActiveCommandId(context) else null
        val hbpCommand = lastCommandId?.let { RootCommands.findById(it) }
            ?.takeIf { !it.isReset && it.hzLabel != null }

        val enabledProIds = if (bootPro && TouchBoosterPrefs.isProTweaksUnlocked(context)) {
            TouchBoosterPrefs.getEnabledProTweakIds(context)
        } else {
            emptySet()
        }
        if (hbpCommand == null && enabledProIds.isEmpty()) return

        var serviceHandledHbp = false
        if (hbpCommand != null && TouchBoosterPrefs.isKeepAliveEnabled(context)) {
            serviceHandledHbp = runCatching {
                TouchBoosterService.start(
                    context = context,
                    command = hbpCommand,
                    skipInitialApply = false,
                    initialDelayMs = BOOT_DELAY_MS
                )
            }.isSuccess
        }

        val needsBackgroundHbp = hbpCommand != null && !serviceHandledHbp
        if (!needsBackgroundHbp && enabledProIds.isEmpty()) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                delay(BOOT_DELAY_MS)
                if (!HbpShell.isRootAvailable()) return@launch

                if (enabledProIds.isNotEmpty()) {
                    ProTweaksEngine.applyCategories(enabledProIds)
                }

                if (needsBackgroundHbp && HbpShell.isHbpSupported()) {
                    val tuning = TouchBoosterPrefs.loadTuning(appContext)
                    HbpShell.execCommand(hbpCommand.resolveCommand(tuning))
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val BOOT_DELAY_MS = 10_000L
    }
}
