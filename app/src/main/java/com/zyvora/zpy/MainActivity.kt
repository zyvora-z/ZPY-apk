package com.zyvora.zpy

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform

class MainActivity : Activity() {
    private lateinit var editor: EditText
    private lateinit var output: TextView
    private lateinit var terminalInput: EditText
    private var py: Python? = null
    private val bg = Color.rgb(9, 15, 30)
    private val panel = Color.rgb(17, 27, 48)
    private val cyan = Color.rgb(45, 190, 255)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Python.isStarted()) Python.start(AndroidPlatform(this))
        py = Python.getInstance()
        buildUi()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(16, 20, 16, 12) }
        val header = TextView(this).apply { text = "ZPY  •  Python IDE"; textSize = 23f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; setPadding(4, 8, 4, 14) }
        root.addView(header)
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val run = Button(this).apply { text = "▶ Run"; setOnClickListener { runCode() } }
        val clear = Button(this).apply { text = "Clear"; setOnClickListener { output.text = "" } }
        tabs.addView(run, LinearLayout.LayoutParams(0, -2, 1f)); tabs.addView(clear, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(tabs)
        editor = EditText(this).apply {
            setText("print('Hello from ZPY!')\n\nfor i in range(3):\n    print('Python', i + 1)")
            setTextColor(Color.rgb(220, 235, 255)); setHintTextColor(Color.GRAY); textSize = 15f
            typeface = Typeface.MONOSPACE; gravity = Gravity.TOP; setPadding(12, 12, 12, 12)
            setBackgroundColor(panel); minLines = 9
        }
        root.addView(editor, LinearLayout.LayoutParams(-1, 0, 1.15f))
        val label = TextView(this).apply { text = "OUTPUT / TERMINAL"; setTextColor(cyan); textSize = 12f; setPadding(2, 12, 2, 6); typeface = Typeface.DEFAULT_BOLD }
        root.addView(label)
        output = TextView(this).apply { setTextColor(Color.rgb(170, 245, 190)); textSize = 13f; typeface = Typeface.MONOSPACE; setPadding(10, 10, 10, 10); setBackgroundColor(Color.BLACK); text = "ZPY Python 3.11 ready.\n" }
        val scroll = ScrollView(this).apply { addView(output) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 0.8f))
        terminalInput = EditText(this).apply { hint = "Command: python / pip install ..."; setSingleLine(true); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); setBackgroundColor(panel) }
        root.addView(terminalInput)
        val command = Button(this).apply { text = "Execute command"; setOnClickListener { runTerminalCommand() } }
        root.addView(command)
        setContentView(root)
    }

    private fun runCode() {
        try {
            val result = py!!.getModule("zpy_runner").callAttr("run_code", editor.text.toString())
            output.text = result.toString()
        } catch (e: Exception) { output.text = "Runtime error:\n${e.message}" }
    }

    private fun runTerminalCommand() {
        val command = terminalInput.text.toString().trim()
        if (command.isEmpty()) return
        output.append("\n$ $command\n")
        try {
            val result = py!!.getModule("zpy_runner").callAttr("run_command", command)
            output.append(result.toString() + "\n")
        } catch (e: Exception) { output.append("Error: ${e.message}\n") }
        terminalInput.text.clear()
    }
}
