package kz.cartuning.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import com.caverock.androidsvg.SVG
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("launcher_prefs", MODE_PRIVATE) }
    private val gold = Color.rgb(207, 166, 82)
    private val panel = Color.rgb(25, 28, 33)
    private val muted = Color.rgb(164, 169, 178)
    private val io = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var logoView: ImageView? = null
    private var logoFallback: TextView? = null
    private val chooseLogoRequest = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (prefs.contains("language")) {
            applySavedLocale()
            renderHome()
        } else {
            showFirstLaunchLanguagePicker()
        }
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
    }

    private fun showFirstLaunchLanguagePicker() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.choose_language_first))
            .setItems(arrayOf("Қазақша", "Русский")) { _, which ->
                prefs.edit().putString("language", if (which == 0) "kk" else "ru").apply()
                applySavedLocale()
                renderHome()
            }
            .setCancelable(false)
            .show()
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
            setPadding(dp(30), dp(18), dp(30), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(9, 11, 14), Color.rgb(23, 25, 29), Color.rgb(9, 11, 14)))
        }
        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        left.addView(label("CAR TUNING KZ", 27f, Color.WHITE, true))
        left.addView(label(getString(R.string.brand_subtitle), 10f, gold, true).apply {
            letterSpacing = 0.16f
            setPadding(0, dp(5), 0, dp(12))
        })

        val circle = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(18, 20, 24))
                setStroke(dp(2), gold)
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { showBrandPicker() }
        }
        val image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
            }
            setPadding(dp(17), dp(17), dp(17), dp(17))
        }
        circle.addView(image, FrameLayout.LayoutParams(dp(92), dp(92), Gravity.CENTER))
        val fallback = label(getString(R.string.tap_to_choose_brand), 9f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        circle.addView(fallback, FrameLayout.LayoutParams(-1, -1))
        circle.layoutParams = LinearLayout.LayoutParams(dp(116), dp(116)).apply {
            setMargins(0, 0, 0, dp(10))
        }
        logoView = image
        logoFallback = fallback
        left.addView(circle)
        left.addView(label(prefs.getString("car_brand_name", "")?.takeIf { it.isNotBlank() }
            ?: getString(R.string.choose_car_brand), 12f, gold, true).apply {
            setPadding(0, 0, 0, dp(9))
        })

        val clock = TextClock(this).apply {
            format12Hour = "HH:mm"
            format24Hour = "HH:mm"
            textSize = 43f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            includeFontPadding = false
        }
        left.addView(clock)
        left.addView(label(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()),
            13f, muted, false).apply { setPadding(0, dp(4), 0, dp(14)) })
        val ready = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.rgb(24, 35, 31), 20, Color.rgb(49, 91, 69))
            setPadding(dp(11), dp(7), dp(11), dp(7))
        }
        ready.addView(label("●", 9f, Color.rgb(91, 190, 128), true))
        ready.addView(label("  " + getString(R.string.system_ready), 10f,
            Color.rgb(178, 211, 190), true))
        left.addView(ready)
        root.addView(left, LinearLayout.LayoutParams(0, -1, 1.02f))

        val right = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        row1.addView(tile("⌖", getString(R.string.navigation), getString(R.string.navigation_hint)) {
            launchCategory(Intent.CATEGORY_APP_MAPS)
        })
        row1.addView(tile("♫", getString(R.string.music), getString(R.string.music_hint)) {
            launchCategory(Intent.CATEGORY_APP_MUSIC)
        })
        right.addView(row1)
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        row2.addView(tile("☎", getString(R.string.phone), getString(R.string.phone_hint)) {
            try { startActivity(Intent(Intent.ACTION_DIAL)) }
            catch (_: Exception) { showToast(getString(R.string.phone)) }
        })
        row2.addView(tile("▦", getString(R.string.applications), getString(R.string.apps_hint)) {
            showApps()
        })
        right.addView(row2)
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), dp(4), 0)
        }
        bottom.addView(label(getString(R.string.language) + "  ", 11f, muted, false))
        bottom.addView(languageButton("ҚАЗ", "kk"))
        bottom.addView(languageButton("РУС", "ru"))
        right.addView(bottom)
        root.addView(right, LinearLayout.LayoutParams(0, -1, 1.35f))
        setContentView(root)
        loadSelectedLogo()
    }

    private fun showBrandPicker() {
        val catalog = try {
            JSONObject(assets.open("brands.json").bufferedReader().use { it.readText() })
        } catch (_: Exception) {
            showToast(getString(R.string.logo_catalog_error))
            return
        }
        val names = catalog.keys().asSequence().toList().sortedWith(String.CASE_INSENSITIVE_ORDER)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), 0)
        }
        val search = EditText(this).apply {
            hint = getString(R.string.search_brand)
            setSingleLine(true)
            textSize = 16f
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
        }
        val list = ListView(this)
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, names)
        list.adapter = adapter
        content.addView(search, LinearLayout.LayoutParams(-1, dp(52)))
        content.addView(list, LinearLayout.LayoutParams(-1, dp(330)))
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                adapter.filter.filter(s)
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        lateinit var dialog: AlertDialog
        dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.choose_car_brand))
            .setView(content)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(getString(R.string.custom_logo)) { _, _ -> openCustomLogo() }
            .setPositiveButton(getString(R.string.no_logo)) { _, _ ->
                prefs.edit().remove("car_brand_name").remove("car_brand_file")
                    .remove("custom_logo_uri").apply()
                renderHome()
            }
            .create()
        list.setOnItemClickListener { _, _, position, _ ->
            val brand = adapter.getItem(position) ?: return@setOnItemClickListener
            prefs.edit().putString("car_brand_name", brand)
                .putString("car_brand_file", catalog.getString(brand))
                .remove("custom_logo_uri").apply()
            dialog.dismiss()
            renderHome()
        }
        dialog.show()
    }

    private fun openCustomLogo() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try { startActivityForResult(intent, chooseLogoRequest) }
        catch (_: Exception) { showToast(getString(R.string.logo_picker_unavailable)) }
    }

    @Deprecated("Legacy document picker callback retained for Android 8 compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == chooseLogoRequest && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            prefs.edit().putString("custom_logo_uri", uri.toString())
                .putString("car_brand_name", getString(R.string.custom_logo))
                .remove("car_brand_file").apply()
            renderHome()
        }
    }

    private fun loadSelectedLogo() {
        val image = logoView ?: return
        val fallback = logoFallback ?: return
        val customUri = prefs.getString("custom_logo_uri", null)
        val filename = prefs.getString("car_brand_file", null)
        val brandName = prefs.getString("car_brand_name", null).orEmpty()
        image.setImageDrawable(null)
        fallback.visibility = View.VISIBLE
        fallback.text = if (brandName.isBlank()) getString(R.string.tap_to_choose_brand)
            else brandName.uppercase(Locale.getDefault())
        if (customUri.isNullOrBlank() && filename.isNullOrBlank()) return

        io.execute {
            try {
                val bitmap = if (!customUri.isNullOrBlank()) {
                    contentResolver.openInputStream(Uri.parse(customUri)).use { input ->
                        BitmapFactory.decodeStream(input)
                    }
                } else {
                    val cache = File(cacheDir, "brand_" + filename!!.replace(Regex("[^A-Za-z0-9]"), "_") + ".png")
                    if (cache.exists()) {
                        BitmapFactory.decodeFile(cache.absolutePath)
                    } else {
                        val connection = (URL("https://cdn.jsdelivr.net/gh/vehiclespecs/brand-logos@main/" + filename)
                            .openConnection() as HttpURLConnection).apply {
                            connectTimeout = 9000
                            readTimeout = 12000
                            requestMethod = "GET"
                        }
                        try {
                            connection.inputStream.use { stream ->
                                val bytes = stream.readBytes()
                                val decoded = if (filename.endsWith(".svg", true)) {
                                    val svg = SVG.getFromString(String(bytes, Charsets.UTF_8))
                                    val picture = svg.renderToPicture(256, 256)
                                    Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).also { bmp ->
                                        Canvas(bmp).drawPicture(picture)
                                    }
                                } else {
                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                }
                                decoded?.let { bmp ->
                                    cache.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
                                }
                                decoded
                            }
                        } finally { connection.disconnect() }
                    }
                }
                mainHandler.post {
                    if (!isFinishing && bitmap != null) {
                        image.setImageBitmap(bitmap)
                        fallback.visibility = View.GONE
                    } else if (bitmap == null) {
                        fallback.text = brandName.uppercase(Locale.getDefault())
                    }
                }
            } catch (_: Exception) {
                mainHandler.post { fallback.text = brandName.uppercase(Locale.getDefault()) }
            }
        }
    }

    private fun launchCategory(category: String) {
        try { startActivity(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category)) }
        catch (_: Exception) { showToast(getString(R.string.app_not_found)) }
    }

    private fun showApps() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.getDefault()) }
        if (apps.isEmpty()) {
            showToast(getString(R.string.no_apps_found))
            return
        }
        val labels = apps.map { it.loadLabel(packageManager).toString() }.toTypedArray()
        AlertDialog.Builder(this).setTitle(getString(R.string.applications))
            .setItems(labels) { _, which ->
                val info = apps[which].activityInfo
                try {
                    startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                        .setClassName(info.packageName, info.name))
                } catch (_: Exception) { showToast(getString(R.string.app_not_found)) }
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun tile(symbol: String, title: String, subtitle: String, action: () -> Unit): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(panel, 15, Color.rgb(55, 60, 68))
            setPadding(dp(18), dp(13), dp(14), dp(11))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
            addView(label(symbol, 24f, gold, true))
            addView(label(title, 16f, Color.WHITE, true).apply { setPadding(0, dp(6), 0, dp(3)) })
            addView(label(subtitle, 10f, muted, false))
        }
        card.layoutParams = LinearLayout.LayoutParams(0, dp(112), 1f).apply {
            setMargins(dp(7), dp(7), dp(7), dp(7))
        }
        return card
    }

    private fun languageButton(title: String, code: String) = TextView(this).apply {
        text = title
        textSize = 11f
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        val selected = (prefs.getString("language", "ru") ?: "ru") == code
        setTextColor(if (selected) gold else Color.WHITE)
        background = rounded(if (selected) Color.rgb(43, 38, 28) else panel, 9,
            if (selected) gold else Color.rgb(65, 69, 76))
        setPadding(dp(11), 0, dp(11), 0)
        minHeight = dp(38)
        minWidth = dp(58)
        isClickable = true
        isFocusable = true
        setOnClickListener {
            if ((prefs.getString("language", "ru") ?: "ru") != code) {
                prefs.edit().putString("language", code).apply()
                applySavedLocale()
                renderHome()
            }
        }
        layoutParams = LinearLayout.LayoutParams(-2, dp(38)).apply {
            setMargins(dp(3), 0, dp(3), 0)
        }
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD)
            else Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private fun rounded(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun showToast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
