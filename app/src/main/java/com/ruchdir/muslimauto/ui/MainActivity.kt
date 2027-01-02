package com.ruchdir.muslimauto.ui

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DrawerState
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Language
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.luminance
import com.ruchdir.muslimauto.home.TafsirRepository
import com.ruchdir.muslimauto.state.CarAppearance
import com.ruchdir.muslimauto.ui.theme.SystemBarIcons
import androidx.compose.foundation.selection.selectable
import com.ruchdir.muslimauto.ui.theme.MuslimAutoDark
import kotlin.math.sin
import kotlin.math.abs
import kotlin.math.PI
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.key
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.semantics.stateDescription
import com.ruchdir.muslimauto.car.VoiceUiAction
import com.ruchdir.muslimauto.update.CarListing
import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruchdir.muslimauto.playback.FloatingPlayer
import com.ruchdir.muslimauto.playback.BackgroundPlayback
import com.ruchdir.muslimauto.playback.PhoneWebViewHolder
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.car.CarVoiceCommandManager
import com.ruchdir.muslimauto.car.DrivingSafetyManager
import com.ruchdir.muslimauto.car.DrivingSafetyState
import com.ruchdir.muslimauto.car.VoiceCommandState
import com.ruchdir.muslimauto.car.VoicePhase
import com.ruchdir.muslimauto.car.VoiceWakeState
import com.ruchdir.muslimauto.home.AmbientDashboardRepository
import com.ruchdir.muslimauto.state.AppLanguage
import com.ruchdir.muslimauto.state.AppStrings
import com.ruchdir.muslimauto.state.AppThemeMode
import com.ruchdir.muslimauto.state.BrowserWebViewConfig
import com.ruchdir.muslimauto.state.DashBridgeController
import com.ruchdir.muslimauto.state.DashBridgeUiState
import com.ruchdir.muslimauto.state.DashMode
import com.ruchdir.muslimauto.state.PhoneTab
import com.ruchdir.muslimauto.state.StatusBanner
import com.ruchdir.muslimauto.state.stringsFor
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors
import com.ruchdir.muslimauto.ui.theme.DashBridgeTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        if (savedInstanceState == null) handleShareIntent(intent)
        // Read ahead, so that the first visit to the Qur'an tab does not wait for it.
        lifecycleScope.launch(Dispatchers.IO) { TafsirRepository.preload(applicationContext) }
        setContent {
            val appUiState by DashBridgeController.uiState.collectAsStateWithLifecycle()
            DashBridgeTheme(themeMode = appUiState.themeMode) {
                SystemBarIcons(onLightBackground = MaterialTheme.colorScheme.background.luminance() > 0.5f)
                ActivityOverlayRoot { MuslimAutoCompanionScreen() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
            ?: return
        val link = Regex("""https?://\S+""").find(shared)?.value ?: return
        if (DashBridgeController.isAllowedUrl(link)) {
            DashBridgeController.selectPhoneTab(PhoneTab.CAR)
            DashBridgeController.requestLoadUrl(link)
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun MuslimAutoCompanionScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val uiState by DashBridgeController.uiState.collectAsStateWithLifecycle()
    val safetyState by DrivingSafetyManager.state.collectAsStateWithLifecycle()
    val voiceState by CarVoiceCommandManager.state.collectAsStateWithLifecycle()
    val wakeState by CarVoiceCommandManager.wakeState.collectAsStateWithLifecycle()
    val strings = stringsFor(uiState.language)

    // Reopening while a page is still playing in the background goes straight back to it.
    var isPhoneFullscreen by remember {
        mutableStateOf(PhoneWebViewHolder.isPlaying() || FloatingPlayer.isShowing)
    }
    var showOverlayPrompt by remember { mutableStateOf(false) }
    var isKaraokeOpen by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showAllahNames by rememberSaveable { mutableStateOf(false) }
    val reduceMotion = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
    var previewProgress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val phoneWebView = remember {
        PhoneWebViewHolder.obtain(context, uiState.isDesktopUserAgent).apply {
            setOnTouchListener { view, event ->
                if (event.action == MotionEvent.ACTION_DOWN) {
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                }
                false
            }
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): android.webkit.WebResourceResponse? {
                    com.ruchdir.muslimauto.browser.WebAdBlockManager.interceptRequest(request)?.let {
                        return it
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val url = request?.url?.toString()
                    if (com.ruchdir.muslimauto.browser.WebAdBlockManager.shouldBlockUrl(url, isMainFrame = true)) {
                        return true
                    }
                    val keep = BrowserWebViewConfig.shouldKeepInWebView(url)
                    if (keep && view != null) {
                        BrowserWebViewConfig.applyUserAgentForUrl(
                            webView = view,
                            url = url,
                            isDesktopUserAgent = DashBridgeController.uiState.value.isDesktopUserAgent
                        )
                    }
                    return !keep
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, url, isReload)
                    BrowserWebViewConfig.flushCookies()
                    if (view != null) {
                        com.ruchdir.muslimauto.browser.WebAdBlockManager.injectScriptsIfNeeded(view, url)
                    }
                    canGoBack = view?.canGoBack() == true
                    canGoForward = view?.canGoForward() == true
                    if (!url.isNullOrBlank() && (isPhoneFullscreen || !DashBridgeController.uiState.value.isCarConnected)) {
                        DashBridgeController.setCurrentUrl(url)
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    BrowserWebViewConfig.flushCookies()
                    BackgroundPlayback.injectMediaScript(view, keepVisible = true)
                    if (view != null) {
                        com.ruchdir.muslimauto.browser.WebAdBlockManager.injectScriptsIfNeeded(view, url)
                    }
                    canGoBack = view?.canGoBack() == true
                    canGoForward = view?.canGoForward() == true
                    if (!url.isNullOrBlank() && (isPhoneFullscreen || !DashBridgeController.uiState.value.isCarConnected)) {
                        DashBridgeController.setCurrentUrl(url)
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(request: android.webkit.PermissionRequest) {
                    BrowserWebViewConfig.grantProtectedMedia(request)
                }

                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    previewProgress = newProgress
                }

                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view == null) return
                    if (customFullscreenView != null) {
                        callback?.onCustomViewHidden()
                        return
                    }
                    customFullscreenView = view
                    customViewCallback = callback
                }

                override fun onHideCustomView() {
                    customFullscreenView = null
                    customViewCallback?.onCustomViewHidden()
                    customViewCallback = null
                }
            }
            BrowserWebViewConfig.loadUrl(
                webView = this,
                url = DashBridgeController.uiState.value.currentUrl,
                isDesktopUserAgent = uiState.isDesktopUserAgent
            )
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        DrivingSafetyManager.refreshPermissionState(context)
        coroutineScope.launch {
            AmbientDashboardRepository.refresh(context, uiState.language == AppLanguage.TH)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        CarVoiceCommandManager.refreshMicPermission(context)
        if (granted) {
            CarVoiceCommandManager.startListening(context)
        } else {
            val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
            DashBridgeController.setStatusBanner(
                if (isThai) "ไม่ได้รับสิทธิ์ไมโครโฟนสำหรับสั่งงานด้วยเสียง" else "Microphone permission denied",
                isError = true
            )
        }
    }

    // Asked once, on first open: these cannot be granted from the car screen while driving.
    val firstRunPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        CarVoiceCommandManager.refreshMicPermission(context)
        DrivingSafetyManager.refreshPermissionState(context)
        coroutineScope.launch {
            AmbientDashboardRepository.refresh(context, uiState.language == AppLanguage.TH)
        }
    }

    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("muslimauto_first_run", Context.MODE_PRIVATE)
        if (prefs.getBoolean("asked_permissions", false)) return@LaunchedEffect
        prefs.edit().putBoolean("asked_permissions", true).apply()
        val wanted = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
        if (wanted.isNotEmpty()) firstRunPermissionLauncher.launch(wanted.toTypedArray())
    }

    val wakePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        CarVoiceCommandManager.refreshMicPermission(context)
        if (CarVoiceCommandManager.hasMicPermission(context)) {
            CarVoiceCommandManager.setWakeWordEnabled(context, true)
        } else {
            val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
            DashBridgeController.setStatusBanner(
                if (isThai) "ต้องอนุญาตไมโครโฟนเพื่อเปิดโหมดฟังคำปลุกตลอด" else "Microphone permission required for Always-On Wake Word",
                isError = true
            )
        }
    }

    val requestWakePermissionsAndEnable = {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        wakePermissionLauncher.launch(perms)
    }

    val handleToggleWakeWord: (Boolean) -> Unit = { enable ->
        if (!enable) {
            CarVoiceCommandManager.setWakeWordEnabled(context, false)
        } else if (CarVoiceCommandManager.hasMicPermission(context)) {
            CarVoiceCommandManager.setWakeWordEnabled(context, true)
        } else {
            requestWakePermissionsAndEnable()
        }
    }

    val triggerVoiceCommand = {
        if (CarVoiceCommandManager.hasMicPermission(context)) {
            CarVoiceCommandManager.startListening(context)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(uiState.language) {
        val isThai = uiState.language == AppLanguage.TH
        AmbientDashboardRepository.refresh(context, isThai)
        while (true) {
            delay(60_000L)
            AmbientDashboardRepository.refreshIfNewDay(context, isThai)
        }
    }

    LaunchedEffect(uiState.mode, isPhoneFullscreen) {
        // Leaving the browser inside the app stops the sound, as before.
        if (uiState.mode != DashMode.BROWSER || !isPhoneFullscreen) {
            BackgroundPlayback.pauseWeb(phoneWebView)
        }
        // The page itself is paused only when it is off screen: a paused page stops drawing, so it
        // looks frozen, even when only the car screen has moved on.
        if (!isPhoneFullscreen) {
            phoneWebView.onPause()
        } else {
            phoneWebView.onResume()
            val targetUrl = DashBridgeController.uiState.value.currentUrl
            if (phoneWebView.url.isNullOrBlank() ||
                (uiState.mode == DashMode.BROWSER && uiState.isCarConnected && phoneWebView.url != targetUrl)
            ) {
                BrowserWebViewConfig.loadUrl(
                    webView = phoneWebView,
                    url = targetUrl,
                    isDesktopUserAgent = uiState.isDesktopUserAgent
                )
            }
        }
    }

    LaunchedEffect(uiState.isDesktopUserAgent) {
        BrowserWebViewConfig.applyUserAgent(
            webView = phoneWebView,
            isDesktopUserAgent = uiState.isDesktopUserAgent,
            reloadIfChanged = !uiState.isCarConnected || isPhoneFullscreen
        )
    }

    LaunchedEffect(Unit) {
        DashBridgeController.urlNavigationRequests.collect { url ->
            if (!DashBridgeController.uiState.value.isCarConnected || isPhoneFullscreen) {
                phoneWebView.onResume()
                BrowserWebViewConfig.loadUrl(
                    webView = phoneWebView,
                    url = url,
                    isDesktopUserAgent = DashBridgeController.uiState.value.isDesktopUserAgent
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        DashBridgeController.reloadRequests.collect {
            if (!DashBridgeController.uiState.value.isCarConnected || isPhoneFullscreen) {
                BrowserWebViewConfig.flushCookies()
                phoneWebView.reload()
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    DrivingSafetyManager.refreshPermissionState(context)
                    CarVoiceCommandManager.refreshMicPermission(context)
                    if (isPhoneFullscreen) phoneWebView.onResume()
                }
                Lifecycle.Event.ON_START -> PhoneWebViewHolder.returnToApp(context)
                Lifecycle.Event.ON_STOP -> {
                    if ((context as? android.app.Activity)?.isChangingConfigurations != true) {
                        // The floating window shows the page itself, not the HTML5 fullscreen view.
                        if (customFullscreenView != null && BackgroundPlayback.isWatchingVideo(phoneWebView)) {
                            customViewCallback?.onCustomViewHidden()
                            customFullscreenView = null
                            customViewCallback = null
                        }
                        PhoneWebViewHolder.floatIfWatching(context)
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    // Keep sign-ins even if the system ends the app while it is in the background.
                    BrowserWebViewConfig.flushCookies()
                    // A playing page carries on in the background (home, screen off, swipe away).
                    if (BackgroundPlayback.isWebPlaying(phoneWebView)) {
                        BackgroundPlayback.sync()
                    } else {
                        phoneWebView.onPause()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            customViewCallback?.onCustomViewHidden()
            customFullscreenView = null
            customViewCallback = null
            PhoneWebViewHolder.release()
        }
    }

    // Voice can ask for the full-screen Ayah from any tab; it is shown from the Qur'an tab.
    LaunchedEffect(Unit) {
        CarVoiceCommandManager.uiActions.collect { action ->
            when (action) {
                VoiceUiAction.OPEN_KARAOKE -> {
                    isKaraokeOpen = true
                    DashBridgeController.selectPhoneTab(PhoneTab.QURAN)
                }
                VoiceUiAction.CLOSE_KARAOKE -> isKaraokeOpen = false
                // With a car connected the car shows the places, and the phone stays where it is.
                VoiceUiAction.OPEN_NEARBY_MOSQUES, VoiceUiAction.OPEN_NEARBY_HALAL ->
                    if (!DashBridgeController.uiState.value.isCarConnected) {
                        DashBridgeController.selectPhoneTab(PhoneTab.NEARBY)
                    }
                else -> Unit
            }
        }
    }

    val isThai = uiState.language == AppLanguage.TH
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val tabState = rememberSaveableStateHolder()
    val micButton: @Composable () -> Unit = {
        VoiceMicButton(
            isListening = voiceState.phase == VoicePhase.LISTENING,
            isWakeArmed = wakeState.isListening,
            isThai = isThai,
            onClick = triggerVoiceCommand
        )
    }
    val refreshPlace: () -> Unit = {
        coroutineScope.launch {
            AmbientDashboardRepository.refresh(context, uiState.language == AppLanguage.TH)
        }
    }
    val requestLocationAndRefresh: () -> Unit = {
        if (AmbientDashboardRepository.hasLocationPermission(context)) {
            refreshPlace()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
        }
    }
    // Leaving Home by voice or a shared link must not leave the menu lying open over another tab.
    LaunchedEffect(uiState.phoneTab) {
        if (uiState.phoneTab != PhoneTab.HOME) drawerState.close()
    }
    val openFromMenu: (() -> Unit) -> Unit = { action ->
        coroutineScope.launch { drawerState.close() }
        action()
    }

    ModalNavigationDrawer(
        // The full-screen browser covers this, so a screen reader should not reach it.
        modifier = if (isPhoneFullscreen) Modifier.clearAndSetSemantics {} else Modifier,
        drawerState = drawerState,
        // Opened only by its button, so that swiping along the Du'a names does not pull it out.
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            PhoneMenuDrawer(
                drawerState = drawerState,
                strings = strings,
                isThai = isThai,
                onSwitchLanguage = {
                    DashBridgeController.setLanguage(if (isThai) AppLanguage.EN else AppLanguage.TH)
                },
                onOpenAllahNames = { openFromMenu { showAllahNames = true } },
                onOpenSettings = { openFromMenu { showSettingsSheet = true } },
                onOpenCarGuide = { openFromMenu { DashBridgeController.selectPhoneTab(PhoneTab.CAR) } }
            )
        }
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                MinimalBottomAppBar(
                    activeTab = uiState.phoneTab,
                    strings = strings,
                    isThai = isThai,
                    onSelectTab = { selected ->
                        DashBridgeController.selectPhoneTab(selected)
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Each tab has its own top bar, with the microphone always at the end of it.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    AnimatedContent(
                        targetState = uiState.phoneTab,
                        transitionSpec = { phoneTabTransition(initialState, targetState) },
                        label = "phone tab"
                    ) { tab -> tabState.SaveableStateProvider(tab) {
                    when (tab) {
                        PhoneTab.HOME -> Column(modifier = Modifier.fillMaxSize()) {
                            PhoneTopBar(
                                title = strings.appTitle,
                                leading = {
                                    IconButton(onClick = { coroutineScope.launch { drawerState.open() } }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Menu,
                                            contentDescription = if (isThai) "เมนู" else "Menu",
                                            tint = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                },
                                actions = {
                                    UpdateButton(isThai = isThai)
                                    micButton()
                                }
                            )
                            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                                HomeLandingWorkspace(
                                    uiState = uiState,
                                    strings = strings,
                                    onRequestLocationAndRefresh = requestLocationAndRefresh,
                                    onRefreshOnly = refreshPlace
                                )
                            }
                        }

                        PhoneTab.QURAN -> QuranWorkspace(
                            uiState = uiState,
                            strings = strings,
                            isKaraokeOpen = isKaraokeOpen,
                            onKaraokeOpenChange = { isKaraokeOpen = it },
                            topBarEnd = micButton
                        )

                        PhoneTab.DUA -> DuaWorkspace(language = uiState.language, topBarEnd = micButton)

                        PhoneTab.QIBLA -> QiblaWorkspace(
                            strings = strings,
                            isThai = isThai,
                            onLocationClick = requestLocationAndRefresh,
                            onRefreshClick = refreshPlace,
                            topBarEnd = micButton
                        )

                        PhoneTab.NEARBY -> NearbyWorkspace(
                            strings = strings,
                            isThai = isThai,
                            onLocationClick = requestLocationAndRefresh,
                            onRefreshClick = refreshPlace,
                            topBarEnd = micButton
                        )

                        PhoneTab.CAR -> Column(modifier = Modifier.fillMaxSize()) {
                            PhoneTopBar(title = if (isThai) "จอรถ" else "Car screen", actions = micButton)
                            CarScreenWorkspace(
                                uiState = uiState,
                                strings = strings,
                                modifier = Modifier.weight(1f),
                                onOpenYouTube = { typed ->
                                    DashBridgeController.requestLoadUrl(typed)
                                    if (!uiState.isCarConnected) {
                                        isPhoneFullscreen = true
                                    }
                                },
                                onOpenFullscreen = { isPhoneFullscreen = true },
                                onOpenYtActivate = {
                                    openInChromeCustomTab(context, DashBridgeController.YOUTUBE_ACTIVATE_URL)
                                }
                            )
                        }
                    }
                    } }
                }

                // Under the page, so that it never pushes a top bar down.
                uiState.statusBanner?.let { banner ->
                    StatusAlertBanner(
                        banner = banner,
                        strings = strings,
                        onDismiss = { DashBridgeController.setStatusBanner(null) }
                    )
                }
            }
        }
    }

    // Not over a video that is filling the screen.
    if (!isPhoneFullscreen) UpdatePrompt(isThai = isThai)

    if (voiceState.isVisible) {
        PhoneVoiceCommandDialog(
            state = voiceState,
            isThai = uiState.language == AppLanguage.TH,
            onRequestPermission = {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onRetry = triggerVoiceCommand,
            onDismiss = { CarVoiceCommandManager.cancelListening() }
        )
    }

    if (showAllahNames) {
        ActivityOverlay(onDismiss = { showAllahNames = false }) {
            AsmaulHusnaPage(isThai = uiState.language == AppLanguage.TH, onClose = { showAllahNames = false })
        }
    }

    if (showSettingsSheet) {
        SettingsScreen(
            title = strings.settingsTitle,
            isThai = uiState.language == AppLanguage.TH,
            onOpenAndroidAutoGuide = {
                showSettingsSheet = false
                DashBridgeController.selectPhoneTab(PhoneTab.CAR)
            },
            onDismiss = { showSettingsSheet = false }
        ) { page ->
        SettingsPageContent(
            page = page,
            language = uiState.language,
            themeMode = uiState.themeMode,
            safetyState = safetyState,
            wakeState = wakeState,
            isCarConnected = uiState.isCarConnected,
            strings = strings,
            onSelectLanguage = { lang -> DashBridgeController.setLanguage(lang) },
            onSelectThemeMode = { theme -> DashBridgeController.setThemeMode(theme) },
            onRequestLocationPermission = {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            onToggleWakeWord = handleToggleWakeWord,
            onToggleWakeAutoOnCar = { auto ->
                CarVoiceCommandManager.setWakeAutoOnCarConnect(context, auto)
            },
            onSaveWakeNames = { names ->
                CarVoiceCommandManager.setWakeNames(context, names)
            },
            onRequestMicPermission = requestWakePermissionsAndEnable
        )
        }
    }

    LaunchedEffect(isPhoneFullscreen) {
        // Offer the floating window once, the first time the phone browser is used.
        val prefs = context.getSharedPreferences("muslimauto_floating_player", Context.MODE_PRIVATE)
        if (isPhoneFullscreen && !FloatingPlayer.canShow(context) && !prefs.getBoolean("asked", false)) {
            prefs.edit().putBoolean("asked", true).apply()
            showOverlayPrompt = true
        }
    }

    if (isPhoneFullscreen) {
        MuslimAutoDark {
            SystemBarIcons(onLightBackground = false)
            PhoneBrowserFullscreenDialog(
                uiState = uiState,
                strings = strings,
                webView = phoneWebView,
                progress = previewProgress,
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                onGoBack = { if (phoneWebView.canGoBack()) phoneWebView.goBack() },
                onGoForward = { if (phoneWebView.canGoForward()) phoneWebView.goForward() },
                onReload = { phoneWebView.reload() },
                onLoadUrl = { url -> DashBridgeController.requestLoadUrl(url) },
                onToggleDesktopUa = {
                    DashBridgeController.setDesktopUserAgent(!uiState.isDesktopUserAgent)
                },
                onOpenYtActivate = {
                    openInChromeCustomTab(context, DashBridgeController.YOUTUBE_ACTIVATE_URL)
                },
                onClose = {
                    BrowserWebViewConfig.flushCookies()
                    val currentPhoneUrl = phoneWebView.url
                        ?.takeIf { BrowserWebViewConfig.shouldKeepInWebView(it) }
                    isPhoneFullscreen = false
                    if (uiState.isCarConnected) {
                        if (!currentPhoneUrl.isNullOrBlank()) {
                            DashBridgeController.requestLoadUrl(currentPhoneUrl)
                        } else {
                            DashBridgeController.requestReload()
                        }
                    }
                }
            )
        }
    }

    if (showOverlayPrompt) {
        val isThai = uiState.language == AppLanguage.TH
        AlertDialog(
            onDismissRequest = { showOverlayPrompt = false },
            title = { Text(if (isThai) "วิดีโอจอเล็กเมื่อออกจากแอพ" else "Floating video") },
            text = {
                Text(
                    if (isThai) {
                        "อนุญาต \"แสดงทับแอพอื่น\" ให้ Muslim Auto เพื่อดูวิดีโอในจอเล็กที่ลากและย่อขยายได้ " +
                            "เปิดทีหลังได้ที่ ตั้งค่า"
                    } else {
                        "Allow Muslim Auto to \"Display over other apps\" to keep watching in a small window " +
                            "you can drag and resize. You can also turn this on later in Settings."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showOverlayPrompt = false
                        openOverlayPermission(context)
                    }
                ) { Text(if (isThai) "อนุญาต" else "Allow") }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayPrompt = false }) {
                    Text(if (isThai) "ไว้ก่อน" else "Not now")
                }
            }
        )
    }

    customFullscreenView?.let { videoView ->
        Dialog(
            onDismissRequest = {
                customViewCallback?.onCustomViewHidden()
                customFullscreenView = null
                customViewCallback = null
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = {
                        detachFromParent(videoView)
                        videoView
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/** The new tab slides in a little way from the side its button is on, as the old one fades. */
private fun phoneTabTransition(from: PhoneTab, to: PhoneTab): ContentTransform {
    val side = if (to.ordinal > from.ordinal) 1 else -1
    val slide = tween<IntOffset>(300, easing = FastOutSlowInEasing)
    return (fadeIn(tween(220, delayMillis = 60)) + slideInHorizontally(slide) { side * it / 8 }) togetherWith
        (fadeOut(tween(90)) + slideOutHorizontally(slide) { -side * it / 16 })
}

private fun openOverlayPermission(context: Context) {
    runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
        )
    }
}

private fun detachFromParent(view: View) {
    (view.parent as? ViewGroup)?.removeView(view)
    view.layoutParams = FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.MATCH_PARENT
    )
}

/** What is used now and then: the 99 names, the language, the settings and how to set up the car. */
@Composable
private fun PhoneMenuDrawer(
    drawerState: DrawerState,
    strings: AppStrings,
    isThai: Boolean,
    onSwitchLanguage: () -> Unit,
    onOpenAllahNames: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCarGuide: () -> Unit
) {
    ModalDrawerSheet(
        drawerState = drawerState,
        modifier = Modifier.width(300.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = strings.appTitle,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            NavigationDrawerItem(
                label = { Text(if (isThai) "99 พระนามของอัลลอฮ์" else "99 Names of Allah") },
                icon = { Icon(Icons.Rounded.Star, contentDescription = null) },
                selected = false,
                onClick = onOpenAllahNames
            )
            NavigationDrawerItem(
                label = { Text(if (isThai) "Switch to English" else "เปลี่ยนเป็นภาษาไทย") },
                icon = { Icon(Icons.Rounded.Language, contentDescription = null) },
                selected = false,
                onClick = onSwitchLanguage
            )
            NavigationDrawerItem(
                label = { Text(strings.settingsContentDesc) },
                icon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_nav_settings),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                },
                selected = false,
                onClick = onOpenSettings
            )
            NavigationDrawerItem(
                label = { Text(strings.androidAutoGuideLabel) },
                icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                selected = false,
                onClick = onOpenCarGuide
            )
        }
    }
}

/** Rings spread out while the phone listens and bars move while it answers. */
@Composable
private fun VoiceActivityIndicator(state: VoiceCommandState, accent: Color) {
    val listening = state.phase == VoicePhase.LISTENING && !state.speaking
    val speaking = state.phase == VoicePhase.LISTENING && state.speaking
    val wave by rememberInfiniteTransition(label = "voice").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1600, easing = LinearEasing)),
        label = "wave"
    )
    Box(modifier = Modifier.size(112.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val core = 30.dp.toPx()
            val outer = size.minDimension / 2f - 2.dp.toPx()
            val line = Stroke(width = 2.dp.toPx())
            if (listening) {
                repeat(3) { ring ->
                    val spread = (wave + ring / 3f) % 1f
                    drawCircle(accent.copy(alpha = (1f - spread) * 0.75f), core + (outer - core) * spread, style = line)
                }
            }
            val swell = if (listening) 1f + state.rmsLevel.coerceIn(0f, 1f) * 0.2f else 1f
            drawCircle(accent.copy(alpha = 0.18f), core * swell)
            drawCircle(accent, core * swell, style = line)
            if (speaking) {
                repeat(5) { bar ->
                    val height = core * (0.2f + 0.76f * abs(sin(2.0 * PI * (wave + bar * 0.17))).toFloat())
                    val x = center.x + (bar - 2) * core * 0.28f
                    drawLine(
                        color = accent,
                        start = Offset(x, center.y - height / 2f),
                        end = Offset(x, center.y + height / 2f),
                        strokeWidth = core * 0.14f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        if (!speaking) {
            Icon(
                painter = painterResource(id = R.drawable.ic_car_mic),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun PhoneVoiceCommandDialog(
    state: VoiceCommandState,
    isThai: Boolean,
    onRequestPermission: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val accentColor = when (state.phase) {
        VoicePhase.LISTENING -> MuslimAutoColors.AccentCyan
        VoicePhase.SUCCESS -> MuslimAutoColors.StatusGreen
        VoicePhase.ERROR -> Color(0xFFEF4444)
        VoicePhase.IDLE -> MuslimAutoColors.AccentCyan
    }
    val titleText = when (state.phase) {
        VoicePhase.LISTENING -> when {
            state.speaking -> if (isThai) "กำลังตอบรับ" else "Answering"
            else -> if (isThai) "กำลังฟังคำสั่งเสียง..." else "Listening..."
        }
        VoicePhase.SUCCESS -> if (isThai) "ดำเนินการแล้ว" else "Command Executed"
        VoicePhase.ERROR -> if (isThai) "สั่งงานด้วยเสียงไม่สำเร็จ" else "Voice Command Error"
        VoicePhase.IDLE -> ""
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = true)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VoiceActivityIndicator(state = state, accent = accentColor)

                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium,
                    color = accentColor,
                    textAlign = TextAlign.Center
                )

                if (state.liveTranscript.isNotBlank()) {
                    Text(
                        text = "“${state.liveTranscript}”",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                }

                if (state.resultFeedback.isNotBlank()) {
                    Text(
                        text = state.resultFeedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    if (state.needsMicPermission) {
                        Button(
                            onClick = onRequestPermission,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(if (isThai) "อนุญาตไมโครโฟน" else "Allow Mic")
                        }
                    } else if (state.phase != VoicePhase.LISTENING) {
                        FilledTonalButton(
                            onClick = onRetry,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(if (isThai) "พูดอีกครั้ง" else "Try Again")
                        }
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(if (isThai) "ปิด" else "Close")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MinimalBottomAppBar(
    activeTab: PhoneTab,
    strings: AppStrings,
    isThai: Boolean,
    onSelectTab: (PhoneTab) -> Unit
) {
    // A dot on the car tab while the car cannot see the app.
    val context = LocalContext.current
    var carSeesApp by remember { mutableStateOf(CarListing.source(context).shownOnCar) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { carSeesApp = CarListing.source(context).shownOnCar }
    val showLabels = CarAppearance.state.collectAsStateWithLifecycle().value.showMenuLabels
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // Six names in large text would break mid-word in one line, so they take two.
            val perRow = if (showLabels && LocalDensity.current.fontScale > 1.3f) 3 else 6
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .heightIn(min = if (showLabels) 64.dp else 56.dp)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalArrangement = Arrangement.Center,
                maxItemsInEachRow = perRow
            ) {
                MinimalNavItem(
                    iconRes = R.drawable.ic_nav_home,
                    label = strings.tabHome,
                    selected = activeTab == PhoneTab.HOME,
                    motion = NavMotion.POP,
                    showLabel = showLabels,
                    showStatusDot = false,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTab(PhoneTab.HOME) }
                )
                MinimalNavItem(
                    iconRes = R.drawable.ic_nav_quran,
                    label = if (isThai) "อัลกุรอาน" else "Qur'an",
                    selected = activeTab == PhoneTab.QURAN,
                    motion = NavMotion.TURN,
                    showLabel = showLabels,
                    showStatusDot = false,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTab(PhoneTab.QURAN) }
                )
                MinimalNavItem(
                    iconRes = R.drawable.ic_nav_dua,
                    label = if (isThai) "ดุอาอ์" else "Du'a",
                    selected = activeTab == PhoneTab.DUA,
                    motion = NavMotion.RISE,
                    showLabel = showLabels,
                    showStatusDot = false,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTab(PhoneTab.DUA) }
                )
                MinimalNavItem(
                    iconRes = R.drawable.ic_nav_qibla,
                    label = if (isThai) "กิบลัต" else "Qibla",
                    selected = activeTab == PhoneTab.QIBLA,
                    motion = NavMotion.SPIN,
                    showLabel = showLabels,
                    showStatusDot = false,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTab(PhoneTab.QIBLA) }
                )
                MinimalNavItem(
                    iconRes = R.drawable.ic_nav_nearby,
                    label = if (isThai) "ใกล้ตัว" else "Nearby",
                    selected = activeTab == PhoneTab.NEARBY,
                    motion = NavMotion.DROP,
                    showLabel = showLabels,
                    showStatusDot = false,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTab(PhoneTab.NEARBY) }
                )
                MinimalNavItem(
                    iconRes = R.drawable.ic_nav_car,
                    label = if (isThai) "จอรถ" else "Car screen",
                    selected = activeTab == PhoneTab.CAR,
                    motion = NavMotion.DRIVE,
                    showLabel = showLabels,
                    showStatusDot = !carSeesApp,
                    statusDescription = if (carSeesApp) null else {
                        if (isThai) "จอรถยังมองไม่เห็นแอพ" else "The car can't see the app yet"
                    },
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTab(PhoneTab.CAR) }
                )
            }
        }
    }
}

/** How a tab's icon arrives when it is chosen. */
private enum class NavMotion { POP, TURN, RISE, SPIN, DROP, DRIVE }

@Composable
private fun MinimalNavItem(
    iconRes: Int,
    label: String,
    selected: Boolean,
    motion: NavMotion,
    showLabel: Boolean,
    showStatusDot: Boolean,
    modifier: Modifier = Modifier,
    statusDescription: String? = null,
    onClick: () -> Unit
) {
    val tintColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "tab colour"
    )
    val rule by animateDpAsState(
        targetValue = if (selected) 32.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "tab rule"
    )
    // 0 as the tab is chosen, 1 at rest. It only plays on a change, not when the bar is first shown.
    val arrival = remember { Animatable(1f) }
    var wasSelected by remember { mutableStateOf(selected) }
    LaunchedEffect(selected) {
        val chosen = selected && !wasSelected
        wasSelected = selected
        if (chosen) {
            arrival.snapTo(0f)
            arrival.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
        } else {
            arrival.snapTo(1f)
        }
    }
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics {
                // The name is still read out when it is not shown.
                if (!showLabel) contentDescription = label
                if (statusDescription != null) stateDescription = statusDescription
            }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (showLabel) 2.dp else 8.dp)
    ) {
        // A rule over the tab in use, so it does not rest on colour alone.
        Box(
            modifier = Modifier
                .width(rule.coerceAtLeast(0.dp))
                .height(2.dp)
                .background(tintColor)
        )
        Box(
            contentAlignment = Alignment.TopEnd,
            modifier = Modifier.graphicsLayer {
                val left = 1f - arrival.value
                when (motion) {
                    NavMotion.POP -> {
                        scaleX = 1f - 0.35f * left
                        scaleY = 1f - 0.35f * left
                    }
                    // A page turning.
                    NavMotion.TURN -> rotationY = -80f * left
                    // Hands being raised.
                    NavMotion.RISE -> translationY = 10.dp.toPx() * left
                    // A needle swinging round.
                    NavMotion.SPIN -> rotationZ = -120f * left
                    // A pin dropping.
                    NavMotion.DROP -> translationY = -12.dp.toPx() * left
                    // Driving in.
                    NavMotion.DRIVE -> translationX = -18.dp.toPx() * left
                }
            }
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = tintColor,
                modifier = Modifier.size(if (showLabel) 22.dp else 26.dp)
            )
            if (showStatusDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MuslimAutoColors.StatusAmber)
                )
            }
        }
        if (showLabel) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tintColor,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatusAlertBanner(
    banner: StatusBanner,
    strings: AppStrings,
    onDismiss: () -> Unit
) {
    val accentColor = if (banner.isError) MuslimAutoColors.StatusRed else MuslimAutoColors.AccentCyan
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (banner.isError) Icons.Rounded.WarningAmber else Icons.Rounded.Info,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = accentColor
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = banner.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.closeLabel,
                    tint = MuslimAutoColors.TextSecondary
                )
            }
        }
    }
}

/** Collapsed by default: only needed when Google refuses to sign in inside the app. */
@Composable
private fun YouTubeSection(
    uiState: DashBridgeUiState,
    strings: AppStrings,
    onOpen: (String) -> Unit,
    onOpenFullscreen: () -> Unit,
    onOpenYtActivate: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val isThai = uiState.language == AppLanguage.TH
    val submit = {
        focusManager.clearFocus()
        onOpen(query)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "YouTube",
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(if (isThai) "ค้นหาใน YouTube หรือวางลิงก์" else "Search YouTube or paste a link") },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(imageVector = Icons.Rounded.Clear, contentDescription = strings.clearLabel)
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { submit() }),
            shape = RoundedCornerShape(8.dp)
        )

        Button(
            onClick = submit,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Icon(
                imageVector = if (uiState.isCarConnected) Icons.Rounded.DirectionsCar else Icons.Rounded.Fullscreen,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                if (uiState.isCarConnected) {
                    if (isThai) "เปิดบนจอรถ" else "Open on the car"
                } else {
                    if (isThai) "เปิด YouTube" else "Open YouTube"
                }
            )
        }

        if (uiState.isCarConnected) {
            FilledTonalButton(
                onClick = onOpenFullscreen,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhoneAndroid,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.openOnPhoneToLogin)
            }
        }

        YouTubeSignInHelp(
            isThai = isThai,
            strings = strings,
            onOpenYoutubeTv = { onOpen(DashBridgeController.YOUTUBE_TV_URL) },
            onOpenYtActivate = onOpenYtActivate
        )
    }
}

@Composable
private fun YouTubeSignInHelp(
    isThai: Boolean,
    strings: AppStrings,
    onOpenYoutubeTv: () -> Unit,
    onOpenYtActivate: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MuslimAutoColors.SurfaceBase,
        border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isThai) "ล็อกอิน YouTube ไม่ได้?" else "Can't sign in to YouTube?",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (expanded) {
                        if (isThai) "ซ่อน" else "Hide"
                    } else {
                        if (isThai) "ดูวิธี" else "Show"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MuslimAutoColors.AccentCyan
                )
            }
            if (expanded) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.loginSyncHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextSecondary
                    )
                    OutlinedButton(
                        onClick = onOpenYoutubeTv,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) { Text(strings.openYoutubeTvBtn) }
                    OutlinedButton(
                        onClick = onOpenYtActivate,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) { Text(strings.activateInChromeBtn) }
                }
            }
        }
    }
}

@Composable
private fun PhoneBrowserFullscreenDialog(
    uiState: DashBridgeUiState,
    strings: AppStrings,
    webView: WebView,
    progress: Int,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onReload: () -> Unit,
    onLoadUrl: (String) -> Unit,
    onToggleDesktopUa: () -> Unit,
    onOpenYtActivate: () -> Unit,
    onClose: () -> Unit
) {
    var urlDraft by remember(uiState.currentUrl) { mutableStateOf(uiState.currentUrl) }
    var isEditingUrl by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    BackHandler(onBack = onClose)

    val isThai = uiState.language == AppLanguage.TH
    // Drawn in the activity window, not a Dialog window, which could overhang the bottom of the
    // screen and hide the site's own bottom menu. The Surface blocks touches to the app below.
    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0F2D2E)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Sleek single-row browser toolbar with expandable URL pill
            Surface(
                color = Color(0xFF0F2D2E),
                tonalElevation = 2.dp
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isEditingUrl) {
                            IconButton(onClick = onGoBack, enabled = canGoBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = strings.backLabel,
                                    tint = if (canGoBack) Color.White else MuslimAutoColors.TextSecondary
                                )
                            }
                            IconButton(onClick = onGoForward, enabled = canGoForward) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = strings.forwardLabel,
                                    tint = if (canGoForward) Color.White else MuslimAutoColors.TextSecondary
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 38.dp)
                                    .clickable(role = Role.Button) {
                                        urlDraft = uiState.currentUrl
                                        isEditingUrl = true
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF0F2D2E),
                                border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = extractHostLabel(uiState.currentUrl),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = onReload) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = strings.reloadLabel,
                                    tint = Color.White
                                )
                            }
                            Box {
                                IconButton(onClick = { showMoreMenu = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = if (uiState.language == AppLanguage.TH) "ตัวเลือก" else "Options",
                                        tint = Color.White
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (uiState.isDesktopUserAgent) {
                                                    strings.desktopModeLabel
                                                } else {
                                                    strings.mobileModeLabel
                                                }
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (uiState.isDesktopUserAgent) {
                                                    Icons.Rounded.DesktopWindows
                                                } else {
                                                    Icons.Rounded.PhoneAndroid
                                                },
                                                contentDescription = null,
                                                tint = if (uiState.isDesktopUserAgent) {
                                                    MuslimAutoColors.AccentCyan
                                                } else {
                                                    MuslimAutoColors.TextSecondary
                                                }
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onToggleDesktopUa()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.openYoutubeTvBtn) },
                                        onClick = {
                                            showMoreMenu = false
                                            onLoadUrl(DashBridgeController.YOUTUBE_TV_URL)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.activateInChromeBtn) },
                                        onClick = {
                                            showMoreMenu = false
                                            onOpenYtActivate()
                                        }
                                    )
                                }
                            }
                            if (uiState.isCarConnected) {
                                TextButton(
                                    onClick = onClose,
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DirectionsCar,
                                        contentDescription = null,
                                        tint = MuslimAutoColors.AccentCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = strings.sendToCarDisplay,
                                        color = MuslimAutoColors.AccentCyan,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            } else {
                                IconButton(onClick = onClose) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = strings.closeLabel,
                                        tint = Color.White
                                    )
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = urlDraft,
                                onValueChange = { urlDraft = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 6.dp)
                                    .semantics { contentDescription = strings.urlLabel },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall,
                                trailingIcon = {
                                    if (urlDraft.isNotEmpty()) {
                                        IconButton(onClick = { urlDraft = "" }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Clear,
                                                contentDescription = strings.clearLabel
                                            )
                                        }
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Go
                                ),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        focusManager.clearFocus()
                                        isEditingUrl = false
                                        onLoadUrl(urlDraft)
                                    }
                                ),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color(0xFF0F2D2E),
                                    unfocusedContainerColor = Color(0xFF0F2D2E),
                                    focusedBorderColor = MuslimAutoColors.AccentCyan,
                                    unfocusedBorderColor = MuslimAutoColors.BorderSubtle
                                )
                            )
                            TextButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    isEditingUrl = false
                                    onLoadUrl(urlDraft)
                                }
                            ) {
                                Text("Go", color = MuslimAutoColors.AccentCyan)
                            }
                            IconButton(onClick = { isEditingUrl = false }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = strings.cancelLabel,
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    val isGoogleLoginPage = uiState.currentUrl.contains("accounts.google.com", ignoreCase = true)
                    val isTvMode = BrowserWebViewConfig.isYouTubeTvUrl(uiState.currentUrl)
                    if (isGoogleLoginPage || isTvMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isGoogleLoginPage) {
                                FilledTonalButton(
                                    onClick = { onLoadUrl(DashBridgeController.YOUTUBE_TV_URL) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = strings.openYoutubeTvBtn,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = onOpenYtActivate,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = strings.activateInChromeBtn,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (progress in 1..99) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // A new generation re-attaches the WebView after the floating player hands it back.
            key(PhoneWebViewHolder.attachGeneration) {
                AndroidView(
                    factory = {
                        detachFromParent(webView)
                        webView
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsPageContent(
    page: SettingsPage,
    language: AppLanguage,
    themeMode: AppThemeMode,
    safetyState: DrivingSafetyState,
    wakeState: VoiceWakeState,
    isCarConnected: Boolean,
    strings: AppStrings,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleWakeAutoOnCar: (Boolean) -> Unit,
    onSaveWakeNames: (String) -> Unit,
    onRequestMicPermission: () -> Unit
) {
    val isThai = language == AppLanguage.TH
    var wakeNameDraft by remember(wakeState.wakeNamesRaw) { mutableStateOf(wakeState.wakeNamesRaw) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (page == SettingsPage.WEB) {
            val context = LocalContext.current
            OutlinedButton(
                onClick = { openOverlayPermission(context) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    if (isThai) "วิดีโอจอเล็ก: อนุญาตแสดงทับแอพอื่น" else "Floating video: display over other apps"
                )
            }
        }

        if (page == SettingsPage.LOOK) {
        MenuNameSetting(isThai = isThai)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = strings.languageLabel,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = strings.languageSubLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                AppLanguage.entries.forEachIndexed { idx, lang ->
                    SegmentedButton(
                        selected = language == lang,
                        onClick = { onSelectLanguage(lang) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = AppLanguage.entries.size
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            activeBorderColor = MaterialTheme.colorScheme.primary,
                            inactiveContainerColor = MaterialTheme.colorScheme.surface,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            inactiveBorderColor = MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Text(lang.displayLabel)
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = strings.themeLabel,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall
            )
            val themeOptions = listOf(
                AppThemeMode.DARK to strings.themeDark,
                AppThemeMode.LIGHT to strings.themeLight,
                AppThemeMode.SYSTEM to strings.themeSystem
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                themeOptions.forEachIndexed { idx, (mode, label) ->
                    SegmentedButton(
                        selected = themeMode == mode,
                        onClick = { onSelectThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = themeOptions.size
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            activeBorderColor = MaterialTheme.colorScheme.primary,
                            inactiveContainerColor = MaterialTheme.colorScheme.surface,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            inactiveBorderColor = MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        }

        if (page == SettingsPage.CAR) {
            CarMenuSettings(isThai = isThai)
            NightDimmerSettingsCard(isThai = isThai)
        }

        if (page == SettingsPage.DRIVING) {

        // GPS Speedometer & Driving Safety Video Lock Card
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MuslimAutoColors.SurfaceBase,
            border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isThai) "มาตรวัดความเร็วและความปลอดภัย" else "Speedometer & Driving Safety",
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleSmall
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = safetyState.showSpeedometer,
                            role = Role.Switch,
                            onValueChange = { on -> DrivingSafetyManager.setShowSpeedometer(on) }
                        )
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isThai) "แสดงมาตรวัดความเร็ว (GPS)" else "Show GPS Speedometer",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (isThai) {
                                "แสดงความเร็วแบบเรียลไทม์ (km/h) บนหน้าจอรถเหมือน Google Maps"
                            } else {
                                "Display live km/h speed badge on the car screen"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = safetyState.showSpeedometer,
                        onCheckedChange = null)
                }

                HorizontalDivider(color = MuslimAutoColors.BorderSubtle)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = safetyState.videoLockWhileDriving,
                            role = Role.Switch,
                            onValueChange = { on -> DrivingSafetyManager.setVideoLockWhileDriving(on) }
                        )
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isThai) "ล็อกภาพวิดีโอขณะรถวิ่ง (ฟังเสียงอย่างเดียว)" else "Audio-Only Video Lock While Driving",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (isThai) {
                                "ดูวิดีโอได้ขณะจอดเท่านั้น พอบิด/วิ่งจะปิดภาพเหลือแต่เสียงต่อเนื่อง"
                            } else {
                                "Hides video image while moving and keeps audio playing smoothly"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = safetyState.videoLockWhileDriving,
                        onCheckedChange = null)
                }

                if (safetyState.videoLockWhileDriving) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isThai) "เริ่มล็อกภาพเมื่อความเร็วถึง" else "Lock video starting at",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15).forEach { kmh ->
                                FilterChip(
                                    selected = safetyState.lockThresholdKmh == kmh,
                                    onClick = { DrivingSafetyManager.setLockThresholdKmh(kmh) },
                                    label = { Text("$kmh km/h") }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MuslimAutoColors.BorderSubtle)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = safetyState.speedLimitAlertEnabled,
                            role = Role.Switch,
                            onValueChange = { on -> DrivingSafetyManager.setSpeedLimitAlertEnabled(on) }
                        )
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isThai) "แจ้งเตือนเมื่อขับเร็วเกินกำหนด" else "GPS Speed Limit Alert",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (isThai) {
                                "ป้ายความเร็วจะเปลี่ยนเป็นสีแดงพร้อมเสียงเตือนเบาๆ เมื่อขับเกินขีดจำกัด"
                            } else {
                                "Highlights speed badge red with a gentle chime when over limit"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = safetyState.speedLimitAlertEnabled,
                        onCheckedChange = null)
                }

                if (safetyState.speedLimitAlertEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isThai) "เตือนเมื่อความเร็วเกิน" else "Alert above speed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(90, 100, 110, 120, 130).forEach { kmh ->
                                FilterChip(
                                    selected = safetyState.speedLimitKmh == kmh,
                                    onClick = { DrivingSafetyManager.setSpeedLimitKmh(kmh) },
                                    label = { Text("$kmh km/h", maxLines = 1) }
                                )
                            }
                        }
                    }
                }

                if (!safetyState.hasLocationPermission) {
                    FilledTonalButton(
                        onClick = onRequestLocationPermission,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (isThai) "อนุญาตเข้าถึงตำแหน่ง (GPS) เพื่ออ่านความเร็ว" else "Grant Location (GPS) Permission"
                        )
                    }
                }
            }
        }
        }

        if (page == SettingsPage.WEB) {
            WebAdBlockSettingsCard(isThai = isThai)
        }

        if (page == SettingsPage.VOICE) {
        // Always-On Custom Wake Word ("สวัสดี ฮาน" / "Hello Han") Settings
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MuslimAutoColors.SurfaceBase,
            border = BorderStroke(
                1.dp,
                if (wakeState.isListening) MuslimAutoColors.StatusGreen.copy(alpha = 0.55f) else MuslimAutoColors.BorderSubtle
            )
        ) {
            val primaryName = wakeState.primaryDisplayName()
            val statusBadgeText = when {
                !wakeState.enabled -> if (isThai) "ปิดอยู่" else "Off"
                !wakeState.hasMicPermission -> if (isThai) "รอสิทธิ์ไมค์" else "Mic Needed"
                wakeState.isListening && wakeState.usingOnDevice -> if (isThai) "กำลังฟัง (ออฟไลน์)" else "Listening (On-Device)"
                wakeState.isListening -> if (isThai) "กำลังฟังตลอด" else "Listening"
                wakeState.lastError.isNotEmpty() -> if (isThai) "มีปัญหา" else "Problem"
                wakeState.autoOnCarConnect && !isCarConnected -> if (isThai) "รอเชื่อมต่อรถ" else "Waiting for Car"
                else -> if (isThai) "พร้อมทำงาน" else "Ready"
            }
            val statusBadgeColor = when {
                wakeState.isListening -> MuslimAutoColors.StatusGreen
                wakeState.enabled -> MuslimAutoColors.AccentCyan
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isThai) "เรียกสั่งงานด้วยเสียง (ไม่ต้องกดไมค์)" else "Hands-Free Wake Word",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.semantics { heading() }.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = statusBadgeColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = statusBadgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusBadgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = wakeState.enabled,
                            role = Role.Switch,
                            onValueChange = onToggleWakeWord
                        )
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isThai) "เปิดฟังคำปลุกตลอดเวลา" else "Always-On Wake Word",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (isThai) {
                                "พูด \"สวัสดี $primaryName\" หรือ \"Hello $primaryName\" แล้วสั่งงานต่อได้ทันที"
                            } else {
                                "Say \"Hello $primaryName\" or \"Hey $primaryName\" followed by your command"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = wakeState.enabled,
                        onCheckedChange = null)
                }

                HorizontalDivider(color = MuslimAutoColors.BorderSubtle)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = wakeState.autoOnCarConnect,
                            role = Role.Switch,
                            onValueChange = onToggleWakeAutoOnCar
                        )
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isThai) "เปิดอัตโนมัติเฉพาะตอนเชื่อมต่อรถ" else "Auto-Start Only on Android Auto",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (isThai) {
                                "ช่วยประหยัดแบตเวลาอยู่นอกรถ ปิดสวิตช์นี้หากต้องการทดสอบบนมือถือ"
                            } else {
                                "Saves battery outside the car; turn off to test directly on phone"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = wakeState.autoOnCarConnect,
                        onCheckedChange = null)
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isThai) "ตั้งชื่อเรียก (คั่นด้วยลูกน้ำ , สำหรับไทย/อังกฤษ)" else "Custom Wake Name(s) (comma-separated)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = wakeNameDraft,
                            onValueChange = { wakeNameDraft = it },
                            modifier = Modifier
                                .weight(1f)
                                .semantics { contentDescription = if (isThai) "ชื่อเรียกคำปลุก" else "Wake names" },
                            singleLine = true,
                            placeholder = { Text("ฮาน, han") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = { onSaveWakeNames(wakeNameDraft) }
                            )
                        )
                        FilledTonalButton(
                            onClick = { onSaveWakeNames(wakeNameDraft) },
                            enabled = wakeNameDraft.trim() != wakeState.wakeNamesRaw.trim()
                        ) {
                            Text(if (isThai) "บันทึก" else "Save")
                        }
                    }
                    Text(
                        text = if (isThai) {
                            "ตัวอย่าง: \"สวัสดี $primaryName เปิดซูเราะห์ยาซีน\" หรือ \"สวัสดี $primaryName\" → เสียงติ๊ง → \"เพิ่มเบส\""
                        } else {
                            "Try: \"Hello $primaryName play Surah Yasin\" or \"Hey $primaryName\" → chime → \"Bass boost\""
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MuslimAutoColors.AccentCyan
                    )
                }

                if (wakeState.enabled && !wakeState.isListening && wakeState.lastError.isNotEmpty()) {
                    Text(
                        text = wakeState.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextPrimary
                    )
                }

                if (!wakeState.hasMicPermission) {
                    FilledTonalButton(
                        onClick = onRequestMicPermission,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (isThai) "อนุญาตไมโครโฟนเพื่อใช้งานคำสั่งเสียง" else "Grant Microphone Permission"
                        )
                    }
                }
            }
        }
        }

        if (page == SettingsPage.PRAYER) {
        AdhanSettingsCard(isThai = isThai)

        // Du'a Natural Voice Settings (Male / Female + Studio Natural / Device TTS + Live Preview)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MuslimAutoColors.SurfaceBase,
            border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
        ) {
            val duaContext = LocalContext.current
            val duaVoiceConfig by com.ruchdir.muslimauto.home.DuaRepository.voiceConfig.collectAsStateWithLifecycle()
            val playingDuaId by com.ruchdir.muslimauto.home.DuaRepository.playingDuaId.collectAsStateWithLifecycle()
            val isPreviewPlaying = playingDuaId != null
            val isStudio = duaVoiceConfig.engine == com.ruchdir.muslimauto.home.DuaVoiceEngine.STUDIO_NATURAL

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isThai) "เสียงอ่านดุอาอ์ (อาหรับ & ไทย)" else "Du'a Voice (Arabic & Thai)",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.semantics { heading() }.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isStudio) MuslimAutoColors.StatusGreen.copy(alpha = 0.14f)
                        else MuslimAutoColors.AccentCyan.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (isStudio) {
                                if (isThai) "เสียงธรรมชาติ" else "Natural Studio"
                            } else {
                                if (isThai) "TTS เครื่อง" else "Device TTS"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isStudio) MuslimAutoColors.StatusGreen else MuslimAutoColors.AccentCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = if (isThai) {
                        "เลือกเสียงผู้ชายหรือผู้หญิงสำหรับการอ่านดุอาอ์ทั้งบนมือถือและหน้าจอรถ บทที่ไม่มีเสียงสตูดิโอจะใช้เสียง TTS ของเครื่องที่ปรับระดับเสียงให้เป็นชายหรือหญิง"
                    } else {
                        "Choose a Male or Female voice for Du'a recitation on phone and Android Auto. Du'a without studio audio use the phone's voice, pitched to match."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = if (isThai) "เลือกเพศเสียง" else "Voice Gender",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val maleSelected = duaVoiceConfig.gender == com.ruchdir.muslimauto.home.DuaVoiceGender.MALE
                    val femaleSelected = duaVoiceConfig.gender == com.ruchdir.muslimauto.home.DuaVoiceGender.FEMALE
                    FilterChip(
                        selected = maleSelected,
                        onClick = {
                            com.ruchdir.muslimauto.home.DuaRepository.setVoiceGender(
                                duaContext,
                                com.ruchdir.muslimauto.home.DuaVoiceGender.MALE
                            )
                        },
                        label = {
                            Text(
                                text = if (isThai) "เสียงผู้ชาย" else "Male Voice",
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = femaleSelected,
                        onClick = {
                            com.ruchdir.muslimauto.home.DuaRepository.setVoiceGender(
                                duaContext,
                                com.ruchdir.muslimauto.home.DuaVoiceGender.FEMALE
                            )
                        },
                        label = {
                            Text(
                                text = if (isThai) "เสียงผู้หญิง" else "Female Voice",
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = if (isThai) "รูปแบบเสียง" else "Voice Style",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = isStudio,
                        onClick = {
                            com.ruchdir.muslimauto.home.DuaRepository.setVoiceEngine(
                                duaContext,
                                com.ruchdir.muslimauto.home.DuaVoiceEngine.STUDIO_NATURAL
                            )
                        },
                        label = {
                            Text(
                                text = if (isThai) "ธรรมชาติ (สตูดิโอ)" else "Natural Studio",
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !isStudio,
                        onClick = {
                            com.ruchdir.muslimauto.home.DuaRepository.setVoiceEngine(
                                duaContext,
                                com.ruchdir.muslimauto.home.DuaVoiceEngine.SYSTEM_TTS
                            )
                        },
                        label = {
                            Text(
                                text = if (isThai) "เสียงเครื่อง (TTS)" else "Device TTS",
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Say which Du'a and voice the button plays: only some Du'a have bundled studio clips.
                val previewDua = com.ruchdir.muslimauto.home.DuaRepository.previewSample()
                val previewTitle = if (isThai) previewDua.titleTh else previewDua.titleEn
                val previewVoiceLabel = if (isStudio && previewDua.hasBundledStudioAudio) {
                    if (isThai) "เสียงสตูดิโอ" else "studio voice"
                } else {
                    if (isThai) "เสียง TTS ของเครื่อง" else "device TTS voice"
                }
                Text(
                    text = if (isThai) {
                        "ทดสอบด้วยบทที่จะอ่านตอนนี้: $previewTitle · $previewVoiceLabel"
                    } else {
                        "Previews the Du'a for right now: $previewTitle · $previewVoiceLabel"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FilledTonalButton(
                    onClick = {
                        com.ruchdir.muslimauto.home.DuaRepository.previewVoice(
                            duaContext,
                            if (isThai) AppLanguage.TH else AppLanguage.EN
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (isPreviewPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPreviewPlaying) {
                            if (isThai) "หยุดทดสอบเสียง" else "Stop Preview"
                        } else {
                            if (isThai) "ทดสอบฟังเสียงดุอาอ์" else "Preview Du'a Voice"
                        }
                    )
                }
            }
        }

        // Smart Car Automation & Live Prayer Time Alerts
        val automationState by com.ruchdir.muslimauto.car.CarAutomationManager.state.collectAsStateWithLifecycle()
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MuslimAutoColors.SurfaceBase,
            border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isThai) {
                        "ระบบอัตโนมัติในรถ & แจ้งเตือนละหมาด"
                    } else {
                        "Smart Car Automation & Prayer Alerts"
                    },
                    style = MaterialTheme.typography.titleSmall
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = automationState.autoPlayTravelDua,
                            role = Role.Switch,
                            onValueChange = { on -> com.ruchdir.muslimauto.car.CarAutomationManager.setAutoPlayTravelDua(on) }
                        )
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isThai) "อ่านดุอาอ์ขับขี่อัตโนมัติเมื่อต่อรถ" else "Auto-Play Driving Du'a on Connect",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (isThai) {
                                "เปิดเสียงดุอาอ์ขึ้นยานพาหนะอัตโนมัติหลังเชื่อมต่อ Android Auto"
                            } else {
                                "Automatically recites the driving Du'a when Android Auto connects"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = automationState.autoPlayTravelDua,
                        onCheckedChange = null)
                }

                if (automationState.autoPlayTravelDua) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = automationState.autoTravelDuaOncePerDay,
                                role = Role.Switch,
                                onValueChange = { on -> com.ruchdir.muslimauto.car.CarAutomationManager.setAutoTravelDuaOncePerDay(on) }
                            )
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isThai) "อ่านอัตโนมัติวันละ 1 ครั้งเท่านั้น" else "Once per day only",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = automationState.autoTravelDuaOncePerDay,
                            onCheckedChange = null)
                    }
                }

                HorizontalDivider(color = MuslimAutoColors.BorderSubtle)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = automationState.autoResumeSurahOnCarConnect,
                            role = Role.Switch,
                            onValueChange = { on -> com.ruchdir.muslimauto.car.CarAutomationManager.setAutoResumeSurahOnCarConnect(on) }
                        )
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isThai) "เล่นซูเราะห์เดิมต่ออัตโนมัติเมื่อขึ้นรถ" else "Auto-Resume Last Surah on Connect",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (isThai) {
                                "ต่อจากตำแหน่งล่าสุดที่ฟังค้างไว้ และรองรับปุ่มพวงมาลัย Play/Pause/Next/Prev"
                            } else {
                                "Resumes your saved Surah timestamp; supports steering wheel media keys"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = automationState.autoResumeSurahOnCarConnect,
                        onCheckedChange = null)
                }

                HorizontalDivider(color = MuslimAutoColors.BorderSubtle)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = automationState.prayerAlertEnabled,
                            role = Role.Switch,
                            onValueChange = { on -> com.ruchdir.muslimauto.car.CarAutomationManager.setPrayerAlertEnabled(on) }
                        )
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isThai) "แจ้งเตือนเวลาละหมาดบนจอรถ" else "Prayer Time Alert Banner on Car",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (isThai) {
                                "แสดงแถบแจ้งเตือนด้านบนจอรถเมื่อใกล้เข้าเวลาละหมาดฟัรฎูทั้ง 5 เวลา"
                            } else {
                                "Shows a dismissible top banner before each of the 5 daily prayers"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = automationState.prayerAlertEnabled,
                        onCheckedChange = null)
                }

                if (automationState.prayerAlertEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isThai) "แจ้งเตือนล่วงหน้า" else "Alert lead time",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0, 5, 10).forEach { min ->
                                val label = when {
                                    min == 0 && isThai -> "ตรงเวลา"
                                    min == 0 -> "At time"
                                    isThai -> "ก่อน $min นาที"
                                    else -> "$min min before"
                                }
                                FilterChip(
                                    selected = automationState.prayerAlertMinutesBefore == min,
                                    onClick = {
                                        com.ruchdir.muslimauto.car.CarAutomationManager.setPrayerAlertMinutesBefore(min)
                                    },
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = automationState.prayerAlertChimeEnabled,
                                    role = Role.Switch,
                                    onValueChange = { on -> com.ruchdir.muslimauto.car.CarAutomationManager.setPrayerAlertChimeEnabled(on) }
                                )
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (isThai) "เล่นเสียงกระดิ่งเตือนเบาๆ" else "Play gentle alert chime",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = automationState.prayerAlertChimeEnabled,
                                onCheckedChange = null)
                        }
                    }
                }
            }
        }
        }

        if (page == SettingsPage.SYSTEM) {
        BackupRestoreSettingsCard(isThai = isThai)

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MuslimAutoColors.SurfaceBase,
            border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
        ) {
            Text(
                text = strings.fontLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MuslimAutoColors.TextSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            )
        }

        // In-App GitHub Release Update Checker
        val updateContext = LocalContext.current
        val updateScope = rememberCoroutineScope()
        val installedVersion = remember(updateContext) {
            runCatching {
                @Suppress("DEPRECATION")
                updateContext.packageManager.getPackageInfo(updateContext.packageName, 0).versionName
            }.getOrNull().orEmpty().ifBlank { "1.0.8" }
        }
        var checkingUpdate by remember { mutableStateOf(false) }
        var updateResult by remember { mutableStateOf<com.ruchdir.muslimauto.update.UpdateCheckResult?>(null) }
        var downloadEnqueued by remember { mutableStateOf(false) }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MuslimAutoColors.SurfaceBase,
            border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isThai) "อัปเดตเวอร์ชันแอป (GitHub)" else "App Updates (GitHub)",
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "v$installedVersion",
                        style = MaterialTheme.typography.labelMedium,
                        color = MuslimAutoColors.AccentCyan
                    )
                }

                when (val res = updateResult) {
                    null -> {
                        Text(
                            text = if (isThai) {
                                "ตรวจหาเวอร์ชันใหม่จาก GitHub Releases และดาวน์โหลดไฟล์ arm64 ลงโฟลเดอร์ Downloads อัตโนมัติ"
                            } else {
                                "Checks GitHub Releases and downloads the matching arm64 APK directly into Downloads"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is com.ruchdir.muslimauto.update.UpdateCheckResult.UpToDate -> {
                        Text(
                            text = if (isThai) {
                                "✓ คุณกำลังใช้เวอร์ชันล่าสุดแล้ว (${res.latestTag})"
                            } else {
                                "✓ You're on the latest version (${res.latestTag})"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MuslimAutoColors.StatusGreen
                        )
                    }
                    is com.ruchdir.muslimauto.update.UpdateCheckResult.Error -> {
                        Text(
                            text = if (isThai) {
                                "ตรวจสอบไม่สำเร็จ: ${res.message}"
                            } else {
                                "Check failed: ${res.message}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    com.ruchdir.muslimauto.update.UpdateCheckResult.SignInNeeded -> {
                        Text(
                            text = if (isThai) {
                                "ยังไม่มีรีลีสที่ตรวจสอบอัตโนมัติได้ เปิดหน้าดาวน์โหลดบน GitHub เพื่อดูเวอร์ชันล่าสุด"
                            } else {
                                "Could not check releases automatically. Open the GitHub download page to see the latest version."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                runCatching {
                                    updateContext.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(
                                                com.ruchdir.muslimauto.update.AppUpdateChecker.RELEASES_PAGE
                                            )
                                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isThai) "เปิดหน้าดาวน์โหลด" else "Open download page")
                        }
                    }
                    is com.ruchdir.muslimauto.update.UpdateCheckResult.UpdateAvailable -> {
                        val sizeStr = com.ruchdir.muslimauto.update.AppUpdateChecker.formatSizeMb(res.release.apkSizeBytes)
                        Text(
                            text = if (isThai) {
                                "พบเวอร์ชันใหม่ ${res.release.tagName}" +
                                    if (sizeStr.isNotBlank()) " ($sizeStr)" else ""
                            } else {
                                "New version ${res.release.tagName} available" +
                                    if (sizeStr.isNotBlank()) " ($sizeStr)" else ""
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MuslimAutoColors.StatusGreen
                        )
                        if (downloadEnqueued) {
                            Text(
                                text = if (isThai) {
                                    "กำลังดาวน์โหลดลง Downloads แล้ว — เมื่อเสร็จให้ติดตั้งผ่าน KingInstaller เพื่อไม่ให้หายจาก Android Auto"
                                } else {
                                    "Downloading to Downloads — install via KingInstaller so Android Auto keeps Muslim Auto visible"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (res.release.apkDownloadUrl != null) {
                            Button(
                                onClick = {
                                    val id = com.ruchdir.muslimauto.update.AppUpdateChecker.enqueueApkDownload(
                                        updateContext,
                                        res.release
                                    )
                                    if (id != null) {
                                        downloadEnqueued = true
                                        UpdateNotice.downloaded(res.release.tagName)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isThai) {
                                        "ดาวน์โหลด ${res.release.tagName} ลง Downloads"
                                    } else {
                                        "Download ${res.release.tagName} to Downloads"
                                    }
                                )
                            }
                        }
                    }
                }

                FilledTonalButton(
                    onClick = {
                        if (!checkingUpdate) {
                            checkingUpdate = true
                            downloadEnqueued = false
                            updateScope.launch {
                                updateResult = com.ruchdir.muslimauto.update.AppUpdateChecker
                                    .checkLatestRelease(installedVersion)
                                checkingUpdate = false
                            }
                        }
                    },
                    enabled = !checkingUpdate,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            checkingUpdate && isThai -> "กำลังตรวจสอบเวอร์ชันล่าสุด..."
                            checkingUpdate -> "Checking latest release..."
                            isThai -> "ตรวจหาเวอร์ชันใหม่"
                            else -> "Check for Updates"
                        }
                    )
                }
            }
        }
        }
    }
}

/** The car tab: YouTube for the car, then what to set so that the car can see the app. Phone only. */
@Composable
private fun CarScreenWorkspace(
    uiState: DashBridgeUiState,
    strings: AppStrings,
    modifier: Modifier = Modifier,
    onOpenYouTube: (String) -> Unit,
    onOpenFullscreen: () -> Unit,
    onOpenYtActivate: () -> Unit
) {
    val context = LocalContext.current
    val isThai = uiState.language == AppLanguage.TH
    var isBatteryUnrestricted by remember { mutableStateOf(isMuslimAutoBatteryUnrestricted(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isBatteryUnrestricted = isMuslimAutoBatteryUnrestricted(context)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CarConnectionLine(uiState = uiState, strings = strings)
        YouTubeSection(
            uiState = uiState,
            strings = strings,
            onOpen = onOpenYouTube,
            onOpenFullscreen = onOpenFullscreen,
            onOpenYtActivate = onOpenYtActivate
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        AndroidAutoHelpBody(
            strings = strings,
            isThai = isThai,
            isBatteryUnrestricted = isBatteryUnrestricted,
            onOpenMuslimAutoBatterySettings = { openMuslimAutoAppDetails(context) },
            onOpenAndroidAuto = { openAndroidAuto(context) },
            onOpenAndroidAutoDetails = { openAndroidAutoAppDetails(context) }
        )
    }
}

@Composable
private fun CarConnectionLine(uiState: DashBridgeUiState, strings: AppStrings) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.DirectionsCar,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (uiState.isCarConnected) MuslimAutoColors.StatusGreen else MuslimAutoColors.TextSecondary
        )
        Text(
            text = if (uiState.isCarConnected) {
                strings.carConnectedFmt(uiState.carSurfaceWidth, uiState.carSurfaceHeight)
            } else {
                strings.carDisconnected
            },
            style = MaterialTheme.typography.bodySmall,
            color = MuslimAutoColors.TextSecondary
        )
    }
}

@Composable
private fun AndroidAutoHelpBody(
    strings: AppStrings,
    isThai: Boolean,
    isBatteryUnrestricted: Boolean,
    onOpenMuslimAutoBatterySettings: () -> Unit,
    onOpenAndroidAuto: () -> Unit,
    onOpenAndroidAutoDetails: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = strings.carHelpHeading,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = strings.carHelpSub,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CarListingCard(isThai = isThai)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isBatteryUnrestricted) {
                MuslimAutoColors.StatusGreen.copy(alpha = 0.14f)
            } else {
                MuslimAutoColors.StatusAmber.copy(alpha = 0.14f)
            },
            border = BorderStroke(
                1.dp,
                if (isBatteryUnrestricted) {
                    MuslimAutoColors.StatusGreen.copy(alpha = 0.45f)
                } else {
                    MuslimAutoColors.StatusAmber.copy(alpha = 0.45f)
                }
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isBatteryUnrestricted) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.WarningAmber
                    },
                    contentDescription = null,
                    tint = if (isBatteryUnrestricted) MuslimAutoColors.StatusGreen else MuslimAutoColors.StatusAmber,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (isBatteryUnrestricted) {
                        strings.carBatteryUnrestrictedLabel
                    } else {
                        strings.carBatteryRestrictedLabel
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            strings.carHelpSteps.forEachIndexed { index, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MuslimAutoColors.AccentCyan,
                        modifier = Modifier.width(20.dp)
                    )
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        if (!isBatteryUnrestricted) {
            FilledTonalButton(
                onClick = onOpenMuslimAutoBatterySettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(strings.openMuslimAutoBatteryBtn)
            }
        }
        Button(
            onClick = onOpenAndroidAuto,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DirectionsCar,
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.openAndroidAutoBtn)
        }
        TextButton(
            onClick = onOpenAndroidAutoDetails,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(strings.openAndroidAutoInfoBtn)
        }
    }
}

private const val ANDROID_AUTO_PACKAGE = "com.google.android.projection.gearhead"

private fun isMuslimAutoBatteryUnrestricted(context: Context): Boolean {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return powerManager.isIgnoringBatteryOptimizations(context.packageName)
}

private fun openMuslimAutoAppDetails(context: Context) {
    val details = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(details) }
}

private fun openAndroidAuto(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage(ANDROID_AUTO_PACKAGE)
    if (launch != null) {
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return
    }
    openAndroidAutoStore(context)
}

private fun openAndroidAutoAppDetails(context: Context) {
    val details = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:$ANDROID_AUTO_PACKAGE")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(details)
    } catch (_: ActivityNotFoundException) {
        openAndroidAutoStore(context)
    }
}

private fun openAndroidAutoStore(context: Context) {
    val market = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("market://details?id=$ANDROID_AUTO_PACKAGE")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(market)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$ANDROID_AUTO_PACKAGE")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

private fun openInChromeCustomTab(context: Context, url: String) {
    val uri = Uri.parse(url)
    try {
        CustomTabsIntent.Builder().build().launchUrl(context, uri)
    } catch (_: Exception) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

private fun extractHostLabel(rawUrl: String): String {
    return try {
        val host = Uri.parse(rawUrl).host
        if (!host.isNullOrBlank()) host else rawUrl
    } catch (_: Exception) {
        rawUrl
    }
}
