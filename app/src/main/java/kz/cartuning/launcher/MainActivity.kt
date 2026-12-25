package kz.cartuning.launcher

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.ActivityManager
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.ClipData
import android.content.pm.ResolveInfo
import android.content.res.Configuration
import android.location.Location
import android.location.GnssStatus
import android.location.LocationListener
import android.location.LocationManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.net.wifi.WifiManager
import android.media.AudioManager
import android.os.Bundle
import android.os.Build
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Chronometer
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
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import com.caverock.androidsvg.SVG
import org.json.JSONArray
import org.json.JSONObject

import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("launcher_prefs", MODE_PRIVATE) }
    private val gold = Color.rgb(255, 36, 64)
    private val panel = Color.rgb(25, 28, 33)
    private val muted = Color.rgb(164, 169, 178)
    private val io = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var logoView: ImageView? = null
    private var vehicleLayerView: ImageView? = null
    private var vehicleImageLoadToken = 0
    private var backgroundImageLayerView: ImageView? = null
    private var backgroundImageLoadToken = 0
    private var renderedDayAppearance: Boolean? = null
    private val parkingPermissionRequestCode = 4106
    private val voicePermissionRequestCode = 4107
    private var voiceModelManager: VoiceModelManager? = null
    private var voiceSpeechService: SpeechService? = null
    private var voiceRecognizer: Recognizer? = null
    private var voiceDialog: AlertDialog? = null
    private var voiceDownloadDialog: AlertDialog? = null
    private var voiceStatusLabel: TextView? = null
    private var voiceTranscriptLabel: TextView? = null
    private var pendingVoiceLanguage: VoiceLanguage? = null
    private var voiceCommandHandled = false
    private var parkingLocationListener: LocationListener? = null
    private var gpsStatusMonitor: GpsStatusMonitor? = null
    private var gpsStatusView: TextView? = null
    private var weatherStatusView: TextView? = null
    private var weatherRequestToken = 0
    private var parkingTimerView: Chronometer? = null
    private val gpsPermissionRequestCode = 4108
    private var parkingLocationTimeout: Runnable? = null
    private var mediaObserver: MediaSessionObserver? = null
    private var mediaTitleView: TextView? = null
    private var mediaArtistView: TextView? = null
    private var mediaArtworkView: ImageView? = null
    private var mediaPlayPauseView: TextView? = null
    private var mediaPreviousView: TextView? = null
    private var mediaNextView: TextView? = null
    private var mediaProgressView: ProgressBar? = null
    private var mediaPreferredPlayerView: TextView? = null
    private var logoFallback: TextView? = null
    private var tileContainer: LinearLayout? = null
    private var navigationHudContainer: LinearLayout? = null
    private val chooseLogoRequest = 4102
    private val chooseTileIconRequest = 4103
    private val chooseVehicleImageRequest = 4104
    private val chooseBackgroundImageRequest = 4105
    private var editingTileId: String? = null
    private var pendingNewTileId: String? = null
    private val tilePanels = mutableMapOf<String, MutableList<String>>()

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

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(NavigationNotificationListener.ACTION_NAVIGATION_HUD_UPDATED)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(navigationHudReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(navigationHudReceiver, filter)
        }
    }

    override fun onPause() {
        stopGpsStatusMonitoring()
        super.onPause()
    }

    override fun onStop() {
        parkingTimerView?.stop()
        parkingTimerView = null
        unregisterReceiver(navigationHudReceiver)
        cancelParkingLocationRequest()
        pendingVoiceLanguage = null
        voiceModelManager?.cancelDownload()
        voiceDownloadDialog?.dismiss()
        voiceDownloadDialog = null
        voiceDialog?.dismiss()
        stopVoiceRecognition()
        voiceModelManager?.close()
        voiceModelManager = null
        mediaObserver?.release()
        mediaObserver = null
        super.onStop()
    }

    private val navigationHudReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshNavigationHud()
        }
    }

    override fun onResume() {
        super.onResume()
        if (renderedDayAppearance != null && renderedDayAppearance != isDayAppearance()) {
            renderHome()
        }
        refreshNavigationHud()
        parkingTimerView?.start()
        startGpsStatusMonitoring()
        refreshWeatherStatus()
        if (mediaObserver == null) {
            mediaObserver = MediaSessionObserver(this) { snapshot, artwork ->
                runOnUiThread { updateMediaWidget(snapshot, artwork) }
            }
        }
        mediaObserver?.refresh(preferredMusicPackage())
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

    private fun defaultTiles() = mutableListOf(
        HomeTile("radio", getString(R.string.radio), icon = "◉"),
        HomeTile("nav", getString(R.string.navigation), icon = "⌖"),
        HomeTile("music", getString(R.string.music), icon = "♫"),
        HomeTile("antiradar", getString(R.string.anti_radar), icon = "⚠"),
        HomeTile("youtube", getString(R.string.youtube), icon = "▶"),
        HomeTile("apps", getString(R.string.applications), icon = "▦")
    )

    private fun loadTiles(): MutableList<HomeTile> {
        val profileId = activeDashboardProfileId()
        val profileKey = DashboardProfiles.tilesKey(profileId)
        val profileRaw = prefs.getString(profileKey, null)
        val legacyRaw = if (profileId == DashboardProfiles.CITY) prefs.getString("home_tiles", null) else null
        val raw = profileRaw ?: legacyRaw
        if (raw.isNullOrBlank()) return defaultTiles()
        if (profileRaw == null && profileId == DashboardProfiles.CITY) {
            prefs.edit().putString(profileKey, raw).apply()
        }
        return try {
            val array = JSONArray(raw)
            val parsed = mutableListOf<HomeTile>()
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                parsed.add(HomeTile(
                    item.optString("id", "tile_$index"),
                    item.optString("title", getString(R.string.applications)),
                    item.optString("packageName"),
                    item.optString("className"),
                    item.optString("appLabel"),
                    item.optString("icon", "▦"),
                    item.optString("customIconUri")
                ))
            }
            val normalized = HomeTileRules.normalize(parsed, defaultTiles())
            // Upgrade older saved dashboards without discarding user-assigned tiles.
            val legacyPhone = normalized.firstOrNull { it.id == "phone" }
            val untouchedLegacyDefaults = legacyPhone != null && legacyPhone.packageName.isBlank() &&
                legacyPhone.title == getString(R.string.phone) &&
                normalized.map { it.id }.toSet() == setOf("nav", "music", "phone", "apps")
            if (untouchedLegacyDefaults) {
                normalized.clear()
                normalized.addAll(defaultTiles())
            }
            val presentIds = normalized.map { it.id }.toSet()
            val missingCoreTiles = defaultTiles().filter { it.id !in presentIds }
            if (normalized.size + missingCoreTiles.size <= HomeTileRules.MAX_TILES && missingCoreTiles.isNotEmpty()) {
                normalized.addAll(missingCoreTiles)
                saveTiles(normalized)
            }
            normalized
        } catch (_: Exception) {
            defaultTiles()
        }
    }

    private fun saveTiles(tiles: List<HomeTile>) {
        val safeTiles = HomeTileRules.normalize(tiles, defaultTiles())
        val array = JSONArray()
        safeTiles.forEach { tile ->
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
        val serialized = array.toString()
        val editor = prefs.edit().putString(DashboardProfiles.tilesKey(activeDashboardProfileId()), serialized)
        if (activeDashboardProfileId() == DashboardProfiles.CITY) editor.putString("home_tiles", serialized)
        editor.apply()
    }

    private fun renderHome() {
        parkingTimerView?.stop()
        parkingTimerView = null
        renderedDayAppearance = isDayAppearance()
        mediaTitleView = null
        mediaArtistView = null
        mediaArtworkView = null
        mediaPlayPauseView = null
        mediaPreviousView = null
        mediaNextView = null
        mediaProgressView = null
        mediaPreferredPlayerView = null
        dashboardMode = prefs.getString("dashboard_mode", dashboardMode) ?: "home"
        val compactDashboard = DashboardLayoutRules.isCompact(dashboardWidthDp, dashboardHeightDp)
        val root = FrameLayout(this).apply {
            background = createDashboardBackground()
        }
        backgroundImageLayerView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            isClickable = false
            isFocusable = false
            visibility = View.GONE
        }
        root.addView(backgroundImageLayerView, FrameLayout.LayoutParams(-1, -1))
        val backgroundOverlay = View(this).apply {
            setBackgroundColor(Color.argb(ThemeModeRules.overlayAlpha(
                prefs.getString("theme_mode", ThemeModeRules.AUTO),
                java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            ), 0, 0, 0))
            isClickable = false
            isFocusable = false
        }
        root.addView(backgroundOverlay, FrameLayout.LayoutParams(-1, -1))
        // Keep the vehicle as an independent transparent foreground layer.
        // It stays hidden until an exact, verified vehicle asset is selected.
        vehicleLayerView = ImageView(this).apply {
            contentDescription = getString(R.string.vehicle_layer_description)
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            isClickable = false
            isFocusable = false
            visibility = View.GONE
        }
        root.addView(vehicleLayerView, FrameLayout.LayoutParams(
            -1, (resources.displayMetrics.heightPixels * 0.46f).toInt(),
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ))

        val dashboardContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(if (compactDashboard) 10 else 14), dp(if (compactDashboard) 6 else 10),
                dp(if (compactDashboard) 10 else 14), dp(if (compactDashboard) 6 else 8))
        }
        root.addView(dashboardContent, FrameLayout.LayoutParams(-1, -1))
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        // Navigation is integrated into the dashboard header; no oversized left rail.
        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(dp(if (compactDashboard) 10 else 16), dp(2),
                dp(if (compactDashboard) 10 else 16), dp(2))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brandText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(label("CAR TUNING KZ", 21f, Color.WHITE, true))
            addView(label(getString(R.string.brand_subtitle), 9f, gold, true))
        }
        header.addView(brandText, LinearLayout.LayoutParams(0, -2, 1f))
        val profileLabel = dashboardProfileLabel(activeDashboardProfileId())
        header.addView(actionText("$profileLabel ▾", muted) { chooseDashboardProfile() }.apply {
            textSize = 9f
            maxWidth = dp(96)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        header.addView(actionText(vehicleSummary(), gold) { showVehicleGarage() }.apply {
            maxWidth = dp(150)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        header.addView(actionText("🎙", gold) { showVoiceLanguagePicker() }.apply {
            contentDescription = getString(R.string.voice_assistant)
            minWidth = dp(42)
            gravity = Gravity.CENTER
        })
        dashboardContent.addView(header, LinearLayout.LayoutParams(-1, dp(if (compactDashboard) 42 else 52)).apply {
            setMargins(dp(2), 0, dp(2), dp(if (compactDashboard) 5 else 8))
        })
        val widget = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            background = rounded(Color.argb(185, 12, 15, 20), 15, Color.rgb(74, 82, 91))
            setPadding(dp(if (compactDashboard) 8 else 12), dp(if (compactDashboard) 6 else 10),
                dp(if (compactDashboard) 8 else 12), dp(if (compactDashboard) 6 else 10))
            setOnLongClickListener {
                showCenterWidgetPicker()
                true
            }
        }
        val modeTitle = when (dashboardMode) {
            "nav" -> getString(R.string.navigation)
            "music" -> getString(R.string.music)
            "phone" -> getString(R.string.phone)
            "apps" -> getString(R.string.applications)
            "settings" -> getString(R.string.settings)
            else -> getString(R.string.home)
        }
        widget.addView(label(modeTitle.uppercase(Locale.getDefault()), 11f, gold, true))
        if (dashboardMode == "home") {
            // Keep the identity element visually independent from the wider dashboard
            // content: a true square tile reads cleanly on landscape head units.
            val identitySize = dp(if (compactDashboard) 132 else 156)
            val identityCard = FrameLayout(this).apply {
                background = rounded(Color.rgb(10, 13, 18), 16, Color.rgb(255, 36, 64))
                setOnLongClickListener { showCenterWidgetPicker(); true }
            }
            if (prefs.getString("home_center_widget", "brand") == "brand") {
                val logoContainer = FrameLayout(this)
                val logoImage = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = getString(R.string.choose_car_brand)
                    isClickable = true
                    setOnClickListener { showBrandPicker() }
                    setOnLongClickListener { showCenterWidgetPicker(); true }
                }
                val logoText = label(getString(R.string.tap_to_choose_brand), 13f, muted, true).apply {
                    gravity = Gravity.CENTER
                    isClickable = true
                    setOnClickListener { showBrandPicker() }
                    setOnLongClickListener { showCenterWidgetPicker(); true }
                }
                logoView = logoImage
                logoFallback = logoText
                logoContainer.addView(logoImage, FrameLayout.LayoutParams(-1, -1))
                logoContainer.addView(logoText, FrameLayout.LayoutParams(-1, -1))
                identityCard.addView(logoContainer, FrameLayout.LayoutParams(-1, -1))
            } else {
                logoView = null
                logoFallback = null
                val clockContent = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                }
                clockContent.addView(TextClock(this).apply {
                    format12Hour = "HH:mm"
                    format24Hour = "HH:mm"
                    textSize = if (compactDashboard) 43f else 51f
                    setTextColor(Color.WHITE)
                    typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                    setOnLongClickListener { showCenterWidgetPicker(); true }
                }, LinearLayout.LayoutParams(-1, -2))
                clockContent.addView(label(
                    SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()),
                    11f, muted, false
                ).apply { gravity = Gravity.CENTER })
                identityCard.addView(clockContent, FrameLayout.LayoutParams(-1, -1))
            }
            widget.addView(identityCard, LinearLayout.LayoutParams(identitySize, identitySize).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                setMargins(0, dp(8), 0, dp(4))
            })
            if (isMediaWidgetVisible()) {
                widget.addView(createMediaWidget(compactDashboard), LinearLayout.LayoutParams(-1, -2).apply {
                    setMargins(dp(4), dp(7), dp(4), dp(3))
                })
            }
            widget.addView(label(getString(R.string.system_ready), 10f, Color.rgb(115, 190, 140), true).apply {
                setPadding(0, dp(7), 0, dp(7))
            })
            widget.addView(label(
                vehicleSummary().takeIf { it != getString(R.string.my_vehicle) }?.let { getString(R.string.vehicle_label, it) }
                    ?: getString(R.string.home_hint),
                10f, muted, true
            ).apply { gravity = Gravity.CENTER })
            widget.addView(createNavigationHudView(), LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(dp(4), dp(6), dp(4), 0)
            })
            widget.addView(createGpsStatusView(), LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(dp(4), dp(5), dp(4), 0)
            })
            widget.addView(createWeatherStatusView(), LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(dp(4), dp(5), dp(4), 0)
            })
            createParkingMarkerView()?.let { parkingView ->
                widget.addView(parkingView, LinearLayout.LayoutParams(-1, -2).apply {
                    setMargins(dp(4), dp(5), dp(4), 0)
                })
            }
            val actionRows = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(if (compactDashboard) 2 else 6), 0, 0)
            }
            fun actionRow(left: View, right: View) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                }
                val cardHeight = dp(if (compactDashboard) 50 else 64)
                row.addView(left, LinearLayout.LayoutParams(0, cardHeight, 1f).apply {
                    setMargins(dp(4), dp(3), dp(4), dp(3))
                })
                row.addView(right, LinearLayout.LayoutParams(0, cardHeight, 1f).apply {
                    setMargins(dp(4), dp(3), dp(4), dp(3))
                })
                actionRows.addView(row)
            }
            actionRow(
                dashboardActionCard("◉", getString(R.string.radio), getString(R.string.radio_hint), {
                    chooseCategoryApp("radio", listOf("radio", "радио", "fm", "dab", "tuner"), getString(R.string.radio))
                }, {
                    launchPrimaryCategoryApp("radio", listOf("radio", "радио", "fm", "dab", "tuner"), getString(R.string.radio))
                }),
                dashboardActionCard("⌖", getString(R.string.navigation), getString(R.string.navigation_hint), {
                    chooseCategoryApp("navigation", listOf("яндекс", "yandex", "maps", "карты", "2gis", "навиг", "navitel", "waze"), getString(R.string.open_navigation))
                }, {
                    launchPrimaryCategoryApp("navigation", listOf("яндекс", "yandex", "maps", "карты", "2gis", "навиг", "navitel", "waze"), getString(R.string.open_navigation))
                })
            )
            actionRow(
                dashboardActionCard("♫", getString(R.string.music), getString(R.string.music_hint), {
                    chooseCategoryApp("music", listOf("music", "музык", "poweramp", "spotify", "aimp", "vlc", "stellio", "yandex"), getString(R.string.music))
                }, {
                    openPreferredMusicPlayer()
                }),
                dashboardActionCard("◈", getString(R.string.anti_radar), getString(R.string.anti_radar_hint), {
                    chooseCategoryApp("anti_radar", listOf("антирадар", "анти радар", "radar", "speedcam", "стрелка", "камер", "detector"), getString(R.string.anti_radar))
                }, {
                    launchPrimaryCategoryApp("anti_radar", listOf("антирадар", "анти радар", "radar", "speedcam", "стрелка", "камер", "detector"), getString(R.string.anti_radar))
                })
            )
            actionRow(
                dashboardActionCard("▶", getString(R.string.youtube), getString(R.string.youtube_hint), {
                    chooseCategoryApp("youtube", listOf("youtube", "ютуб", "vanced", "revanced", "smart tube", "newpipe"), getString(R.string.youtube))
                }, {
                    launchPrimaryCategoryApp("youtube", listOf("youtube", "ютуб", "vanced", "revanced", "smart tube", "newpipe"), getString(R.string.youtube))
                }),
                dashboardActionCard("▦", getString(R.string.applications), getString(R.string.apps_hint), {
                    showAppDrawer()
                }, {
                    showTilePanel("apps")
                })
            )
            widget.addView(actionRows, LinearLayout.LayoutParams(-1, -2))
            val statusStrip = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(Color.rgb(12, 14, 17), 12, Color.rgb(70, 54, 39))
                setPadding(dp(10), dp(if (compactDashboard) 6 else 8),
                    dp(10), dp(if (compactDashboard) 6 else 8))
            }
            val audio = getSystemService(AUDIO_SERVICE) as AudioManager
            val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val currentVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            statusStrip.addView(label("♫  $currentVolume / $maxVolume", 11f, Color.WHITE, true),
                LinearLayout.LayoutParams(0, -2, 1f))
            statusStrip.addView(actionText("−", gold) { adjustVolume(-1) })
            statusStrip.addView(actionText("＋", gold) { adjustVolume(1) })
            statusStrip.addView(actionText("⚙", Color.WHITE) { setDashboardMode("settings") })
            widget.addView(statusStrip, LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(dp(4), dp(10), dp(4), 0)
            })
        } else {
            val description = when (dashboardMode) {
                "nav" -> getString(R.string.navigation_hint)
                "music" -> getString(R.string.music_hint)
                "phone" -> getString(R.string.phone_hint)
                "apps" -> getString(R.string.apps_hint)
                else -> getString(R.string.edit_hint)
            }
            widget.addView(label(description, 15f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(10), 0, dp(12))
            })
            val modeRows = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            fun addModeRow(left: View, right: View? = null) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                }
                row.addView(left, LinearLayout.LayoutParams(0, dp(if (compactDashboard) 80 else 92), 1f).apply {
                    setMargins(dp(5), dp(5), dp(5), dp(5))
                })
                if (right != null) {
                    row.addView(right, LinearLayout.LayoutParams(0, dp(if (compactDashboard) 80 else 92), 1f).apply {
                        setMargins(dp(5), dp(5), dp(5), dp(5))
                    })
                }
                modeRows.addView(row, LinearLayout.LayoutParams(-1, -2))
            }
            when (dashboardMode) {
                "nav" -> {
                    addModeRow(
                        dashboardActionCard("⌖", getString(R.string.nav_yandex), getString(R.string.nav_yandex_hint)) {
                            launchMatchingApp(listOf("яндекс навигатор", "yandexnavi", "yandex navigator"), getString(R.string.choose_navigation_app))
                        },
                        dashboardActionCard("◈", getString(R.string.maps_2gis), getString(R.string.maps_2gis_hint)) {
                            launchMatchingApp(listOf("2gis", "2гис"), getString(R.string.choose_maps_app))
                        }
                    )
                    addModeRow(
                        dashboardActionCard("◎", getString(R.string.google_maps), getString(R.string.google_maps_hint)) {
                            launchMatchingApp(listOf("google maps", "maps"), getString(R.string.choose_maps_app))
                        },
                        dashboardActionCard("＋", getString(R.string.open_navigation), getString(R.string.choose_other_nav)) {
                            launchMatchingApp(listOf("яндекс", "yandex", "maps", "карты", "2gis", "навиг"), getString(R.string.open_navigation))
                        }
                    )
                }
                "music" -> {
                    // The dedicated Music screen always exposes transport controls,
                    // even when the compact home-screen widget is hidden by profile settings.
                    modeRows.addView(createMediaWidget(compactDashboard),
                        LinearLayout.LayoutParams(-1, -2).apply {
                            setMargins(dp(5), dp(6), dp(5), dp(10))
                        })
                    addModeRow(
                        dashboardActionCard("♫", "Poweramp", getString(R.string.poweramp_hint)) {
                            launchMatchingApp(listOf("poweramp"), getString(R.string.choose_player_app))
                        },
                        dashboardActionCard("◉", "Spotify", getString(R.string.spotify_hint)) {
                            launchMatchingApp(listOf("spotify"), getString(R.string.choose_player_app))
                        }
                    )
                    addModeRow(
                        dashboardActionCard("▶", "AIMP / VLC", getString(R.string.local_music_hint)) {
                            launchMatchingApp(listOf("aimp", "vlc", "stellio"), getString(R.string.choose_player_app))
                        },
                        dashboardActionCard("＋", getString(R.string.choose_music_app), getString(R.string.choose_other_music)) {
                            launchMatchingApp(listOf("music", "музык", "poweramp", "spotify", "aimp", "vlc", "stellio", "радио"), getString(R.string.choose_music_app))
                        }
                    )
                }
                "phone" -> {
                    addModeRow(
                        dashboardActionCard("☎", getString(R.string.open_phone), getString(R.string.phone_dialer_hint)) { openPhone() },
                        dashboardActionCard("ᛒ", getString(R.string.bluetooth), getString(R.string.bluetooth_connect_hint)) { openBluetoothSettings() }
                    )
                    addModeRow(
                        dashboardActionCard("🎙", getString(R.string.voice_assistant), getString(R.string.voice_control_hint)) { launchVoiceAssistant() },
                        dashboardActionCard("▦", getString(R.string.applications), getString(R.string.communication_apps_hint)) { showAppDrawer() }
                    )
                }
                "apps" -> {
                    val count = packageManager.queryIntentActivities(
                        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
                    ).map { it.activityInfo.packageName }.filter { it != packageName }.distinct().size
                    widget.addView(label(getString(R.string.installed_apps_count, count), 11f, muted, true))
                    addModeRow(
                        dashboardActionCard("▦", getString(R.string.applications), getString(R.string.open_full_app_list)) { showAppDrawer() }
                    )
                }
                else -> {
                    addModeRow(
                        dashboardActionCard("🚘", getString(R.string.my_vehicle), getString(R.string.vehicle_garage_hint)) { showVehicleGarage() },
                        dashboardActionCard("◉", getString(R.string.choose_car_brand), getString(R.string.car_logo_home_hint)) { showBrandPicker() }
                    )
                    addModeRow(
                        dashboardActionCard("文", getString(R.string.language), getString(R.string.language_ru_kk)) { showLanguageDialog() },
                        dashboardActionCard("▦", getString(R.string.edit_home), getString(R.string.tile_apps_hint)) { showHomeEditor() }
                    )
                    addModeRow(
                        dashboardActionCard("◈", getString(R.string.dashboard_profile), getString(R.string.dashboard_profile_hint)) { chooseDashboardProfile() },
                        dashboardActionCard("♫", getString(R.string.profile_media_widget),
                            if (isMediaWidgetVisible()) getString(R.string.profile_widget_visible) else getString(R.string.profile_widget_hidden)
                        ) { toggleMediaWidgetVisibility() }
                    )
                    addModeRow(
                        dashboardActionCard("⚡", getString(R.string.quick_actions), getString(R.string.quick_actions_hint)) { showQuickActions() },
                        dashboardActionCard("◉", getString(R.string.diagnostics), getString(R.string.diagnostics_hint)) { showDiagnostics() }
                    )
                    addModeRow(
                        dashboardActionCard("▧", getString(R.string.dashboard_background), getString(R.string.dashboard_background_hint)) { showBackgroundOptions() },
                        dashboardActionCard("☼", getString(R.string.theme_mode), themeModeSummary()) { showThemeModePicker() }
                    )
                    addModeRow(
                        dashboardActionCard("P", getString(R.string.parking_marker), getString(R.string.parking_marker_hint)) { showParkingOptions() },
                        dashboardActionCard("↱", getString(R.string.nav_hud_title), getString(R.string.nav_hud_setup_hint)) { openNavigationHudSettings() }
                    )
                    addModeRow(
                        dashboardActionCard("ᛒ", getString(R.string.bluetooth), getString(R.string.bluetooth_devices_hint)) { openBluetoothSettings() },
                        dashboardActionCard("⌂", getString(R.string.home), getString(R.string.return_home)) { setDashboardMode("home") }
                    )


                }
            }
            widget.addView(modeRows, LinearLayout.LayoutParams(-1, -2))
        }
        val widgetScroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(widget, FrameLayout.LayoutParams(-1, -2))
        }
        center.addView(widgetScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        main.addView(center, LinearLayout.LayoutParams(-1, -1, 1f))


        dashboardContent.addView(main, LinearLayout.LayoutParams(-1, 0, 1f))


        setContentView(root)
        startGpsStatusMonitoring()
        loadSelectedLogo()
        loadSelectedBackgroundImage()
        // Re-publish the active session after the new screen has created its views.
        // This keeps metadata and button enabled states in sync when switching tabs.
        mediaObserver?.refresh(preferredMusicPackage())
        applyImmersive()
    }

    private fun hasNotificationListenerAccess(): Boolean {
        val enabled = android.provider.Settings.Secure.getString(
            contentResolver, "enabled_notification_listeners"
        ).orEmpty()
        return enabled.split(':').any { it.contains(packageName) }
    }

    private fun openMediaAccessSettings() {
        val settingsIntent = Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        try {
            if (settingsIntent.resolveActivity(packageManager) != null) {
                startActivity(settingsIntent)
            } else {
                showMediaAccessHelp()
            }
        } catch (_: Exception) {
            showMediaAccessHelp()
        }
    }

    private fun showMediaAccessHelp() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.media_access_title))
            .setMessage(getString(R.string.media_access_help))
            .setPositiveButton(getString(R.string.media_open_app_info)) { _, _ ->
                try {
                    startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")))
                } catch (_: Exception) {
                    toast(getString(R.string.media_settings_unavailable))
                }
            }
            .setNeutralButton(getString(R.string.media_open_settings)) { _, _ ->
                try {
                    startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                } catch (_: Exception) {
                    toast(getString(R.string.media_settings_unavailable))
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun createMediaWidget(compact: Boolean): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.argb(218, 12, 15, 19), 14, Color.rgb(65, 91, 93))
            setPadding(dp(8), dp(6), dp(8), dp(5))
            isClickable = true
            isFocusable = true
            // The card itself always opens a player. Notification access is optional
            // for launching music and is requested only from the explicit status hint.
            setOnClickListener {
                val preferredPackage = preferredMusicPackage()
                if (mediaObserver?.hasActiveSession() == true) {
                    mediaObserver?.openPlayer(preferredPackage)
                } else if (preferredPackage != null) {
                    openPreferredMusicPlayer()
                } else {
                    choosePreferredMusicPlayer()
                }
            }
            setOnLongClickListener {
                showMediaAccessHelp()
                true
            }
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        mediaArtworkView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(Color.rgb(35, 41, 46), 8, Color.rgb(83, 92, 99))
            setImageResource(android.R.drawable.ic_media_play)
            contentDescription = getString(R.string.media_artwork)
        }
        row.addView(mediaArtworkView, LinearLayout.LayoutParams(dp(if (compact) 42 else 50), dp(if (compact) 42 else 50)))
        val details = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(4), 0)
        }
        mediaTitleView = label(getString(R.string.media_no_track), if (compact) 10f else 12f, Color.WHITE, true).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        mediaArtistView = label(getString(R.string.media_launch_prompt), 9f, muted, false).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (!hasNotificationListenerAccess()) showMediaAccessHelp()
                else if (mediaObserver?.hasActiveSession() != true) openPreferredMusicPlayer()
            }
        }
        mediaPreferredPlayerView = label("", 8f, gold, true).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 0)
            minHeight = dp(22)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            isClickable = true
            isFocusable = true
            contentDescription = getString(R.string.media_choose_player)
            setOnClickListener { choosePreferredMusicPlayer() }
        }
        details.addView(mediaTitleView)
        details.addView(mediaArtistView)
        details.addView(mediaPreferredPlayerView)
        row.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
        mediaPreviousView = actionText("⏮", muted) { mediaObserver?.skipPrevious() }.apply {
            contentDescription = getString(R.string.media_previous)
        }
        mediaPlayPauseView = actionText("▶", gold) { mediaObserver?.togglePlayback() }.apply {
            contentDescription = getString(R.string.media_play_pause)
        }
        mediaNextView = actionText("⏭", muted) { mediaObserver?.skipNext() }.apply {
            contentDescription = getString(R.string.media_next)
        }
        // Keep transport controls comfortably tappable on a moving vehicle display.
        row.addView(mediaPreviousView, LinearLayout.LayoutParams(dp(48), dp(48)))
        row.addView(mediaPlayPauseView, LinearLayout.LayoutParams(dp(48), dp(48)))
        row.addView(mediaNextView, LinearLayout.LayoutParams(dp(48), dp(48)))
        card.addView(row, LinearLayout.LayoutParams(-1, -2))
        mediaProgressView = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            isIndeterminate = false
        }
        card.addView(mediaProgressView, LinearLayout.LayoutParams(-1, dp(3)).apply {
            setMargins(dp(50), dp(3), dp(2), 0)
        })
        updateMediaWidget(null, null)
        updatePreferredPlayerLabel()
        return card
    }

    private fun updateMediaWidget(snapshot: MediaSessionSnapshot?, artwork: Bitmap?) {
        mediaTitleView?.text = snapshot?.title?.takeIf { it.isNotBlank() } ?: getString(R.string.media_no_track)
        mediaArtistView?.text = if (snapshot == null) {
            if (hasNotificationListenerAccess()) getString(R.string.media_launch_prompt)
            else getString(R.string.media_permission_prompt)
        } else {
            listOfNotNull(
                snapshot.artist?.takeIf { it.isNotBlank() },
                snapshot.album?.takeIf { it.isNotBlank() }
            ).joinToString(" · ").ifBlank { getString(R.string.media_metadata_unavailable) }
        }
        if (artwork != null) mediaArtworkView?.setImageBitmap(artwork)
        else mediaArtworkView?.setImageResource(android.R.drawable.ic_media_play)
        mediaProgressView?.progress = MediaSessionPresentation.progressPercent(snapshot)
        mediaPreviousView?.isEnabled = snapshot?.canSkipPrevious == true
        mediaNextView?.isEnabled = snapshot?.canSkipNext == true
        mediaPlayPauseView?.isEnabled = snapshot?.canPlayPause == true
        mediaPlayPauseView?.text = if (snapshot?.status == MediaPlaybackStatus.PLAYING ||
            snapshot?.status == MediaPlaybackStatus.BUFFERING) "Ⅱ" else "▶"
        val enabledColor = gold
        mediaPreviousView?.setTextColor(if (snapshot?.canSkipPrevious == true) Color.WHITE else muted)
        mediaNextView?.setTextColor(if (snapshot?.canSkipNext == true) Color.WHITE else muted)
        mediaPlayPauseView?.setTextColor(if (snapshot?.canPlayPause == true) enabledColor else muted)
    }


    private fun choosePreferredMusicPlayer() {
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installed = packageManager.queryIntentActivities(launchIntent, 0).mapNotNull { info ->
            val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
            if (packageManager.getLaunchIntentForPackage(packageName) == null) return@mapNotNull null
            MusicPlayerCandidate(packageName, info.loadLabel(packageManager).toString())
        }
        val candidates = MusicPlayerCatalog.filter(installed)
        if (candidates.isEmpty()) {
            toast(getString(R.string.media_no_compatible_players))
            return
        }

        val labels = arrayOf(getString(R.string.media_auto_player)) + candidates.map { it.label }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.media_choose_player))
            .setItems(labels) { _, which ->
                if (which == 0) {
                    savePreferredMusicPackage(null)
                } else {
                    savePreferredMusicPackage(candidates[which - 1].packageName)
                }
                updatePreferredPlayerLabel()
                mediaObserver?.refresh(preferredMusicPackage())
            }
            .show()
    }

    private fun updatePreferredPlayerLabel() {
        val packageName = preferredMusicPackage()
        val playerName = packageName?.let {
            try {
                val appInfo = packageManager.getApplicationInfo(it, 0)
                packageManager.getApplicationLabel(appInfo).toString()
            } catch (_: Exception) {
                savePreferredMusicPackage(null)
                null
            }
        } ?: getString(R.string.media_auto_player)
        mediaPreferredPlayerView?.text = getString(R.string.media_player_choice, playerName)
    }

    private fun createDashboardBackground(): Drawable {
        return try {
            GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 7, 10), Color.rgb(20, 23, 29), Color.rgb(7, 9, 13)))
        } catch (_: Exception) {
            GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(7, 9, 12), Color.rgb(22, 24, 28), Color.rgb(8, 10, 13)))
        }
    }

    private fun dashboardActionCard(
        symbol: String,
        title: String,
        subtitle: String,
        onLongClick: (() -> Unit)? = null,
        onClick: () -> Unit
    ): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(27, 30, 36), Color.rgb(12, 15, 20))).apply {
                cornerRadius = dp(9).toFloat()
                setStroke(dp(1), Color.rgb(120, 32, 48))
            }
            setPadding(dp(10), dp(8), dp(8), dp(8))
            isClickable = true
            isLongClickable = onLongClick != null
            isFocusable = true
            setOnClickListener { onClick() }
            if (onLongClick != null) {
                setOnLongClickListener {
                    onLongClick()
                    true
                }
            }
            addView(label(symbol, 28f, gold, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, dp(10), 0)
            })
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                addView(label(title, 13f, Color.WHITE, true))
                addView(label(subtitle, 9f, muted, false).apply {
                    maxLines = 1
                    setPadding(0, dp(3), 0, 0)
                })
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

    private val dashboardWidthDp: Int
        get() = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()

    private val dashboardHeightDp: Int
        get() = (resources.displayMetrics.heightPixels / resources.displayMetrics.density).toInt()

    private val quickTileColumns: Int
        get() = if (dashboardWidthDp >= 1100) 2 else 1

    private var dashboardMode: String = "home"

    private fun setDashboardMode(mode: String) {
        dashboardMode = mode
        prefs.edit().putString("dashboard_mode", mode).apply()
        renderHome()
    }

    private fun activeDashboardProfileId(): String =
        DashboardProfiles.normalize(prefs.getString("dashboard_profile", DashboardProfiles.CITY))

    private fun dashboardProfileLabel(profileId: String): String = when (DashboardProfiles.normalize(profileId)) {
        DashboardProfiles.HIGHWAY -> getString(R.string.profile_highway)
        DashboardProfiles.MEDIA -> getString(R.string.profile_media)
        else -> getString(R.string.profile_city)
    }

    private fun vehicleSummary(): String = listOfNotNull(
        prefs.getString("vehicle_make", null)?.takeIf { it.isNotBlank() },
        prefs.getString("vehicle_model", null)?.takeIf { it.isNotBlank() },
        prefs.getString("vehicle_year", null)?.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank {
        prefs.getString("car_brand_name", "")?.takeIf { it.isNotBlank() } ?: getString(R.string.my_vehicle)
    }

    private fun preferredMusicPackage(): String? {
        val profileId = activeDashboardProfileId()
        return prefs.getString(DashboardProfiles.playerKey(profileId), null)
            ?: if (profileId == DashboardProfiles.CITY) prefs.getString("preferred_music_package", null) else null
    }

    private fun savePreferredMusicPackage(packageName: String?) {
        val profileId = activeDashboardProfileId()
        val key = DashboardProfiles.playerKey(profileId)
        val editor = prefs.edit()
        if (packageName.isNullOrBlank()) editor.remove(key) else editor.putString(key, packageName)
        if (profileId == DashboardProfiles.CITY) {
            if (packageName.isNullOrBlank()) editor.remove("preferred_music_package")
            else editor.putString("preferred_music_package", packageName)
        }
        editor.apply()
    }

    private fun isMediaWidgetVisible(): Boolean {
        val profileId = activeDashboardProfileId()
        return prefs.getBoolean(
            DashboardProfiles.mediaWidgetKey(profileId),
            DashboardProfiles.defaultMediaWidgetVisible()
        )
    }

    private fun toggleMediaWidgetVisibility() {
        val visible = !isMediaWidgetVisible()
        prefs.edit().putBoolean(DashboardProfiles.mediaWidgetKey(activeDashboardProfileId()), visible).apply()
        toast(getString(if (visible) R.string.profile_widget_visible else R.string.profile_widget_hidden))
        renderHome()
        mediaObserver?.refresh(preferredMusicPackage())
    }

    private fun chooseDashboardProfile() {
        val ids = DashboardProfiles.ALL
        val labels = ids.map { dashboardProfileLabel(it) }.toTypedArray()
        val selected = ids.indexOf(activeDashboardProfileId()).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dashboard_profile))
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                val profileId = ids.getOrNull(which) ?: return@setSingleChoiceItems
                prefs.edit().putString("dashboard_profile", profileId).apply()
                dialog.dismiss()
                renderHome()
                mediaObserver?.refresh(preferredMusicPackage())
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun adjustVolume(direction: Int) {
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,
            if (direction > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
            AudioManager.FLAG_SHOW_UI)
    }

    private fun openPhone() {
        try {
            startActivity(Intent(Intent.ACTION_DIAL))
        } catch (_: Exception) {
            toast(getString(R.string.app_not_found))
        }
    }

    private fun createNavigationHudView(): LinearLayout {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.rgb(13, 16, 19), 13, gold)
            setPadding(dp(12), dp(5), dp(12), dp(5))
        }
        navigationHudContainer = container
        refreshNavigationHud()
        return container
    }

    private fun refreshNavigationHud() {
        val container = navigationHudContainer ?: return
        container.removeAllViews()
        if (!prefs.getBoolean("nav_hud_active", false)) {
            container.visibility = View.GONE
            return
        }
        val maneuver = prefs.getString("nav_hud_maneuver", "") ?: ""
        val arrow = when (maneuver) {
            "LEFT" -> "↰"
            "RIGHT" -> "↱"
            "STRAIGHT" -> "↑"
            "U_TURN" -> "↶"
            "KEEP_LEFT" -> "↖"
            "KEEP_RIGHT" -> "↗"
            else -> "⌖"
        }
        val instruction = when (maneuver) {
            "LEFT" -> getString(R.string.nav_hud_left)
            "RIGHT" -> getString(R.string.nav_hud_right)
            "STRAIGHT" -> getString(R.string.nav_hud_straight)
            "U_TURN" -> getString(R.string.nav_hud_uturn)
            "KEEP_LEFT" -> getString(R.string.nav_hud_keep_left)
            "KEEP_RIGHT" -> getString(R.string.nav_hud_keep_right)
            else -> return
        }
        container.visibility = View.VISIBLE
        container.addView(label(arrow, 34f, gold, true).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(dp(48), -2))
        val details = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        details.addView(label(getString(R.string.nav_hud_next_maneuver), 9f, gold, true))
        details.addView(label(instruction, 13f, Color.WHITE, true))
        val distance = prefs.getString("nav_hud_distance", null).orEmpty()
        if (distance.isNotBlank()) details.addView(label(distance, 10f, muted, false))
        container.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
        container.addView(label("2ГИС", 9f, muted, true))
    }

    private fun openNavigationHudSettings() {
        val enabledListeners = android.provider.Settings.Secure.getString(
            contentResolver, "enabled_notification_listeners"
        ).orEmpty()
        val accessEnabled = enabledListeners.contains(packageName)
        val message = if (accessEnabled) getString(R.string.nav_hud_enabled_message)
            else getString(R.string.nav_hud_permission_message)
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.nav_hud_title))
            .setMessage(message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(if (accessEnabled) android.R.string.ok else R.string.nav_hud_open_settings) { _, _ ->
                if (!accessEnabled) {
                    try { startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    catch (_: Exception) { toast(getString(R.string.app_not_found)) }
                }
            }
            .show()
    }

    private fun openBluetoothSettings() {
        try {
            startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))
        } catch (_: Exception) {
            toast(getString(R.string.app_not_found))
        }
    }

    private fun launchVoiceAssistant() {
        try {
            startActivity(Intent(Intent.ACTION_ASSIST))
        } catch (_: Exception) {
            try { startActivity(Intent(Intent.ACTION_VOICE_COMMAND)) }
            catch (_: Exception) { toast(getString(R.string.app_not_found)) }
        }
    }

    private fun showAppDrawer() {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.getDefault()) }
        if (apps.isEmpty()) { toast(getString(R.string.no_apps_found)); return }
        val labels = apps.map { it.loadLabel(packageManager).toString() }
        showSearchableChoices(getString(R.string.applications), labels) { index ->
            launchPackage(apps[index].activityInfo.packageName)
        }
    }

    private fun showSearchableChoices(
        title: String,
        choices: List<String>,
        onSelected: (Int) -> Unit
    ) {
        if (choices.isEmpty()) return
        val visibleIndices = choices.indices.toMutableList()
        val search = EditText(this).apply {
            hint = getString(R.string.search_apps)
            setSingleLine(true)
            textSize = 16f
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            minHeight = dp(48)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1,
            visibleIndices.map { choices[it] }.toMutableList())
        val list = ListView(this).apply {
            this.adapter = adapter
            isFastScrollEnabled = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), 0)
            addView(search, LinearLayout.LayoutParams(-1, dp(52)))
            val listHeight = (dashboardHeightDp - 180).coerceIn(180, 360)
            addView(list, LinearLayout.LayoutParams(-1, dp(listHeight)))
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val term = s?.toString()?.trim().orEmpty()
                visibleIndices.clear()
                visibleIndices.addAll(choices.indices.filter {
                    choices[it].contains(term, ignoreCase = true)
                })
                adapter.clear()
                adapter.addAll(visibleIndices.map { choices[it] })
                adapter.notifyDataSetChanged()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        lateinit var dialog: AlertDialog
        list.setOnItemClickListener { _, _, position, _ ->
            val sourceIndex = visibleIndices.getOrNull(position) ?: return@setOnItemClickListener
            dialog.dismiss()
            onSelected(sourceIndex)
        }
        dialog = AlertDialog.Builder(this).setTitle(title)
            .setView(content)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        dialog.show()
    }

    private fun launchMatchingApp(keywords: List<String>, title: String) {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != packageName }
            .filter { info ->
                val label = info.loadLabel(packageManager).toString().lowercase(Locale.getDefault())
                val pkg = info.activityInfo.packageName.lowercase(Locale.ROOT)
                keywords.any { label.contains(it) || pkg.contains(it) }
            }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.getDefault()) }
        if (apps.isEmpty()) {
            toast(getString(R.string.no_apps_found))
            showAppDrawer()
            return
        }
        val labels = apps.map { it.loadLabel(packageManager).toString() }
        showSearchableChoices(title, labels) { index ->
            launchPackage(apps[index].activityInfo.packageName)
        }
    }

    private fun launchPrimaryCategoryApp(categoryKey: String, keywords: List<String>, title: String) {
        val savedPackage = prefs.getString("primary_app_$categoryKey", null)
        if (!savedPackage.isNullOrBlank() && packageManager.getLaunchIntentForPackage(savedPackage) != null) {
            launchPackage(savedPackage)
            return
        }
        chooseCategoryApp(categoryKey, keywords, title)
    }

    private fun chooseCategoryApp(categoryKey: String, keywords: List<String>, title: String) {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != packageName }
            .filter { info ->
                val label = info.loadLabel(packageManager).toString().lowercase(Locale.getDefault())
                val pkg = info.activityInfo.packageName.lowercase(Locale.ROOT)
                keywords.any { label.contains(it) || pkg.contains(it) }
            }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.getDefault()) }
        if (apps.isEmpty()) {
            toast(getString(R.string.no_apps_found))
            return
        }
        val labels = apps.map { it.loadLabel(packageManager).toString() }
        showSearchableChoices(title, labels) { index ->
            val selectedPackage = apps.getOrNull(index)?.activityInfo?.packageName ?: return@showSearchableChoices
            prefs.edit().putString("primary_app_$categoryKey", selectedPackage).apply()
            launchPackage(selectedPackage)
        }
    }

    private fun showLanguageDialog() {
        AlertDialog.Builder(this).setTitle(getString(R.string.language))
            .setItems(arrayOf("Қазақша", "Русский")) { _, which ->
                prefs.edit().putString("language", if (which == 0) "kk" else "ru").apply()
                applySavedLocale()
                renderHome()
            }.show()
    }

    private fun rebuildTileGrid() {
        val container = tileContainer ?: return
        container.removeAllViews()
        val tiles = loadTiles()
        tiles.chunked(quickTileColumns).forEach { pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            pair.forEach { tile -> row.addView(createTileView(tile)) }
            if (quickTileColumns == 2 && pair.size == 1) {
                row.addView(View(this), LinearLayout.LayoutParams(0, dp(quickTileCardHeightDp + 8), 1f))
            }
            container.addView(row, LinearLayout.LayoutParams(-1, -2))
        }
    }

    private val quickTileCardHeightDp: Int
        get() = if (dashboardHeightDp <= 500) 88 else 100

    private val quickTileIconSizeDp: Int
        get() = if (dashboardHeightDp <= 500) 42 else 48

    private fun createTileView(tile: HomeTile): View {
        val iconSize = dp(quickTileIconSizeDp)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(35, 36, 40), Color.rgb(17, 19, 22))).apply {
                cornerRadius = dp(15).toFloat()
                setStroke(dp(1), Color.rgb(91, 74, 48))
            }
            elevation = dp(4).toFloat()
            setPadding(dp(if (quickTileColumns == 1) 12 else 8), dp(8),
                dp(if (quickTileColumns == 1) 10 else 8), dp(8))
            isClickable = true
            isFocusable = true
            setOnClickListener { launchTile(tile) }
            tag = tile.id
            setOnLongClickListener {
                showTilePanel(tile.id)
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
        iconFrame.addView(iconText, FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER))
        if (tile.customIconUri.isNotBlank()) {
            val customBitmap = try {
                decodeTileIcon(Uri.parse(tile.customIconUri))
            } catch (_: Exception) {
                null
            }
            if (customBitmap != null) {
                val iconImage = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageBitmap(customBitmap)
                }
                iconFrame.addView(iconImage, FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER))
                iconText.visibility = View.GONE
            }
        } else if (tile.packageName.isNotBlank()) {
            try {
                val appIcon = packageManager.getApplicationIcon(tile.packageName)
                val iconImage = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setImageDrawable(appIcon)
                }
                iconFrame.removeAllViews()
                iconFrame.addView(iconImage, FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER))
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
            minWidth = dp(44)
            minHeight = dp(44)
            isClickable = true
            setOnClickListener { showTileEditor(tile.id) }
        }
        card.addView(panelButton)
        val textColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, 0, 0)
            addView(label(tile.title, 15f, Color.WHITE, true).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            addView(label(if (tile.appLabel.isBlank()) getString(R.string.tap_to_assign) else tile.appLabel,
                9f, muted, false).apply { setPadding(0, dp(4), 0, 0) })
        }
        card.addView(textColumn, LinearLayout.LayoutParams(0, -2, 1f))
        card.layoutParams = LinearLayout.LayoutParams(0, dp(quickTileCardHeightDp), 1f).apply {
            setMargins(dp(7), dp(7), dp(7), dp(7))
        }
        return card
    }

    private fun decodeTileIcon(uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val targetPixels = dp(96).coerceAtLeast(96)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > targetPixels * 2 ||
            bounds.outHeight / sampleSize > targetPixels * 2) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    private fun launchTile(tile: HomeTile) {
        if (tile.id == "apps") {
            showInstalledApps()
            return
        }
        if (tile.packageName.isBlank()) {
            chooseApplication(tile.id)
            return
        }
        launchPackage(tile.packageName)
    }

    private fun showInstalledApps() {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.getDefault()) }
        if (apps.isEmpty()) {
            toast(getString(R.string.no_apps_found))
            return
        }
        showSearchableChoices(
            getString(R.string.applications),
            apps.map { it.loadLabel(packageManager).toString() }
        ) { index ->
            launchPackage(apps[index].activityInfo.packageName)
        }
    }

    private fun launchPackage(packageName: String) {
        try {
            val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent == null) toast(getString(R.string.app_not_found))
            else startActivity(launchIntent)
        } catch (_: Exception) {
            toast(getString(R.string.app_not_found))
        }
    }

    private fun addTile() {
        val tiles = loadTiles()
        if (tiles.size >= HomeTileRules.MAX_TILES) {
            toast(getString(R.string.tile_limit))
            return
        }
        val id = HomeTileRules.nextCustomId(tiles.map { it.id }.toSet(), System.currentTimeMillis())
        tiles.add(HomeTile(id, getString(R.string.new_tile)))
        pendingNewTileId = id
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
                            pendingNewTileId = null
                            val profileId = activeDashboardProfileId()
                            val editor = prefs.edit()
                                .remove(DashboardProfiles.tilesKey(profileId))
                                .remove(DashboardProfiles.panelsKey(profileId))
                            if (profileId == DashboardProfiles.CITY) {
                                editor.remove("home_tiles").remove("tile_panels")
                            }
                            editor.apply()
                            tilePanels.clear()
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
        }.setNegativeButton(android.R.string.cancel) { _, _ -> discardPendingNewTile(id) }
            .setOnCancelListener { discardPendingNewTile(id) }
            .show()
    }

    private fun discardPendingNewTile(id: String) {
        if (pendingNewTileId == id) {
            pendingNewTileId = null
            removeTile(id)
        }
    }

    private fun readTilePanels() {
        tilePanels.clear()
        var removedUnavailableApps = false
        try {
            val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val installedPackages = packageManager.queryIntentActivities(query, 0)
                .filter { it.activityInfo.packageName != packageName }
                .map { it.activityInfo.packageName }
                .toSet()
            val validTileIds = loadTiles().map { it.id }.toSet()
            val profileId = activeDashboardProfileId()
            val legacyPanels = if (profileId == DashboardProfiles.CITY) prefs.getString("tile_panels", "{}") else "{}"
            val json = JSONObject(prefs.getString(DashboardProfiles.panelsKey(profileId), legacyPanels) ?: "{}")
            if (!prefs.contains(DashboardProfiles.panelsKey(profileId)) && profileId == DashboardProfiles.CITY) {
                prefs.edit().putString(DashboardProfiles.panelsKey(profileId), json.toString()).apply()
            }
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key !in validTileIds) {
                    removedUnavailableApps = true
                    continue
                }
                val array = json.optJSONArray(key)
                if (array == null) {
                    removedUnavailableApps = true
                    continue
                }
                val savedPackages = MutableList(array.length()) { i -> array.optString(i) }
                val availablePackages = savedPackages.filter { it in installedPackages && it.isNotBlank() }.distinct()
                if (availablePackages.size != savedPackages.size) removedUnavailableApps = true
                if (availablePackages.isNotEmpty()) tilePanels[key] = availablePackages.toMutableList()
            }
            if (removedUnavailableApps) saveTilePanels()
        } catch (_: Exception) {
            tilePanels.clear()
        }
    }

    private fun saveTilePanels() {
        val json = JSONObject()
        tilePanels.forEach { (id, packages) ->
            json.put(id, JSONArray().apply { packages.forEach { put(it) } })
        }
        val serialized = json.toString()
        val profileId = activeDashboardProfileId()
        val editor = prefs.edit().putString(DashboardProfiles.panelsKey(profileId), serialized)
        if (profileId == DashboardProfiles.CITY) editor.putString("tile_panels", serialized)
        editor.apply()
    }

    private fun configureTilePanel(id: String) {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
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
                val selectionLimit = if (id == "apps") 3 else 23
                if (isChecked && selected.size >= selectionLimit) {
                    (dialog as AlertDialog).listView.setItemChecked(which, false)
                    toast(getString(if (id == "apps") R.string.apps_favorites_limit else R.string.panel_limit))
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
            configureTilePanel(id)
            return
        }
        val entries = packages.mapNotNull { pkg ->
            try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() to pkg }
            catch (_: Exception) { null }
        }
        if (entries.isEmpty()) { configureTilePanel(id); return }
        showSearchableChoices(getString(R.string.additional_apps), entries.map { it.first }) { index ->
            launchPackage(entries[index].second)
        }
    }

    private fun chooseApplication(id: String) {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.getDefault()) }
        if (apps.isEmpty()) {
            toast(getString(R.string.no_apps_found))
            return
        }
        val labels = apps.map { it.loadLabel(packageManager).toString() }
        showSearchableChoices(getString(R.string.choose_application), labels) { index ->
            val info = apps[index].activityInfo
            val tiles = loadTiles()
            val tile = tiles.firstOrNull { it.id == id } ?: return@showSearchableChoices
            tile.packageName = info.packageName
            tile.className = info.name
            tile.appLabel = info.loadLabel(packageManager).toString()
            if (tile.title == getString(R.string.new_tile) || tile.title == getString(R.string.applications)) {
                tile.title = tile.appLabel
            }
            tile.customIconUri = ""
            if (pendingNewTileId == id) pendingNewTileId = null
            saveTiles(tiles)
            rebuildTileGrid()
        }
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
        val moved = HomeTileRules.move(tiles, id, delta)
        if (moved == tiles) return
        saveTiles(moved)
        rebuildTileGrid()
    }

    private fun removeTile(id: String) {
        if (pendingNewTileId == id) pendingNewTileId = null
        val tiles = loadTiles()
        if (tiles.size <= 1) {
            toast(getString(R.string.keep_one_tile))
            return
        }
        tiles.removeAll { it.id == id }
        saveTiles(tiles)
        readTilePanels()
        tilePanels.remove(id)
        saveTilePanels()
        rebuildTileGrid()
    }








    private fun openPreferredMusicPlayer() {
        // Use the active profile's player preference, not the legacy City-only key.
        val preferredPackage = preferredMusicPackage()
        if (!preferredPackage.isNullOrBlank()) {
            val launchIntent = try {
                packageManager.getLaunchIntentForPackage(preferredPackage)
            } catch (_: Exception) { null }
            if (launchIntent != null) {
                try {
                    startActivity(launchIntent)
                    return
                } catch (_: Exception) { }
            }
            savePreferredMusicPackage(null)
            updatePreferredPlayerLabel()
        }
        val observer = mediaObserver
        if (observer?.hasActiveSession() == true) {
            observer.openPlayer()
        } else {
            launchMatchingApp(
                listOf("music", "музык", "poweramp", "spotify", "aimp", "vlc", "stellio", "радио"),
                getString(R.string.choose_music_app)
            )
        }
    }

    private fun runVoiceMediaAction(action: (MediaSessionObserver) -> Unit) {
        if (!hasNotificationListenerAccess()) {
            openMediaAccessSettings()
            return
        }
        val observer = mediaObserver
        if (observer == null || !observer.hasActiveSession()) {
            toast(getString(R.string.media_no_track))
            return
        }
        action(observer)
    }

    private fun showVoiceLanguagePicker() {
        val languages = arrayOf(VoiceLanguage.RU, VoiceLanguage.KK)
        val labels = arrayOf(
            getString(R.string.voice_language_ru, VoiceModelCatalog.info(VoiceLanguage.RU).estimatedDownloadMb),
            getString(R.string.voice_language_kk, VoiceModelCatalog.info(VoiceLanguage.KK).estimatedDownloadMb)
        )
        val saved = if (prefs.getString("voice_language", "ru") == "kk") VoiceLanguage.KK else VoiceLanguage.RU
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.voice_choose_language))
            .setSingleChoiceItems(labels, languages.indexOf(saved)) { dialog, which ->
                val language = languages.getOrNull(which) ?: return@setSingleChoiceItems
                prefs.edit().putString("voice_language", if (language == VoiceLanguage.KK) "kk" else "ru").apply()
                dialog.dismiss()
                prepareVoiceModel(language)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun prepareVoiceModel(language: VoiceLanguage) {
        val memory = ActivityManager.MemoryInfo()
        (getSystemService(ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(memory)
        val warningThreshold = 420L * 1024L * 1024L
        val hardMemoryLimit = 250L * 1024L * 1024L
        if (memory.availMem < hardMemoryLimit) {
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.voice_memory_warning_title))
                .setMessage(getString(R.string.voice_memory_insufficient, DiagnosticFormatting.formatBytes(memory.availMem)))
                .setPositiveButton(android.R.string.ok, null)
                .show()
            return
        }
        if (memory.availMem < warningThreshold) {
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.voice_memory_warning_title))
                .setMessage(getString(R.string.voice_memory_warning, DiagnosticFormatting.formatBytes(memory.availMem)))
                .setPositiveButton(getString(R.string.voice_continue)) { _, _ -> ensureVoiceModel(language) }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        } else {
            ensureVoiceModel(language)
        }
    }

    private fun voiceModels(): VoiceModelManager {
        val existing = voiceModelManager
        if (existing != null) return existing
        return VoiceModelManager(this, io, mainHandler).also { voiceModelManager = it }
    }

    private fun ensureVoiceModel(language: VoiceLanguage) {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(12))
        }
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            isIndeterminate = false
        }
        val note = label(getString(R.string.voice_model_offline_note), 10f, muted, false)
        val status = label(getString(R.string.voice_model_preparing), 11f, muted, false)
        content.addView(note, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(8)) })
        content.addView(progress, LinearLayout.LayoutParams(-1, dp(8)))
        content.addView(status, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(8), 0, 0) })
        val dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.voice_model_title))
            .setView(content)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        voiceDownloadDialog = dialog
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnCancelListener { voiceModelManager?.cancelDownload() }
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener {
                voiceModelManager?.cancelDownload()
                dialog.dismiss()
                voiceDownloadDialog = null
            }
        }
        dialog.show()

        voiceModels().ensureModel(
            language,
            onProgress = { percent ->
                progress.progress = percent
                status.text = getString(R.string.voice_model_progress, percent)
            },
            onReady = {
                if (isFinishing || !dialog.isShowing) return@ensureModel
                dialog.dismiss()
                voiceDownloadDialog = null
                showVoiceListeningDialog(language)
            },
            onError = {
                if (!dialog.isShowing) return@ensureModel
                dialog.dismiss()
                voiceDownloadDialog = null
                voiceModelManager?.close()
                voiceModelManager = null
                toast(getString(R.string.voice_model_failed))
            }
        )
    }

    private fun showVoiceListeningDialog(language: VoiceLanguage) {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(12))
        }
        voiceStatusLabel = label(getString(R.string.voice_status_ready), 12f, gold, true)
        voiceTranscriptLabel = label("", 14f, Color.WHITE, true).apply {
            minHeight = dp(44)
            setPadding(0, dp(10), 0, dp(4))
        }
        content.addView(voiceStatusLabel)
        content.addView(voiceTranscriptLabel)
        val dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.voice_assistant))
            .setView(content)
            .setPositiveButton(getString(R.string.voice_listen), null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        voiceDialog = dialog
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (voiceSpeechService != null) {
                    stopVoiceRecognition()
                } else {
                    requestVoicePermission(language)
                }
            }
        }
        dialog.setOnDismissListener {
            stopVoiceRecognition()
            voiceStatusLabel = null
            voiceTranscriptLabel = null
            voiceDialog = null
            voiceModelManager?.close()
            voiceModelManager = null
        }
        dialog.show()
    }

    private fun requestVoicePermission(language: VoiceLanguage) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            startVoiceRecognition(language)
        } else {
            pendingVoiceLanguage = language
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), voicePermissionRequestCode)
        }
    }

    private fun startVoiceRecognition(language: VoiceLanguage) {
        val model = voiceModelManager?.getLoadedModel(language)
        if (model == null) {
            toast(getString(R.string.voice_model_failed))
            return
        }
        try {
            val grammar = JSONArray(VoiceCommandParser.grammarPhrases(language)).toString()
            val recognizer = try {
                Recognizer(model, 16_000f, grammar)
            } catch (_: Exception) {
                Recognizer(model, 16_000f)
            }
            voiceRecognizer = recognizer
            val service = SpeechService(recognizer, 16_000f)
            voiceSpeechService = service
            voiceCommandHandled = false
            voiceStatusLabel?.text = getString(R.string.voice_status_listening)
            voiceDialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.text = getString(R.string.voice_stop_listening)
            val started = service.startListening(object : RecognitionListener {
                override fun onPartialResult(hypothesis: String) {
                    val partial = try { JSONObject(hypothesis).optString("partial") } catch (_: Exception) { "" }
                    if (partial.isNotBlank()) voiceTranscriptLabel?.text = partial
                }

                override fun onResult(hypothesis: String) {
                    handleVoiceRecognitionResult(hypothesis, language)
                }

                override fun onFinalResult(hypothesis: String) {
                    handleVoiceRecognitionResult(hypothesis, language)
                }

                override fun onError(exception: Exception) {
                    stopVoiceRecognition()
                    voiceStatusLabel?.text = getString(R.string.voice_recognition_error)
                }

                override fun onTimeout() {
                    stopVoiceRecognition()
                    voiceStatusLabel?.text = getString(R.string.voice_status_timeout)
                }
            }, 15_000)
            if (!started) throw IllegalStateException("Voice recognition is already active")
        } catch (_: Exception) {
            stopVoiceRecognition()
            voiceStatusLabel?.text = getString(R.string.voice_recognition_error)
        }
    }

    private fun handleVoiceRecognitionResult(hypothesis: String, language: VoiceLanguage) {
        if (voiceCommandHandled) return
        val transcript = try { JSONObject(hypothesis).optString("text").trim() } catch (_: Exception) { "" }
        if (transcript.isBlank()) return
        voiceTranscriptLabel?.text = transcript
        val command = VoiceCommandParser.parse(transcript, language)
        if (command == VoiceCommand.UNKNOWN) {
            voiceStatusLabel?.text = getString(R.string.voice_unknown_command)
            return
        }
        voiceCommandHandled = true
        voiceStatusLabel?.text = getString(R.string.voice_command_received, transcript)
        if (command != VoiceCommand.CANCEL) toast(getString(R.string.voice_command_received, transcript))
        stopVoiceRecognition()
        voiceDialog?.dismiss()
        runVoiceCommand(command)
    }

    private fun stopVoiceRecognition() {
        voiceCommandHandled = true
        val service = voiceSpeechService
        voiceSpeechService = null
        if (service != null) {
            try {
                service.stop()
                service.shutdown()
            } catch (_: Exception) { }
        }
        val recognizer = voiceRecognizer
        voiceRecognizer = null
        try { recognizer?.close() } catch (_: Exception) { }
        if (voiceDialog?.isShowing == true) {
            voiceDialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.text = getString(R.string.voice_listen)
        }
    }

    private fun runVoiceCommand(command: VoiceCommand) {
        when (command) {
            VoiceCommand.HOME -> setDashboardMode("home")
            VoiceCommand.NAVIGATION -> launchMatchingApp(
                listOf("яндекс", "yandex", "maps", "карты", "2gis", "навиг"),
                getString(R.string.open_navigation)
            )
            VoiceCommand.MUSIC -> openPreferredMusicPlayer()
            VoiceCommand.NEXT_TRACK -> runVoiceMediaAction { observer ->
                if (observer.canSkipNext()) observer.skipNext()
                else toast(getString(R.string.media_control_unavailable))
            }
            VoiceCommand.PREVIOUS_TRACK -> runVoiceMediaAction { observer ->
                if (observer.canSkipPrevious()) observer.skipPrevious()
                else toast(getString(R.string.media_control_unavailable))
            }
            VoiceCommand.PLAY_PAUSE -> runVoiceMediaAction { observer ->
                if (observer.canTogglePlayback()) observer.togglePlayback()
                else toast(getString(R.string.media_control_unavailable))
            }
            VoiceCommand.PHONE -> openPhone()
            VoiceCommand.SETTINGS -> setDashboardMode("settings")
            VoiceCommand.SAVE_PARKING -> saveParkingLocation()
            VoiceCommand.SHOW_PARKING -> openSavedParkingLocation()
            VoiceCommand.SPLIT_SCREEN -> showSplitScreenHelp()
            VoiceCommand.CANCEL, VoiceCommand.UNKNOWN -> Unit
        }
    }

    private fun showParkingOptions() {
        val options = arrayOf(
            getString(R.string.parking_save),
            getString(R.string.parking_show),
            getString(R.string.parking_remove)
        )
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.parking_marker))
            .setItems(options) { _, which ->
                when (which) {
                    0 -> saveParkingLocation()
                    1 -> openSavedParkingLocation()
                    2 -> removeSavedParkingLocation()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun saveParkingLocation() {
        val fineGranted = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val coarseGranted = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!fineGranted && !coarseGranted) {
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                parkingPermissionRequestCode
            )
            return
        }
        requestSingleParkingLocation(fineGranted, coarseGranted)
    }

    @Deprecated("Legacy permission callback retained for Android 8 compatibility")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == voicePermissionRequestCode) {
            val language = pendingVoiceLanguage
            pendingVoiceLanguage = null
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED && language != null
            ) {
                startVoiceRecognition(language)
            } else {
                toast(getString(R.string.voice_permission_denied))
            }
            return
        }
        if (requestCode == gpsPermissionRequestCode) {
            startGpsStatusMonitoring()
            return
        }
        if (requestCode != parkingPermissionRequestCode) return
        val fineGranted = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val coarseGranted = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (fineGranted || coarseGranted) requestSingleParkingLocation(fineGranted, coarseGranted)
        else toast(getString(R.string.parking_permission_denied))
    }

    @Suppress("MissingPermission")
    private fun requestSingleParkingLocation(fineGranted: Boolean, coarseGranted: Boolean) {
        cancelParkingLocationRequest()
        val manager = getSystemService(LOCATION_SERVICE) as LocationManager
        val provider = try {
            ParkingMarkerRules.selectProvider(
                fineGranted,
                coarseGranted,
                manager.isProviderEnabled(LocationManager.GPS_PROVIDER),
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            )
        } catch (_: SecurityException) { null }
        if (provider == null) {
            toast(getString(R.string.parking_location_disabled))
            openSystemSettings(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            return
        }

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                cancelParkingLocationRequest()
                val accuracyMeters = ParkingMarkerRules.accuracyMeters(
                    if (location.hasAccuracy()) location.accuracy else null
                )
                prefs.edit()
                    .putString("parking_lat", location.latitude.toString())
                    .putString("parking_lon", location.longitude.toString())
                    .putFloat("parking_accuracy", accuracyMeters?.toFloat() ?: -1f)
                    .putLong("parking_saved_at", location.time.takeIf { it > 0L } ?: System.currentTimeMillis())
                    .putString("parking_provider", provider)
                    .apply()
                toast(getString(R.string.parking_saved_toast))
                renderHome()
            }

            override fun onProviderEnabled(provider: String) {}

            override fun onProviderDisabled(provider: String) {
                cancelParkingLocationRequest()
                toast(getString(R.string.parking_provider_disabled))
            }

            @Deprecated("Deprecated by Android")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
        parkingLocationListener = listener
        try {
            manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            val timeout = Runnable {
                cancelParkingLocationRequest()
                toast(getString(R.string.parking_timeout))
            }
            parkingLocationTimeout = timeout
            mainHandler.postDelayed(timeout, 20_000L)
            toast(getString(R.string.parking_waiting))
        } catch (_: SecurityException) {
            cancelParkingLocationRequest()
            toast(getString(R.string.parking_permission_denied))
        } catch (_: Exception) {
            cancelParkingLocationRequest()
            toast(getString(R.string.diag_unavailable))
        }
    }

    private fun cancelParkingLocationRequest() {
        val listener = parkingLocationListener
        if (listener != null) {
            try {
                (getSystemService(LOCATION_SERVICE) as LocationManager).removeUpdates(listener)
            } catch (_: Exception) { }
        }
        parkingLocationListener = null
        parkingLocationTimeout?.let { mainHandler.removeCallbacks(it) }
        parkingLocationTimeout = null
    }

    private fun createGpsStatusView(): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.rgb(13, 16, 19), 11, Color.rgb(74, 82, 91))
            setPadding(dp(10), dp(7), dp(10), dp(7))
            isClickable = true
            isFocusable = true
            setOnClickListener { requestGpsStatusPermission() }
        }
        card.addView(label("⌖", 20f, gold, true), LinearLayout.LayoutParams(dp(32), -2))
        gpsStatusView = label(getString(R.string.gps_status_waiting), 10f, muted, true)
        card.addView(gpsStatusView, LinearLayout.LayoutParams(0, -2, 1f))
        return card
    }

    private fun requestGpsStatusPermission() {
        val fineGranted = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val coarseGranted = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!fineGranted) {
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                gpsPermissionRequestCode
            )
        } else {
            openSystemSettings(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        }
    }

    private fun startGpsStatusMonitoring() {
        if (gpsStatusView == null) return
        if (gpsStatusMonitor == null) {
            gpsStatusMonitor = GpsStatusMonitor(this) { snapshot ->
                runOnUiThread {
                    val view = gpsStatusView ?: return@runOnUiThread
                    view.text = when (snapshot.state) {
                        GpsStatusState.NO_PERMISSION -> getString(R.string.gps_status_permission)
                        GpsStatusState.GPS_DISABLED -> getString(R.string.gps_status_disabled)
                        GpsStatusState.UNAVAILABLE -> getString(R.string.gps_status_unavailable)
                        GpsStatusState.WAITING -> getString(R.string.gps_status_waiting)
                        GpsStatusState.SATELLITES -> getString(
                            R.string.gps_status_satellites, snapshot.usedInFix, snapshot.visible
                        )
                    }
                    view.setTextColor(if (snapshot.state == GpsStatusState.SATELLITES) Color.WHITE else muted)
                }
            }
        }
        gpsStatusMonitor?.start()
    }

    private fun stopGpsStatusMonitoring() {
        gpsStatusMonitor?.stop()
    }

    private fun createWeatherStatusView(): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.rgb(13, 16, 19), 11, Color.rgb(74, 82, 91))
            setPadding(dp(10), dp(7), dp(10), dp(7))
            isClickable = true
            isFocusable = true
            setOnClickListener { refreshWeatherStatus(force = true) }
        }
        card.addView(label("☁", 20f, gold, true), LinearLayout.LayoutParams(dp(32), -2))
        weatherStatusView = label(getString(R.string.weather_loading), 10f, muted, true)
        card.addView(weatherStatusView, LinearLayout.LayoutParams(0, -2, 1f))
        return card
    }

    private fun refreshWeatherStatus(force: Boolean = false) {
        val view = weatherStatusView ?: return
        val now = System.currentTimeMillis()
        val cachedAt = prefs.getLong("weather_cached_at", 0L)
        val cached = prefs.getString("weather_cached_text", null)
        if (!force && cached != null && now - cachedAt < 30 * 60 * 1000L) {
            view.text = cached
            return
        }
        view.text = getString(R.string.weather_loading)
        val token = ++weatherRequestToken
        io.execute {
            val result = try {
                val location = getWeatherLocation()
                fetchWeather(location.first, location.second)
            } catch (_: SecurityException) {
                getString(R.string.weather_location_permission)
            } catch (_: Exception) {
                getString(R.string.weather_unavailable)
            }
            runOnUiThread {
                if (token != weatherRequestToken || weatherStatusView == null) return@runOnUiThread
                weatherStatusView?.text = result
                if (!result.startsWith("☁") && !result.startsWith("☀") &&
                    !result.startsWith("🌧") && !result.startsWith("❄") &&
                    !result.startsWith("⛅")) return@runOnUiThread
                prefs.edit().putString("weather_cached_text", result)
                    .putLong("weather_cached_at", System.currentTimeMillis()).apply()
            }
        }
    }

    private fun getWeatherLocation(): Pair<Double, Double> {
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) throw SecurityException("Location permission missing")
        val manager = getSystemService(LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        for (provider in providers) {
            try {
                val location = manager.getLastKnownLocation(provider) ?: continue
                if (System.currentTimeMillis() - location.time <= 6 * 60 * 60 * 1000L) {
                    return location.latitude to location.longitude
                }
            } catch (_: Exception) { }
        }
        throw IllegalStateException("No recent location")
    }

    private fun fetchWeather(latitude: Double, longitude: Double): String {
        val url = URL("https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m&timezone=auto")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 7000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (connection.responseCode !in 200..299) throw IllegalStateException("Weather HTTP error")
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val current = JSONObject(body).getJSONObject("current")
            val temperature = current.getDouble("temperature_2m").toInt()
            val feels = current.getDouble("apparent_temperature").toInt()
            val wind = current.getDouble("wind_speed_10m").toInt()
            val code = current.getInt("weather_code")
            val icon = when (code) {
                0 -> "☀"
                1, 2 -> "⛅"
                3 -> "☁"
                45, 48 -> "🌫"
                in 51..67, in 80..82 -> "🌧"
                in 71..77, in 85..86 -> "❄"
                in 95..99 -> "⛈"
                else -> "☁"
            }
            return getString(R.string.weather_current, icon, temperature, feels, wind)
        } finally {
            connection.disconnect()
        }
    }

    private fun createParkingMarkerView(): View? {
        val latitude = prefs.getString("parking_lat", null)?.toDoubleOrNull() ?: return null
        val longitude = prefs.getString("parking_lon", null)?.toDoubleOrNull() ?: return null
        if (!ParkingMarkerRules.validCoordinates(latitude, longitude)) return null
        val savedAt = prefs.getLong("parking_saved_at", 0L)
        val time = SimpleDateFormat("HH:mm · dd.MM", Locale.getDefault()).format(Date(savedAt))
        val accuracy = ParkingMarkerRules.accuracyMeters(prefs.getFloat("parking_accuracy", -1f))
        val details = if (accuracy != null) {
            getString(R.string.parking_saved_details, time, accuracy)
        } else {
            getString(R.string.parking_saved_time, time)
        }
        val elapsedMillis = (System.currentTimeMillis() - savedAt).coerceAtLeast(0L)
        val timer = Chronometer(this).apply {
            parkingTimerView = this
            format = getString(R.string.parking_timer_format)
            base = SystemClock.elapsedRealtime() - elapsedMillis
            textSize = 10f
            setTextColor(Color.rgb(255, 92, 112))
            setPadding(0, dp(3), 0, 0)
            start()
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(27, 30, 36), Color.rgb(12, 15, 20))).apply {
                cornerRadius = dp(9).toFloat()
                setStroke(dp(1), Color.rgb(120, 32, 48))
            }
            setPadding(dp(10), dp(8), dp(8), dp(8))
            isClickable = true
            isFocusable = true
            setOnClickListener { openSavedParkingLocation(latitude, longitude) }
            addView(label("P", 28f, gold, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, dp(10), 0)
            })
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                addView(label(getString(R.string.parking_saved), 13f, Color.WHITE, true))
                addView(label(details, 9f, muted, false).apply {
                    maxLines = 1
                    setPadding(0, dp(3), 0, 0)
                })
                addView(timer, LinearLayout.LayoutParams(-2, -2))
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

    private fun openSavedParkingLocation() {
        val latitude = prefs.getString("parking_lat", null)?.toDoubleOrNull()
        val longitude = prefs.getString("parking_lon", null)?.toDoubleOrNull()
        if (latitude == null || longitude == null ||
            !ParkingMarkerRules.validCoordinates(latitude, longitude)) {
            toast(getString(R.string.parking_not_saved))
            return
        }
        openSavedParkingLocation(latitude, longitude)
    }

    private fun openSavedParkingLocation(latitude: Double, longitude: Double) {
        try {
            val uri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude")
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
            toast(getString(R.string.app_not_found))
        }
    }

    private fun removeSavedParkingLocation() {
        prefs.edit()
            .remove("parking_lat")
            .remove("parking_lon")
            .remove("parking_accuracy")
            .remove("parking_saved_at")
            .remove("parking_provider")
            .apply()
        renderHome()
        toast(getString(R.string.parking_removed))
    }

    private fun showDiagnostics() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        buildDiagnosticsRows().forEach { (name, value) ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, dp(8))
            }
            row.addView(label(name, 11f, muted, true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(label(value, 11f, Color.WHITE, true).apply {
                gravity = Gravity.END
                maxLines = 2
            }, LinearLayout.LayoutParams(dp(180), -2))
            content.addView(row, LinearLayout.LayoutParams(-1, -2))
            content.addView(View(this).apply { setBackgroundColor(Color.argb(55, 180, 190, 195)) },
                LinearLayout.LayoutParams(-1, dp(1)))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(content, FrameLayout.LayoutParams(-1, -2))
        }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.diagnostics))
            .setView(scroll)
            .setPositiveButton(getString(R.string.diag_refresh)) { _, _ -> showDiagnostics() }
            .setNegativeButton(android.R.string.ok, null)
            .show()
    }

    private fun buildDiagnosticsRows(): List<Pair<String, String>> {
        val memory = ActivityManager.MemoryInfo()
        (getSystemService(ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(memory)
        val usedMemory = (memory.totalMem - memory.availMem).coerceAtLeast(0L)
        val memoryValue = "${DiagnosticFormatting.formatBytes(usedMemory)} / ${DiagnosticFormatting.formatBytes(memory.totalMem)}"

        val storageValue = try {
            val stat = StatFs(Environment.getDataDirectory().absolutePath)
            val total = stat.totalBytes
            val free = stat.availableBytes
            "${DiagnosticFormatting.formatBytes(total - free)} / ${DiagnosticFormatting.formatBytes(total)} · ${getString(R.string.diag_free)} ${DiagnosticFormatting.formatBytes(free)}"
        } catch (_: Exception) { getString(R.string.diag_unavailable) }

        val batteryValue = try {
            val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            if (level < 0 || scale <= 0) getString(R.string.diag_unavailable)
            else {
                val percent = DiagnosticFormatting.percent(level.toLong(), scale.toLong())
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                "$percent% · ${getString(if (charging) R.string.diag_charging else R.string.diag_not_charging)}"
            }
        } catch (_: Exception) { getString(R.string.diag_unavailable) }

        val wifiValue = try {
            val wifi = getSystemService(WIFI_SERVICE) as? WifiManager
            when {
                wifi == null -> getString(R.string.diag_no_adapter)
                wifi.isWifiEnabled -> getString(R.string.diag_enabled)
                else -> getString(R.string.diag_disabled)
            }
        } catch (_: SecurityException) { getString(R.string.diag_restricted) }
        catch (_: Exception) { getString(R.string.diag_unavailable) }

        val bluetoothValue = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getString(R.string.diag_restricted)
        } else {
            try {
                @Suppress("DEPRECATION")
                val adapter = BluetoothAdapter.getDefaultAdapter()
                if (adapter == null) getString(R.string.diag_no_adapter)
                else {
                    @Suppress("DEPRECATION")
                    val enabled = adapter.isEnabled
                    getString(if (enabled) R.string.diag_enabled else R.string.diag_disabled)
                }
            } catch (_: SecurityException) { getString(R.string.diag_restricted) }
            catch (_: Exception) { getString(R.string.diag_unavailable) }
        }

        val locationValue = try {
            val mode = android.provider.Settings.Secure.getInt(
                contentResolver,
                android.provider.Settings.Secure.LOCATION_MODE,
                android.provider.Settings.Secure.LOCATION_MODE_OFF
            )
            getString(if (mode == android.provider.Settings.Secure.LOCATION_MODE_OFF)
                R.string.diag_disabled else R.string.diag_enabled)
        } catch (_: Exception) { getString(R.string.diag_unavailable) }

        val notificationValue = getString(
            if (hasNotificationListenerAccess()) R.string.diag_enabled else R.string.diag_permission_missing
        )
        return listOf(
            getString(R.string.diag_storage) to storageValue,
            getString(R.string.diag_memory) to memoryValue,
            getString(R.string.diag_battery) to batteryValue,
            getString(R.string.diag_wifi) to wifiValue,
            getString(R.string.diag_bluetooth) to bluetoothValue,
            getString(R.string.diag_location) to locationValue,
            getString(R.string.diag_notification_access) to notificationValue
        )
    }

    private fun showQuickActions() {
        val actions = arrayOf(
            getString(R.string.quick_action_navigation),
            getString(R.string.quick_action_music),
            getString(R.string.quick_action_phone),
            getString(R.string.quick_action_wifi),
            getString(R.string.quick_action_bluetooth),
            getString(R.string.quick_action_display),
            getString(R.string.quick_action_split_screen),
            getString(R.string.quick_action_system_settings)
        )
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.quick_actions))
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> launchMatchingApp(
                        listOf("яндекс", "yandex", "maps", "карты", "2gis", "навиг"),
                        getString(R.string.open_navigation)
                    )
                    1 -> launchMatchingApp(
                        listOf("music", "музык", "poweramp", "spotify", "aimp", "vlc", "stellio", "радио"),
                        getString(R.string.choose_music_app)
                    )
                    2 -> openPhone()
                    3 -> openSystemSettings(android.provider.Settings.ACTION_WIFI_SETTINGS)
                    4 -> openBluetoothSettings()
                    5 -> openSystemSettings(android.provider.Settings.ACTION_DISPLAY_SETTINGS)
                    6 -> showSplitScreenHelp()
                    7 -> openSystemSettings(android.provider.Settings.ACTION_SETTINGS)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun openSystemSettings(action: String) {
        try {
            startActivity(Intent(action))
        } catch (_: Exception) {
            toast(getString(R.string.app_not_found))
        }
    }

    private fun showSplitScreenHelp() {
        toast(getString(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
                R.string.quick_action_split_hint
            else R.string.quick_action_split_unsupported
        ))
    }

    private fun isDayAppearance(): Boolean = ThemeModeRules.isDay(
        prefs.getString("theme_mode", ThemeModeRules.AUTO),
        java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    )

    private fun themeModeSummary(): String = when (
        ThemeModeRules.normalize(prefs.getString("theme_mode", ThemeModeRules.AUTO))
    ) {
        ThemeModeRules.DAY -> getString(R.string.theme_day)
        ThemeModeRules.NIGHT -> getString(R.string.theme_night)
        else -> getString(R.string.theme_auto)
    }

    private fun showThemeModePicker() {
        val values = arrayOf(ThemeModeRules.AUTO, ThemeModeRules.DAY, ThemeModeRules.NIGHT)
        val labels = arrayOf(
            getString(R.string.theme_auto),
            getString(R.string.theme_day),
            getString(R.string.theme_night)
        )
        val selected = values.indexOf(ThemeModeRules.normalize(prefs.getString("theme_mode", ThemeModeRules.AUTO)))
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.theme_mode))
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                val mode = values.getOrNull(which) ?: return@setSingleChoiceItems
                prefs.edit().putString("theme_mode", mode).apply()
                dialog.dismiss()
                renderHome()
                toast(getString(R.string.theme_mode_saved))
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showBackgroundOptions() {
        val options = arrayOf(
            getString(R.string.background_choose_image),
            getString(R.string.background_restore_default)
        )
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dashboard_background))
            .setItems(options) { _, which ->
                if (which == 0) {
                    openBackgroundImagePicker()
                } else {
                    prefs.edit().remove("dashboard_background_uri").apply()
                    backgroundImageLoadToken++
                    renderHome()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun openBackgroundImagePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try { startActivityForResult(intent, chooseBackgroundImageRequest) }
        catch (_: Exception) { toast(getString(R.string.logo_picker_unavailable)) }
    }

    private fun loadSelectedBackgroundImage() {
        val image = backgroundImageLayerView ?: return
        val uriText = prefs.getString("dashboard_background_uri", null)
        if (uriText.isNullOrBlank()) {
            image.setImageDrawable(null)
            image.visibility = View.GONE
            return
        }
        val token = ++backgroundImageLoadToken
        io.execute {
            val bitmap = try {
                val uri = Uri.parse(uriText)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri).use { input ->
                    if (input != null) BitmapFactory.decodeStream(input, null, bounds)
                }
                val sample = ImageDecodeRules.sampleSize(bounds.outWidth, bounds.outHeight, 1920, 1200)
                if (sample == null) {
                    null
                } else {
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    contentResolver.openInputStream(uri).use { input ->
                        if (input != null) BitmapFactory.decodeStream(input, null, options) else null
                    }
                }
            } catch (_: Exception) { null }
            mainHandler.post {
                if (token != backgroundImageLoadToken || isFinishing) return@post
                if (bitmap != null) {
                    image.setImageBitmap(bitmap)
                    image.clearColorFilter()
                    image.visibility = View.VISIBLE
                } else {
                    image.setImageDrawable(null)
                    image.visibility = View.GONE
                    toast(getString(R.string.background_load_failed))
                }
            }
        }
    }

    private fun showVehicleGarage() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(4))
        }
        fun field(hintText: String, value: String?, numeric: Boolean = false) =
            EditText(this).apply {
                hint = hintText
                setText(value.orEmpty())
                setTextColor(Color.WHITE)
                setHintTextColor(muted)
                textSize = 14f
                setSingleLine(true)
                inputType = if (numeric) android.text.InputType.TYPE_CLASS_NUMBER
                    else android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                setPadding(dp(10), dp(8), dp(10), dp(8))
            }
        val make = field(getString(R.string.vehicle_make_hint), prefs.getString("vehicle_make", null))
        val model = field(getString(R.string.vehicle_model_hint), prefs.getString("vehicle_model", null))
        val year = field(getString(R.string.vehicle_year_hint), prefs.getString("vehicle_year", null), true)
        val trim = field(getString(R.string.vehicle_trim_hint), prefs.getString("vehicle_trim", null))
        val color = field(getString(R.string.vehicle_color_hint), prefs.getString("vehicle_color", null))
        listOf(make, model, year, trim, color).forEach { input ->
            content.addView(input, LinearLayout.LayoutParams(-1, dp(48)).apply {
                setMargins(0, dp(2), 0, dp(2))
            })
        }
        content.addView(label(getString(R.string.vehicle_asset_note), 10f, muted, false).apply {
            setPadding(0, dp(8), 0, dp(4))
        })
        if (!prefs.getString("vehicle_image_uri", null).isNullOrBlank()) {
            content.addView(actionText(getString(R.string.vehicle_remove_image), muted) {
                prefs.edit().remove("vehicle_image_uri").apply()
                vehicleImageLoadToken++
                vehicleLayerView?.setImageDrawable(null)
                vehicleLayerView?.visibility = View.GONE
                toast(getString(R.string.vehicle_image_removed))
            })
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.my_vehicle))
            .setView(content)
            .setPositiveButton(getString(R.string.vehicle_save), null)
            .setNeutralButton(getString(R.string.vehicle_choose_image), null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                saveVehicleProfile(make.text.toString(), model.text.toString(),
                    year.text.toString(), trim.text.toString(), color.text.toString())
                dialog.dismiss()
                renderHome()
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                saveVehicleProfile(make.text.toString(), model.text.toString(),
                    year.text.toString(), trim.text.toString(), color.text.toString())
                dialog.dismiss()
                openVehicleImagePicker()
            }
        }
        dialog.show()
    }

    private fun saveVehicleProfile(make: String, model: String, year: String, trim: String, color: String) {
        prefs.edit()
            .putString("vehicle_make", make.trim())
            .putString("vehicle_model", model.trim())
            .putString("vehicle_year", year.trim())
            .putString("vehicle_trim", trim.trim())
            .putString("vehicle_color", color.trim())
            .apply()
    }

    private fun openVehicleImagePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try { startActivityForResult(intent, chooseVehicleImageRequest) }
        catch (_: Exception) { toast(getString(R.string.logo_picker_unavailable)) }
    }


    private fun isSupportedVehicleImage(uri: Uri): Boolean {
        return try {
            val mimeType = contentResolver.getType(uri)
            val header = ByteArray(12)
            var offset = 0
            contentResolver.openInputStream(uri).use { input ->
                if (input == null) return false
                while (offset < header.size) {
                    val count = input.read(header, offset, header.size - offset)
                    if (count <= 0) break
                    offset += count
                }
            }
            VehicleImageFormat.isSupported(mimeType, header.copyOf(offset))
        } catch (_: Exception) {
            false
        }
    }

    private fun loadSelectedVehicleImage() {
        val image = vehicleLayerView ?: return
        val uriText = prefs.getString("vehicle_image_uri", null)
        if (uriText.isNullOrBlank()) {
            image.setImageDrawable(null)
            image.visibility = View.GONE
            return
        }
        val token = ++vehicleImageLoadToken
        val description = listOfNotNull(
            prefs.getString("vehicle_make", null)?.takeIf { it.isNotBlank() },
            prefs.getString("vehicle_model", null)?.takeIf { it.isNotBlank() },
            prefs.getString("vehicle_year", null)?.takeIf { it.isNotBlank() },
            prefs.getString("vehicle_trim", null)?.takeIf { it.isNotBlank() },
            prefs.getString("vehicle_color", null)?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank { getString(R.string.my_vehicle) }
        io.execute {
            val bitmap = try {
                val uri = Uri.parse(uriText)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri).use { input ->
                    if (input != null) BitmapFactory.decodeStream(input, null, bounds)
                }
                val sample = ImageDecodeRules.sampleSize(bounds.outWidth, bounds.outHeight, 1800, 1200)
                if (sample == null) {
                    null
                } else {
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    contentResolver.openInputStream(uri).use { input ->
                        if (input != null) BitmapFactory.decodeStream(input, null, options) else null
                    }
                }
            } catch (_: Exception) { null }
            mainHandler.post {
                if (token != vehicleImageLoadToken || isFinishing) return@post
                if (bitmap != null) {
                    image.setImageBitmap(bitmap)
                    image.contentDescription = description
                    image.visibility = View.VISIBLE
                } else {
                    image.setImageDrawable(null)
                    image.visibility = View.GONE
                    toast(getString(R.string.vehicle_image_load_failed))
                }
            }
        }
    }

    private fun showCenterWidgetPicker() {
        val options = arrayOf(getString(R.string.center_widget_clock), getString(R.string.center_widget_brand))
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.center_widget))
            .setItems(options) { _, which ->
                prefs.edit().putString("home_center_widget", if (which == 1) "brand" else "clock").apply()
                renderHome()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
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
        if (requestCode == chooseVehicleImageRequest && !isSupportedVehicleImage(uri)) {
            toast(getString(R.string.vehicle_image_format_unsupported))
            return
        }
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
        if (requestCode == chooseBackgroundImageRequest) {
            prefs.edit().putString("dashboard_background_uri", uri.toString()).apply()
            renderHome()
        } else if (requestCode == chooseVehicleImageRequest) {
            prefs.edit().putString("vehicle_image_uri", uri.toString()).apply()
            loadSelectedVehicleImage()
        } else if (requestCode == chooseLogoRequest) {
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
                    val cachedBitmap = if (cache.exists()) BitmapFactory.decodeFile(cache.absolutePath) else null
                    if (cachedBitmap != null) cachedBitmap else {
                        if (cache.exists()) cache.delete()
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
                                try {
                                    decoded?.let { bmp -> cache.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) } }
                                } catch (_: Exception) {
                                    // A cache write failure must not hide a successfully decoded logo.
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
        minWidth = dp(44)
        minHeight = dp(44)
        isFocusable = true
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
