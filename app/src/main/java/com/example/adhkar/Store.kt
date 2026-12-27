package com.example.adhkar

import android.content.Context
import android.content.SharedPreferences

/** كل الإعدادات في مكان واحد. الأسماء القديمة محفوظة حتى لا تضيع إعدادات النسخة الأولى. */
class Store(context: Context) {

    private val p: SharedPreferences = context.getSharedPreferences("adhkar", Context.MODE_PRIVATE)

    var adhkar: List<String>
        get() {
            val saved = p.getString("list", null)
            if (saved != null) return clean(saved).ifEmpty { DEFAULTS }
            val old = p.getString("text", null)
            return if (old.isNullOrBlank()) DEFAULTS else (listOf(old.trim()) + DEFAULTS).distinct()
        }
        set(v) = p.edit().putString("list", v.joinToString("\n")).apply()

    var interval: Int
        get() = p.getInt("interval", 5).coerceIn(1, 1440)
        set(v) = p.edit().putInt("interval", v.coerceIn(1, 1440)).apply()

    var duration: Int
        get() = p.getInt("duration", 5).coerceIn(1, 60)
        set(v) = p.edit().putInt("duration", v.coerceIn(1, 60)).apply()

    var max: Int
        get() = p.getInt("max", 1000).coerceAtLeast(0)
        set(v) = p.edit().putInt("max", v.coerceAtLeast(0)).apply()

    var count: Int
        get() = p.getInt("count", 0)
        set(v) = p.edit().putInt("count", v.coerceAtLeast(0)).apply()

    var showCount: Boolean
        get() = p.getBoolean("showCount", true)
        set(v) = p.edit().putBoolean("showCount", v).apply()

    var random: Boolean
        get() = p.getBoolean("random", false)
        set(v) = p.edit().putBoolean("random", v).apply()

    /** 0 فوق، 1 وسط، 2 تحت */
    var position: Int
        get() = p.getInt("position", 0)
        set(v) = p.edit().putInt("position", v).apply()

    var textSize: Int
        get() = p.getInt("textSize", 18).coerceIn(12, 40)
        set(v) = p.edit().putInt("textSize", v.coerceIn(12, 40)).apply()

    /** هل يريد المستخدم أن يعمل التطبيق؟ يستعملها التشغيل بعد إعادة تشغيل الهاتف */
    var enabled: Boolean
        get() = p.getBoolean("enabled", false)
        set(v) = p.edit().putBoolean("enabled", v).apply()

    private var index: Int
        get() = p.getInt("index", 0)
        set(v) = p.edit().putInt("index", v).apply()

    fun next(): String {
        val list = adhkar
        val i = index
        if (random && list.size > 1) {
            var r = list.indices.random()
            if (r == i) r = (r + 1) % list.size
            index = r
            return list[r]
        }
        index = (i + 1) % list.size
        return list[i % list.size]
    }

    val finished: Boolean get() = max in 1..count

    companion object {
        fun clean(text: String): List<String> =
            text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

        val DEFAULTS = listOf(
            "أستغفر الله وأتوب إليه",
            "سبحان الله",
            "الحمد لله",
            "لا إله إلا الله",
            "الله أكبر",
            "سبحان الله وبحمده، سبحان الله العظيم",
            "لا حول ولا قوة إلا بالله",
            "اللهم صل وسلم على نبينا محمد"
        )
    }
}
