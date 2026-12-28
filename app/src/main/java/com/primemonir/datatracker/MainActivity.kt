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
        primary = Color(0xFF5FC3A2), onPrimary = Color(0xFF06301F),
        primaryContainer = Color(0xFF14402F), onPrimaryContainer = Color(0xFFB9E8D4),
        secondary = Color(0xFF8FC7AE), tertiary = Color(0xFF9CC3E0),
        background = Color(0xFF0D1210), surface = Color(0xFF161D1A),
        surfaceVariant = Color(0xFF1C2521),
        surfaceContainerLow = Color(0xFF1C2521),
        surfaceContainerHigh = Color(0xFF27322D),
        surfaceContainer = Color(0xFF1C2521),
        onBackground = Color(0xFFE4EDE8), onSurface = Color(0xFFE4EDE8),
        onSurfaceVariant = Color(0xFF9DB0A6),
        outline = Color(0xFF3A4A42), outlineVariant = Color(0xFF26322C),
        error = Color(0xFFF08A80), errorContainer = Color(0xFF3D1A16),
        onErrorContainer = Color(0xFFF5C6C0)
    )
} else {
    lightColorScheme(
        primary = Color(0xFF0E6E55), onPrimary = Color.White,
        primaryContainer = Color(0xFFD9EFE5), onPrimaryContainer = Color(0xFF0A4A39),
        secondary = Color(0xFF3E7C66), tertiary = Color(0xFF7FA8C9),
        background = Color(0xFFF4F7F5), surface = Color.White,
        surfaceVariant = Color(0xFFEEF3F0),
        surfaceContainerLow = Color(0xFFEEF3F0),
        surfaceContainerHigh = Color(0xFFE2EAE5),
        surfaceContainer = Color(0xFFEEF3F0),
        onBackground = Color(0xFF122019), onSurface = Color(0xFF122019),
        onSurfaceVariant = Color(0xFF55665D),
        outline = Color(0xFFC4D2CA), outlineVariant = Color(0xFFDFE8E2),
        error = Color(0xFFC2261B), errorContainer = Color(0xFFFBE7E4),
        onErrorContainer = Color(0xFF7A130C)
    )
}

private val LocalDark = compositionLocalOf { false }

@Composable private fun warnColor(): Color =
    if (LocalDark.current) Color(0xFFF2B25C) else Color(0xFFB45309)

@Composable private fun warnContainer(): Color =
    if (LocalDark.current) Color(0xFF3A2A12) else Color(0xFFFDF0DC)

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

    LaunchedEffect(Unit) {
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
        }
        onDispose { (ctx as? MainActivity)?.resumeCallback = null }
    }
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    BackHandler(enabled = showSettings) { showSettings = false; navVisible = true }
    BackHandler(enabled = !showSettings && tab != 0) { tab = 0; navVisible = true }

    fun applySettings(s: AppSettings) {
        Store.saveSettings(ctx, s)
        snapshot = snapshot?.copy(settings = s)
    }

    // স্থির lambda — tab composable-গুলো skippable থাকবে
    val onMenu = remember<() -> Unit> { { scope.launch { drawerState.open() } } }
    val onBackSettings = remember<() -> Unit> {
        { showSettings = false; navVisible = true }
    }
    val onCloseDrawer = remember<() -> Unit> { { scope.launch { drawerState.close() } } }
    val onDrawerSettings = remember<() -> Unit> {
        { scope.launch { drawerState.close() }; showSettings = true }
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
                                        bottom = if (showSettings) 0.dp else 92.dp
                                    )
                                )
                            },
                            topBar = {
                                TopBar(
                                    snapshot = snapshot,
                                    loading = loading,
                                    showSettings = showSettings,
                                    resumeTick = resumeTick,
                                    onMenu = onMenu,
                                    onBack = onBackSettings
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
                                    showSettings -> SettingsScreen(
                                        snapshot = snap,
                                        onSettings = onSettingsChange,
                                        onRefresh = onRefreshForce,
                                        onSnapshot = onSnapshot,
                                        snackbar = snackbar,
                                        resumeTick = resumeTick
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
                                            1 -> DaysTab(snap, loading, onRefreshForce)
                                            2 -> AppsTab(snap, loading, onRefreshForce)
                                            else -> PackTab(
                                                snap, loading, onRefreshForce,
                                                onSave = onPackSave,
                                                onSnapshot = onPackSnapshot
                                            )
                                        }
                                    }
                                }
                                if (!showSettings && snap != null) {
                                    GlassBottomNav(
                                        tab = tab,
                                        visible = navVisible,
                                        onTab = onTabSelect,
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )
                                }
                            }
                        }
                    }
                }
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

/** Slim premium header — refresh button নেই (pull-to-refresh-ই পথ) */
@Composable
private fun TopBar(
    snapshot: Snapshot?,
    loading: Boolean,
    showSettings: Boolean,
    resumeTick: Int,
    onMenu: () -> Unit,
    onBack: () -> Unit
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
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = if (showSettings) onBack else onMenu,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    if (showSettings) Icons.Filled.ArrowBack else Icons.Filled.Menu,
                    contentDescription = if (showSettings) "ফিরে যাও" else "মেনু"
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (showSettings) "সেটিংস" else "Prime Data Tracker",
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
        }
        // Loading-এর পাতলা progress line — জায়গা সংরক্ষিত, layout নড়ে না
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            if (loading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.Transparent
                )
            }
        }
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
    onWidth: (Int) -> Unit
) {
    val ctx = LocalContext.current
    val cfg = snapshot.cfg
    val p = snapshot.plan
    ModalDrawerSheet(
        modifier = Modifier.width(300.dp).onSizeChanged { onWidth(it.width) },
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(ctx.packageName, "Prime Data Tracker", 44.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Prime Data Tracker", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "সংস্করণ ${Fmt.bn("3.1.0")}",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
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
                    "আজ ${Fmt.bytes(snapshot.summary.todayMobile)} · বাজেট ${Fmt.bytes(p.safePerDay)}/দিন",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(8.dp))
        NavigationDrawerItem(
            label = { Text("সেটিংস") },
            icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
            selected = false, onClick = onSettings,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        NavigationDrawerItem(
            label = { Text("হিসাব share করো") },
            icon = { Icon(Icons.Filled.Share, contentDescription = null) },
            selected = false, onClick = onShare,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        NavigationDrawerItem(
            label = { Text("হোম স্ক্রিনে widget") },
            icon = { Icon(Icons.Filled.Star, contentDescription = null) },
            selected = false, onClick = onWidget,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        NavigationDrawerItem(
            label = { Text("সতর্কতা notification") },
            icon = { Icon(Icons.Filled.Notifications, contentDescription = null) },
            badge = {
                Text(
                    if (snapshot.settings.notifications) "চালু" else "বন্ধ",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            selected = false, onClick = onNotifications,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "সব হিসাব ফোনেই থাকে, বাইরে যায় না।",
            fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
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

            // Hero card: বাকি GB ring + stat + আজকের বাজেট bar + pace
            item {
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UsageRing(cfg, s, p)
                        Spacer(Modifier.width(18.dp))
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StatCell("আজ খরচ (mobile)", Fmt.bytes(s.todayMobile))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            StatCell(
                                "নিরাপদ দৈনিক বাজেট",
                                Fmt.bytes(p.safePerDay) + "/দিন"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            StatCell(
                                "মেয়াদ বাকি",
                                if (p.notStarted) "শুরু হয়নি"
                                else "${Fmt.bn(p.daysLeftCal.toString())} দিন · ${dateLabel(cfg.expiryMs)}"
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(14.dp))
                    Row {
                        StatCell("মোট খরচ", Fmt.bytes(s.totalMobile), Modifier.weight(1f))
                        StatCell(
                            "দৈনিক গড় (পূর্ণ দিন)",
                            p.avgComplete?.let { Fmt.bytes(it) } ?: "—",
                            Modifier.weight(1f)
                        )
                        StatCell(
                            "অবস্থা",
                            Plan.statusLabel(p.status),
                            Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    BudgetBar(s, p)
                    Spacer(Modifier.height(14.dp))
                    PaceBar(p)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        projectionText(cfg, p),
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Mobile / WiFi / মোট
            item {
                CardBox {
                    SectionTitle("Mobile / WiFi হিসাব", "Pack থেকে শুধু mobile কাটে; WiFi তথ্যের জন্য")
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
                    SectionTitle("Smart insight")
                    Text(
                        insight,
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                            "সবচেয়ে বেশি খরচের app (mobile)",
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                        )
                        s.appsMobile.take(3).forEach { app ->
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
    val animated = animateFloatAsState(target, tween(700), label = "ring")
    val ringColor = when {
        s.totalMobile / 1e9 >= cfg.dangerGb -> MaterialTheme.colorScheme.error
        s.totalMobile / 1e9 >= cfg.warnGb -> warnColor()
        else -> MaterialTheme.colorScheme.primary
    }
    val track = MaterialTheme.colorScheme.surfaceContainerLow
    val warnTick = warnColor()
    val dangerTick = MaterialTheme.colorScheme.error
    Box(Modifier.size(156.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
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
            Text(Fmt.bytes(p.remaining), style = tnum(24.0, FontWeight.SemiBold))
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
private fun DaysTab(snapshot: Snapshot, loading: Boolean, onRefresh: () -> Unit) {
    val s = snapshot.summary
    val p = snapshot.plan
    val last14 = remember(s.perDay) { s.perDay.takeLast(14) }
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
                                referenceValue = p.avgComplete,
                                referenceLabel = p.avgComplete?.let {
                                    "গড় ${Fmt.bytes(it)}/দিন (dashed line)"
                                },
                                missing = chartMissing,
                                tooltipFor = { i, v ->
                                    val pt = last14[i]
                                    if (!pt.hasData) "${dateLabel(pt.date)} · তথ্য নেই"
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
                            "শেষ পূর্ণ ৭ দিন বনাম আগের পূর্ণ ৭ দিন (আজ বাদ)"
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
                    Text(
                        app.name, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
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
                        maxLines = 1, overflow = TextOverflow.Ellipsis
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
            Text(
                "VPN চললে অন্য app-এর খরচ এই app-এর নামে জমতে পারে।",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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

    val dirty = name != cfg.packName || limit != trimNumId(cfg.limitGb) ||
        price != trimNumId(cfg.price) || warn != trimNumId(cfg.warnGb) ||
        danger != trimNumId(cfg.dangerGb) || startMs != cfg.startMs ||
        expiryMs != cfg.expiryMs
    val packChanged = startMs != cfg.startMs ||
        (limit.toDoubleOrNull() ?: cfg.limitGb) != cfg.limitGb

    CardBox {
        SectionTitle("Pack setting", "সতর্কতার সীমা পার হলে notification আসবে")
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
                "শুরু/সীমা বদলালে নতুন pack হিসেবে হিসাব শুরু হবে, পুরনোটা archive-এ থাকবে।",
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
    resumeTick: Int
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
                SectionTitle("থিম")
                SegmentedRow(
                    options = listOf("System", "Light", "Dark"),
                    selected = settings.themeMode
                ) { onSettings(settings.copy(themeMode = it)) }
                Spacer(Modifier.height(16.dp))
                SectionTitle("সংখ্যার ভাষা")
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
                SectionTitle("সতর্কতা notification")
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
                SectionTitle("হিসাবের উৎস")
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
                SectionTitle("Export / Import", "Uninstall-এর আগে export করে রাখো")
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
            }
        }

        item {
            CardBox {
                SectionTitle("Widget")
                OutlinedButton(
                    onClick = { requestWidgetPin(ctx, snackbar, scope) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("হোম স্ক্রিনে widget যোগ করো") }
            }
        }

        item { ArchiveCard(snapshot, onSnapshot, onRefresh, snackbar) }

        item {
            CardBox {
                SectionTitle("Reset")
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

        item {
            CardBox {
                SectionTitle("সম্পর্কে")
                Text(
                    "Prime Data Tracker সংস্করণ ${Fmt.bn("3.1.0")}\n" +
                        "সব হিসাব ফোনেই থাকে, বাইরে যায় না। দিনের হিসাব নিজের ledger-এ জমে — " +
                        "Android history থেকে data সরলেও মোট কমে না।\n" +
                        "হিসাবের উৎস: NetworkStatsManager (usage access) অথবা root netstats dump।",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                        if (data.cfg.packId == snapshot.cfg.packId) {
                            val current = Store.currentLedger(ctx)
                            LedgerFiles.save(
                                ctx, Export.mergeImport(current, data.ledger)
                            )
                        } else {
                            LedgerFiles.save(ctx, data.ledger)
                        }
                        Handler(Looper.getMainLooper()).post {
                            scope.launch { snackbar.showSnackbar("Import হয়ে গেছে") }
                            onRefresh()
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
