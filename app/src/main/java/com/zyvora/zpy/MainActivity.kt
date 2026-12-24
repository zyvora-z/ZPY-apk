package com.zyvora.zpy

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import android.content.Intent
import android.net.Uri
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : Activity() {
    private lateinit var editor: EditText
    private lateinit var output: TextView
    private lateinit var terminalInput: EditText
    private lateinit var status: TextView
    private var py: Python? = null
    private val bg = Color.rgb(9, 15, 30)
    private val panel = Color.rgb(17, 27, 48)
    private val cyan = Color.rgb(45, 190, 255)
    private val prefs by lazy { getSharedPreferences("zpy", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        if (!Python.isStarted()) Python.start(AndroidPlatform(this))
        py = Python.getInstance()
        buildUi()
        output.text = "ZPY Python environment ready.\n" + py!!.getModule("zpy_runner").callAttr("get_runtime_info").toString() + "\n"
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; setOnClickListener { action() }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(12, 12, 12, 10) }
        val header = TextView(this).apply { text = "ZPY"; textSize = 25f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD }
        root.addView(header)
        status = TextView(this).apply { text = "Python IDE  •  Local runtime"; setTextColor(cyan); textSize = 12f; setPadding(2, 0, 2, 8) }
        root.addView(status)
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bar.addView(button("Run ▶") { runCode() }, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(button("Open") { openFile() }, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(button("Save") { saveFile() }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(bar)
        editor = EditText(this).apply {
            setText(prefs.getString("last_code", "# Welcome to ZPY\nprint('Hello, Python!')\n"))
            setTextColor(Color.rgb(220, 235, 255)); setHintTextColor(Color.GRAY); textSize = 14f
            typeface = Typeface.MONOSPACE; gravity = Gravity.TOP; setPadding(12, 12, 12, 12)
            setBackgroundColor(panel); minLines = 8
        }
        root.addView(editor, LinearLayout.LayoutParams(-1, 0, 1.15f))
        val label = TextView(this).apply { text = "TERMINAL / OUTPUT"; setTextColor(cyan); textSize = 12f; setPadding(2, 10, 2, 5); typeface = Typeface.DEFAULT_BOLD }
        root.addView(label)
        output = TextView(this).apply { setTextColor(Color.rgb(170, 245, 190)); textSize = 12f; typeface = Typeface.MONOSPACE; setPadding(10, 10, 10, 10); setBackgroundColor(Color.BLACK); text = "Ready. Type help below.\n" }
        val scroll = ScrollView(this).apply { addView(output) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 0.8f))
        terminalInput = EditText(this).apply { hint = "pip install requests  |  help"; setSingleLine(true); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); setBackgroundColor(panel); setPadding(10, 4, 10, 4) }
        root.addView(terminalInput)
        root.addView(button("Execute command") { runTerminalCommand() })
        root.addView(button("Python info") { showRuntimeInfo() })
        setContentView(root)
    }

    private fun runCode() {
        prefs.edit().putString("last_code", editor.text.toString()).apply()
        status.text = "Running Python..."
        Thread {
            val result = try { py!!.getModule("zpy_runner").callAttr("run_code", editor.text.toString()).toString() }
                         catch (e: Exception) { "Runtime error: ${e.message}" }
            runOnUiThread { output.text = result; status.text = "Execution finished" }
        }.start()
    }

    private fun runTerminalCommand() {
        val command = terminalInput.text.toString().trim()
        if (command.isEmpty()) return
        terminalInput.text.clear()
        output.append("\n$ $command\n")
        status.text = "Executing..."
        Thread {
            val result = try { py!!.getModule("zpy_runner").callAttr("run_command", command).toString() }
                         catch (e: Exception) { "Error: ${e.message}" }
            runOnUiThread { output.append(result + "\n"); status.text = "Ready" }
        }.start()
    }

    private fun showRuntimeInfo() {
        val info = py!!.getModule("zpy_runner").callAttr("get_runtime_info").toString()
        AlertDialogBuilder("Python runtime", info).show()
    }

    private fun AlertDialogBuilder(title: String, message: String) =
        android.app.AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK", null).create()

    private fun openFile() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "text/*" }
        startActivityForResult(i, 10)
    }

    private fun saveFile() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "text/x-python"; putExtra(Intent.EXTRA_TITLE, "main.py")
        }
        startActivityForResult(i, 11)
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri: Uri = data.data!!
        try {
            if (requestCode == 10) {
                contentResolver.openInputStream(uri)!!.bufferedReader().use { editor.setText(it.readText()) }
                status.text = "File opened"
            } else if (requestCode == 11) {
                contentResolver.openOutputStream(uri)!!.bufferedWriter().use { it.write(editor.text.toString()) }
                status.text = "File saved"
            }
        } catch (e: Exception) { output.append("\nFile error: ${e.message}\n") }
    }

    override fun onPause() {
        prefs.edit().putString("last_code", editor.text.toString()).apply()
        super.onPause()
    }
}
