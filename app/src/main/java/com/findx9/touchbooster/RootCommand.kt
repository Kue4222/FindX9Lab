package com.findx9.touchbooster

object HbpConstants {
    const val BIN = "/odm/bin/hw/HbpCtrlClient"

    const val CHECK_SUPPORTED_CMD = "[ -x $BIN ] && echo SUPPORTED || echo UNSUPPORTED"

    const val DUMP_FEATURES_CMD =
        "$BIN -i 0 -g --item=dump_features | grep -A 1 -E 'report_rate|smooth-level|sensitive-level|game_mode'"

    fun buildBoostCommand(
        hzIndex: Int,
        smooth: Int = HbpTuningConfig.DEFAULT_SMOOTH,
        sensitive: Int = HbpTuningConfig.DEFAULT_SENSITIVE
    ): String = buildString {
        append("$BIN -i 0 -s --item=game --value=1; ")
        append("$BIN -i 0 -s --item=hz --value=$hzIndex; ")
        append("$BIN -i 0 -s --item=smooth --value=$smooth; ")
        append("$BIN -i 0 -s --item=sensitive --value=$sensitive")
    }

    val RESET_DEFAULT_CMD: String = buildString {
        append("$BIN -i 0 -s --item=hz --value=0; ")
        append("$BIN -i 0 -s --item=smooth --value=1; ")
        append("$BIN -i 0 -s --item=game --value=0")
    }
}

/**
 * ผลลัพธ์ที่แยกค่าแล้วจาก dump_features เพื่อนำไปแสดงบน Floating Monitor
 */
data class ParsedHbpFeatures(
    val reportRateLabel: String,
    val gameMode: String,
    val smoothLevel: String,
    val sensitiveLevel: String,
    val isBoosted: Boolean
) {
    fun toPillText(): String {
        return "$reportRateLabel • G:$gameMode • S:$smoothLevel/$sensitiveLevel"
    }
}

object HbpFeaturesParser {
    private val numberRegex = Regex("""-?\d+""")

    fun parse(rawDump: String): ParsedHbpFeatures? {
        if (rawDump.isBlank() || rawDump == "-" || rawDump.contains("ไม่สามารถอ่านค่า")) {
            return null
        }

        val lines = rawDump.lines().map { it.trim() }.filter { it.isNotEmpty() && it != "--" }
        val reportRateRaw = extractValue(lines, "report_rate")
        val gameModeRaw = extractValue(lines, "game_mode")
        val smoothRaw = extractValue(lines, "smooth-level")
        val sensitiveRaw = extractValue(lines, "sensitive-level")

        if (reportRateRaw == null && gameModeRaw == null && smoothRaw == null && sensitiveRaw == null) {
            return null
        }

        val hzNum = reportRateRaw?.toIntOrNull()
        val reportRateLabel = when (hzNum) {
            null -> reportRateRaw ?: "?"
            6 -> "360Hz"
            5 -> "288Hz"
            4 -> "240Hz"
            3 -> "180Hz"
            2 -> "120Hz"
            1 -> "120Hz"
            0 -> "DEF"
            in 60..1000 -> "${hzNum}Hz"
            else -> "idx:$hzNum"
        }

        val isBoosted = (gameModeRaw == "1") || (hzNum != null && (hzNum >= 4 && hzNum <= 6 || hzNum >= 240))

        return ParsedHbpFeatures(
            reportRateLabel = reportRateLabel,
            gameMode = gameModeRaw ?: "-",
            smoothLevel = smoothRaw ?: "-",
            sensitiveLevel = sensitiveRaw ?: "-",
            isBoosted = isBoosted
        )
    }

    private fun extractValue(lines: List<String>, key: String): String? {
        for (i in lines.indices) {
            val line = lines[i]
            val idx = line.indexOf(key, ignoreCase = true)
            if (idx >= 0) {
                val afterKey = line.substring(idx + key.length)
                val sameLineNum = numberRegex.find(afterKey)?.value
                if (sameLineNum != null) return sameLineNum

                // รองรับกรณี dump_features แสดงค่าในบรรทัดถัดไป (ผลจาก grep -A 1)
                if (i + 1 < lines.size) {
                    val nextLine = lines[i + 1]
                    if (!nextLine.contains("report_rate", true) &&
                        !nextLine.contains("smooth-level", true) &&
                        !nextLine.contains("sensitive-level", true) &&
                        !nextLine.contains("game_mode", true)
                    ) {
                        val nextLineNum = numberRegex.find(nextLine)?.value
                        if (nextLineNum != null) return nextLineNum
                    }
                }
            }
        }
        return null
    }
}

/**
 * โครงสร้างข้อมูลของคำสั่ง Root แบบฝังตายตัวในโค้ด
 *
 * @param id รหัสอ้างอิงเฉพาะของแต่ละคำสั่ง (ห้ามซ้ำกัน)
 * @param title ชื่อปุ่มที่แสดงบนการ์ด
 * @param description คำอธิบายสั้นๆ ว่าคำสั่งนี้ทำอะไร
 * @param command คำสั่ง shell เริ่มต้นที่จะรันด้วยสิทธิ์ Root ผ่าน libsu
 * @param hzIndex ดัชนีความถี่ HBP5 (6=360Hz, 5=288Hz, 4=240Hz; null หากไม่ใช่คำสั่ง Boost)
 * @param hzLabel ป้ายแสดงความถี่สำหรับโหมด Touch Boost
 * @param isReset true หากเป็นคำสั่งคืนค่าโรงงานและหยุด Keep-Alive
 * @param requiresHbpDriver true หากต้องมีไดรเวอร์ HBP5 บนเครื่องก่อนรัน
 */
data class RootCommand(
    val id: String,
    val title: String,
    val description: String,
    val command: String,
    val hzIndex: Int? = null,
    val hzLabel: String? = null,
    val isReset: Boolean = false,
    val requiresHbpDriver: Boolean = false
) {
    /**
     * คืนคำสั่งจริงที่จะรัน โดยหากเป็นโปรไฟล์ Boost จะนำค่า smooth / sensitive ล่าสุดมาประกอบให้อัตโนมัติ
     */
    fun resolveCommand(tuning: HbpTuningConfig): String {
        return if (hzIndex != null) {
            HbpConstants.buildBoostCommand(
                hzIndex = hzIndex,
                smooth = tuning.smooth,
                sensitive = tuning.sensitive
            )
        } else {
            command
        }
    }
}

/**
 * รายการโปรไฟล์และคำสั่ง Root ทั้งหมดของแอป (Hardcoded)
 * สามารถเพิ่ม แก้ไข หรือลบคำสั่งได้จากไฟล์นี้เพียงไฟล์เดียว
 */
object RootCommands {
    val items: List<RootCommand> = listOf(
        RootCommand(
            id = "boost_360",
            title = "เปิด 360 Hz (สูงสุด)",
            description = "ล็อก Touch Sampling Rate สูงสุด 360 Hz พร้อมโหมดเกม (hz=6) ตามค่า smooth/sensitive ที่ตั้งไว้",
            command = HbpConstants.buildBoostCommand(6),
            hzIndex = 6,
            hzLabel = "360 Hz",
            requiresHbpDriver = true
        ),
        RootCommand(
            id = "boost_288",
            title = "เปิด 288 Hz (สมดุล)",
            description = "ล็อก Touch Sampling Rate 288 Hz ตอบสนองไวและประหยัดพลังงานมากขึ้น (hz=5)",
            command = HbpConstants.buildBoostCommand(5),
            hzIndex = 5,
            hzLabel = "288 Hz",
            requiresHbpDriver = true
        ),
        RootCommand(
            id = "boost_240",
            title = "เปิด 240 Hz (ประหยัดแบต)",
            description = "ล็อก Touch Sampling Rate 240 Hz เหมาะกับใช้งานทั่วไปและเล่นเกมต่อเนื่อง (hz=4)",
            command = HbpConstants.buildBoostCommand(4),
            hzIndex = 4,
            hzLabel = "240 Hz",
            requiresHbpDriver = true
        ),
        RootCommand(
            id = "reset_default",
            title = "คืนค่าโรงงาน (Reset)",
            description = "หยุดบริการ Keep-Alive, ล้างโปรไฟล์จำค่า และคืนค่า HBP5 กลับเป็นค่าเริ่มต้น (hz=0, smooth=1, game=0)",
            command = HbpConstants.RESET_DEFAULT_CMD,
            isReset = true,
            requiresHbpDriver = true
        )
    )

    fun findById(id: String): RootCommand? = items.firstOrNull { it.id == id }
}
