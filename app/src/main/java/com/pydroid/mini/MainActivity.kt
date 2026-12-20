package com.pydroid.mini

import android.app.Activity
import android.app.AlertDialog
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

    private val bg = Color.rgb(11, 15, 24)
    private val panel = Color.rgb(20, 27, 40)
    private val panel2 = Color.rgb(27, 37, 54)
    private val textMain = Color.rgb(239, 244, 252)
    private val textMuted = Color.rgb(143, 158, 181)
    private val accent = Color.rgb(91, 151, 255)
    private val green = Color.rgb(73, 203, 157)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        scriptsDir = File(filesDir, "scripts").apply { mkdirs() }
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
            text = "Py"; textSize = 19f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = rounded(accent, 12); width = dp(42); height = dp(42)
        }
        top.addView(brandMark)
        val brandText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, 0, 0) }
        brandText.addView(label("PyDroid Mini", 21f, textMain, true))
        brandText.addView(label("PYTHON WORKSPACE", 10f, textMuted, true))
        top.addView(brandText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val version = TextView(this).apply {
            text = "Python 3.11"; textSize = 10f; setTextColor(green)
            setPadding(dp(9), dp(7), dp(9), dp(7)); background = rounded(0xFF15352F.toInt(), 20)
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
        fileRow.addView(label("ФАЙЛ ПРОЕКТА", 10f, textMuted, true))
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
        toolButton("■ Стоп", 0xFF713B48.toInt(), 0.85f) { cancelFlag.set(true); status.text = "Остановка…" }
        root.addView(toolbar)

        val editorHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(16), dp(2), dp(8))
        }
        editorHeader.addView(label("РЕДАКТОР", 10f, textMuted, true))
        editorHeader.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        editorHeader.addView(label("Python", 10f, accent, true))
        root.addView(editorHeader)

        editor = EditText(this).apply {
            setTextColor(0xFFE6EDF7.toInt()); setHintTextColor(0xFF697991.toInt())
            hint = "# Напиши свой Python-код"
            textSize = 14f; typeface = Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(panel, 14, 0xFF28364B.toInt())
            setHorizontallyScrolling(true)
            setSingleLine(false)
            includeFontPadding = false
        }
        root.addView(editor, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val consoleHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(14), dp(2), dp(7))
        }
        consoleHeader.addView(label("КОНСОЛЬ", 10f, textMuted, true))
        consoleHeader.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val clear = TextView(this).apply {
            text = "Очистить"; textSize = 11f; setTextColor(accent)
            setPadding(dp(8), dp(4), dp(2), dp(4))
            setOnClickListener { console.text = "Вывод появится здесь после запуска." }
        }
        consoleHeader.addView(clear)
        root.addView(consoleHeader)

        val consoleCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(0xFF080C13.toInt(), 14, 0xFF202B3D.toInt())
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        status = label("● Готов к запуску", 11f, green, true)
        consoleCard.addView(status)
        console = label("Вывод появится здесь после запуска.", 12f, 0xFFB8C5D8.toInt()).apply {
            typeface = Typeface.MONOSPACE; setPadding(0, dp(7), 0, 0); maxLines = 5
        }
        consoleCard.addView(console)
        root.addView(consoleCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(112)))

        root.addView(label("Локальный Python • Файлы хранятся на устройстве", 10f, 0xFF63728A.toInt()).apply {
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
        saveScript()
        cancelFlag = AtomicBoolean(false)
        val flag = cancelFlag
        val code = editor.text.toString()
        status.text = "● Выполняется…"
        status.setTextColor(accent)
        console.text = "Запуск Python…"
        executor.execute {
            try {
                val result = Python.getInstance().getModule("runner").callAttr("run_script", code, flag).toString()
                runOnUiThread { console.text = result; status.text = "● Выполнение завершено"; status.setTextColor(green) }
            } catch (e: Exception) {
                runOnUiThread { console.text = "Ошибка запуска: ${e.message}"; status.text = "● Ошибка"; status.setTextColor(Color.RED) }
            }
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    override fun onDestroy() { executor.shutdownNow(); super.onDestroy() }
}
