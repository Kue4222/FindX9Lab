package com.findx9.touchbooster

import com.topjohnwu.superuser.Shell

data class CommandExecResult(
    val isRootGranted: Boolean,
    val isSuccess: Boolean,
    val exitCode: Int,
    val stdout: List<String> = emptyList(),
    val stderr: List<String> = emptyList(),
    val errorMessage: String? = null
) {
    val stdoutText: String
        get() = stdout.joinToString("\n").trim()

    val firstErrorLine: String?
        get() = stderr.firstOrNull { it.isNotBlank() }?.trim() ?: errorMessage
}

/**
 * ตัวจัดการการรันคำสั่ง Root ผ่าน Persistent Shell ของ libsu
 * ช่วยให้ทั้ง ViewModel และ Keep-Alive Service ใช้ Shell เดิมร่วมกันได้โดยไม่สร้างโปรเซส su ใหม่ซ้ำๆ
 */
object HbpShell {

    private fun obtainRootShell(): Shell? {
        return try {
            Shell.getCachedShell()?.let { cached ->
                if (!cached.isRoot || !cached.isAlive) {
                    runCatching { cached.close() }
                }
            }
            val shell = Shell.getShell()
            if (shell.isRoot) shell else null
        } catch (_: Exception) {
            null
        }
    }

    fun isRootAvailable(): Boolean = obtainRootShell() != null

    fun execCommand(command: String): CommandExecResult {
        val shell = obtainRootShell()
            ?: return CommandExecResult(
                isRootGranted = false,
                isSuccess = false,
                exitCode = -1
            )

        return try {
            val stdout = mutableListOf<String>()
            val stderr = mutableListOf<String>()
            val result = shell.newJob()
                .add(command)
                .to(stdout, stderr)
                .exec()

            CommandExecResult(
                isRootGranted = true,
                isSuccess = result.isSuccess,
                exitCode = result.code,
                stdout = stdout,
                stderr = stderr
            )
        } catch (e: Exception) {
            CommandExecResult(
                isRootGranted = true,
                isSuccess = false,
                exitCode = -1,
                errorMessage = e.localizedMessage ?: "เกิดข้อผิดพลาดระหว่างรันคำสั่ง"
            )
        }
    }

    fun isHbpSupported(): Boolean {
        val res = execCommand(HbpConstants.CHECK_SUPPORTED_CMD)
        return res.isRootGranted && res.stdoutText.contains("SUPPORTED")
    }

    fun dumpFeatures(): String {
        val res = execCommand(HbpConstants.DUMP_FEATURES_CMD)
        if (!res.isRootGranted) return "-"
        val text = res.stdoutText
        return if (text.isNotBlank()) text else "ไม่สามารถอ่านค่าจากไดรเวอร์ได้"
    }
}
