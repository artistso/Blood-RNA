package com.example.myapp.blood

import android.app.Activity
import com.artistso.blood.rna.BloodRuntime
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

/**
 * Blood-RNA shell v0.2. Run executes a trusted DNA artifact shipped in
 * this APK. Check separately invokes the optional packaged compiler.
 * The editor's contents are not the already-compiled program.
 */
class BloodActivity : Activity() {

    private lateinit var editor: EditText
    private lateinit var output: TextView
    private lateinit var runButton: Button
    private lateinit var checkButton: Button
    private lateinit var infoButton: Button
    private var worker: Thread? = null
    private var launchBlocked = false

    private val bloodDir: File
        get() = File(filesDir, "blood").apply { mkdirs() }

    private val sourceFile: File
        get() = File(bloodDir, "main.blood")

    private val compilerFile: File
        get() = File(applicationInfo.nativeLibraryDir, "libblood.so")

    private val nativeDir: File
        get() = File(applicationInfo.nativeLibraryDir)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }

        val title = TextView(this).apply {
            text = "Blood"
            textSize = 24f
            typeface = Typeface.MONOSPACE
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "Blood-DNA generates. Blood-RNA executes. Run uses the bundled program, not unsaved editor code."
            textSize = 13f
        }
        root.addView(subtitle)

        editor = EditText(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 14f
            setText(loadSource())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        root.addView(editor)

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        runButton = Button(this).apply {
            text = "Run bundled"
            setOnClickListener { runPackaged() }
        }
        checkButton = Button(this).apply {
            text = "Check source"
            setOnClickListener { checkSource() }
        }
        infoButton = Button(this).apply {
            text = "Info"
            setOnClickListener { showInfo() }
        }
        buttons.addView(runButton)
        buttons.addView(checkButton)
        buttons.addView(infoButton)
        root.addView(buttons)

        output = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 13f
            text = statusLine()
        }
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            addView(output)
        }
        root.addView(scroll)

        setContentView(root)
    }

    override fun onPause() {
        super.onPause()
        if (worker == null) try { saveSource() } catch (e: Exception) {
            output.text = "Source not saved: ${e.message}"
        }
    }

    override fun onDestroy() {
        worker?.interrupt()
        super.onDestroy()
    }

    private fun loadSource(): String {
        return if (sourceFile.exists()) sourceFile.readText() else DEFAULT_SOURCE
    }

    private fun saveSource() {
        sourceFile.writeText(editor.text.toString())
        File(bloodDir, "package.blood").writeText(PACKAGE_SOURCE)
    }

    private fun statusLine(): String = buildString {
        appendLine("Run bundled: " + if (File(nativeDir, BloodRuntime.PROGRAM_FILE).isFile)
            "binary present; manifest and ELF will be verified at launch." else "DNA artifact not packaged.")
        appendLine("Check source: " + if (compilerFile.isFile)
            "compiler present; on-device success is not yet proven." else "libblood.so not packaged.")
        appendLine("Run does not compile your editor contents.")
    }

    private fun showInfo() {
        output.text = buildString {
            appendLine("Blood-RNA shell v0.2")
            appendLine("Android API: ${Build.VERSION.SDK_INT}")
            appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine(statusLine())
        }
    }

    private fun runPackaged() {
        // Save once before launching; do not rewrite the project while a job is active.
        try { saveSource() } catch (e: Exception) {
            output.text = "Cannot save source: ${e.message}"
            return
        }
        launchJob("Verifying bundled DNA artifact...") {
            val artifact = assets.open(BloodRuntime.MANIFEST_ASSET).use { manifest ->
                BloodRuntime.verify(nativeDir, manifest, Build.VERSION.SDK_INT, Build.SUPPORTED_ABIS)
            }
            val programDir = File(bloodDir, "bundled-program").apply { mkdirs() }
            val result = BloodRuntime.runPackaged(artifact, programDir)
            "DNA compiler ${artifact.compiler}\nSHA-256 ${artifact.sha256}\n${result.diagnostic()}" to result.terminated
        }
    }

    private fun checkSource() {
        if (Build.VERSION.SDK_INT < 28) {
            output.text = "Runtime requires Android API 28+."
            return
        }
        try { saveSource() } catch (e: Exception) {
            output.text = "Cannot save source: ${e.message}"
            return
        }
        launchJob("Checking local source with packaged compiler...") {
            val result = BloodRuntime.checkSource(nativeDir, bloodDir, sourceFile)
            result.diagnostic() to result.terminated
        }
    }

    private fun launchJob(label: String, operation: () -> Pair<String, Boolean>) {
        if (worker != null || launchBlocked) return
        setBusy(true)
        output.text = label
        worker = Thread {
            val result = try {
                operation()
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                "Interrupted" to false
            } catch (e: Exception) {
                "Failed: ${e.javaClass.simpleName}: ${e.message ?: "No details"}" to true
            }
            runOnUiThread {
                if (!isDestroyed) {
                    launchBlocked = !result.second
                    output.text = result.first + if (launchBlocked) "\nStop using this shell until process state is resolved." else ""
                    worker = null
                    setBusy(false)
                }
            }
        }.also { it.start() }
    }

    private fun setBusy(busy: Boolean) {
        runButton.isEnabled = !busy && !launchBlocked
        checkButton.isEnabled = !busy && !launchBlocked
        infoButton.isEnabled = !busy
        editor.isEnabled = !busy
    }

    companion object {
        private val DEFAULT_SOURCE = """
            namespace hello

            pub fn greet() -> str {
                "hello from hello\n"
            }

            pub fn main() needs { std.sys.Stdio } fails { std.sys.IoError } {
                std.sys.Stdio.write_out(greet())?
            }

            test "greets" {
                assert greet() == "hello from hello\n"
            }
        """.trimIndent() + "\n"

        private val PACKAGE_SOURCE = """
            Package {
                name: "hello"
                version: "0.1.0"
                entry: "hello.main"
            }
        """.trimIndent() + "\n"
    }
}
