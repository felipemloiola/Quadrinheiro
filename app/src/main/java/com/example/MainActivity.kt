package com.example

import com.example.ui.components.dismissFocusOnBackgroundTap

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.Icons.Outlined
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.util.lerp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.Coil
import com.example.data.MultiApiSearchEngine
import com.example.model.AuthActions
import com.example.model.AuthUiState
import com.example.model.ComicEntry
import com.example.model.ReadingStatus
import androidx.compose.animation.core.Animatable
import com.example.ui.components.AdaptiveSidebarDrawer
import com.example.ui.components.BookCover
import com.example.ui.components.CatalogSheetModal
import com.example.ui.components.ComicInfoSynopsisSheetModal
import com.example.ui.components.LiquidGlassBackdropScope
import com.example.ui.components.LocalLiquidGlassBackdrop
import com.example.ui.components.LocalLiquidGlassBackdropLayer
import com.example.ui.components.LocalLiquidGlassBackdropOrigin
import com.example.ui.components.LocalLiquidGlassScrollState
import com.example.ui.components.LucideIcons
import com.example.ui.components.ManualEntrySheetModal
import com.example.ui.components.SculpturalWaveBackdrop
import com.example.ui.components.adaptiveGlassHighlight
import com.example.ui.components.appleGlassColorControls
import com.example.ui.components.drawOpticalGlassMeniscus
import com.example.ui.components.inputWellSurface
import com.example.ui.components.interactiveGlassBottomBarSurface
import com.example.ui.components.liquidGlass
import com.example.ui.components.liquidGlassNavSurface
import com.example.ui.components.realLiquidGlassBackdrop
import com.example.ui.components.rememberDampedDragAnimation
import com.example.ui.components.rememberInteractiveHighlight
import com.example.ui.components.tintedLiquidBlueButton
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.WelcomeIntroScreen
import com.example.ui.screens.DiaryChronologicalTab
import com.example.ui.screens.HomeReadingNowTab
import com.example.ui.screens.ReadingStatisticsScreen
import com.example.ui.screens.SearchMultiApiTab
import com.example.ui.screens.SettingsTabScreen
import com.example.ui.screens.ShelfLibraryTab
import com.example.ui.screens.TopFloatingToolbar
import com.example.ui.theme.LocalAppleMaterials
import com.example.ui.theme.LocalIOS27Theme
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.QuadrinheiroTheme
import com.example.ui.theme.SpaceGroteskTabularFamily
import com.example.viewmodel.QuadrinheiroViewModel
import com.kyant.shapes.Capsule
import com.kyant.shapes.ContinuousCapsule
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.catalog.components.LiquidButton
import com.kyant.backdrop.catalog.components.LiquidBottomTabs
import com.kyant.backdrop.catalog.components.LiquidBottomTab
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.lerp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.example.ui.components.rememberCurrentBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.Velocity
import com.example.widget.QuadrinheiroWidgetIntents
import com.example.widget.QuadrinheiroWidgetsSync
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private var pendingWidgetIntentState by mutableStateOf<Pair<String, String?>?>(null)
    private var renderSession = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if(com.example.data.CloudCacheRecovery.needsReview(this)) {
            enableEdgeToEdge()
            setContent { QuadrinheiroTheme(settings=com.example.model.AppSettings()) {
                com.example.updates.AppUpdatePrompt()
                com.example.ui.screens.CloudCacheRecoveryScreen { recreate() }
            } }
            return
        }
        extractWidgetIntent(intent)

        // Pre-compile AGSL Liquid Glass shaders on an asynchronous background thread
        // as soon as the app starts, avoiding shader compilation on the first UI frame (Choreographer).
        com.kyant.backdrop.LiquidGlassShaderPrewarmer.prewarmAsync()

        // COOL_DOWN_STARTUP_V20: Defer widget updates until after UI frame initialization
        // Prevents thermal throttling, IO spikes, and frame drops on app boot.

        // Let the initial window SurfaceSyncGroup (wmsSync-VRI[MainActivity]#0 & VRI[MainActivity]#1)
        // complete its first frame immediately without blocking RenderThread on 30+ cold AGSL shader
        // compilations, then turn on full offscreen Liquid Glass effects on the very next frame.
        com.kyant.backdrop.BackdropFirstFrameGate.firstFrameReady = false

        // Thermal & display optimization: Let Android adaptively scale refresh rate (LTPO VRR)
        // rather than forcing a 120Hz mode lock that overheats the battery and GPU.

        enableEdgeToEdge()
        setContent {
            // APP_BACKGROUND_FOCUS_V5: settings and inline sheets inherit background tap dismissal.
            Box(Modifier.fillMaxSize().dismissFocusOnBackgroundTap()) {
                com.example.ui.components.OnlineSessionGate {
                QuadrinheiroApp(
                    pendingWidgetDeepLink = pendingWidgetIntentState,
                    onConsumeWidgetDeepLink = { pendingWidgetIntentState = null }
                )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractWidgetIntent(intent)
    }

    private fun extractWidgetIntent(intent: android.content.Intent?) {
        val action = intent?.getStringExtra(QuadrinheiroWidgetIntents.EXTRA_WIDGET_ACTION)
        if (!action.isNullOrBlank()) {
            val comicId = intent.getStringExtra(QuadrinheiroWidgetIntents.EXTRA_WIDGET_COMIC_ID)
            pendingWidgetIntentState = action to comicId
            intent.removeExtra(QuadrinheiroWidgetIntents.EXTRA_WIDGET_ACTION)
            intent.removeExtra(QuadrinheiroWidgetIntents.EXTRA_WIDGET_COMIC_ID)
        }
    }

    override fun onPause() {
        renderSession++
        super.onPause()
        com.kyant.backdrop.BackdropFirstFrameGate.firstFrameReady = false
    }

    override fun onResume() {
        super.onResume()
        com.example.reading.ReadingLiveActivity.refreshAsync(applicationContext)
        LauncherAppearance.foreground = true
        val currentSession = ++renderSession
        val decor = window.decorView
        androidx.core.view.OneShotPreDrawListener.add(decor) {
            decor.postOnAnimation {
                if (renderSession == currentSession && decor.isAttachedToWindow) {
                    com.kyant.backdrop.BackdropFirstFrameGate.firstFrameReady = true
                }
            }
        }
        decor.postInvalidateOnAnimation()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        LauncherAppearance.foreground = false
        LauncherAppearance.applyWhenBackground(this)
    }

    override fun onStop() {
        super.onStop()
        LauncherAppearance.foreground = false
        if (!isChangingConfigurations) {
            LauncherAppearance.applyWhenBackground(this)
            LauncherAppearance.scheduleBackgroundSync(this)
        }
        com.kyant.backdrop.BackdropFirstFrameGate.firstFrameReady = false
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            try {
                Coil.imageLoader(this).memoryCache?.clear()
            } catch (_: Throwable) {}
        }
    }
}

@Composable
fun QuadrinheiroApp(
    viewModel: QuadrinheiroViewModel = viewModel(),
    pendingWidgetDeepLink: Pair<String, String?>? = null,
    onConsumeWidgetDeepLink: () -> Unit = {}
) {
    LaunchedEffect(pendingWidgetDeepLink) {
        if (pendingWidgetDeepLink != null) {
            viewModel.handleWidgetDeepLink(
                action = pendingWidgetDeepLink.first,
                comicId = pendingWidgetDeepLink.second
            )
            onConsumeWidgetDeepLink()
        }
    }

    val authScreenUiState by viewModel.authScreenUiState.collectAsStateWithLifecycle()
    val authUiState = authScreenUiState.sessionState
    val showAuthModalFromSettings = authScreenUiState.showLinkModalFromSettings

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    var shelfOpenedFromRecent by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(activeTab) {
        if (activeTab != "shelf") shelfOpenedFromRecent = false
    }
    fun returnFromShelf() {
        viewModel.switchMainTab(if (shelfOpenedFromRecent) "home" else "profile")
    }
    val lastCapsuleIndex by viewModel.lastCapsuleIndex.collectAsStateWithLifecycle()
    val isSidebarOpen by viewModel.isSidebarOpen.collectAsStateWithLifecycle()
    val settingsSubPage by viewModel.settingsSubPage.collectAsStateWithLifecycle()
    val settingsParentPage by viewModel.settingsParentPage.collectAsStateWithLifecycle()
    val isStatisticsOpen by viewModel.isStatisticsOpen.collectAsStateWithLifecycle()

    val comics by viewModel.comics.collectAsStateWithLifecycle()
    val storedProfile by viewModel.profile.collectAsStateWithLifecycle()
    // GUEST_PRESENTATION_V7: presentation only; never overwrite account data.
    val profile = if (authUiState == AuthUiState.Guest) storedProfile.copy(
        name = "Convidado", handle = "", bio = "", favoriteUniverse = "",
        avatarUrl = "", avatarPreset = "theme", showGoalOnHome = false
    ) else storedProfile
    val editorProfile = if (authUiState == AuthUiState.Guest) profile.copy(
        favoriteUniverse = storedProfile.favoriteUniverse,
        showGoalOnHome = storedProfile.showGoalOnHome
    ) else profile
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val motion by rememberUpdatedState(com.example.ui.theme.AppMotion(appSettings.reduceMotion))

    val shelfSection by viewModel.shelfSection.collectAsStateWithLifecycle()
    val scrollToTopTrigger by viewModel.scrollToTopTrigger.collectAsStateWithLifecycle()
    val searchFocusTrigger by viewModel.searchFocusTrigger.collectAsStateWithLifecycle()
    val shelfStatus by viewModel.shelfStatus.collectAsStateWithLifecycle()
    val shelfGenre by viewModel.shelfGenre.collectAsStateWithLifecycle()
    val shelfLayout by viewModel.shelfLayout.collectAsStateWithLifecycle()
    val shelfSort by viewModel.shelfSort.collectAsStateWithLifecycle()
    val shelfFilterQuery by viewModel.shelfFilterQuery.collectAsStateWithLifecycle()
    val hasMoreCloudComics by viewModel.hasMoreCloudComics.collectAsStateWithLifecycle()
    val isLoadingMoreComics by viewModel.isLoadingMoreComics.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val remoteResults by viewModel.remoteResults.collectAsStateWithLifecycle()
    val isSearchingApi by viewModel.isSearchingApi.collectAsStateWithLifecycle()
    val searchUnavailable by viewModel.searchUnavailable.collectAsStateWithLifecycle()
    val searchSourceFilter by viewModel.searchSourceFilter.collectAsStateWithLifecycle()

    val apiDiagnostics by viewModel.apiDiagnostics.collectAsStateWithLifecycle()
    val isTestingApis by viewModel.isTestingApis.collectAsStateWithLifecycle()

    val selectedComic by viewModel.selectedComic.collectAsStateWithLifecycle()
    val infoModalComic by viewModel.infoModalComic.collectAsStateWithLifecycle()
    val activeRecommendationContext by viewModel.activeRecommendationContext.collectAsStateWithLifecycle()
    val usernameVerificationState by viewModel.usernameVerification.collectAsStateWithLifecycle()
    val socialShareRequest by viewModel.socialShareRequest.collectAsStateWithLifecycle()
    val onlineSequencePool by viewModel.onlineSequencePool.collectAsStateWithLifecycle()
    val showManualModal by viewModel.showManualModal.collectAsStateWithLifecycle()
    val isSheetExpanded by viewModel.isSheetExpanded.collectAsStateWithLifecycle()
    val manualForm by viewModel.manualForm.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val isLoggingOut by viewModel.isLoggingOut.collectAsStateWithLifecycle()
    val isEnteringApp by viewModel.isEnteringApp.collectAsStateWithLifecycle()

    // Persistent LazyListState per route key so scroll position is preserved across tabs, library sections & settings sub-menus
    val currentRouteKey = remember(activeTab, settingsSubPage, shelfSection, isStatisticsOpen) {
        viewModel.getCurrentRouteKey(activeTab, settingsSubPage, shelfSection, isStatisticsOpen)
    }

    val routeListStates = remember { mutableMapOf<String, LazyListState>() }
    fun listStateForRoute(route: String): LazyListState = routeListStates.getOrPut(route) {
        val saved = viewModel.scrollMemory[route]
        LazyListState(
            firstVisibleItemIndex = saved?.first ?: 0,
            firstVisibleItemScrollOffset = saved?.second ?: 0
        )
    }
    val activeListState = listStateForRoute(currentRouteKey)

    LaunchedEffect(currentRouteKey, activeListState) {
        androidx.compose.runtime.snapshotFlow {
            activeListState.isScrollInProgress
        }.collect { inProgress ->
            if (!inProgress) {
                viewModel.scrollMemory[currentRouteKey] =
                    activeListState.firstVisibleItemIndex to activeListState.firstVisibleItemScrollOffset
            }
        }
    }

    DisposableEffect(currentRouteKey, activeListState) {
        onDispose {
            viewModel.scrollMemory[currentRouteKey] =
                activeListState.firstVisibleItemIndex to activeListState.firstVisibleItemScrollOffset
        }
    }

    val context = LocalContext.current

    var isTabBarCollapsed by remember { mutableStateOf(false) }
    var isExtremeFling by remember { mutableStateOf(false) }
    LaunchedEffect(activeListState) {
        androidx.compose.runtime.snapshotFlow {
            activeListState.isScrollInProgress
        }.collect { inProgress ->
            if (!inProgress && isExtremeFling) {
                isExtremeFling = false
            }
        }
    }
    LaunchedEffect(appSettings.minimizeTabBarOnScroll) {
        if (!appSettings.minimizeTabBarOnScroll) {
            isTabBarCollapsed = false
        }
    }
    val tabBarScrollConnection = remember(appSettings.minimizeTabBarOnScroll) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.SideEffect && abs(available.y) > 18f) {
                    if (!isExtremeFling) isExtremeFling = true
                } else if (abs(available.y) > 36f) {
                    if (!isExtremeFling) isExtremeFling = true
                }
                if (!appSettings.minimizeTabBarOnScroll) {
                    if (isTabBarCollapsed) isTabBarCollapsed = false
                    return Offset.Zero
                }
                if (available.y < -8f && !isTabBarCollapsed) {
                    isTabBarCollapsed = true
                } else if (available.y > 8f && isTabBarCollapsed) {
                    isTabBarCollapsed = false
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (abs(available.y) > 1350f) {
                    isExtremeFling = true
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                isExtremeFling = false
                return Velocity.Zero
            }
        }
    }
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0L) {
            isTabBarCollapsed = false
            val isAtTop = activeListState.firstVisibleItemIndex == 0 &&
                activeListState.firstVisibleItemScrollOffset <= 24
            if (activeTab == "search" && isAtTop) {
                viewModel.requestSearchFocus()
            } else {
                activeListState.animateScrollToItem(0, 0)
            }
        }
    }

    BackHandler(
        enabled = socialShareRequest != null ||
            selectedComic != null ||
            infoModalComic != null ||
            showManualModal ||
            isSidebarOpen ||
            (activeTab == "shelf" && shelfSection != "shelf")
    ) {
        when {
            socialShareRequest != null -> viewModel.closeSocialShareSheet()
            selectedComic != null -> viewModel.selectComicForSheet(null)
            infoModalComic != null -> viewModel.openInfoSynopsisModal(null)
            showManualModal -> viewModel.setShowManualModal(false)
            isSidebarOpen -> viewModel.setSidebarOpen(false)
            isStatisticsOpen -> viewModel.closeReadingStatistics()
            activeTab == "shelf" && shelfSection != "shelf" -> viewModel.setShelfSection("shelf")
            activeTab == "shelf" -> returnFromShelf()
            activeTab == "settings" -> viewModel.switchMainTab("profile")
            else -> viewModel.switchMainTab("home")
        }
    }

    val activeReadingComicId by viewModel.activeReadingComicId.collectAsStateWithLifecycle()
    val readingNowList = remember(comics) { comics.filter { it.status == ReadingStatus.READING } }
    val readComicsList = remember(comics) { comics.filter { it.status == ReadingStatus.READ } }
    val featuredReadingItem = remember(readingNowList, activeReadingComicId) {
        com.example.model.activeReadingComic(readingNowList, activeReadingComicId)
    }
    val activeReadingIndex = remember(readingNowList, featuredReadingItem?.id) {
        readingNowList.indexOfFirst { it.id == featuredReadingItem?.id }.coerceAtLeast(0)
    }
    val totalPagesRead = remember(comics) {
        comics.sumOf {
            when (it.status) {
                ReadingStatus.READ -> it.pageCount
                ReadingStatus.READING -> it.currentPage
                ReadingStatus.WANT_TO_READ -> 0
            }
        }
    }

    QuadrinheiroTheme(settings = appSettings) {
        val view = LocalView.current
        val lightThemeWindow = !com.example.ui.theme.LocalIsDarkTheme.current
        val lightStatusBar = lightThemeWindow &&
            !(activeTab == "profile" && !isStatisticsOpen && appSettings.profileBannerUrl.isNotBlank())
        SideEffect {
            (view.context as? android.app.Activity)?.window?.let { window ->
                if (android.os.Build.VERSION.SDK_INT >= 29) window.isStatusBarContrastEnforced = false
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = lightStatusBar
                    isAppearanceLightNavigationBars = lightThemeWindow
                }
            }
        }
        // APP_UPDATES_HOST_V1: identical updater host in local and release builds.
        com.example.updates.AppUpdatePrompt()
        if (isLoggingOut) {
            SessionTransitionScreen("Saindo da conta…")
            return@QuadrinheiroTheme
        }

        // WELCOME_ONBOARDING_FLOW_V18: Welcome Intro Screen exclusively on fresh install
        val contextApp = androidx.compose.ui.platform.LocalContext.current
        val safeStorage = remember { com.example.data.SafeStorage(contextApp) }
        var hasSeenWelcomeIntro by remember { mutableStateOf(safeStorage.hasCompletedWelcomeIntro()) }

        if (!hasSeenWelcomeIntro && authUiState == AuthUiState.Unauthenticated) {
            Box(Modifier.fillMaxSize().background(com.example.ui.theme.LocalIOS27Theme.current.bgPrimary)) {
                WelcomeIntroScreen(
                    onContinue = {
                        safeStorage.setCompletedWelcomeIntro(true)
                        hasSeenWelcomeIntro = true
                    }
                )
            }
            return@QuadrinheiroTheme
        }

        // ROTEAMENTO CONDICIONAL SÍNCRONO NO BOOT (SEM FLASH DE TELA):
        // Se o usuário ainda não tiver sessão ativa nem tiver escolhido o Modo Convidado,
        // renderiza exclusivamente a AuthScreen edge-to-edge.
        if (authUiState == AuthUiState.Unauthenticated) {
            var authSurfaceReady by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    com.kyant.backdrop.LiquidGlassShaderPrewarmer.prewarmSynchronously()
                }
                androidx.compose.runtime.withFrameNanos { }
                authSurfaceReady = true
            }
            if (!authSurfaceReady) {
                com.example.ui.components.AuthLoadingSkeleton()
                return@QuadrinheiroTheme
            }
            // AuthGlassEntrance already animates the form. The window background
            // must be present even on its first frame.
            Box(Modifier.fillMaxSize().background(com.example.ui.theme.LocalIOS27Theme.current.bgPrimary)) {
                AuthScreen(
                    uiState = authScreenUiState,
                    isLinkingFromGuest = false,
                    actions = AuthActions(
                        onClearFeedback = viewModel::clearAuthFeedback,
                        onLoginWithEmail = viewModel::loginWithEmail,
                        onRegisterWithEmail = viewModel::registerWithEmail,
                        onLoginWithGoogle = { viewModel.loginWithGoogle(context) },
                        onContinueAsGuest = viewModel::enterAsGuest,
                        onResetPassword = viewModel::resetPassword,
                        onDismissModal = null
                    )
                )
            }
            return@QuadrinheiroTheme
        }

        val mat = LocalAppleMaterials.current
        val s = mat.scheme
        val themeColors = LocalIOS27Theme.current
        val isDark = !s.isLight
        // SINGLE_PASS_APP_BACKDROPS_V16: retain all rendering recipes; reuse recorded content.
        val backgroundBackdrop = rememberLayerBackdrop()
        val mainContentBackdrop = rememberLayerBackdrop()
        val profileBackdrop = com.kyant.backdrop.backdrops.rememberCanvasBackdrop {
            drawRect(themeColors.bgPrimary)
        }

        // HQ com status "Lendo" ativa. Se não houver nenhuma HQ com status READING, currentlyReadingComic é null.
        val currentlyReadingComic = featuredReadingItem

        var isFirstFrameRendered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            androidx.compose.runtime.withFrameNanos { }
            delay(120)
            isFirstFrameRendered = true
        }

        val resolvedCoverUrl = remember(currentlyReadingComic) {
            val comic = currentlyReadingComic ?: return@remember ""
            val raw = comic.coverUrl.trim().replace("http://", "https://")
            if (raw.isEmpty() || raw.contains("covers.openlibrary.org")) {
                com.example.data.CuratedCatalog.findCoverUrlByTitle(comic.title) ?: raw
            } else raw
        }
        val menuHostState = remember { com.example.ui.components.LiquidGlassMenuHostState() }
        LaunchedEffect(activeTab, settingsSubPage, shelfSection) {
            menuHostState.dismissMenu()
        }

        val isAnyModalSheetOpen = selectedComic != null ||
            infoModalComic != null ||
            showManualModal ||
            socialShareRequest != null ||
            isSidebarOpen

        CompositionLocalProvider(
            LocalLiquidGlassBackdrop provides backgroundBackdrop,
            LocalLiquidGlassScrollState provides activeListState,
            com.example.ui.components.LocalLiquidGlassExtremeFling provides (isExtremeFling || activeListState.isScrollInProgress),
            com.example.ui.components.LocalLiquidGlassMenuHost provides menuHostState,
            com.example.ui.screens.LocalComicDetailViewModel provides viewModel
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(themeColors.bgPrimary)
                    .nestedScroll(tabBarScrollConnection)
            ) {
                // 1. CAMADA GRAVADA NO mainContentBackdrop (Fundo + Telas)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(themeColors.bgPrimary)
                        .layerBackdrop(
                            backdrop = mainContentBackdrop,
                            reuseRecordedContent = true,
                            // Never freeze the interactive page while it is scrolling.
                            freezeSnapshot = isAnyModalSheetOpen
                        )
                ) {
                    // 1.1 Iluminação de Fundo gravada no backgroundBackdrop:
                    // Usa a PRÓPRIA IMAGEM DA CAPA da HQ em leitura com desfoque atmosférico e efeitos (igual ao iOS / Apple Books)
                    // Nunca aparece na aba Perfil.
                    val hasReadingCoverBg = isFirstFrameRendered &&
                        activeTab != "profile" &&
                        !(activeTab == "settings" && settingsSubPage == "profile") &&
                        currentlyReadingComic != null &&
                        appSettings.backgroundExtension &&
                        resolvedCoverUrl.isNotEmpty()

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(themeColors.bgPrimary)
                            .layerBackdrop(
                                backdrop = backgroundBackdrop,
                                reuseRecordedContent = true,
                                freezeSnapshot = isExtremeFling || isAnyModalSheetOpen
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(themeColors.bgPrimary)
                        )
                        // Neutral system surface; cover atmosphere supplies the only background tint.
                        // Cover light fades into the neutral surface within the top quarter.
                        val atmosphereAlpha by animateFloatAsState(
                            targetValue = if (hasReadingCoverBg) 1f else 0f,
                            animationSpec = if (motion.reduced) motion.tween(0) else motion.tween(260),
                            label = "readingAtmosphereAlpha"
                        )
                        if (atmosphereAlpha > 0.005f && resolvedCoverUrl.isNotEmpty()) {
                            com.example.ui.components.ReadingCoverAtmosphere(
                                resolvedCoverUrl,
                                themeColors.bgPrimary,
                                modifier = Modifier.graphicsLayer { alpha = atmosphereAlpha }
                            )
                        }
                    }

                    // 1.2 Telas Principais (Home, Shelf, Diary, Settings, Search)
                    // NUNCA chamam drawBackdrop(pagerBackdrop); usam backgroundBackdrop (irmão já gravado!).
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 600.dp)
                                .align(Alignment.TopCenter)
                        ) {
                            val activePage = com.example.ui.components.AppPage(activeTab, settingsSubPage, settingsParentPage, isStatisticsOpen)
                            com.example.ui.components.AppPageTransition(
                                page = activePage,
                                backEnabled = !(activeTab == "settings" && settingsSubPage == "profile") &&
                                    socialShareRequest == null && selectedComic == null && infoModalComic == null &&
                                    !showManualModal && !isSidebarOpen && !(activeTab == "shelf" && shelfSection != "shelf"),
                                backPage = if (activeTab == "shelf" && shelfOpenedFromRecent) {
                                    com.example.ui.components.AppPage("home", null, null, false)
                                } else {
                                    activePage.backDestination
                                },
                                onBack = {
                                    when {
                                        isStatisticsOpen -> viewModel.closeReadingStatistics()
                                        activeTab == "settings" && settingsSubPage != null -> viewModel.goBackSettings()
                                        activeTab == "shelf" -> returnFromShelf()
                                        activeTab == "settings" -> viewModel.switchMainTab("profile")
                                        else -> Unit
                                    }
                                }
                            ) { page ->
                                val pageRouteKey = viewModel.getCurrentRouteKey(page.tab, page.settings, shelfSection, page.statistics)
                                val routeListState = listStateForRoute(pageRouteKey)
                                DisposableEffect(pageRouteKey, routeListState) {
                                    onDispose {
                                        if (routeListStates[pageRouteKey] === routeListState) routeListStates.remove(pageRouteKey)
                                    }
                                }
                                val activeTab = page.tab
                                val settingsSubPage = page.settings
                                val settingsParentPage = page.parent
                                val isStatisticsOpen = page.statistics
                                val isProfile = activeTab == "profile" && !isStatisticsOpen
                                CompositionLocalProvider(
                                    LocalLiquidGlassBackdrop provides if (isProfile) profileBackdrop else backgroundBackdrop
                                ) {
                                Box(Modifier.fillMaxSize().then(
                                    if (isProfile) Modifier.background(themeColors.bgPrimary)
                                    else Modifier.windowInsetsPadding(WindowInsets.statusBars)
                                )) {
                                if (isStatisticsOpen) {
                                    ReadingStatisticsScreen(
                                        comics = comics,
                                        profile = profile,
                                        appSettings = appSettings,
                                        listState = routeListState,
                                        onBack = { viewModel.closeReadingStatistics() },
                                        onOpenGoalSettings = {
                                            viewModel.closeReadingStatistics()
                                            viewModel.switchMainTab("settings")
                                            viewModel.openSettingsCategory("profile")
                                        },
                                        onUpdateGoals = { newYearlyGoal, newDailyPagesGoal ->
                                            viewModel.updateProfile {
                                                it.copy(
                                                    yearlyGoal = newYearlyGoal.coerceIn(1, 500),
                                                    dailyPagesGoal = newDailyPagesGoal.coerceIn(5, 500)
                                                )
                                            }
                                        },
                                        onShareGoalSummary = { period ->
                                            viewModel.openSocialShareSheet(
                                                com.example.ui.components.SocialShareRequest(
                                                    initialCardType = com.example.ui.components.SocialShareCardType.GOAL_SUMMARY,
                                                    comic = currentlyReadingComic ?: comics.firstOrNull(),
                                                    initialGoalPeriod = period
                                                )
                                            )
                                        }
                                    )
                                } else when (activeTab) {
                                    "home" -> HomeReadingNowTab(
                                        onSelectActiveReadingComic = viewModel::selectActiveReadingComic,
                                        activeReadingId = activeReadingComicId,
                                        isLoading = isEnteringApp,
                                        comics = comics,
                                        profile = profile,
                                        appSettings = appSettings,
                                        listState = routeListState,
                                        onOpenSidebar = { viewModel.setSidebarOpen(true) },
                                        onQuickRegister = { viewModel.switchMainTab("search") },
                                        onOpenProfileSettings = {
                                            viewModel.scrollMemory[currentRouteKey] =
                                                activeListState.firstVisibleItemIndex to activeListState.firstVisibleItemScrollOffset
                                            viewModel.switchMainTab("profile")
                                        },
                                        onGoToSearch = { viewModel.switchMainTab("search") },
                                        onGoToShelf = {
                                            shelfOpenedFromRecent = true
                                            viewModel.switchMainTab("shelf")
                                        },
                                        onSelectComic = { viewModel.selectComicForSheet(it) },
                                        onQuickUpdateReadingPage = viewModel::quickUpdateReadingPage,
                                        onToggleBottomAccessory = { enabled ->
                                            viewModel.updateSettings { it.copy(showBottomAccessory = enabled) }
                                        },
                                        onOpenStatistics = {
                                            viewModel.scrollMemory[currentRouteKey] =
                                                activeListState.firstVisibleItemIndex to activeListState.firstVisibleItemScrollOffset
                                            viewModel.openReadingStatistics()
                                        }
                                    )

                                    "shelf" -> ShelfLibraryTab(
                                        onBackToProfile = ::returnFromShelf,
                                        backLabel = if (shelfOpenedFromRecent) "Início" else "Perfil",
                                        comics = comics,
                                        profile = profile,
                                        appSettings = appSettings,
                                        shelfSection = shelfSection,
                                        shelfStatus = shelfStatus,
                                        shelfGenre = shelfGenre,
                                        shelfLayout = shelfLayout,
                                        shelfSort = shelfSort,
                                        shelfFilterQuery = shelfFilterQuery,
                                        listState = routeListState,
                                        onOpenSidebar = { viewModel.setSidebarOpen(true) },
                                        onQuickRegister = { viewModel.switchMainTab("search") },
                                        onChangeShelfSection = { nextSection ->
                                            viewModel.scrollMemory[currentRouteKey] =
                                                activeListState.firstVisibleItemIndex to activeListState.firstVisibleItemScrollOffset
                                            viewModel.setShelfSection(nextSection)
                                        },
                                        onChangeShelfStatus = viewModel::setShelfStatus,
                                        onChangeShelfGenre = viewModel::setShelfGenre,
                                        onChangeShelfLayout = viewModel::setShelfLayout,
                                        onChangeShelfSort = viewModel::setShelfSort,
                                        onChangeShelfFilterQuery = viewModel::setShelfFilterQuery,
                                        onGoToSearch = { viewModel.switchMainTab("search") },
                                        onSelectComic = { viewModel.selectComicForSheet(it) },
                                        hasMoreComics = hasMoreCloudComics,
                                        isLoadingMoreComics = isLoadingMoreComics,
                                        onLoadMoreComics = viewModel::loadMoreCloudComics,
                                        onOpenStatistics = {
                                            viewModel.scrollMemory[currentRouteKey] =
                                                activeListState.firstVisibleItemIndex to activeListState.firstVisibleItemScrollOffset
                                            viewModel.openReadingStatistics()
                                        },
                                        onShareComicReview = { entry ->
                                            viewModel.openSocialShareSheet(
                                                com.example.ui.components.SocialShareRequest(
                                                    initialCardType = com.example.ui.components.SocialShareCardType.COMPLETED_READING,
                                                    comic = entry
                                                )
                                            )
                                        },
                                        onShareGoalSummary = { period ->
                                            viewModel.openSocialShareSheet(
                                                com.example.ui.components.SocialShareRequest(
                                                    initialCardType = com.example.ui.components.SocialShareCardType.GOAL_SUMMARY,
                                                    comic = currentlyReadingComic ?: comics.firstOrNull(),
                                                    initialGoalPeriod = period
                                                )
                                            )
                                        }
                                    )

                                    "diary" -> DiaryChronologicalTab(
                                        comics = comics,
                                        profile = profile,
                                        appSettings = appSettings,
                                        listState = routeListState,
                                        onOpenSidebar = { viewModel.setSidebarOpen(true) },
                                        onQuickRegister = { viewModel.switchMainTab("search") },
                                        onSelectComic = { viewModel.selectComicForSheet(it) },
                                        onOpenStatistics = {
                                            viewModel.scrollMemory[currentRouteKey] =
                                                activeListState.firstVisibleItemIndex to activeListState.firstVisibleItemScrollOffset
                                            viewModel.openReadingStatistics()
                                        },
                                        onShareComicReview = { entry ->
                                            viewModel.openSocialShareSheet(
                                                com.example.ui.components.SocialShareRequest(
                                                    initialCardType = com.example.ui.components.SocialShareCardType.COMPLETED_READING,
                                                    comic = entry
                                                )
                                            )
                                        },
                                        onShareGoalSummary = { period ->
                                            viewModel.openSocialShareSheet(
                                                com.example.ui.components.SocialShareRequest(
                                                    initialCardType = com.example.ui.components.SocialShareCardType.GOAL_SUMMARY,
                                                    comic = currentlyReadingComic ?: comics.firstOrNull(),
                                                    initialGoalPeriod = period
                                                )
                                            )
                                        }
                                    )

                                    "profile" -> {
                                        val profileOwner by viewModel.currentUserProfile.collectAsStateWithLifecycle()
                                        val editorKey = viewModel.profileEditorKey()
                                        androidx.compose.runtime.key(profileOwner?.uid, editorKey) {
                                            com.example.ui.screens.ReaderProfileScreen(
                                                comics, profile, appSettings, routeListState,
                                                onSettings = { viewModel.switchMainTab("settings") },
                                                onLibrary = { viewModel.switchMainTab("shelf") },
                                                onEditProfile = { viewModel.switchMainTab("settings"); viewModel.openSettingsCategory("profile") },
                                                onUpdateShowcase = { ids, characters, details -> viewModel.updateSettings { it.copy(profileFavoriteComicIds = ids, profileFavoriteCharacters = characters, profileShowcaseDetails = details) } },
                                                onHandleChange = viewModel::onHandleInputChanged, handleFeedback = usernameVerificationState.message,
                                                onCommitProfile = viewModel::commitProfileDraft,
                                                editorProfile = editorProfile,
                                                editorOwnerKey = editorKey,
                                                allowPersonalProfileEdit = authUiState != AuthUiState.Guest,
                                                onSaveProfileChanges = { viewModel.commitProfileChanges(editorKey, it) },
                                                handleCheckUnavailable = usernameVerificationState.status == com.example.model.UsernameAvailabilityStatus.UNAVAILABLE,
                                                onComic = { viewModel.openInfoSynopsisModal(it) },
                                                onStatistics = { viewModel.openReadingStatistics() }
                                            )
                                        }
                                    }
                                    "explore" -> com.example.ui.screens.ExploreScreen(comics, routeListState,
                                        profile = profile, onLogin = { viewModel.openAuthModalForLinking() },
                                        onComic = { viewModel.openInfoSynopsisModal(it) },
                                        onRecommendedComic = { rec -> viewModel.openInfoSynopsisModal(rec.comic, rec) },
                                        onSearch = { query -> viewModel.setSearchQuery(query); viewModel.switchMainTab("search") })
                                    "settings" -> SettingsTabScreen(
                                        viewModel = viewModel,
                                        comics = comics,
                                        profile = if (settingsSubPage == "profile") editorProfile else profile,
                                        appSettings = appSettings,
                                        settingsSubPage = settingsSubPage,
                                        settingsParentPage = settingsParentPage,
                                        apiDiagnostics = apiDiagnostics,
                                        isTestingApis = isTestingApis,
                                        listState = routeListState,
                                        onOpenSidebar = { viewModel.setSidebarOpen(true) },
                                        onQuickRegister = { viewModel.switchMainTab("search") }
                                    )

                                    "search" -> SearchMultiApiTab(
                                        comics = comics,
                                        appSettings = appSettings,
                                        searchQuery = searchQuery,
                                        remoteResults = remoteResults,
                                        isSearchingApi = isSearchingApi,
                                        searchUnavailable = searchUnavailable,
                                        searchSourceFilter = searchSourceFilter,
                                        listState = routeListState,
                                        searchFocusTrigger = searchFocusTrigger,
                                        onOpenSidebar = { viewModel.setSidebarOpen(true) },
                                        onQuickRegister = { viewModel.switchMainTab("search") },
                                        onChangeSearchQuery = viewModel::setSearchQuery,
                                        onTriggerImmediateSearch = viewModel::triggerImmediateSearch,
                                        onChangeSearchSourceFilter = viewModel::setSearchSourceFilter,
                                        onOpenManualModal = { prefillTitle ->
                                            viewModel.updateManualForm { it.copy(title = prefillTitle) }
                                            viewModel.setShowManualModal(true)
                                        },
                                        onOpenCatalogSheetForComic = viewModel::openCatalogSheetForComic,
                                        onSelectSavedComic = { viewModel.selectComicForSheet(it) },
                                        onOpenComicInfoModal = { viewModel.openInfoSynopsisModal(it) }
                                    )
                                }
                                }
                                }
                            }
                        }
                    }
                }

                // 2. CAMADAS DE VIDRO FLUTUANTES (IRMÃOS EXTERNOS FORA DO mainContentBackdrop, usam mainContentBackdrop):
                CompositionLocalProvider(
                    LocalLiquidGlassBackdrop provides mainContentBackdrop
                ) {
                    if (activeTab == "home" && !isStatisticsOpen && appSettings.showFloatingMenu) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 600.dp)
                                    .align(Alignment.TopCenter)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 16.dp, top = 12.dp)
                                        .zIndex(5f)
                                ) {
                                    TopFloatingToolbar(
                                        hasComics = comics.isNotEmpty(),
                                        onOpenSidebar = { viewModel.setSidebarOpen(true) },
                                        onQuickRegister = { viewModel.switchMainTab("search") },
                                        visible = true
                                    )
                                }
                            }
                        }
                    }

                    // Mini Menu Flutuante de Leitura ("Continuar Lendo") + Tab Bar
                    IOS27BottomTabViewContainer(
                    showBottomAccessory = appSettings.showBottomAccessory && !isStatisticsOpen,
                    featuredReadingItem = featuredReadingItem,
                    readingNowCount = readingNowList.size,
                    activeReadingIndex = activeReadingIndex,
                    onCycleReadingComic = viewModel::cycleActiveReadingComic,
                    onOpenReadingItem = { viewModel.selectComicForSheet(it) },
                    activeTab = activeTab,
                    onSelectTab = { nextTab ->
                        viewModel.scrollMemory[currentRouteKey] =
                            activeListState.firstVisibleItemIndex to activeListState.firstVisibleItemScrollOffset
                        viewModel.switchMainTab(nextTab)
                    },
                    isTabBarCollapsed = isTabBarCollapsed,
                    isScrolling = isExtremeFling,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(bottom = 16.dp),
                    backdrop = mainContentBackdrop
                )

                // Floating Toast Notice
                AnimatedVisibility(
                    visible = toast != null,
                    enter = fadeIn(motion.tween(200)) + slideInVertically(motion.tween(220)) { it / 2 } + scaleIn(initialScale = 0.96f, animationSpec = motion.spring(0.85f, 420f)),
                    exit = fadeOut(motion.tween(140)) + slideOutVertically(motion.tween(160)) { it / 2 } + scaleOut(targetScale = 0.96f, animationSpec = motion.tween(140)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(bottom = 96.dp, start = 20.dp, end = 20.dp)
                ) {
                    toast?.let { currentToast ->
                        Box(
                            modifier = Modifier
                                .shadow(14.dp, RoundedCornerShape(999.dp))
                                .liquidGlass(shape = RoundedCornerShape(999.dp), elevation = 14.dp)
                                .border(
                                    width = 1.2.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.30f),
                                            Color.Transparent
                                        ),
                                        start = Offset(0f, 0f),
                                        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                                    ),
                                    shape = RoundedCornerShape(999.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF10B981).copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color(0xFF34D399),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(
                                    text = currentToast.message,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = s.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (currentToast.actionLabel != null && currentToast.onAction != null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(s.accentBg)
                                            .clickable { currentToast.onAction.invoke() }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = currentToast.actionLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = s.accentText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Adaptive Sidebar Drawer (NavigationSplitView / sidebarAdaptable)
                AdaptiveSidebarDrawer(
                    profile = profile,
                    activeTab = if (activeTab == "shelf" && shelfSection == "diary") "diary" else activeTab,
                    readingNowCount = readingNowList.size,
                    totalComicsCount = comics.size,
                    readComicsCount = readComicsList.size,
                    totalPagesRead = totalPagesRead,
                    shelfGenre = shelfGenre,
                    glassLevel = appSettings.glassLevel,
                    onSelectTab = { nextTab ->
                        viewModel.scrollMemory[currentRouteKey] =
                            activeListState.firstVisibleItemIndex to activeListState.firstVisibleItemScrollOffset
                        if (nextTab == "shelf") {
                            viewModel.setShelfSection("shelf")
                        }
                        viewModel.switchMainTab(nextTab)
                    },
                    onSelectShelfGenre = viewModel::setShelfGenre,
                    onOpenLiquidGlassSettings = {
                        viewModel.scrollMemory[currentRouteKey] =
                            activeListState.firstVisibleItemIndex to activeListState.firstVisibleItemScrollOffset
                        viewModel.switchMainTab("settings")
                        viewModel.openSettingsCategory("liquidGlass")
                    },
                    onDismiss = { viewModel.setSidebarOpen(false) },
                    visible = isSidebarOpen
                )

                // Modal de Informações e Sinopse (ao clicar em qualquer HQ na aba Buscar)
                infoModalComic?.let { currentInfoComic ->
                    val savedMatch = remember(currentInfoComic.externalId, currentInfoComic.id, currentInfoComic.displayTitle, comics) {
                        com.example.model.catalogEntryForEditing(currentInfoComic, comics)
                    }
                    ComicInfoSynopsisSheetModal(
                        onCoverSelected = viewModel::updateComicCover, onSaveRegistration=viewModel::saveComic,onDeleteRegistration=viewModel::deleteComic,
                        readerProfile = profile, onLogin = { viewModel.openAuthModalForLinking() },
                        comic = currentInfoComic,
                        savedEntry = savedMatch,
                        appSettings = appSettings,
                        allUserComics = comics,
                        onlineSequencePool = onlineSequencePool,
                        onSelectSequenceComic = { seqComic ->
                            viewModel.openInfoSynopsisModal(seqComic)
                        },
                        onOpenCatalogWithStatus = { comic, status ->
                            viewModel.openCatalogSheetForComic(comic, status)
                        },
                        onEditSavedComic = { saved ->
                            viewModel.selectComicForSheet(saved)
                        },
                        onDismiss = { viewModel.openInfoSynopsisModal(null) },
                        recommendationContext = activeRecommendationContext,
                        onShareComic = { shareComic, cardType, momentId ->
                            viewModel.openSocialShareSheet(
                                com.example.ui.components.SocialShareRequest(
                                    initialCardType = cardType,
                                    comic = shareComic,
                                    initialMomentId = momentId
                                )
                            )
                        }
                    )
                }

                // Cataloging & Review Sheet Modal
                selectedComic?.let { currentComic ->
                    val existingMatch = remember(currentComic.id, currentComic.externalId, currentComic.displayTitle, comics) {
                        com.example.model.catalogEntryForEditing(currentComic, comics)
                    }
                    val isExisting = existingMatch != null
                    val comicToDisplay = existingMatch ?: currentComic
                    CatalogSheetModal(
                        readerProfile = profile, onLogin = { viewModel.openAuthModalForLinking() },
                        selectedComic = comicToDisplay,
                        isExistingInShelf = isExisting,
                        isSheetExpanded = isSheetExpanded,
                        appSettings = appSettings,
                        allUserComics = comics,
                        onlineSequencePool = onlineSequencePool,
                        onSelectSequenceComic = { seqComic ->
                            val existingMatch = comics.firstOrNull {
                                (seqComic.externalId.isNotBlank() && it.externalId == seqComic.externalId) ||
                                    (seqComic.id.isNotBlank() && it.id == seqComic.id)
                            }
                            if (existingMatch != null) {
                                viewModel.selectComicForSheet(existingMatch)
                            } else {
                                viewModel.openInfoSynopsisModal(seqComic)
                            }
                        },
                        onUpdateComic = viewModel::updateSelectedComic,
                        onToggleExpand = { viewModel.setSheetExpanded(!isSheetExpanded) },
                        onSetExpanded = { expanded -> viewModel.setSheetExpanded(expanded) },
                        onSave = viewModel::saveComic,
                        onDelete = viewModel::deleteComic,
                        onDismiss = { viewModel.selectComicForSheet(null) },
                        recommendationContext = activeRecommendationContext,
                        onShareComic = { shareComic, cardType, momentId ->
                            viewModel.openSocialShareSheet(
                                com.example.ui.components.SocialShareRequest(
                                    initialCardType = cardType,
                                    comic = shareComic,
                                    initialMomentId = momentId
                                )
                            )
                        }
                    )
                }

                // Modal de Exportação e Compartilhamento Social (Cards Estilo Apple: Stories 9:16 e Feed 1:1)
                socialShareRequest?.let { currentShareReq ->
                    com.example.ui.components.SocialShareCardSheetModal(
                        request = currentShareReq,
                        allComics = comics,
                        profile = profile,
                        appSettings = appSettings,
                        onShowToast = { msg -> viewModel.showNotice(msg) },
                        onDismiss = { viewModel.closeSocialShareSheet() }
                    )
                }

                // Manual Entry Modal
                if (showManualModal) {
                    ManualEntrySheetModal(
                        form = manualForm,
                        onUpdateForm = viewModel::updateManualForm,
                        onSave = {
                            if (manualForm.title.isBlank()) {
                                viewModel.showNotice("Informe o título da edição")
                            } else {
                                viewModel.saveComic(
                                    ComicEntry(
                                        id = "manual-${System.currentTimeMillis()}",
                                        externalId = "manual-${System.currentTimeMillis()}",
                                        title = manualForm.title,
                                        authors = manualForm.authors,
                                        publisher = manualForm.publisher,
                                        genre = manualForm.genre,
                                        format = manualForm.format,
                                        releaseYear = manualForm.releaseYear,
                                        pageCount = manualForm.pageCount,
                                        currentPage = manualForm.pageCount,
                                        status = ReadingStatus.READ,
                                        rating = manualForm.rating,
                                        tags = manualForm.tags,
                                        review = manualForm.review,
                                        coverUrl = manualForm.coverUrl
                                    )
                                )
                                viewModel.updateManualForm {
                                    it.copy(
                                        title = "",
                                        authors = "",
                                        publisher = "",
                                        coverUrl = "",
                                        rating = 0f,
                                        tags = emptyList(),
                                        review = ""
                                    )
                                }
                            }
                        },
                        onDismiss = { viewModel.setShowManualModal(false) }
                    )
                }

                // Host Flutuante de Menus Liquid Glass (ex.: "Mais Recentes" na Biblioteca e seletores de Ajustes)
                com.example.ui.components.LiquidGlassMenuOverlayHost(
                    state = menuHostState,
                    backdrop = mainContentBackdrop
                )

                // Modal de Autenticação (quando aberto a partir da tela de Ajustes no Modo Convidado para vincular conta)
                AnimatedVisibility(
                    visible = showAuthModalFromSettings,
                    enter = fadeIn(motion.tween(260)),
                    exit = fadeOut(motion.tween(200)),
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(50f)
                ) {
                    BackHandler(enabled = showAuthModalFromSettings) {
                        viewModel.dismissAuthModalForLinking()
                    }
                    AuthScreen(
                        uiState = authScreenUiState,
                        isLinkingFromGuest = authUiState == AuthUiState.Guest,
                        actions = AuthActions(
                            onClearFeedback = viewModel::clearAuthFeedback,
                            onLoginWithEmail = viewModel::loginWithEmail,
                            onRegisterWithEmail = viewModel::registerWithEmail,
                            onLoginWithGoogle = { viewModel.loginWithGoogle(context) },
                            onContinueAsGuest = viewModel::dismissAuthModalForLinking,
                            onResetPassword = viewModel::resetPassword,
                            onDismissModal = viewModel::dismissAuthModalForLinking
                        )
                    )
                }
                }
            }
        }
    }
}

@Composable
private fun IOS27BottomTabViewContainer(
    showBottomAccessory: Boolean,
    featuredReadingItem: ComicEntry?,
    readingNowCount: Int,
    activeReadingIndex: Int,
    onCycleReadingComic: (Int) -> Unit,
    onOpenReadingItem: (ComicEntry) -> Unit,
    activeTab: String = "home",
    onSelectTab: (String) -> Unit = {},
    isTabBarCollapsed: Boolean = false,
    isScrolling: Boolean = false,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = rememberLayerBackdrop()
) {
    val motion = com.example.ui.theme.LocalAppMotion.current
    val collapsedFraction by animateFloatAsState(
        targetValue = if (isTabBarCollapsed) 1f else 0f,
        animationSpec = motion.spring(
            dampingRatio = 0.94f,
            stiffness = 360f,
            visibilityThreshold = 0.0005f
        ),
        label = "TabBarCollapseFraction"
    )
    val mat = LocalAppleMaterials.current
    val s = mat.scheme
    val isLightTheme = s.isLight

    val settings = com.example.ui.theme.LocalAppSettings.current

    val tabContentColor = if (isLightTheme) Color(0xFF1A1A1A) else Color.White
    val effectiveAccentColor = if (isLightTheme && s.accentColor == Color.White) Color(0xFF3A3A3C) else s.accentColor
    val configuredGlassAlpha = (0.4f * settings.glassOpacity).coerceIn(0.15f, 0.70f)
    val glassContainerColor = if (isLightTheme) {
        Color(0xFFFAFAFA).copy(alpha = configuredGlassAlpha)
    } else {
        Color(0xFF121212).copy(alpha = configuredGlassAlpha)
    }
    val configuredBlurRadius = if (settings.reduceTransparency) 20.dp else (8f * settings.glassBlurIntensity).coerceIn(2f, 28f).dp
    val configuredRefractionMultiplier = if (!settings.reduceTransparency && settings.enableLensRefraction && !isScrolling) settings.glassIntensity.coerceIn(0.2f, 2.5f) else 0f
    val configuredChromaticAberration = !settings.reduceTransparency && settings.enableChromaticAberration && !isScrolling
    val configuredDepthEffect = !settings.reduceTransparency && settings.edgeRefraction && !isScrolling

    val baseHighlightAlpha = if (isLightTheme) 0.5f else 0.35f
    val effectiveGlassBlur = configuredBlurRadius.coerceIn(2f.dp, 24f.dp)
    val effectiveGlassRefraction = if (configuredRefractionMultiplier > 0f) {
        configuredRefractionMultiplier.coerceIn(0.25f, 2.2f)
    } else {
        0f
    }

    val mainBackdrop = backdrop

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Mini Player "Lendo Agora" — Estilo Apple Music (Bottom Accessory) com Aberração Cromática e Refração reais
        AnimatedVisibility(
            visible = showBottomAccessory && featuredReadingItem != null && !isTabBarCollapsed,
            modifier = Modifier.padding(bottom = 8.dp),
            enter = fadeIn(motion.tween(220)) + slideInVertically(motion.tween(260)) { it / 2 } + expandVertically(motion.tween(240), expandFrom = Alignment.Top),
            exit = fadeOut(motion.tween(160)) + slideOutVertically(motion.tween(200)) { it / 2 } + shrinkVertically(motion.tween(180), shrinkTowards = Alignment.Top)
        ) {
            featuredReadingItem?.let { item ->
                val progressFraction by animateFloatAsState(
                    targetValue = (item.currentPage.toFloat() / item.pageCount.coerceAtLeast(1)).coerceIn(0f, 1f),
                    animationSpec = motion.spring(stiffness = 380f, dampingRatio = 0.85f),
                    label = "miniPlayerProgress"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(50.dp)
                        .drawBackdrop(
                            backdrop = mainBackdrop,
                            shape = { ContinuousCapsule },
                            highlight = {
                                adaptiveGlassHighlight(
                                    isLight = isLightTheme,
                                    alpha = baseHighlightAlpha
                                )
                            },
                            effects = {
                                appleGlassColorControls(
                                    isLight = isLightTheme,
                                    isFrosted = settings.glassVariant == "frosted",
                                    reduceTransparency = settings.reduceTransparency
                                )
                                blur(effectiveGlassBlur.toPx())
                                if (effectiveGlassRefraction > 0f) {
                                    lens(
                                        refractionHeight = 24f.dp.toPx() * effectiveGlassRefraction,
                                        refractionAmount = 34f.dp.toPx() * effectiveGlassRefraction,
                                        depthEffect = configuredDepthEffect,
                                        chromaticAberration = configuredChromaticAberration
                                    )
                                }
                            },
                            onDrawSurface = { drawRect(glassContainerColor) }
                        )
                        .clip(ContinuousCapsule)
                        .clickable { onOpenReadingItem(item) },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Mini Foto Quadrada 32.dp x 32.dp (Capa Álbum Apple Music)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(7.dp))
                        ) {
                            com.example.ui.components.BookCover(
                                src = item.coverUrl,
                                title = item.title,
                                authors = item.authors,
                                publisher = item.publisher,
                                spine3d = false,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Textos (Título + Progresso pág. X/Y)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
                        ) {
                            Text(
                                text = item.title,
                                fontSize = 13.5.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isLightTheme) Color(0xFF111111) else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "pág. ${item.currentPage}/${item.pageCount}",
                                fontSize = 11.5.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isLightTheme) Color(0xFF111111).copy(alpha = 0.60f) else Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Barrinha de Progresso Horizontal em Formato de Cápsula
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(4.5.dp)
                                .clip(Capsule())
                                .background(if (isLightTheme) Color.Black.copy(0.12f) else Color.White.copy(0.18f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(progressFraction)
                                    .clip(Capsule())
                                    .background(s.accentColor)
                            )
                        }

                        // Alternador de HQs em Leitura
                        if (readingNowCount > 1) {
                            Row(
                                modifier = Modifier
                                    .height(26.dp)
                                    .clip(Capsule())
                                    .background(if (isLightTheme) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.12f))
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .clickable { onCycleReadingComic(-1) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = "HQ anterior",
                                        tint = if (isLightTheme) Color(0xFF111111) else Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = "/",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLightTheme) Color(0xFF111111).copy(0.7f) else Color.White.copy(0.7f)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .clickable { onCycleReadingComic(1) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Próxima HQ",
                                        tint = if (isLightTheme) Color(0xFF111111) else Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val selectedTabIndex = when (activeTab) {
            "explore" -> 1
            "profile", "settings", "shelf", "diary" -> 2
            "search" -> -1
            else -> 0
        }
        val isSearchSelected = activeTab == "search"

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val inset = lerp(16.dp, 28.dp, collapsedFraction).roundToPx()
                    val child = measurable.measure(constraints.offset(horizontal = -2 * inset))
                    layout(constraints.constrainWidth(child.width + 2 * inset), child.height) {
                        child.placeRelative(inset, 0)
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidBottomTabs(
                selectedTabIndex = { selectedTabIndex },
                onTabSelected = { index ->
                    when (index) {
                        0 -> onSelectTab("home")
                        1 -> onSelectTab("explore")
                        2 -> onSelectTab("profile")
                    }
                },
                backdrop = mainBackdrop,
                tabsCount = 3,
                collapsedFraction = { collapsedFraction },
                isLightTheme = isLightTheme,
                accentColor = effectiveAccentColor,
                unselectedContentColor = tabContentColor,
                containerColor = glassContainerColor,
                blurRadius = configuredBlurRadius,
                refractionMultiplier = configuredRefractionMultiplier,
                chromaticAberrationEnabled = configuredChromaticAberration,
                depthEffectEnabled = configuredDepthEffect,
                vibrancyEnabled = !settings.reduceTransparency,
                modifier = Modifier.weight(1f)
            ) {
                val tabLayerColor = com.kyant.backdrop.catalog.components.LocalLiquidBottomTabColor.current ?: tabContentColor

                // Tab 0: Lendo (transição 100% em sub-pixels na GPU sem AnimatedVisibility que travava o layout)
                LiquidBottomTab(onClick = { onSelectTab("home") }) {
                    Icon(
                        imageVector = if (selectedTabIndex == 0) LucideIcons.OpenBookFilled else LucideIcons.OpenBook,
                        contentDescription = "Início",
                        tint = tabLayerColor,
                        modifier = Modifier
                            .size(29.dp)
                            .graphicsLayer {
                                val c = collapsedFraction
                                translationY = lerp(-7.5f.dp.toPx(), 0f, c)
                                val sc = lerp(1f, 0.90f, c)
                                scaleX = sc
                                scaleY = sc
                            }
                    )
                    BasicText(
                        text = "Início",
                        style = TextStyle(
                            color = tabLayerColor,
                            fontSize = 10.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer {
                            val c = collapsedFraction
                            alpha = (1f - c * 2.15f).coerceIn(0f, 1f)
                            translationY = lerp(13.5f.dp.toPx(), 6f.dp.toPx(), c)
                            val sc = lerp(1f, 0.80f, c)
                            scaleX = sc
                            scaleY = sc
                        }
                    )
                }

                // Tab 1: Biblioteca
                LiquidBottomTab(onClick = { onSelectTab("explore") }) {
                    Icon(
                        imageVector = if (selectedTabIndex == 1) androidx.compose.material.icons.Icons.Default.Explore else androidx.compose.material.icons.Icons.Outlined.Explore,
                        contentDescription = "Explorar",
                        tint = tabLayerColor,
                        modifier = Modifier
                            .size(29.dp)
                            .graphicsLayer {
                                val c = collapsedFraction
                                translationY = lerp(-7.5f.dp.toPx(), 0f, c)
                                val sc = lerp(1f, 0.90f, c)
                                scaleX = sc
                                scaleY = sc
                            }
                    )
                    BasicText(
                        text = "Explorar",
                        style = TextStyle(
                            color = tabLayerColor,
                            fontSize = 10.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer {
                            val c = collapsedFraction
                            alpha = (1f - c * 2.15f).coerceIn(0f, 1f)
                            translationY = lerp(13.5f.dp.toPx(), 6f.dp.toPx(), c)
                            val sc = lerp(1f, 0.80f, c)
                            scaleX = sc
                            scaleY = sc
                        }
                    )
                }

                // Tab 2: Ajustes
                LiquidBottomTab(onClick = { onSelectTab("profile") }) {
                    Icon(
                        imageVector = if (selectedTabIndex == 2) androidx.compose.material.icons.Icons.Default.Person else androidx.compose.material.icons.Icons.Outlined.PersonOutline,
                        contentDescription = "Perfil",
                        tint = tabLayerColor,
                        modifier = Modifier
                            .size(29.dp)
                            .graphicsLayer {
                                val c = collapsedFraction
                                translationY = lerp(-7.5f.dp.toPx(), 0f, c)
                                val sc = lerp(1f, 0.90f, c)
                                scaleX = sc
                                scaleY = sc
                            }
                    )
                    BasicText(
                        text = "Perfil",
                        style = TextStyle(
                            color = tabLayerColor,
                            fontSize = 10.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer {
                            val c = collapsedFraction
                            alpha = (1f - c * 2.15f).coerceIn(0f, 1f)
                            translationY = lerp(13.5f.dp.toPx(), 6f.dp.toPx(), c)
                            val sc = lerp(1f, 0.80f, c)
                            scaleX = sc
                            scaleY = sc
                        }
                    )
                }
            }

            // Botão Circular da Lupa — Animação Liquid Glass idêntica ao iOS 26
            val searchAnimationScope = rememberCoroutineScope()
            var isSearchPressed by remember { mutableStateOf(false) }
            var handledByPointer by remember { mutableStateOf(false) }
            val searchScaleAnim = remember { Animatable(1f) }
            val searchGlassProgressAnim = remember { Animatable(0f) }

            val searchReduceMotion = com.example.ui.theme.rememberReducedMotion()
            val searchInteractiveHighlight = remember(searchAnimationScope, searchReduceMotion) {
                com.kyant.backdrop.catalog.utils.InteractiveHighlight(
                    animationScope = searchAnimationScope,
                    reduceMotion = searchReduceMotion
                )
            }

            // Caso a aba "search" seja acionada por atalho externo (ex.: botão Buscar na tela)
            var wasSearchSelected by remember { mutableStateOf(isSearchSelected) }
            LaunchedEffect(isSearchSelected, motion.reduced) {
                if (motion.reduced) {
                    searchScaleAnim.snapTo(1f)
                    searchGlassProgressAnim.snapTo(0f)
                } else if (isSearchSelected && !wasSearchSelected && !handledByPointer) {
                    searchAnimationScope.launch {
                        searchGlassProgressAnim.animateTo(1f, motion.tween(55))
                        searchGlassProgressAnim.animateTo(0f, motion.spring(dampingRatio = 0.85f, stiffness = 350f))
                    }
                    searchAnimationScope.launch {
                        searchScaleAnim.animateTo(1.15f, motion.tween(55))
                        searchScaleAnim.animateTo(1f, motion.spring(dampingRatio = 0.48f, stiffness = 380f))
                    }
                }
                handledByPointer = false
                wasSearchSelected = isSearchSelected
            }

            // No press-down (frames 24-25), o ícone escurece/reduz opacidade para 0.22f; no release (frame 26), volta a 1f já azul
            val searchIconAlpha by animateFloatAsState(
                targetValue = if (isSearchPressed && !isSearchSelected) 0.22f else 1f,
                animationSpec = motion.tween(durationMillis = if (isSearchPressed) 65 else 50),
                label = "SearchIconAlpha"
            )

            val currentOnSelectTab by rememberUpdatedState(onSelectTab)

            Box(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val size = lerp(64.dp, 54.dp, collapsedFraction).roundToPx()
                        val width = constraints.constrainWidth(size)
                        val height = constraints.constrainHeight(size)
                        val child = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(width, height))
                        layout(width, height) { child.placeRelative(0, 0) }
                    }
                    .drawBackdrop(
                        backdrop = mainBackdrop,
                        shape = { ContinuousCapsule },
                        highlight = {
                            val p = searchGlassProgressAnim.value
                            adaptiveGlassHighlight(
                                isLight = isLightTheme,
                                alpha = lerp(baseHighlightAlpha, 0.90f, p)
                            )
                        },
                        shadow = {
                            val p = searchGlassProgressAnim.value
                            if (p > 0.01f) {
                                com.kyant.backdrop.shadow.Shadow(
                                    radius = 14.dp * p,
                                    color = Color.Black.copy(alpha = (if (isLightTheme) 0.14f else 0.32f) * p)
                                )
                            } else {
                                null
                            }
                        },
                        innerShadow = {
                            val p = searchGlassProgressAnim.value
                            if (p > 0.01f) {
                                com.kyant.backdrop.shadow.InnerShadow(
                                    radius = 8.dp * p,
                                    alpha = 0.65f * p
                                )
                            } else {
                                null
                            }
                        },
                        effects = {
                            val p = searchGlassProgressAnim.value
                            appleGlassColorControls(
                                isLight = isLightTheme,
                                isFrosted = settings.glassVariant == "frosted",
                                reduceTransparency = settings.reduceTransparency
                            )
                            blur(effectiveGlassBlur.toPx())
                            if (effectiveGlassRefraction > 0f) {
                                lens(
                                    refractionHeight = (24f.dp.toPx() + 8f.dp.toPx() * p) * effectiveGlassRefraction,
                                    refractionAmount = (30f.dp.toPx() + 12f.dp.toPx() * p) * effectiveGlassRefraction,
                                    depthEffect = configuredDepthEffect,
                                    chromaticAberration = configuredChromaticAberration
                                )
                            }
                        },
                        layerBlock = {
                            val sc = searchScaleAnim.value
                            scaleX = sc
                            scaleY = sc
                        },
                        onDrawSurface = {
                            val p = searchGlassProgressAnim.value
                            drawRect(glassContainerColor)
                            if (p > 0.01f) {
                                drawRect(
                                    color = if (isLightTheme) Color.White.copy(alpha = 0.12f * p)
                                    else Color.White.copy(alpha = 0.08f * p)
                                )
                            }
                        }
                    )
                    .then(searchInteractiveHighlight.modifier)
                    .then(searchInteractiveHighlight.gestureModifier)
                    .semantics(mergeDescendants = true) {
                        role = Role.Tab
                        selected = isSearchSelected
                        onClick("Buscar") { currentOnSelectTab("search"); true }
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            isSearchPressed = true
                            if (!searchReduceMotion()) searchAnimationScope.launch {
                                searchGlassProgressAnim.animateTo(
                                    1f,
                                    motion.spring(dampingRatio = 0.9f, stiffness = 700f)
                                )
                            }
                            if (!searchReduceMotion()) searchAnimationScope.launch {
                                searchScaleAnim.animateTo(
                                    1.15f,
                                    motion.spring(dampingRatio = 0.75f, stiffness = 550f)
                                )
                            }

                            var releasedInside = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (!change.pressed) {
                                    releasedInside = change.position.x in 0f..size.width.toFloat() &&
                                        change.position.y in 0f..size.height.toFloat()
                                    break
                                }
                            }

                            isSearchPressed = false
                            if (releasedInside) {
                                handledByPointer = true
                                currentOnSelectTab("search")
                            }
                            if (searchReduceMotion()) {
                                return@awaitEachGesture
                            }
                            if (releasedInside) {
                                searchAnimationScope.launch {
                                    if (searchScaleAnim.value < 1.13f) {
                                        searchScaleAnim.animateTo(1.15f, motion.tween(50))
                                    }
                                    searchScaleAnim.animateTo(
                                        1f,
                                        motion.spring(dampingRatio = 0.48f, stiffness = 380f)
                                    )
                                }
                                searchAnimationScope.launch {
                                    if (searchGlassProgressAnim.value < 0.85f) {
                                        searchGlassProgressAnim.animateTo(1f, motion.tween(50))
                                    }
                                    searchGlassProgressAnim.animateTo(
                                        0f,
                                        motion.spring(dampingRatio = 0.85f, stiffness = 340f)
                                    )
                                }
                            } else {
                                searchAnimationScope.launch {
                                    searchScaleAnim.animateTo(
                                        1f,
                                        motion.spring(dampingRatio = 0.65f, stiffness = 400f)
                                    )
                                }
                                searchAnimationScope.launch {
                                    searchGlassProgressAnim.animateTo(
                                        0f,
                                        motion.spring(dampingRatio = 0.85f, stiffness = 400f)
                                    )
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .graphicsLayer {
                            val sc = searchScaleAnim.value
                            scaleX = sc
                            scaleY = sc
                            alpha = searchIconAlpha
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = LucideIcons.Search,
                        contentDescription = "Buscar",
                        tint = if (isSearchSelected) effectiveAccentColor else tabContentColor,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    }
}

/**
 * Extrai a cor vibrante dominante diretamente do bitmap da capa da HQ (ignorando sombras pretas e textos brancos),
 * garantindo que capas vermelhas (ex.: Batman: Ano Um), amarelas (Watchmen), etc. iluminem o fundo com sua cor real.
 */
private suspend fun extractVibrantCoverColor(
    bitmap: android.graphics.Bitmap,
    dispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default
): Color? = com.example.ui.components.AmbientImageProcessor.calculateAverageCoverColor(bitmap, dispatcher)

@Preview(name = "Quadrinheiro App Preview", showBackground = true, showSystemUi = true)
@Composable
fun QuadrinheiroAppPreview() {
    QuadrinheiroApp()
}

@Composable
private fun SessionTransitionScreen(message: String) {
    val motion by androidx.compose.runtime.rememberUpdatedState(com.example.ui.theme.LocalAppMotion.current)
    val themeColors = LocalIOS27Theme.current
    val visibleState = remember {
        androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColors.bgPrimary),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(visibleState = visibleState, enter = fadeIn(motion.tween(300))) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                com.example.ui.components.IOSLoadingIndicator(
                    color = themeColors.textSecondary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = message,
                    color = themeColors.textSecondary,
                    fontSize = 14.sp,
                    fontFamily = PlusJakartaSansFamily
                )
            }
        }
    }
}

// IOS_SESSION_INDICATOR_V2
