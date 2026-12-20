package com.pydroid.mini

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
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
    private lateinit var fileLabel: TextView
    private lateinit var scriptsDir: File
    private var currentFile = "main.py"
    private var cancelFlag = AtomicBoolean(false)
    @Volatile private var isRunning = false
    private lateinit var logFile: File
    private var mouseEnabled = false
    private lateinit var cursorOverlay: CursorOverlay

    private inner class CursorOverlay : View(this@MainActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var cursorX = 100f
        var cursorY = 160f
        override fun onDraw(canvas: Canvas) {
            if (!mouseEnabled) return
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(2).toFloat()
            paint.color = Color.WHITE
            canvas.drawCircle(cursorX, cursorY, dp(10).toFloat(), paint)
            paint.color = accent
            canvas.drawCircle(cursorX, cursorY, dp(7).toFloat(), paint)
            paint.style = Paint.Style.FILL
            canvas.drawCircle(cursorX, cursorY, dp(2).toFloat(), paint)
            canvas.drawLine(cursorX-dp(15), cursorY, cursorX+dp(15), cursorY, paint)
            canvas.drawLine(cursorX, cursorY-dp(15), cursorX, cursorY+dp(15), paint)
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (::cursorOverlay.isInitialized && mouseEnabled) {
            val pos = IntArray(2)
            window.decorView.getLocationOnScreen(pos)
            cursorOverlay.cursorX = ev.rawX - pos[0]
            cursorOverlay.cursorY = ev.rawY - pos[1]
            cursorOverlay.invalidate()
        }
        return super.dispatchTouchEvent(ev)
    }

    private val bg = Color.rgb(8, 12, 10)
    private val panel = Color.rgb(13, 19, 16)
    private val panel2 = Color.rgb(20, 30, 24)
    private val textMain = Color.rgb(220, 245, 224)
    private val textMuted = Color.rgb(120, 160, 128)
    private val accent = Color.rgb(80, 220, 115)
    private val green = Color.rgb(80, 220, 115)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        scriptsDir = File(filesDir, "scripts").apply { mkdirs() }
        logFile = File(filesDir, "crash.log")
        if (!Python.isStarted()) Python.start(AndroidPlatform(this))
        WindowBridge.attach(this)
        seedExamples()
        buildUi()
        loadScript(currentFile)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int, stroke: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            setColor(color); cornerRadius = dp(radius).toFloat()
            if (stroke != 0) setStroke(dp(1), stroke)
        }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setBackgroundColor(bg)
        }

        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brandMark = TextView(this).apply {
            text = ">_"; textSize = 19f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = rounded(0xFF15351D.toInt(), 8); width = dp(42); height = dp(42)
        }
        top.addView(brandMark)
        val brandText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, 0, 0) }
        brandText.addView(label("pydroid-mini", 20f, textMain, true))
        brandText.addView(label("ANDROID PYTHON TERMINAL", 10f, textMuted, true))
        top.addView(brandText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val version = TextView(this).apply {
            text = "python 3.11"; textSize = 10f; setTextColor(green)
            setPadding(dp(9), dp(7), dp(9), dp(7)); background = rounded(0xFF102417.toInt(), 7)
        }
        top.addView(version)
        val mouseButton = TextView(this).apply {
            text = "⌖"; textSize = 20f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); contentDescription = "Виртуальная мышь"
            setPadding(dp(12), dp(5), dp(12), dp(5)); background = rounded(panel2, 12, accent)
            setOnClickListener {
                mouseEnabled = !mouseEnabled
                text = if (mouseEnabled) "⌖ ON" else "⌖"
                setTextColor(if (mouseEnabled) green else Color.WHITE)
                cursorOverlay.invalidate()
                toast(if (mouseEnabled) "Виртуальный курсор включён" else "Виртуальный курсор выключен")
            }
        }
        val mouseLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38))
        mouseLp.marginStart = dp(7)
        top.addView(mouseButton, mouseLp)
        root.addView(top)

        val fileRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(18), 0, dp(10))
        }
        fileRow.addView(label("WORKDIR  ~/scripts", 10f, textMuted, true))
        fileLabel = label(currentFile, 13f, textMain, true).apply { gravity = Gravity.END }
        fileRow.addView(fileLabel, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(fileRow)

        val toolbar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        fun toolButton(title: String, color: Int, weight: Float = 1f, fn: () -> Unit) {
            val b = TextView(this).apply {
                text = title; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE); gravity = Gravity.CENTER
                background = rounded(color, 12)
                setPadding(dp(5), dp(13), dp(5), dp(13))
                isClickable = true; isFocusable = true
                setOnClickListener { fn() }
            }
            val lp = LinearLayout.LayoutParams(0, dp(46), weight)
            lp.marginEnd = dp(6)
            toolbar.addView(b, lp)
        }
        toolButton("Файлы", panel2) { showFiles() }
        toolButton("Сохранить", panel2) { saveScript(); toast("Файл сохранён") }
        toolButton("▶ Запуск", 0xFF236B58.toInt()) { runScript() }
        toolButton("■ Стоп", 0xFF713B48.toInt(), 0.85f) { if (isRunning) { cancelFlag.set(true); status.text = "● STOPPING — запрос остановки"; } else toast("Сейчас нет выполняющегося скрипта") }
        root.addView(toolbar)

        val editorHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(16), dp(2), dp(8))
        }
        editorHeader.addView(label("main.py  |  editor", 10f, textMuted, true))
        editorHeader.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        editorHeader.addView(label("Python", 10f, accent, true))
        root.addView(editorHeader)

        editor = EditText(this).apply {
            setTextColor(0xFFE6EDF7.toInt()); setHintTextColor(0xFF697991.toInt())
            hint = "#!/usr/bin/env python3\n# write your code here"
            textSize = 14f; typeface = Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(panel, 6, 0xFF25452C.toInt())
            setHorizontallyScrolling(true)
            setSingleLine(false)
            includeFontPadding = false
        }
        root.addView(editor, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val consoleHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(14), dp(2), dp(7))
        }
        consoleHeader.addView(label("TERMINAL  —  stdout / stderr", 10f, textMuted, true))
        consoleHeader.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val showLog = TextView(this).apply { text = "Лог"; textSize = 11f; setTextColor(accent); setOnClickListener { showFullLog() } }
        consoleHeader.addView(showLog)
        val copyLog = TextView(this).apply { text = "Копировать"; textSize = 11f; setTextColor(accent); setOnClickListener { copyLogToClipboard() } }
        consoleHeader.addView(copyLog)
        val clear = TextView(this).apply {
            text = "Очистить"; textSize = 11f; setTextColor(accent)
            setPadding(dp(8), dp(4), dp(2), dp(4))
            setOnClickListener { console.text = "Вывод появится здесь после запуска." }
        }
        consoleHeader.addView(clear)
        root.addView(consoleHeader)

        val consoleCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(0xFF050806.toInt(), 6, 0xFF25452C.toInt())
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        status = label("● Готов к запуску", 11f, green, true)
        consoleCard.addView(status)
        console = label("\\$ python main.py\nReady. Type help below.", 12f, 0xFF8EE99A.toInt()).apply {
            typeface = Typeface.MONOSPACE; setPadding(0, dp(7), 0, 0); maxLines = 5
        }
        consoleCard.addView(console)

        root.addView(consoleCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(112)))

        val commandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        commandRow.addView(label("\\$", 16f, green, true).apply {
            typeface = Typeface.MONOSPACE
            setPadding(dp(4), 0, dp(8), 0)
        })
        val commandInput = EditText(this).apply {
            hint = "help | ls | python main.py | pip list"
            setHintTextColor(0xFF66806B.toInt())
            setTextColor(textMain)
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setSingleLine(true)
            setPadding(dp(8), 0, dp(8), 0)
            background = rounded(panel, 6, 0xFF25452C.toInt())
        }
        commandRow.addView(commandInput, LinearLayout.LayoutParams(0, dp(44), 1f))
        val runCommand = TextView(this).apply {
            text = "RUN"
            gravity = Gravity.CENTER
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.BLACK)
            setPadding(dp(12), 0, dp(12), 0)
            background = rounded(green, 6)
            setOnClickListener {
                val command = commandInput.text.toString().trim()
                commandInput.text.clear()
                runTerminalCommand(command)
            }
        }
        val commandLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44))
        commandLp.marginStart = dp(6)
        commandRow.addView(runCommand, commandLp)
        root.addView(commandRow)


        root.addView(label("LOCAL ANDROID PYTHON  •  ~/scripts", 10f, 0xFF63728A.toInt()).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(9), 0, 0)
        })
        setContentView(root)
        cursorOverlay = CursorOverlay()
        addContentView(cursorOverlay, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun seedExamples() {
        val samples = mapOf(
            "hello.py" to "print('Привет из PyDroid Mini!')\nfor i in range(1, 6):\n    print('Число:', i)\n",
            "windows_demo.py" to "import android_window as win\n\nw = win.Window('Моё окно', width=300, height=220)\nw.label('Привет из Python!', id='msg')\nw.entry('Имя', id='name')\nw.button('Поздороваться', lambda: w.set_text('msg', 'Привет, ' + w.get_text('name')), id='hello')\nprint('Мини-окно создано')\n",
            "main.py" to "print('Добро пожаловать в PyDroid Mini')\n"
        )
        samples.forEach { (name, code) -> val f = File(scriptsDir, name); if (!f.exists()) f.writeText(code) }
        val eye = File(scriptsDir, "crimson_eye.py")
        if (!eye.exists()) assets.open("examples/crimson_eye.py").bufferedReader().use { eye.writeText(it.readText()) }
    }

    private fun loadScript(name: String) {
        currentFile = name
        val f = File(scriptsDir, name)
        editor.setText(if (f.exists()) f.readText() else "")
        fileLabel.text = name
    }
    private fun saveScript() { File(scriptsDir, currentFile).writeText(editor.text.toString()) }

    private fun showFiles() {
        val names = scriptsDir.listFiles()?.filter { it.isFile && it.extension == "py" }?.map { it.name }?.sorted()?.toMutableList() ?: mutableListOf()
        names.add("+ Создать файл")
        AlertDialog.Builder(this).setTitle("Мои скрипты").setItems(names.toTypedArray()) { _, which ->
            val selected = names[which]
            if (selected == "+ Создать файл") {
                val input = EditText(this).apply { hint = "например, test.py" }
                AlertDialog.Builder(this).setTitle("Новый скрипт").setView(input)
                    .setPositiveButton("Создать") { _, _ ->
                        var name = input.text.toString().trim()
                        if (name.isNotEmpty()) {
                            if (!name.endsWith(".py")) name += ".py"
                            if (name.matches(Regex("[A-Za-z0-9_. -]+\\.py")) && !name.contains("..")) {
                                saveScript(); currentFile = name; File(scriptsDir, name).writeText(""); loadScript(name)
                            } else toast("Недопустимое имя файла")
                        }
                    }.setNegativeButton("Отмена", null).show()
            } else { saveScript(); loadScript(selected) }
        }.setNeutralButton("Удалить текущий") { _, _ ->
            if (currentFile != "main.py") { File(scriptsDir, currentFile).delete(); loadScript("main.py") }
            else toast("main.py нельзя удалить")
        }.setNegativeButton("Закрыть", null).show()
    }

    private fun runScript() {
        if (isRunning) { toast("Скрипт уже выполняется"); return }
        saveScript()
        cancelFlag = AtomicBoolean(false)
        val flag = cancelFlag
        val code = editor.text.toString()
        isRunning = true
        status.text = "● RUNNING — выполняется"
        status.setTextColor(accent)
        console.text = "Запуск Python…"
        logFile.writeText("PyDroid Mini execution log")
        executor.execute {
            try {
                val result = Python.getInstance().getModule("runner").callAttr("run_script", code, flag, logFile.absolutePath, 120).toString()
                val state = when {
                    result.contains("[PROCESS ERROR") -> "● ERROR — код завершился с ошибкой"
                    result.contains("[PROCESS STOPPED") -> "● STOPPED — остановлено или превышен таймаут"
                    result.contains("[PROCESS SUCCESS") -> "● SUCCESS — выполнение завершено"
                    else -> "● ERROR — неизвестное состояние"
                }
                runOnUiThread { isRunning = false; console.text = result; status.text = state; status.setTextColor(if (state.contains("ERROR")) Color.RED else green) }
            } catch (e: Exception) {
                logFile.appendText("\nANDROID / CHAQUOPY ERROR\n" + android.util.Log.getStackTraceString(e))
                runOnUiThread { isRunning = false; console.text = "Ошибка запуска. Открой «Лог» для полного traceback.\n" + (e.message ?: e.javaClass.simpleName); status.text = "● ERROR — ошибка запуска"; status.setTextColor(Color.RED) }
            }
        }
    }

    private fun showFullLog() {
        val content = if (logFile.exists()) logFile.readText() else "Лог пока пуст."
        val view = TextView(this).apply { text = content; textSize = 12f; typeface = Typeface.MONOSPACE; setTextIsSelectable(true); setPadding(dp(12), dp(12), dp(12), dp(12)) }
        val scroll = ScrollView(this).apply { addView(view) }
        AlertDialog.Builder(this).setTitle("Полный лог выполнения").setView(scroll).setPositiveButton("Закрыть", null).setNeutralButton("Копировать") { _, _ -> copyText(content, "Лог PyDroid Mini") }.show()
    }

    private fun copyLogToClipboard() {
        val content = if (logFile.exists()) logFile.readText() else console.text.toString()
        copyText(if (content.isBlank()) console.text.toString() else content, "Лог PyDroid Mini")
    }

    private fun copyText(value: String, label: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        toast("Скопировано в буфер обмена")
    }

    private fun runTerminalCommand(command: String) {
        if (command.isBlank()) return
        val parts = command.split(Regex("\\s+"))
        val output = when (parts[0]) {
            "help" -> "Commands:\\n  help             show this help\n  pwd              show working folder\n  ls               list scripts\n  cat FILE         read a script\n  python FILE.py   run a script\n  pip list         bundled Python packages\n  pip install NAME package availability"
            "pwd" -> scriptsDir.absolutePath
            "ls" -> scriptsDir.listFiles()?.filter { it.isFile }?.joinToString("\n") { it.name } ?: "(empty)"
            "cat" -> {
                if (parts.size < 2) "usage: cat FILE"
                else {
                    val file = File(scriptsDir, parts[1]).canonicalFile
                    if (file.parentFile == scriptsDir.canonicalFile && file.exists() && file.isFile) file.readText()
                    else "cat: file not found"
                }
            }
            "python", "python3" -> {
                if (parts.size < 2) "usage: python FILE.py"
                else {
                    val file = File(scriptsDir, parts[1]).canonicalFile
                    if (file.parentFile == scriptsDir.canonicalFile && file.exists() && file.isFile) {
                        loadScript(file.name)
                        runScript()
                        return
                    } else "python: file not found"
                }
            }
            "pip" -> when (parts.getOrNull(1)) {
                "list" -> try { Python.getInstance().getModule("package_manager").callAttr("list_installed").toString() } catch (e: Exception) { "Не удалось получить список: " + e.message }
                "check" -> if (parts.size < 3) "usage: pip check MODULE" else try { Python.getInstance().getModule("package_manager").callAttr("check_imports", parts[2]).toString() } catch (e: Exception) { "Ошибка проверки: " + e.message }
                "install" -> "Runtime pip install не включён: добавь совместимый пакет в app/requirements.txt и пересобери APK. Для нативных пакетов нужны Android wheels."
                else -> "usage: pip list | pip check MODULE | pip install PACKAGE"
            }
            "imports" -> try { Python.getInstance().getModule("package_manager").callAttr("check_imports", "requests", "bs4", "PIL", "numpy", "sympy", "dateutil", "rich", "colorama", "tabulate", "dotenv", "pytz", "qrcode").toString() } catch (e: Exception) { "Ошибка проверки импортов: " + e.message }
            "clear" -> { console.text = ""; status.text = "● terminal cleared"; return }
            else -> "command not found: " + parts[0] + "\\nType help."
        }
        console.text = "\\$ " + command + "\n" + output
        status.text = "● command finished"
        status.setTextColor(green)
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    override fun onDestroy() { executor.shutdownNow(); super.onDestroy() }
}
