package com.exelyn.excode.preview

import com.exelyn.excode.ui.env.Pty

/**
 * A stand-in for the userspace shell inside the browser preview. It answers the
 * commands the interface demonstrates, keeps the same output shape the pty
 * produces, and never touches a process.
 */
class PreviewShell(
    private val onData: (String) -> Unit,
    private val onExit: (Int) -> Unit,
) : Pty {

    private val buffer = StringBuilder()

    override fun start(rows: Int, cols: Int): Boolean {
        emit("Exelyn userspace · ash · ~/excode\n")
        emit("type 'help' for the commands this preview answers\n")
        return true
    }

    override fun write(text: String) {
        if (text.isEmpty()) return
        if (text == "\u0003") {
            buffer.clear()
            emit("^C\n")
            return
        }
        buffer.append(text.replace("\r\n", "\r"))
        val end = buffer.indexOf('\r')
        if (end < 0) return
        val line = buffer.substring(0, end)
        buffer.deleteRange(0, end + 1)
        run(line.trim())
    }

    override fun resize(rows: Int, cols: Int) = Unit

    override fun stop() = Unit

    private fun run(line: String) {
        val parts = line.split(' ').filter { it.isNotEmpty() }
        when {
            line.isEmpty() -> Unit
            line == "help" -> emit(
                "ls  pwd  cat FILE  echo TEXT  lyn --version  lyn run FILE  uname -a  whoami  clear  exit\n",
            )
            line == "ls" || line == "ls -la" -> emit(
                "lyn.json   src/\n",
            )
            line == "ls src" -> emit("main.lyn   sandbox.lyn   agent.lyn\n")
            line == "pwd" -> emit("/data/userspace/home/excode\n")
            parts.first() == "cat" && parts.size > 1 -> emit(
                when (parts[1]) {
                    "lyn.json" -> "{\n  \"name\": \"excode-core\",\n  \"lyn\": \"1.3.0\"\n}\n"
                    "src/main.lyn" -> "use core::log\n\nfn main() {\n    log::info(\"excode-core ${'$'}{VERSION}\")\n}\n"
                    else -> "cat: ${parts[1]}: no such file\n"
                },
            )
            parts.first() == "echo" -> emit(line.removePrefix("echo").trim() + "\n")
            line == "lyn --version" -> emit("lyn 1.3.0 (userspace build)\n")
            parts.first() == "lyn" && parts.getOrNull(1) == "run" -> emit(
                "lyn: compiling ${parts.getOrNull(2) ?: "main.lyn"}\nlyn: 0 errors · 0 warnings\nlyn: program finished in 0.004s\n",
            )
            line == "uname -a" -> emit("Linux excode 6.1.0-exelyn aarch64 Exelyn/Userspace\n")
            line == "whoami" -> emit("excode\n")
            line == "clear" -> emit("\u001B[2J\u001B[H")
            line == "exit" -> {
                emit("logout\n")
                onExit(0)
            }
            else -> emit("ash: ${parts.first()}: not found\n")
        }
    }

    private fun emit(text: String) {
        val clean = text.replace("\u001B[2J\u001B[H", "")
        if (clean.isNotEmpty()) onData(clean)
    }
}
