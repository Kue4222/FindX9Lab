package com.findx9.touchbooster

data class TweakParamSummary(
    val key: String,
    val value: String,
    val detailTh: String,
    val detailEn: String
) {
    fun detail(lang: AppLanguage): String = if (lang == AppLanguage.EN) detailEn else detailTh
}

data class ProTweakCategory(
    val id: String,
    val number: Int,
    val titleTh: String,
    val titleEn: String,
    val subtitleTh: String,
    val subtitleEn: String,
    val params: List<TweakParamSummary>
) {
    fun title(lang: AppLanguage): String = if (lang == AppLanguage.EN) titleEn else titleTh
    fun subtitle(lang: AppLanguage): String = if (lang == AppLanguage.EN) subtitleEn else subtitleTh
}

data class ProTweakRunResult(
    val isRootGranted: Boolean,
    val isSuccess: Boolean,
    val exitCode: Int,
    val message: String,
    val logs: List<String> = emptyList()
)

/**
 * เอนจินรัน Pro Tweaks ทั้ง 7 หมวดสำหรับ OPPO Find X9 (Dimensity / ColorOS / Synaptics S3910)
 * - ไม่ใช้ `exit` ในสคริปต์ libsu Persistent Shell (จบด้วย `true`)
 * - หมวด 2 Touch IRQ Affinity: ลอง smp_affinity_list (0-3) -> Fallback smp_affinity (f / 40) + อ่านค่ากลับจริง
 *   หากผูกสำเร็จ 0/N จะคืน isSuccess=false และแจ้งเตือนสีส้ม/แดงว่า "ผูกไม่สำเร็จ" ทันที
 */
object ProTweaksEngine {

    const val ID_TOUCH_XML = "cat_1_touch_xml"
    const val ID_IRQ_AFFINITY = "cat_2_irq_affinity"
    const val ID_INPUT_LOGGING = "cat_3_input_logging"
    const val ID_SURFACE_FLINGER = "cat_4_surface_flinger"
    const val ID_FPSGO = "cat_5_fpsgo"
    const val ID_GPU_GED = "cat_6_gpu_ged"
    const val ID_VM_NETWORK = "cat_7_vm_network"

    val categories: List<ProTweakCategory> = listOf(
        ProTweakCategory(
            id = ID_TOUCH_XML,
            number = 1,
            titleTh = "Touch XML (HBP / Synaptics S3910)",
            titleEn = "Touch XML (HBP / Synaptics S3910)",
            subtitleTh = "แพตช์ฟิลเตอร์/Threshold/ขอบจอด้วย Kotlin + mount --bind + รีสตาร์ท touchdaemon",
            subtitleEn = "Native Kotlin XML patcher + mount --bind + restart touchdaemon",
            params = listOf(
                TweakParamSummary("motionSameDirCntThdCfg", "1", "เริ่มขยับพิกัดทิศทางเดิมไวขึ้น", "Faster same-direction motion onset"),
                TweakParamSummary("fastUnlockDisThdCfg", "200", "ปลดล็อกพิกัดนิ้วแบบเร็ว", "Fast touch unlock distance threshold"),
                TweakParamSummary("preventUTurnDis", "0", "ปิดระยะกันสะบัด U-Turn พลิกนิ้วไวขึ้น", "Disable U-turn damping for instant flicks"),
                TweakParamSummary("slowSlideAlphaRatio / frontFilterEn", "1 / 0", "ลากช้าตรงนิ้ว + ปิด Front Filter", "Raw slow slide + disable front filter"),
                TweakParamSummary("coordKalm / minMap / paramLog", "0 / 0 / 0", "ปิด Kalman, Map Filter และ Touch Log", "Disable Kalman, map filter & touch logs"),
                TweakParamSummary("touchDownThd / posPeakThd", "190 / 155", "ปรับเกณฑ์แรงแตะและจุดพีคตรวจจับนิ้ว", "Lower touchdown & positive peak thresholds"),
                TweakParamSummary("report_updelay_ms / fsr_stable_time_thd", "0 / 0", "ตัดดีเลย์ปล่อยนิ้วและขอบจอ 15–20 ms", "Remove 15–20 ms edge lift & settle delay"),
                TweakParamSummary("game_mode (default)", "1", "เปิดโหมดเกมชิปทัชเป็นค่าเริ่มต้น", "Enable touch IC game_mode by default")
            )
        ),
        ProTweakCategory(
            id = ID_IRQ_AFFINITY,
            number = 2,
            titleTh = "Touch IRQ Affinity",
            titleEn = "Touch IRQ Affinity",
            subtitleTh = "ผูก IRQ ชิปทัชลง CPU 0-3 (Fallback smp_affinity f / 40 + ตรวจค่ากลับจริง)",
            subtitleEn = "Bind touch IRQ to CPU 0-3 (smp_affinity f/40 fallback + readback verify)",
            params = listOf(
                TweakParamSummary("grep /proc/interrupts", "touch/s3910/hbp", "ค้นหาหมายเลข IRQ ของชิปทัชอัตโนมัติ", "Auto-discover touch controller IRQs"),
                TweakParamSummary("smp_affinity_list -> smp_affinity", "0-3 / f / 40", "ผูกคอร์เล็ก CPU 0-3 พร้อมเช็กค่ากลับจริง", "Bind to little cores with real readback check")
            )
        ),
        ProTweakCategory(
            id = ID_INPUT_LOGGING,
            number = 3,
            titleTh = "InputFlinger & Logging Overhead",
            titleEn = "InputFlinger & Logging Overhead",
            subtitleTh = "ปิด Input Resampling (ผ่าน resetprop) และปิด Log/Tracker เบื้องหลังของ ColorOS",
            subtitleEn = "Disable input resampling (via resetprop) & ColorOS background trackers",
            params = listOf(
                TweakParamSummary("ro.input.resampling / noresample", "0 / 1", "ปิดการเดาแทรกพิกัดทัชระดับระบบ", "Disable system-level input resampling"),
                TweakParamSummary("max_frame_buffer_acquired_buffers", "3", "จำกัดคิวเฟรม Buffer ของ SurfaceFlinger", "Cap SurfaceFlinger acquired frame buffers"),
                TweakParamSummary("input.resample & latency", "0", "ตั้งดีเลย์ Resample เป็น 0 ทั้งระบบ", "Zero out input resample latency"),
                TweakParamSummary("statistics / tracker / junkmonitor", "false", "ปิดสถิติ Input และตัวตรวจขยะ OPPO", "Disable input telemetry & junk monitor"),
                TweakParamSummary("textureview / logd / hans.skipframe", "0 / false", "ปิด Log โหลดระบบและข้ามเฟรม HANS", "Disable load logs & HANS frame skipping"),
                TweakParamSummary("vendor.boostfwk.vsync.delay", "0", "ตัดดีเลย์ VSync ของ MediaTek BoostFWK", "Remove MediaTek BoostFWK VSync delay")
            )
        ),
        ProTweakCategory(
            id = ID_SURFACE_FLINGER,
            number = 4,
            titleTh = "SurfaceFlinger & Frame Pacing (120Hz Raw)",
            titleEn = "SurfaceFlinger & Frame Pacing (120Hz Raw)",
            subtitleTh = "ปิด Dynamic Duration, Swappy, Dejitter, Backpressure และตั้งรอบเฟรม Raw 120Hz",
            subtitleEn = "Disable dynamic duration, Swappy, dejitter, backpressure + 120Hz raw pacing",
            params = listOf(
                TweakParamSummary("use_phase_offsets / dynamic_duration", "0 / 0", "ปิดการปรับระยะเวลาเฟรมอัตโนมัติ", "Disable dynamic frame duration"),
                TweakParamSummary("swappy.disable / dejitter / fbthint", "1 / 0 / 0", "ปิด Swappy, Dejitter และ FB Hint", "Disable Swappy, dejitter & FB hint"),
                TweakParamSummary("latch_unsignaled / disable_backpressure", "1 / 1", "ลด Input Lag ดึงเฟรมแสดงทันที", "Latch unsignaled frames to cut input lag"),
                TweakParamSummary("gl_backpressure / hwc_vds / caching", "0 / false", "ปิด GL Backpressure และแคชเลเยอร์", "Disable GL backpressure & layer caching"),
                TweakParamSummary("120Hz app/sf duration", "7000000 ns", "ตั้งเวลาเรนเดอร์ 120Hz ที่ 7.0 ms", "Set 120Hz app & SF duration to 7.0 ms"),
                TweakParamSummary("hwc.min.duration", "8333333 ns", "รอบเฟรมขั้นต่ำ HWC (~8.33 ms = 120Hz)", "Set HWC minimum frame period (120Hz)")
            )
        ),
        ProTweakCategory(
            id = ID_FPSGO,
            number = 5,
            titleTh = "FPSGO (mtk_fpsgo_v8) — โหมด Raw",
            titleEn = "FPSGO (mtk_fpsgo_v8) — Raw Mode",
            subtitleTh = "ปิด Trace, minitop, Rescue, RL, GCC, QR และตั้งขอบเขต Dequeue 2.0 ms",
            subtitleEn = "Disable trace, minitop, rescue, RL, GCC, QR + 2.0 ms dequeue bound",
            params = listOf(
                TweakParamSummary("xgf_record_trace / minitop", "0 / 0", "ปิดการบันทึก Trace และจัดอันดับงาน", "Disable XGF trace & minitop"),
                TweakParamSummary("xgf_dep_frames", "5", "จำนวนเฟรมวิเคราะห์ความสัมพันธ์เธรด", "Set thread dependency window to 5 frames"),
                TweakParamSummary("rescue / switch_filter / rl_l2q", "0 / 0 / 0", "ปิด Rescue, เกลี่ยเฟรม และ RL predict", "Disable rescue, filter & RL prediction"),
                TweakParamSummary("gcc_enable / qr_enable", "0 / 0", "ปิด Game Call Control และโหมด QR", "Disable GCC & QR scaling"),
                TweakParamSummary("no_buffer_rescue / deqtime_bound", "1 / 2000000", "ไม่กู้ Buffer + Dequeue 2.0 ms", "Disable buffer rescue + 2.0 ms bound")
            )
        ),
        ProTweakCategory(
            id = ID_GPU_GED,
            number = 6,
            titleTh = "GPU 12-Core (gpufreqv2 & GED)",
            titleEn = "GPU 12-Core (gpufreqv2 & GED)",
            subtitleTh = "ปลดล็อกเพดานคล็อก GPU, เปิด DVFS ตามโหลดจริง และปิด GED Boost/OPP Logs",
            subtitleEn = "Clear GPU ceiling, enable native DVFS & disable GED boost/OPP logs",
            params = listOf(
                TweakParamSummary("fix_target_opp_index / limit_table", "-1 / 0", "ปลดล็อกและเคลียร์ตารางจำกัดคล็อก GPU", "Unlock GPU OPP & clear limit table"),
                TweakParamSummary("ged_smart_boost / enable_gpu_boost", "0 / 0", "ปิด Boost เสริมอัตโนมัติของ GED", "Disable GED artificial smart boost"),
                TweakParamSummary("gpu_dvfs_enable / gpu_opp_logs", "1 / 0", "เปิด DVFS ตามโหลดจริง + ปิด OPP Log", "Enable real-load DVFS + disable OPP logs")
            )
        ),
        ProTweakCategory(
            id = ID_VM_NETWORK,
            number = 7,
            titleTh = "VM & Network Low Latency",
            titleEn = "VM & Network Low Latency",
            subtitleTh = "จูนหน่วยความจำ Kernel และ TCP Low Latency + Fast Open สำหรับเกมออนไลน์",
            subtitleEn = "Tune kernel VM cache & TCP low-latency / Fast Open for online games",
            params = listOf(
                TweakParamSummary("vm/stat_interval", "10", "ลดความถี่อัปเดตสถิติ Kernel (ทุก 10 วิ)", "Reduce kernel VM stats polling to 10s"),
                TweakParamSummary("vm/swappiness / vfs_cache_pressure", "40 / 50", "ลด Swap และเก็บแคชไฟล์ใน RAM นานขึ้น", "Reduce swap & retain VFS cache longer"),
                TweakParamSummary("tcp_low_latency / tcp_fastopen", "1 / 3", "เน้นดีเลย์ต่ำ + เปิด TCP Fast Open", "Prioritize low TCP latency + Fast Open"),
                TweakParamSummary("tcp_slow_start_after_idle", "0", "ไม่ลดความเร็วส่งหลังการเชื่อมต่อว่าง", "Prevent TCP slow-start after idle")
            )
        )
    )

    private val RESETPROP_HELPER = """
        RP=""
        for p in /data/adb/magisk/resetprop /data/adb/ksu/bin/resetprop /data/adb/ap/bin/resetprop ${'$'}(command -v resetprop 2>/dev/null); do
          if [ -x "${'$'}p" ]; then RP="${'$'}p"; break; fi
        done
        OK_CNT=0
        FAIL_CNT=0
        set_ro() {
          if [ -n "${'$'}RP" ]; then
            if "${'$'}RP" -n "${'$'}1" "${'$'}2" 2>/dev/null || "${'$'}RP" "${'$'}1" "${'$'}2" 2>/dev/null; then
              OK_CNT=${'$'}((OK_CNT+1)); echo "✓ [resetprop] ${'$'}1 = ${'$'}2"
            else
              FAIL_CNT=${'$'}((FAIL_CNT+1)); echo "✗ [resetprop] ${'$'}1 = ${'$'}2"
            fi
          else
            if setprop "${'$'}1" "${'$'}2" 2>/dev/null; then
              OK_CNT=${'$'}((OK_CNT+1)); echo "✓ [setprop] ${'$'}1 = ${'$'}2"
            else
              FAIL_CNT=${'$'}((FAIL_CNT+1)); echo "- [no resetprop] skipped ${'$'}1"
            fi
          fi
        }
        set_p() {
          if setprop "${'$'}1" "${'$'}2" 2>/dev/null; then
            OK_CNT=${'$'}((OK_CNT+1)); echo "✓ ${'$'}1 = ${'$'}2"
          elif [ -n "${'$'}RP" ] && "${'$'}RP" "${'$'}1" "${'$'}2" 2>/dev/null; then
            OK_CNT=${'$'}((OK_CNT+1)); echo "✓ [resetprop] ${'$'}1 = ${'$'}2"
          else
            FAIL_CNT=${'$'}((FAIL_CNT+1)); echo "✗ ${'$'}1 = ${'$'}2"
          fi
        }
    """.trimIndent()

    fun applyCategory(categoryId: String, lang: AppLanguage = AppLanguage.TH): ProTweakRunResult {
        val s = stringsFor(lang)
        if (!HbpShell.isRootAvailable()) {
            return ProTweakRunResult(
                isRootGranted = false,
                isSuccess = false,
                exitCode = -1,
                message = s.msgNoRoot,
                logs = listOf("✗ ${s.msgNoRoot}")
            )
        }

        return when (categoryId) {
            ID_TOUCH_XML -> {
                val res = TouchXmlPatcher.apply()
                ProTweakRunResult(res.isRootGranted, res.isSuccess, res.exitCode, res.summary, res.logs)
            }
            ID_IRQ_AFFINITY -> runIrqCategory(lang)
            ID_INPUT_LOGGING -> runShellCategory(
                buildInputLoggingApplyScript(),
                if (lang == AppLanguage.EN) "InputFlinger & Logging" else "ปรับ InputFlinger & ปิด Log"
            )
            ID_SURFACE_FLINGER -> runShellCategory(
                buildSurfaceFlingerApplyScript(),
                if (lang == AppLanguage.EN) "SurfaceFlinger 120Hz Raw" else "จูน SurfaceFlinger 120Hz Raw"
            )
            ID_FPSGO -> runShellCategory(
                buildFpsgoApplyScript(),
                if (lang == AppLanguage.EN) "FPSGO Raw Mode" else "ปรับ FPSGO โหมด Raw"
            )
            ID_GPU_GED -> runShellCategory(
                buildGpuGedApplyScript(),
                if (lang == AppLanguage.EN) "GPU & GED" else "ปลดล็อก GPU & ปิด GED Log"
            )
            ID_VM_NETWORK -> runShellCategory(
                buildVmNetworkApplyScript(),
                if (lang == AppLanguage.EN) "VM & Network" else "จูน VM & Network Low Latency"
            )
            else -> ProTweakRunResult(true, false, 1, "Unknown category", listOf("✗ Unknown category $categoryId"))
        }
    }

    fun applyCategories(
        categoryIds: Collection<String>,
        lang: AppLanguage = AppLanguage.TH
    ): Pair<ProTweakRunResult, Map<String, ProTweakRunResult>> {
        val s = stringsFor(lang)
        if (!HbpShell.isRootAvailable()) {
            val denied = ProTweakRunResult(false, false, -1, s.msgNoRoot, listOf("✗ ${s.msgNoRoot}"))
            return denied to emptyMap()
        }

        val perCategory = linkedMapOf<String, ProTweakRunResult>()
        val summaryLogs = mutableListOf<String>()
        var okCount = 0
        var failCount = 0

        for (cat in categories) {
            if (cat.id !in categoryIds) continue
            val r = applyCategory(cat.id, lang)
            perCategory[cat.id] = r
            if (!r.isRootGranted) return r to perCategory
            val tag = if (lang == AppLanguage.EN) "Cat ${cat.number}" else "หมวด ${cat.number}"
            if (r.isSuccess) {
                okCount++
                summaryLogs += "✓ $tag: ${r.message}"
            } else {
                failCount++
                summaryLogs += "✗ $tag: ${r.message} (exit=${r.exitCode})"
            }
        }

        val overall = if (okCount > 0 && failCount == 0) {
            val msg = if (lang == AppLanguage.EN) "All $okCount modules succeeded" else "สำเร็จครบทั้ง $okCount หมวด"
            ProTweakRunResult(true, true, 0, msg, summaryLogs)
        } else if (okCount > 0) {
            val msg = if (lang == AppLanguage.EN) "$okCount succeeded, $failCount failed/skipped" else "สำเร็จ $okCount หมวด (ผูก/รันไม่สำเร็จ $failCount หมวด)"
            ProTweakRunResult(true, true, 0, msg, summaryLogs)
        } else {
            val msg = if (lang == AppLanguage.EN) "No selected modules succeeded" else "ไม่สามารถรันหมวดที่เลือกได้"
            ProTweakRunResult(true, false, 1, msg, summaryLogs)
        }
        return overall to perCategory
    }

    /**
     * หมวด 2: ผูก Touch IRQ พร้อม Fallback จาก smp_affinity_list (0-3) -> smp_affinity (f -> 40)
     * และอ่านค่ากลับจริงทุกครั้ง หากได้ 0/N จะคืน isSuccess=false ("ผูกไม่สำเร็จ") อย่างตรงไปตรงมา
     */
    private fun runIrqCategory(lang: AppLanguage): ProTweakRunResult {
        val res = HbpShell.execCommand(buildIrqApplyScript())
        if (!res.isRootGranted) {
            val msg = stringsFor(lang).msgNoRoot
            return ProTweakRunResult(false, false, -1, msg, listOf("✗ $msg"))
        }

        val outLines = res.stdout.map { it.trim() }.filter { it.isNotEmpty() }
        val errLines = res.stderr.map { it.trim() }.filter { it.isNotEmpty() }
        val statLine = outLines.lastOrNull { it.startsWith("IRQ_STAT:") }?.removePrefix("IRQ_STAT:")
        val bound = statLine?.substringBefore("/")?.toIntOrNull() ?: 0
        val total = statLine?.substringAfter("/")?.toIntOrNull() ?: 0

        val logs = buildList {
            outLines.filterNot { it.startsWith("IRQ_STAT:") }.forEach { add(it) }
            errLines.forEach { add("✗ stderr: $it") }
            if (isEmpty()) add("- ไม่พบข้อมูล IRQ จาก /proc/interrupts")
        }

        return if (bound > 0) {
            val msg = if (lang == AppLanguage.EN) {
                "Bound $bound/$total Touch IRQs"
            } else {
                "ผูก Touch IRQ สำเร็จ $bound/$total"
            }
            ProTweakRunResult(true, true, 0, msg, logs)
        } else {
            val msg = if (lang == AppLanguage.EN) {
                "IRQ bind failed (0/$total) — kernel locked affinity"
            } else {
                "ผูกไม่สำเร็จ (0/$total) — เคอร์เนลล็อกสิทธิ์ IRQ"
            }
            ProTweakRunResult(true, false, 1, msg, logs)
        }
    }

    fun revertAll(lang: AppLanguage = AppLanguage.TH): ProTweakRunResult {
        val s = stringsFor(lang)
        if (!HbpShell.isRootAvailable()) {
            return ProTweakRunResult(false, false, -1, s.msgNoRoot, listOf("✗ ${s.msgNoRoot}"))
        }

        val xmlRevert = TouchXmlPatcher.revert()
        val script = buildString {
            appendLine(RESETPROP_HELPER)
            appendLine(
                """
                IRQS=${'$'}(grep -iE 'touch|syna|s3910|oplus_tp|hbp|tp_' /proc/interrupts 2>/dev/null | awk -F: '{gsub(/ /, "", ${'$'}1); if (${'$'}1 ~ /^[0-9]+${'$'}/) print ${'$'}1}')
                IRQ_R=0
                for irq in ${'$'}IRQS; do
                  if [ -w "/proc/irq/${'$'}irq/smp_affinity_list" ]; then
                    echo "0-7" > "/proc/irq/${'$'}irq/smp_affinity_list" 2>/dev/null && IRQ_R=${'$'}((IRQ_R+1))
                  elif [ -w "/proc/irq/${'$'}irq/smp_affinity" ]; then
                    echo "ff" > "/proc/irq/${'$'}irq/smp_affinity" 2>/dev/null && IRQ_R=${'$'}((IRQ_R+1))
                  fi
                done
                echo "✓ Reverted IRQ affinity (${'$'}IRQ_R)"
                """.trimIndent()
            )
            appendLine(
                """
                set_p persist.sys.input.resample 1
                set_p persist.sys.input.statistics.enable true
                set_p persist.sys.input.tracker.enable true
                set_p persist.sys.oppo.junkmonitor true
                set_p persist.sys.oplus.textureview.monitor.enabled true
                set_p persist.logd.log.load.on 1
                set_p persist.sys.log.user 1
                set_p persist.sys.hans.skipframe.enable true
                set_p persist.sys.swappy.disable 0
                set_p debug.sf.latch_unsignaled 0
                set_p debug.sf.disable_backpressure 0
                set_p debug.sf.enable_gl_backpressure 1
                set_p vendor.debug.sf.dynamic_duration.switch 1
                set_p vendor.debug.sf.dejitter_process.switch 1
                """.trimIndent()
            )
            appendLine(
                """
                write_f() {
                  for base in /sys/kernel/fpsgo /sys/module/mtk_fpsgo_v8/parameters; do
                    if [ -w "${'$'}base/${'$'}1" ]; then echo "${'$'}2" > "${'$'}base/${'$'}1" 2>/dev/null; fi
                  done
                }
                write_f common/rescue_enable 1
                write_f fbt/rescue_enable 1
                write_f fbt/gcc_enable 1
                write_f fbt/qr_enable 1
                write_f fbt/no_buffer_rescue 0
                write_f fbt/rl_l2q_enable 1
                write_f minitop/enable 1
                [ -w /sys/module/ged/parameters/ged_smart_boost ] && echo 1 > /sys/module/ged/parameters/ged_smart_boost 2>/dev/null
                [ -w /sys/module/ged/parameters/enable_gpu_boost ] && echo 1 > /sys/module/ged/parameters/enable_gpu_boost 2>/dev/null
                [ -w /sys/module/ged/parameters/gpu_dvfs_enable ] && echo 1 > /sys/module/ged/parameters/gpu_dvfs_enable 2>/dev/null
                [ -w /proc/sys/vm/stat_interval ] && echo 1 > /proc/sys/vm/stat_interval 2>/dev/null
                [ -w /proc/sys/vm/swappiness ] && echo 60 > /proc/sys/vm/swappiness 2>/dev/null
                [ -w /proc/sys/vm/vfs_cache_pressure ] && echo 100 > /proc/sys/vm/vfs_cache_pressure 2>/dev/null
                [ -w /proc/sys/net/ipv4/tcp_low_latency ] && echo 0 > /proc/sys/net/ipv4/tcp_low_latency 2>/dev/null
                [ -w /proc/sys/net/ipv4/tcp_fastopen ] && echo 1 > /proc/sys/net/ipv4/tcp_fastopen 2>/dev/null
                [ -w /proc/sys/net/ipv4/tcp_slow_start_after_idle ] && echo 1 > /proc/sys/net/ipv4/tcp_slow_start_after_idle 2>/dev/null
                echo "✓ Reverted FPSGO / GPU / VM / Network"
                true
                """.trimIndent()
            )
        }

        val res = HbpShell.execCommand(script)
        val combinedLogs = buildList {
            addAll(xmlRevert.logs)
            addAll(res.stdout.filter { it.isNotBlank() })
            res.stderr.filter { it.isNotBlank() }.forEach { add("✗ stderr: $it") }
        }
        val msg = if (res.isSuccess) {
            if (lang == AppLanguage.EN) "Reverted all Pro Tweaks" else "คืนค่าเดิม Pro Tweaks ทั้งหมดแล้ว"
        } else {
            if (lang == AppLanguage.EN) "Partial revert (exit ${res.exitCode})" else "คืนค่าไม่สมบูรณ์ (exit ${res.exitCode})"
        }
        return ProTweakRunResult(res.isRootGranted, res.isSuccess, res.exitCode, msg, combinedLogs)
    }

    private fun runShellCategory(script: String, label: String): ProTweakRunResult {
        val res = HbpShell.execCommand(script)
        if (!res.isRootGranted) {
            return ProTweakRunResult(false, false, -1, "No Root", listOf("✗ No Root"))
        }

        val outLines = res.stdout.map { it.trim() }.filter { it.isNotEmpty() }
        val errLines = res.stderr.map { it.trim() }.filter { it.isNotEmpty() }
        val summaryLine = outLines.lastOrNull { it.startsWith("SUMMARY:") }?.removePrefix("SUMMARY:")?.trim()
        val displayLogs = buildList {
            outLines.filterNot { it.startsWith("SUMMARY:") }.forEach { add(it) }
            errLines.forEach { add("✗ stderr: $it") }
            if (isEmpty()) add(if (res.isSuccess) "✓ Done (exit=0)" else "✗ Failed (exit=${res.exitCode})")
        }

        return if (res.isSuccess) {
            val msg = if (!summaryLine.isNullOrBlank()) "$label ($summaryLine)" else label
            ProTweakRunResult(true, true, res.exitCode, msg, displayLogs)
        } else {
            val errHint = errLines.firstOrNull()?.take(60) ?: "exit ${res.exitCode}"
            ProTweakRunResult(true, false, res.exitCode, "$label ($errHint)", displayLogs)
        }
    }

    private fun buildIrqApplyScript(): String = """
        IRQS=${'$'}(grep -iE 'touch|syna|s3910|oplus_tp|hbp|tp_' /proc/interrupts 2>/dev/null | awk -F: '{gsub(/ /, "", ${'$'}1); if (${'$'}1 ~ /^[0-9]+${'$'}/) print ${'$'}1}')
        COUNT=0
        TOTAL=0
        for irq in ${'$'}IRQS; do
          TOTAL=${'$'}((TOTAL+1))
          BOUND=0
          LIST_P="/proc/irq/${'$'}irq/smp_affinity_list"
          MASK_P="/proc/irq/${'$'}irq/smp_affinity"

          # 1) ลองเขียน smp_affinity_list -> 0-3 แล้วอ่านค่ากลับจริง
          if [ -w "${'$'}LIST_P" ]; then
            echo "0-3" > "${'$'}LIST_P" 2>/dev/null
            CUR=${'$'}(cat "${'$'}LIST_P" 2>/dev/null | tr -d ' \r\n')
            if [ "${'$'}CUR" = "0-3" ] || [ "${'$'}CUR" = "0" ] || [ "${'$'}CUR" = "0-1" ] || [ "${'$'}CUR" = "0-2" ]; then
              BOUND=1
              echo "✓ IRQ ${'$'}irq [smp_affinity_list] -> ${'$'}CUR"
            fi
          fi

          # 2) Fallback ไป smp_affinity -> f (CPU 0-3 bitmask) แล้วตรวจค่ากลับ
          if [ "${'$'}BOUND" -eq 0 ] && [ -w "${'$'}MASK_P" ]; then
            echo "f" > "${'$'}MASK_P" 2>/dev/null
            CURM=${'$'}(cat "${'$'}MASK_P" 2>/dev/null | tr -d ' \r\n' | sed 's/^0*//')
            CURL=${'$'}(cat "${'$'}LIST_P" 2>/dev/null | tr -d ' \r\n')
            if [ "${'$'}CURM" = "f" ] || [ "${'$'}CURM" = "0f" ] || [ "${'$'}CURL" = "0-3" ]; then
              BOUND=1
              echo "✓ IRQ ${'$'}irq [smp_affinity=f] -> list:${'$'}CURL mask:${'$'}CURM"
            else
              # 3) Fallback สำรอง smp_affinity -> 40 (CPU 6 / dedicated core) แล้วตรวจค่ากลับ
              echo "40" > "${'$'}MASK_P" 2>/dev/null
              CURM2=${'$'}(cat "${'$'}MASK_P" 2>/dev/null | tr -d ' \r\n' | sed 's/^0*//')
              CURL2=${'$'}(cat "${'$'}LIST_P" 2>/dev/null | tr -d ' \r\n')
              if [ "${'$'}CURM2" = "40" ] || [ "${'$'}CURL2" = "6" ]; then
                BOUND=1
                echo "✓ IRQ ${'$'}irq [smp_affinity=40] -> list:${'$'}CURL2 mask:${'$'}CURM2"
              fi
            fi
          fi

          if [ "${'$'}BOUND" -eq 1 ]; then
            COUNT=${'$'}((COUNT+1))
          else
            NOWL=${'$'}(cat "${'$'}LIST_P" 2>/dev/null | tr -d ' \r\n')
            NOWM=${'$'}(cat "${'$'}MASK_P" 2>/dev/null | tr -d ' \r\n')
            echo "✗ IRQ ${'$'}irq ผูกไม่สำเร็จ (ค่าปัจจุบัน list=${'$'}NOWL mask=${'$'}NOWM)"
          fi
        done
        if [ "${'$'}TOTAL" -eq 0 ]; then
          echo "✗ ไม่พบ Touch IRQ ใน /proc/interrupts"
        fi
        echo "IRQ_STAT:${'$'}COUNT/${'$'}TOTAL"
        true
    """.trimIndent()

    private fun buildInputLoggingApplyScript(): String = """
        $RESETPROP_HELPER
        set_ro ro.input.resampling 0
        set_ro ro.input.noresample 1
        set_ro ro.surface_flinger.max_frame_buffer_acquired_buffers 3
        set_p debug.input.resample.latency 0
        set_p persist.sys.input.resample 0
        set_p sys.input.resample.latency 0
        set_p persist.sys.input.statistics.enable false
        set_p persist.sys.input.tracker.enable false
        set_p persist.sys.oppo.junkmonitor false
        set_p persist.sys.oplus.textureview.monitor.enabled false
        set_p persist.logd.log.load.on 0
        set_p persist.sys.log.user 0
        set_p persist.sys.hans.skipframe.enable false
        set_p vendor.boostfwk.vsync.delay 0
        echo "SUMMARY:${'$'}OK_CNT/14 props"
        true
    """.trimIndent()

    private fun buildSurfaceFlingerApplyScript(): String = """
        $RESETPROP_HELPER
        set_p debug.sf.use_phase_offsets_as_durations 0
        set_p vendor.debug.sf.dynamic_duration.switch 0
        set_p persist.sys.swappy.disable 1
        set_p vendor.debug.sf.dejitter_process.switch 0
        set_p vendor.debug.sf.fbthint 0
        set_p vendor.debug.sf.validate_separate 0
        set_p vendor.debug.sf.predict_hwc_composition_strategy 0
        set_p debug.sf.latch_unsignaled 1
        set_p debug.sf.disable_backpressure 1
        set_p debug.sf.enable_gl_backpressure 0
        set_p debug.sf.disable_client_composition_cache 0
        set_p debug.sf.frame_rate_multiple_threshold 0
        set_p debug.sf.enable_transaction_tracing false
        set_p debug.sf.enable_layer_caching false
        set_p debug.sf.enable_hwc_vds 0
        set_p vendor.debug.sf.dynamic_duration.app.120 7000000
        set_p vendor.debug.sf.dynamic_duration.sf.120 7000000
        set_p vendor.debug.sf.dynamic_duration.early.app.120 7000000
        set_p vendor.debug.sf.dynamic_duration.early.sf.120 7000000
        set_p vendor.debug.sf.dynamic_duration.app 7500000
        set_p vendor.debug.sf.dynamic_duration.sf 7500000
        set_p debug.sf.early.app.duration 7000000
        set_p debug.sf.early.sf.duration 7000000
        set_p debug.sf.earlyGl.app.duration 7000000
        set_p debug.sf.earlyGl.sf.duration 7000000
        set_p debug.sf.late.app.duration 7000000
        set_p debug.sf.late.sf.duration 7000000
        set_p debug.sf.hwc.min.duration 8333333
        echo "SUMMARY:${'$'}OK_CNT/28 props"
        true
    """.trimIndent()

    private fun buildFpsgoApplyScript(): String = """
        APPLIED=0
        write_fpsgo() {
          KEY="${'$'}1"
          VAL="${'$'}2"
          HIT=""
          for p in \
            "/sys/kernel/fpsgo/${'$'}KEY" \
            "/sys/kernel/fpsgo/common/${'$'}KEY" \
            "/sys/kernel/fpsgo/fbt/${'$'}KEY" \
            "/sys/kernel/fpsgo/fstb/${'$'}KEY" \
            "/sys/kernel/fpsgo/xgf/${'$'}KEY" \
            "/sys/module/mtk_fpsgo_v8/parameters/${'$'}KEY"; do
            if [ -w "${'$'}p" ]; then
              if echo "${'$'}VAL" > "${'$'}p" 2>/dev/null; then
                HIT="${'$'}p"
                break
              fi
            fi
          done
          if [ -z "${'$'}HIT" ] && [ -d /sys/kernel/fpsgo ]; then
            FOUND=${'$'}(find /sys/kernel/fpsgo -maxdepth 3 -name "${'$'}(basename "${'$'}KEY")" 2>/dev/null | head -n 1)
            if [ -n "${'$'}FOUND" ] && [ -w "${'$'}FOUND" ]; then
              echo "${'$'}VAL" > "${'$'}FOUND" 2>/dev/null && HIT="${'$'}FOUND"
            fi
          fi
          if [ -n "${'$'}HIT" ]; then
            APPLIED=${'$'}((APPLIED+1))
            echo "✓ ${'$'}KEY = ${'$'}VAL"
          else
            echo "- missing ${'$'}KEY"
          fi
        }
        write_fpsgo xgf_record_trace_enable 0
        write_fpsgo minitop/enable 0
        write_fpsgo xgf_dep_frames 5
        write_fpsgo rescue_enable 0
        write_fpsgo switch_filter_frame 0
        write_fpsgo rl_l2q_enable 0
        write_fpsgo gcc_enable 0
        write_fpsgo qr_enable 0
        write_fpsgo no_buffer_rescue 1
        write_fpsgo deqtime_bound 2000000
        echo "SUMMARY:${'$'}APPLIED/10 nodes"
        true
    """.trimIndent()

    private fun buildGpuGedApplyScript(): String = """
        APPLIED=0
        w_node() {
          if [ -w "${'$'}1" ]; then
            if echo "${'$'}2" > "${'$'}1" 2>/dev/null; then
              APPLIED=${'$'}((APPLIED+1))
              echo "✓ ${'$'}(basename "${'$'}1") = ${'$'}2"
            else
              echo "✗ failed: ${'$'}1"
            fi
          else
            echo "- missing ${'$'}1"
          fi
        }
        w_node /proc/gpufreqv2/fix_target_opp_index -1
        w_node /proc/gpufreqv2/limit_table 0
        w_node /sys/module/ged/parameters/ged_smart_boost 0
        w_node /sys/module/ged/parameters/gpu_dvfs_enable 1
        w_node /sys/module/ged/parameters/enable_gpu_boost 0
        w_node /sys/module/ged/parameters/gpu_opp_logs_enable 0
        echo "SUMMARY:${'$'}APPLIED/6 nodes"
        true
    """.trimIndent()

    private fun buildVmNetworkApplyScript(): String = """
        APPLIED=0
        w_sys() {
          if [ -w "${'$'}1" ]; then
            if echo "${'$'}2" > "${'$'}1" 2>/dev/null; then
              APPLIED=${'$'}((APPLIED+1))
              echo "✓ ${'$'}(basename "${'$'}1") = ${'$'}2"
            else
              echo "✗ failed: ${'$'}1"
            fi
          else
            echo "- missing ${'$'}1"
          fi
        }
        w_sys /proc/sys/vm/stat_interval 10
        w_sys /proc/sys/vm/swappiness 40
        w_sys /proc/sys/vm/vfs_cache_pressure 50
        w_sys /proc/sys/net/ipv4/tcp_low_latency 1
        w_sys /proc/sys/net/ipv4/tcp_fastopen 3
        w_sys /proc/sys/net/ipv4/tcp_slow_start_after_idle 0
        echo "SUMMARY:${'$'}APPLIED/6 nodes"
        true
    """.trimIndent()
}
