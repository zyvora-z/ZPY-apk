package com.zyvora.zpy

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import android.content.Intent
import android.net.Uri
import org.json.JSONArray
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform

class MainActivity : Activity() {
    private lateinit var editor: EditText
    private lateinit var output: TextView
    private lateinit var terminalInput: EditText
    private lateinit var status: TextView
    private lateinit var fileLabel: TextView
    private var py: Python? = null
    private var currentFile = "main.py"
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
        py!!.getModule("zpy_runner").callAttr("initialize", filesDir.absolutePath)
        currentFile = prefs.getString("current_file", "main.py") ?: "main.py"
        buildUi()
        output.text = "ZPY ready.\n" + py!!.getModule("zpy_runner").callAttr("get_runtime_info").toString() + "\n"
        loadCurrentFile()
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; setOnClickListener { action() }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(12, 12, 12, 10) }
        val header = TextView(this).apply { text = "ZPY"; textSize = 25f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD }
        root.addView(header)
        status = TextView(this).apply { text = "Python IDE  •  Local CPython"; setTextColor(cyan); textSize = 12f; setPadding(2, 0, 2, 8) }
        root.addView(status)
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        top.addView(button("Run ▶") { runCode() }, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(button("Files") { showFiles() }, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(button("New") { newFile() }, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(button("Save") { saveProjectFile() }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(top)
        val fileActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fileActions.addView(button("Import") { openFile() }, LinearLayout.LayoutParams(0, -2, 1f))
        fileActions.addView(button("Export") { saveExternalFile() }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(fileActions)
        fileLabel = TextView(this).apply { text = "FILE: " + currentFile; setTextColor(cyan); textSize = 11f; setPadding(4, 5, 4, 5) }
        root.addView(fileLabel)
        editor = EditText(this).apply {
            setText(prefs.getString("last_code", "# Welcome to ZPY\nprint('Hello, Python!')\n"))
            setTextColor(Color.rgb(220, 235, 255)); setHintTextColor(Color.GRAY); textSize = prefs.getFloat("font_size", 14f)
            typeface = Typeface.MONOSPACE; gravity = Gravity.TOP; setPadding(12, 12, 12, 12)
            setBackgroundColor(panel); minLines = 8; setHorizontallyScrolling(true)
        }
        root.addView(editor, LinearLayout.LayoutParams(-1, 0, 1.15f))
        val label = TextView(this).apply { text = "TERMINAL / OUTPUT"; setTextColor(cyan); textSize = 12f; setPadding(2, 10, 2, 5); typeface = Typeface.DEFAULT_BOLD }
        root.addView(label)
        output = TextView(this).apply { setTextColor(Color.rgb(170, 245, 190)); textSize = 12f; typeface = Typeface.MONOSPACE; setPadding(10, 10, 10, 10); setBackgroundColor(Color.BLACK); text = "Ready. Type help below.\n" }
        val scroll = ScrollView(this).apply { addView(output) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 0.8f))
        terminalInput = EditText(this).apply { hint = "pip install requests  |  help"; setSingleLine(true); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); setBackgroundColor(panel); setPadding(10, 4, 10, 4) }
        root.addView(terminalInput)
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bottom.addView(button("Execute") { runTerminalCommand() }, LinearLayout.LayoutParams(0, -2, 1f))
        bottom.addView(button("Packages") { terminalInput.setText("pip list"); runTerminalCommand() }, LinearLayout.LayoutParams(0, -2, 1f))
        bottom.addView(button("A−") { changeFont(-1f) }, LinearLayout.LayoutParams(0, -2, 0.7f))
        bottom.addView(button("A+") { changeFont(1f) }, LinearLayout.LayoutParams(0, -2, 0.7f))
        bottom.addView(button("Info") { showRuntimeInfo() }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(bottom)
        setContentView(root)
    }

    private fun setFileLabel() {
        fileLabel.text = "FILE: " + currentFile
        status.text = "Editing: " + currentFile
    }

    private fun runCode() {
        terminalPanelView.visibility = android.view.View.VISIBLE
        saveDraft()
        status.text = "Running Python..."
        val source = editor.text.toString()
        val file = currentFile
        Thread {
            val result = try { py!!.getModule("zpy_runner").callAttr("run_code", source, file).toString() }
                         catch (e: Exception) { "Runtime error: " + e.message }
            runOnUiThread { output.text = result; status.text = "Execution finished" }
        }.start()
    }

    private fun runTerminalCommand() {
        val command = terminalInput.text.toString().trim()
        if (command.isEmpty()) return
        terminalInput.text.clear()
        output.append("\n$ " + command + "\n")
        status.text = "Executing..."
        Thread {
            val result = try { py!!.getModule("zpy_runner").callAttr("run_command", command).toString() }
                         catch (e: Exception) { "Error: " + e.message }
            runOnUiThread { output.append(result + "\n"); status.text = "Ready" }
        }.start()
    }

    private fun changeFont(delta: Float) {
        val next = (editor.textSize / resources.displayMetrics.scaledDensity + delta).coerceIn(10f, 30f)
        editor.textSize = next
        prefs.edit().putFloat("font_size", next).apply()
    }

    private fun showRuntimeInfo() {
        val info = py!!.getModule("zpy_runner").callAttr("get_runtime_info").toString()
        android.app.AlertDialog.Builder(this).setTitle("Python runtime").setMessage(info)
            .setPositiveButton("OK", null).show()
    }

    private fun saveDraft() {
        prefs.edit().putString("last_code", editor.text.toString())
            .putString("current_file", currentFile).apply()
    }

    private fun saveProjectFile() {
        try {
            py!!.getModule("zpy_runner").callAttr("write_file", currentFile, editor.text.toString())
            saveDraft()
            status.text = "Saved: " + currentFile
        } catch (e: Exception) { output.append("\nSave error: " + e.message + "\n") }
    }

    private fun loadCurrentFile() {
        try { editor.setText(py!!.getModule("zpy_runner").callAttr("read_file", currentFile).toString()) }
        catch (_: Exception) { editor.setText(prefs.getString("last_code", "# Welcome to ZPY\nprint('Hello, Python!')\n")) }
        saveDraft()
        setFileLabel()
    }

    private fun showFiles() {
        try {
            val files = JSONArray(py!!.getModule("zpy_runner").callAttr("list_files").toString())
            val labels = ArrayList<String>()
            for (i in 0 until files.length()) {
                val item = files.getJSONObject(i)
                labels.add((if (item.getBoolean("directory")) "[DIR] " else "[FILE] ") + item.getString("name"))
            }
            if (labels.isEmpty()) labels.add("(No project files yet)")
            android.app.AlertDialog.Builder(this).setTitle("Project files")
                .setItems(labels.toTypedArray()) { _, which ->
                    if (which < files.length()) {
                        val item = files.getJSONObject(which)
                        if (!item.getBoolean("directory")) {
                            saveProjectFile()
                            currentFile = item.getString("name")
                            loadCurrentFile()
                        }
                    }
                }
                .setNeutralButton("New file") { _, _ -> newFile() }
                .setPositiveButton("Close", null).show()
        } catch (e: Exception) { output.append("\nFile browser error: " + e.message + "\n") }
    }

    private fun newFile() {
        val input = EditText(this).apply { hint = "example.py"; setSingleLine(true); setTextColor(Color.WHITE) }
        android.app.AlertDialog.Builder(this).setTitle("Create project file").setView(input)
            .setPositiveButton("Create") { _, _ ->
                val name = input.text.toString().trim().ifEmpty { "main.py" }
                try {
                    saveProjectFile()
                    py!!.getModule("zpy_runner").callAttr("create_file", name)
                    currentFile = name
                    loadCurrentFile()
                } catch (e: Exception) {
                    android.app.AlertDialog.Builder(this).setMessage(e.message).setPositiveButton("OK", null).show()
                }
            }.setNegativeButton("Cancel", null).show()
    }

    private fun openFile() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "text/*" }
        startActivityForResult(i, 10)
    }

    private fun saveExternalFile() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "text/x-python"
            putExtra(Intent.EXTRA_TITLE, currentFile.substringAfterLast('/'))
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
                currentFile = "imported.py"
                status.text = "External file opened"
            } else if (requestCode == 11) {
                contentResolver.openOutputStream(uri)!!.bufferedWriter().use { it.write(editor.text.toString()) }
                status.text = "Exported successfully"
            }
            saveDraft()
        } catch (e: Exception) { output.append("\nFile error: " + e.message + "\n") }
    }

    override fun onPause() {
        saveDraft()
        super.onPause()
    }
}
