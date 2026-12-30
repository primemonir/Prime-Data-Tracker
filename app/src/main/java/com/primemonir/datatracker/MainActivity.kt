package com.primemonir.datatracker

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.LruCache
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---- Palette (V3-DESIGN §3 — emerald identity, gradient নয়) ----
private fun appColorScheme(dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = Color(0xFF63B89A), onPrimary = Color(0xFF06301F),
        primaryContainer = Color(0xFF17402F), onPrimaryContainer = Color(0xFFBEE9D6),
        secondary = Color(0xFF8FC7AE), tertiary = Color(0xFF9CC3E0),
        background = Color(0xFF101513), surface = Color(0xFF191F1C),
        surfaceVariant = Color(0xFF202824),
        surfaceContainerLow = Color(0xFF202824),
        surfaceContainer = Color(0xFF27312C),
        surfaceContainerHigh = Color(0xFF313D37),
        onBackground = Color(0xFFE3ECE7), onSurface = Color(0xFFE3ECE7),
        onSurfaceVariant = Color(0xFF9DB0A6),
        outline = Color(0xFF3E4D45), outlineVariant = Color(0xFF2A352F),
        error = Color(0xFFF08A80), errorContainer = Color(0xFF3D1A16),
        onErrorContainer = Color(0xFFF5C6C0)
    )
} else {
    lightColorScheme(
        primary = Color(0xFF167A61), onPrimary = Color.White,
        primaryContainer = Color(0xFFD7EFE5), onPrimaryContainer = Color(0xFF0B4A3A),
        secondary = Color(0xFF3E7C66), tertiary = Color(0xFF6E97B8),
        background = Color(0xFFF5F7F6), surface = Color.White,
        surfaceVariant = Color(0xFFEDF2EF),
        surfaceContainerLow = Color(0xFFEDF2EF),
        surfaceContainer = Color(0xFFE4ECE8),
        surfaceContainerHigh = Color(0xFFD8E3DD),
        onBackground = Color(0xFF14201B), onSurface = Color(0xFF14201B),
        onSurfaceVariant = Color(0xFF52645B),
        outline = Color(0xFFB9C8C0), outlineVariant = Color(0xFFDCE6E0),
        error = Color(0xFFBE2A20), errorContainer = Color(0xFFFBE7E4),
        onErrorContainer = Color(0xFF7A130C)
    )
}

private val LocalDark = compositionLocalOf { false }

@Composable private fun warnColor(): Color =
    if (LocalDark.current) Color(0xFFF2B25C) else Color(0xFFA85A08)

@Composable private fun warnContainer(): Color =
    if (LocalDark.current) Color(0xFF3A2A12) else Color(0xFFFBEDD7)

// TextStyle cache — প্রতি recompose-এ নতুন object নয় (শুধু main thread)
private val tnumCache = HashMap<Pair<Double, FontWeight>, TextStyle>()
private fun tnum(size: Double, weight: FontWeight = FontWeight.Normal): TextStyle =
    tnumCache.getOrPut(size to weight) {
        TextStyle(fontSize = size.sp, fontWeight = weight, fontFeatureSettings = "tnum")
    }

// DateTimeFormatter constant — প্রতি row/recompose-এ নতুন নয় (thread-safe)
private val FMT_DATE_FULL: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
private val FMT_DATE_SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
private val FMT_WEEKDAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE")
private val FMT_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")
private val FMT_DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, h:mm a")

class MainActivity : ComponentActivity() {
    var resumeCallback: (() -> Unit)? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        Store.schedulePeriodic(this)
        setContent { AppRoot() }
    }
    override fun onResume() {
        super.onResume()
        resumeCallback?.invoke()
    }
}

@androidx.compose.runtime.Immutable
private data class TabDef(val label: String, val icon: ImageVector)

private val TABS = listOf(
    TabDef("হোম", Icons.Filled.Home),
    TabDef("দিন", Icons.Filled.DateRange),
    TabDef("App", Icons.Filled.List),
    TabDef("প্যাক", Icons.Filled.ShoppingCart)
)

/**
 * Scroll direction অনুযায়ী floating nav hide/show। Delta জমিয়ে
 * threshold পার হলেই state বদলায় — প্রতি scroll event-এ recompose নয়।
 * নিচে scroll (content ওপরে, dy<0) = hide, ওপরে scroll = show।
 */
private class NavScrollConnection(
    private val onVisible: (Boolean) -> Unit
) : NestedScrollConnection {
    private var acc = 0f
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val dy = available.y
        when {
            dy < -1f -> {
                acc = if (acc < 0f) acc + dy else dy
                if (acc < -90f) { onVisible(false); acc = 0f }
            }
            dy > 1f -> {
                acc = if (acc > 0f) acc + dy else dy
                if (acc > 60f) { onVisible(true); acc = 0f }
            }
        }
        return Offset.Zero
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppRoot() {
    val ctx = LocalContext.current
    // শুধু prefs (theme/digit) main thread-এ; ledger parse background-এ —
    // প্রথম frame skeleton, তারপর জমানো হিসাব, তারপর দরকার হলে collect।
    val initialSettings = remember { Store.loadSettings(ctx) }
    var snapshot by remember { mutableStateOf<Snapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<Update.ReleaseInfo?>(null) }
    var updateNotice by remember { mutableStateOf<Update.CheckResult.Notice?>(null) }
    var updateChecking by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var pendingInstall by remember { mutableStateOf<java.io.File?>(null) }
    val reducedMotion = remember { Store.reducedMotion(ctx) }
    var navVisible by remember { mutableStateOf(true) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var drawerWidthPx by remember { mutableIntStateOf(0) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val navScroll = remember { NavScrollConnection { navVisible = it } }

    val settings = snapshot?.settings ?: initialSettings
    val dark = when (settings.themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val colorScheme = remember(dark) { appColorScheme(dark) }

    fun fallback(error: String?): Snapshot {
        val cfg = PackConfig()
        val summary = Summary()
        return Snapshot(
            cfg, summary, Plan.compute(cfg, summary, System.currentTimeMillis()),
            snapshot?.settings ?: initialSettings,
            permissionGranted = false, error = error, ledgerExists = false
        )
    }

    // Single-flight: loading থাকলে দ্বিতীয় refresh ঢুকবে না।
    // force=false (resume) হলে ৫ মিনিটের freshness gate + permission
    // বদল check; force=true (pull/manual) হলে সবসময় পুরো collect।
    fun refresh(force: Boolean) {
        if (loading) return
        if (!force) {
            val snap = snapshot
            if (snap != null && Store.isFresh(ctx) &&
                NetstatsSource.hasUsageAccess(ctx) == snap.permissionGranted
            ) return
        }
        loading = true
        thread {
            val snap = try {
                Store.collect(ctx, force)
            } catch (e: Exception) {
                try {
                    Store.loadSnapshot(ctx).copy(error = e.message)
                } catch (_: Exception) {
                    fallback(e.message)
                }
            }
            Handler(Looper.getMainLooper()).post {
                snapshot = snap; loading = false
            }
        }
    }

    // RefreshCoordinator ভূমিকা: button/pull/resume সব একই refresh() পথে,
    // single-flight loading guard-এ। RECONCILE আলাদা স্পষ্ট কাজ।
    fun reconcileAll() {
        if (loading) return
        loading = true
        thread {
            val snap = try { Store.collect(ctx, CollectMode.RECONCILE) }
            catch (e: Exception) {
                try { Store.loadSnapshot(ctx).copy(error = e.message) }
                catch (_: Exception) { fallback(e.message) }
            }
            Handler(Looper.getMainLooper()).post { snapshot = snap; loading = false }
        }
    }

    fun checkUpdate(manual: Boolean) {
        if (updateChecking) return
        updateChecking = true
        thread {
            val result = try { Update.check(ctx, manual) }
            catch (_: Exception) { Update.CheckResult.Failed("ইন্টারনেট সংযোগ নেই") }
            Handler(Looper.getMainLooper()).post {
                updateChecking = false
                when (result) {
                    is Update.CheckResult.Available -> updateInfo = result.info
                    is Update.CheckResult.Notice ->
                        if (result.maintenance || manual ||
                            Update.shouldShowNotice(ctx, result)
                        ) {
                            Update.markNoticeSeen(ctx, result)
                            updateNotice = result
                        }
                    is Update.CheckResult.Failed ->
                        if (manual) scope.launch { snackbar.showSnackbar(result.message) }
                    Update.CheckResult.UpToDate ->
                        if (manual) scope.launch {
                            snackbar.showSnackbar(Update.UP_TO_DATE_MESSAGE)
                        }
                }
            }
        }
    }

    fun startUpdateDownload(info: Update.ReleaseInfo) {
        updateInfo = null
        downloadProgress = 0L to info.assetSize
        thread {
            val result = Update.downloadAndVerify(ctx, info) { done, total ->
                Handler(Looper.getMainLooper()).post { downloadProgress = done to total }
            }
            Handler(Looper.getMainLooper()).post {
                downloadProgress = null
                result.onSuccess { file ->
                    if (Update.canInstall(ctx)) {
                        try { Update.launchInstaller(ctx, file) } catch (_: Exception) { }
                    } else {
                        pendingInstall = file
                        try { ctx.startActivity(Update.installPermissionIntent(ctx)) }
                        catch (_: Exception) { }
                        scope.launch {
                            snackbar.showSnackbar(
                                "Install-এর অনুমতি দাও, তারপর app-এ ফিরে এসো"
                            )
                        }
                    }
                }.onFailure { e ->
                    scope.launch {
                        snackbar.showSnackbar(e.message ?: "Update ব্যর্থ হয়েছে")
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        // Auto update check: UI স্থির হওয়ার পর, দিনে ১বার, fail-silent
        thread {
            Thread.sleep(3000)
            Handler(Looper.getMainLooper()).post { checkUpdate(manual = false) }
        }
        thread {
            val snap0 = try {
                Store.loadSnapshot(ctx)
            } catch (e: Exception) {
                fallback(e.message)
            }
            Handler(Looper.getMainLooper()).post { snapshot = snap0 }
            if (Store.isFresh(ctx)) {
                Handler(Looper.getMainLooper()).post { loading = false }
            } else {
                val snap = try {
                    Store.collect(ctx, force = false)
                } catch (e: Exception) {
                    snap0.copy(error = e.message)
                }
                Handler(Looper.getMainLooper()).post {
                    snapshot = snap; loading = false
                }
            }
        }
    }
    // refresh-এর প্রথম instance-ই যথেষ্ট: state delegate-গুলো একই
    // object থাকে, তাই captured মান সবসময় হালনাগাদ পড়ে।
    DisposableEffect(Unit) {
        (ctx as? MainActivity)?.resumeCallback = {
            resumeTick++; navVisible = true; refresh(false)
            val pending = pendingInstall
            if (pending != null && Update.canInstall(ctx)) {
                pendingInstall = null
                try { Update.launchInstaller(ctx, pending) } catch (_: Exception) { }
            }
        }
        onDispose { (ctx as? MainActivity)?.resumeCallback = null }
    }
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    BackHandler(enabled = showSettings || showDiagnostics || showAbout) {
        showSettings = false; showDiagnostics = false; showAbout = false; navVisible = true
    }
    BackHandler(enabled = !showSettings && !showDiagnostics && !showAbout && tab != 0) {
        tab = 0; navVisible = true
    }

    fun applySettings(s: AppSettings) {
        Store.saveSettings(ctx, s)
        snapshot = snapshot?.copy(settings = s)
    }

    // স্থির lambda — tab composable-গুলো skippable থাকবে
    val onMenu = remember<() -> Unit> { { scope.launch { drawerState.open() } } }
    val onBackSettings = remember<() -> Unit> {
        { showSettings = false; showDiagnostics = false; showAbout = false; navVisible = true }
    }
    val onCloseDrawer = remember<() -> Unit> { { scope.launch { drawerState.close() } } }
    val onDrawerSettings = remember<() -> Unit> {
        {
            scope.launch { drawerState.close() }
            showSettings = true; showDiagnostics = false; showAbout = false
        }
    }
    val onDrawerDiagnostics = remember<() -> Unit> {
        {
            scope.launch { drawerState.close() }
            showDiagnostics = true; showSettings = false; showAbout = false
        }
    }
    val onDrawerAbout = remember<() -> Unit> {
        {
            scope.launch { drawerState.close() }
            showAbout = true; showSettings = false; showDiagnostics = false
        }
    }
    val onDrawerPack = remember<() -> Unit> {
        {
            scope.launch { drawerState.close() }
            showSettings = false; showDiagnostics = false; showAbout = false
            tab = 3; navVisible = true
        }
    }
    val onDrawerShare = remember<() -> Unit> {
        {
            scope.launch { drawerState.close() }
            snapshot?.let { shareReport(ctx, it) }
        }
    }
    val onDrawerWidget = remember<() -> Unit> {
        {
            scope.launch { drawerState.close() }
            requestWidgetPin(ctx, snackbar, scope)
        }
    }
    val onRefreshForce = remember<() -> Unit> { { refresh(true) } }
    val onSnapshot = remember<(Snapshot) -> Unit> { { snapshot = it } }
    val onSettingsChange = remember<(AppSettings) -> Unit> { { applySettings(it) } }
    val onOpenPack = remember<() -> Unit> { { tab = 3; navVisible = true } }
    val onOpenApps = remember<() -> Unit> { { tab = 2; navVisible = true } }
    val onOpenSettings = remember<() -> Unit> { { showSettings = true } }
    val onTabSelect = remember<(Int) -> Unit> { { tab = it; navVisible = true } }
    val onPackSave = remember<(PackConfig) -> Unit> {
        { newCfg ->
            Store.saveConfig(ctx, newCfg)
            scope.launch { snackbar.showSnackbar("Pack setting save হয়েছে") }
            refresh(true)
        }
    }
    val onPackSnapshot = remember<(Snapshot) -> Unit> {
        { snapshot = it; refresh(true) }
    }
    val onDrawerWidth = remember<(Int) -> Unit> { { drawerWidthPx = it } }

    MaterialTheme(colorScheme = colorScheme) {
        CompositionLocalProvider(LocalDark provides dark) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        snapshot?.let { snap ->
                            AppDrawer(
                                snapshot = snap,
                                onClose = onCloseDrawer,
                                onSettings = onDrawerSettings,
                                onShare = onDrawerShare,
                                onWidget = onDrawerWidget,
                                onNotifications = onDrawerSettings,
                                onDiagnostics = onDrawerDiagnostics,
                                onAbout = onDrawerAbout,
                                onPack = onDrawerPack,
                                selected = when {
                                    showSettings -> "settings"
                                    showDiagnostics -> "diagnostics"
                                    showAbout -> "about"
                                    else -> ""
                                },
                                onWidth = onDrawerWidth
                            )
                        }
                    }
                ) {
                    // Drawer খুললে content সামান্য scale down + fade —
                    // offset draw phase-এ পড়া হয়, recompose ছাড়াই।
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            val w = drawerWidthPx.toFloat()
                            val f = if (w > 0f) {
                                (1f + drawerState.currentOffset / w).coerceIn(0f, 1f)
                            } else 0f
                            val scale = 1f - 0.04f * f
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - 0.12f * f
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                        }
                    ) {
                        Scaffold(
                            snackbarHost = {
                                SnackbarHost(
                                    snackbar,
                                    Modifier.padding(
                                        bottom = if (showSettings || showDiagnostics || showAbout) 0.dp else 92.dp
                                    )
                                )
                            },
                            topBar = {
                                TopBar(
                                    snapshot = snapshot,
                                    loading = loading,
                                    showSettings = showSettings || showDiagnostics || showAbout,
                                    screenTitle = when {
                                        showSettings -> "সেটিংস"
                                        showDiagnostics -> "Diagnostics Center"
                                        showAbout -> "সম্পর্কে"
                                        else -> null
                                    },
                                    resumeTick = resumeTick,
                                    onMenu = onMenu,
                                    onBack = onBackSettings,
                                    onRefresh = onRefreshForce
                                )
                            }
                        ) { pad ->
                            Box(
                                Modifier.padding(pad).fillMaxSize()
                                    .nestedScroll(navScroll)
                            ) {
                                val snap = snapshot
                                when {
                                    snap == null -> SkeletonScreen()
                                    !snap.settings.wizardDone -> WizardScreen(
                                        snapshot = snap,
                                        onDone = onSettingsChange,
                                        onSettings = onSettingsChange,
                                        onPackSaved = { refresh(true) }
                                    )
                                    showDiagnostics -> DiagnosticsScreen(
                                        snapshot = snap,
                                        onReconcile = { reconcileAll() },
                                        loading = loading
                                    )
                                    showAbout -> AboutScreen(
                                        onCheckUpdate = { checkUpdate(manual = true) },
                                        checking = updateChecking
                                    )
                                    showSettings -> SettingsScreen(
                                        snapshot = snap,
                                        onSettings = onSettingsChange,
                                        onRefresh = onRefreshForce,
                                        onSnapshot = onSnapshot,
                                        snackbar = snackbar,
                                        resumeTick = resumeTick,
                                        onCheckUpdate = { checkUpdate(manual = true) },
                                        updateChecking = updateChecking,
                                        onReconcile = { reconcileAll() }
                                    )
                                    else -> AnimatedContent(
                                        targetState = tab,
                                        transitionSpec = {
                                            val dir =
                                                if (targetState > initialState) 1 else -1
                                            (fadeIn(tween(200)) +
                                                slideInHorizontally(tween(200)) {
                                                    dir * it / 24
                                                }).togetherWith(
                                                fadeOut(tween(150)) +
                                                    slideOutHorizontally(tween(150)) {
                                                        -dir * it / 24
                                                    }
                                            )
                                        },
                                        label = "tab"
                                    ) { target ->
                                        // target tab-ই compose হয় — আগের bug-এ
                                        // current tab দুইবার compose হতো।
                                        when (target) {
                                            0 -> HomeTab(
                                                snap, loading,
                                                onRefresh = onRefreshForce,
                                                onOpenPack = onOpenPack,
                                                onOpenApps = onOpenApps,
                                                onOpenSettings = onOpenSettings,
                                                onSettings = onSettingsChange,
                                                resumeTick = resumeTick
                                            )
                                            1 -> DaysTab(snap, loading, onRefreshForce, onSettingsChange)
                                            2 -> AppsTab(snap, loading, onRefreshForce)
                                            else -> PackTab(
                                                snap, loading, onRefreshForce,
                                                onSave = onPackSave,
                                                onSnapshot = onPackSnapshot
                                            )
                                        }
                                    }
                                }
                                if (!showSettings && !showDiagnostics && !showAbout &&
                                    snap != null && snap.settings.wizardDone
                                ) {
                                    GlassBottomNav(
                                        tab = tab,
                                        visible = navVisible || reducedMotion,
                                        onTab = onTabSelect,
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            // ---- Auto-update popup / download progress ----
            updateInfo?.let { info ->
                AlertDialog(
                    onDismissRequest = {
                        if (!info.forceUpdate) {
                            Update.snooze(ctx, info.versionCode, System.currentTimeMillis())
                            updateInfo = null
                        }
                    },
                    title = { Text("নতুন আপডেট আছে — v${Fmt.bn(info.versionName)}") },
                    text = {
                        Column(
                            Modifier.heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                "আকার: ${Fmt.num(info.assetSize / 1e6, 1)} MB",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                info.notes.lines().take(12).joinToString("\n"),
                                fontSize = 13.sp
                            )
                        }
                    },
                    confirmButton = {
                        Button(onClick = { startUpdateDownload(info) }) {
                            Text("এখনই আপডেট")
                        }
                    },
                    dismissButton = {
                        if (!info.forceUpdate) {
                            TextButton(onClick = {
                                Update.snooze(ctx, info.versionCode, System.currentTimeMillis())
                                updateInfo = null
                            }) { Text("পরে") }
                        }
                    }
                )
            }
            updateNotice?.let { notice ->
                AlertDialog(
                    onDismissRequest = { if (!notice.maintenance) updateNotice = null },
                    title = { Text(notice.title) },
                    text = { Text(notice.body, fontSize = 13.5.sp) },
                    confirmButton = {
                        if (notice.url.isNotEmpty()) {
                            Button(onClick = {
                                try {
                                    ctx.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(notice.url)
                                        )
                                    )
                                } catch (_: Exception) { }
                                if (!notice.maintenance) updateNotice = null
                            }) { Text("খুলুন") }
                        }
                    },
                    dismissButton = {
                        if (!notice.maintenance) {
                            TextButton(onClick = { updateNotice = null }) { Text("ঠিক আছে") }
                        }
                    }
                )
            }
            downloadProgress?.let { (done, total) ->
                AlertDialog(
                    onDismissRequest = { },
                    title = { Text("Update download হচ্ছে") },
                    text = {
                        Column {
                            val pct = if (total > 0) (done * 100 / total).toInt() else 0
                            LinearProgressIndicator(
                                progress = { if (total > 0) done.toFloat() / total else 0f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "${Fmt.bn(pct.toString())}% · ${Fmt.num(done / 1e6, 1)} / ${Fmt.num(total / 1e6, 1)} MB",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    confirmButton = { },
                    dismissButton = {
                        TextButton(onClick = { Update.downloadCancelled = true }) {
                            Text("বাতিল")
                        }
                    }
                )
            }
        }
    }
}

/**
 * Liquid Glass floating pill nav: translucent surface + hairline
 * border + soft shadow। Android-এ আসল backdrop blur ভারী/সীমিত,
 * তাই blur ছাড়াই glass ভাব — content pill-এর নিচ দিয়ে scroll হয়।
 * Scroll down-এ নিচে সরে লুকায় (touch-সহ), up-এ ফিরে আসে।
 */
@Composable
private fun GlassBottomNav(
    tab: Int,
    visible: Boolean,
    onTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = LocalDark.current
    val frac = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow
        ),
        label = "glassNav"
    )
    // পুরোপুরি লুকালে composition থেকেই বাদ — touch-ও থাকবে না
    val composed by remember { derivedStateOf { frac.value > 0.01f } }
    if (!composed) return
    val shape = RoundedCornerShape(32.dp)
    val surface = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outline
    Box(
        modifier.fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 12.dp)
            .graphicsLayer {
                val f = frac.value.coerceIn(0f, 1f)
                translationY = (1f - f) * 110.dp.toPx()
                alpha = f
            }
            .shadow(
                elevation = 20.dp, shape = shape, clip = false,
                ambientColor = Color.Black.copy(alpha = 0.18f),
                spotColor = Color.Black.copy(alpha = 0.22f)
            )
            .background(
                surface.copy(alpha = if (dark) 0.80f else 0.84f), shape
            )
            .border(1.dp, outline.copy(alpha = 0.35f), shape)
            .height(64.dp)
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val density = LocalDensity.current
            val tabWidth = maxWidth / TABS.size
            val tabWidthPx = with(density) { tabWidth.toPx() }
            val indicatorX = animateFloatAsState(
                targetValue = tab * tabWidthPx,
                animationSpec = spring(
                    dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow
                ),
                label = "navIndicator"
            )
            // Sliding indicator — অবস্থান draw phase-এ, recompose ছাড়া
            Box(
                Modifier.width(tabWidth).fillMaxHeight()
                    .graphicsLayer { translationX = indicatorX.value }
                    .background(
                        MaterialTheme.colorScheme.primaryContainer
                            .copy(alpha = if (dark) 0.55f else 0.9f),
                        RoundedCornerShape(26.dp)
                    )
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        RoundedCornerShape(26.dp)
                    )
            )
            Row(Modifier.fillMaxSize()) {
                TABS.forEachIndexed { i, t ->
                    GlassTabItem(
                        label = t.label,
                        icon = t.icon,
                        selected = tab == i,
                        enabled = visible,
                        onClick = { onTab(i) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium
        ),
        label = "tabPress"
    )
    val color = if (selected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.fillMaxHeight()
            .clip(RoundedCornerShape(26.dp))
            .selectable(
                selected = selected,
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            label, fontSize = 11.sp, color = color, maxLines = 1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

/** Header 60dp: menu/back · logo 40dp · title (refresh button নেই — pull-to-refresh only) */
@Composable
private fun TopBar(
    snapshot: Snapshot?,
    loading: Boolean,
    showSettings: Boolean,
    screenTitle: String? = null,
    resumeTick: Int,
    onMenu: () -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit = {}
) {
    val subtitle = remember(snapshot, resumeTick) {
        if (snapshot == null) null else {
            val cfg = snapshot.cfg
            val s = snapshot.summary
            val stale = s.collectedAtMs > 0 &&
                System.currentTimeMillis() - s.collectedAtMs > 6L * 3600_000L
            val text = cfg.packName + " · মেয়াদ " + dateLabel(cfg.expiryMs) + " পর্যন্ত" +
                if (s.collectedAtMs > 0)
                    " · update " + timeLabel(s.collectedAtMs) +
                        if (stale) " (পুরনো হিসাব)" else ""
                else ""
            text to stale
        }
    }
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = if (showSettings) onBack else onMenu,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    if (showSettings) Icons.Filled.ArrowBack else Icons.Filled.Menu,
                    contentDescription = if (showSettings) "ফিরে যাও" else "মেনু"
                )
            }
            PrimeLogo(40.dp, 10.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    screenTitle ?: "Prime Data Tracker",
                    fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
                )
                if (!showSettings && subtitle != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (subtitle.second) {
                            Box(
                                Modifier.size(7.dp).clip(CircleShape)
                                    .background(warnColor())
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            subtitle.first,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            // Header-এ refresh button নেই (Prime-এর সরাসরি order):
            // হিসাব update শুধু pull-to-refresh-এ। Loading spinner শুধু
            // অবস্থা দেখায়, button নয়।
            if (!showSettings && loading) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp), strokeWidth = 2.dp
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun AppDrawer(
    snapshot: Snapshot,
    onClose: () -> Unit,
    onSettings: () -> Unit,
    onShare: () -> Unit,
    onWidget: () -> Unit,
    onNotifications: () -> Unit,
    onDiagnostics: () -> Unit = {},
    onAbout: () -> Unit = {},
    onPack: () -> Unit = {},
    selected: String = "",
    onWidth: (Int) -> Unit
) {
    val ctx = LocalContext.current
    val cfg = snapshot.cfg
    val p = snapshot.plan
    val s = snapshot.summary
    ModalDrawerSheet(
        modifier = Modifier.width(312.dp).onSizeChanged { onWidth(it.width) },
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState())
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PrimeLogo(56.dp, 14.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Prime Data Tracker", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "সংস্করণ ${Fmt.bn(Update.installedVersionName(ctx))}",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { onPack() }
                        .padding(14.dp)
                ) {
                    Text(
                        cfg.packName, fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "বাকি ${Fmt.bytes(p.remaining)}",
                        style = tnum(19.0, FontWeight.SemiBold)
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (p.pctUsed / 100).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "আজ ${Fmt.bytes(s.todayMobile)} · বাজেট ${Fmt.bytes(p.safePerDay)}/দিন · মেয়াদ ${Fmt.bn(p.daysLeftCal.toString())} দিন বাকি",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(14.dp))
                // Status block — অবস্থা দেখা; বদলানো Settings-এ (duplicate toggle নয়)
                val stale = s.collectedAtMs > 0 &&
                    System.currentTimeMillis() - s.collectedAtMs > 6L * 3600_000L
                listOf(
                    Triple("হিসাবের উৎস", when (snapshot.settings.sourceMode) {
                        1 -> "NetworkStats"; 2 -> "Root"; else -> "Auto"
                    }, onSettings),
                    Triple("সতর্কতা notification",
                        if (snapshot.settings.notifications) "চালু" else "বন্ধ", onNotifications),
                    Triple("শেষ update",
                        if (s.collectedAtMs > 0) timeLabel(s.collectedAtMs) +
                            if (stale) " · পুরনো" else "" else "—", onSettings)
                ).forEach { (label, value, action) ->
                    Row(
                        Modifier.fillMaxWidth().height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { action() }
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(
                            value, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                            color = if (label == "শেষ update" && stale) warnColor()
                                else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))
            NavigationDrawerItem(
                label = { Text("সেটিংস") },
                icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                selected = selected == "settings", onClick = onSettings,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            NavigationDrawerItem(
                label = { Text("Diagnostics Center") },
                icon = { Icon(Icons.Filled.Info, contentDescription = null) },
                selected = selected == "diagnostics", onClick = onDiagnostics,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            NavigationDrawerItem(
                label = { Text("হিসাব share করো") },
                icon = { Icon(Icons.Filled.Share, contentDescription = null) },
                selected = false, onClick = onShare,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            NavigationDrawerItem(
                label = { Text("হোম স্ক্রিনে widget যোগ করো") },
                icon = { Icon(Icons.Filled.Star, contentDescription = null) },
                selected = false, onClick = onWidget,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            NavigationDrawerItem(
                label = { Text("সম্পর্কে") },
                icon = { Icon(Icons.Filled.Info, contentDescription = null) },
                selected = selected == "about", onClick = onAbout,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "সব হিসাব ফোনেই থাকে — internet শুধু update check-এ (Prime Web → GitHub)।",
                fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }
    }
}

private fun shareReport(ctx: Context, snapshot: Snapshot) {
    val cfg = snapshot.cfg
    val s = snapshot.summary
    val p = snapshot.plan
    val text = buildString {
        append("${cfg.packName} — Prime Data Tracker\n")
        append("মোট খরচ: ${Fmt.bytes(s.totalMobile)} / ${Fmt.bn(trimNumId(cfg.limitGb))} GB (${Fmt.pct(p.pctUsed)})\n")
        append("বাকি: ${Fmt.bytes(p.remaining)} · মেয়াদ ${dateLabel(cfg.expiryMs)} পর্যন্ত\n")
        append("আজ খরচ: ${Fmt.bytes(s.todayMobile)} · নিরাপদ বাজেট: ${Fmt.bytes(p.safePerDay)}/দিন\n")
        append("WiFi খরচ (pack-এর বাইরে): ${Fmt.bytes(s.totalWifi)}\n")
        append("অবস্থা: ${Plan.statusLabel(p.status)}\n")
        s.appsMobile.take(5).forEach {
            append("• ${it.name}: ${Fmt.bytes(it.total)}\n")
        }
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    ctx.startActivity(Intent.createChooser(intent, "হিসাব share করো"))
}

private fun requestWidgetPin(
    ctx: Context,
    snackbar: SnackbarHostState,
    scope: kotlinx.coroutines.CoroutineScope
) {
    val mgr = AppWidgetManager.getInstance(ctx)
    val ok = try {
        mgr.isRequestPinAppWidgetSupported &&
            mgr.requestPinAppWidget(
                ComponentName(ctx, DataWidget::class.java), null, null
            )
    } catch (e: Exception) {
        false
    }
    if (!ok) {
        scope.launch {
            snackbar.showSnackbar(
                "হোম স্ক্রিনে লম্বা চাপ → Widgets → Prime Data বেছে নাও"
            )
        }
    }
}

private fun dateLabel(ms: Long): String {
    val d = Instant.ofEpochMilli(ms).atZone(DHAKA).toLocalDate()
    return Fmt.bn(d.format(FMT_DATE_FULL))
}

private fun dateLabel(d: LocalDate): String =
    Fmt.bn(d.format(FMT_DATE_SHORT))

private fun timeLabel(ms: Long): String {
    if (ms == 0L) return "—"
    val t = Instant.ofEpochMilli(ms).atZone(DHAKA)
    return Fmt.bn(t.format(FMT_DATE_TIME))
}

@Composable
private fun CardBox(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .padding(18.dp),
        content = content
    )
}

@Composable
private fun SectionTitle(text: String, sub: String? = null) {
    Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    if (sub != null) {
        Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = tnum(16.0, FontWeight.SemiBold), maxLines = 1)
        Text(label, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Banner(
    text: String,
    danger: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    val bg = if (danger) MaterialTheme.colorScheme.errorContainer else warnContainer()
    val fg = if (danger) MaterialTheme.colorScheme.onErrorContainer else warnColor()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(bg).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.Warning, contentDescription = null,
            tint = fg, modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(text, color = fg, fontSize = 13.sp, modifier = Modifier.weight(1f))
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) { Text(actionLabel, color = fg) }
        }
        if (onDismiss != null) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "বন্ধ করো", tint = fg,
                    modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun SkeletonScreen() {
    var pulse by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            pulse = !pulse
            kotlinx.coroutines.delay(900)
        }
    }
    val alpha = animateFloatAsState(
        if (pulse) 0.5f else 1f, tween(900), label = "skeleton"
    )
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        listOf(240.dp, 150.dp, 150.dp).forEach { h ->
            Box(
                Modifier.fillMaxWidth().height(h)
                    .graphicsLayer { this.alpha = alpha.value }
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
            )
        }
        Text(
            "আসল হিসাব আনা হচ্ছে…",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp
        )
    }
}

@Composable
private fun EmptyBox(text: String) {
    Box(
        Modifier.fillMaxWidth()
            .border(
                1.dp, MaterialTheme.colorScheme.outline,
                RoundedCornerShape(14.dp)
            )
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Pull-to-refresh: rubber-band stretch সহ। টানলে content সামান্য
 * নেমে stretch হয়, indicator ঘুরে ওঠে; ছাড়লে state-এর spring-এ
 * ফেরত। সব মান graphicsLayer (draw phase)-এ পড়া — recompose নয়।
 * Refresh সবসময় force collect।
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Refreshable(
    loading: Boolean,
    onRefresh: () -> Unit,
    content: @Composable () -> Unit
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = loading,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
        state = state,
        indicator = {
            Box(
                Modifier.align(Alignment.TopCenter)
                    .graphicsLayer {
                        val f = state.distanceFraction.coerceIn(0f, 1.4f)
                        translationY = (f * 44f - 28f).dp.toPx()
                        alpha = f.coerceIn(0f, 1f)
                        val sc = 0.7f + 0.3f * f.coerceAtMost(1f)
                        scaleX = sc
                        scaleY = sc
                    }
                    .size(40.dp)
                    .shadow(8.dp, CircleShape, clip = false)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .border(
                        1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        Modifier.size(20.dp), strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "হিসাব update",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp).graphicsLayer {
                            rotationZ =
                                state.distanceFraction.coerceIn(0f, 1f) * 180f
                        }
                    )
                }
            }
        }
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val f = state.distanceFraction.coerceIn(0f, 1.5f)
                translationY = f * 16.dp.toPx()
                scaleY = 1f + f.coerceAtMost(1f) * 0.01f
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
        ) { content() }
    }
}

// ---------------- হোম ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTab(
    snapshot: Snapshot,
    loading: Boolean,
    onRefresh: () -> Unit,
    onOpenPack: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenSettings: () -> Unit,
    onSettings: (AppSettings) -> Unit,
    resumeTick: Int
) {
    val ctx = LocalContext.current
    val cfg = snapshot.cfg
    val s = snapshot.summary
    val p = snapshot.plan
    val usedGb = s.totalMobile / 1e9
    var selectedApp by remember { mutableStateOf<AppUsage?>(null) }
    // Derived হিসাব remember-এ — প্রতি recompose-এ নয়
    val hourlyValues = remember(s.hourlyToday) { s.hourlyToday.map { it.toDouble() } }
    val hourlyLabels = remember(snapshot.settings.digitLang) {
        (0 until 24).map { Fmt.bn(it.toString()) }
    }
    val insight = remember(snapshot) { Plan.insightText(cfg, s, p) }
    val appInsights = remember(s.appsMobile, p) {
        Insights.appInsights(s.appsMobile, p, max(p.elapsedExact, 1.0))
    }
    val notifGranted = remember(resumeTick) {
        Build.VERSION.SDK_INT < 33 ||
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
    val nowHour = remember(resumeTick) { Instant.now().atZone(DHAKA).hour }

    Refreshable(loading = loading, onRefresh = onRefresh) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Permission banner — নীরব শূন্য নয়
            if (!snapshot.permissionGranted && s.source == "LEDGER") {
                item {
                    Banner(
                        "হিসাব পড়ার অনুমতি লাগবে (Usage access)। অনুমতি না দিলে নতুন হিসাব আসবে না" +
                            if (s.totalMobile > 0) " — শেষ জমানো হিসাব দেখানো হচ্ছে।" else "।",
                        actionLabel = "অনুমতি দাও",
                        onAction = {
                            try {
                                ctx.startActivity(
                                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                )
                            } catch (e: Exception) { /* কিছু নয় */ }
                        }
                    )
                }
            }
            // Data-gap / quality banner
            if (s.quality == DataQuality.STALE_SOURCE ||
                s.quality == DataQuality.PARTIAL_HISTORY ||
                s.quality == DataQuality.QUERY_FAILED ||
                s.quality == DataQuality.CLOCK_SKEW
            ) {
                item {
                    Banner(
                        s.qualityNote ?: "হিসাবে গরমিল আছে — জমানো হিসাব দেখানো হচ্ছে।",
                        actionLabel = "সংশোধন",
                        onAction = onOpenSettings
                    )
                }
            }
            // Threshold alert banner
            val alert = when {
                usedGb >= cfg.limitGb -> "FUP সীমা পার — speed কমে যাবে" to true
                usedGb >= cfg.dangerGb -> "জরুরি: বাকি মাত্র ${Fmt.bytes(p.remaining)}" to true
                usedGb >= cfg.warnGb -> "সতর্কতা: বাকি ${Fmt.bytes(p.remaining)}" to false
                p.status == PaceStatus.EXPIRED ->
                    "মেয়াদ শেষ — নতুন pack শুরু করো" to true
                else -> null
            }
            if (alert != null) item {
                Banner(alert.first, danger = alert.second,
                    actionLabel = "বিস্তারিত", onAction = onOpenPack)
            }
            // Notification permission denied banner (একবার, dismiss-যোগ্য)
            if (!notifGranted && !snapshot.settings.notifBannerDismissed) {
                item {
                    Banner(
                        "সতর্কতা notification বন্ধ আছে — বাজেট পার হলে জানতে পারবে না।",
                        actionLabel = "চালু করো",
                        onAction = {
                            try {
                                ctx.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${ctx.packageName}")
                                    )
                                )
                            } catch (e: Exception) { /* কিছু নয় */ }
                        },
                        onDismiss = {
                            onSettings(
                                snapshot.settings.copy(notifBannerDismissed = true)
                            )
                        }
                    )
                }
            }
            if (snapshot.error != null && s.totalMobile > 0) item {
                Text(
                    "শেষ update ব্যর্থ — পুরনো হিসাব দেখাচ্ছে। (${snapshot.error})",
                    fontSize = 12.sp, color = warnColor()
                )
            }

            // Hero card V4: hybrid ring কেন্দ্রে (190–220dp) + ৩ quick stat
            item {
                CardBox {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        UsageRing(cfg, s, p)
                    }
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))
                    Row {
                        StatCell("আজ খরচ", Fmt.bytes(s.todayMobile), Modifier.weight(1f))
                        StatCell(
                            "নিরাপদ বাজেট",
                            Fmt.bytes(p.safePerDay) + "/দিন",
                            Modifier.weight(1f)
                        )
                        StatCell(
                            "মেয়াদ বাকি",
                            if (p.notStarted) "শুরু হয়নি"
                            else "${Fmt.bn(p.daysLeftCal.toString())} দিন",
                            Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "মোট খরচ ${Fmt.bytes(s.totalMobile)} · দৈনিক গড় " +
                            (p.avgComplete?.let { Fmt.bytes(it) } ?: "—") +
                            " · ${Plan.statusLabel(p.status)} · মেয়াদ ${dateLabel(cfg.expiryMs)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // Daily budget আলাদা card
            item {
                CardBox {
                    BudgetBar(s, p)
                }
            }
            // Prediction + confidence আলাদা card (ভিত্তি লুকানো নয়)
            item {
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SectionTitle("পূর্বাভাস")
                            Text(
                                projectionText(cfg, p),
                                fontSize = 14.sp, fontWeight = FontWeight.Medium
                            )
                            V4Insights.forecastBasis(s, p)?.let {
                                Text(it, fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            "আস্থা ${p.confidence}",
                            fontSize = 12.sp, fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    PaceBar(p)
                }
            }

            // Mobile / WiFi / মোট
            item {
                CardBox {
                    SectionTitle("Mobile download / upload", "Pack থেকে শুধু mobile কাটে; WiFi তথ্যের জন্য")
                    Row {
                        StatCell("Mobile মোট", Fmt.bytes(s.totalMobile), Modifier.weight(1f))
                        StatCell("WiFi মোট", Fmt.bytes(s.totalWifi), Modifier.weight(1f))
                        StatCell("সব মিলিয়ে", Fmt.bytes(s.totalAll), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    Row {
                        StatCell("আজ mobile", Fmt.bytes(s.todayMobile), Modifier.weight(1f))
                        StatCell("আজ WiFi", Fmt.bytes(s.todayWifi), Modifier.weight(1f))
                        StatCell("আজ মোট", Fmt.bytes(s.todayAll), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(14.dp))
                    RxTxBar(
                        label = "Mobile download / upload",
                        rx = s.rxMobile, tx = s.txMobile
                    )
                    Spacer(Modifier.height(12.dp))
                    RxTxBar(label = "WiFi download / upload", rx = s.rxWifi, tx = s.txWifi)
                }
            }

            // Hourly chart (২৪ ঘণ্টা, scrub)
            item {
                CardBox {
                    SectionTitle("আজ কোন সময়ে কত", "ঘণ্টা অনুযায়ী mobile · bar-এ চাপ/টানো")
                    BarChart(
                        values = hourlyValues,
                        labels = hourlyLabels,
                        labelEvery = 3,
                        highlightIndex = nowHour,
                        tooltipFor = { i, v ->
                            "${Fmt.bn(i.toString())}:০০–${Fmt.bn((i + 1).toString())}:০০ · ${Fmt.bytes(v)}"
                        }
                    )
                }
            }

            // Smart insight + app insight + top-3
            item {
                CardBox {
                    SectionTitle("Insights")
                    V4Insights.insightLines(cfg, s, p).forEach { line ->
                        Text(
                            line,
                            fontSize = 13.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    appInsights.forEach { ins ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "• ${ins.app.name} অর্ধেক কমালে pack প্রায় ${Fmt.num(ins.gainHalfDays, 1)} দিন বেশি চলবে" +
                                " (পুরো বন্ধ করলে ${Fmt.num(ins.gainFullDays, 1)} দিন)।",
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (p.cutPerDay > 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "মেয়াদ পর্যন্ত টানতে দিনে ${Fmt.bytes(p.cutPerDay)} কমাতে হবে (${Fmt.pct(p.cutPct)})।",
                            fontSize = 13.sp, color = warnColor()
                        )
                    }
                    if (s.appsMobile.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "আজ সবচেয়ে বেশি খরচের app",
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                        )
                        (s.appsTodayMobile.ifEmpty { s.appsMobile }).take(5).forEach { app ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedApp = app }
                                    .padding(top = 8.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIcon(app.pkg, app.name, 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    app.name, fontSize = 13.5.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    Fmt.bytes(app.total),
                                    style = tnum(13.0, FontWeight.SemiBold)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (s.totalMobile > 0)
                                        Fmt.pct(app.total.toDouble() / s.totalMobile * 100)
                                    else "",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(onClick = onOpenApps) { Text("সব app দেখো") }
                    }
                }
            }

            item {
                Text(
                    "হিসাবের উৎস: " +
                        when (s.source) {
                            "NETSTATS" -> "Android NetworkStats (usage access)"
                            "DUMPSYS" -> "root netstats dump"
                            else -> "জমানো ledger (শেষ হিসাব)"
                        } +
                        " · শেষ update ${timeLabel(s.collectedAtMs)}।\n" +
                        "OTT নোট: pack-এ WhatsApp/Messenger/imo unlimited থাকলে operator সেই অংশ " +
                        "FUP গণনা থেকে বাদ দিতে পারে, কিন্তু Android তা বাদ দেয় না — তাই app-এর খরচ " +
                        "operator-এর চেয়ে বেশি, বাকি কম দেখাতে পারে (নিরাপদ দিকের ভুল)।\n" +
                        "Dual-SIM হলে সব SIM-এর mobile একসঙ্গে গোনা হয়। VPN চললে app-wise ভাগ " +
                        "VPN app-এর নামে জমতে পারে, মোট ঠিক থাকে।",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }
        }
    }

    selectedApp?.let { app ->
        AppDetailSheet(
            app = app,
            grandTotal = s.totalMobile,
            onClose = { selectedApp = null }
        )
    }
}

private fun projectionText(cfg: PackConfig, p: PlanResult): String {
    if (p.status == PaceStatus.EXPIRED) return "মেয়াদ শেষ হয়ে গেছে।"
    if (p.status == PaceStatus.EXHAUSTED) return "FUP সীমা পার — এই গতিতে আর হিসাব নয়।"
    val rate = p.rateProj ?: return "পূর্বাভাস: তথ্য জমছে — একটা পূর্ণ দিন গেলেই আসবে।"
    if (p.willLastToExpiry) {
        val surplus = p.projectedSurplus?.let { Fmt.bytes(it) } ?: ""
        return "এই গতিতে মেয়াদ পর্যন্ত চলবে, আনুমানিক $surplus বেঁচে যাবে · আস্থা ${p.confidence}"
    }
    val early = p.exhaustEarliestMs
    val late = p.exhaustLatestMs
    val range = when {
        early != null && late != null && dateLabel(early) != dateLabel(late) ->
            "${dateLabel(early)} – ${dateLabel(late)}"
        early != null -> dateLabel(early)
        else -> "—"
    }
    return "এই গতিতে শেষ: $range (মেয়াদ ${dateLabel(cfg.expiryMs)}) · আস্থা ${p.confidence}"
}

@Composable
private fun UsageRing(cfg: PackConfig, s: Summary, p: PlanResult) {
    val target = (p.pctUsed / 100).toFloat().coerceIn(0f, 1f)
    // State object রেখে মান শুধু Canvas draw-তে পড়া — প্রতি frame
    // recompose নয়, শুধু redraw।
    val animated = animateFloatAsState(target, tween(350), label = "ring")
    val ringColor = when {
        s.totalMobile / 1e9 >= cfg.dangerGb -> MaterialTheme.colorScheme.error
        s.totalMobile / 1e9 >= cfg.warnGb -> warnColor()
        else -> MaterialTheme.colorScheme.primary
    }
    val track = MaterialTheme.colorScheme.surfaceContainerLow
    val warnTick = warnColor()
    val dangerTick = MaterialTheme.colorScheme.error
    Box(Modifier.size(204.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2 + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = track, startAngle = -90f, sweepAngle = 360f,
                useCenter = false, topLeft = topLeft, size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            val frac = animated.value
            if (frac > 0f) {
                drawArc(
                    color = ringColor, startAngle = -90f,
                    sweepAngle = 360f * frac,
                    useCenter = false, topLeft = topLeft, size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            // warn / danger tick marker
            fun tick(frac: Double, color: Color) {
                if (frac <= 0 || frac >= 1) return
                val angle = Math.toRadians(-90.0 + 360.0 * frac)
                val cx = size.width / 2
                val cy = size.height / 2
                val rOuter = size.width / 2 - 2.dp.toPx()
                val rInner = rOuter - stroke - 4.dp.toPx()
                drawLine(
                    color = color,
                    start = Offset(
                        cx + (rInner * kotlin.math.cos(angle)).toFloat(),
                        cy + (rInner * kotlin.math.sin(angle)).toFloat()
                    ),
                    end = Offset(
                        cx + (rOuter * kotlin.math.cos(angle)).toFloat(),
                        cy + (rOuter * kotlin.math.sin(angle)).toFloat()
                    ),
                    strokeWidth = 2.dp.toPx()
                )
            }
            if (cfg.limitGb > 0) {
                tick(cfg.warnGb / cfg.limitGb, warnTick)
                tick(cfg.dangerGb / cfg.limitGb, dangerTick)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "বাকি আছে", fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(Fmt.bytes(p.remaining), style = tnum(32.0, FontWeight.SemiBold))
            Text(
                "${Fmt.bn(trimNumId(cfg.limitGb))} GB-এর মধ্যে · ${Fmt.pct(p.pctUsed)} শেষ",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun BudgetBar(s: Summary, p: PlanResult) {
    val pct = p.todayPctOfBudget
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(
                "আজকের বাজেট", fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (pct != null) "বাজেটের ${Fmt.pct(pct)} শেষ" else "—",
                fontSize = 12.sp,
                color = if (pct != null && pct > 100) warnColor()
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(6.dp))
        // bar-এর মাপ: বাজেট = ২/৩ অংশে tick, তার পরে অতিরিক্ত
        val budgetFrac = 0.666f
        val fillFrac = if (pct != null)
            (pct / 100.0 * budgetFrac).toFloat().coerceIn(0f, 1f) else 0f
        Box(
            Modifier.fillMaxWidth().height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Box(
                Modifier.fillMaxHeight()
                    .fillMaxWidth(minOf(fillFrac, budgetFrac))
                    .background(MaterialTheme.colorScheme.primary)
            )
            if (fillFrac > budgetFrac) {
                Box(
                    Modifier.fillMaxHeight()
                        .fillMaxWidth(fillFrac)
                        .padding(start = 0.dp)
                ) {
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth()
                            .background(Color.Transparent)
                    )
                }
                // অতিরিক্ত অংশ amber (বাজেট tick-এর পর থেকে)
                Row(Modifier.fillMaxSize()) {
                    Spacer(Modifier.fillMaxWidth(budgetFrac))
                    Box(
                        Modifier.fillMaxHeight()
                            .weight(max(fillFrac - budgetFrac, 0.001f))
                            .background(warnColor())
                    )
                    Spacer(Modifier.weight(max(1f - fillFrac, 0.001f)))
                }
            }
            Row(Modifier.fillMaxSize()) {
                Spacer(Modifier.fillMaxWidth(budgetFrac))
                Box(
                    Modifier.width(2.dp).fillMaxHeight()
                        .background(MaterialTheme.colorScheme.onSurface)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "আজ ${Fmt.bytes(s.todayMobile)} / নিরাপদ বাজেট ${Fmt.bytes(p.safePerDay)}",
            fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PaceBar(p: PlanResult) {
    val ratio = p.ratio
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(
                "গতির অবস্থা", fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                Plan.statusLabel(p.status),
                fontSize = 12.sp,
                color = when (p.status) {
                    PaceStatus.DANGER, PaceStatus.EXHAUSTED, PaceStatus.EXPIRED ->
                        MaterialTheme.colorScheme.error
                    PaceStatus.OVER, PaceStatus.WATCH -> warnColor()
                    PaceStatus.SAFE -> MaterialTheme.colorScheme.primary
                    PaceStatus.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Spacer(Modifier.height(6.dp))
        val fill = if (ratio != null) (ratio / 2.0).toFloat().coerceIn(0f, 1f) else 0f
        val color = when {
            ratio == null -> MaterialTheme.colorScheme.outline
            ratio > 1.25 -> MaterialTheme.colorScheme.error
            ratio > 1.0 -> warnColor()
            else -> MaterialTheme.colorScheme.primary
        }
        Box(
            Modifier.fillMaxWidth().height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            if (fill > 0f) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth(fill).background(color)
                )
            }
            // ১.০× marker মাঝখানে
            Row(Modifier.fillMaxSize()) {
                Spacer(Modifier.fillMaxWidth(0.5f))
                Box(
                    Modifier.width(2.dp).fillMaxHeight()
                        .background(MaterialTheme.colorScheme.onSurface)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            when {
                ratio == null -> "গড় জমলেই গতির তুলনা আসবে (মাঝের দাগ = বাজেটের সমান গতি)"
                else -> "সবচেয়ে খারাপ signal অনুযায়ী গতি বাজেটের ${Fmt.num(ratio, 2)}× " +
                    "(মাঝের দাগ = ১.০×)"
            },
            fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RxTxBar(label: String, rx: Long, tx: Long) {
    val total = max(rx + tx, 1L).toDouble()
    Column {
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            if (rx > 0) Box(
                Modifier.fillMaxHeight()
                    .weight((rx / total).toFloat().coerceAtLeast(0.001f))
                    .background(MaterialTheme.colorScheme.secondary)
            )
            if (tx > 0) Box(
                Modifier.fillMaxHeight()
                    .weight((tx / total).toFloat().coerceAtLeast(0.001f))
                    .background(MaterialTheme.colorScheme.tertiary)
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.KeyboardArrowDown, contentDescription = "Download",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.secondary
            )
            Text(
                "${Fmt.bytes(rx)} (${Fmt.pct(rx / total * 100)})",
                fontSize = 12.5.sp, modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Filled.KeyboardArrowUp, contentDescription = "Upload",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.tertiary
            )
            Text("${Fmt.bytes(tx)} (${Fmt.pct(tx / total * 100)})", fontSize = 12.5.sp)
        }
    }
}

// ---------------- Chart (scrub + tooltip) ----------------

@Composable
private fun BarChart(
    values: List<Double>,
    labels: List<String>,
    labelEvery: Int = 1,
    highlightIndex: Int = -1,
    referenceValue: Double? = null,
    referenceLabel: String? = null,
    missing: Set<Int> = emptySet(),
    tooltipFor: (Int, Double) -> String
) {
    var selected by remember(values) { mutableIntStateOf(-1) }
    val haptic = LocalHapticFeedback.current
    val primary = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val peakValue = remember(values) { values.maxOrNull() ?: 0.0 }
    val peakIndex = remember(values) {
        values.indices.maxByOrNull { values[it] } ?: -1
    }
    val maxV = max(peakValue, referenceValue ?: 0.0).coerceAtLeast(1.0)
    val avgRef = referenceValue
    val dashSmall = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) }
    val dashLine = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) }

    Column {
        Box(Modifier.fillMaxWidth().height(30.dp)) {
            if (selected in values.indices) {
                val frac = (selected + 0.5f) / values.size
                Box(
                    Modifier.fillMaxWidth().wrapContentWidth(
                        when {
                            frac < 0.25f -> Alignment.Start
                            frac > 0.75f -> Alignment.End
                            else -> Alignment.CenterHorizontally
                        }
                    )
                ) {
                    Text(
                        tooltipFor(selected, values[selected]),
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            } else {
                if (peakIndex >= 0 && values[peakIndex] > 0) {
                    Text(
                        "সবচেয়ে বেশি: ${tooltipFor(peakIndex, values[peakIndex])}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                }
            }
        }
        Canvas(
            Modifier.fillMaxWidth().height(120.dp)
                .pointerInput(values) {
                    detectTapGestures { offset ->
                        val idx = (offset.x / size.width * values.size).toInt()
                            .coerceIn(0, values.size - 1)
                        if (idx != selected) {
                            selected = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
                .pointerInput(values) {
                    detectDragGestures { change, _ ->
                        val idx = (change.position.x / size.width * values.size).toInt()
                            .coerceIn(0, values.size - 1)
                        if (idx != selected) {
                            selected = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
        ) {
            val slotW = size.width / values.size
            val barW = slotW * 0.55f
            val baseY = size.height - 10.dp.toPx()
            val chartH = baseY - 6.dp.toPx()
            // baseline
            drawLine(grid, Offset(0f, baseY), Offset(size.width, baseY), 1.dp.toPx())
            values.forEachIndexed { i, v ->
                val x = slotW * i + (slotW - barW) / 2
                if (i in missing) {
                    // তথ্য নেই — ফাঁকা dashed outline bar
                    drawRoundRect(
                        color = grid,
                        topLeft = Offset(x, baseY - chartH * 0.35f),
                        size = Size(barW, chartH * 0.35f),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = dashSmall
                        )
                    )
                    return@forEachIndexed
                }
                val h = (v / maxV * chartH).toFloat().coerceAtLeast(if (v > 0) 3.dp.toPx() else 0f)
                val alpha = when {
                    i == selected -> 1f
                    i == highlightIndex -> 1f
                    avgRef != null && v > avgRef -> 0.55f
                    v == peakValue && v > 0 -> 1f
                    else -> 0.32f
                }
                if (h > 0f) {
                    drawRoundRect(
                        color = primary.copy(alpha = alpha),
                        topLeft = Offset(x, baseY - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
                if (i == highlightIndex) {
                    drawCircle(
                        color = primary, radius = 3.dp.toPx(),
                        center = Offset(slotW * i + slotW / 2, baseY + 6.dp.toPx())
                    )
                }
            }
            if (avgRef != null && avgRef > 0) {
                val y = baseY - (avgRef / maxV * chartH).toFloat()
                drawLine(
                    color = primary.copy(alpha = 0.7f),
                    start = Offset(0f, y), end = Offset(size.width, y),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = dashLine
                )
            }
        }
        if (referenceLabel != null) {
            Text(
                referenceLabel, fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.End)
            )
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, label ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (i % labelEvery == 0) {
                        Text(
                            label, fontSize = 10.sp,
                            color = if (i == selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

// ---------------- দিন ----------------

/**
 * Card-এর একটা টুকরো (lazy row): background + hairline border,
 * প্রথম/শেষ টুকরোতে corner radius। সব row মিলে একটা card দেখায়,
 * কিন্তু প্রতিটা row আলাদা LazyColumn item — recycling হয়।
 */
private fun Modifier.cardSegment(
    surface: Color,
    line: Color,
    first: Boolean,
    last: Boolean
): Modifier {
    val shape = RoundedCornerShape(
        topStart = if (first) 18.dp else 0.dp,
        topEnd = if (first) 18.dp else 0.dp,
        bottomStart = if (last) 18.dp else 0.dp,
        bottomEnd = if (last) 18.dp else 0.dp
    )
    return this.background(surface, shape).drawBehind {
        val stroke = 1.dp.toPx()
        val r = 18.dp.toPx()
        val topInset = if (first) r else 0f
        val bottomInset = if (last) r else 0f
        drawLine(
            line, Offset(stroke / 2, topInset),
            Offset(stroke / 2, size.height - bottomInset), stroke
        )
        drawLine(
            line, Offset(size.width - stroke / 2, topInset),
            Offset(size.width - stroke / 2, size.height - bottomInset), stroke
        )
        if (first) {
            drawLine(line, Offset(r, stroke / 2), Offset(size.width - r, stroke / 2), stroke)
            drawArc(
                line, startAngle = 180f, sweepAngle = 90f, useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(2 * r - stroke, 2 * r - stroke),
                style = Stroke(width = stroke)
            )
            drawArc(
                line, startAngle = 270f, sweepAngle = 90f, useCenter = false,
                topLeft = Offset(size.width - 2 * r + stroke / 2, stroke / 2),
                size = Size(2 * r - stroke, 2 * r - stroke),
                style = Stroke(width = stroke)
            )
        }
        if (last) {
            drawLine(
                line, Offset(r, size.height - stroke / 2),
                Offset(size.width - r, size.height - stroke / 2), stroke
            )
            drawArc(
                line, startAngle = 90f, sweepAngle = 90f, useCenter = false,
                topLeft = Offset(stroke / 2, size.height - 2 * r + stroke / 2),
                size = Size(2 * r - stroke, 2 * r - stroke),
                style = Stroke(width = stroke)
            )
            drawArc(
                line, startAngle = 0f, sweepAngle = 90f, useCenter = false,
                topLeft = Offset(
                    size.width - 2 * r + stroke / 2,
                    size.height - 2 * r + stroke / 2
                ),
                size = Size(2 * r - stroke, 2 * r - stroke),
                style = Stroke(width = stroke)
            )
        }
    }
}

@Composable
private fun DaysTab(
    snapshot: Snapshot, loading: Boolean, onRefresh: () -> Unit,
    onSettings: (AppSettings) -> Unit = {}
) {
    val s = snapshot.summary
    val p = snapshot.plan
    val range = snapshot.settings.daysRange.takeIf { it in listOf(7, 14, 30) } ?: 14
    val last14 = remember(s.perDay, range) { s.perDay.takeLast(range) }
    val completePts = remember(s.perDay) {
        s.perDay.filter { it.complete && it.hasData && it.coverage >= 0.5 }
    }
    val maxDay = remember(completePts) { completePts.maxByOrNull { it.mobile } }
    val minDay = remember(completePts) { completePts.minByOrNull { it.mobile } }
    val chartValues = remember(last14) { last14.map { it.mobile.toDouble() } }
    val chartLabels = remember(last14, snapshot.settings.digitLang) {
        last14.map { if (it.isToday) "আজ" else Fmt.bn(it.date.dayOfMonth.toString()) }
    }
    val chartMissing = remember(last14) {
        last14.indices.filter { !last14[it].hasData }.toSet()
    }
    val now7 = remember(s.perDay) {
        s.perDay.filter { it.complete && it.hasData }.takeLast(7).sumOf { it.mobile }
    }
    val reversedDays = remember(s.perDay) { s.perDay.reversed() }
    val maxMobile = remember(s.perDay) {
        max(s.perDay.maxOfOrNull { it.mobile } ?: 0L, 1L)
    }
    val surface = MaterialTheme.colorScheme.surface
    val line = MaterialTheme.colorScheme.outlineVariant

    Refreshable(loading = loading, onRefresh = onRefresh) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp
            )
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(7, 14, 30).forEach { r ->
                        val selected = range == r
                        Box(
                            Modifier.weight(1f).height(40.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.surface
                                    else Color.Transparent
                                )
                                .clickable {
                                    onSettings(snapshot.settings.copy(daysRange = r))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${Fmt.bn(r.toString())} দিন",
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item {
                Box(Modifier.padding(bottom = 14.dp)) {
                    CardBox {
                        SectionTitle(
                            "শেষ ${Fmt.bn(last14.size.toString())} দিন (mobile)",
                            "ফাঁকা dashed bar = তথ্য নেই · bar-এ চাপ/টানো"
                        )
                        if (last14.all { !it.hasData && it.mobile == 0L }) {
                            EmptyBox("হিসাব জমছে — কাল থেকে দিনের chart দেখা যাবে")
                        } else {
                            BarChart(
                                values = chartValues,
                                labels = chartLabels,
                                labelEvery = if (last14.size > 7) 2 else 1,
                                highlightIndex = last14.indexOfFirst { it.isToday },
                                referenceValue = p.safePerDay.takeIf { it > 0 },
                                referenceLabel = if (p.safePerDay > 0)
                                    "বাজেট ${Fmt.bytes(p.safePerDay)}/দিন (dashed line)" +
                                        (p.avgComplete?.let { " · গড় ${Fmt.bytes(it)}/দিন" } ?: "")
                                else null,
                                missing = chartMissing,
                                tooltipFor = { i, v ->
                                    val pt = last14[i]
                                    if (!pt.hasData) "${dateLabel(pt.date)} · হিসাব নেই"
                                    else "${dateLabel(pt.date)} · mobile ${Fmt.bytes(v)} · WiFi ${Fmt.bytes(pt.wifi)}"
                                }
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row {
                            StatCell(
                                "সবচেয়ে বেশি দিন",
                                maxDay?.let {
                                    "${dateLabel(it.date)} · ${Fmt.bytes(it.mobile)}"
                                } ?: "—",
                                Modifier.weight(1f)
                            )
                            StatCell(
                                "সবচেয়ে কম দিন",
                                minDay?.let {
                                    "${dateLabel(it.date)} · ${Fmt.bytes(it.mobile)}"
                                } ?: "—",
                                Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                Box(Modifier.padding(bottom = 14.dp)) {
                    CardBox {
                        SectionTitle(
                            "সপ্তাহের তুলনা",
                            "শেষ পূর্ণ ৭ দিন বনাম আগের পূর্ণ ৭ দিন (আজ বাদ, missing দিন বাদ দিয়ে)"
                        )
                        if (!s.weekPrevAvailable) {
                            EmptyBox(
                                "তুলনার জন্য দুই পাশেই ৭টা পূর্ণ দিনের হিসাব লাগবে — এখনো জমেনি"
                            )
                        } else {
                            val maxW = max(now7, s.weekPrev).coerceAtLeast(1)
                            WeekBar("শেষ ৭ দিন", now7, maxW)
                            Spacer(Modifier.height(10.dp))
                            WeekBar("আগের ৭ দিন", s.weekPrev, maxW)
                            Spacer(Modifier.height(10.dp))
                            val ch = s.weekChangePct
                            Text(
                                when {
                                    ch == null -> "পরিবর্তন হিসাব করা যাচ্ছে না"
                                    ch > 0 -> "আগের সপ্তাহের চেয়ে ${Fmt.pct(ch)} বেশি খরচ"
                                    ch < 0 -> "আগের সপ্তাহের চেয়ে ${Fmt.pct(-ch)} কম খরচ"
                                    else -> "আগের সপ্তাহের সমান খরচ"
                                },
                                fontSize = 13.sp,
                                color = if (ch != null && ch > 0) warnColor()
                                else MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row {
                            StatCell(
                                "শেষ ৭ দিন (আজসহ)", Fmt.bytes(s.weekNow),
                                Modifier.weight(1f)
                            )
                            StatCell(
                                "এই মাসে mobile", Fmt.bytes(s.monthMobile),
                                Modifier.weight(1f)
                            )
                            StatCell(
                                "এই মাসে WiFi", Fmt.bytes(s.monthWifi),
                                Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                Box(Modifier.padding(bottom = 14.dp)) {
                    CardBox {
                        SectionTitle(
                            "কোন সময়ে data পোড়ে",
                            "শেষ ৭ দিন × ৪-ঘণ্টার slot (mobile)"
                        )
                        Heatmap(s)
                    }
                }
            }

            // দিনের তালিকা — প্রতি দিন আলাদা lazy item
            item {
                Column(
                    Modifier.fillMaxWidth()
                        .cardSegment(surface, line, first = true, last = false)
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp)
                ) {
                    SectionTitle("দিনভিত্তিক তালিকা")
                }
            }
            items(reversedDays, key = { it.date }) { pt ->
                DayRow(pt = pt, maxMobile = maxMobile, surface = surface, line = line)
            }
            item {
                Column(
                    Modifier.fillMaxWidth()
                        .cardSegment(surface, line, first = false, last = true)
                        .padding(start = 18.dp, end = 18.dp, bottom = 14.dp)
                ) {
                    if (s.adjustmentTotal != 0L) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "সংশোধন (adjustment): ${Fmt.bytes(s.adjustmentTotal)} — " +
                                "দিনের তালিকার বাইরে, মোটে যোগ আছে।",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayRow(pt: DayPoint, maxMobile: Long, surface: Color, line: Color) {
    Column(
        Modifier.fillMaxWidth()
            .cardSegment(surface, line, first = false, last = false)
            .padding(horizontal = 18.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.width(92.dp)) {
                Text(
                    dateLabel(pt.date) + if (pt.isToday) " (আজ)" else "",
                    fontSize = 13.sp,
                    fontWeight = if (pt.isToday) FontWeight.SemiBold
                    else FontWeight.Normal
                )
                Text(
                    Fmt.bn(pt.date.format(FMT_WEEKDAY)),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                Modifier.weight(1f).height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                if (pt.hasData && pt.mobile > 0) {
                    Box(
                        Modifier.fillMaxHeight()
                            .fillMaxWidth(
                                (pt.mobile.toFloat() / maxMobile)
                                    .coerceIn(0.02f, 1f)
                            )
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    if (pt.hasData) Fmt.bytes(pt.mobile) else "তথ্য নেই",
                    style = tnum(13.0, FontWeight.SemiBold),
                    color = if (pt.hasData) MaterialTheme.colorScheme.onSurface
                    else warnColor()
                )
                Text(
                    "WiFi ${Fmt.bytes(pt.wifi)}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun WeekBar(label: String, value: Long, maxValue: Long) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
            Text(Fmt.bytes(value), style = tnum(12.5, FontWeight.SemiBold))
        }
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Box(
                Modifier.fillMaxHeight()
                    .fillMaxWidth((value.toFloat() / maxValue).coerceIn(0.01f, 1f))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun Heatmap(s: Summary) {
    var selected by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val maxV = s.heatmap.flatten().maxOrNull() ?: 0L
    val primary = MaterialTheme.colorScheme.primary
    val low = MaterialTheme.colorScheme.surfaceContainerLow
    Column {
        if (maxV == 0L) {
            EmptyBox("ঘণ্টার হিসাব জমছে — কয়েক দিন গেলেই pattern দেখা যাবে")
            return@Column
        }
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(52.dp))
            listOf("০–৪", "৪–৮", "৮–১২", "১২–১৬", "১৬–২০", "২০–২৪").forEach {
                Text(
                    Fmt.bn(it), fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        s.heatmapDates.forEachIndexed { row, date ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    dateLabel(date), fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(52.dp)
                )
                s.heatmap[row].forEachIndexed { col, v ->
                    val frac = if (maxV > 0) v.toFloat() / maxV else 0f
                    val alpha = when {
                        v == 0L -> 0f
                        frac <= 0.25f -> 0.15f
                        frac <= 0.5f -> 0.35f
                        frac <= 0.75f -> 0.6f
                        else -> 0.9f
                    }
                    Box(
                        Modifier.weight(1f).height(28.dp).padding(horizontal = 2.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (alpha == 0f) low else primary.copy(alpha = alpha))
                            .border(
                                if (selected == row to col) 2.dp else 0.dp,
                                if (selected == row to col) primary else Color.Transparent,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { selected = row to col }
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "কম", fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(6.dp))
            listOf(0f, 0.15f, 0.35f, 0.6f, 0.9f).forEach { a ->
                Box(
                    Modifier.size(14.dp).clip(RoundedCornerShape(4.dp))
                        .background(if (a == 0f) low else primary.copy(alpha = a))
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                "বেশি", fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            selected?.let { (r, c) ->
                Text(
                    "${dateLabel(s.heatmapDates[r])} · ${Fmt.bn((c * 4).toString())}–${Fmt.bn((c * 4 + 4).toString())}টা · ${Fmt.bytes(s.heatmap[r][c])}",
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

// ---------------- App ----------------

@Composable
private fun AppsTab(snapshot: Snapshot, loading: Boolean, onRefresh: () -> Unit) {
    val s = snapshot.summary
    var query by rememberSaveable { mutableStateOf("") }
    var network by rememberSaveable { mutableIntStateOf(0) }   // 0 mobile, 1 wifi, 2 মোট
    var scopeToday by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableIntStateOf(0) }    // 0 সব, 1 user, 2 system
    var sort by rememberSaveable { mutableIntStateOf(0) }      // 0 খরচ, 1 নাম, 2 download, 3 upload
    var sortMenu by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<AppUsage?>(null) }
    val onAppClick = remember<(AppUsage) -> Unit> { { selected = it } }

    // Derived list remember-এ — search keystroke-এ merge/sort আবার নয়
    val baseApps: List<AppUsage> = remember(s, network, scopeToday) {
        when {
            network == 0 && !scopeToday -> s.appsMobile
            network == 0 && scopeToday -> s.appsTodayMobile
            network == 1 && !scopeToday -> s.appsWifi
            network == 1 && scopeToday -> s.appsTodayWifi
            else -> {
                val mob = if (scopeToday) s.appsTodayMobile else s.appsMobile
                val wifi = if (scopeToday) s.appsTodayWifi else s.appsWifi
                val map = HashMap<Int, AppUsage>()
                for (a in mob + wifi) {
                    val old = map[a.uid]
                    map[a.uid] = if (old == null) a else old.copy(
                        rx = old.rx + a.rx, tx = old.tx + a.tx
                    )
                }
                map.values.sortedByDescending { it.total }
            }
        }
    }
    val grandTotal = when {
        network == 0 && !scopeToday -> s.totalMobile
        network == 0 && scopeToday -> s.todayMobile
        network == 1 && !scopeToday -> s.totalWifi
        network == 1 && scopeToday -> s.todayWifi
        scopeToday -> s.todayAll
        else -> s.totalAll
    }
    val unattributed = when {
        network == 0 && !scopeToday -> s.unattributedMobile
        network == 1 && !scopeToday -> s.unattributedWifi
        network == 2 && !scopeToday -> s.unattributedMobile + s.unattributedWifi
        else -> 0L
    }
    val filtered = remember(baseApps, query, filter, sort) {
        baseApps
            .filter {
                when (filter) {
                    1 -> !it.system
                    2 -> it.system
                    else -> true
                }
            }
            .filter {
                query.isBlank() || it.name.contains(query, true) ||
                    it.pkg.contains(query, true)
            }
            .let { list ->
                when (sort) {
                    1 -> list.sortedBy { it.name.lowercase() }
                    2 -> list.sortedByDescending { it.rx }
                    3 -> list.sortedByDescending { it.tx }
                    else -> list.sortedByDescending { it.total }
                }
            }
    }
    val maxApp = remember(filtered) {
        max(filtered.maxOfOrNull { it.total } ?: 0L, 1L)
    }
    val baseTotal = remember(baseApps) { baseApps.sumOf { it.total } }
    val sortLabels = listOf("খরচ অনুযায়ী", "নাম অনুযায়ী", "Download অনুযায়ী", "Upload অনুযায়ী")
    val surface = MaterialTheme.colorScheme.surface
    val line = MaterialTheme.colorScheme.outlineVariant

    Refreshable(loading = loading, onRefresh = onRefresh) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp
            )
        ) {
            item {
                Box(Modifier.padding(bottom = 12.dp)) {
                    CardBox {
                        Row {
                            StatCell("মোট খরচ", Fmt.bytes(baseTotal), Modifier.weight(1f))
                            StatCell("App সংখ্যা", Fmt.bn(baseApps.size.toString()), Modifier.weight(1f))
                            StatCell("হিসাবের বাইরে", Fmt.bytes(unattributed), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (scopeToday) "আজকের হিসাব" else "Pack শুরুর পর থেকে",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                Box(Modifier.padding(bottom = 12.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("App খুঁজো") },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(
                                        Icons.Filled.Clear,
                                        contentDescription = "Search মুছো"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(999.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor =
                                MaterialTheme.colorScheme.surfaceContainerLow,
                            focusedContainerColor =
                                MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedBorderColor = Color.Transparent,
                            focusedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState())
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("Mobile", "WiFi", "মোট").forEachIndexed { i, label ->
                        FilterChip(
                            selected = network == i,
                            onClick = { network = i },
                            label = { Text(label) },
                            leadingIcon = if (network == i) {
                                {
                                    Icon(
                                        Icons.Filled.Check, contentDescription = null,
                                        Modifier.size(16.dp)
                                    )
                                }
                            } else null
                        )
                    }
                    FilterChip(
                        selected = scopeToday,
                        onClick = { scopeToday = !scopeToday },
                        label = { Text(if (scopeToday) "আজ" else "পুরো pack") }
                    )
                }
            }
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState())
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("সব", "User", "System").forEachIndexed { i, label ->
                        FilterChip(
                            selected = filter == i,
                            onClick = { filter = i },
                            label = { Text(label) },
                            leadingIcon = if (filter == i) {
                                {
                                    Icon(
                                        Icons.Filled.Check, contentDescription = null,
                                        Modifier.size(16.dp)
                                    )
                                }
                            } else null
                        )
                    }
                    Box {
                        FilterChip(
                            selected = false,
                            onClick = { sortMenu = true },
                            label = { Text(sortLabels[sort]) },
                            trailingIcon = {
                                Icon(
                                    Icons.Filled.ArrowDropDown,
                                    contentDescription = null,
                                    Modifier.size(18.dp)
                                )
                            }
                        )
                        DropdownMenu(
                            expanded = sortMenu,
                            onDismissRequest = { sortMenu = false }
                        ) {
                            sortLabels.forEachIndexed { i, label ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    leadingIcon = if (sort == i) {
                                        {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = null
                                            )
                                        }
                                    } else null,
                                    onClick = { sort = i; sortMenu = false }
                                )
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "${Fmt.bn(filtered.size.toString())}টা app · মোট ${Fmt.bytes(baseTotal)}" +
                        if (unattributed > 0)
                            " · হিসাবের বাইরে ${Fmt.bytes(unattributed)} (system/unattributed)"
                        else "",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
            if (!snapshot.permissionGranted && baseApps.isEmpty()) {
                item {
                    Box(Modifier.padding(bottom = 12.dp)) {
                        Banner(
                            "App-wise হিসাবের জন্য Usage access অনুমতি লাগবে — " +
                                "অনুমতি ছাড়া তালিকা ফাঁকা থাকবে, শূন্য খরচ নয়।"
                        )
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        EmptyBox(
                            if (query.isNotBlank())
                                "“$query” নামে কোনো app পাওয়া যায়নি"
                            else "এই হিসাবে এখনো কোনো app-এর খরচ জমেনি"
                        )
                        if (query.isNotBlank()) {
                            TextButton(onClick = { query = "" }) {
                                Text("Search মুছো")
                            }
                        }
                    }
                }
            } else {
                // প্রতি app আলাদা lazy item (key=uid) — শুধু দৃশ্যমান
                // row compose হয়, scroll-এ recycle হয়।
                itemsIndexed(filtered, key = { _, app -> app.uid }) { idx, app ->
                    AppRow(
                        app = app,
                        maxApp = maxApp,
                        grandTotal = grandTotal,
                        first = idx == 0,
                        last = idx == filtered.size - 1 && unattributed <= 0,
                        showDivider = idx < filtered.size - 1,
                        surface = surface,
                        line = line,
                        onClick = onAppClick
                    )
                }
                if (unattributed > 0) {
                    item {
                        Column(
                            Modifier.fillMaxWidth()
                                .cardSegment(surface, line, first = false, last = true)
                                .padding(horizontal = 18.dp)
                        ) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            MaterialTheme.colorScheme
                                                .surfaceContainerLow
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Info, contentDescription = null,
                                        tint = MaterialTheme.colorScheme
                                            .onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("হিসাবের বাইরে / system", fontSize = 14.sp)
                                    Text(
                                        "Device total-এর যে অংশ কোনো app-এর নামে যায়নি",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant
                                    )
                                }
                                Text(
                                    Fmt.bytes(unattributed),
                                    style = tnum(14.0, FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "VPN চললে অন্য app-এর খরচ VPN app-এর নামে জমতে পারে — " +
                        "device মোট ঠিক থাকে, app ভাগটা নয়।",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        }
    }

    selected?.let { app ->
        AppDetailSheet(app = app, grandTotal = grandTotal, onClose = { selected = null })
    }
}

@Composable
private fun AppRow(
    app: AppUsage,
    maxApp: Long,
    grandTotal: Long,
    first: Boolean,
    last: Boolean,
    showDivider: Boolean,
    surface: Color,
    line: Color,
    onClick: (AppUsage) -> Unit
) {
    Column(
        Modifier.fillMaxWidth()
            .cardSegment(surface, line, first = first, last = last)
            .padding(horizontal = 18.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .clickable { onClick(app) }
                .padding(vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app.pkg, app.name, 42.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    val ctxRow = LocalContext.current
                    val sharedCount = remember(app.uid) {
                        Store.packagesForUid(ctxRow, app.uid).size
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            app.name, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (sharedCount > 1) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "+${Fmt.bn((sharedCount - 1).toString())} app একসঙ্গে",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.KeyboardArrowDown, contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            Fmt.bytes(app.rx), fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            Icons.Filled.KeyboardArrowUp, contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            Fmt.bytes(app.tx), fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(Fmt.bytes(app.total), style = tnum(15.0, FontWeight.SemiBold))
                    Text(
                        if (grandTotal > 0)
                            Fmt.pct(app.total.toDouble() / grandTotal * 100)
                        else "",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Box(
                Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Box(
                    Modifier.fillMaxHeight()
                        .fillMaxWidth((app.total.toFloat() / maxApp).coerceIn(0.01f, 1f))
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                        )
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(start = 54.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppDetailSheet(app: AppUsage, grandTotal: Long, onClose: () -> Unit) {
    val ctx = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onClose,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app.pkg, app.name, 52.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        app.pkg.ifEmpty { "UID ${app.uid}" },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            val cm = ctx.getSystemService(
                                android.content.ClipboardManager::class.java
                            )
                            cm?.setPrimaryClip(
                                android.content.ClipData.newPlainText("package", app.pkg)
                            )
                        }
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(Fmt.bytes(app.total), style = tnum(19.0, FontWeight.SemiBold))
                    Text(
                        if (grandTotal > 0)
                            "মোটের ${Fmt.pct(app.total.toDouble() / grandTotal * 100)}"
                        else "",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.KeyboardArrowDown, contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(" Download", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Fmt.bytes(app.rx), style = tnum(16.0, FontWeight.SemiBold))
                }
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.KeyboardArrowUp, contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Text(" Upload", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Fmt.bytes(app.tx), style = tnum(16.0, FontWeight.SemiBold))
                }
            }
            Spacer(Modifier.height(14.dp))
            if (grandTotal > 0) {
                Box(
                    Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Box(
                        Modifier.fillMaxHeight()
                            .fillMaxWidth(
                                (app.total.toFloat() / grandTotal).coerceIn(0.01f, 1f)
                            )
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "মোট খরচের অংশ",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
            }
            val sharedPkgs = remember(app.uid) { Store.packagesForUid(ctx, app.uid) }
            if (sharedPkgs.size > 1) {
                Text(
                    "Shared UID — এরা একই UID ব্যবহার করে, খরচ আলাদা করা যায় না:",
                    fontSize = 12.5.sp, fontWeight = FontWeight.Medium
                )
                sharedPkgs.forEach { pkg ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(pkg, pkg, 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(pkg, fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (remember { Store.isVpnActive(ctx) }) {
                Text(
                    "VPN চলমান — অন্য app-এর খরচ VPN app-এর নামে জমতে পারে।",
                    fontSize = 12.sp, color = warnColor()
                )
            }
            if (app.pkg.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        try {
                            ctx.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${app.pkg}")
                                )
                            )
                        } catch (e: Exception) { /* কিছু নয় */ }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("App setting খুলো (data restrict করতে)")
                }
            }
        }
    }
}

/**
 * App icon cache (process-level): আগে প্রতি row main thread-এ
 * getApplicationIcon + bitmap বানাত, tab ফিরলেই আবার। এখন
 * LruCache + background load, placeholder অক্ষর-box।
 */
private object IconCache {
    private val cache = object : LruCache<String, ImageBitmap>(8 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.width * value.height * 4) / 1024
    }
    private val failed = java.util.Collections.synchronizedSet(HashSet<String>())

    fun get(pkg: String): ImageBitmap? = cache.get(pkg)
    fun isFailed(pkg: String): Boolean = pkg in failed

    fun load(ctx: Context, pkg: String): ImageBitmap? {
        cache.get(pkg)?.let { return it }
        if (pkg in failed) return null
        return try {
            val drawable = ctx.packageManager.getApplicationIcon(pkg)
            val bmp = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, 144, 144)
            drawable.draw(canvas)
            val img = bmp.asImageBitmap()
            cache.put(pkg, img)
            img
        } catch (e: Exception) {
            failed += pkg
            null
        }
    }
}

@Composable
private fun AppIcon(pkg: String, name: String, size: androidx.compose.ui.unit.Dp = 42.dp) {
    val ctx = LocalContext.current
    var bitmap by remember(pkg) { mutableStateOf(IconCache.get(pkg)) }
    LaunchedEffect(pkg) {
        if (bitmap == null && pkg.isNotEmpty() && !IconCache.isFailed(pkg)) {
            bitmap = withContext(Dispatchers.IO) { IconCache.load(ctx, pkg) }
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = name,
            modifier = Modifier.size(size).clip(RoundedCornerShape(12.dp))
                .border(
                    1.dp, MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(12.dp)
                )
        )
    } else {
        Box(
            Modifier.size(size).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                name.take(1).uppercase(),
                fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

// ---------------- প্যাক ----------------

@Composable
private fun PackTab(
    snapshot: Snapshot,
    loading: Boolean,
    onRefresh: () -> Unit,
    onSave: (PackConfig) -> Unit,
    onSnapshot: (Snapshot) -> Unit
) {
    val cfg = snapshot.cfg
    val s = snapshot.summary
    val p = snapshot.plan
    val now = System.currentTimeMillis()
    val totalMs = max(cfg.expiryMs - cfg.startMs, 1L)
    val elapsedMs = (now - cfg.startMs).coerceIn(0L, totalMs)
    val timeFrac = elapsedMs.toFloat() / totalMs
    var showNewPack by remember { mutableStateOf(false) }

    Refreshable(loading = loading, onRefresh = onRefresh) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            CardBox {
                SectionTitle(
                    cfg.packName,
                    "${dateLabel(cfg.startMs)} থেকে ${dateLabel(cfg.expiryMs)} পর্যন্ত"
                )
                Row {
                    StatCell("মোট খরচ", Fmt.bytes(s.totalMobile), Modifier.weight(1f))
                    StatCell("বাকি", Fmt.bytes(p.remaining), Modifier.weight(1f))
                    StatCell("ব্যবহার", Fmt.pct(p.pctUsed), Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                Row {
                    StatCell(
                        "মেয়াদ গেছে",
                        "${Fmt.bn((elapsedMs / 86400000L).toString())} / ${Fmt.bn((totalMs / 86400000L).toString())} দিন",
                        Modifier.weight(1f)
                    )
                    StatCell(
                        "প্রতি GB খরচ",
                        "৳${Fmt.num(Calc.costPerGb(cfg))}",
                        Modifier.weight(1f)
                    )
                    StatCell(
                        "নিরাপদ বাজেট",
                        Fmt.bytes(p.safePerDay) + "/দিন",
                        Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text("সময় বনাম data", fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                ProgressRow("সময় গেছে", timeFrac,
                    MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                ProgressRow(
                    "Data গেছে",
                    (p.pctUsed / 100).toFloat().coerceIn(0f, 1f),
                    if (p.pctUsed / 100 > timeFrac + 0.05) warnColor()
                    else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(14.dp))
                Row {
                    StatCell(
                        "খরচ হওয়া data-র দাম",
                        "৳${Fmt.num(Calc.consumedValue(cfg, s.totalMobile), 0)}",
                        Modifier.weight(1f)
                    )
                    StatCell(
                        "বাকি data-র দাম",
                        "৳${Fmt.num(Calc.remainingValue(cfg, s.totalMobile), 0)}",
                        Modifier.weight(1f)
                    )
                    StatCell("Pack-এর দাম", "৳${Fmt.num(cfg.price, 0)}", Modifier.weight(1f))
                }
                if (s.adjustmentTotal != 0L) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "মোটে সংশোধন (adjustment) ${Fmt.bytes(s.adjustmentTotal)} যোগ আছে — সেটিংসে তালিকা দেখা যাবে।",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            CardBox {
                SectionTitle("Pack health", "যাচাইযোগ্য অবস্থা — ভুয়া score নয়")
                val stale = s.collectedAtMs > 0 &&
                    System.currentTimeMillis() - s.collectedAtMs > 6L * 3600_000L
                listOf(
                    "গতি বনাম বাজেট" to Plan.statusLabel(p.status),
                    "মেয়াদ" to if (p.status == PaceStatus.EXPIRED) "মেয়াদ শেষ"
                        else "${Fmt.bn(p.daysLeftCal.toString())} দিন বাকি",
                    "হিসাবের সতেজতা" to if (s.collectedAtMs == 0L) "এখনো হয়নি"
                        else timeLabel(s.collectedAtMs) + if (stale) " · পুরনো" else "",
                    "Calibration" to if (s.adjustments.any { it.kind == "MANUAL" })
                        "মিলানো আছে" else "মিলানো নেই",
                    "Permission" to if (snapshot.permissionGranted) "Usage access আছে"
                        else "Usage access নেই"
                ).forEach { (label, value) ->
                    Row(
                        Modifier.fillMaxWidth().height(44.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                        Text(
                            value, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = { showNewPack = true },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("নতুন pack কিনেছি")
            }
        }

        item {
            PackForm(cfg = cfg, onSave = onSave)
        }
        item {
            val packSnackbar = remember { SnackbarHostState() }
            ArchiveCard(snapshot, onSnapshot, onRefresh, packSnackbar)
        }
    }
    }

    if (showNewPack) {
        NewPackSheet(
            snapshot = snapshot,
            onClose = { showNewPack = false },
            onDone = { newCfg ->
                showNewPack = false
                onSave(newCfg)
            }
        )
    }
}

@Composable
private fun ProgressRow(label: String, frac: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label, fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(76.dp)
        )
        Box(
            Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Box(
                Modifier.fillMaxHeight()
                    .fillMaxWidth(frac.coerceIn(0f, 1f))
                    .background(color)
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(Fmt.pct(frac * 100.0), style = tnum(12.0, FontWeight.SemiBold),
            modifier = Modifier.width(52.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PackForm(cfg: PackConfig, onSave: (PackConfig) -> Unit) {
    var name by remember(cfg) { mutableStateOf(cfg.packName) }
    var limit by remember(cfg) { mutableStateOf(trimNumId(cfg.limitGb)) }
    var price by remember(cfg) { mutableStateOf(trimNumId(cfg.price)) }
    var warn by remember(cfg) { mutableStateOf(trimNumId(cfg.warnGb)) }
    var danger by remember(cfg) { mutableStateOf(trimNumId(cfg.dangerGb)) }
    var startMs by remember(cfg) { mutableLongStateOf(cfg.startMs) }
    var expiryMs by remember(cfg) { mutableLongStateOf(cfg.expiryMs) }
    var error by remember { mutableStateOf<String?>(null) }
    var step by remember(cfg) { mutableIntStateOf(0) }

    val dirty = name != cfg.packName || limit != trimNumId(cfg.limitGb) ||
        price != trimNumId(cfg.price) || warn != trimNumId(cfg.warnGb) ||
        danger != trimNumId(cfg.dangerGb) || startMs != cfg.startMs ||
        expiryMs != cfg.expiryMs
    val packChanged = startMs != cfg.startMs ||
        (limit.toDoubleOrNull() ?: cfg.limitGb) != cfg.limitGb

    CardBox {
        SectionTitle("Pack সম্পাদনা", "ধাপ ${Fmt.bn((step + 1).toString())}/২ · সতর্কতার সীমা পার হলে notification আসবে")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(2) { i ->
                Box(
                    Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                        .background(
                            if (i <= step) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (step == 1) {
            val limitV = limit.toDoubleOrNull() ?: cfg.limitGb
            val priceV = price.toDoubleOrNull() ?: cfg.price
            val daysLeft = ((expiryMs - System.currentTimeMillis()) / 86400000.0)
                .coerceAtLeast(0.0)
            Text("নিশ্চিতকরণ — এই মানগুলো save হবে:", fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            listOf(
                "নাম" to name, "মোট" to "${Fmt.bn(limit)} GB", "দাম" to "৳${Fmt.bn(price)}",
                "প্রতি GB" to "৳${Fmt.num(if (limitV > 0) priceV / limitV else 0.0)}",
                "শুরু" to dateLabel(startMs), "মেয়াদ শেষ" to dateLabel(expiryMs),
                "সতর্কতা / জরুরি" to "${Fmt.bn(warn)} / ${Fmt.bn(danger)} GB",
                "নিরাপদ বাজেট (আনুমানিক)" to
                    if (daysLeft > 0) Fmt.bytes(limitV * 1e9 / daysLeft) + "/দিন" else "—"
            ).forEach { (label, value) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(label, fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f))
                    Text(value, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
            if (packChanged) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "শুরু/সীমা বদলালেও একই pack-এর হিসাব থাকবে (UUID identity) — ledger মুছবে না।",
                    fontSize = 12.sp, color = warnColor()
                )
            }
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error!!, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { step = 0 }, modifier = Modifier.weight(1f)) {
                    Text("ফিরে যাও")
                }
                Button(
                    onClick = {
                        val limitV2 = limit.toDoubleOrNull()
                        val priceV2 = price.toDoubleOrNull()
                        val warnV = warn.toDoubleOrNull()
                        val dangerV = danger.toDoubleOrNull()
                        error = when {
                            name.isBlank() -> "Pack-এর নাম দাও"
                            limitV2 == null || limitV2 <= 0 -> "সীমা ০-এর বেশি হতে হবে"
                            priceV2 == null || priceV2 < 0 -> "দাম ঠিকমতো দাও"
                            warnV == null || dangerV == null ||
                                warnV < 0 || warnV >= dangerV || dangerV > limitV2 ->
                                "সতর্কতা < জরুরি ≤ সীমা হতে হবে"
                            expiryMs <= startMs -> "মেয়াদ শেষ শুরুর পরে হতে হবে"
                            else -> null
                        }
                        if (error == null) {
                            onSave(
                                cfg.copy(
                                    packName = name.trim(),
                                    limitGb = limitV2!!, warnGb = warnV!!,
                                    dangerGb = dangerV!!, price = priceV2!!,
                                    startMs = startMs, expiryMs = expiryMs
                                )
                            )
                            step = 0
                        }
                    },
                    enabled = dirty,
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Save করো") }
            }
            return@CardBox
        }
        Field("Pack-এর নাম", name, { name = it })
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field("সীমা (GB)", limit, { limit = it }, Modifier.weight(1f), numeric = true)
            Field("দাম (৳)", price, { price = it }, Modifier.weight(1f), numeric = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field("সতর্কতা (GB)", warn, { warn = it }, Modifier.weight(1f), numeric = true)
            Field("জরুরি (GB)", danger, { danger = it }, Modifier.weight(1f), numeric = true)
        }
        Text(
            "সতর্কতা/জরুরি পরিমাণ পার হলে notification আসবে।",
            fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        DateTimeField("শুরু", startMs) { startMs = it }
        Spacer(Modifier.height(12.dp))
        DateTimeField("মেয়াদ শেষ", expiryMs) { expiryMs = it }
        if (packChanged) {
            Spacer(Modifier.height(10.dp))
            Text(
                "শুরু/সীমা বদলালেও একই pack-এর হিসাব থাকবে — নতুন pack-এর জন্য উপরের button।",
                fontSize = 12.sp, color = warnColor()
            )
        }
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(error!!, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (dirty) {
                TextButton(onClick = {
                    name = cfg.packName; limit = trimNumId(cfg.limitGb)
                    price = trimNumId(cfg.price); warn = trimNumId(cfg.warnGb)
                    danger = trimNumId(cfg.dangerGb)
                    startMs = cfg.startMs; expiryMs = cfg.expiryMs; error = null
                }) { Text("বাতিল") }
                Spacer(Modifier.width(8.dp))
            }
            Button(
                onClick = {
                    val limitV = limit.toDoubleOrNull()
                    val priceV = price.toDoubleOrNull()
                    val warnV = warn.toDoubleOrNull()
                    val dangerV = danger.toDoubleOrNull()
                    error = when {
                        name.isBlank() -> "Pack-এর নাম দাও"
                        limitV == null || limitV <= 0 -> "সীমা ০-এর বেশি হতে হবে"
                        priceV == null || priceV < 0 -> "দাম ঠিকমতো দাও"
                        warnV == null || dangerV == null ||
                            warnV < 0 || warnV >= dangerV || dangerV > limitV ->
                            "সতর্কতা < জরুরি ≤ সীমা হতে হবে"
                        expiryMs <= startMs -> "মেয়াদ শেষ শুরুর পরে হতে হবে"
                        expiryMs - startMs > 366L * 86400000L -> "মেয়াদ ৩৬৬ দিনের বেশি নয়"
                        else -> null
                    }
                    if (error == null) {
                        onSave(
                            PackConfig(
                                packName = name.trim(),
                                limitGb = limitV!!, warnGb = warnV!!,
                                dangerGb = dangerV!!, price = priceV!!,
                                startMs = startMs, expiryMs = expiryMs
                            )
                        )
                    }
                },
                enabled = dirty,
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) { Text("Save করো") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimeField(label: String, ms: Long, onChange: (Long) -> Unit) {
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    val zoned = Instant.ofEpochMilli(ms).atZone(DHAKA)
    Column {
        Text(
            label, fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = { showDate = true },
                modifier = Modifier.weight(1.4f).height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.DateRange, contentDescription = null,
                    Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text(dateLabel(ms))
            }
            OutlinedButton(
                onClick = { showTime = true },
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    Fmt.bn(zoned.format(FMT_TIME))
                )
            }
        }
    }
    if (showDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = zoned.toLocalDate()
                .atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    val picked = state.selectedDateMillis
                    if (picked != null) {
                        val date = Instant.ofEpochMilli(picked)
                            .atZone(java.time.ZoneOffset.UTC).toLocalDate()
                        onChange(
                            date.atTime(zoned.toLocalTime()).atZone(DHAKA)
                                .toInstant().toEpochMilli()
                        )
                    }
                    showDate = false
                }) { Text("ঠিক আছে") }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) { Text("বাতিল") }
            }
        ) { DatePicker(state = state) }
    }
    if (showTime) {
        val state = rememberTimePickerState(
            initialHour = zoned.hour,
            initialMinute = zoned.minute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = {
                    onChange(
                        zoned.toLocalDate()
                            .atTime(LocalTime.of(state.hour, state.minute))
                            .atZone(DHAKA).toInstant().toEpochMilli()
                    )
                    showTime = false
                }) { Text("ঠিক আছে") }
            },
            dismissButton = {
                TextButton(onClick = { showTime = false }) { Text("বাতিল") }
            },
            title = { Text("সময় বেছে নাও") },
            text = {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = state)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewPackSheet(
    snapshot: Snapshot,
    onClose: () -> Unit,
    onDone: (PackConfig) -> Unit
) {
    val cfg = snapshot.cfg
    val s = snapshot.summary
    var name by remember { mutableStateOf(cfg.packName) }
    var limit by remember { mutableStateOf(trimNumId(cfg.limitGb)) }
    var price by remember { mutableStateOf(trimNumId(cfg.price)) }
    var days by remember { mutableStateOf("30") }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onClose,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text("নতুন pack শুরু", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "বর্তমান pack: ${cfg.packName} · খরচ ${Fmt.bytes(s.totalMobile)} · " +
                    "বাকি ছিল ${Fmt.bytes(snapshot.plan.remaining)}। " +
                    "পুরনো হিসাব archive-এ থাকবে, মুছবে না।",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Field("Pack-এর নাম", name, { name = it })
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Field("সীমা (GB)", limit, { limit = it }, Modifier.weight(1f), numeric = true)
                Field("দাম (৳)", price, { price = it }, Modifier.weight(1f), numeric = true)
            }
            Field("মেয়াদ (দিন)", days, { days = it }, numeric = true)
            if (error != null) {
                Text(error!!, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(8.dp))
            }
            Button(
                onClick = {
                    val limitV = limit.toDoubleOrNull()
                    val priceV = price.toDoubleOrNull()
                    val daysV = days.toIntOrNull()
                    error = when {
                        name.isBlank() -> "Pack-এর নাম দাও"
                        limitV == null || limitV <= 0 -> "সীমা ০-এর বেশি হতে হবে"
                        priceV == null || priceV < 0 -> "দাম ঠিকমতো দাও"
                        daysV == null || daysV <= 0 || daysV > 366 ->
                            "মেয়াদ ১–৩৬৬ দিন হতে হবে"
                        else -> null
                    }
                    if (error == null) {
                        val now = System.currentTimeMillis()
                        val warnV = (limitV!! * 0.8)
                        val dangerV = (limitV * 0.9)
                        onDone(
                            PackConfig(
                                packUuid = java.util.UUID.randomUUID().toString(),
                                packName = name.trim(),
                                limitGb = limitV,
                                warnGb = warnV,
                                dangerGb = dangerV,
                                price = priceV!!,
                                startMs = now,
                                expiryMs = now + daysV!!.toLong() * 86400000L
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) { Text("নতুন pack শুরু করো") }
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    numeric: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text
        ),
        modifier = modifier.fillMaxWidth().padding(bottom = 12.dp)
    )
}

// ---------------- সেটিংস ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(
    snapshot: Snapshot,
    onSettings: (AppSettings) -> Unit,
    onRefresh: () -> Unit,
    onSnapshot: (Snapshot) -> Unit,
    snackbar: SnackbarHostState,
    resumeTick: Int,
    onCheckUpdate: () -> Unit = {},
    updateChecking: Boolean = false,
    onReconcile: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val settings = snapshot.settings
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableIntStateOf(0) } // 1 alert, 2 pack, 3 all, 4 all-confirm2
    var importPreview by remember { mutableStateOf<Export.ImportData?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            thread {
                val text = try {
                    ctx.contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.readText()
                } catch (e: Exception) { null }
                val result = if (text == null)
                    Result.failure(Exception("file পড়া যায়নি"))
                else Export.parseJson(text)
                Handler(Looper.getMainLooper()).post {
                    result.onSuccess { importPreview = it }
                        .onFailure {
                            scope.launch {
                                snackbar.showSnackbar(
                                    "Import হয়নি: ${it.message ?: "ভুল format"}"
                                )
                            }
                        }
                }
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            CardBox {
                SectionTitle("১. চেহারা ও সংখ্যা", "থিম ও সংখ্যার ভাষা")
                SegmentedRow(
                    options = listOf("System", "Light", "Dark"),
                    selected = settings.themeMode
                ) { onSettings(settings.copy(themeMode = it)) }
                Spacer(Modifier.height(16.dp))
                Text("সংখ্যার ভাষা", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                SegmentedRow(
                    options = listOf("বাংলা অঙ্ক", "English digits"),
                    selected = settings.digitLang
                ) {
                    onSettings(settings.copy(digitLang = it))
                    thread {
                        val snap = Store.loadSnapshot(ctx)
                        Handler(Looper.getMainLooper()).post { onSnapshot(snap) }
                    }
                }
            }
        }

        item {
            CardBox {
                SectionTitle("২. সতর্কতা")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Alert notification", fontSize = 14.sp)
                        Text(
                            "বাজেট ৮০/১০০/১৫০%, সতর্কতা/জরুরি সীমা, গতি বেশি হলে",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.notifications,
                        onCheckedChange = {
                            onSettings(settings.copy(notifications = it))
                        }
                    )
                }
                val notifGranted = remember(resumeTick) {
                    Build.VERSION.SDK_INT < 33 ||
                        ctx.checkSelfPermission(
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                }
                if (!notifGranted) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "System notification permission বন্ধ আছে — alert আসবে না।",
                        fontSize = 12.5.sp, color = warnColor()
                    )
                    TextButton(onClick = {
                        try {
                            ctx.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${ctx.packageName}")
                                )
                            )
                        } catch (e: Exception) { /* কিছু নয় */ }
                    }) { Text("Permission দাও") }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Alert আসে হিসাব update-এর সময় (app খুললে, widget-এ, প্রতি ৬ ঘণ্টার alarm-এ)। " +
                        "Doze-এ alarm দেরি হতে পারে, তাই alert সর্বোচ্চ ~৬ ঘণ্টা দেরিতে আসতে পারে।",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            CardBox {
                SectionTitle("৩. হিসাবের উৎস ও calibration")
                SegmentedRow(
                    options = listOf("Auto", "NetworkStats", "Root"),
                    selected = settings.sourceMode
                ) {
                    onSettings(settings.copy(sourceMode = it))
                    onRefresh()
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    when {
                        snapshot.permissionGranted ->
                            "Usage access অনুমতি আছে — NetworkStats দিয়ে হিসাব আসছে (root লাগবে না)।"
                        else ->
                            "Usage access অনুমতি নেই — root থাকলে dumpsys দিয়ে, নইলে জমানো হিসাব দেখাবে।"
                    },
                    fontSize = 12.5.sp,
                    color = if (snapshot.permissionGranted)
                        MaterialTheme.colorScheme.onSurfaceVariant else warnColor()
                )
                if (!snapshot.permissionGranted) {
                    TextButton(onClick = {
                        try {
                            ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        } catch (e: Exception) { /* কিছু নয় */ }
                    }) { Text("Usage access অনুমতি দাও") }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Background update: প্রতি ৬ ঘণ্টায় নিজে update হয়",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRefresh) { Text("এখনই update") }
                }
            }
        }

        item { CalibrationCard(snapshot, onSnapshot, snackbar) }

        item {
            CardBox {
                SectionTitle("৪. Background ও refresh")
                Text(
                    "প্রতি ৬ ঘণ্টায় নিজে update হয়, মধ্যরাতের পর গতকাল finalize হয়। " +
                        "শেষ update: ${timeLabel(snapshot.summary.collectedAtMs)}",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onRefresh, modifier = Modifier.weight(1f)) {
                        Text("এখনই update করো")
                    }
                    OutlinedButton(onClick = onReconcile, modifier = Modifier.weight(1f)) {
                        Text("পুরো হিসাব যাচাই করো")
                    }
                }
            }
        }

        item {
            CardBox {
                SectionTitle("৬. Export / Import", "Uninstall-এর আগে export করে রাখো")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            thread {
                                val ledger = Store.currentLedger(ctx)
                                val f = Store.exportFile(
                                    ctx, "prime-data-days.csv", Export.toCsvDays(ledger)
                                )
                                Handler(Looper.getMainLooper()).post {
                                    ctx.startActivity(
                                        Intent.createChooser(
                                            Store.shareIntent(ctx, f, "text/csv"),
                                            "CSV share করো"
                                        )
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("দিনের CSV") }
                    OutlinedButton(
                        onClick = {
                            thread {
                                val ledger = Store.currentLedger(ctx)
                                val f = Store.exportFile(
                                    ctx, "prime-data-apps.csv", Export.toCsvApps(ledger)
                                )
                                Handler(Looper.getMainLooper()).post {
                                    ctx.startActivity(
                                        Intent.createChooser(
                                            Store.shareIntent(ctx, f, "text/csv"),
                                            "CSV share করো"
                                        )
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("App CSV") }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            thread {
                                val ledger = Store.currentLedger(ctx)
                                val f = Store.exportFile(
                                    ctx, "prime-data-backup.json",
                                    Export.toJson(
                                        snapshot.cfg, ledger,
                                        System.currentTimeMillis()
                                    )
                                )
                                Handler(Looper.getMainLooper()).post {
                                    ctx.startActivity(
                                        Intent.createChooser(
                                            Store.shareIntent(ctx, f, "application/json"),
                                            "JSON backup share করো"
                                        )
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("JSON backup") }
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(
                                arrayOf("application/json", "text/plain", "*/*")
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("JSON import") }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        thread {
                            val f = PdfExport.write(ctx, snapshot)
                            Handler(Looper.getMainLooper()).post {
                                ctx.startActivity(
                                    Intent.createChooser(
                                        Store.shareIntent(ctx, f, "application/pdf"),
                                        "PDF report share করো"
                                    )
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("PDF report") }
            }
        }

        item {
            CardBox {
                SectionTitle("৫. Widget")
                OutlinedButton(
                    onClick = { requestWidgetPin(ctx, snackbar, scope) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("হোম স্ক্রিনে widget যোগ করো") }
            }
        }

        item {
            CardBox {
                SectionTitle("৭. Privacy ও permission")
                Text(
                    "হিসাব ফোনেই থাকে, কোনো server নয়। Internet শুধু update check-এ (Prime Web, তারপর GitHub)। " +
                        "Ledger cloud backup-এ যায় না।",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Usage access: ${if (snapshot.permissionGranted) "আছে" else "নেই"} · " +
                        "Notification: ${if (settings.notifications) "চালু" else "বন্ধ"}",
                    fontSize = 12.5.sp
                )
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("আপডেট চেক করুন", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "বর্তমান v${Fmt.bn(Update.installedVersionName(ctx))} (${Fmt.bn(Update.installedVersionCode(ctx).toString())})" +
                                if (Update.lastCheckMs(ctx) > 0)
                                    " · শেষ check ${timeLabel(Update.lastCheckMs(ctx))}" else "",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(onClick = onCheckUpdate, enabled = !updateChecking) {
                        Text(if (updateChecking) "Check হচ্ছে…" else "Check")
                    }
                }
            }
        }

        item {
            CardBox {
                SectionTitle("৮. Reset (danger zone)")
                OutlinedButton(
                    onClick = { confirmReset = 1 },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Alert flag reset (alert আবার আসতে পারবে)") }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { confirmReset = 2 },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("বর্তমান pack reset (archive-এ যাবে)") }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { confirmReset = 3 },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("সব history মুছো") }
            }
        }

    }

    if (confirmReset != 0) {
        val (title, body) = when (confirmReset) {
            1 -> "Alert flag reset?" to "সব alert আবার নতুন করে আসতে পারবে। হিসাব মুছবে না।"
            2 -> "বর্তমান pack reset?" to
                "বর্তমান ledger archive-এ যাবে, নতুন হিসাব netstats থেকে আবার বানানো হবে। " +
                "আগে export করে রাখা ভালো।"
            3 -> "সব history মুছবে?" to
                "সব pack-এর ledger ও setting মুছে যাবে। এটা ফেরত আনা যাবে না।"
            else -> "নিশ্চিত তো?" to "সত্যিই সব history মুছে ফেলবে? Export করা না থাকলে হিসাব হারাবে।"
        }
        AlertDialog(
            onDismissRequest = { confirmReset = 0 },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(onClick = {
                    when (confirmReset) {
                        1 -> {
                            Store.resetAlerts(ctx)
                            scope.launch { snackbar.showSnackbar("Alert flag reset হয়েছে") }
                            confirmReset = 0
                        }
                        2 -> {
                            thread {
                                Store.resetCurrentPack(ctx)
                                Handler(Looper.getMainLooper()).post {
                                    scope.launch {
                                        snackbar.showSnackbar(
                                            "Pack reset হয়েছে — হিসাব আবার বানানো হচ্ছে"
                                        )
                                    }
                                    onRefresh()
                                }
                            }
                            confirmReset = 0
                        }
                        3 -> confirmReset = 4
                        else -> {
                            thread {
                                Store.resetAll(ctx)
                                val snap = Store.loadSnapshot(ctx)
                                Handler(Looper.getMainLooper()).post {
                                    onSnapshot(snap)
                                    onRefresh()
                                }
                            }
                            confirmReset = 0
                        }
                    }
                }) {
                    Text(
                        if (confirmReset == 3) "এগিয়ে যাও" else "হ্যাঁ, করো",
                        color = if (confirmReset >= 3)
                            MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = 0 }) { Text("বাতিল") }
            }
        )
    }

    importPreview?.let { data ->
        val totalBytes = data.ledger.days.values.sumOf { it.mobile } +
            data.ledger.adjustmentTotal
        AlertDialog(
            onDismissRequest = { importPreview = null },
            title = { Text("Import করবে?") },
            text = {
                Text(
                    "${data.cfg.packName} · ${Fmt.bn(data.ledger.days.size.toString())} দিনের হিসাব · " +
                        "মোট ${Fmt.bytes(totalBytes)}।\n" +
                        if (data.cfg.packId == snapshot.cfg.packId)
                            "বর্তমান pack-এর সঙ্গে merge হবে — হিসাব কমবে না, বড়টাই থাকবে।"
                        else
                            "এটা অন্য pack-এর হিসাব — archive হিসেবে রাখা হবে, বর্তমান pack বদলাবে না।"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    importPreview = null
                    thread {
                        // UUID মিললে merge; schema3 legacy mapping দিয়ে মিল খোঁজা;
                        // অন্য pack হলেও existing archive-এর সঙ্গে merge (overwrite নয়)
                        val mappedUuid = if (data.cfg.packUuid.isEmpty())
                            Store.uuidForLegacy(ctx, data.cfg.legacyPackId) else null
                        val targetId = when {
                            data.cfg.packId == snapshot.cfg.packId -> snapshot.cfg.packId
                            mappedUuid == snapshot.cfg.packId -> snapshot.cfg.packId
                            data.cfg.packUuid.isNotEmpty() -> data.cfg.packUuid
                            mappedUuid != null -> mappedUuid
                            else -> java.util.UUID.randomUUID().toString()
                        }
                        if (data.cfg.packUuid.isEmpty()) {
                            Store.rememberLegacyMapping(ctx, data.cfg.legacyPackId, targetId)
                        }
                        val imported = data.ledger.copy(packId = targetId)
                        val existing = LedgerFiles.load(ctx, targetId)
                        val mergedLedger = if (existing != null)
                            Export.mergeImport(existing, imported) else imported
                        LedgerFiles.save(ctx, mergedLedger)
                        Handler(Looper.getMainLooper()).post {
                            scope.launch { snackbar.showSnackbar("Import হয়ে গেছে") }
                            onReconcile()
                        }
                    }
                }) { Text("Merge করো") }
            },
            dismissButton = {
                TextButton(onClick = { importPreview = null }) { Text("বাতিল") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SegmentedRow(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, label ->
            SegmentedButton(
                selected = selected == i,
                onClick = { onSelect(i) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size)
            ) {
                Text(label, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CalibrationCard(
    snapshot: Snapshot,
    onSnapshot: (Snapshot) -> Unit,
    snackbar: SnackbarHostState
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var lostGb by remember { mutableStateOf("") }
    var manualTotalGb by remember { mutableStateOf("") }
    var confirmBig by remember { mutableStateOf<Long?>(null) }
    val s = snapshot.summary

    CardBox {
        SectionTitle(
            "হিসাব সংশোধন (calibration)",
            "হারানো দিনের হিসাব হাতে বসিয়ে মেলাও"
        )
        Text(
            "বর্তমান মোট খরচ: ${Fmt.bytes(s.totalMobile)}" +
                if (s.missingDays.isNotEmpty())
                    " · তথ্য নেই: ${s.missingDays.joinToString(", ") { dateLabel(it) }}"
                else "",
            fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "হারানো পরিমাণ যোগ করো — যেমন ২৬–২৭ Dec-এর হিসাব হারিয়ে থাকলে ওই সময়ের মোট " +
                "(৩.৭১ GB) এখানে বসাও। আগে উপরের মোট দেখে নিশ্চিত হও ওটা মোটে নেই, " +
                "নইলে দুইবার যোগ হবে।",
            fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = lostGb,
                onValueChange = { lostGb = it },
                label = { Text("হারানো খরচ (GB)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = {
                    val gb = lostGb.toDoubleOrNull()
                    if (gb == null || gb <= 0) {
                        scope.launch { snackbar.showSnackbar("ঠিক পরিমাণ দাও (GB)") }
                    } else if (gb * 1e9 > snapshot.cfg.limitBytesL * 2) {
                        confirmBig = (gb * 1e9).roundToLong()
                    } else {
                        thread {
                            val snap = Store.addAdjustment(
                                ctx, (gb * 1e9).roundToLong(), "MANUAL",
                                "হারানো হিসাব হাতে যোগ (${Fmt.num(gb)} GB)"
                            )
                            Handler(Looper.getMainLooper()).post {
                                onSnapshot(snap)
                                lostGb = ""
                                scope.launch {
                                    snackbar.showSnackbar("সংশোধন যোগ হয়েছে")
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) { Text("যোগ করো") }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "অথবা operator-এর দেখানো মোট খরচ বসাও (Robi app/USSD) — পার্থক্যটা সংশোধন হিসেবে যোগ হবে।",
            fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = manualTotalGb,
                onValueChange = { manualTotalGb = it },
                label = { Text("Operator-এর মোট খরচ (GB)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            OutlinedButton(
                onClick = {
                    val gb = manualTotalGb.toDoubleOrNull()
                    if (gb == null || gb < 0) {
                        scope.launch { snackbar.showSnackbar("ঠিক পরিমাণ দাও (GB)") }
                    } else if (gb * 1e9 > snapshot.cfg.limitBytesL * 2) {
                        confirmBig = -(gb * 1e9).roundToLong()
                    } else {
                        thread {
                            val snap = Store.setManualTotal(
                                ctx, (gb * 1e9).roundToLong()
                            )
                            Handler(Looper.getMainLooper()).post {
                                onSnapshot(snap)
                                manualTotalGb = ""
                                scope.launch {
                                    snackbar.showSnackbar("হিসাব মেলানো হয়েছে")
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) { Text("মেলাও") }
        }

        if (s.adjustments.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(10.dp))
            Text(
                "সংশোধনের তালিকা",
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
            s.adjustments.forEach { adj ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${if (adj.bytes >= 0) "+" else "−"}${Fmt.bytes(kotlin.math.abs(adj.bytes))} · ${adj.kind}",
                            style = tnum(13.0, FontWeight.SemiBold)
                        )
                        Text(
                            "${dateLabel(adj.date)} · ${adj.note}",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        thread {
                            val snap = Store.deleteAdjustment(ctx, adj.id)
                            Handler(Looper.getMainLooper()).post {
                                onSnapshot(snap)
                                scope.launch {
                                    snackbar.showSnackbar("সংশোধন মোছা হয়েছে")
                                }
                            }
                        }
                    }) {
                        Icon(
                            Icons.Filled.Delete, contentDescription = "সংশোধন মোছো",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }

    confirmBig?.let { bytes ->
        AlertDialog(
            onDismissRequest = { confirmBig = null },
            title = { Text("পরিমাণটা অনেক বড়") },
            text = {
                Text(
                    "এটা pack সীমার দ্বিগুণেরও বেশি। নিশ্চিত তো? ভুল হলে পরে তালিকা থেকে মুছতে পারবে।"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmBig = null
                    thread {
                        val snap = if (bytes >= 0) {
                            Store.addAdjustment(
                                ctx, bytes, "MANUAL", "হারানো হিসাব হাতে যোগ"
                            )
                        } else {
                            Store.setManualTotal(ctx, -bytes)
                        }
                        Handler(Looper.getMainLooper()).post {
                            onSnapshot(snap)
                            lostGb = ""; manualTotalGb = ""
                        }
                    }
                }) { Text("হ্যাঁ, নিশ্চিত") }
            },
            dismissButton = {
                TextButton(onClick = { confirmBig = null }) { Text("বাতিল") }
            }
        )
    }
}

@Composable
private fun ArchiveCard(
    snapshot: Snapshot,
    onSnapshot: (Snapshot) -> Unit,
    onRefresh: () -> Unit,
    snackbar: SnackbarHostState
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var archives by remember {
        mutableStateOf<List<Pair<java.io.File, Ledger>>>(emptyList())
    }
    var confirmDelete by remember { mutableStateOf<Ledger?>(null) }
    LaunchedEffect(snapshot.cfg.packId) {
        thread {
            val list = LedgerFiles.listAll(ctx)
                .filter { it.second.packId != snapshot.cfg.packId }
            Handler(Looper.getMainLooper()).post { archives = list }
        }
    }
    if (archives.isEmpty()) return
    CardBox {
        SectionTitle("Archive pack", "আগের pack-এর হিসাব")
        archives.forEach { (_, ledger) ->
            val cfg = ledger.cfgSnapshot
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        cfg?.packName ?: ledger.packId,
                        fontSize = 14.sp, fontWeight = FontWeight.Medium
                    )
                    Text(
                        (cfg?.let {
                            "${dateLabel(it.startMs)} – ${dateLabel(it.expiryMs)} · "
                        } ?: "") +
                            "খরচ ${Fmt.bytes(ledger.mobileSum + ledger.adjustmentTotal)} · " +
                            "${Fmt.bn(ledger.days.size.toString())} দিন",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (cfg != null) {
                    TextButton(onClick = {
                        scope.launch {
                            snackbar.showSnackbar("ওই pack-এ switch হয়েছে")
                        }
                        thread {
                            Store.saveConfig(ctx, cfg)
                            val snap = Store.loadSnapshot(ctx)
                            Handler(Looper.getMainLooper()).post {
                                onSnapshot(snap)
                                onRefresh()
                            }
                        }
                    }) { Text("Switch") }
                }
                IconButton(onClick = { confirmDelete = ledger }) {
                    Icon(
                        Icons.Filled.Delete, contentDescription = "Archive মোছো",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
    confirmDelete?.let { ledger ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Archive মুছবে?") },
            text = {
                Text(
                    "${ledger.cfgSnapshot?.packName ?: ledger.packId}-এর হিসাব চিরতরে মুছে যাবে।"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    thread {
                        LedgerFiles.deletePack(ctx, ledger.packId)
                        val list = LedgerFiles.listAll(ctx)
                            .filter { it.second.packId != snapshot.cfg.packId }
                        Handler(Looper.getMainLooper()).post { archives = list }
                    }
                }) {
                    Text("মুছো", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("বাতিল") }
            }
        )
    }
}
