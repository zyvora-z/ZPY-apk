package com.zyvora.zpy

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import android.content.Intent
import android.net.Uri
import org.json.JSONArray
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var editor: EditText
    private lateinit var output: TextView
    private lateinit var terminalInput: EditText
    private lateinit var status: TextView
    private lateinit var fileLabel: TextView
    private lateinit var terminalPanelView: LinearLayout
    private var py: Python? = null
    private val pythonExecutor = Executors.newSingleThreadExecutor()
    private var currentFile = "main.py"
    private val bg = Color.rgb(9, 15, 30)
    private val panel = Color.rgb(17, 27, 48)
    private val cyan = Color.rgb(45, 190, 255)
    private val prefs by lazy { getSharedPreferences("zpy", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        showSplash()
        Handler(Looper.getMainLooper()).postDelayed({
            pythonExecutor.execute {
                try {
                    if (!Python.isStarted()) Python.start(AndroidPlatform(this))
                    py = Python.getInstance()
                    py!!.getModule("zpy_runner").callAttr("initialize", filesDir.absolutePath)
                    runOnUiThread {
                        currentFile = prefs.getString("current_file", "main.py") ?: "main.py"
                        buildUi()
                        output.text = "ZPY ready.\\n" + py!!.getModule("zpy_runner").callAttr("get_runtime_info").toString() + "\\n"
                        loadCurrentFile()
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        val error = TextView(this).apply {
                            text = "ZPY could not start\\n\\n" + (e.message ?: "Unknown startup error")
                            setTextColor(Color.WHITE); textSize = 15f; gravity = Gravity.CENTER
                            setPadding(24, 24, 24, 24)
                        }
                        setContentView(error)
                    }
                }
            }
        }, 500)
    }

    private fun showSplash() {
        val splash = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(bg)
            setPadding(28, 24, 28, 24)
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_zpy)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        splash.addView(logo, LinearLayout.LayoutParams(dp(208), dp(208)))
        splash.addView(TextView(this).apply {
            text = "ZPY"
            setTextColor(Color.WHITE); textSize = 34f
            typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            setPadding(0, 12, 0, 2)
        })
        splash.addView(TextView(this).apply {
            text = "By ZYVORA"
            setTextColor(cyan); textSize = 14f
            typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            setPadding(0, 4, 0, 6)
        })
        splash.addView(TextView(this).apply {
            text = "Build. Create. Innovate."
            setTextColor(Color.LTGRAY); textSize = 13f; gravity = Gravity.CENTER
        })
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
        }
        splash.addView(progress, LinearLayout.LayoutParams(dp(150), dp(3)).apply {
            topMargin = dp(28)
        })
        setContentView(splash)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; setOnClickListener { action() }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(14, 12, 14, 10)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "ZPY"
            textSize = 25f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, -2, 1f))

        status = TextView(this).apply {
            text = "Python IDE • Local CPython"
            setTextColor(cyan)
            textSize = 12f
            setPadding(2, 0, 2, 8)
        }
        root.addView(header)
        root.addView(status)

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        toolbar.addView(button("▶ Run") { runCode() },
            LinearLayout.LayoutParams(0, 48, 1.4f))
        val toolsButton = button("Tools  ⋮") { }
        toolbar.addView(toolsButton, LinearLayout.LayoutParams(0, 48, 1f))
        toolsButton.setOnClickListener { showToolsMenu(toolsButton) }
        root.addView(toolbar)

        fileLabel = TextView(this).apply {
            text = currentFile
            setTextColor(cyan)
            textSize = 12f
            setPadding(4, 9, 4, 8)
        }
        root.addView(fileLabel)

        editor = EditText(this).apply {
            setText(prefs.getString("last_code", "print('Hello, Python!')\n"))
            setTextColor(Color.rgb(220, 235, 255))
            setHintTextColor(Color.GRAY)
            textSize = prefs.getFloat("font_size", 14f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.TOP
            setPadding(14, 14, 14, 14)
            setBackgroundColor(panel)
            minLines = 12
            setHorizontallyScrolling(true)
            isVerticalScrollBarEnabled = true
        }
        root.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))

        terminalPanelView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = android.view.View.GONE
        }
        val terminalHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        terminalHeader.addView(TextView(this).apply {
            text = "OUTPUT / TERMINAL"
            setTextColor(cyan)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, -2, 1f))
        terminalHeader.addView(button("Hide") {
            terminalPanelView.visibility = android.view.View.GONE
        })
        terminalPanelView.addView(terminalHeader)

        output = TextView(this).apply {
            setTextColor(Color.rgb(170, 245, 190))
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setPadding(10, 10, 10, 10)
            setBackgroundColor(Color.BLACK)
            text = "Ready. Run Python or open Tools → Terminal.\n"
        }
        terminalPanelView.addView(ScrollView(this).apply { addView(output) },
            LinearLayout.LayoutParams(-1, 130))

        val commandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        terminalInput = EditText(this).apply {
            hint = "Terminal command"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(panel)
            setPadding(10, 4, 10, 4)
        }
        commandRow.addView(terminalInput, LinearLayout.LayoutParams(0, 46, 1f))
        commandRow.addView(button("Go") { runTerminalCommand() })
        terminalPanelView.addView(commandRow)
        root.addView(terminalPanelView)
        setContentView(root)
    }

    private fun showToolsMenu(anchor: android.view.View) {
        val menu = PopupMenu(this, anchor)
        menu.menu.add("Project files").setOnMenuItemClickListener { showFiles(); true }
        menu.menu.add("New file").setOnMenuItemClickListener { newFile(); true }
        menu.menu.add("Save file").setOnMenuItemClickListener { saveProjectFile(); true }
        menu.menu.add("Import file").setOnMenuItemClickListener { openFile(); true }
        menu.menu.add("Export file").setOnMenuItemClickListener { saveExternalFile(); true }
        menu.menu.add("Terminal").setOnMenuItemClickListener {
            terminalPanelView.visibility = android.view.View.VISIBLE
            true
        }
        menu.menu.add("Installed packages").setOnMenuItemClickListener {
            terminalPanelView.visibility = android.view.View.VISIBLE
            terminalInput.setText("pip list")
            runTerminalCommand()
            true
        }
        menu.menu.add("Font size +").setOnMenuItemClickListener { changeFont(1f); true }
        menu.menu.add("Font size −").setOnMenuItemClickListener { changeFont(-1f); true }
        menu.menu.add("Python runtime info").setOnMenuItemClickListener { showRuntimeInfo(); true }
        menu.show()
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
        pythonExecutor.execute {
            val result = try { py!!.getModule("zpy_runner").callAttr("run_code", source, file).toString() }
                         catch (e: Exception) { "Runtime error: " + e.message }
            runOnUiThread { output.text = result; status.text = "Execution finished" }
        }
    }

    private fun runTerminalCommand() {
        val command = terminalInput.text.toString().trim()
        if (command.isEmpty()) return
        terminalInput.text.clear()
        output.append("\n$ " + command + "\n")
        status.text = "Executing..."
        pythonExecutor.execute {
            val result = try { py!!.getModule("zpy_runner").callAttr("run_command", command).toString() }
                         catch (e: Exception) { "Error: " + e.message }
            runOnUiThread { output.append(result + "\n"); status.text = "Ready" }
        }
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
        if (::editor.isInitialized) saveDraft()
        super.onPause()
    }
}
