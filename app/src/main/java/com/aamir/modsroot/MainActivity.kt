package com.aamir.modsroot

import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter

class MainActivity : AppCompatActivity() {

    private lateinit var homeScreen: LinearLayout
    private lateinit var terminalScreen: LinearLayout
    private lateinit var terminalView: TextView
    private lateinit var scrollView: ScrollView
    private lateinit var terminalInput: EditText
    private lateinit var sendBtn: Button
    private var writer: OutputStreamWriter? = null
    private val scriptPath = "/data/local/tmp/AAMIR_MODS.sh"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_main)
            homeScreen = findViewById(R.id.homeScreen)
            terminalScreen = findViewById(R.id.terminalScreen)
            terminalView = findViewById(R.id.terminalView)
            scrollView = findViewById(R.id.scrollView)
            terminalInput = findViewById(R.id.terminalInput)
            sendBtn = findViewById(R.id.sendBtn)

            findViewById<Button>(R.id.startBtn).setOnClickListener {
                homeScreen.visibility = View.GONE
                terminalScreen.visibility = View.VISIBLE
                launchScript()
            }

            sendBtn.setOnClickListener { sendInput() }
            terminalInput.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) { sendInput(); true } else false
            }
        } catch (e: Exception) {
            Log.e("AamirMods", "onCreate crash: ${e.message}", e)
        }
    }

    private fun append(text: String) {
        runOnUiThread {
            try {
                terminalView.append(text)
                scrollView.post { scrollView.fullScroll(ScrollView.FOCUS_DOWN) }
            } catch (_: Exception) {}
        }
    }

    private fun sendInput() {
        val text = terminalInput.text.toString()
        terminalInput.setText("")
        append("$text\n")
        try { writer?.write("$text\n"); writer?.flush() } catch (_: Exception) {}
    }

    private fun launchScript() {
        Thread {
            append("» Preparing script...\n")

            if (!extractScript()) {
                append("[✗] Script extract failed.\n")
                return@Thread
            }

            if (!hasRoot()) {
                append("[✗] Root access denied.\n")
                return@Thread
            }
            append("✓ Root granted.\n")

            try {
                Runtime.getRuntime().exec(arrayOf("su", "-c", "chmod 755 $scriptPath")).waitFor()
            } catch (_: Exception) {}

            append("» Executing AAMIR_MODS.sh ...\n\n")

            val cmd = arrayOf(
                "su", "-c",
                "cd /data/local/tmp && script -q -c './AAMIR_MODS.sh' /dev/null"
            )
            val pb = ProcessBuilder(*cmd)
            pb.redirectErrorStream(true)
            val p = pb.start()
            writer = OutputStreamWriter(p.outputStream)

            Thread {
                try {
                    val reader = BufferedReader(InputStreamReader(p.inputStream))
                    val buf = CharArray(1024)
                    while (true) {
                        val n = reader.read(buf)
                        if (n <= 0) break
                        append(String(buf, 0, n))
                    }
                } catch (_: Exception) {}
            }.start()

            p.waitFor()
            append("\n[✓] Script finished (exit ${p.exitValue()})\n")
        }.start()
    }

    private fun extractScript(): Boolean {
        return try {
            val tmp = File(cacheDir, "AAMIR_MODS.sh")
            assets.open("AAMIR_MODS.sh").use { input ->
                FileOutputStream(tmp).use { output ->
                    input.copyTo(output)
                }
            }
            val cpCmd = "cp ${tmp.absolutePath} $scriptPath && chmod 755 $scriptPath"
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cpCmd))
            p.waitFor()
            File(scriptPath).exists()
        } catch (e: Exception) {
            append("[extract error: ${e.message}]\n")
            false
        }
    }

    private fun hasRoot(): Boolean {
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val out = BufferedReader(InputStreamReader(p.inputStream)).readLine()
            p.waitFor()
            out != null && out.contains("uid=0")
        } catch (_: Exception) { false }
    }
}
