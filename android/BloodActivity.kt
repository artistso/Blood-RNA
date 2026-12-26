package com.example.myapp.blood

import android.app.Activity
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
 * Blood-RNA shell v0.1.
 *
 * Editor for .blood source plus a runner hook. The Blood compiler
 * binary, cross-compiled for android-arm64 by Blood-DNA, ships as
 * jniLibs/arm64-v8a/libblood.so and is invoked from nativeLibraryDir
 * (Android W^X blocks exec from writable app dirs).
 *
 * Until libblood.so is packaged, Run saves the source and reports
 * exactly what is missing instead of pretending.
 */
class BloodActivity : Activity() {

    private lateinit var editor: EditText
    private lateinit var output: TextView

    private val bloodDir: File
        get() = File(filesDir, "blood").apply { mkdirs() }

    private val sourceFile: File
        get() = File(bloodDir, "main.blood")

    private val compilerFile: File
        get() = File(applicationInfo.nativeLibraryDir, "libblood.so")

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
            text = "Blood-DNA generates. Blood-RNA executes."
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
        val runButton = Button(this).apply {
            text = "Run"
            setOnClickListener { runBlood("run") }
        }
        val checkButton = Button(this).apply {
            text = "Check"
            setOnClickListener { runBlood("check") }
        }
        val infoButton = Button(this).apply {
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
        saveSource()
    }

    private fun loadSource(): String {
        return if (sourceFile.exists()) sourceFile.readText() else DEFAULT_SOURCE
    }

    private fun saveSource() {
        sourceFile.writeText(editor.text.toString())
        File(bloodDir, "package.blood").writeText(PACKAGE_SOURCE)
    }

    private fun statusLine(): String {
        val compiler = compilerFile
        return if (compiler.exists()) {
            "libblood.so present (${compiler.length()} bytes). Run is live."
        } else {
            "libblood.so not packaged yet. Editor + save work; " +
                "Run unlocks when Blood-DNA ships the android-arm64 compiler."
        }
    }

    private fun showInfo() {
        saveSource()
        output.text = buildString {
            appendLine("Blood-RNA shell v0.1")
            appendLine("abi: ${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine("nativeLibraryDir: ${applicationInfo.nativeLibraryDir}")
            appendLine("compiler: ${compilerFile.absolutePath}")
            appendLine("compiler present: ${compilerFile.exists()}")
            appendLine("source: ${sourceFile.absolutePath}")
            appendLine("source bytes: ${sourceFile.length()}")
        }
    }

    private fun runBlood(verb: String) {
        saveSource()
        val compiler = compilerFile
        if (!compiler.exists()) {
            output.text = "Cannot $verb yet: ${compiler.absolutePath} missing.\n" +
                "Source saved to ${sourceFile.absolutePath} (${sourceFile.length()} bytes).\n" +
                "Next step: Blood-DNA cross-compiles the compiler for " +
                "android-arm64 and it lands in jniLibs/arm64-v8a/libblood.so."
            return
        }
        output.text = "blood $verb ..."
        Thread {
            val result = try {
                val process = ProcessBuilder(
                    compiler.absolutePath, verb, sourceFile.absolutePath
                ).directory(bloodDir).redirectErrorStream(true).start()
                val text = process.inputStream.bufferedReader().readText()
                val code = process.waitFor()
                "exit $code\n$text"
            } catch (e: Exception) {
                "failed: ${e.javaClass.simpleName}: ${e.message}"
            }
            runOnUiThread { output.text = result }
        }.start()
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
