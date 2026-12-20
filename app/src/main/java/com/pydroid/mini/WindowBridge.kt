package com.pydroid.mini

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.*
import com.chaquo.python.PyObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

object WindowBridge {
    private var activity: Activity? = null
    private val dialogs = ConcurrentHashMap<Int, Dialog>()
    private val roots = ConcurrentHashMap<Int, LinearLayout>()
    private val titles = ConcurrentHashMap<Int, TextView>()
    private val views = ConcurrentHashMap<String, View>()
    private val ids = java.util.concurrent.atomic.AtomicInteger(1)

    @JvmStatic fun attach(host: Activity) { activity = host }
    private fun dp(v: Int): Int = ((activity?.resources?.displayMetrics?.density ?: 1f) * v).roundToInt()
    private fun bg(color: Int, radius: Int): GradientDrawable = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), 0xFF46536A.toInt()) }

    @JvmStatic fun createWindow(title: String, width: Int, height: Int, x: Int, y: Int): Int {
        val a = activity ?: return -1
        val id = ids.getAndIncrement()
        a.runOnUiThread {
            val dialog = Dialog(a)
            val outer = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; background = bg(0xFF10090D.toInt(), 14); clipToOutline = true }
            val titleBar = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(8), dp(8), dp(8)); setBackgroundColor(0xFF281018.toInt()) }
            val titleView = TextView(a).apply { text = title; textSize = 14f; setTextColor(0xFFFFDCE2.toInt()); typeface = Typeface.DEFAULT_BOLD }
            titleBar.addView(titleView, LinearLayout.LayoutParams(0, dp(34), 1f))
            val close = TextView(a).apply { text = "✕"; textSize = 18f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setPadding(dp(10), 0, dp(10), 0); setOnClickListener { closeWindow(id) } }
            titleBar.addView(close)
            outer.addView(titleBar)
            val scroll = ScrollView(a).apply { isFillViewport = true; overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS }
            val content = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(8), dp(10), dp(10)) }
            scroll.addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            outer.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            titleBar.setOnTouchListener(object : View.OnTouchListener {
                var sx = 0f; var sy = 0f; var wx = 0; var wy = 0
                override fun onTouch(v: View, e: MotionEvent): Boolean {
                    val w = dialog.window ?: return false
                    when (e.action) {
                        MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; wx=w.attributes.x; wy=w.attributes.y; return true }
                        MotionEvent.ACTION_MOVE -> { val p=w.attributes; p.x=wx+(e.rawX-sx).toInt(); p.y=wy+(e.rawY-sy).toInt(); w.attributes=p; return true }
                    }; return true
                }
            })
            dialog.setContentView(outer)
            val screenWidth = a.resources.displayMetrics.widthPixels
            val screenHeight = a.resources.displayMetrics.heightPixels
            val windowWidth = dp(width).coerceIn(dp(220), (screenWidth - dp(24)).coerceAtLeast(dp(220)))
            val windowHeight = dp(height).coerceIn(dp(180), (screenHeight - dp(100)).coerceAtLeast(dp(180)))
            dialog.window?.apply { setBackgroundDrawableResource(android.R.color.transparent); setLayout(windowWidth, windowHeight); setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL); attributes = attributes.apply { this.y=dp(y).coerceAtMost((screenHeight - windowHeight).coerceAtLeast(0)) } }
            dialog.setOnDismissListener { dialogs.remove(id); roots.remove(id); titles.remove(id); views.keys.removeIf { it.startsWith("$id:") } }
            dialogs[id]=dialog; roots[id]=content; titles[id]=titleView
            dialog.show()
            dialog.window?.setLayout(windowWidth, windowHeight)
        }
        return id
    }

    @JvmStatic fun addLabel(id: Int, key: String, text: String) { activity?.runOnUiThread {
        val a=activity ?: return@runOnUiThread
        val v=TextView(a).apply { this.text=text; setTextColor(0xFFFFD9DF.toInt()); textSize=10f; typeface=Typeface.MONOSPACE; setPadding(0, dp(5), 0, dp(5)); setLineSpacing(0f, 0.88f) }
        roots[id]?.addView(v); views["$id:$key"]=v
    } }
    @JvmStatic fun addButton(id: Int, key: String, text: String, callback: PyObject?) { activity?.runOnUiThread {
        val a=activity ?: return@runOnUiThread
        val v=Button(a).apply {
            this.text=text
            isAllCaps=false
            isClickable=true
            isFocusable=true
            minHeight=dp(48)
            setOnClickListener {
                if (callback == null) return@setOnClickListener
                try {
                    callback.call()
                } catch (e: Exception) {
                    Toast.makeText(a, "Python click error: " + (e.message ?: e.javaClass.simpleName), Toast.LENGTH_LONG).show()
                }
            }
        }
        roots[id]?.addView(v, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(6)
        })
        views["$id:$key"]=v
    } }
    @JvmStatic fun addEntry(id: Int, key: String, hint: String, initial: String) { activity?.runOnUiThread {
        val a=activity ?: return@runOnUiThread; val v=EditText(a).apply { this.hint=hint; setText(initial); textSize=14f; setSingleLine(true) }
        roots[id]?.addView(v); views["$id:$key"]=v
    } }

    @JvmStatic fun addCanvas(id: Int, key: String, width: Int, height: Int, background: String) { activity?.runOnUiThread {
        val a = activity ?: return@runOnUiThread
        val v = CanvasSurface(a, background)
        roots[id]?.addView(v, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(height.coerceAtLeast(40))).apply {
            bottomMargin = dp(6)
        })
        views["$id:$key"] = v
    } }
    @JvmStatic fun updateCanvas(id: Int, key: String, scene: String) { activity?.runOnUiThread {
        (views["$id:$key"] as? CanvasSurface)?.setScene(scene)
    } }
\n    @JvmStatic fun setText(id: Int, key: String, value: String) { activity?.runOnUiThread {
        when(val v=views["$id:$key"]) { is TextView -> v.text=value; is EditText -> v.setText(value) }
    } }
    @JvmStatic fun setLabelStyle(id: Int, key: String, color: Int, size: Float) { activity?.runOnUiThread {
        (views["$id:$key"] as? TextView)?.apply { setTextColor(color); textSize=size; typeface=Typeface.MONOSPACE }
    } }
    @JvmStatic fun getText(id: Int, key: String): String {
        val v=views["$id:$key"]
        return when(v) { is TextView -> v.text.toString(); is EditText -> v.text.toString(); else -> "" }
    }
    @JvmStatic fun resizeWindow(id: Int, width: Int, height: Int) { activity?.runOnUiThread {
        val a = activity ?: return@runOnUiThread
        val screenWidth = a.resources.displayMetrics.widthPixels
        val screenHeight = a.resources.displayMetrics.heightPixels
        val w = dp(width).coerceIn(dp(220), (screenWidth - dp(24)).coerceAtLeast(dp(220)))
        val h = dp(height).coerceIn(dp(180), (screenHeight - dp(100)).coerceAtLeast(dp(180)))
        dialogs[id]?.window?.setLayout(w, h)
    } }
    @JvmStatic fun setTitle(id: Int, value: String) { activity?.runOnUiThread { titles[id]?.text=value } }
    @JvmStatic fun closeWindow(id: Int) { activity?.runOnUiThread { dialogs[id]?.dismiss() } }
    @JvmStatic fun toast(value: String) { activity?.runOnUiThread { activity?.let { Toast.makeText(it,value,Toast.LENGTH_SHORT).show() } } }
    @JvmStatic fun alert(title: String, message: String) { activity?.runOnUiThread { activity?.let { android.app.AlertDialog.Builder(it).setTitle(title).setMessage(message).setPositiveButton("OK",null).show() } } }
}


private class CanvasSurface(context: android.content.Context, background: String) : View(context) {
    private var scene = "{\\"items\\":[]}"
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    init { setBackgroundColor(parseColor(background, android.graphics.Color.WHITE)) }
    fun setScene(value: String) { scene = value; invalidate() }
    private fun parseColor(value: String?, fallback: Int): Int {
        return try { if (value.isNullOrBlank()) fallback else android.graphics.Color.parseColor(value) }
        catch (_: Exception) { fallback }
    }
    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        try {
            val root = org.json.JSONObject(scene)
            canvas.drawColor(parseColor(root.optString("background", "#FFFFFF"), android.graphics.Color.WHITE))
            val items = root.optJSONArray("items") ?: return
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val type = item.optString("type")
                val coords = item.optJSONArray("coords") ?: continue
                val opts = item.optJSONObject("options") ?: org.json.JSONObject()
                val values = FloatArray(coords.length()) { coords.optDouble(it, 0.0).toFloat() }
                val fill = parseColor(opts.optString("fill", ""), android.graphics.Color.TRANSPARENT)
                val outline = parseColor(opts.optString("outline", opts.optString("fill", "#222222")), android.graphics.Color.DKGRAY)
                val width = opts.optDouble("width", 2.0).toFloat().coerceAtLeast(1f)
                paint.reset(); paint.isAntiAlias = true
                when (type) {
                    "line" -> {
                        paint.style = android.graphics.Paint.Style.STROKE
                        paint.color = parseColor(opts.optString("fill", "#222222"), android.graphics.Color.DKGRAY)
                        paint.strokeWidth = width
                        for (j in 0 until values.size - 2) canvas.drawLine(values[j], values[j+1], values[j+2], values[j+3], paint)
                    }
                    "rectangle", "oval" -> {
                        if (values.size < 4) continue
                        val rect = android.graphics.RectF(values[0], values[1], values[2], values[3])
                        if (fill != android.graphics.Color.TRANSPARENT) {
                            paint.style = android.graphics.Paint.Style.FILL; paint.color = fill
                            if (type == "oval") canvas.drawOval(rect, paint) else canvas.drawRect(rect, paint)
                        }
                        if (opts.has("outline")) {
                            paint.style = android.graphics.Paint.Style.STROKE; paint.color = outline; paint.strokeWidth = width
                            if (type == "oval") canvas.drawOval(rect, paint) else canvas.drawRect(rect, paint)
                        }
                    }
                    "polygon" -> {
                        if (values.size < 6) continue
                        val path = android.graphics.Path(); path.moveTo(values[0], values[1])
                        var j = 2; while (j + 1 < values.size) { path.lineTo(values[j], values[j+1]); j += 2 }; path.close()
                        if (fill != android.graphics.Color.TRANSPARENT) { paint.style=android.graphics.Paint.Style.FILL; paint.color=fill; canvas.drawPath(path,paint) }
                        if (opts.has("outline")) { paint.style=android.graphics.Paint.Style.STROKE; paint.color=outline; paint.strokeWidth=width; canvas.drawPath(path,paint) }
                    }
                    "text" -> {
                        if (values.size < 2) continue
                        val text = opts.optString("text", "")
                        paint.style = android.graphics.Paint.Style.FILL
                        paint.color = parseColor(opts.optString("fill", "#222222"), android.graphics.Color.DKGRAY)
                        paint.textSize = opts.optDouble("font_size", 16.0).toFloat()
                        val anchor = opts.optString("anchor", "center")
                        val tw = paint.measureText(text)
                        val x = when(anchor) { "w", "nw", "sw" -> values[0]; "e", "ne", "se" -> values[0]-tw; else -> values[0]-tw/2f }
                        canvas.drawText(text, x, values[1], paint)
                    }
                }
            }
        } catch (_: Exception) { }
    }
}
