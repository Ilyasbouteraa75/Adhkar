package com.example.adhkar

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val green = Color.parseColor("#14532D")
    private val ink = Color.parseColor("#17261C")
    private val muted = Color.parseColor("#55685B")

    private lateinit var store: Store
    private lateinit var status: TextView
    private lateinit var counter: TextView
    private lateinit var battery: Button
    private lateinit var etList: EditText
    private lateinit var etInterval: EditText
    private lateinit var etDuration: EditText
    private lateinit var etMax: EditText
    private lateinit var etSize: EditText
    private lateinit var cbCount: CheckBox
    private lateinit var cbRandom: CheckBox
    private lateinit var rgPosition: RadioGroup

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        window.statusBarColor = green

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(20), dp(20), dp(20), dp(32))
        }

        status = TextView(this).apply {
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(dp(16), dp(16), dp(16), dp(4))
        }
        counter = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#F6D98B"))
            setPadding(dp(16), 0, dp(16), dp(16))
        }
        box.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = round(green)
            addView(status)
            addView(counter)
        })

        box.addView(button("حفظ وتشغيل", true) { start() })
        box.addView(button("إيقاف", false) {
            store.enabled = false
            stopService(Intent(this, OverlayService::class.java))
            refresh()
        })
        battery = button("اسمح له بالعمل دائما (البطارية)", false) { askBattery() }
        box.addView(battery)

        box.addView(label("الأذكار (كل ذكر في سطر)"))
        etList = field(store.adhkar.joinToString("\n"), false).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            isSingleLine = false
            minLines = 4
            gravity = Gravity.TOP or Gravity.START
        }
        box.addView(etList)
        cbRandom = check("ترتيب عشوائي", store.random)
        box.addView(cbRandom)

        box.addView(label("كل كم دقيقة؟"))
        etInterval = field(store.interval.toString(), true)
        box.addView(etInterval)
        box.addView(label("كم ثانية يبقى على الشاشة؟"))
        etDuration = field(store.duration.toString(), true)
        box.addView(etDuration)
        box.addView(label("متى يتوقف؟ (0 = لا يتوقف)"))
        etMax = field(store.max.toString(), true)
        box.addView(etMax)

        box.addView(label("مكان الظهور"))
        rgPosition = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            listOf("فوق", "وسط", "تحت").forEachIndexed { i, t ->
                addView(RadioButton(this@MainActivity).apply {
                    id = i + 1
                    text = t
                    textSize = 17f
                    setTextColor(ink)
                    setPadding(dp(4), dp(8), dp(20), dp(8))
                })
            }
            check(store.position + 1)
        }
        box.addView(rgPosition)
        box.addView(label("حجم الخط (12 إلى 40)"))
        etSize = field(store.textSize.toString(), true)
        box.addView(etSize)
        cbCount = check("أظهر العدّاد مع الذكر", store.showCount)
        box.addView(cbCount)

        box.addView(button("تصفير العدّاد", false) {
            store.count = 0
            refresh()
        })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F4F8F4"))
            isFillViewport = true
            addView(box)
        })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val allowed = Settings.canDrawOverlays(this)
        status.text = when {
            !allowed -> "اضغط «حفظ وتشغيل» للسماح بالظهور"
            store.enabled -> "يعمل، كل ${store.interval} دقيقة"
            store.finished -> "اكتمل العدد"
            else -> "متوقف"
        }
        counter.text = if (store.max > 0) "العدّاد: ${store.count} من ${store.max}" else "العدّاد: ${store.count}"
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        battery.visibility = if (pm.isIgnoringBatteryOptimizations(packageName)) View.GONE else View.VISIBLE
    }

    private fun save() {
        store.adhkar = Store.clean(etList.text.toString()).ifEmpty { Store.DEFAULTS }
        store.interval = etInterval.text.toString().toIntOrNull() ?: 5
        store.duration = etDuration.text.toString().toIntOrNull() ?: 5
        store.max = etMax.text.toString().toIntOrNull() ?: 0
        store.textSize = etSize.text.toString().toIntOrNull() ?: 18
        store.position = (rgPosition.checkedRadioButtonId - 1).coerceIn(0, 2)
        store.random = cbRandom.isChecked
        store.showCount = cbCount.isChecked
    }

    private fun start() {
        save()
        if (!Settings.canDrawOverlays(this)) {
            toast("فعّل «أذكار» في هذه القائمة ثم ارجع واضغط تشغيل")
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
            return
        }
        if (store.finished) {
            toast("اكتمل العدد. صفّر العدّاد أو زد العدد")
            refresh()
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        store.enabled = true
        startForegroundService(
            Intent(this, OverlayService::class.java).putExtra(OverlayService.EXTRA_NOW, true)
        )
        refresh()
    }

    @SuppressLint("BatteryLife")
    private fun askBattery() {
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
            )
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    // عناصر الواجهة

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    private fun round(color: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(16).toFloat()
        if (stroke != null) setStroke(dp(2), stroke)
    }

    private fun margins(top: Int) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(top) }

    private fun label(t: String) = TextView(this).apply {
        text = t
        textSize = 15f
        setTextColor(muted)
        layoutParams = margins(18)
    }

    private fun field(value: String, number: Boolean) = EditText(this).apply {
        setText(value)
        textSize = 18f
        setTextColor(ink)
        background = round(Color.WHITE, Color.parseColor("#C5D6C9"))
        setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = margins(6)
        if (number) inputType = InputType.TYPE_CLASS_NUMBER
    }

    private fun check(t: String, on: Boolean) = CheckBox(this).apply {
        text = t
        textSize = 17f
        isChecked = on
        setTextColor(ink)
        buttonTintList = ColorStateList.valueOf(green)
        layoutParams = margins(10)
    }

    private fun button(t: String, main: Boolean, click: () -> Unit) = Button(this).apply {
        text = t
        textSize = 18f
        isAllCaps = false
        stateListAnimator = null
        setTextColor(if (main) ink else green)
        background = if (main) round(Color.parseColor("#F6D98B")) else round(Color.WHITE, green)
        minHeight = dp(54)
        layoutParams = margins(12)
        setOnClickListener { click() }
    }
}
