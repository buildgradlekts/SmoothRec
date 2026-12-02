package com.smoothrec.app

import android.Manifest
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Typeface
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.text.Editable
import android.text.TextWatcher
import android.util.LongSparseArray
import android.util.LruCache
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import com.smoothrec.app.audio.CaptureDiagnostics
import com.smoothrec.app.capture.CaptureNotification
import com.smoothrec.app.capture.RecordingStore
import com.smoothrec.app.capture.RecordingTelemetry
import com.smoothrec.app.capture.ScreenCaptureService
import com.smoothrec.app.overlay.FloatingBarController
import com.smoothrec.app.recording.AppLanguageOption
import com.smoothrec.app.recording.CaptureModeOption
import com.smoothrec.app.recording.RecordingPreferences
import com.smoothrec.app.recording.ThemeModeOption
import com.smoothrec.app.setup.SetupAssistant
import com.smoothrec.app.setup.SetupHost
import com.smoothrec.app.ui.GlassBackdrop
import com.smoothrec.app.ui.GlassReflection
import com.smoothrec.app.ui.LocaleHelper
import com.smoothrec.app.ui.ThemeHelper
import com.smoothrec.app.updater.UpdateManager
import com.smoothrec.app.updater.UpdatePromptDialog
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Pantalla principal minimalista con navegación inferior en dos secciones:
 * 1. Inicio (controles de grabación y monitor ligero del motor).
 * 2. Grabaciones (solo archivos MP4 propios de SmoothRec en Movies/SmoothRec).
 */
class MainActivity : Activity(), SetupHost {

    private enum class UiState { READY, REQUESTING, SESSION, RECORDING, PAUSED, STOPPED }
    private enum class Tab { HOME, RECORDINGS }
    private enum class RecordingsSort { DATE, SIZE, DURATION }

    private lateinit var homeView: View
    private lateinit var recordingsView: View
    private lateinit var navHomeIcon: ImageView
    private lateinit var navHomeLabel: TextView
    private lateinit var navRecordingsIcon: ImageView
    private lateinit var navRecordingsLabel: TextView
    private lateinit var bottomNav: FrameLayout
    private lateinit var navGlassIndicator: FrameLayout
    private lateinit var navGlassShimmer: View
    private lateinit var navHomeTab: View
    private lateinit var navRecordingsTab: View
    private var statusReflection: GlassReflection? = null
    private var profileReflection: GlassReflection? = null
    private var updateRowReflection: GlassReflection? = null

    private lateinit var statusDot: View
    private lateinit var stateLabel: TextView
    private lateinit var homeTimer: TextView
    private lateinit var stateHint: TextView
    private lateinit var recordButton: ImageButton
    private lateinit var activeControlsRow: View
    private lateinit var pauseResumeButton: View
    private lateinit var pauseResumeIcon: ImageView
    private lateinit var pauseResumeLabel: TextView
    private lateinit var endSessionButton: View
    private lateinit var currentSettingsValue: TextView

    private lateinit var monitorCard: View
    private lateinit var monitorResFps: TextView
    private lateinit var monitorBitrate: TextView
    private lateinit var monitorAudio: TextView
    private lateinit var monitorEncoder: TextView
    private lateinit var monitorError: TextView

    private lateinit var recordingsList: ListView
    private lateinit var recordingsEmpty: View
    private lateinit var recordingsCount: TextView
    private lateinit var recordingsEmptyHint: TextView
    private lateinit var recordingsSearch: EditText
    private lateinit var recordingsSortButton: Button
    private lateinit var recordingsSelectButton: Button
    private lateinit var selectionToolbar: View
    private lateinit var selectionCount: TextView
    private lateinit var shareSelectedButton: Button
    private lateinit var deleteSelectedButton: Button
    private var selectionMode = false
    private var recordingsSort = RecordingsSort.DATE
    private val selectedRecordingIds = linkedSetOf<Long>()

    private var uiState: UiState = UiState.READY
    private var statusPulse: ValueAnimator? = null
    private var updateDialog: UpdatePromptDialog? = null
    private var activeTab: Tab = Tab.HOME
    private var currentSessionId: String? = null
    private var appliedThemeMode: ThemeModeOption = ThemeModeOption.AUTO
    private var appliedLanguage: AppLanguageOption = AppLanguageOption.AUTO
    private var appliedNightMask: Int = 0

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val thumbExecutor = Executors.newFixedThreadPool(2)
    private val thumbCache = object : LruCache<Long, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: Long, value: Bitmap): Int = value.byteCount
    }
    private lateinit var recordingsAdapter: RecordingsAdapter

    private val stoppedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val active = intent.getBooleanExtra(CaptureNotification.EXTRA_SESSION_ACTIVE, false)
            val savedOk = intent.getBooleanExtra(CaptureNotification.EXTRA_SAVED_OK, false)
            applyState(if (active) UiState.SESSION else UiState.STOPPED)
            if (savedOk) {
                loadRecordings()
            }
        }
    }

    private val configReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val message = intent.getStringExtra(CaptureNotification.EXTRA_CONFIG_MESSAGE)
            if (!message.isNullOrEmpty()) {
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private val telemetryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val telemetry = RecordingTelemetry.fromIntent(intent)
            applyTelemetry(telemetry)
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.applyToActivity(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        ThemeHelper.applySystemBars(this)
        GlassBackdrop.install(this)

        val settings = RecordingPreferences.load(this)
        appliedThemeMode = settings.themeMode
        appliedLanguage = settings.language
        appliedNightMask = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK

        bindViews()
        savedInstanceState?.getString(KEY_UI_STATE)?.let { saved ->
            runCatching { UiState.valueOf(saved) }.getOrNull()
        }?.let { uiState = it }
        savedInstanceState?.getString(KEY_ACTIVE_TAB)?.let { saved ->
            runCatching { Tab.valueOf(saved) }.getOrNull()
        }?.let { activeTab = it }

        applyState(uiState)
        selectTab(activeTab, animate = false)
        showUpdatePromptIfNeeded()
    }

    private fun showUpdatePromptIfNeeded() {
        if (uiState == UiState.RECORDING || uiState == UiState.PAUSED) return
        UpdateManager.checkForPrompt(this) { info ->
            if (!isFinishing && !isDestroyed) {
                updateDialog?.dismissQuietly()
                updateDialog = UpdatePromptDialog(this, info).also { it.show() }
            }
        }
    }

    private fun refreshUpdateReadyRow() {
        UpdateManager.readyUpdateAsync(this) { ready ->
            if (!isDestroyed && !isFinishing) applyUpdateReadyRow(ready)
        }
    }

    private fun applyUpdateReadyRow(ready: UpdateManager.UpdateInfo?) {
        val row = findViewById<View>(R.id.updateReadyRow)
        if (ready == null) {
            row.visibility = View.GONE
            return
        }
        findViewById<TextView>(R.id.updateReadyVersion).text =
            "${getString(R.string.app_name)} ${ready.versionName}"
        if (row.visibility != View.VISIBLE) {
            row.alpha = 0f
            row.translationY = dp(8).toFloat()
            row.visibility = View.VISIBLE
            row.animate().alpha(1f).translationY(0f).setDuration(260L)
                .setInterpolator(DecelerateInterpolator(1.4f)).start()
            if (uiState != UiState.RECORDING && uiState != UiState.PAUSED) {
                updateRowReflection?.sweep(320L)
            }
        }
        row.setOnClickListener {
            if (updateDialog?.isShowing() == true) return@setOnClickListener
            updateDialog = UpdatePromptDialog(this, ready, startReady = true).also { it.show() }
        }
    }

    /** Reflejos de entrada; se omiten durante la grabación para no gastar GPU. */
    private fun sweepGlassReflections() {
        if (uiState == UiState.RECORDING || uiState == UiState.PAUSED) return
        statusReflection?.sweep(140L)
        profileReflection?.sweep(360L)
    }

    private fun bindViews() {
        homeView = findViewById(R.id.homeView)
        recordingsView = findViewById(R.id.recordingsView)
        navHomeIcon = findViewById(R.id.navHomeIcon)
        navHomeLabel = findViewById(R.id.navHomeLabel)
        navRecordingsIcon = findViewById(R.id.navRecordingsIcon)
        navRecordingsLabel = findViewById(R.id.navRecordingsLabel)
        bottomNav = findViewById(R.id.bottomNav)
        navGlassIndicator = findViewById(R.id.navGlassIndicator)
        navGlassShimmer = findViewById(R.id.navGlassShimmer)
        navHomeTab = findViewById(R.id.navHomeTab)
        navRecordingsTab = findViewById(R.id.navRecordingsTab)
        statusReflection = GlassReflection.attach(findViewById(R.id.statusPill), 22f)
        profileReflection = GlassReflection.attach(findViewById(R.id.profileSummaryCard), 24f)
        updateRowReflection = GlassReflection.attach(findViewById(R.id.updateReadyRow), 24f)

        statusDot = findViewById(R.id.statusDot)
        stateLabel = findViewById(R.id.stateLabel)
        homeTimer = findViewById(R.id.homeTimer)
        stateHint = findViewById(R.id.stateHint)
        recordButton = findViewById(R.id.recordButton)
        activeControlsRow = findViewById(R.id.activeControlsRow)
        pauseResumeButton = findViewById(R.id.pauseResumeButton)
        pauseResumeIcon = findViewById(R.id.pauseResumeIcon)
        pauseResumeLabel = findViewById(R.id.pauseResumeLabel)
        endSessionButton = findViewById(R.id.endSessionButton)
        currentSettingsValue = findViewById(R.id.currentSettingsValue)

        monitorCard = findViewById(R.id.monitorCard)
        monitorResFps = findViewById(R.id.monitorResFps)
        monitorBitrate = findViewById(R.id.monitorBitrate)
        monitorAudio = findViewById(R.id.monitorAudio)
        monitorEncoder = findViewById(R.id.monitorEncoder)
        monitorError = findViewById(R.id.monitorError)

        recordingsList = findViewById(R.id.recordingsList)
        recordingsEmpty = findViewById(R.id.recordingsEmpty)
        recordingsCount = findViewById(R.id.recordingsCount)
        recordingsEmptyHint = findViewById(R.id.recordingsEmptyHint)

        recordingsAdapter = RecordingsAdapter()
        recordingsList.adapter = recordingsAdapter
        bindRecordingsControls()

        findViewById<ImageButton>(R.id.settingsButton).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<View>(R.id.profileSummaryCard).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        recordButton.setOnClickListener { onRecordButtonClicked() }
        pauseResumeButton.setOnClickListener { onPauseResumeClicked() }
        endSessionButton.setOnClickListener { endSession() }

        findViewById<View>(R.id.navHomeTab).setOnClickListener { selectTab(Tab.HOME, animate = true) }
        findViewById<View>(R.id.navRecordingsTab).setOnClickListener {
            selectTab(Tab.RECORDINGS, animate = true)
            loadRecordings()
        }
    }

    override fun onStart() {
        super.onStart()
        val stoppedFilter = IntentFilter(CaptureNotification.ACTION_CAPTURE_STOPPED)
        val configFilter = IntentFilter(CaptureNotification.ACTION_CONFIG_APPLIED)
        val telemetryFilter = IntentFilter(RecordingTelemetry.ACTION_RECORDING_STATS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stoppedReceiver, stoppedFilter, Context.RECEIVER_NOT_EXPORTED)
            registerReceiver(configReceiver, configFilter, Context.RECEIVER_NOT_EXPORTED)
            registerReceiver(telemetryReceiver, telemetryFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(stoppedReceiver, stoppedFilter)
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(configReceiver, configFilter)
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(telemetryReceiver, telemetryFilter)
        }
        refreshSettingsLabel()
    }

    @Deprecated("Use the system back dispatcher")
    override fun onBackPressed() {
        if (selectionMode) {
            setSelectionMode(false)
        } else {
            super.onBackPressed()
        }
    }

    override fun onResume() {
        super.onResume()
        val current = RecordingPreferences.load(this)
        val nightMask = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (current.themeMode != appliedThemeMode ||
            current.language != appliedLanguage ||
            (current.themeMode == ThemeModeOption.AUTO && nightMask != appliedNightMask)
        ) {
            recreate()
            return
        }
        if (activeTab == Tab.RECORDINGS) {
            loadRecordings()
        }
        updateDialog?.onHostResumed()
        refreshUpdateReadyRow()
        sweepGlassReflections()
        SetupAssistant.maybeShow(
            this,
            allowed = uiState != UiState.RECORDING && uiState != UiState.PAUSED,
        )
    }

    override fun onStop() {
        unregisterReceiver(stoppedReceiver)
        unregisterReceiver(configReceiver)
        unregisterReceiver(telemetryReceiver)
        super.onStop()
    }

    override fun onDestroy() {
        updateDialog?.dismissQuietly()
        updateDialog = null
        statusPulse?.cancel()
        statusPulse = null
        SetupAssistant.onActivityDestroyed(this)
        ioExecutor.shutdownNow()
        thumbExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_UI_STATE, uiState.name)
        outState.putString(KEY_ACTIVE_TAB, activeTab.name)
        super.onSaveInstanceState(outState)
    }

    private fun refreshSettingsLabel() {
        val settings = RecordingPreferences.load(this)
        currentSettingsValue.text = getString(
            R.string.current_settings_format,
            getString(settings.resolution.labelRes),
            settings.fps.value,
            getString(settings.videoQuality.labelRes),
        )
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun selectTab(tab: Tab, animate: Boolean) {
        activeTab = tab
        val accent = ThemeHelper.resolveColor(this, R.attr.srAccent)
        val muted = ThemeHelper.resolveColor(this, R.attr.srIconMuted)

        if (tab == Tab.HOME) {
            navHomeIcon.setColorFilter(accent)
            navHomeLabel.setTextColor(accent)
            navRecordingsIcon.setColorFilter(muted)
            navRecordingsLabel.setTextColor(muted)
            switchViews(show = homeView, hide = recordingsView, animate = animate)
        } else {
            navHomeIcon.setColorFilter(muted)
            navHomeLabel.setTextColor(muted)
            navRecordingsIcon.setColorFilter(accent)
            navRecordingsLabel.setTextColor(accent)
            switchViews(show = recordingsView, hide = homeView, animate = animate)
        }
        animateGlassTab(tab, animate)
        if (animate && tab == Tab.HOME &&
            uiState != UiState.RECORDING && uiState != UiState.PAUSED
        ) {
            profileReflection?.sweep(220L)
        }
        navHomeLabel.typeface = if (tab == Tab.HOME) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        navRecordingsLabel.typeface = if (tab == Tab.RECORDINGS) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        animateNavIcon(navHomeIcon, tab == Tab.HOME)
        animateNavIcon(navRecordingsIcon, tab == Tab.RECORDINGS)
    }

    /** La lente de cristal se desliza entre Inicio y Grabaciones con rebote y un reflejo móvil. */
    private fun animateGlassTab(tab: Tab, animate: Boolean) {
        if (!::bottomNav.isInitialized || !::navGlassIndicator.isInitialized) return
        if (bottomNav.width <= 0) {
            bottomNav.post { animateGlassTab(tab, animate) }
            return
        }
        val margin = dp(5)
        val params = navGlassIndicator.layoutParams as FrameLayout.LayoutParams
        params.width = (bottomNav.width / 2 - dp(10)).coerceAtLeast(dp(60))
        params.height = (bottomNav.height - dp(10)).coerceAtLeast(dp(48))
        navGlassIndicator.layoutParams = params
        val targetX = (if (tab == Tab.HOME) margin else bottomNav.width / 2 + margin).toFloat()
        if (!animate) {
            navGlassIndicator.animate().cancel()
            navGlassIndicator.translationX = targetX
            navGlassIndicator.scaleX = 1f
            navGlassIndicator.scaleY = 1f
            navGlassShimmer.alpha = 0f
            return
        }

        navGlassIndicator.animate().cancel()
        navGlassIndicator.animate()
            .translationX(targetX)
            .scaleX(1.035f)
            .scaleY(1.045f)
            .setDuration(430L)
            .setInterpolator(OvershootInterpolator(0.72f))
            .withEndAction {
                navGlassIndicator.animate().scaleX(1f).scaleY(1f)
                    .setDuration(180L).setInterpolator(DecelerateInterpolator()).start()
            }
            .start()

        navGlassShimmer.animate().cancel()
        navGlassShimmer.translationX = -dp(48).toFloat()
        navGlassShimmer.alpha = 0f
        navGlassShimmer.animate()
            .translationX((navGlassIndicator.width + dp(48)).toFloat())
            .alpha(0.85f)
            .setDuration(560L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction { navGlassShimmer.alpha = 0f }
            .start()
    }

    /** Realce sutil del icono de la pestaña activa. */
    private fun animateNavIcon(icon: ImageView, selected: Boolean) {
        icon.animate().cancel()
        icon.animate().scaleX(if (selected) 1.16f else 1f)
            .scaleY(if (selected) 1.16f else 1f)
            .setDuration(260L)
            .setInterpolator(OvershootInterpolator(1.4f))
            .withEndAction {
                if (selected) icon.animate().scaleX(1.08f).scaleY(1.08f)
                    .setDuration(120L).start()
            }
            .start()
    }

    private fun switchViews(show: View, hide: View, animate: Boolean) {
        hide.visibility = View.GONE
        show.visibility = View.VISIBLE
        if (animate) {
            show.alpha = 0f
            show.animate().alpha(1f).setDuration(160L).start()
        } else {
            show.alpha = 1f
        }
    }

    private fun onRecordButtonClicked() {
        when (uiState) {
            UiState.READY, UiState.STOPPED -> requestPermissionsWithRationale()
            UiState.REQUESTING -> Unit
            UiState.SESSION -> {
                startService(
                    Intent(this, ScreenCaptureService::class.java).apply {
                        action = ScreenCaptureService.ACTION_START_RECORDING
                    },
                )
                applyState(UiState.RECORDING)
            }
            UiState.RECORDING, UiState.PAUSED -> {
                startService(
                    Intent(this, ScreenCaptureService::class.java).apply {
                        action = CaptureNotification.ACTION_STOP
                    },
                )
                applyState(UiState.SESSION)
            }
        }
    }

    private fun onPauseResumeClicked() {
        when (uiState) {
            UiState.RECORDING -> {
                startService(
                    Intent(this, ScreenCaptureService::class.java).apply {
                        action = CaptureNotification.ACTION_PAUSE
                    },
                )
                applyState(UiState.PAUSED)
            }
            UiState.PAUSED -> {
                startService(
                    Intent(this, ScreenCaptureService::class.java).apply {
                        action = CaptureNotification.ACTION_RESUME
                    },
                )
                applyState(UiState.RECORDING)
            }
            else -> Unit
        }
    }

    private fun endSession() {
        startService(
            Intent(this, ScreenCaptureService::class.java).apply {
                action = CaptureNotification.ACTION_END_SESSION
            },
        )
        applyState(UiState.STOPPED)
    }

    private fun missingPermissions(): List<String> {
        val needed = mutableListOf<String>()
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.READ_MEDIA_VIDEO)
        } else if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2 &&
            checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.P &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        return needed
    }

    private fun requestPermissionsWithRationale() {
        val needed = missingPermissions()
        if (needed.isEmpty()) {
            if (ensureOverlayPermission()) launchProjectionConsent()
            return
        }
        val shouldExplain = needed.any { shouldShowRequestPermissionRationale(it) }
        if (shouldExplain) {
            AlertDialog.Builder(this)
                .setTitle(R.string.permission_rationale_title)
                .setMessage(R.string.permission_rationale_body)
                .setPositiveButton(R.string.permission_rationale_continue) { _, _ ->
                    requestPermissions(needed.toTypedArray(), REQUEST_PERMISSIONS)
                }
                .setNegativeButton(R.string.common_cancel, null)
                .show()
        } else {
            requestPermissions(needed.toTypedArray(), REQUEST_PERMISSIONS)
        }
    }

    private fun ensureOverlayPermission(): Boolean {
        if (Settings.canDrawOverlays(this)) return true
        Toast.makeText(this, R.string.overlay_permission_hint, Toast.LENGTH_LONG).show()
        startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName"),
            ),
        )
        return false
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == SetupAssistant.REQUEST_SETUP_PERMISSIONS) {
            SetupAssistant.onPermissionsResult(this, requestCode)
            return
        }
        if (requestCode != REQUEST_PERMISSIONS) return

        val audioGranted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!audioGranted) {
            Toast.makeText(this, R.string.audio_permission_denied, Toast.LENGTH_LONG).show()
            applyState(UiState.STOPPED)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, R.string.notification_permission_denied, Toast.LENGTH_LONG).show()
        }
        if (ensureOverlayPermission()) launchProjectionConsent()
    }

    override fun requestScreenCaptureAuthorization() {
        launchProjectionConsent()
    }

    private fun launchProjectionConsent() {
        applyState(UiState.REQUESTING)
        currentSessionId = UUID.randomUUID().toString()
        val manager = getSystemService(MediaProjectionManager::class.java)
        val mode = RecordingPreferences.load(this).captureMode
        val consent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Android 14+: cada modo usa su configuración explícita.
            val config = if (mode == CaptureModeOption.SINGLE_APP) {
                MediaProjectionConfig.createConfigForUserChoice()
            } else {
                MediaProjectionConfig.createConfigForDefaultDisplay()
            }
            manager.createScreenCaptureIntent(config)
        } else {
            // Android 13 o anterior: solo existe captura de pantalla completa.
            @Suppress("DEPRECATION")
            manager.createScreenCaptureIntent()
        }
        @Suppress("DEPRECATION")
        startActivityForResult(consent, REQUEST_MEDIA_PROJECTION)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_MEDIA_PROJECTION) return

        if (resultCode != RESULT_OK || data == null) {
            applyState(UiState.STOPPED)
            return
        }

        applyState(UiState.SESSION)
        SetupAssistant.markScreenCaptureAuthorized(this)
        val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_START
            putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
            putExtra(ScreenCaptureService.EXTRA_SESSION_ID, currentSessionId)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        SetupAssistant.refreshIfShowing()
    }

    private fun applyTelemetry(telemetry: RecordingTelemetry) {
        if (telemetry.paused && uiState == UiState.RECORDING) {
            applyState(UiState.PAUSED)
        } else if (!telemetry.paused && uiState != UiState.RECORDING &&
            telemetry.encoderState == RecordingTelemetry.STATE_RUNNING
        ) {
            applyState(UiState.RECORDING)
        }

        homeTimer.text = FloatingBarController.formatTime(telemetry.elapsedActiveMs)
        monitorCard.visibility = View.VISIBLE
        monitorResFps.text = getString(
            R.string.monitor_res_fps,
            "${telemetry.width}×${telemetry.height}",
            telemetry.effectiveFps,
            telemetry.configuredFps,
        )
        val mbps = String.format(Locale.US, "%.1f", telemetry.bitrateBps / 1_000_000.0)
        monitorBitrate.text = getString(R.string.monitor_bitrate, mbps)

        monitorAudio.text = when {
            telemetry.audioSilent -> getString(R.string.monitor_audio_silent)
            telemetry.audioActive -> getString(
                R.string.monitor_audio_active,
                getString(telemetry.audioSource.labelRes),
            )
            else -> getString(R.string.monitor_audio_off)
        }
        monitorEncoder.text = when (telemetry.encoderState) {
            RecordingTelemetry.STATE_RUNNING -> getString(R.string.monitor_encoder_running)
            RecordingTelemetry.STATE_PAUSED -> getString(R.string.monitor_encoder_paused)
            RecordingTelemetry.STATE_ERROR -> getString(R.string.monitor_encoder_error)
            else -> getString(R.string.monitor_encoder_ready)
        }
        if (!telemetry.lastError.isNullOrBlank()) {
            monitorError.visibility = View.VISIBLE
            monitorError.text = telemetry.lastError
        } else {
            monitorError.visibility = View.GONE
        }
    }

    private fun applyState(state: UiState) {
        uiState = state
        val textPrimary = ThemeHelper.resolveColor(this, R.attr.srTextPrimary)
        val recordingAccent = ThemeHelper.resolveColor(this, R.attr.srRecordingAccent)
        val pausedAccent = ThemeHelper.resolveColor(this, R.attr.srPausedAccent)

        when (state) {
            UiState.READY -> {
                stateLabel.setText(R.string.state_ready)
                stateLabel.setTextColor(textPrimary)
                stateHint.setText(R.string.hint_ready)
                statusDot.setBackgroundResource(R.drawable.status_dot_ready)
                recordButton.setImageResource(R.drawable.ic_record)
                recordButton.setBackgroundResource(R.drawable.fab_background)
                recordButton.contentDescription = getString(R.string.record_start_description)
                homeTimer.visibility = View.GONE
                activeControlsRow.visibility = View.GONE
                monitorCard.visibility = View.GONE
            }
            UiState.REQUESTING -> {
                stateLabel.setText(R.string.state_requesting)
                stateLabel.setTextColor(textPrimary)
                stateHint.setText(R.string.hint_requesting)
                statusDot.setBackgroundResource(R.drawable.status_dot_ready)
                recordButton.setImageResource(R.drawable.ic_record)
                recordButton.setBackgroundResource(R.drawable.fab_background)
                homeTimer.visibility = View.GONE
                activeControlsRow.visibility = View.GONE
                monitorCard.visibility = View.GONE
            }
            UiState.SESSION -> {
                stateLabel.setText(R.string.state_session)
                stateLabel.setTextColor(textPrimary)
                stateHint.setText(R.string.hint_session)
                statusDot.setBackgroundResource(R.drawable.status_dot_ready)
                recordButton.setImageResource(R.drawable.ic_record)
                recordButton.setBackgroundResource(R.drawable.fab_background)
                recordButton.contentDescription = getString(R.string.action_start_recording)
                homeTimer.visibility = View.GONE
                activeControlsRow.visibility = View.VISIBLE
                pauseResumeButton.visibility = View.GONE
                endSessionButton.visibility = View.VISIBLE
                monitorCard.visibility = View.GONE
            }
            UiState.RECORDING -> {
                stateLabel.setText(R.string.state_recording)
                stateLabel.setTextColor(recordingAccent)
                stateHint.setText(R.string.hint_recording)
                statusDot.setBackgroundResource(R.drawable.status_dot_recording)
                recordButton.setImageResource(R.drawable.ic_stop)
                recordButton.setBackgroundResource(R.drawable.fab_background_stop)
                recordButton.contentDescription = getString(R.string.record_stop_description)
                homeTimer.visibility = View.VISIBLE
                activeControlsRow.visibility = View.VISIBLE
                pauseResumeButton.visibility = View.VISIBLE
                pauseResumeIcon.setImageResource(R.drawable.ic_pause)
                pauseResumeLabel.setText(R.string.action_pause)
                endSessionButton.visibility = View.VISIBLE
            }
            UiState.PAUSED -> {
                stateLabel.setText(R.string.state_paused)
                stateLabel.setTextColor(pausedAccent)
                stateHint.setText(R.string.hint_paused)
                statusDot.setBackgroundResource(R.drawable.status_dot_paused)
                recordButton.setImageResource(R.drawable.ic_stop)
                recordButton.setBackgroundResource(R.drawable.fab_background_stop)
                recordButton.contentDescription = getString(R.string.record_stop_description)
                homeTimer.visibility = View.VISIBLE
                activeControlsRow.visibility = View.VISIBLE
                pauseResumeButton.visibility = View.VISIBLE
                pauseResumeIcon.setImageResource(R.drawable.ic_play)
                pauseResumeLabel.setText(R.string.action_resume)
                endSessionButton.visibility = View.VISIBLE
            }
            UiState.STOPPED -> {
                stateLabel.setText(R.string.state_stopped)
                stateLabel.setTextColor(textPrimary)
                stateHint.setText(R.string.hint_stopped)
                statusDot.setBackgroundResource(R.drawable.status_dot_ready)
                recordButton.setImageResource(R.drawable.ic_record)
                recordButton.setBackgroundResource(R.drawable.fab_background)
                recordButton.contentDescription = getString(R.string.record_start_description)
                homeTimer.visibility = View.GONE
                activeControlsRow.visibility = View.GONE
                monitorCard.visibility = View.GONE
            }
        }

        recordButton.isEnabled = state != UiState.REQUESTING
        recordButton.alpha = if (state == UiState.REQUESTING) 0.6f else 1f
        recordButton.animate().scaleX(1f).scaleY(1f).setDuration(150L).start()
        updateStatusPulse(state)
    }

    /** Pulso suave del punto de estado mientras se graba; en reposo queda fijo. */
    private fun updateStatusPulse(state: UiState) {
        statusPulse?.cancel()
        statusPulse = null
        statusDot.alpha = 1f
        statusDot.scaleX = 1f
        statusDot.scaleY = 1f
        if (state != UiState.RECORDING) return
        statusPulse = ValueAnimator.ofFloat(1f, 0.35f).apply {
            duration = 900L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { animator ->
                val value = animator.animatedValue as Float
                statusDot.alpha = value
                val scale = 1f + (1f - value) * 0.45f
                statusDot.scaleX = scale
                statusDot.scaleY = scale
            }
            start()
        }
    }

    private fun bindRecordingsControls() {
        recordingsSearch = findViewById(R.id.recordingsSearch)
        recordingsSortButton = findViewById(R.id.recordingsSortButton)
        recordingsSelectButton = findViewById(R.id.recordingsSelectButton)
        selectionToolbar = findViewById(R.id.recordingSelectionToolbar)
        selectionCount = findViewById(R.id.recordingSelectionCount)
        shareSelectedButton = findViewById(R.id.recordingShareSelectedButton)
        deleteSelectedButton = findViewById(R.id.recordingDeleteSelectedButton)

        recordingsSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyRecordingFilters()
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        recordingsSortButton.setOnClickListener {
            recordingsSort = when (recordingsSort) {
                RecordingsSort.DATE -> RecordingsSort.SIZE
                RecordingsSort.SIZE -> RecordingsSort.DURATION
                RecordingsSort.DURATION -> RecordingsSort.DATE
            }
            applyRecordingFilters()
        }
        recordingsSelectButton.setOnClickListener { setSelectionMode(true) }
        findViewById<Button>(R.id.recordingCancelSelectionButton)
            .setOnClickListener { setSelectionMode(false) }
        shareSelectedButton.setOnClickListener { shareSelectedRecordings() }
        deleteSelectedButton.setOnClickListener { confirmDeleteSelectedRecordings() }
        updateRecordingSortLabel()
    }

    private fun updateRecordingSortLabel() {
        recordingsSortButton.setText(
            when (recordingsSort) {
                RecordingsSort.DATE -> R.string.recordings_sort_date
                RecordingsSort.SIZE -> R.string.recordings_sort_size
                RecordingsSort.DURATION -> R.string.recordings_sort_duration
            },
        )
    }

    private fun applyRecordingFilters() {
        recordingsAdapter.filter(recordingsSearch.text?.toString().orEmpty(), recordingsSort)
        updateRecordingListUi()
        updateSelectionUi(refreshRows = false)
        updateRecordingSortLabel()
    }

    private fun updateRecordingListUi() {
        val shown = recordingsAdapter.count
        val total = recordingsAdapter.totalCount
        recordingsCount.text = getString(R.string.recordings_filtered_count, shown, total)
        val empty = shown == 0
        recordingsEmpty.visibility = if (empty) View.VISIBLE else View.GONE
        recordingsList.visibility = if (empty) View.GONE else View.VISIBLE
        recordingsEmptyHint.setText(
            if (total > 0) R.string.recordings_search_no_results else R.string.recordings_empty_hint,
        )
    }

    private fun setSelectionMode(enabled: Boolean) {
        selectionMode = enabled
        if (!enabled) selectedRecordingIds.clear()
        recordingsSelectButton.visibility = if (enabled) View.GONE else View.VISIBLE
        selectionToolbar.visibility = if (enabled) View.VISIBLE else View.GONE
        updateSelectionUi()
    }

    private fun toggleRecordingSelection(id: Long) {
        if (!selectionMode) selectionMode = true
        if (!selectedRecordingIds.add(id)) selectedRecordingIds.remove(id)
        recordingsSelectButton.visibility = if (selectionMode) View.GONE else View.VISIBLE
        selectionToolbar.visibility = if (selectionMode) View.VISIBLE else View.GONE
        updateSelectionUi()
    }

    private fun updateSelectionUi(refreshRows: Boolean = true) {
        if (!::selectionToolbar.isInitialized) return
        selectionCount.text = getString(R.string.recordings_selected_count, selectedRecordingIds.size)
        shareSelectedButton.isEnabled = selectedRecordingIds.isNotEmpty()
        deleteSelectedButton.isEnabled = selectedRecordingIds.isNotEmpty()
        if (refreshRows) recordingsAdapter.notifyDataSetChanged()
    }

    private fun shareSelectedRecordings() {
        val selected = recordingsAdapter.itemsForIds(selectedRecordingIds)
        if (selected.isEmpty()) return
        try {
            val uris = ArrayList<Uri>(selected.map { it.uri })
            val clip = ClipData.newUri(contentResolver, "SmoothRec", uris.first())
            uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE)
                .setType("video/mp4")
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            intent.clipData = clip
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(intent, getString(R.string.recording_share_chooser)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.recordings_share_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmDeleteSelectedRecordings() {
        val selected = recordingsAdapter.itemsForIds(selectedRecordingIds)
        if (selected.isEmpty()) return
        AlertDialog.Builder(this)
            .setTitle(R.string.recordings_delete_selected_title)
            .setMessage(getString(R.string.recordings_delete_selected_message, selected.size))
            .setPositiveButton(R.string.recording_delete) { _, _ ->
                ioExecutor.execute {
                    var deleted = 0
                    selected.forEach { item ->
                        if (RecordingStore.deleteRecording(applicationContext, item)) {
                            deleted++
                            thumbCache.remove(item.id)
                        }
                    }
                    runOnUiThread {
                        setSelectionMode(false)
                        Toast.makeText(
                            this,
                            if (deleted > 0) getString(R.string.recordings_delete_selected_done, deleted)
                            else getString(R.string.recording_delete_error),
                            Toast.LENGTH_SHORT,
                        ).show()
                        loadRecordings()
                    }
                }
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun loadRecordings() {
        ioExecutor.execute {
            val items = RecordingStore.listRecordings(applicationContext)
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                recordingsAdapter.submit(items)
                applyRecordingFilters()
            }
        }
    }

    private fun playRecording(item: RecordingStore.RecordingItem) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(item.uri, "video/mp4")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.recording_open_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareRecording(item: RecordingStore.RecordingItem) {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("video/mp4")
            .putExtra(Intent.EXTRA_STREAM, item.uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(intent, getString(R.string.recording_share_chooser)))
    }

    private fun confirmDeleteRecording(item: RecordingStore.RecordingItem) {
        AlertDialog.Builder(this)
            .setTitle(R.string.recording_delete_title)
            .setMessage(getString(R.string.recording_delete_message, item.displayName))
            .setPositiveButton(R.string.recording_delete) { _, _ ->
                ioExecutor.execute {
                    val ok = RecordingStore.deleteRecording(applicationContext, item)
                    if (ok) thumbCache.remove(item.id)
                    runOnUiThread {
                        Toast.makeText(
                            this,
                            if (ok) R.string.recording_deleted else R.string.recording_delete_error,
                            Toast.LENGTH_SHORT,
                        ).show()
                        loadRecordings()
                    }
                }
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private inner class RecordingsAdapter : BaseAdapter() {
        private val allItems = ArrayList<RecordingStore.RecordingItem>()
        private val items = ArrayList<RecordingStore.RecordingItem>()
        private val pendingThumbs = LongSparseArray<Boolean>()
        private var thumbRequests = 0
        private var thumbDuplicates = 0

        fun submit(newItems: List<RecordingStore.RecordingItem>) {
            CaptureDiagnostics.log(
                "UI: miniaturas del lote anterior peticiones=$thumbRequests " +
                    "duplicadasEvitadas=$thumbDuplicates",
            )
            thumbRequests = 0
            thumbDuplicates = 0
            allItems.clear()
            allItems.addAll(newItems)
            selectedRecordingIds.retainAll(newItems.mapTo(HashSet()) { it.id })
        }

        val totalCount: Int get() = allItems.size

        fun filter(query: String, sort: RecordingsSort) {
            val cleanQuery = query.trim().lowercase(Locale.ROOT)
            val filtered = allItems.filter { it.displayName.lowercase(Locale.ROOT).contains(cleanQuery) }
            val sorted = when (sort) {
                RecordingsSort.DATE -> filtered.sortedByDescending { it.dateAddedSec }
                RecordingsSort.SIZE -> filtered.sortedByDescending { it.sizeBytes }
                RecordingsSort.DURATION -> filtered.sortedByDescending { it.durationMs }
            }
            items.clear()
            items.addAll(sorted)
            notifyDataSetChanged()
        }

        fun itemsForIds(ids: Set<Long>): List<RecordingStore.RecordingItem> =
            allItems.filter { it.id in ids }

        override fun getCount(): Int = items.size
        override fun getItem(position: Int): RecordingStore.RecordingItem = items[position]
        override fun getItemId(position: Int): Long = items[position].id

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view: View
            val holder: Holder
            if (convertView == null) {
                view = LayoutInflater.from(this@MainActivity)
                    .inflate(R.layout.item_recording, parent, false)
                holder = Holder(
                    thumb = view.findViewById(R.id.recordingThumb),
                    durationBadge = view.findViewById(R.id.recordingDurationBadge),
                    name = view.findViewById(R.id.recordingName),
                    meta = view.findViewById(R.id.recordingMeta),
                    date = view.findViewById(R.id.recordingDate),
                    playBtn = view.findViewById(R.id.recordingPlayBtn),
                    shareBtn = view.findViewById(R.id.recordingShareBtn),
                    deleteBtn = view.findViewById(R.id.recordingDeleteBtn),
                    selectCheck = view.findViewById(R.id.recordingSelectCheck),
                )
                view.tag = holder
            } else {
                view = convertView
                holder = view.tag as Holder
            }

            val item = getItem(position)
            holder.boundId = item.id
            holder.selectCheck.setOnCheckedChangeListener(null)
            holder.selectCheck.visibility = if (selectionMode) View.VISIBLE else View.GONE
            holder.selectCheck.contentDescription = getString(R.string.recordings_select_item)
            holder.selectCheck.isChecked = item.id in selectedRecordingIds
            holder.selectCheck.setOnCheckedChangeListener { _, checked ->
                if (checked != (item.id in selectedRecordingIds)) toggleRecordingSelection(item.id)
            }
            val actionsVisibility = if (selectionMode) View.GONE else View.VISIBLE
            holder.playBtn.visibility = actionsVisibility
            holder.shareBtn.visibility = actionsVisibility
            holder.deleteBtn.visibility = actionsVisibility
            holder.name.text = item.displayName
            val durationStr = formatDuration(item.durationMs)
            holder.durationBadge.text = durationStr

            val resStr = if (item.width > 0 && item.height > 0) "${item.width}×${item.height}" else "MP4"
            val sizeMb = String.format(Locale.US, "%.1f MB", item.sizeBytes / (1024.0 * 1024.0))
            holder.meta.text = getString(R.string.recording_meta_format, resStr, durationStr, sizeMb)

            val dateStr = if (item.dateAddedSec > 0L) {
                val date = Date(item.dateAddedSec * 1000L)
                "${DateFormat.getMediumDateFormat(this@MainActivity).format(date)} · " +
                    DateFormat.getTimeFormat(this@MainActivity).format(date)
            } else {
                "-"
            }
            holder.date.text = dateStr

            val cached = thumbCache.get(item.id)
            if (cached != null) {
                holder.thumb.setImageBitmap(cached)
            } else {
                holder.thumb.setImageDrawable(null)
                if (pendingThumbs.indexOfKey(item.id) >= 0) {
                    // Fling: la misma fila se ha enlazado varias veces antes de que
                    // terminara la decodificación. No encolamos otra lectura.
                    thumbDuplicates++
                } else {
                    pendingThumbs.put(item.id, true)
                    thumbRequests++
                    thumbExecutor.execute {
                        val bmp = RecordingStore.loadThumbnail(applicationContext, item)
                        this@MainActivity.runOnUiThread {
                            pendingThumbs.remove(item.id)
                            if (isDestroyed || isFinishing || bmp == null) return@runOnUiThread
                            thumbCache.put(item.id, bmp)
                            // Puede haber varias filas visibles con el mismo id;
                            // actualizamos todas las que siguen enlazadas a él.
                            for (i in 0 until recordingsList.childCount) {
                                val row = recordingsList.getChildAt(i)
                                val current = row.tag as? Holder ?: continue
                                if (current.boundId == item.id) current.thumb.setImageBitmap(bmp)
                            }
                        }
                    }
                }
            }

            view.setOnClickListener {
                if (selectionMode) toggleRecordingSelection(item.id) else playRecording(item)
            }
            view.setOnLongClickListener {
                if (!selectionMode) toggleRecordingSelection(item.id)
                true
            }
            holder.playBtn.setOnClickListener { playRecording(item) }
            holder.shareBtn.setOnClickListener { shareRecording(item) }
            holder.deleteBtn.setOnClickListener { confirmDeleteRecording(item) }

            return view
        }

        private fun formatDuration(ms: Long): String {
            val total = (ms / 1000L).toInt().coerceAtLeast(0)
            val h = total / 3600
            val m = (total % 3600) / 60
            val s = total % 60
            return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
            else String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    private class Holder(
        val thumb: ImageView,
        val durationBadge: TextView,
        val name: TextView,
        val meta: TextView,
        val date: TextView,
        val playBtn: ImageButton,
        val shareBtn: ImageButton,
        val deleteBtn: ImageButton,
        val selectCheck: CheckBox,
        var boundId: Long = -1L,
    )

    private companion object {
        const val REQUEST_MEDIA_PROJECTION = 1001
        const val REQUEST_PERMISSIONS = 1002
        const val KEY_UI_STATE = "ui_state"
        const val KEY_ACTIVE_TAB = "active_tab"
    }
}
