package com.pydroid.mini

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Typeface
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var editor: EditText
    private lateinit var console: TextView
    private lateinit var status: TextView
    private lateinit var scriptsDir: File
    private var currentFile = "main.py"
    private var cancelFlag = AtomicBoolean(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scriptsDir = File(filesDir, "scripts").apply { mkdirs() }
        if (!Python.isStarted()) Python.start(AndroidPlatform(this))
        WindowBridge.attach(this)
        seedExamples()
        buildUi()
        loadScript(currentFile)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(14, 18, 14, 10); setBackgroundColor(0xFF10131A.toInt()) }
        val header = TextView(this).apply { text = "PyDroid Mini"; textSize = 24f; setTextColor(0xFFFFFFFF.toInt()); typeface = Typeface.DEFAULT_BOLD }
        root.addView(header)
        status = TextView(this).apply { text = "Python 3.11 • $currentFile"; setTextColor(0xFF9BA7B8.toInt()); textSize = 12f }
        root.addView(status)
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        fun action(label: String, fn: () -> Unit) { val b = Button(this).apply { text = label; isAllCaps = false; setOnClickListener { fn() } }; bar.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)) }
        action("Файлы") { showFiles() }
        action("Сохранить") { saveScript(); toast("Сохранено") }
        action("Запустить") { runScript() }
        action("Стоп") { cancelFlag.set(true); status.text = "Остановка…" }
        root.addView(bar)
        editor = EditText(this).apply { setTextColor(0xFFE8EDF5.toInt()); setHintTextColor(0xFF7D8796.toInt()); hint = "Напиши Python-код…"; textSize = 14f; typeface = Typeface.MONOSPACE; gravity = Gravity.TOP or Gravity.START; setPadding(12, 12, 12, 12); setBackgroundColor(0xFF1B202B.toInt()); setHorizontallyScrolling(true) }
        root.addView(editor, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f))
        val consoleTitle = TextView(this).apply { text = "КОНСОЛЬ"; setTextColor(0xFF8EA2C0.toInt()); textSize = 12f; setPadding(0, 10, 0, 4) }
        root.addView(consoleTitle)
        console = TextView(this).apply { text = "Готово к запуску."; setTextColor(0xFFB9C5D6.toInt()); typeface = Typeface.MONOSPACE; textSize = 12f; setPadding(10, 10, 10, 10); setBackgroundColor(0xFF080A0F.toInt()); maxLines = 8 }
        root.addView(console, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 150))
        val clear = Button(this).apply { text = "Очистить консоль"; isAllCaps = false; setOnClickListener { console.text = "" } }
        root.addView(clear)
        setContentView(root)
    }

    private fun seedExamples() {
        val hello = File(scriptsDir, "hello.py")
        if (!hello.exists()) hello.writeText("print('Привет из PyDroid Mini!')\nfor i in range(1, 6):\n    print('Число:', i)\n")
        val windows = File(scriptsDir, "windows_demo.py")
        if (!windows.exists()) windows.writeText("import android_window as win\\n\\nw = win.Window(\\\"Моё окно\\\", width=300, height=220)\\nw.label(\\\"Привет из Python!\\\", id=\\\"msg\\\")\\nw.entry(\\\"Имя\\\", id=\\\"name\\\")\\nw.button(\\\"Поздороваться\\\", lambda: w.set_text(\\\"msg\\\", \\\"Привет, \\\" + w.get_text(\\\"name\\\")), id=\\\"hello\\\")\\nprint(\\\"Мини-окно создано\\\")\\n")
        val main = File(scriptsDir, "main.py")
        if (!main.exists()) main.writeText("print('Добро пожаловать в PyDroid Mini')\n")
    }

    private fun loadScript(name: String) { currentFile = name; val f = File(scriptsDir, name); editor.setText(if (f.exists()) f.readText() else ""); status.text = "Python 3.11 • $currentFile" }
    private fun saveScript() { File(scriptsDir, currentFile).writeText(editor.text.toString()) }

    private fun showFiles() {
        val names = scriptsDir.listFiles()?.filter { it.isFile && it.extension == "py" }?.map { it.name }?.toMutableList() ?: mutableListOf()
        names.add("+ Новый файл")
        AlertDialog.Builder(this).setTitle("Мои скрипты").setItems(names.toTypedArray()) { _, which ->
            val selected = names[which]
            if (selected == "+ Новый файл") {
                val input = EditText(this).apply { hint = "например, test.py" }
                AlertDialog.Builder(this).setTitle("Новый скрипт").setView(input).setPositiveButton("Создать") { _, _ ->
                    var name = input.text.toString().trim()
                    if (name.isNotEmpty()) { if (!name.endsWith(".py")) name += ".py"; if (name.matches(Regex("[A-Za-z0-9_ .-]+\\.py"))) { currentFile = name; saveScript(); loadScript(name) } else toast("Недопустимое имя") }
                }.setNegativeButton("Отмена", null).show()
            } else { saveScript(); loadScript(selected) }
        }.setNeutralButton("Удалить текущий") { _, _ ->
            if (currentFile != "main.py") { File(scriptsDir, currentFile).delete(); loadScript("main.py") } else toast("main.py нельзя удалить")
        }.setNegativeButton("Закрыть", null).show()
    }

    private fun runScript() {
        saveScript(); cancelFlag = AtomicBoolean(false); val flag = cancelFlag; val code = editor.text.toString()
        status.text = "Выполняется…"; console.text = "Запуск Python…"
        executor.execute {
            try {
                val result = Python.getInstance().getModule("runner").callAttr("run_script", code, flag).toString()
                runOnUiThread { console.text = result; status.text = "Готово • $currentFile" }
            } catch (e: Exception) { runOnUiThread { console.text = "Ошибка запуска: ${e.message}"; status.text = "Ошибка" } }
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    override fun onDestroy() { executor.shutdownNow(); super.onDestroy() }
}
