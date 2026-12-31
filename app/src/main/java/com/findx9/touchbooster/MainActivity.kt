package com.findx9.touchbooster

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.findx9.touchbooster.ui.components.BackdropRenderNodes
import com.findx9.touchbooster.ui.components.GlobalTouchGlowState
import com.findx9.touchbooster.ui.components.LiquidGlassBackdrop
import com.findx9.touchbooster.ui.components.LiquidGlassCard
import com.findx9.touchbooster.ui.components.LiquidGlassFloatingTabBar
import com.findx9.touchbooster.ui.components.LiquidGlassPillButton
import com.findx9.touchbooster.ui.components.LiquidGlassSlider
import com.findx9.touchbooster.ui.components.LiquidGlassSlidingPill
import com.findx9.touchbooster.ui.components.LiquidGlassSwitch
import com.findx9.touchbooster.ui.components.LocalBackdropNodes
import com.findx9.touchbooster.ui.components.SwitchLensHostState
import com.findx9.touchbooster.ui.components.TouchGlowOverlay
import com.findx9.touchbooster.ui.components.recordIntoRenderNode
import com.findx9.touchbooster.ui.components.switchLensBackdropHost
import com.findx9.touchbooster.ui.motion.MagicMotion
import com.findx9.touchbooster.ui.motion.PredictiveBackGlassContainer
import com.findx9.touchbooster.ui.motion.RollingNumberText
import com.findx9.touchbooster.ui.motion.StaggeredSheetItem
import com.findx9.touchbooster.ui.motion.backgroundDepthLayer
import com.findx9.touchbooster.ui.motion.liquidGlassPress
import com.findx9.touchbooster.ui.motion.staggeredGlassEntrance
import com.findx9.touchbooster.ui.theme.LocalLiquidGlass
import com.findx9.touchbooster.ui.theme.TouchBoosterTheme
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private enum class GlassSheetType {
    DUMP_FEATURES,
    HBP_TUNING,
    BOOT_AUTOMATION
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appContext = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            RewardedAdManager.initializeAndPreload(appContext)
        }
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            SideEffect {
                if (uiState.isDarkGlass) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT
                        )
                    )
                }
            }

            CompositionLocalProvider(LocalAppStrings provides stringsFor(uiState.language)) {
                TouchBoosterTheme(darkTheme = uiState.isDarkGlass) {
                    TouchBoosterRootScreen(
                        uiState = uiState,
                        viewModel = viewModel
                    )
                }
            }
        }
        // เปิด clipChildren = false / clipToPadding = false ไล่ขึ้นไปทุก Parent ViewGroup เพื่อไม่ให้เลนส์ที่ขยายล้นโดนตัดขอบ
        window.decorView.post {
            fun disableClipping(vg: ViewGroup) {
                vg.clipChildren = false
                vg.clipToPadding = false
                for (i in 0 until vg.childCount) {
                    (vg.getChildAt(i) as? ViewGroup)?.let { disableClipping(it) }
                }
            }
            (window.decorView as? ViewGroup)?.let { disableClipping(it) }
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // ดักพิกัดนิ้วแบบ 1:1 สำหรับ Ambient Touch Glow & Specular Rim โดยไม่ consume event เด็ดขาด!
        GlobalTouchGlowState.onMotionEvent(ev)
        return super.dispatchTouchEvent(ev)
    }
}

@Composable
private fun TouchBoosterRootScreen(
    uiState: MainUiState,
    viewModel: MainViewModel
) {
    val glass = LocalLiquidGlass.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var lastSnackbarWasError by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeSheet by remember { mutableStateOf<GlassSheetType?>(null) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var pendingProAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(context)) {
            viewModel.setFloatingMonitorEnabled(true)
        }
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun copyToClipboard(label: String, content: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, content))
        viewModel.notifyMessage(strings.copiedToast)
    }

    fun launchRewardedAdForPro(onUnlockedAction: (() -> Unit)? = null) {
        if (!NetworkUtils.isOnline(context)) {
            Toast.makeText(context, strings.msgNeedInternetForAd, Toast.LENGTH_SHORT).show()
            viewModel.notifyMessage(strings.msgNeedInternetForAd, isError = true)
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            Toast.makeText(context, strings.msgAdNotReady, Toast.LENGTH_SHORT).show()
            RewardedAdManager.loadAd(context)
            return
        }
        if (!RewardedAdManager.hasLoadedAd()) {
            val adState = RewardedAdManager.state.value
            val toastText = if (adState.lastErrorCode != null || !adState.lastError.isNullOrBlank()) {
                RewardedAdManager.formatLoadFailureToast(adState.lastErrorCode, adState.lastError)
            } else {
                strings.msgAdNotReady
            }
            Toast.makeText(context, toastText, Toast.LENGTH_LONG).show()
            RewardedAdManager.loadAd(
                context = context,
                onFailed = { code, message ->
                    Toast.makeText(
                        context,
                        RewardedAdManager.formatLoadFailureToast(code, message),
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
            return
        }

        var earnedReward = false
        RewardedAdManager.showAd(
            activity = activity,
            onUserEarnedReward = {
                earnedReward = true
                viewModel.onProTweaksUnlocked24h()
                onUnlockedAction?.invoke()
            },
            onAdUnavailable = {
                val adState = RewardedAdManager.state.value
                val toastText = if (adState.lastErrorCode != null || !adState.lastError.isNullOrBlank()) {
                    RewardedAdManager.formatLoadFailureToast(adState.lastErrorCode, adState.lastError)
                } else {
                    strings.msgAdNotReady
                }
                Toast.makeText(context, toastText, Toast.LENGTH_LONG).show()
                RewardedAdManager.loadAd(context)
            },
            onAdFailedToShow = { err ->
                viewModel.notifyMessage(
                    String.format(Locale.US, strings.msgAdShowFailedFmt, err),
                    isError = true
                )
            },
            onAdDismissed = {
                if (!earnedReward) {
                    viewModel.notifyMessage(strings.msgProLockedWatchAd, isError = true)
                }
            }
        )
    }

    fun requireProUnlock(action: () -> Unit) {
        if (uiState.isProTweaksUnlocked()) {
            action()
        } else {
            pendingProAction = action
            showUnlockDialog = true
            if (NetworkUtils.isOnline(context) && !RewardedAdManager.hasLoadedAd() && !uiState.rewardedAdState.isLoading) {
                RewardedAdManager.loadAd(context)
            }
        }
    }

    // Preload RewardedAd ทันทีเมื่อเข้าหน้าหลัก / หลังผ่าน Root Gate และเมื่อเน็ตกลับมาออนไลน์ (เฉพาะเมื่อเปิดใช้โฆษณา)
    LaunchedEffect(uiState.rootStatus, uiState.isOnline) {
        if (RewardedAdManager.ADS_ENABLED && uiState.isOnline && !RewardedAdManager.hasLoadedAd() && !uiState.rewardedAdState.isLoading) {
            RewardedAdManager.loadAd(context)
        }
    }

    LaunchedEffect(selectedTab, uiState.proUnlockedUntilMs) {
        if (RewardedAdManager.ADS_ENABLED && selectedTab == 1) {
            val remaining = uiState.proUnlockedUntilMs - System.currentTimeMillis()
            if (remaining <= 0L) {
                selectedTab = 0
                viewModel.notifyMessage(strings.msgProLockedWatchAd, isError = true)
            } else {
                delay(remaining)
                if (selectedTab == 1 && !uiState.isProTweaksUnlocked()) {
                    selectedTab = 0
                    viewModel.notifyMessage(strings.msgProLockedWatchAd, isError = true)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { event ->
            lastSnackbarWasError = event.isError
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = event.text,
                duration = if (event.isError) SnackbarDuration.Long else SnackbarDuration.Short
            )
        }
    }

    val backdropNodes = remember { BackdropRenderNodes() }

    CompositionLocalProvider(LocalBackdropNodes provides backdropNodes) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Main Layer (Zoom-Out 0.94f + Static Deep Blur เมื่อเปิด Control Center Sheet)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .backgroundDepthLayer(isSheetOpen = activeSheet != null)
            ) {
                // บันทึกฉากจริงทั้งหมด (ขอบการ์ด + ชื่อฟีเจอร์ + คำอธิบาย + ไอคอน + กราฟ) ลง fullSceneNode (Acyclic 100% ไร้ Cycle crash!)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { clip = false }
                        .recordIntoRenderNode(backdropNodes.fullSceneNode)
                ) {
                    // บันทึกพื้นหลัง Geometric/Bokeh ลงใน envBackdropNode สำหรับ Card & Sliding Hz Pill
                    LiquidGlassBackdrop(
                        modifier = Modifier.recordIntoRenderNode(backdropNodes.envBackdropNode)
                    )

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = Color.Transparent,
                        snackbarHost = {
                            // ดันตำแหน่ง Toast/Snackbar ขึ้นเหนือแถบนำทางล่าง (~102dp + navigationBarsPadding) ไม่บังปุ่มและการ์ดล่างสุด
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .navigationBarsPadding()
                                    .padding(bottom = 102.dp)
                            ) { data ->
                                Snackbar(
                                    snackbarData = data,
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = if (lastSnackbarWasError) {
                                        glass.danger.copy(alpha = 0.94f)
                                    } else if (glass.isDark) {
                                        Color(0xEE182334)
                                    } else {
                                        Color(0xEE0F172A)
                                    },
                                    contentColor = Color.White
                                )
                            }
                        }
                    ) { _ ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                        ) {
                            LiquidGlassHeader(
                                language = uiState.language,
                                isDarkGlass = uiState.isDarkGlass,
                                onToggleLanguage = viewModel::toggleLanguage,
                                onToggleTheme = viewModel::toggleDarkGlassTheme
                            )

                            AnimatedContent(
                                targetState = selectedTab,
                                modifier = Modifier.weight(1f),
                                transitionSpec = {
                                    val dir = if (targetState > initialState) 1 else -1
                                    val enter = fadeIn(MagicMotion.liquidCardSpring()) +
                                        slideInHorizontally(MagicMotion.liquidCardSpring()) { w -> dir * w / 4 } +
                                        scaleIn(initialScale = 0.96f, animationSpec = MagicMotion.liquidCardSpring())
                                    val exit = fadeOut(MagicMotion.snappySpring()) +
                                        slideOutHorizontally(MagicMotion.liquidCardSpring()) { w -> -dir * w / 6 } +
                                        scaleOut(targetScale = 0.97f, animationSpec = MagicMotion.snappySpring())
                                    enter togetherWith exit
                                },
                                label = "tab_content_transition"
                            ) { tabIndex ->
                                if (tabIndex == 0) {
                                    CompactHomeDashboard(
                                        uiState = uiState,
                                        onRefreshEnv = { viewModel.checkEnvironment(showDeniedSnackbar = true) },
                                        onOpenDumpSheet = { activeSheet = GlassSheetType.DUMP_FEATURES },
                                        onOpenTuningSheet = { activeSheet = GlassSheetType.HBP_TUNING },
                                        onOpenBootSheet = { activeSheet = GlassSheetType.BOOT_AUTOMATION },
                                        onHzUpdated = viewModel::onTouchHzUpdated,
                                        onResetPeak = viewModel::resetTouchMeter,
                                        onToggleKeepAlive = { checked ->
                                            if (checked) requestNotificationPermissionIfNeeded()
                                            viewModel.setKeepAliveEnabled(checked)
                                        },
                                        onToggleOverlay = { checked ->
                                            if (checked) {
                                                requestNotificationPermissionIfNeeded()
                                                if (Settings.canDrawOverlays(context)) {
                                                    viewModel.setFloatingMonitorEnabled(true)
                                                } else {
                                                    viewModel.setFloatingMonitorEnabled(true)
                                                    val intent = Intent(
                                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                        Uri.parse("package:${context.packageName}")
                                                    )
                                                    overlayPermissionLauncher.launch(intent)
                                                }
                                            } else {
                                                viewModel.setFloatingMonitorEnabled(false)
                                            }
                                        },
                                        onToggleOverlayDrag = viewModel::setFloatingMonitorDragUnlocked,
                                        onSelectProfileIndex = { idx ->
                                            val cmd = uiState.commands.getOrNull(idx) ?: return@CompactHomeDashboard
                                            if (cmd.hzLabel != null && uiState.keepAliveEnabled) {
                                                requestNotificationPermissionIfNeeded()
                                            }
                                            viewModel.executeCommand(cmd)
                                        }
                                    )
                                } else {
                                    ProTweaksTab(
                                        uiState = uiState,
                                        onApplyAll = {
                                            requireProUnlock { viewModel.applyAllProTweaks() }
                                        },
                                        onRevertAll = viewModel::revertAllProTweaks,
                                        onApplySingle = { category ->
                                            requireProUnlock { viewModel.applySingleProTweak(category) }
                                        },
                                        onWatchAdToUnlock = {
                                            pendingProAction = null
                                            showUnlockDialog = true
                                            if (NetworkUtils.isOnline(context) && !RewardedAdManager.hasLoadedAd() && !uiState.rewardedAdState.isLoading) {
                                                RewardedAdManager.loadAd(context)
                                            }
                                        },
                                        onCopyLog = { title, text -> copyToClipboard(title, text) }
                                    )
                                }
                            }
                        }
                    }
                }

                // แถบนำทางด้านล่างลอยอยู่นอก fullSceneNode -> จับภาพฉากจริงข้างหลังเข้า AGSL GPU Lens โดยไร้ recursion!
                val isProUnlocked = uiState.isProTweaksUnlocked()
                val proTabBadge = when {
                    isProUnlocked -> null
                    uiState.isOnline -> strings.proTabBadgeLocked
                    else -> strings.proTabBadgeOffline
                }
                val proTabBadgeColor = when {
                    isProUnlocked -> null
                    uiState.isOnline -> glass.accentAmber
                    else -> glass.danger
                }
                LiquidGlassFloatingTabBar(
                    tabs = listOf(strings.tabTouchHz, strings.tabProTweaks),
                    selectedIndex = selectedTab,
                    onSelect = { index ->
                        if (index == 1 && !uiState.isProTweaksUnlocked()) {
                            requireProUnlock { selectedTab = 1 }
                        } else {
                            selectedTab = index
                        }
                    },
                    tabIcons = listOf(Icons.Rounded.Home, Icons.Rounded.Build),
                    tabBadges = listOf(null, proTabBadge),
                    tabBadgeColors = listOf(null, proTabBadgeColor),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                )
            }

            // Control Center Pull-down Sheets
            LiquidGlassSheetOverlay(
                activeSheet = activeSheet,
                uiState = uiState,
                onDismiss = { activeSheet = null },
                onRefreshEnv = { viewModel.checkEnvironment(showDeniedSnackbar = true) },
                onSmoothChange = viewModel::updateSmoothLevel,
                onSensitiveChange = viewModel::updateSensitiveLevel,
                onIntervalSelect = viewModel::updateKeepAliveIntervalSec,
                onResetRecommended = viewModel::resetRecommendedTuning,
                onBootHbpToggle = viewModel::setBootAutoStartEnabled,
                onBootProToggle = viewModel::setBootAutoStartProTweaks,
                onCopyDump = { copyToClipboard("HBP5 dump_features", uiState.featuresOutput) }
            )

            // Interactive Ambient Touch Glow Overlay (1:1 non-consuming touch aura + ripple + motion trail)
            TouchGlowOverlay(
                isDarkGlass = uiState.isDarkGlass,
                modifier = Modifier.fillMaxSize()
            )

            if (showUnlockDialog) {
                AlertDialog(
                    onDismissRequest = {
                        showUnlockDialog = false
                        pendingProAction = null
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = glass.accentAmber
                        )
                    },
                    title = {
                        Text(
                            text = strings.proUnlockDialogTitle,
                            color = glass.textPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    },
                    text = {
                        Text(
                            text = strings.proUnlockDialogMessage,
                            color = glass.textSecondary,
                            fontSize = 14.sp
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val action = pendingProAction
                                showUnlockDialog = false
                                pendingProAction = null
                                launchRewardedAdForPro(onUnlockedAction = action)
                            }
                        ) {
                            Text(
                                text = strings.proUnlockDialogConfirm,
                                color = glass.accentBlue,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                showUnlockDialog = false
                                pendingProAction = null
                            }
                        ) {
                            Text(
                                text = strings.proUnlockDialogCancel,
                                color = glass.textSecondary
                            )
                        }
                    },
                    containerColor = if (glass.isDark) Color(0xF5151E2E) else Color(0xF7FFFFFF),
                    shape = RoundedCornerShape(24.dp)
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassHeader(
    language: AppLanguage,
    isDarkGlass: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val glass = LocalLiquidGlass.current
    val strings = LocalAppStrings.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "FindX9Lab",
                    color = glass.textPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .wrapContentWidth()
                        .clip(CircleShape)
                        .background(glass.accentBlue.copy(alpha = 0.16f))
                        .border(1.dp, glass.accentBlue.copy(alpha = 0.45f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        color = glass.accentBlue,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Text(
                text = strings.subtitleHeader,
                color = glass.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LiquidGlassPillButton(
                text = if (language == AppLanguage.TH) "TH" else "EN",
                selected = false,
                onClick = onToggleLanguage,
                accentColor = glass.accentGreen
            )
            LiquidGlassPillButton(
                text = if (isDarkGlass) strings.lightGlass else strings.darkGlass,
                selected = false,
                onClick = onToggleTheme,
                accentColor = if (isDarkGlass) glass.accentAmber else glass.accentBlue
            )
        }
    }
}

/**
 * หน้าแรกแบบ Compact Bento Dashboard:
 * - การ์ด Keep-Alive และ Overlay แยกแถวชื่อกับสวิตช์ชัดเจน ไม่มีข้อความชนขอบซ้ายของสวิตช์และไม่ตกคำโดดเดี่ยว
 * - ใส่ bottom padding 120dp + navigationBarsPadding เพื่อเลื่อนการ์ดล่างสุดพ้นแถบนำทางสนิท
 */
@Composable
private fun CompactHomeDashboard(
    uiState: MainUiState,
    onRefreshEnv: () -> Unit,
    onOpenDumpSheet: () -> Unit,
    onOpenTuningSheet: () -> Unit,
    onOpenBootSheet: () -> Unit,
    onHzUpdated: (Double, Double) -> Unit,
    onResetPeak: () -> Unit,
    onToggleKeepAlive: (Boolean) -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onToggleOverlayDrag: (Boolean) -> Unit,
    onSelectProfileIndex: (Int) -> Unit
) {
    val glass = LocalLiquidGlass.current
    val strings = LocalAppStrings.current
    val runningIdx = uiState.commands.indexOfFirst { it.id == uiState.runningCommandId }.takeIf { it >= 0 }
    val pillLabels = remember(uiState.commands) {
        uiState.commands.map { cmd ->
            when {
                cmd.hzLabel != null -> cmd.hzLabel.replace(" ", "")
                cmd.isReset -> "Reset"
                else -> cmd.title.take(6)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. แถบสถานะกะทัดรัด
        CompactStatusStrip(
            rootStatus = uiState.rootStatus,
            hbpStatus = uiState.hbpStatus,
            keepAliveStatus = uiState.keepAliveStatus,
            isBusy = uiState.isBusy,
            onOpenDumpSheet = onOpenDumpSheet,
            onRefreshClick = onRefreshEnv,
            modifier = Modifier.staggeredGlassEntrance(index = 0)
        )

        // 2. แถบ Elastic Sliding Pill เลือก Hz (360Hz | 288Hz | 240Hz | Reset)
        Column(modifier = Modifier.staggeredGlassEntrance(index = 1)) {
            LiquidGlassSlidingPill(
                labels = pillLabels,
                selectedIndex = uiState.selectedPillIndex,
                runningIndex = runningIdx,
                enabled = !uiState.isBusy,
                onSelect = onSelectProfileIndex
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${strings.pillHintPrefix} • S:${uiState.tuning.smooth} • V:${uiState.tuning.sensitive}",
                    color = glass.textSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
                if (uiState.keepAliveStatus.isRunning && uiState.keepAliveStatus.activeLabel != null) {
                    Text(
                        text = "● ${uiState.keepAliveStatus.activeLabel}",
                        color = glass.accentGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // 3. แผ่นวัด Touch Sampling Rate กะทัดรัดพร้อม Rolling Number Counter
        CompactTouchMeterCard(
            isDarkGlass = uiState.isDarkGlass,
            liveHz = uiState.liveHz,
            peakHz = uiState.peakHz,
            resetSignal = uiState.touchResetSignal,
            onHzUpdated = onHzUpdated,
            onResetPeak = onResetPeak,
            modifier = Modifier.staggeredGlassEntrance(index = 2)
        )

        // 4. Bento Row 1: Keep-Alive & Overlay (การ์ดทั้งใบเป็น GPU Lens Host เพื่อให้หยดแก้วพองล้นและหักเหขอบการ์ด/ข้อความด้านล่างจริง!)
        val keepAliveLensHost = remember { SwitchLensHostState() }
        val overlayLensHost = remember { SwitchLensHostState() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { clip = false }
                .staggeredGlassEntrance(index = 3),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Tile 1: Keep-Alive
            LiquidGlassCard(
                modifier = Modifier
                    .weight(1f)
                    .switchLensBackdropHost(keepAliveLensHost),
                cornerRadius = 22.dp,
                accentBorderColor = if (uiState.keepAliveStatus.isRunning) glass.accentGreen else null
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { clip = false }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.keepAliveTitle,
                            color = glass.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (uiState.keepAliveStatus.isRunning) glass.accentGreen
                                    else glass.textSecondary.copy(alpha = 0.35f)
                                )
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // สวิตช์หยดแก้ว iOS Liquid Glass ขนาดใหญ่ 76dp x 40dp พองล้นขอบรางและหักเหขอบการ์ด/ข้อความด้านล่างจริง
                    LiquidGlassSwitch(
                        checked = uiState.keepAliveEnabled,
                        onCheckedChange = onToggleKeepAlive,
                        lensHostState = keepAliveLensHost
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val keepAliveDesc = if (uiState.keepAliveStatus.isRunning) {
                        String.format(Locale.US, strings.keepAliveActiveFmt, uiState.tuning.keepAliveIntervalSec)
                    } else {
                        String.format(Locale.US, strings.keepAliveIdleFmt, uiState.tuning.keepAliveIntervalSec)
                    }
                    Text(
                        text = keepAliveDesc,
                        color = if (uiState.keepAliveStatus.isRunning) glass.accentGreen else glass.textSecondary,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Tile 2: Overlay (Floating Monitor)
            LiquidGlassCard(
                modifier = Modifier
                    .weight(1f)
                    .switchLensBackdropHost(overlayLensHost),
                cornerRadius = 22.dp,
                accentBorderColor = if (uiState.overlayStatus.isRunning) glass.accentGreen else null
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { clip = false }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.overlayTitle,
                            color = glass.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (uiState.overlayStatus.isRunning) glass.accentBlue
                                    else glass.textSecondary.copy(alpha = 0.35f)
                                )
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { clip = false },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LiquidGlassSwitch(
                            checked = uiState.overlayStatus.isRunning,
                            onCheckedChange = onToggleOverlay,
                            activeColor = glass.accentBlue,
                            lensHostState = overlayLensHost
                        )
                        if (uiState.overlayStatus.isRunning) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (uiState.overlayStatus.isDragUnlocked) glass.accentAmber else glass.accentGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    if (uiState.overlayStatus.isRunning) {
                        LiquidGlassPillButton(
                            text = if (uiState.overlayStatus.isDragUnlocked) strings.btnLockPos else strings.btnMovePos,
                            selected = uiState.overlayStatus.isDragUnlocked,
                            onClick = { onToggleOverlayDrag(!uiState.overlayStatus.isDragUnlocked) },
                            accentColor = if (uiState.overlayStatus.isDragUnlocked) glass.accentGreen else glass.accentAmber,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = strings.overlayIdleDesc,
                            color = glass.textSecondary,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 5. Bento Row 2: HBP5 Tuning & Boot Start (เลื่อนพ้นแถบนำทางด้านล่างได้สนิท!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .staggeredGlassEntrance(index = 4),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidGlassCard(
                modifier = Modifier.weight(1f),
                cornerRadius = 22.dp,
                accentBorderColor = glass.accentBlue,
                onClick = onOpenTuningSheet
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = glass.accentBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.tuneHbpTitle,
                            color = glass.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "S:${uiState.tuning.smooth} • V:${uiState.tuning.sensitive} • ${uiState.tuning.keepAliveIntervalSec}${strings.secSuffix}",
                        color = glass.accentBlue,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = strings.tuneHbpTapHint,
                        color = glass.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            LiquidGlassCard(
                modifier = Modifier.weight(1f),
                cornerRadius = 22.dp,
                accentBorderColor = if (uiState.bootAutoStartEnabled || uiState.bootAutoStartProTweaks) {
                    glass.accentGreen
                } else null,
                onClick = onOpenBootSheet
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.bootStartTitle,
                            color = glass.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        val activeCount = (if (uiState.bootAutoStartEnabled) 1 else 0) +
                            (if (uiState.bootAutoStartProTweaks) 1 else 0)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (activeCount > 0) glass.accentGreen.copy(alpha = 0.2f)
                                    else glass.innerWellBg
                                )
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (activeCount > 0) "ON ($activeCount)" else "OFF",
                                color = if (activeCount > 0) glass.accentGreen else glass.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "HBP5: ${uiState.lastActiveProfileLabel ?: "-"} • Pro: ${uiState.appliedProTweakIds.size}/7",
                        color = glass.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = strings.bootStartTapHint,
                        color = glass.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactStatusStrip(
    rootStatus: RootStatus,
    hbpStatus: HbpStatus,
    keepAliveStatus: KeepAliveStatus,
    isBusy: Boolean,
    onOpenDumpSheet: () -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val strings = LocalAppStrings.current
    val rootColor = when (rootStatus) {
        RootStatus.GRANTED -> glass.accentGreen
        RootStatus.DENIED -> glass.danger
        RootStatus.CHECKING -> glass.accentAmber
    }
    val rootLabel = when (rootStatus) {
        RootStatus.GRANTED -> strings.rootGranted
        RootStatus.DENIED -> strings.rootDenied
        RootStatus.CHECKING -> strings.rootChecking
    }
    val hbpShort = when (hbpStatus) {
        HbpStatus.CHECKING -> strings.hbpChecking
        HbpStatus.SUPPORTED -> strings.hbpSupported
        HbpStatus.UNSUPPORTED -> strings.hbpUnsupported
        HbpStatus.NEEDS_ROOT -> strings.hbpNeedsRoot
    }

    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        accentBorderColor = if (rootStatus == RootStatus.GRANTED) glass.accentGreen else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (rootStatus) {
                RootStatus.CHECKING -> CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.2.dp,
                    color = rootColor
                )
                RootStatus.GRANTED -> Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = rootColor,
                    modifier = Modifier.size(20.dp)
                )
                RootStatus.DENIED -> Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = rootColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(9.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rootLabel,
                    color = rootColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (keepAliveStatus.isRunning) {
                        "$hbpShort • ${strings.lockedPrefix} ${keepAliveStatus.activeLabel}"
                    } else {
                        hbpShort
                    },
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            LiquidGlassPillButton(
                text = strings.btnHbpValues,
                selected = false,
                onClick = onOpenDumpSheet,
                accentColor = glass.accentBlue
            )

            Spacer(modifier = Modifier.width(6.dp))

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .liquidGlassPress(enabled = !isBusy, pressedScale = 0.88f, onClick = onRefreshClick)
                    .clip(CircleShape)
                    .background(glass.innerWellBg)
                    .border(1.dp, glass.glassBorderMid, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = glass.textSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactTouchMeterCard(
    isDarkGlass: Boolean,
    liveHz: Double,
    peakHz: Double,
    resetSignal: Int,
    onHzUpdated: (Double, Double) -> Unit,
    onResetPeak: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val strings = LocalAppStrings.current
    var handledResetSignal by remember { mutableIntStateOf(resetSignal) }
    val liveText = String.format(Locale.US, "%.1f Hz", liveHz)
    val peakText = String.format(Locale.US, "%.1f", peakHz)

    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = strings.touchSamplingRate,
                        color = glass.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    RollingNumberText(
                        text = liveText,
                        color = if (glass.isDark) glass.accentGreen else glass.accentBlue,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = strings.peakLabel,
                            color = glass.textSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            RollingNumberText(
                                text = peakText,
                                color = glass.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = " Hz", color = glass.textSecondary, fontSize = 11.sp)
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LiquidGlassPillButton(
                        text = strings.btnReset,
                        selected = false,
                        onClick = onResetPeak,
                        accentColor = glass.accentBlue
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            AndroidView(
                factory = { ctx ->
                    TouchTestView(ctx).apply {
                        setDarkTheme(isDarkGlass)
                        this.onHzUpdated = { current, peak -> onHzUpdated(current, peak) }
                    }
                },
                update = { view ->
                    view.setDarkTheme(isDarkGlass)
                    view.onHzUpdated = { current, peak -> onHzUpdated(current, peak) }
                    if (handledResetSignal != resetSignal) {
                        handledResetSignal = resetSignal
                        view.resetPeak()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, glass.glassBorderMid, RoundedCornerShape(16.dp))
            )
        }
    }
}

/**
 * แท็บ 2: Pro Tweaks (7 หมวด)
 * - ใส่ bottom padding 120dp + navigationBarsPadding ให้เลื่อนการ์ดสุดท้ายพ้นแถบนำทางได้สนิท
 * - หมวด 3 InputFlinger ใช้สีเขียว (accentGreen) สำหรับค่าเป้าหมาย (0 / 1 / false) แทนสีชมพู
 */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun formatUnlockRemaining(remainingMs: Long): String {
    val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
}

@Composable
private fun ProTweaksTab(
    uiState: MainUiState,
    onApplyAll: () -> Unit,
    onRevertAll: () -> Unit,
    onApplySingle: (ProTweakCategory) -> Unit,
    onWatchAdToUnlock: () -> Unit,
    onCopyLog: (String, String) -> Unit
) {
    val glass = LocalLiquidGlass.current
    val strings = LocalAppStrings.current
    val isApplyingAll = uiState.runningProTaskId == MainViewModel.TASK_APPLY_ALL_PRO
    val isRevertingAll = uiState.runningProTaskId == MainViewModel.TASK_REVERT_ALL_PRO
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(uiState.proUnlockedUntilMs) {
        nowMs = System.currentTimeMillis()
        while (uiState.proUnlockedUntilMs > System.currentTimeMillis()) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val remainingMs = (uiState.proUnlockedUntilMs - nowMs).coerceAtLeast(0L)
    val isUnlocked = !RewardedAdManager.ADS_ENABLED || remainingMs > 0L
    val adState = uiState.rewardedAdState

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "pro_hero") {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredGlassEntrance(index = 0),
                accentBorderColor = if (isUnlocked) glass.accentGreen else glass.accentAmber
            ) {
                Column(modifier = Modifier.padding(15.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.proHeroTitle,
                                color = glass.textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = strings.proHeroSubtitle,
                                color = glass.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        val badgeColor = if (isUnlocked) glass.accentGreen else glass.accentAmber
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(badgeColor.copy(alpha = 0.16f))
                                .border(1.dp, badgeColor.copy(alpha = 0.5f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = when {
                                    !RewardedAdManager.ADS_ENABLED -> "${uiState.appliedProTweakIds.size}/7"
                                    isUnlocked -> String.format(Locale.US, strings.proUnlockedBadgeFmt, formatUnlockRemaining(remainingMs))
                                    else -> strings.proLockedBadge
                                },
                                color = badgeColor,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (!isUnlocked) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(glass.accentAmber.copy(alpha = 0.12f))
                                .border(1.dp, glass.accentAmber.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = glass.accentAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = strings.proUnlockTitle,
                                    color = glass.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.proUnlockSubtitle,
                                color = glass.textSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .liquidGlassPress(
                                        enabled = !adState.isShowing,
                                        pressedScale = 0.95f,
                                        glowColor = Color.White,
                                        onClick = onWatchAdToUnlock
                                    )
                                    .shadow(8.dp, RoundedCornerShape(15.dp), ambientColor = glass.accentAmber.copy(alpha = 0.35f))
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(glass.accentAmber, glass.accentBlue)
                                        )
                                    )
                                    .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(15.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (adState.isLoading) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.2.dp,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = strings.proUnlockBtnLoading,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (adState.isReady) Icons.Rounded.PlayArrow else Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (adState.isReady) strings.proUnlockBtnWatchAd else strings.proUnlockBtnRetry,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .liquidGlassPress(
                                enabled = !uiState.isBusy,
                                pressedScale = 0.95f,
                                glowColor = if (isUnlocked) Color.White else glass.accentAmber,
                                onClick = onApplyAll
                            )
                            .shadow(10.dp, RoundedCornerShape(18.dp), ambientColor = glass.accentBlue.copy(alpha = 0.4f))
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (isUnlocked) {
                                    Brush.horizontalGradient(
                                        colors = listOf(glass.accentBlue, glass.accentCyan, glass.accentGreen)
                                    )
                                } else {
                                    Brush.horizontalGradient(
                                        colors = listOf(glass.innerWellBg, glass.innerWellBg)
                                    )
                                }
                            )
                            .border(
                                1.2.dp,
                                if (isUnlocked) Color.White.copy(alpha = 0.68f) else glass.glassBorderMid,
                                RoundedCornerShape(18.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isApplyingAll) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.6.dp,
                                color = Color.White
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isUnlocked) Icons.Rounded.PlayArrow else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (isUnlocked) Color.White else glass.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${strings.proRunAllBtn} (${uiState.appliedProTweakIds.size}/7)",
                                    color = if (isUnlocked) Color.White else glass.textSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(9.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .liquidGlassPress(
                                enabled = !uiState.isBusy,
                                pressedScale = 0.95f,
                                glowColor = glass.danger,
                                onClick = onRevertAll
                            )
                            .clip(RoundedCornerShape(15.dp))
                            .background(glass.danger.copy(alpha = 0.12f))
                            .border(1.dp, glass.danger.copy(alpha = 0.45f), RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isRevertingAll) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(19.dp),
                                strokeWidth = 2.4.dp,
                                color = glass.danger
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = glass.danger,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.proRevertAllBtn,
                                    color = glass.danger,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = uiState.proMasterLog != null,
                        enter = fadeIn(MagicMotion.liquidCardSpring()) + expandVertically(MagicMotion.liquidCardSpring()),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        uiState.proMasterLog?.let { logResult ->
                            Column {
                                Spacer(modifier = Modifier.height(10.dp))
                                ExecutionLogBox(
                                    result = logResult,
                                    onCopy = {
                                        onCopyLog("Pro Tweaks Master Log", logResult.logs.joinToString("\n"))
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        itemsIndexed(items = uiState.proCategories, key = { _, cat -> cat.id }) { idx, category ->
            val isRunning = uiState.runningProTaskId == category.id || isApplyingAll
            val isApplied = category.id in uiState.appliedProTweakIds
            val runLog = uiState.proLogsByCategory[category.id]
            ProTweakCategoryGlassCard(
                category = category,
                language = uiState.language,
                isApplied = isApplied,
                isRunning = isRunning,
                isUnlocked = isUnlocked,
                runLog = runLog,
                enabled = !uiState.isBusy,
                onApplyClick = { onApplySingle(category) },
                onCopyLog = {
                    val text = runLog?.logs?.joinToString("\n").orEmpty()
                    onCopyLog("Pro Tweak #${category.number} Log", text)
                },
                modifier = Modifier.staggeredGlassEntrance(index = (idx + 1).coerceAtMost(6))
            )
        }
    }
}

@Composable
private fun ProTweakCategoryGlassCard(
    category: ProTweakCategory,
    language: AppLanguage,
    isApplied: Boolean,
    isRunning: Boolean,
    isUnlocked: Boolean,
    runLog: ProTweakRunResult?,
    enabled: Boolean,
    onApplyClick: () -> Unit,
    onCopyLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val strings = LocalAppStrings.current
    var showParams by remember { mutableStateOf(false) }
    var showLog by remember { mutableStateOf(false) }

    LaunchedEffect(runLog) {
        if (runLog != null) showLog = true
    }

    // หมวด 3 (InputFlinger): ใช้สีเขียว accentGreen แทนสีชมพูเพื่อสื่อความหมายว่าค่าเป้าหมาย (0 / 1 / false) ถูกต้องชัดเจน
    val badgeAccent = when (category.number) {
        1 -> glass.accentBlue
        2 -> glass.accentCyan
        3 -> glass.accentGreen
        4 -> glass.accentAmber
        5 -> glass.accentGreen
        6 -> glass.accentBlue
        else -> glass.accentCyan
    }

    val hasFailedRun = runLog != null && !runLog.isSuccess

    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        fillColor = when {
            hasFailedRun -> glass.glassFillDanger
            isApplied -> glass.glassFillActive
            else -> glass.glassFill
        },
        accentBorderColor = when {
            hasFailedRun -> glass.danger
            isApplied -> glass.accentGreen
            else -> null
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(badgeAccent.copy(alpha = 0.18f))
                        .border(1.2.dp, badgeAccent.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${category.number}",
                        color = badgeAccent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Spacer(modifier = Modifier.width(11.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = category.title(language),
                            color = glass.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (hasFailedRun) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(glass.danger.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "FAIL",
                                    color = glass.danger,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        } else if (isApplied) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(glass.accentGreen.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "ON",
                                    color = glass.accentGreen,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = category.subtitle(language),
                        color = glass.textSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.liquidGlassPress(
                                pressedScale = 0.94f,
                                glowColor = badgeAccent,
                                onClick = { showParams = !showParams }
                            )
                        ) {
                            Text(
                                text = if (showParams) strings.hideParams else String.format(Locale.US, strings.showParamsFmt, category.params.size),
                                color = badgeAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = if (showParams) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = badgeAccent,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        if (runLog != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.liquidGlassPress(
                                    pressedScale = 0.94f,
                                    glowColor = if (runLog.isSuccess) glass.accentGreen else glass.danger,
                                    onClick = { showLog = !showLog }
                                )
                            ) {
                                Text(
                                    text = if (showLog) strings.hideLog else String.format(Locale.US, strings.viewLogFmt, runLog.exitCode),
                                    color = if (runLog.isSuccess) glass.accentGreen else glass.danger,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 2.8.dp,
                        color = badgeAccent
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .liquidGlassPress(
                                enabled = enabled,
                                pressedScale = 0.88f,
                                glowColor = if (isUnlocked) badgeAccent else glass.accentAmber,
                                onClick = onApplyClick
                            )
                            .clip(CircleShape)
                            .background((if (isUnlocked) badgeAccent else glass.accentAmber).copy(alpha = 0.16f))
                            .border(1.2.dp, (if (isUnlocked) badgeAccent else glass.accentAmber).copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isUnlocked) Icons.Rounded.PlayArrow else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (isUnlocked) badgeAccent else glass.accentAmber,
                            modifier = Modifier.size(if (isUnlocked) 21.dp else 18.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showLog && runLog != null,
                enter = fadeIn(MagicMotion.liquidCardSpring()) + expandVertically(MagicMotion.liquidCardSpring()),
                exit = fadeOut() + shrinkVertically()
            ) {
                runLog?.let { logResult ->
                    Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
                        ExecutionLogBox(result = logResult, onCopy = onCopyLog)
                    }
                }
            }

            AnimatedVisibility(
                visible = showParams,
                enter = fadeIn(MagicMotion.liquidCardSpring()) + expandVertically(MagicMotion.liquidCardSpring()),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 13.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    HorizontalDivider(color = glass.divider)
                    Spacer(modifier = Modifier.height(3.dp))
                    category.params.forEach { param ->
                        val paramValueColor = if (category.number == 3) glass.accentGreen else badgeAccent
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(glass.innerWellBg)
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = param.key,
                                        color = glass.textPrimary,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = param.value,
                                        color = paramValueColor,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Text(
                                    text = param.detail(language),
                                    color = glass.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExecutionLogBox(
    result: ProTweakRunResult,
    onCopy: () -> Unit
) {
    val glass = LocalLiquidGlass.current
    val strings = LocalAppStrings.current
    val statusColor = if (result.isSuccess) glass.accentGreen else glass.danger

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(glass.innerWellBg)
            .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "exit=${result.exitCode} • ${result.message}",
                    color = statusColor,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            LiquidGlassPillButton(
                text = strings.btnCopy,
                selected = false,
                onClick = onCopy,
                accentColor = glass.accentBlue
            )
        }

        if (result.logs.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                result.logs.forEach { line ->
                    val lineColor = when {
                        line.startsWith("✓") -> glass.accentGreen
                        line.startsWith("✗") -> glass.danger
                        line.startsWith("-") -> glass.accentAmber
                        else -> glass.textSecondary
                    }
                    Text(
                        text = line,
                        color = lineColor,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassSheetOverlay(
    activeSheet: GlassSheetType?,
    uiState: MainUiState,
    onDismiss: () -> Unit,
    onRefreshEnv: () -> Unit,
    onSmoothChange: (Int) -> Unit,
    onSensitiveChange: (Int) -> Unit,
    onIntervalSelect: (Int) -> Unit,
    onResetRecommended: () -> Unit,
    onBootHbpToggle: (Boolean) -> Unit,
    onBootProToggle: (Boolean) -> Unit,
    onCopyDump: () -> Unit
) {
    val glass = LocalLiquidGlass.current
    var dragOffsetY by remember(activeSheet) { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = MagicMotion.snappySpring(),
        label = "cc_sheet_drag_y"
    )

    // Pull-down Control Center Transition: พื้นหลังเบลอคงที่ + หรี่ลง (dim) พร้อมแผงแก้วโค้งมนขอบแสงคมขยายลงมาจากด้านบนอย่างนุ่มนวล
    AnimatedVisibility(
        visible = activeSheet != null,
        enter = fadeIn(MagicMotion.controlCenterSpring()),
        exit = fadeOut(MagicMotion.snappySpring())
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (glass.isDark) 0.54f else 0.32f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedVisibility(
                visible = activeSheet != null,
                enter = slideInVertically(MagicMotion.controlCenterSpring()) { -it / 2 } +
                    scaleIn(initialScale = 0.88f, animationSpec = MagicMotion.controlCenterSpring()),
                exit = slideOutVertically(MagicMotion.snappySpring()) { -it / 2 } +
                    scaleOut(targetScale = 0.90f, animationSpec = MagicMotion.snappySpring())
            ) {
                PredictiveBackGlassContainer(
                    enabled = activeSheet != null,
                    onDismiss = onDismiss
                ) { backProgress ->
                    val dynamicCorner = (30f + backProgress * 12f).dp
                    LiquidGlassCard(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationY = animatedDragY
                                val stretch = 1f + (animatedDragY.coerceAtLeast(0f) / 1600f).coerceAtMost(0.04f)
                                scaleY = stretch
                            }
                            .pointerInput(activeSheet) {
                                detectVerticalDragGestures(
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetY = (dragOffsetY + dragAmount * 0.65f).coerceIn(-220f, 140f)
                                    },
                                    onDragEnd = {
                                        if (dragOffsetY < -75f || dragOffsetY > 115f) {
                                            dragOffsetY = 0f
                                            onDismiss()
                                        } else {
                                            dragOffsetY = 0f
                                        }
                                    },
                                    onDragCancel = { dragOffsetY = 0f }
                                )
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            ),
                        cornerRadius = dynamicCorner,
                        fillColor = glass.glassFillElevated,
                        accentBorderColor = glass.accentBlue
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Control Center Grabber Capsule
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(40.dp)
                                        .height(4.5.dp)
                                        .clip(CircleShape)
                                        .background(glass.textSecondary.copy(alpha = 0.36f))
                                )
                            }

                            when (activeSheet) {
                                GlassSheetType.DUMP_FEATURES -> DumpFeaturesSheetContent(
                                    featuresOutput = uiState.featuresOutput,
                                    onRefresh = onRefreshEnv,
                                    onCopy = onCopyDump,
                                    onClose = onDismiss
                                )
                                GlassSheetType.HBP_TUNING -> HbpTuningSheetContent(
                                    tuning = uiState.tuning,
                                    onSmoothChange = onSmoothChange,
                                    onSensitiveChange = onSensitiveChange,
                                    onIntervalSelect = onIntervalSelect,
                                    onResetRecommended = onResetRecommended,
                                    onClose = onDismiss
                                )
                                GlassSheetType.BOOT_AUTOMATION -> BootAutomationSheetContent(
                                    bootHbpEnabled = uiState.bootAutoStartEnabled,
                                    bootProEnabled = uiState.bootAutoStartProTweaks,
                                    lastProfileLabel = uiState.lastActiveProfileLabel,
                                    enabledProCount = uiState.appliedProTweakIds.size,
                                    onBootHbpToggle = onBootHbpToggle,
                                    onBootProToggle = onBootProToggle,
                                    onClose = onDismiss
                                )
                                null -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetHeaderRow(title: String, subtitle: String, onClose: () -> Unit) {
    val glass = LocalLiquidGlass.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = glass.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(text = subtitle, color = glass.textSecondary, fontSize = 12.sp)
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .liquidGlassPress(pressedScale = 0.88f, onClick = onClose)
                .clip(CircleShape)
                .background(glass.innerWellBg)
                .border(1.dp, glass.glassBorderMid, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                tint = glass.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DumpFeaturesSheetContent(
    featuresOutput: String,
    onRefresh: () -> Unit,
    onCopy: () -> Unit,
    onClose: () -> Unit
) {
    val glass = LocalLiquidGlass.current
    val strings = LocalAppStrings.current
    val parsed = remember(featuresOutput) { HbpFeaturesParser.parse(featuresOutput) }

    Column(modifier = Modifier.padding(18.dp)) {
        StaggeredSheetItem(order = 0) {
            SheetHeaderRow(title = strings.dumpSheetTitle, subtitle = HbpConstants.BIN, onClose = onClose)
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (parsed != null) {
            StaggeredSheetItem(order = 1) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(glass.accentGreen.copy(alpha = 0.14f))
                        .border(1.dp, glass.accentGreen.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "${strings.dumpParsedPrefix} ${parsed.toPillText()}",
                        color = glass.accentGreen,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
        StaggeredSheetItem(order = 2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 90.dp, max = 220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.innerWellBg)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = featuresOutput,
                    color = if (glass.isDark) glass.accentGreen else glass.accentBlue,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        StaggeredSheetItem(order = 3) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                LiquidGlassPillButton(text = strings.btnCopy, selected = false, onClick = onCopy, accentColor = glass.accentBlue)
                LiquidGlassPillButton(text = strings.btnRefreshRead, selected = true, onClick = onRefresh, accentColor = glass.accentGreen)
            }
        }
    }
}

@Composable
private fun HbpTuningSheetContent(
    tuning: HbpTuningConfig,
    onSmoothChange: (Int) -> Unit,
    onSensitiveChange: (Int) -> Unit,
    onIntervalSelect: (Int) -> Unit,
    onResetRecommended: () -> Unit,
    onClose: () -> Unit
) {
    val glass = LocalLiquidGlass.current
    val strings = LocalAppStrings.current

    Column(modifier = Modifier.padding(18.dp)) {
        StaggeredSheetItem(order = 0) {
            SheetHeaderRow(title = strings.tuneSheetTitle, subtitle = strings.tuneSheetSubtitle, onClose = onClose)
        }
        Spacer(modifier = Modifier.height(14.dp))
        StaggeredSheetItem(order = 1) {
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.smoothLabel, color = glass.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    RollingNumberText("${tuning.smooth}", glass.accentBlue, 14.sp, FontWeight.ExtraBold, FontFamily.Monospace)
                }
                LiquidGlassSlider(
                    value = tuning.smooth,
                    valueRange = HbpTuningConfig.MIN_SMOOTH..HbpTuningConfig.MAX_SMOOTH,
                    onValueChange = onSmoothChange,
                    gradientColors = listOf(glass.accentBlue, glass.accentCyan)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        StaggeredSheetItem(order = 2) {
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.sensitiveLabel, color = glass.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    RollingNumberText("${tuning.sensitive}", glass.accentGreen, 14.sp, FontWeight.ExtraBold, FontFamily.Monospace)
                }
                LiquidGlassSlider(
                    value = tuning.sensitive,
                    valueRange = HbpTuningConfig.MIN_SENSITIVE..HbpTuningConfig.MAX_SENSITIVE,
                    onValueChange = onSensitiveChange,
                    gradientColors = listOf(glass.accentBlue, glass.accentCyan, glass.accentGreen)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        StaggeredSheetItem(order = 3) {
            Column {
                Text(strings.intervalLabel, color = glass.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HbpTuningConfig.ALLOWED_INTERVALS_SEC.forEach { sec ->
                        LiquidGlassPillButton(
                            text = "$sec ${strings.secSuffix}",
                            selected = tuning.keepAliveIntervalSec == sec,
                            onClick = { onIntervalSelect(sec) },
                            modifier = Modifier.weight(1f),
                            accentColor = glass.accentBlue
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        StaggeredSheetItem(order = 4) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                LiquidGlassPillButton(
                    text = strings.btnResetRecommended,
                    selected = false,
                    onClick = onResetRecommended,
                    accentColor = glass.accentGreen
                )
            }
        }
    }
}

@Composable
private fun BootAutomationSheetContent(
    bootHbpEnabled: Boolean,
    bootProEnabled: Boolean,
    lastProfileLabel: String?,
    enabledProCount: Int,
    onBootHbpToggle: (Boolean) -> Unit,
    onBootProToggle: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val glass = LocalLiquidGlass.current
    val strings = LocalAppStrings.current

    Column(modifier = Modifier.padding(18.dp)) {
        StaggeredSheetItem(order = 0) {
            SheetHeaderRow(title = strings.bootSheetTitle, subtitle = strings.bootSheetSubtitle, onClose = onClose)
        }
        Spacer(modifier = Modifier.height(14.dp))
        StaggeredSheetItem(order = 1) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.bootHbpLabel, color = glass.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (lastProfileLabel != null) {
                            String.format(Locale.US, strings.bootHbpSavedFmt, lastProfileLabel)
                        } else strings.bootHbpNone,
                        color = glass.textSecondary,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                LiquidGlassSwitch(checked = bootHbpEnabled, onCheckedChange = onBootHbpToggle, activeColor = glass.accentBlue)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = glass.divider)
        Spacer(modifier = Modifier.height(12.dp))
        StaggeredSheetItem(order = 2) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.bootProLabel, color = glass.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (enabledProCount > 0) {
                            String.format(Locale.US, strings.bootProCountFmt, enabledProCount)
                        } else strings.bootProNone,
                        color = glass.textSecondary,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                LiquidGlassSwitch(checked = bootProEnabled, onCheckedChange = onBootProToggle, activeColor = glass.accentGreen)
            }
        }
    }
}
