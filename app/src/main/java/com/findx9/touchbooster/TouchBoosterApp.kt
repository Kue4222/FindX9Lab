package com.findx9.touchbooster

import android.app.Application
import com.topjohnwu.superuser.Shell

class TouchBoosterApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // รีเซ็ตสิทธิ์ปลดล็อก Pro Tweaks ทุกครั้งที่เปิดแอปใหม่หลังปิดสนิท/รีบูต
        TouchBoosterPrefs.clearProTweaksUnlock(this)
    }

    companion object {
        init {
            Shell.enableVerboseLogging = BuildConfig.DEBUG
            Shell.setDefaultBuilder(
                Shell.Builder.create()
                    .setFlags(Shell.FLAG_MOUNT_MASTER)
                    .setTimeout(10)
            )
        }
    }
}
