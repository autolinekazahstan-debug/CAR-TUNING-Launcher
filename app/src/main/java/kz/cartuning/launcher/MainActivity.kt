package kz.cartuning.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.ClipData
import android.content.pm.ResolveInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.DragEvent
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import com.caverock.androidsvg.SVG
import org.json.JSONArray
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
    private var tileContainer: LinearLayout? = null
    private val chooseLogoRequest = 4102
    private val chooseTileIconRequest = 4103
    private var editingTileId: String? = null
    private val tilePanels = mutableMapOf<String, MutableList<String>>()

    private data class HomeTile(
        val id: String,
        var title: String,
        var packageName: String = "",
        var className: String = "",
        var appLabel: String = "",
        var icon: String = "▦",
        var customIconUri: String = ""
    )

    private val iconChoices = arrayOf("⌖", "♫", "☎", "▦", "⚙", "▶", "◉", "★", "✉", "⌂", "☀", "⚡", "◎", "◈", "◆", "＋")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersive()
        if (prefs.contains("language")) {
            applySavedLocale()
            renderHome()
        } else {
            showFirstLaunchLanguagePicker()
        }
    }

    private fun applyImmersive() {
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

    private fun loadTiles(): MutableList<HomeTile> {
        val raw = prefs.getString("home_tiles", null)
        if (raw.isNullOrBlank()) {
            return mutableListOf(
                HomeTile("nav", getString(R.string.navigation), icon = "⌖"),
                HomeTile("music", getString(R.string.music), icon = "♫"),
                HomeTile("phone", getString(R.string.phone), icon = "☎"),
                HomeTile("apps", getString(R.string.applications), icon = "▦")
            )
        }
        return try {
            val array = JSONArray(raw)
            MutableList(array.length()) { i ->
                val item = array.getJSONObject(i)
                HomeTile(
                    item.optString("id", "tile_$i"),
                    item.optString("title", getString(R.string.applications)),
                    item.optString("packageName"),
                    item.optString("className"),
                    item.optString("appLabel"),
                    item.optString("icon", "▦"),
                    item.optString("customIconUri")
                )
            }
        } catch (_: Exception) {
            mutableListOf(
                HomeTile("nav", getString(R.string.navigation), icon = "⌖"),
                HomeTile("music", getString(R.string.music), icon = "♫"),
                HomeTile("phone", getString(R.string.phone), icon = "☎"),
                HomeTile("apps", getString(R.string.applications), icon = "▦")
            )
        }
    }

    private fun saveTiles(tiles: List<HomeTile>) {
        val array = JSONArray()
        tiles.forEach { tile ->
            array.put(JSONObject().apply {
                put("id", tile.id)
                put("title", tile.title)
                put("packageName", tile.packageName)
                put("className", tile.className)
                put("appLabel", tile.appLabel)
                put("icon", tile.icon)
                put("customIconUri", tile.customIconUri)
            })
        }
        prefs.edit().putString("home_tiles", array.toString()).apply()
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
        left.addView(label("━━━━━━━━━━━━━━━━", 9f, Color.rgb(160, 55, 48), true))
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
        ready.addView(label("  " + getString(R.string.system_ready), 10f, Color.rgb(178, 211, 190), true))
        left.addView(ready)
        root.addView(left, LinearLayout.LayoutParams(0, -1, 1.02f))
        val separator = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.TRANSPARENT, Color.rgb(142, 48, 42), gold, Color.TRANSPARENT))
        }
        root.addView(separator, LinearLayout.LayoutParams(dp(1), dp(280)))

        val right = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val tileGrid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        tileContainer = tileGrid
        right.addView(label(getString(R.string.quick_access_title), 10f, gold, true).apply {
            letterSpacing = 0.2f
            setPadding(0, 0, 0, dp(3))
        })
        rebuildTileGrid()
        val tileScroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(tileGrid, LinearLayout.LayoutParams(-1, -2))
        }
        right.addView(tileScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), dp(4), 0)
        }
        controls.addView(actionText(getString(R.string.add_tile), gold) { addTile() })
        controls.addView(actionText(getString(R.string.edit_home), Color.WHITE) { showHomeEditor() })
        controls.addView(label(getString(R.string.language) + "  ", 11f, muted, false))
        controls.addView(languageButton("ҚАЗ", "kk"))
        controls.addView(languageButton("РУС", "ru"))
        right.addView(controls)
        root.addView(right, LinearLayout.LayoutParams(0, -1, 1.35f))
        setContentView(root)
        loadSelectedLogo()
        applyImmersive()
    }

    private fun rebuildTileGrid() {
        val container = tileContainer ?: return
        container.removeAllViews()
        val tiles = loadTiles()
        tiles.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            pair.forEach { tile -> row.addView(createTileView(tile)) }
            if (pair.size == 1) row.addView(View(this), LinearLayout.LayoutParams(0, dp(112), 1f))
            container.addView(row)
        }
    }

    private fun createTileView(tile: HomeTile): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(35, 36, 40), Color.rgb(17, 19, 22))).apply {
                cornerRadius = dp(15).toFloat()
                setStroke(dp(1), Color.rgb(91, 74, 48))
            }
            elevation = dp(4).toFloat()
            setPadding(dp(15), dp(12), dp(12), dp(12))
            isClickable = true
            isFocusable = true
            setOnClickListener { launchTile(tile) }
            tag = tile.id
            setOnLongClickListener {
                showTileEditor(tile.id)
                true
            }
            setOnDragListener { target, event ->
                when (event.action) {
                    DragEvent.ACTION_DRAG_STARTED -> event.clipDescription?.hasMimeType("text/plain") == true
                    DragEvent.ACTION_DRAG_ENTERED -> { target.alpha = 0.65f; true }
                    DragEvent.ACTION_DRAG_EXITED -> { target.alpha = 1f; true }
                    DragEvent.ACTION_DROP -> {
                        target.alpha = 1f
                        val fromId = event.localState as? String ?: event.clipData.getItemAt(0).text?.toString()
                        val toId = target.tag as? String
                        if (!fromId.isNullOrBlank() && !toId.isNullOrBlank() && fromId != toId) {
                            val items = loadTiles()
                            val from = items.indexOfFirst { it.id == fromId }
                            val to = items.indexOfFirst { it.id == toId }
                            if (from >= 0 && to >= 0) {
                                val moved = items.removeAt(from)
                                items.add(to, moved)
                                saveTiles(items)
                                rebuildTileGrid()
                            }
                        }
                        true
                    }
                    DragEvent.ACTION_DRAG_ENDED -> { target.alpha = 1f; true }
                    else -> true
                }
            }
            var swipeStartX = 0f
            var swipeStarted = false
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        swipeStartX = event.x
                        swipeStarted = false
                        false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (kotlin.math.abs(event.x - swipeStartX) > dp(55)) {
                            swipeStarted = true
                            true
                        } else false
                    }
                    MotionEvent.ACTION_UP -> {
                        if (swipeStarted) {
                            showTilePanel(tile.id)
                            true
                        } else false
                    }
                    else -> false
                }
            }
        }
        val iconFrame = FrameLayout(this).apply {
            background = rounded(Color.rgb(37, 35, 29), 11, Color.rgb(93, 76, 45))
        }
        val iconText = label(tile.icon, 25f, gold, true).apply { gravity = Gravity.CENTER }
        iconFrame.addView(iconText, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER))
        if (tile.customIconUri.isNotBlank()) {
            try {
                val iconImage = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageURI(Uri.parse(tile.customIconUri))
                }
                iconFrame.addView(iconImage, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER))
                iconText.visibility = View.GONE
            } catch (_: Exception) { }
        } else if (tile.packageName.isNotBlank()) {
            try {
                val appIcon = packageManager.getApplicationIcon(tile.packageName)
                val iconImage = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setImageDrawable(appIcon)
                }
                iconFrame.removeAllViews()
                iconFrame.addView(iconImage, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER))
            } catch (_: Exception) { }
        }
        card.addView(iconFrame)
        val dragHandle = label("↕", 19f, muted, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(7), 0, dp(5), 0)
            contentDescription = getString(R.string.drag_tile)
            isLongClickable = true
            setOnLongClickListener {
                val clip = ClipData.newPlainText("home_tile", tile.id)
                @Suppress("DEPRECATION")
                startDragAndDrop(clip, View.DragShadowBuilder(card), tile.id, 0)
                true
            }
        }
        card.addView(dragHandle)
        val panelButton = label("⋯", 23f, gold, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(6), 0, dp(4), 0)
            contentDescription = getString(R.string.edit_tile)
            isClickable = true
            setOnClickListener { showTileEditor(tile.id) }
        }
        card.addView(panelButton)
        val textColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, 0, 0)
            addView(label(tile.title, 15f, Color.WHITE, true))
            addView(label(if (tile.appLabel.isBlank()) getString(R.string.tap_to_assign) else tile.appLabel,
                9f, muted, false).apply { setPadding(0, dp(4), 0, 0) })
        }
        card.addView(textColumn, LinearLayout.LayoutParams(0, -2, 1f))
        card.layoutParams = LinearLayout.LayoutParams(0, dp(104), 1f).apply {
            setMargins(dp(7), dp(7), dp(7), dp(7))
        }
        return card
    }

    private fun launchTile(tile: HomeTile) {
        if (tile.packageName.isBlank() || tile.className.isBlank()) {
            showTileEditor(tile.id)
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(tile.packageName, tile.className))
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.app_not_found), Toast.LENGTH_SHORT).show()
        }
    }

    private fun addTile() {
        val tiles = loadTiles()
        if (tiles.size >= 8) {
            toast(getString(R.string.tile_limit))
            return
        }
        val id = "custom_" + System.currentTimeMillis().toString()
        tiles.add(HomeTile(id, getString(R.string.new_tile)))
        saveTiles(tiles)
        rebuildTileGrid()
        showTileEditor(id)
    }

    private fun showHomeEditor() {
        val options = arrayOf(
            getString(R.string.add_tile),
            getString(R.string.reset_tiles),
            getString(R.string.edit_hint)
        )
        AlertDialog.Builder(this).setTitle(getString(R.string.home_customization))
            .setItems(options) { _, which ->
                when (which) {
                    0 -> addTile()
                    1 -> AlertDialog.Builder(this).setMessage(getString(R.string.reset_tiles_confirm))
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(android.R.string.ok) { _, _ ->
                            prefs.edit().remove("home_tiles").remove("tile_panels").apply()
                            rebuildTileGrid()
                        }.show()
                    else -> toast(getString(R.string.long_press_tile_hint))
                }
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun showTileEditor(id: String) {
        editingTileId = id
        val tile = loadTiles().firstOrNull { it.id == id } ?: return
        val options = arrayOf(
            getString(R.string.assign_application),
            getString(R.string.configure_tile_panel),
            getString(R.string.rename_tile),
            getString(R.string.change_tile_icon),
            getString(R.string.move_tile_up),
            getString(R.string.move_tile_down),
            getString(R.string.remove_tile)
        )
        AlertDialog.Builder(this).setTitle(tile.title).setItems(options) { _, which ->
            when (which) {
                0 -> chooseApplication(id)
                1 -> configureTilePanel(id)
                2 -> renameTile(id)
                3 -> chooseTileIcon(id)
                4 -> moveTile(id, -1)
                5 -> moveTile(id, 1)
                6 -> removeTile(id)
            }
        }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun readTilePanels() {
        tilePanels.clear()
        try {
            val json = JSONObject(prefs.getString("tile_panels", "{}") ?: "{}")
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val array = json.optJSONArray(key) ?: JSONArray()
                tilePanels[key] = MutableList(array.length()) { i -> array.getString(i) }
            }
        } catch (_: Exception) { tilePanels.clear() }
    }

    private fun saveTilePanels() {
        val json = JSONObject()
        tilePanels.forEach { (id, packages) ->
            json.put(id, JSONArray().apply { packages.forEach { put(it) } })
        }
        prefs.edit().putString("tile_panels", json.toString()).apply()
    }

    private fun configureTilePanel(id: String) {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.getDefault()) }
        if (apps.isEmpty()) { toast(getString(R.string.no_apps_found)); return }
        readTilePanels()
        val selected = tilePanels[id]?.toMutableSet() ?: mutableSetOf()
        val labels = apps.map { it.loadLabel(packageManager).toString() }.toTypedArray()
        val checked = BooleanArray(apps.size) { apps[it].activityInfo.packageName in selected }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.configure_tile_panel))
            .setMultiChoiceItems(labels, checked) { dialog, which, isChecked ->
                val pkg = apps[which].activityInfo.packageName
                if (isChecked && selected.size >= 23) {
                    (dialog as AlertDialog).listView.setItemChecked(which, false)
                    toast(getString(R.string.panel_limit))
                } else if (isChecked) selected.add(pkg) else selected.remove(pkg)
            }
            .setPositiveButton(android.R.string.ok) { _, _ ->
                tilePanels[id] = selected.toMutableList()
                saveTilePanels()
                toast(getString(R.string.panel_saved))
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showTilePanel(id: String) {
        readTilePanels()
        val packages = tilePanels[id].orEmpty()
        if (packages.isEmpty()) {
            toast(getString(R.string.panel_empty_hint))
            showTileEditor(id)
            return
        }
        val entries = packages.mapNotNull { pkg ->
            try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() to pkg }
            catch (_: Exception) { null }
        }
        if (entries.isEmpty()) { toast(getString(R.string.panel_empty_hint)); return }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.additional_apps))
            .setItems(entries.map { it.first }.toTypedArray()) { _, which ->
                packageManager.getLaunchIntentForPackage(entries[which].second)?.let { startActivity(it) }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun chooseApplication(id: String) {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.getDefault()) }
        if (apps.isEmpty()) {
            toast(getString(R.string.no_apps_found))
            return
        }
        val labels = apps.map { it.loadLabel(packageManager).toString() }.toTypedArray()
        AlertDialog.Builder(this).setTitle(getString(R.string.choose_application))
            .setItems(labels) { _, which ->
                val info = apps[which].activityInfo
                val tiles = loadTiles()
                val tile = tiles.firstOrNull { it.id == id } ?: return@setItems
                tile.packageName = info.packageName
                tile.className = info.name
                tile.appLabel = info.loadLabel(packageManager).toString()
                if (tile.title == getString(R.string.new_tile) || tile.title == getString(R.string.applications)) {
                    tile.title = tile.appLabel
                }
                tile.customIconUri = ""
                saveTiles(tiles)
                rebuildTileGrid()
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun renameTile(id: String) {
        val tile = loadTiles().firstOrNull { it.id == id } ?: return
        val input = EditText(this).apply {
            setSingleLine(true)
            setText(tile.title)
            setSelection(text.length)
        }
        AlertDialog.Builder(this).setTitle(getString(R.string.rename_tile))
            .setView(input)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    val tiles = loadTiles()
                    tiles.firstOrNull { it.id == id }?.title = name
                    saveTiles(tiles)
                    rebuildTileGrid()
                }
            }.show()
    }

    private fun chooseTileIcon(id: String) {
        val labels = iconChoices.toMutableList().apply { add(getString(R.string.upload_icon)) }
        AlertDialog.Builder(this).setTitle(getString(R.string.change_tile_icon))
            .setItems(labels.toTypedArray()) { _, which ->
                if (which == iconChoices.size) {
                    editingTileId = id
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "image/*"
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                    }
                    try { startActivityForResult(intent, chooseTileIconRequest) }
                    catch (_: Exception) { toast(getString(R.string.logo_picker_unavailable)) }
                } else {
                    val tiles = loadTiles()
                    tiles.firstOrNull { it.id == id }?.apply {
                        icon = iconChoices[which]
                        customIconUri = ""
                    }
                    saveTiles(tiles)
                    rebuildTileGrid()
                }
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun moveTile(id: String, delta: Int) {
        val tiles = loadTiles()
        val index = tiles.indexOfFirst { it.id == id }
        val target = index + delta
        if (index < 0 || target !in tiles.indices) return
        val item = tiles.removeAt(index)
        tiles.add(target, item)
        saveTiles(tiles)
        rebuildTileGrid()
    }

    private fun removeTile(id: String) {
        val tiles = loadTiles()
        if (tiles.size <= 1) {
            toast(getString(R.string.keep_one_tile))
            return
        }
        tiles.removeAll { it.id == id }
        saveTiles(tiles)
        rebuildTileGrid()
    }

    private fun showBrandPicker() {
        val catalog = try {
            JSONObject(assets.open("brands.json").bufferedReader().use { it.readText() })
        } catch (_: Exception) {
            toast(getString(R.string.logo_catalog_error))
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
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { adapter.filter.filter(s) }
            override fun afterTextChanged(s: Editable?) {}
        })
        lateinit var dialog: AlertDialog
        dialog = AlertDialog.Builder(this).setTitle(getString(R.string.choose_car_brand))
            .setView(content)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(getString(R.string.custom_logo)) { _, _ -> openCustomLogo() }
            .setPositiveButton(getString(R.string.no_logo)) { _, _ ->
                prefs.edit().remove("car_brand_name").remove("car_brand_file").remove("custom_logo_uri").apply()
                renderHome()
            }.create()
        list.setOnItemClickListener { _, _, position, _ ->
            val brand = adapter.getItem(position) ?: return@setOnItemClickListener
            prefs.edit().putString("car_brand_name", brand).putString("car_brand_file", catalog.getString(brand))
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
        catch (_: Exception) { toast(getString(R.string.logo_picker_unavailable)) }
    }

    @Deprecated("Legacy document picker callback retained for Android 8 compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
        if (requestCode == chooseLogoRequest) {
            prefs.edit().putString("custom_logo_uri", uri.toString())
                .putString("car_brand_name", getString(R.string.custom_logo)).remove("car_brand_file").apply()
            renderHome()
        } else if (requestCode == chooseTileIconRequest) {
            val id = editingTileId ?: return
            val tiles = loadTiles()
            tiles.firstOrNull { it.id == id }?.customIconUri = uri.toString()
            saveTiles(tiles)
            rebuildTileGrid()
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
        fallback.text = if (brandName.isBlank()) getString(R.string.tap_to_choose_brand) else brandName.uppercase(Locale.getDefault())
        if (customUri.isNullOrBlank() && filename.isNullOrBlank()) return
        io.execute {
            try {
                val bitmap = if (!customUri.isNullOrBlank()) {
                    contentResolver.openInputStream(Uri.parse(customUri)).use { input -> BitmapFactory.decodeStream(input) }
                } else {
                    val cache = File(cacheDir, "brand_" + filename!!.replace(Regex("[^A-Za-z0-9]"), "_") + ".png")
                    if (cache.exists()) BitmapFactory.decodeFile(cache.absolutePath) else {
                        val connection = (URL("https://cdn.jsdelivr.net/gh/vehiclespecs/brand-logos@main/" + filename)
                            .openConnection() as HttpURLConnection).apply { connectTimeout = 9000; readTimeout = 12000 }
                        try {
                            connection.inputStream.use { stream ->
                                val bytes = stream.readBytes()
                                val decoded = if (filename.endsWith(".svg", true)) {
                                    val svg = SVG.getFromString(String(bytes, Charsets.UTF_8))
                                    val picture = svg.renderToPicture(256, 256)
                                    Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).also { bmp -> Canvas(bmp).drawPicture(picture) }
                                } else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                decoded?.let { bmp -> cache.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) } }
                                decoded
                            }
                        } finally { connection.disconnect() }
                    }
                }
                mainHandler.post {
                    if (!isFinishing && bitmap != null) {
                        image.setImageBitmap(bitmap)
                        fallback.visibility = View.GONE
                    } else if (bitmap == null) fallback.text = brandName.uppercase(Locale.getDefault())
                }
            } catch (_: Exception) {
                mainHandler.post { fallback.text = brandName.uppercase(Locale.getDefault()) }
            }
        }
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
        layoutParams = LinearLayout.LayoutParams(-2, dp(38)).apply { setMargins(dp(3), 0, dp(3), 0) }
    }

    private fun actionText(value: String, color: Int, action: () -> Unit) = TextView(this).apply {
        text = value
        textSize = 11f
        setTextColor(color)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setPadding(dp(9), dp(9), dp(9), dp(9))
        isClickable = true
        setOnClickListener { action() }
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

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
