package com.findx9.touchbooster

import android.util.Base64

/**
 * ตัวแพตช์ไฟล์ Touch XML (/odm/firmware/tp/zhujiang) ด้วยภาษา Kotlin ล้วน
 * ไม่ใช้ `exit` ภายในสคริปต์ libsu Persistent Shell เพื่อไม่ให้ Shell หลักถูกปิดกลางคัน
 */
object TouchXmlPatcher {

    private const val SOURCE_DIR = "/odm/firmware/tp/zhujiang"
    private const val WORK_DIR = "/data/local/tmp/tp_mod"

    private val coreFilterParams: Map<String, String> = linkedMapOf(
        "motionSameDirCntThdCfg" to "1",
        "fastUnlockDisThdCfg" to "200",
        "preventUTurnDis" to "0",
        "slowSlideAlphaRatio" to "1",
        "frontFilterEn" to "0",
        "coordKalmForAbnormalFingerEn" to "0",
        "minMapFilterLevel" to "0",
        "paramLogLevel" to "0",
        "touchDownThd" to "190",
        "posPeakThd" to "155"
    )

    private val edgeParams: Map<String, String> = linkedMapOf(
        "report_updelay_ms" to "0",
        "fsr_stable_time_thd" to "0"
    )

    data class PatchOutcome(
        val isRootGranted: Boolean,
        val isSuccess: Boolean,
        val exitCode: Int,
        val summary: String,
        val logs: List<String>
    )

    fun apply(): PatchOutcome {
        val logs = mutableListOf<String>()
        if (!HbpShell.isRootAvailable()) {
            return PatchOutcome(
                isRootGranted = false,
                isSuccess = false,
                exitCode = -1,
                summary = "ไม่พบสิทธิ์ Root",
                logs = listOf("✗ ไม่พบสิทธิ์ Root หรือผู้ใช้ไม่อนุญาต")
            )
        }

        // 1. ตรวจสอบโฟลเดอร์ firmware และ unmount ของเดิมก่อนอ่านต้นฉบับ (ห้ามใช้ exit ใน libsu!)
        val listRes = HbpShell.execCommand(
            """
            if [ ! -d "$SOURCE_DIR" ]; then
              echo "NO_DIR"
            else
              for f in "$SOURCE_DIR"/*.xml; do
                [ -e "${'$'}f" ] && umount "${'$'}f" 2>/dev/null
              done
              rm -rf "$WORK_DIR"
              mkdir -p "$WORK_DIR"
              ls -1 "$SOURCE_DIR"/*.xml 2>/dev/null
            fi
            true
            """.trimIndent()
        )

        if (!listRes.isRootGranted) {
            return PatchOutcome(false, false, -1, "ไม่พบสิทธิ์ Root", listOf("✗ ไม่พบสิทธิ์ Root"))
        }
        if (listRes.stdoutText.contains("NO_DIR")) {
            logs += "✗ ไม่พบโฟลเดอร์ $SOURCE_DIR บนอุปกรณ์นี้"
            return PatchOutcome(
                isRootGranted = true,
                isSuccess = false,
                exitCode = 2,
                summary = "ไม่พบโฟลเดอร์ $SOURCE_DIR",
                logs = logs
            )
        }

        val xmlPaths = listRes.stdout
            .map { it.trim() }
            .filter { it.endsWith(".xml", ignoreCase = true) }

        if (xmlPaths.isEmpty()) {
            logs += "✗ ไม่พบไฟล์ *.xml ใน $SOURCE_DIR"
            return PatchOutcome(true, false, 2, "ไม่พบไฟล์ XML ใน $SOURCE_DIR", logs)
        }

        logs += "• พบไฟล์ XML ${xmlPaths.size} ไฟล์ใน $SOURCE_DIR"
        var mountedCount = 0
        var totalReplaced = 0

        for (origPath in xmlPaths) {
            val fileName = origPath.substringAfterLast('/')
            val readRes = HbpShell.execCommand("cat '$origPath'")
            if (!readRes.isSuccess) {
                logs += "✗ อ่านไฟล์ $fileName ไม่สำเร็จ (code=${readRes.exitCode})"
                continue
            }

            val originalXml = readRes.stdout.joinToString("\n")
            if (originalXml.isBlank()) {
                logs += "- ข้าม $fileName (ไฟล์ว่าง)"
                continue
            }

            val (patchedXml, replacedKeys) = patchXmlContent(fileName, originalXml)
            if (replacedKeys.isEmpty() || patchedXml == originalXml) {
                logs += "- ข้าม $fileName (ไม่พบคีย์ที่ต้องแก้)"
                continue
            }

            val b64 = Base64.encodeToString(patchedXml.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            val targetModPath = "$WORK_DIR/$fileName"

            val mountRes = HbpShell.execCommand(
                """
                printf '%s' '$b64' | base64 -d > '$targetModPath' && \
                chmod 644 '$targetModPath' && \
                (chcon u:object_r:vendor_firmware_file:s0 '$targetModPath' 2>/dev/null || true) && \
                (umount '$origPath' 2>/dev/null || true) && \
                mount --bind '$targetModPath' '$origPath'
                """.trimIndent()
            )
            if (mountRes.isSuccess) {
                mountedCount++
                totalReplaced += replacedKeys.size
                logs += "✓ mount --bind $fileName (${replacedKeys.joinToString(", ")})"
            } else {
                val err = mountRes.firstErrorLine ?: "exit=${mountRes.exitCode}"
                logs += "✗ mount --bind $fileName ล้มเหลว: $err"
            }
        }

        // รีสตาร์ท vendor.touchdaemon เพื่อให้โหลดไฟล์ XML ใหม่ทันที
        val restartRes = HbpShell.execCommand(
            """
            OLD=${'$'}(pidof vendor.touchdaemon 2>/dev/null || pidof touchdaemon 2>/dev/null)
            if [ -n "${'$'}OLD" ]; then
              kill -TERM ${'$'}OLD 2>/dev/null && echo "RESTARTED:${'$'}OLD" || echo "KILL_FAIL:${'$'}OLD"
            else
              echo "NO_DAEMON"
            fi
            true
            """.trimIndent()
        )
        val restartOut = restartRes.stdoutText
        logs += when {
            restartOut.contains("RESTARTED:") -> "✓ รีสตาร์ท vendor.touchdaemon (PID ${restartOut.substringAfter("RESTARTED:").trim()})"
            restartOut.contains("NO_DAEMON") -> "- ไม่พบโปรเซส vendor.touchdaemon กำลังรันอยู่"
            else -> "✗ รีสตาร์ท touchdaemon ไม่สำเร็จ ($restartOut)"
        }

        return if (mountedCount > 0) {
            PatchOutcome(
                isRootGranted = true,
                isSuccess = true,
                exitCode = 0,
                summary = "แพตช์และ mount $mountedCount ไฟล์ ($totalReplaced ค่า) แล้ว",
                logs = logs
            )
        } else {
            PatchOutcome(
                isRootGranted = true,
                isSuccess = false,
                exitCode = 1,
                summary = "ไม่สามารถ mount ไฟล์ XML ที่ตรงกันได้",
                logs = logs
            )
        }
    }

    fun revert(): PatchOutcome {
        if (!HbpShell.isRootAvailable()) {
            return PatchOutcome(false, false, -1, "ไม่พบสิทธิ์ Root", listOf("✗ ไม่พบสิทธิ์ Root"))
        }

        val res = HbpShell.execCommand(
            """
            UMOUNT_CNT=0
            if [ -d "$SOURCE_DIR" ]; then
              for f in "$SOURCE_DIR"/*.xml; do
                if [ -e "${'$'}f" ] && umount "${'$'}f" 2>/dev/null; then
                  UMOUNT_CNT=${'$'}((UMOUNT_CNT+1))
                fi
              done
            fi
            rm -rf "$WORK_DIR"
            OLD=${'$'}(pidof vendor.touchdaemon 2>/dev/null || pidof touchdaemon 2>/dev/null)
            if [ -n "${'$'}OLD" ]; then
              kill -TERM ${'$'}OLD 2>/dev/null
            fi
            echo "UMOUNT=${'$'}UMOUNT_CNT"
            true
            """.trimIndent()
        )
        val msg = "ยกเลิก mount --bind (${res.stdoutText.ifBlank { "OK" }}) + รีสตาร์ท touchdaemon แล้ว"
        return PatchOutcome(
            isRootGranted = res.isRootGranted,
            isSuccess = res.isSuccess,
            exitCode = res.exitCode,
            summary = msg,
            logs = listOf(if (res.isSuccess) "✓ $msg" else "✗ คืนค่า Touch XML ไม่สำเร็จ (exit=${res.exitCode})")
        )
    }

    private fun patchXmlContent(fileName: String, content: String): Pair<String, List<String>> {
        var text = content
        val replaced = mutableListOf<String>()

        for ((key, value) in coreFilterParams) {
            val (updated, hits) = replaceXmlParam(text, key, value)
            if (hits > 0) {
                text = updated
                replaced += "$key=$value"
            }
        }

        if (fileName.contains("edge", ignoreCase = true) ||
            text.contains("report_updelay_ms") ||
            text.contains("fsr_stable_time_thd")
        ) {
            for ((key, value) in edgeParams) {
                val (updated, hits) = replaceXmlParam(text, key, value)
                if (hits > 0) {
                    text = updated
                    replaced += "$key=$value"
                }
            }
        }

        if (fileName.contains("custom", ignoreCase = true) || text.contains("game_mode")) {
            val (updated, hits) = patchGameModeDefault(text)
            if (hits > 0) {
                text = updated
                replaced += "game_mode=1"
            }
        }

        return text to replaced
    }

    private fun replaceXmlParam(input: String, key: String, newValue: String): Pair<String, Int> {
        var text = input
        var hits = 0
        val escapedKey = Regex.escape(key)

        val tagRegex = Regex("""(<$escapedKey(?:\s[^>]*)?>\s*)([^<\s]+)(\s*</$escapedKey>)""")
        text = tagRegex.replace(text) { m ->
            if (m.groupValues[2] != newValue) {
                hits++
                "${m.groupValues[1]}$newValue${m.groupValues[3]}"
            } else {
                m.value
            }
        }

        val attrRegex = Regex("""(\b$escapedKey\s*=\s*["'])([^"']+)(["'])""")
        text = attrRegex.replace(text) { m ->
            if (m.groupValues[2] != newValue) {
                hits++
                "${m.groupValues[1]}$newValue${m.groupValues[3]}"
            } else {
                m.value
            }
        }

        val namedValueRegex = Regex(
            """(<[^>]*\b(?:name|item|key)\s*=\s*["']$escapedKey["'][^>]*\b(?:value|default|val)\s*=\s*["'])([^"']+)(["'])"""
        )
        text = namedValueRegex.replace(text) { m ->
            if (m.groupValues[2] != newValue) {
                hits++
                "${m.groupValues[1]}$newValue${m.groupValues[3]}"
            } else {
                m.value
            }
        }

        val colonRegex = Regex("""(\b$escapedKey\s*:\s*)(-?\d+)""")
        text = colonRegex.replace(text) { m ->
            if (m.groupValues[2] != newValue) {
                hits++
                "${m.groupValues[1]}$newValue"
            } else {
                m.value
            }
        }

        return text to hits
    }

    private fun patchGameModeDefault(input: String): Pair<String, Int> {
        var text = input
        var hits = 0

        val defaultAttrRegex = Regex(
            """(<[^>]*(?:game_mode)[^>]*\bdefault\s*=\s*["'])([^"']+)(["'])"""
        )
        text = defaultAttrRegex.replace(text) { m ->
            if (m.groupValues[2] != "1") {
                hits++
                "${m.groupValues[1]}1${m.groupValues[3]}"
            } else {
                m.value
            }
        }

        if (hits == 0) {
            val (fallback, fh) = replaceXmlParam(text, "game_mode", "1")
            text = fallback
            hits += fh
        }

        return text to hits
    }
}
