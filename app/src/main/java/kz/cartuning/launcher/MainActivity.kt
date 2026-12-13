package kz.cartuning.launcher

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("launcher_prefs", MODE_PRIVATE) }
    private val gold = Color.rgb(207, 166, 82)
    private val red = Color.rgb(184, 45, 48)
    private val panel = Color.rgb(25, 28, 33)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applySavedLocale()
        window.decorView.systemUiVisibility = 5894 or 1024 or 512
        renderHome()
    }

    private fun applySavedLocale() {
        val locale = Locale(prefs.getString("language", "ru") ?: "ru")
        Locale.setDefault(locale)
        val config = Configuration(resources.configuration)
        config.setLocale(locale)
        @Suppress("DEPRECATION")
        resources.updateConfiguration(config, resources.displayMetrics)
    }

    private fun renderHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(28), dp(22), dp(28), dp(22))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(10, 12, 15), Color.rgb(24, 25, 29), Color.rgb(10, 12, 15)))
        }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
        left.addView(label("CAR TUNING KZ", 28f, Color.WHITE, true))
        left.addView(label(getString(R.string.brand_subtitle), 10f, gold, true).apply {
            letterSpacing = 0.12f
            setPadding(0, dp(5), 0, dp(26))
        })
        left.addView(label(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), 46f, Color.WHITE, true))
        left.addView(label(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()), 15f, 0xFFB8BBC1.toInt(), false)
            .apply { setPadding(0, dp(3), 0, dp(22)) })
        left.addView(label(getString(R.string.system_ready), 10f, gold, true))
        root.addView(left, LinearLayout.LayoutParams(0, -1, 1.05f))

        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        row1.addView(tile(getString(R.string.navigation), "01"))
        row1.addView(tile(getString(R.string.music), "02"))
        right.addView(row1)
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        row2.addView(tile(getString(R.string.phone), "03"))
        row2.addView(tile(getString(R.string.applications), "04"))
        right.addView(row2)
        val lang = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END or Gravity.CENTER_VERTICAL; setPadding(0, dp(12), dp(6), 0) }
        lang.addView(label(getString(R.string.language) + "  ", 12f, 0xFFB8BBC1.toInt(), false))
        lang.addView(languageButton("ҚАЗ", "kk"))
        lang.addView(languageButton("РУС", "ru"))
        right.addView(lang)
        root.addView(right, LinearLayout.LayoutParams(0, -1, 1.35f))
        setContentView(root)
    }

    private fun tile(title: String, number: String): LinearLayout {
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = rounded(panel, 16, 0xFF343941.toInt())
            setPadding(dp(18), dp(16), dp(18), dp(16))
            addView(label(number, 11f, red, true))
            addView(label(title, 17f, Color.WHITE, true).apply { setPadding(0, dp(8), 0, 0) })
        }
        view.layoutParams = LinearLayout.LayoutParams(0, dp(112), 1f).apply { setMargins(dp(7), dp(7), dp(7), dp(7)) }
        return view
    }

    private fun languageButton(title: String, code: String) = Button(this).apply {
        text = title
        textSize = 11f
        isAllCaps = false
        setTextColor(if ((prefs.getString("language", "ru") ?: "ru") == code) gold else Color.WHITE)
        background = rounded(panel, 9, gold)
        setPadding(dp(8), 0, dp(8), 0)
        minHeight = dp(38)
        minWidth = dp(54)
        setOnClickListener {
            prefs.edit().putString("language", code).apply()
            applySavedLocale()
            renderHome()
        }
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private fun rounded(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
