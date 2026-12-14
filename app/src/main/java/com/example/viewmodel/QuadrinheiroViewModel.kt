package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import android.content.Context
import kotlinx.coroutines.flow.asSharedFlow
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.LauncherAppearance
import com.example.data.CloudAuthUser
import com.example.data.CuratedCatalog
import com.example.data.MultiApiSearchEngine
import com.example.data.PortugueseComicTranslator
import com.example.data.QuadrinheiroAuthManager
import com.example.data.QuadrinheiroCloudRepository
import com.example.data.QuadrinheiroSyncWorker
import com.example.data.SafeStorage
import com.example.data.SeriesSequenceEngine
import com.example.widget.QuadrinheiroWidgetIntents
import com.example.widget.QuadrinheiroWidgetStateBus
import com.example.widget.QuadrinheiroWidgetsSync
import com.google.firebase.firestore.DocumentSnapshot
import com.example.model.ApiDiagnosticsReport
import com.example.model.AppSettings
import com.example.model.AuthFeedbackBanner
import com.example.model.AuthFeedbackType
import com.example.model.AuthMode
import com.example.model.AuthScreenUiState
import com.example.model.AuthUiState
import com.example.model.ComicEntry
import com.example.model.ReaderProfile
import com.example.model.ReadingStatus
import com.example.model.UserProfile
import com.example.model.UsernameAvailabilityStatus
import com.example.model.UsernameValidator
import com.example.model.UsernameVerificationState
import com.example.ui.components.SocialShareCardType
import com.example.ui.components.SocialShareRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@androidx.compose.runtime.Immutable
data class ToastNotice(
    val id: Long,
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

@androidx.compose.runtime.Immutable
data class ManualComicForm(
    val title: String = "",
    val authors: String = "",
    val publisher: String = "",
    val genre: String = "DC / Vertigo",
    val format: String = "Encadernado (TPB)",
    val releaseYear: Int = 2026,
    val pageCount: Int = 160,
    val coverUrl: String = "",
    val status: ReadingStatus = ReadingStatus.READ,
    val rating: Float = 0f,
    val tags: List<String> = emptyList(),
    val review: String = ""
)

class QuadrinheiroViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val storage = SafeStorage(appContext)
    private val searchEngine by lazy(LazyThreadSafetyMode.PUBLICATION) { MultiApiSearchEngine() }
    private val authManager = QuadrinheiroAuthManager(appContext, storage)
    private val cloudRepo: QuadrinheiroCloudRepository? by lazy {
        runCatching { QuadrinheiroCloudRepository(appContext) }.getOrNull()
    }
    private val initial = storage.loadState()

    // Estado de Autenticação inicializado de forma SÍNCRONA no boot (Zero Flash de Tela)
    private val _authUiState = MutableStateFlow<AuthUiState>(authManager.getInitialAuthUiState())
    val authUiState: StateFlow<AuthUiState> = _authUiState.asStateFlow()

    private val _currentUserProfile = MutableStateFlow<UserProfile?>(
        authManager.getInitialUserProfile(initial.profile.name)
    )
    val currentUserProfile: StateFlow<UserProfile?> = _currentUserProfile.asStateFlow()

    private val _isAuthLoading = MutableStateFlow(false)
    val isAuthLoading: StateFlow<Boolean> = _isAuthLoading.asStateFlow()

    private val _isLoggingOut = MutableStateFlow(false)
    val isLoggingOut: StateFlow<Boolean> = _isLoggingOut.asStateFlow()

    private val _isEnteringApp = MutableStateFlow(false)
    val isEnteringApp: StateFlow<Boolean> = _isEnteringApp.asStateFlow()

    // Pair(mensagemPtBr, isError)
    private val _authFeedback = MutableStateFlow<Pair<String, Boolean>?>(null)
    val authFeedback: StateFlow<Pair<String, Boolean>?> = _authFeedback.asStateFlow()

    // Permite que um usuário no Modo Convidado abra a AuthScreen pela tela de Ajustes para vincular/criar conta
    private val _showAuthModalFromSettings = MutableStateFlow(false)
    val showAuthModalFromSettings: StateFlow<Boolean> = _showAuthModalFromSettings.asStateFlow()

    private val _authModalInitialMode = MutableStateFlow(AuthMode.LOGIN)
    val authModalInitialMode: StateFlow<AuthMode> = _authModalInitialMode.asStateFlow()

    // Estado consolidado da tela de Autenticação para consumo declarativo em peça única
    val authScreenUiState: StateFlow<AuthScreenUiState> = combine(
        _authUiState,
        _currentUserProfile,
        _isAuthLoading,
        _authFeedback,
        combine(_showAuthModalFromSettings, _authModalInitialMode) { show, mode -> show to mode }
    ) { session, profile, loading, feedback, (showModal, modalMode) ->
        AuthScreenUiState(
            sessionState = session,
            userProfile = profile,
            isLoading = loading,
            banner = feedback?.let { (msg, isErr) ->
                AuthFeedbackBanner(
                    message = msg,
                    type = if (isErr) AuthFeedbackType.ERROR else AuthFeedbackType.SUCCESS
                )
            },
            showLinkModalFromSettings = showModal,
            modalInitialMode = modalMode
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AuthScreenUiState(
            sessionState = _authUiState.value,
            userProfile = _currentUserProfile.value,
            isLoading = false,
            banner = null,
            showLinkModalFromSettings = false,
            modalInitialMode = AuthMode.LOGIN
        )
    )

    // Cloud Authentication & Firestore Sync state
    private val _cloudUser = MutableStateFlow<CloudAuthUser?>(
        _currentUserProfile.value?.takeIf { !it.isGuest && it.provider == "google" }?.let {
            CloudAuthUser(
                uid = it.uid,
                displayName = it.displayName,
                email = it.email,
                photoUrl = it.photoUrl
            )
        }
    )
    val cloudUser: StateFlow<CloudAuthUser?> = _cloudUser.asStateFlow()

    private val _isSyncingCloud = MutableStateFlow(false)
    val isSyncingCloud: StateFlow<Boolean> = _isSyncingCloud.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    private val _isInitialBootAndSyncReady = MutableStateFlow(false)
    val isInitialBootAndSyncReady: StateFlow<Boolean> = _isInitialBootAndSyncReady.asStateFlow()

    @Volatile private var authSessionGeneration: Long = 0L
    private data class SessionStamp(val owner: String, val generation: Long)
    private fun captureSession() = SessionStamp(activeOwnerUid(), authSessionGeneration)
    private fun isCurrent(session: SessionStamp) =
        session.generation == authSessionGeneration && session.owner == activeOwnerUid()

    private var libraryPageJob: Job? = null
    private fun invalidateLibraryPagination() {
        libraryPageJob?.cancel()
        libraryPageJob = null
        lastComicsPageSnapshot = null
        _isLoadingMoreComics.value = false
        _hasMoreCloudComics.value = false
    }

    private fun advanceSession() {
        authSessionGeneration++
        lastPushedProfileSignature = ""
        _lastSyncError.value = null
        searchJob?.cancel()
        sequenceJob?.cancel()
        _remoteResults.value = emptyList()
        _onlineSequencePool.value = emptyList()
        _isSearchingApi.value = false
        invalidateLibraryPagination()
        recommendationJob?.cancel()
        activeRecommendationRequest = null
        _exploreRecommendationState.value = ExploreRecommendationUiState()
    }
    private val _isLocalRestoreComplete = MutableStateFlow(false)
    val isLocalRestoreComplete: StateFlow<Boolean> = _isLocalRestoreComplete.asStateFlow()

    // Estado centralizado e persistente da seção "Para você" do Explorar (coordenado fora da UI)
    data class ExploreRecommendationUiState(
        val ownerUid: String = "",
        val recommendations: List<com.example.data.RecommendedComic> = emptyList(),
        val tasteFingerprint: String = "",
        val favoriteUniverse: String = "",
        val isRefreshing: Boolean = false,
        val isLegacyProvisional: Boolean = false,
        val hasComputed: Boolean = false,
        val coverage: MultiApiSearchEngine.SearchCoverage? = null
    )

    private val _exploreRecommendationState = MutableStateFlow(ExploreRecommendationUiState())
    val exploreRecommendationState: StateFlow<ExploreRecommendationUiState> = _exploreRecommendationState.asStateFlow()
    private var recommendationJob: Job? = null
    private var restoredRecommendationSession: SessionStamp? = null
    private var restoringRecommendationSession: SessionStamp? = null
    val curation: com.example.data.CurationController = com.example.data.CurationController(appContext, viewModelScope, ::curationOwnerUid, onFeedbackChanged = {
        val feedback = curationFeedback()
        _exploreRecommendationState.value = _exploreRecommendationState.value.copy(
            recommendations = _exploreRecommendationState.value.recommendations.filterNot { feedback.hides(it.comic) })
        triggerRecommendationRefreshIfNeeded()
    }, isLocalOwner = { uid ->
        uid=="guest_local" || (_cloudUser.value==null && _currentUserProfile.value?.let {
            !it.isGuest && it.provider=="email" && it.uid==uid
        }==true)
    })
    private fun curationFeedback(): com.example.data.RecommendationFeedback = curation.state.value.takeIf { it.owner==activeOwnerUid() }?.feedback
        ?: com.example.data.RecommendationFeedback()

    private var cloudProfileJob: Job? = null
    private var cloudComicsJob: Job? = null

    // 'home' | 'shelf' | 'diary' | 'settings' | 'search'
    // SavedStateHandle preserves tab & sub-page when minimizing/backgrounding, resetting to 'home' only if the app is closed.
    private val _activeTab = MutableStateFlow("home")
    val activeTab: StateFlow<String> = _activeTab.asStateFlow()

    // Memoriza o último índice válido da cápsula (0..3)
    private val _lastCapsuleIndex = MutableStateFlow(0)
    val lastCapsuleIndex: StateFlow<Int> = _lastCapsuleIndex.asStateFlow()

    // Sidebar state (NavigationSplitView / sidebarAdaptable)
    private val _isSidebarOpen = MutableStateFlow(false)
    val isSidebarOpen: StateFlow<Boolean> = _isSidebarOpen.asStateFlow()

    // Sub-menus dentro de Ajustes (null = raiz)
    private val _settingsSubPage = MutableStateFlow<String?>(savedStateHandle.get<String>("settingsSubPage"))
    val settingsSubPage: StateFlow<String?> = _settingsSubPage.asStateFlow()

    private val _settingsParentPage = MutableStateFlow<String?>(savedStateHandle.get<String>("settingsParentPage"))
    val settingsParentPage: StateFlow<String?> = _settingsParentPage.asStateFlow()

    // Sub-rota dedicada do Painel de Estatísticas em tela cheia ("reading_stats")
    private val _isStatisticsOpen = MutableStateFlow(savedStateHandle.get<Boolean>("isStatisticsOpen") ?: false)
    val isStatisticsOpen: StateFlow<Boolean> = _isStatisticsOpen.asStateFlow()

    // Scroll memory map: routeKey -> Pair(firstVisibleItemIndex, firstVisibleItemScrollOffset)
    val scrollMemory = mutableMapOf<String, Pair<Int, Int>>()

    private val _comics = MutableStateFlow(initial.comics)
    val comics: StateFlow<List<ComicEntry>> = _comics.asStateFlow()

    private val _hasMoreCloudComics = MutableStateFlow(false)
    val hasMoreCloudComics: StateFlow<Boolean> = _hasMoreCloudComics.asStateFlow()

    private val _isLoadingMoreComics = MutableStateFlow(false)
    val isLoadingMoreComics: StateFlow<Boolean> = _isLoadingMoreComics.asStateFlow()

    private var lastComicsPageSnapshot: DocumentSnapshot? = null

    private val _profile = MutableStateFlow(initial.profile)
    val profile: StateFlow<ReaderProfile> = _profile.asStateFlow()

    private val _appSettings = MutableStateFlow(initial.settings)
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()


    private val _usernameVerification = MutableStateFlow(
        UsernameVerificationState(
            inputHandle = UsernameValidator.formatDisplayHandle(initial.profile.handle),
            normalizedHandle = UsernameValidator.normalizeHandleKey(initial.profile.handle),
            status = UsernameAvailabilityStatus.IDLE,
            message = ""
        )
    )
    val usernameVerification: StateFlow<UsernameVerificationState> = _usernameVerification.asStateFlow()
    private var handleCheckJob: Job? = null
    private var persistJob: Job? = null
    private val persistRevision = java.util.concurrent.atomic.AtomicLong()
    private val pendingCoverPrefetches = mutableListOf<coil.request.Disposable>()
    private var coverPrefetchStopped = false
    private var cloudProfileSaveJob: Job? = null

    // Shelf (Biblioteca) states: "shelf" (Estante inicial) vs "diary" (Diário)
    private val _shelfSection = MutableStateFlow(savedStateHandle.get<String>("shelfSection") ?: "shelf")
    val shelfSection: StateFlow<String> = _shelfSection.asStateFlow()

    // Trigger para animação suave de rolagem até o topo ao clicar novamente no ícone da aba ativa na raiz
    private val _scrollToTopTrigger = MutableStateFlow(0L)
    val scrollToTopTrigger: StateFlow<Long> = _scrollToTopTrigger.asStateFlow()
    private val _exploreReselectEvents = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity=1)
    val exploreReselectEvents = _exploreReselectEvents.asSharedFlow()

    // Trigger para focar e abrir a caixa de pesquisa ao clicar no ícone Buscar já estando no topo da aba Buscar
    private val _searchFocusTrigger = MutableStateFlow(0L)
    val searchFocusTrigger: StateFlow<Long> = _searchFocusTrigger.asStateFlow()

    private val _shelfStatus = MutableStateFlow(savedStateHandle.get<String>("shelfStatus") ?: "ALL")
    val shelfStatus: StateFlow<String> = _shelfStatus.asStateFlow()

    private val _shelfGenre = MutableStateFlow(savedStateHandle.get<String>("shelfGenre") ?: "Todos")
    val shelfGenre: StateFlow<String> = _shelfGenre.asStateFlow()

    private val _shelfLayout = MutableStateFlow(
        savedStateHandle.get<String>("shelfLayout") ?: initial.settings.shelfLayout.ifBlank { "grid" }
    )
    val shelfLayout: StateFlow<String> = _shelfLayout.asStateFlow()

    private val _shelfSort = MutableStateFlow(initial.settings.defaultShelfSort)
    val shelfSort: StateFlow<String> = _shelfSort.asStateFlow()

    private val _shelfFilterQuery = MutableStateFlow("")
    val shelfFilterQuery: StateFlow<String> = _shelfFilterQuery.asStateFlow()

    // Search states
    private val _searchQuery = MutableStateFlow(savedStateHandle.get<String>("searchQuery") ?: "")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _remoteResults = MutableStateFlow<List<ComicEntry>>(emptyList())
    val remoteResults: StateFlow<List<ComicEntry>> = _remoteResults.asStateFlow()

    private val _isSearchingApi = MutableStateFlow(false)
    val isSearchingApi: StateFlow<Boolean> = _isSearchingApi.asStateFlow()
    private val _searchUnavailable = MutableStateFlow(false)
    val searchUnavailable: StateFlow<Boolean> = _searchUnavailable.asStateFlow()
    private var activeSearchTerm = ""

    private val _searchSourceFilter = MutableStateFlow("ALL") // "ALL" | "ONLINE" | "LOCAL"
    val searchSourceFilter: StateFlow<String> = _searchSourceFilter.asStateFlow()

    // API Diagnostics
    private val _apiDiagnostics = MutableStateFlow<ApiDiagnosticsReport?>(null)
    val apiDiagnostics: StateFlow<ApiDiagnosticsReport?> = _apiDiagnostics.asStateFlow()

    private val _isTestingApis = MutableStateFlow(false)
    val isTestingApis: StateFlow<Boolean> = _isTestingApis.asStateFlow()

    // Modals (Half Sheet Inset -> Full Sheet Opaque)
    private val _selectedComic = MutableStateFlow<ComicEntry?>(null)
    val selectedComic: StateFlow<ComicEntry?> = _selectedComic.asStateFlow()

    // Modal de Informações e Sinopse (ao clicar em uma HQ na aba Buscar)
    private val _infoModalComic = MutableStateFlow<ComicEntry?>(null)
    val infoModalComic: StateFlow<ComicEntry?> = _infoModalComic.asStateFlow()

    // Contexto opcional quando a HQ é aberta a partir da prateleira "Para você" (recomendações)
    private val _activeRecommendationContext = MutableStateFlow<com.example.data.RecommendedComic?>(null)
    val activeRecommendationContext: StateFlow<com.example.data.RecommendedComic?> = _activeRecommendationContext.asStateFlow()

    // Modal de Exportação e Compartilhamento Social (Cards Estilo Apple)
    private val _socialShareRequest = MutableStateFlow<SocialShareRequest?>(null)
    val socialShareRequest: StateFlow<SocialShareRequest?> = _socialShareRequest.asStateFlow()

    private val _showManualModal = MutableStateFlow(false)
    val showManualModal: StateFlow<Boolean> = _showManualModal.asStateFlow()

    private val _isSheetExpanded = MutableStateFlow(false)
    val isSheetExpanded: StateFlow<Boolean> = _isSheetExpanded.asStateFlow()

    private val _manualForm = MutableStateFlow(ManualComicForm())
    val manualForm: StateFlow<ManualComicForm> = _manualForm.asStateFlow()

    // Active reading comic ID for the bottom accessory bar (when >1 comic is READING)
    private val _activeReadingComicId = MutableStateFlow<String?>(
        initial.profile.activeReadingComicId.takeIf { it.isNotBlank() }
            ?: savedStateHandle.get<String>("activeReadingComicId")
    )
    val activeReadingComicId: StateFlow<String?> = _activeReadingComicId.asStateFlow()

    private val _toast = MutableStateFlow<ToastNotice?>(null)
    val toast: StateFlow<ToastNotice?> = _toast.asStateFlow()

    private val _onlineSequencePool = MutableStateFlow<List<ComicEntry>>(emptyList())
    val onlineSequencePool: StateFlow<List<ComicEntry>> = _onlineSequencePool.asStateFlow()

    private var searchJob: Job? = null
    private var sequenceJob: Job? = null
    private var toastJob: Job? = null

    fun selectActiveReadingComic(id: String) {
        if (id.isBlank()) return
        _activeReadingComicId.value = id
        savedStateHandle["activeReadingComicId"] = id
        if (_profile.value.activeReadingComicId != id) {
            updateProfile { it.copy(activeReadingComicId = id) }
        } else {
            persistAll()
        }
    }

    fun cycleActiveReadingComic(delta: Int = 1) {
        val readingList = _comics.value.filter { it.status == ReadingStatus.READING }
        if (readingList.size <= 1) return
        val currentIdx = readingList.indexOfFirst {
            it.id == _activeReadingComicId.value ||
                (it.externalId.isNotBlank() && it.externalId == _activeReadingComicId.value)
        }.let { if (it < 0) 0 else it }
        val nextIdx = (currentIdx + delta + readingList.size) % readingList.size
        val nextId = readingList[nextIdx].id
        _activeReadingComicId.value = nextId
        savedStateHandle["activeReadingComicId"] = nextId
        updateProfile { it.copy(activeReadingComicId = nextId) }
    }

    init {
        observeRecommendationConnectivity()
        viewModelScope.launch {
            combine(_currentUserProfile,_cloudUser,_authUiState) { _,_,_->curationOwnerUid() }.collect { curation.activate() }
        }
        com.example.data.LibraryDiskCacheRegistry.registerUrls(
            initial.comics.map { it.coverUrl } + listOfNotNull(initial.profile.avatarUrl, initial.settings.profileBannerUrl)
        )
        viewModelScope.launch {
            _comics.collect { list ->
                com.example.data.LibraryDiskCacheRegistry.registerUrls(list.map { it.coverUrl })
            }
        }
        viewModelScope.launch {
            _profile.collect { p ->
                com.example.data.LibraryDiskCacheRegistry.registerUrls(listOfNotNull(p.avatarUrl))
                if (p.avatarUrl.startsWith("data:image")) {
                    withContext(Dispatchers.Default) {
                        com.example.ui.components.ProfileBitmapMemoryCache.prewarmAll(listOf(p.avatarUrl))
                    }
                }
            }
        }
        viewModelScope.launch {
            _appSettings.collect { s ->
                com.example.data.LibraryDiskCacheRegistry.registerUrls(listOfNotNull(s.profileBannerUrl))
                withContext(Dispatchers.Default) {
                    com.example.ui.components.ProfileBitmapMemoryCache.prewarmAll(
                        listOf(s.profileBannerUrl) + s.profileShowcaseDetails.values
                    )
                }
            }
        }

        PortugueseComicTranslator.onTranslationPersisted = { translatedComic ->
            persistTranslatedComic(translatedComic)
        }

        viewModelScope.launch {
            QuadrinheiroWidgetStateBus.externalUpdates.collectLatest {
                val session = captureSession()
                val refreshed = withContext(Dispatchers.IO) { storage.loadAccountState(session.owner) } ?: return@collectLatest
                if (!isCurrent(session)) return@collectLatest
                val persistedById = refreshed.comics.associateBy { it.id }
                _comics.value = _comics.value.map { current ->
                    persistedById[current.id]?.takeIf { it.updatedAt >= current.updatedAt } ?: current
                }
                if (_profile.value.updatedAt == refreshed.profile.updatedAt && !refreshed.profile.isDirty) {
                    _profile.value = _profile.value.copy(isDirty = false)
                }
                _lastSyncError.value = storage.getItem("sync_error_${session.owner}")
                triggerRecommendationRefreshIfNeeded()
            }
        }
        // Hidratação local assíncrona de recomendações no boot (fora da Main Thread, sem aguardar sync remoto)
        viewModelScope.launch(Dispatchers.IO) {
            _isLocalRestoreComplete.value = true
            hydrateRecommendationsForActiveAccountAsync()
        }

        viewModelScope.launch {
            withContext(Dispatchers.IO) { com.example.data.ModernCatalog.restoreFromDiskCache(storage) }
            delay(600)
            // Se houver itens sujos pendentes de sessão offline anterior e não estiver em modo convidado, agenda o WorkManager
            val repo = cloudRepo
            if (repo == null) {
                _isInitialBootAndSyncReady.value = true
            } else {
                val activeFbUser = repo.currentAuthUser()
                val initialSession = storage.loadAuthSession()
                if (activeFbUser != null &&
                    !_isLoggingOut.value &&
                    !storage.isGuestMode() &&
                    initialSession != null &&
                    !initialSession.isGuest &&
                    initialSession.uid == activeFbUser.uid
                ) {
                    _cloudUser.value = activeFbUser
                    val syncedProfile = UserProfile(
                        uid = activeFbUser.uid,
                        displayName = _profile.value.name.ifBlank { activeFbUser.displayName ?: "Leitor" },
                        email = activeFbUser.email,
                        photoUrl = _profile.value.avatarUrl.ifBlank { activeFbUser.photoUrl.orEmpty() }.ifBlank { null },
                        isGuest = false,
                        provider = "google"
                    )
                    storage.saveAuthSession(syncedProfile)
                    _currentUserProfile.value = syncedProfile
                    _authUiState.value = AuthUiState.Authenticated
                } else {
                    _isInitialBootAndSyncReady.value = true
                }
                repo.observeAuthState().collectLatest { user ->
                    if (_isLoggingOut.value) return@collectLatest
                    val existingSession = storage.loadAuthSession()
                    val isValidAuthenticatedUser = user != null &&
                        !storage.isGuestMode() &&
                        _authUiState.value != AuthUiState.Guest &&
                        existingSession != null &&
                        !existingSession.isGuest &&
                        existingSession.uid == user.uid

                    if (isValidAuthenticatedUser && user != null) {
                        if (_cloudUser.value?.uid != user.uid) advanceSession()
                        _cloudUser.value = user
                        val syncedProfile = UserProfile(
                            uid = user.uid,
                            displayName = _profile.value.name.ifBlank { user.displayName ?: "Leitor" },
                            email = user.email,
                            photoUrl = _profile.value.avatarUrl.ifBlank { user.photoUrl.orEmpty() }.ifBlank { null },
                            isGuest = false,
                            provider = "google"
                        )
                        storage.saveAuthSession(syncedProfile)
                        _currentUserProfile.value = syncedProfile
                        _authUiState.value = AuthUiState.Authenticated
                        startOrStopCloudListeners(user)
                    } else {
                        if (_cloudUser.value != null) advanceSession()
                        _cloudUser.value = null
                        startOrStopCloudListeners(null)
                        _isInitialBootAndSyncReady.value = true
                    }
                }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            // Let the first frame and SurfaceSyncGroup complete without CPU/IO contention
            delay(1200)

            // Auto-heal any existing user comics that still have missing or slow OpenLibrary cover URLs
            // INDEXED_CATALOG_HEALING_V15: build lookup tables once, not one catalog scan per HQ.
            val healingSession = captureSession()
            val healingComics = _comics.value
            val catalogIndex = com.example.data.CatalogMatchIndex(CuratedCatalog.curatedComicsCatalog)
            var updatedAny = false
            val healedList = healingComics.map { comic ->
                val isCurated = comic.id.startsWith("cat-") || comic.id.startsWith("init-") || comic.externalId.startsWith("cat-")
                val catalogHit = catalogIndex.findMatch(comic)
                val needsCoverUpdate = comic.coverUrl.isBlank() ||
                    comic.coverUrl.contains("covers.openlibrary.org") ||
                    (catalogHit != null && isCurated && comic.coverUrl != catalogHit.coverUrl) ||
                    comic.coverUrl.contains("BMY1_cover.jpg") ||
                    comic.coverUrl.contains("BMDKR_cover.jpg")

                val withCover = if (needsCoverUpdate && catalogHit != null) {
                    updatedAny = true
                    comic.copy(coverUrl = catalogHit.coverUrl)
                } else {
                    comic
                }
                val localized = PortugueseComicTranslator.localizeComicMetadataOnly(withCover)
                if (localized != withCover) {
                    updatedAny = true
                }
                localized
            }.toMutableList()

            // Ensure starter collection includes Matt Fraction's Batman #1 & #2 sequence if user has the starter set
            if (healedList.any { it.id == "init-watchmen" } && healedList.none { it.id == "init-batman-fraction-1" }) {
                val starterBatman = CuratedCatalog.initialUserCollection.filter {
                    it.id == "init-batman-fraction-1" || it.id == "init-batman-fraction-2"
                }
                if (starterBatman.isNotEmpty()) {
                    healedList.addAll(0, starterBatman)
                    updatedAny = true
                }
            }

            withContext(Dispatchers.Main.immediate) {
                if (updatedAny && isCurrent(healingSession) && _comics.value === healingComics) {
                    _comics.value = healedList
                    persistAll(healingSession.owner)
                }
            }

            // Aguarda conclusão da inicialização crítica, restauração de login/estado e sincronização inicial
            kotlinx.coroutines.withTimeoutOrNull(4_500L) {
                _isInitialBootAndSyncReady.collect { ready ->
                    if (ready) throw kotlinx.coroutines.CancellationException("BOOT_SYNC_READY")
                }
            }

            if (_searchQuery.value.isNotBlank()) {
                triggerOnlineSearchIfNeeded()
            }
        }
    }

    private fun markProfileCleanInMemoryAndStorage(syncedAtMillis: Long, ownerUid: String) {
        if (activeOwnerUid() != ownerUid) { storage.markProfileSynced(syncedAtMillis, ownerUid); return }
        val cur = _profile.value
        if (cur.isDirty && cur.updatedAt == syncedAtMillis) {
            _profile.value = cur.copy(
                isDirty = false,
                updatedAt = if (cur.updatedAt > 0L) cur.updatedAt else syncedAtMillis
            )
        }
        storage.markProfileSynced(syncedAtMillis, ownerUid)
    }

    @Volatile
    private var lastPushedProfileSignature: String = ""
    private fun computeProfilePushSignature(uid: String, profile: ReaderProfile, settings: AppSettings): String {
        val cleanComics = settings.profileFavoriteComicIds.take(4)
        val cleanChars = settings.profileFavoriteCharacters.take(4)
        val cleanDetails = com.example.data.ProfileShowcase.sanitizeDetails(settings.profileShowcaseDetails, cleanComics, cleanChars)
        return listOf(
            uid,
            profile.name,
            profile.handle,
            profile.bio,
            profile.favoriteUniverse,
            profile.avatarUrl.hashCode(),
            profile.avatarPreset,
            profile.yearlyGoal,
            profile.dailyPagesGoal,
            profile.showGoalOnHome,
            profile.activeReadingComicId,
            settings.profileBannerUrl.hashCode(),
            settings.profileShowcaseUpdatedAt,
            cleanComics.hashCode(),
            cleanChars.hashCode(),
            cleanDetails.hashCode(),
            settings.themeId,
            settings.colorScheme,
            settings.glassLevel,
            settings.glassVariant,
            settings.edgeRefraction,
            settings.glassIntensity,
            settings.glassBlurIntensity,
            settings.enableLensRefraction,
            settings.enableChromaticAberration,
            settings.glassOpacity,
            settings.backgroundExtension,
            settings.showBottomAccessory,
            settings.showReadingNowBar,
            settings.showFloatingMenu,
            settings.minimizeTabBarOnScroll,
            settings.reduceTransparency,
            settings.increaseContrast,
            settings.boldText,
            settings.dynamicTypeScale,
            settings.reduceMotion,
            settings.onOffLabels,
            settings.shelfColumns,
            settings.showProgressOnCovers,
            settings.showRatingsOnGrid,
            settings.spine3dEffect,
            settings.defaultShelfSort,
            settings.shelfLayout,
            settings.defaultFormat,
            settings.searchLanguage,
            settings.searchProvider,
            settings.hdCovers,
            settings.aiRecommendationsEnabled,
            settings.spoilerProtection,
            settings.halfStarRatings,
            settings.allowRereads,
            settings.autoFillReadDate,
            settings.showPagesInDiary,
            settings.shareStarsMatchTheme,
            settings.settingsUpdatedAt,
            settings.launcherIconMode
        ).joinToString("|")
    }

    private fun startOrStopCloudListeners(user: CloudAuthUser?) {
        cloudProfileJob?.cancel()
        cloudComicsJob?.cancel()
        invalidateLibraryPagination()
        val repo = cloudRepo ?: return
        if (user == null || isCurrentSessionGuest()) return
        val session = captureSession()
        QuadrinheiroSyncWorker.enqueueDirtySync(appContext, user.uid)
        _lastSyncError.value = storage.getItem("sync_error_${user.uid}")

        cloudProfileJob = viewModelScope.launch {
            try {
                repo.observeUserProfile(user.uid)
                    .catch { }
                    .collectLatest { remoteProfile ->
                        try {
                            if (!isCurrent(session) || activeCloudUid() != user.uid) return@collectLatest
                            if (remoteProfile != null && (remoteProfile.ownerId == user.uid || remoteProfile.ownerId.isBlank())) {
                                val (resolvedProfile, shouldPushLocal) = QuadrinheiroCloudRepository.mergeLocalAndRemoteProfile(
                                    localProfile = _profile.value,
                                    remoteProfile = remoteProfile
                                )
                                val incomingSettings = remoteProfile.preferences?.toAppSettings()
                                val remoteSettings = incomingSettings?.let { com.example.data.ProfileShowcase.merge(_appSettings.value, it) }
                                val showcaseNeedsPush = incomingSettings != null &&
                                    remoteSettings != null &&
                                    com.example.data.ProfileShowcase.differs(remoteSettings, incomingSettings)
                                var changedAny = false
                                if (resolvedProfile != _profile.value) {
                                    _profile.value = resolvedProfile
                                    changedAny = true
                                }
                                if (resolvedProfile.activeReadingComicId.isNotBlank() &&
                                    _activeReadingComicId.value != resolvedProfile.activeReadingComicId
                                ) {
                                    _activeReadingComicId.value = resolvedProfile.activeReadingComicId
                                    withContext(Dispatchers.Main.immediate) {
                                        savedStateHandle["activeReadingComicId"] = resolvedProfile.activeReadingComicId
                                    }
                                    changedAny = true
                                }
                                val localSettingsUpdatedAt = _appSettings.value.settingsUpdatedAt
                                val remoteSettingsUpdatedAt = remoteSettings?.settingsUpdatedAt ?: 0L
                                val settingsNeedsPush = remoteSettings != null && localSettingsUpdatedAt > remoteSettingsUpdatedAt
                                val shouldApplyRemoteSettings = !shouldPushLocal && !settingsNeedsPush && remoteSettings != null && remoteSettings != _appSettings.value

                                if (shouldApplyRemoteSettings && remoteSettings != null) {
                                    _appSettings.value = remoteSettings
                                    val nextLayout = remoteSettings.shelfLayout.ifBlank { "grid" }
                                    if (_shelfLayout.value != nextLayout) {
                                        _shelfLayout.value = nextLayout
                                        withContext(Dispatchers.Main.immediate) {
                                            savedStateHandle["shelfLayout"] = nextLayout
                                        }
                                    }
                                    if (_shelfSort.value != remoteSettings.defaultShelfSort) {
                                        _shelfSort.value = remoteSettings.defaultShelfSort
                                    }
                                    runCatching {
                                        LauncherAppearance.setLauncherMode(appContext, remoteSettings.launcherIconMode, remoteSettings.themeId, remoteSettings.colorScheme)
                                    }
                                    changedAny = true
                                }
                                val normKey = UsernameValidator.normalizeHandleKey(resolvedProfile.handle)
                                if (UsernameValidator.isValidHandleKey(normKey)) {
                                    storage.reserveLocalHandle(normKey, user.uid)
                                    if (_usernameVerification.value.status == UsernameAvailabilityStatus.IDLE) {
                                        _usernameVerification.value = _usernameVerification.value.copy(
                                            inputHandle = UsernameValidator.formatDisplayHandle(resolvedProfile.handle),
                                            normalizedHandle = normKey
                                        )
                                    }
                                }
                                val curSession = _currentUserProfile.value
                                if (curSession != null && !curSession.isGuest && curSession.uid == user.uid) {
                                    val updatedSession = curSession.copy(
                                        displayName = resolvedProfile.name.ifBlank { curSession.displayName },
                                        photoUrl = resolvedProfile.avatarUrl.ifBlank { curSession.photoUrl.orEmpty() }.ifBlank { null }
                                    )
                                    if (updatedSession != curSession) {
                                        _currentUserProfile.value = updatedSession
                                        storage.saveAuthSession(updatedSession)
                                    }
                                }
                                if (changedAny) {
                                    persistAll(user.uid)
                                }
                                if (shouldPushLocal || showcaseNeedsPush || settingsNeedsPush) {
                                    val sig = computeProfilePushSignature(user.uid, resolvedProfile, _appSettings.value)
                                    if (sig != lastPushedProfileSignature) {
                                        lastPushedProfileSignature = sig
                                        runCatching { repo.saveUserProfile(user.uid, resolvedProfile, _appSettings.value, strictHandleReservation = false) }.onSuccess {
                                            markProfileCleanInMemoryAndStorage(resolvedProfile.updatedAt, user.uid)
                                        }.onFailure {
                                            lastPushedProfileSignature = ""
                                        }
                                    }
                                }
                            } else {
                                val localProf = _profile.value
                                val sig = computeProfilePushSignature(user.uid, localProf, _appSettings.value)
                                if (sig != lastPushedProfileSignature) {
                                    lastPushedProfileSignature = sig
                                    runCatching { repo.saveUserProfile(user.uid, localProf, _appSettings.value, strictHandleReservation = false) }.onSuccess {
                                        markProfileCleanInMemoryAndStorage(localProf.updatedAt, user.uid)
                                    }.onFailure {
                                        lastPushedProfileSignature = ""
                                    }
                                }
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (_: Throwable) {
                        }
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }

        cloudComicsJob = viewModelScope.launch {
            try {
                // 1. Carregamento imediato do CACHE LOCAL persistente do Firestore (0 leituras cobradas, 0 delay de rede)
                val cachedComics = try {
                    repo.fetchComicsFromCache(user.uid, limit = 100L)
                } catch (cancel: kotlinx.coroutines.CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    emptyList()
                }
                if (cachedComics.isNotEmpty() && isCurrent(session) && activeCloudUid() == user.uid) {
                    val (initialMerged, _) = QuadrinheiroCloudRepository.mergeLocalAndRemoteComics(
                        localComics = _comics.value,
                        remoteComics = storage.filterRemoteComics(user.uid, cachedComics.filter(com.example.data.CatalogEpoch::afterReset)),
                        isPartialRemoteWindow = cachedComics.size >= 100
                    )
                    if (initialMerged != _comics.value) {
                        _comics.value = initialMerged
                        storage.saveState(initialMerged, _profile.value, _appSettings.value, user.uid)
                    }
                }

                // 2. Busca imediata da primeira página do servidor e mescla no estado local
                val firstPage = repo.fetchComicsPage(user.uid, pageSize = 50L, preferCache = false).getOrNull()
                if (firstPage != null && isCurrent(session) && activeCloudUid() == user.uid) {
                    lastComicsPageSnapshot = firstPage.lastSnapshot
                    _hasMoreCloudComics.value = firstPage.hasMore
                    val pageComics = storage.filterRemoteComics(user.uid, firstPage.items.filter(com.example.data.CatalogEpoch::afterReset))
                    if (pageComics.isNotEmpty()) {
                        PortugueseComicTranslator.seedPersistedTranslations(
                            pageComics,
                            storage.loadTranslationCache()
                        )
                        val (mergedFirstPage, dirtyFromFirstPage) = QuadrinheiroCloudRepository.mergeLocalAndRemoteComics(
                            localComics = _comics.value,
                            remoteComics = pageComics,
                            isPartialRemoteWindow = firstPage.hasMore || firstPage.items.size >= 50
                        )
                        if (mergedFirstPage != _comics.value) {
                            _comics.value = mergedFirstPage
                            persistAll(user.uid)
                        }
                        if (dirtyFromFirstPage.isNotEmpty()) QuadrinheiroSyncWorker.enqueueDirtySync(appContext, user.uid)
                    }
                }
                if (!isCurrent(session)) return@launch
                _isInitialBootAndSyncReady.value = true

                // 3. Listener em tempo real com limite para os 100 quadrinhos mais recentes
                repo.observeUserComics(user.uid, limit = 100L)
                    .catch { }
                    .collectLatest { incomingComics ->
                        val remoteComics = storage.filterRemoteComics(user.uid, incomingComics.filter(com.example.data.CatalogEpoch::afterReset))
                        try {
                            if (!isCurrent(session) || activeCloudUid() != user.uid) return@collectLatest
                            if (remoteComics.isNotEmpty()) {
                                PortugueseComicTranslator.seedPersistedTranslations(
                                    remoteComics,
                                    storage.loadTranslationCache()
                                )
                                val (mergedList, dirtyWinners) = QuadrinheiroCloudRepository.mergeLocalAndRemoteComics(
                                    localComics = _comics.value,
                                    remoteComics = remoteComics,
                                    isPartialRemoteWindow = incomingComics.size >= 100 || _hasMoreCloudComics.value
                                )
                                if (mergedList != _comics.value) {
                                    _comics.value = mergedList
                                    persistAll(user.uid)
                                }
                                if (dirtyWinners.isNotEmpty()) QuadrinheiroSyncWorker.enqueueDirtySync(appContext, user.uid)
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (_: Throwable) {
                        }
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Carrega a próxima página de quadrinhos da nuvem utilizando paginação com cursor Firestore (startAfter).
     * Reduz a quantidade de leituras no banco de dados e acelera a rolagem.
     */
    fun loadMoreCloudComics() {
        val uid = activeCloudUid() ?: return
        val repo = cloudRepo ?: return
        if (isCurrentSessionGuest() || _isLoadingMoreComics.value || !_hasMoreCloudComics.value) return
        val session = captureSession()
        val cursor = lastComicsPageSnapshot ?: return

        _isLoadingMoreComics.value = true
        libraryPageJob = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    repo.fetchComicsPage(uid, pageSize = 20L, startAfterDoc = cursor, preferCache = false).getOrThrow()
                }
                if (!isCurrent(session) || activeCloudUid() != uid || lastComicsPageSnapshot !== cursor) return@launch

                    lastComicsPageSnapshot = result.lastSnapshot
                    _hasMoreCloudComics.value = result.hasMore
                    if (result.items.isNotEmpty()) {
                        val (merged, _) = QuadrinheiroCloudRepository.mergeLocalAndRemoteComics(
                            localComics = _comics.value,
                            remoteComics = storage.filterRemoteComics(uid, result.items.filter(com.example.data.CatalogEpoch::afterReset)),
                            isPartialRemoteWindow = true
                        )
                        if (merged != _comics.value) {
                            _comics.value = merged
                            persistAll(uid)
                            triggerRecommendationRefreshIfNeeded()
                        }
                    }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isCurrent(session)) showNotice("Não foi possível carregar mais edições. Tente novamente.")
            } finally {
                if (isCurrent(session) && libraryPageJob === coroutineContext[Job]) {
                    _isLoadingMoreComics.value = false
                    libraryPageJob = null
                }
            }
        }
    }

    private fun persistTranslatedComic(translated: ComicEntry) {
        val sPt = translated.synopsisPtBr.trim()
        val tPt = translated.titlePtBr.trim().ifBlank { translated.title.trim() }
        if (sPt.isEmpty() && tPt.isEmpty()) return

        val session = captureSession()
        viewModelScope.launch {
            if (!isCurrent(session)) return@launch
            // 1. Atualiza o cache em memória do MultiApiSearchEngine e a lista atual de resultados
            searchEngine.updateCachedComicTranslation(translated)
            val currentRemote = _remoteResults.value
            if (currentRemote.isNotEmpty()) {
                var remoteUpdated = false
                val nextRemote = currentRemote.map { item ->
                    if ((translated.id.isNotBlank() && item.id == translated.id) ||
                        (translated.externalId.isNotBlank() && item.externalId == translated.externalId)
                    ) {
                        if (item.synopsisPtBr != sPt || item.titlePtBr != tPt) {
                            remoteUpdated = true
                            item.copy(
                                title = tPt.ifBlank { item.title },
                                titlePtBr = tPt.ifBlank { item.titlePtBr },
                                synopsis = sPt.ifBlank { item.synopsis },
                                synopsisPtBr = sPt.ifBlank { item.synopsisPtBr }
                            )
                        } else {
                            item
                        }
                    } else {
                        item
                    }
                }
                if (remoteUpdated) {
                    _remoteResults.value = nextRemote
                }
            }

            // 2. Verifica se o quadrinho pertence à estante do usuário
            var matchedShelfComic: ComicEntry? = null
            val currentShelf = _comics.value
            val nextShelf = currentShelf.map { c ->
                val isSame = (translated.id.isNotBlank() && c.id == translated.id) ||
                    (translated.externalId.isNotBlank() && c.externalId == translated.externalId)
                if (isSame && (c.synopsisPtBr != sPt || c.titlePtBr != tPt)) {
                    c.copy(
                        title = tPt.ifBlank { c.title },
                        titlePtBr = tPt.ifBlank { c.titlePtBr },
                        synopsis = sPt.ifBlank { c.synopsis },
                        synopsisPtBr = sPt.ifBlank { c.synopsisPtBr },
                        updatedAt = storage.nextComicRevision(c.updatedAt),
                        isDirty = true
                    ).also { matchedShelfComic = it }
                } else {
                    c
                }
            }
            val updatedShelfItem = matchedShelfComic
            if (updatedShelfItem != null) {
                _comics.value = nextShelf
                persistComicsNow(session.owner)
            } else {
                // Item é apenas de busca/Explorar: atualiza somente o arquivo de cache de traduções (em cacheDir),
                // sem fazer parse nem regravar o estado da conta em SharedPreferences.
                storage.saveComicTranslationCacheOnly(translated)
            }
        }
    }

    private fun isCurrentSessionGuest(): Boolean {
        return _authUiState.value == AuthUiState.Guest ||
            _currentUserProfile.value?.isGuest == true ||
            storage.isGuestMode()
    }

    private fun activeCloudUid(): String? {
        if (isCurrentSessionGuest() || _authUiState.value != AuthUiState.Authenticated) {
            return null
        }
        val sessionUid = _currentUserProfile.value?.takeIf { !it.isGuest }?.uid
        val cloudUid = _cloudUser.value?.uid
        return if (cloudUid != null && (sessionUid == null || sessionUid == cloudUid)) {
            cloudUid
        } else {
            null
        }
    }

    private fun curationOwnerUid(): String {
        val local=_currentUserProfile.value
        val remote=_cloudUser.value
        if(local!=null && !local.isGuest && remote!=null && local.uid!=remote.uid) return "local_default"
        return activeOwnerUid()
    }
    private fun activeOwnerUid(): String {
        if (isCurrentSessionGuest()) return "guest_local"
        return _currentUserProfile.value?.takeIf { !it.isGuest }?.uid
            ?: activeCloudUid()
            ?: "local_default"
    }

    fun resetToReadingHome() {
        _socialShareRequest.value = null
        _activeTab.value = "home"
        savedStateHandle["activeTab"] = "home"
        _lastCapsuleIndex.value = 0
        savedStateHandle["lastCapsuleIndex"] = 0
        _shelfSection.value = "shelf"
        savedStateHandle["shelfSection"] = "shelf"
        _settingsSubPage.value = null
        _settingsParentPage.value = null
        savedStateHandle["settingsSubPage"] = null
        savedStateHandle["settingsParentPage"] = null
        _isStatisticsOpen.value = false
        savedStateHandle["isStatisticsOpen"] = false
        _isSidebarOpen.value = false
    }

    private fun startSessionEntryTransition() {
        _isEnteringApp.value = true
        viewModelScope.launch {
            delay(700)
            _isEnteringApp.value = false
        }
    }

    fun clearAuthFeedback() {
        _authFeedback.value = null
    }

    fun openAuthModalForLinking(mode: AuthMode = AuthMode.LOGIN) {
        _authFeedback.value = null
        _authModalInitialMode.value = mode
        _showAuthModalFromSettings.value = true
    }

    fun dismissAuthModalForLinking() {
        _authFeedback.value = null
        _showAuthModalFromSettings.value = false
    }

    /**
     * Restaura exclusivamente o estado salvo da conta autenticada (`loadAccountState(uid)`),
     * mantendo a conta de Convidado e cada conta de usuário 100% independentes e separadas.
     */
    private fun applyAuthenticatedSessionAndMergeLocalData(
        userProfile: UserProfile,
        wasGuestBefore: Boolean = false
    ) {
        val startedFromSettingsModal = _showAuthModalFromSettings.value
        advanceSession()
        _isLoggingOut.value = false
        handleCheckJob?.cancel()
        cloudProfileJob?.cancel()
        cloudComicsJob?.cancel()
        cloudProfileSaveJob?.cancel()
        persistJob?.cancel()

        // Se estava em modo convidado antes de entrar na conta, salva o estado do convidado na chave isolada dele
        if (wasGuestBefore || isCurrentSessionGuest()) {
            val guestComicsSnap = _comics.value
            val guestProfileSnap = _profile.value
            val guestSettingsSnap = _appSettings.value
            runCatching { storage.saveState(guestComicsSnap, guestProfileSnap, guestSettingsSnap, "guest_local") }
        }

        val savedAccount = runCatching { storage.loadAccountState(userProfile.uid) }.getOrNull()

        if (savedAccount != null) {
            val restoredProfile = savedAccount.profile.copy(
                name = savedAccount.profile.name.ifBlank { userProfile.displayName.ifBlank { "Leitor" } },
                avatarUrl = savedAccount.profile.avatarUrl.ifBlank { userProfile.photoUrl.orEmpty() }
            )
            _profile.value = restoredProfile
            _appSettings.value = savedAccount.settings
            val restoredLayout = savedAccount.settings.shelfLayout.ifBlank { "grid" }
            _shelfLayout.value = restoredLayout
            runCatching { savedStateHandle["shelfLayout"] = restoredLayout }
            _shelfSort.value = savedAccount.settings.defaultShelfSort
            _comics.value = savedAccount.comics

            val restoredActiveComicId = restoredProfile.activeReadingComicId.takeIf { it.isNotBlank() }
                ?: _comics.value.firstOrNull { it.status == ReadingStatus.READING }?.id
            _activeReadingComicId.value = restoredActiveComicId
            runCatching { savedStateHandle["activeReadingComicId"] = restoredActiveComicId }
            runCatching {
                LauncherAppearance.setLauncherMode(appContext, savedAccount.settings.launcherIconMode, savedAccount.settings.themeId, savedAccount.settings.colorScheme)
            }
        } else {
            val baseHandle = (userProfile.email?.substringBefore("@") ?: userProfile.displayName)
                .lowercase()
                .replace(Regex("[^a-z0-9_]"), "")
                .take(18)
            val defaultHandle = if (baseHandle.length >= 3) {
                "@$baseHandle"
            } else {
                "@leitor_${userProfile.uid.takeLast(4).lowercase()}"
            }
            val cleanAccountProfile = ReaderProfile(
                name = userProfile.displayName.ifBlank { "Leitor" },
                handle = defaultHandle,
                avatarUrl = userProfile.photoUrl.orEmpty(),
                activeReadingComicId = "",
                // Usa updatedAt = 0L para que os dados salvos no Firestore desta conta tenham prioridade total
                updatedAt = 0L,
                isDirty = false
            )
            val cleanSettings = AppSettings()
            _profile.value = cleanAccountProfile
            _appSettings.value = cleanSettings
            _shelfLayout.value = cleanSettings.shelfLayout.ifBlank { "grid" }
            runCatching { savedStateHandle["shelfLayout"] = _shelfLayout.value }
            _shelfSort.value = cleanSettings.defaultShelfSort
            _comics.value = emptyList()
            _activeReadingComicId.value = null
            runCatching { savedStateHandle["activeReadingComicId"] = null }
        }

        val resolvedSessionProfile = userProfile.copy(
            displayName = _profile.value.name.ifBlank { userProfile.displayName },
            photoUrl = _profile.value.avatarUrl.ifBlank { userProfile.photoUrl.orEmpty() }.ifBlank { null },
            isGuest = false
        )
        storage.saveAuthSession(resolvedSessionProfile)
        _currentUserProfile.value = resolvedSessionProfile
        _authUiState.value = AuthUiState.Authenticated
        _showAuthModalFromSettings.value = false
        _authFeedback.value = null

        if (!startedFromSettingsModal) {
            resetToReadingHome()
            startSessionEntryTransition()
        }

        _cloudUser.value = cloudRepo?.currentAuthUser()?.takeIf { it.uid == userProfile.uid }
        resetUsernameVerification(cancelPendingJob = true)
        persistAll(userProfile.uid, sessionChanged = true)
        com.example.data.RecommendationCandidateRetriever.clearForAccountSwitch()
        _isLocalRestoreComplete.value = true
        viewModelScope.launch(Dispatchers.IO) {
            hydrateRecommendationsForActiveAccountAsync()
        }

        startOrStopCloudListeners(_cloudUser.value)
    }

    fun loginWithEmail(email: String, pass: String) {
        if (_isAuthLoading.value) return
        val wasGuest = isCurrentSessionGuest()
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authFeedback.value = null
            val result = authManager.signInWithEmail(email, pass)
            _isAuthLoading.value = false
            result.onSuccess { userProfile ->
                applyAuthenticatedSessionAndMergeLocalData(userProfile, wasGuest)
                showNotice("Bem-vindo de volta, ${userProfile.displayName}!")
            }.onFailure { err ->
                _authFeedback.value = (err.message ?: "Não foi possível entrar com E-mail e Senha.") to true
            }
        }
    }

    fun registerWithEmail(name: String, email: String, pass: String) {
        if (_isAuthLoading.value) return
        val wasGuest = isCurrentSessionGuest()
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authFeedback.value = null
            val result = authManager.signUpWithEmail(name, email, pass)
            _isAuthLoading.value = false
            result.onSuccess { userProfile ->
                applyAuthenticatedSessionAndMergeLocalData(userProfile, wasGuest)
                showNotice("Conta criada com sucesso! Bem-vindo, ${userProfile.displayName}!")
            }.onFailure { err ->
                _authFeedback.value = (err.message ?: "Não foi possível criar sua conta agora.") to true
            }
        }
    }

    fun loginWithGoogle(activityContext: Context) {
        if (_isAuthLoading.value) return
        val wasGuest = isCurrentSessionGuest()
        viewModelScope.launch {
            _isAuthLoading.value = true
            _isSyncingCloud.value = true
            _authFeedback.value = null
            try {
                val result = authManager.signInWithGoogle(activityContext)
                _isAuthLoading.value = false
                _isSyncingCloud.value = false
                result.onSuccess { userProfile ->
                    runCatching {
                        applyAuthenticatedSessionAndMergeLocalData(userProfile, wasGuest)
                    }
                    showNotice("Conectado como ${userProfile.displayName}")
                }.onFailure { err ->
                    if (err !is androidx.credentials.exceptions.GetCredentialCancellationException) {
                        val msg = authManager.translateAuthErrorToPtBr(err)
                        _authFeedback.value = msg to true
                        if (_authUiState.value != AuthUiState.Unauthenticated && !_showAuthModalFromSettings.value) {
                            showNotice(msg)
                        }
                    }
                }
            } catch (t: Throwable) {
                _isAuthLoading.value = false
                _isSyncingCloud.value = false
                if (t !is kotlinx.coroutines.CancellationException &&
                    t !is androidx.credentials.exceptions.GetCredentialCancellationException
                ) {
                    val msg = authManager.translateAuthErrorToPtBr(t)
                    _authFeedback.value = msg to true
                }
            }
        }
    }

    fun enterAsGuest() {
        advanceSession()
        handleCheckJob?.cancel()
        cloudProfileJob?.cancel()
        cloudComicsJob?.cancel()
        cloudProfileSaveJob?.cancel()
        persistJob?.cancel()

        // Garante que nenhuma sessão Google anterior continue ativa em memória durante o Modo Convidado
        _cloudUser.value = null
        startOrStopCloudListeners(null)
        viewModelScope.launch { cloudRepo?.signOut() }

        val guestProfile = authManager.continueAsGuest("Leitor Convidado")
        _currentUserProfile.value = guestProfile
        _authUiState.value = AuthUiState.Guest
        _showAuthModalFromSettings.value = false
        _authFeedback.value = null

        // Carrega exclusivamente o ambiente isolado do Convidado (sem tocar na conta Google)
        val guestState = storage.loadGuestState()
        _comics.value = guestState.comics
        _profile.value = guestState.profile.copy(name = "Leitor Convidado", handle = "@convidado", isDirty = false)
        _appSettings.value = guestState.settings
        val guestLayout = guestState.settings.shelfLayout.ifBlank { "grid" }
        _shelfLayout.value = guestLayout
        savedStateHandle["shelfLayout"] = guestLayout
        _shelfSort.value = guestState.settings.defaultShelfSort
        _activeReadingComicId.value = guestState.profile.activeReadingComicId.takeIf { it.isNotBlank() }
            ?: guestState.comics.firstOrNull { it.status == ReadingStatus.READING }?.id
        savedStateHandle["activeReadingComicId"] = _activeReadingComicId.value

        resetUsernameVerification(cancelPendingJob = true)
        persistAll("guest_local", sessionChanged = true)
        com.example.data.RecommendationCandidateRetriever.clearForAccountSwitch()
        _isLocalRestoreComplete.value = true
        viewModelScope.launch(Dispatchers.IO) {
            hydrateRecommendationsForActiveAccountAsync()
        }
        resetToReadingHome()
        startSessionEntryTransition()
        showNotice("Modo Convidado ativo")
    }

    fun resetPassword(email: String) {
        if (_isAuthLoading.value) return
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authFeedback.value = null
            val result = authManager.sendPasswordReset(email)
            _isAuthLoading.value = false
            result.onSuccess { successMsg ->
                _authFeedback.value = successMsg to false
            }.onFailure { err ->
                _authFeedback.value = (err.message ?: "Informe um e-mail válido para redefinir a senha.") to true
            }
        }
    }

    fun logout(activityContext: Context? = null) {
        advanceSession()
        val logoutGeneration = authSessionGeneration
        _isLoggingOut.value = true
        handleCheckJob?.cancel()
        cloudProfileJob?.cancel()
        cloudComicsJob?.cancel()
        cloudProfileSaveJob?.cancel()
        persistJob?.cancel()
        recommendationJob?.cancel()
        com.example.data.RecommendationCandidateRetriever.clearForAccountSwitch()

        val wasGuestLogout = isCurrentSessionGuest()
        val outgoingUid = if (wasGuestLogout) {
            "guest_local"
        } else {
            _cloudUser.value?.uid ?: _currentUserProfile.value?.takeIf { !it.isGuest }?.uid
        }
        val comicsSnapshot = _comics.value
        val profileSnapshot = _profile.value.copy(
            activeReadingComicId = _activeReadingComicId.value?.takeIf { it.isNotBlank() }
                ?: _profile.value.activeReadingComicId
        )
        val settingsSnapshot = _appSettings.value.copy(
            shelfLayout = _shelfLayout.value.ifBlank { _appSettings.value.shelfLayout }
        )

        // Persiste de forma SÍNCRONA no SafeStorage antes de limpar a sessão para que um re-login imediato nunca leia estado desatualizado
        if (!outgoingUid.isNullOrBlank()) {
            runCatching {
                storage.saveState(comicsSnapshot, profileSnapshot, settingsSnapshot, outgoingUid, preserveNewerComics = true)
                storage.saveShowcase(outgoingUid, settingsSnapshot)
            }
        }

        // Encerra a sessão e limpa a memória ativa para impedir qualquer vazamento entre contas
        storage.clearAuthSession()
        QuadrinheiroWidgetsSync.refreshSessionWidgetsAsync(appContext)
        _cloudUser.value = null
        _currentUserProfile.value = null
        _comics.value = emptyList()
        _activeReadingComicId.value = null
        runCatching { savedStateHandle["activeReadingComicId"] = null }
        startOrStopCloudListeners(null)
        _showAuthModalFromSettings.value = false
        _authFeedback.value = null
        _exploreRecommendationState.value = ExploreRecommendationUiState()
        _isSyncingCloud.value = false
        _isAuthLoading.value = false
        resetUsernameVerification(cancelPendingJob = true)
        resetToReadingHome()
        _authUiState.value = AuthUiState.Unauthenticated
        _isLoggingOut.value = false
        showNotice("Sessão encerrada com segurança")

        // Alterações pendentes permanecem no namespace capturado e voltam à fila no próximo login.
        viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            if (authSessionGeneration == logoutGeneration) authManager.signOut(activityContext)
        }
    }
    fun trySilentGoogleSignIn(activityContext: Context) {
        val repo = cloudRepo ?: return
        if (_cloudUser.value != null || storage.isGuestMode()) return
        val session = captureSession()
        viewModelScope.launch {
            repo.trySilentGoogleSignIn(activityContext).onSuccess { user ->
                if (user != null && isCurrent(session) && user.uid == session.owner) {
                    _cloudUser.value = user
                }
            }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        loginWithGoogle(activityContext)
    }

    fun signOutFromCloud(activityContext: Context) {
        logout(activityContext)
    }

    fun syncNowWithCloud() {
        val uid = activeCloudUid() ?: run {
            if (_currentUserProfile.value?.provider == "email") {
                showNotice("Acervo salvo no dispositivo. Conecte o Google para sincronizar entre aparelhos.")
            }
            return
        }
        val revision = storage.nextComicRevision(_profile.value.updatedAt)
        _profile.value = _profile.value.copy(updatedAt = revision, isDirty = true)
        _comics.value = _comics.value.map { comic ->
            if (comic.isDirty) comic else comic.copy(updatedAt = storage.nextComicRevision(comic.updatedAt), isDirty = true)
        }
        persistComicsNow(uid)
        showNotice("Sincronização solicitada")
    }

    private fun persistComicsNow(owner: String, deletions: Map<String, Long> = emptyMap(), clearRevision: Long? = null) {
        persistJob?.cancel()
        persistRevision.incrementAndGet()
        storage.saveState(_comics.value, _profile.value, _appSettings.value, owner, deletions, clearRevision, preserveNewerComics = true)
        com.example.reading.ReadingLiveActivity.refreshAsync(appContext)
        QuadrinheiroWidgetsSync.refreshAllWidgetsAsync(appContext)
        if (owner != "guest_local") QuadrinheiroSyncWorker.enqueueDirtySync(appContext, owner)
    }
    @Synchronized
    private fun prefetchCovers(items: List<ComicEntry>) {
        if (coverPrefetchStopped) return
        pendingCoverPrefetches.forEach { it.dispose() }
        pendingCoverPrefetches.clear()
        if (items.isEmpty()) return
        // Desativa downloads agressivos de capas externas que não pertençam à biblioteca do usuário
        val allowedItems = items.filter { com.example.data.LibraryDiskCacheRegistry.isAllowedForDiskWrite(it.coverUrl) }
        if (allowedItems.isEmpty()) return
        val loader = appContext.imageLoader
        val isHd = _appSettings.value.hdCovers
        val targetW = if (isHd) 200 else 140
        val targetH = (targetW * 1.5f).toInt()
        allowedItems.distinctBy { it.coverUrl }.take(4).forEach { item ->
            val url = item.coverUrl.trim().replace("http://", "https://")
            if (url.startsWith("https://")) {
                val req = ImageRequest.Builder(appContext)
                    .data(url)
                    .size(targetW, targetH)
                    .precision(coil.size.Precision.INEXACT)
                    .allowRgb565(true)
                    .memoryCacheKey(url)
                    .diskCacheKey(url)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()
                pendingCoverPrefetches.add(loader.enqueue(req))
            }
        }
    }

    @Synchronized
    override fun onCleared() {
        coverPrefetchStopped = true
        pendingCoverPrefetches.forEach { it.dispose() }
        pendingCoverPrefetches.clear()
        super.onCleared()
    }

    private fun persistAll(ownerUid: String? = null, sessionChanged: Boolean = false) {
        // PERSIST_SNAPSHOT_V13: bind the data snapshot to its owner before the debounce.
        val resolvedUid = ownerUid ?: activeOwnerUid()
        val session = captureSession()
        val revision = persistRevision.incrementAndGet()
        val comicsSnapshot = _comics.value
        val profileSnapshot = _profile.value
        val settingsSnapshot = _appSettings.value
        persistJob?.cancel()
        persistJob = viewModelScope.launch(Dispatchers.IO) {
            if (!sessionChanged) delay(80)
            fun canCommit() = revision == persistRevision.get() && isCurrent(session)
            storage.saveState(comicsSnapshot, profileSnapshot, settingsSnapshot, resolvedUid, preserveNewerComics = true, canCommit = ::canCommit)
            if (!canCommit()) return@launch
            com.example.reading.ReadingLiveActivity.refreshAsync(appContext)
            if (sessionChanged) QuadrinheiroWidgetsSync.refreshSessionWidgetsAsync(appContext)
            else QuadrinheiroWidgetsSync.refreshAllWidgetsAsync(appContext)
        }
    }

    /**
     * Roteia cliques originados nos 3 Widgets do Jetpack Glance diretamente para a tela ou modal correspondente.
     */
    fun handleWidgetDeepLink(action: String?, comicId: String?) {
        if (action.isNullOrBlank()) return
        when (action) {
            QuadrinheiroWidgetIntents.ACTION_OPEN_STATISTICS -> {
                openReadingStatistics()
            }
            QuadrinheiroWidgetIntents.ACTION_OPEN_READING_COMIC -> {
                closeReadingStatistics()
                switchMainTab("home")
                val target = _comics.value.firstOrNull { !comicId.isNullOrBlank() && it.id == comicId }
                    ?: _comics.value.firstOrNull { it.status == ReadingStatus.READING }
                if (target != null) {
                    _activeReadingComicId.value = target.id
                    savedStateHandle["activeReadingComicId"] = target.id
                    selectComicForSheet(target)
                }
            }
            QuadrinheiroWidgetIntents.ACTION_OPEN_COMIC_SYNOPSIS -> {
                closeReadingStatistics()
                val target = _comics.value.firstOrNull { !comicId.isNullOrBlank() && it.id == comicId }
                if (target != null) {
                    selectComicForSheet(target)
                    openInfoSynopsisModal(target)
                } else {
                    switchMainTab("shelf")
                }
            }
        }
    }

    fun getCurrentRouteKey(
        tab: String = _activeTab.value,
        sub: String? = _settingsSubPage.value,
        section: String = _shelfSection.value,
        statsOpen: Boolean = _isStatisticsOpen.value
    ): String {
        if (statsOpen || tab == "statistics" || sub == "stats") {
            return "reading_stats"
        }
        return when (tab) {
            "settings" -> "settings:${sub ?: "root"}"
            "shelf" -> "tab:shelf:$section"
            else -> "tab:$tab"
        }
    }

    fun openReadingStatistics() {
        scrollMemory["reading_stats"] = 0 to 0
        _isStatisticsOpen.value = true
        savedStateHandle["isStatisticsOpen"] = true
    }

    fun closeReadingStatistics() {
        _isStatisticsOpen.value = false
        savedStateHandle["isStatisticsOpen"] = false
    }

    fun requestScrollToTop() {
        _scrollToTopTrigger.value = System.nanoTime()
    }

    fun requestSearchFocus() {
        _searchFocusTrigger.value = System.nanoTime()
    }

    fun switchMainTab(nextTab: String) {
        if (nextTab == "statistics" || nextTab == "reading_stats") {
            openReadingStatistics()
            return
        }
        val wasStatsOpen = _isStatisticsOpen.value
        if (wasStatsOpen) {
            _isStatisticsOpen.value = false
            savedStateHandle["isStatisticsOpen"] = false
        }

        if (nextTab == "diary") {
            if (_activeTab.value == "shelf" && _shelfSection.value == "diary") {
                if (!wasStatsOpen) requestScrollToTop()
                return
            }
            scrollMemory["tab:shelf:diary"] = 0 to 0
            _shelfSection.value = "diary"
            savedStateHandle["shelfSection"] = "diary"
            _activeTab.value = "shelf"
            savedStateHandle["activeTab"] = "shelf"
            _lastCapsuleIndex.value = 2
            savedStateHandle["lastCapsuleIndex"] = 2
            return
        }

        if (nextTab == "settings" && _activeTab.value == "settings") {
            if (_settingsSubPage.value != null) {
                _settingsSubPage.value = null
                _settingsParentPage.value = null
                savedStateHandle["settingsSubPage"] = null
                savedStateHandle["settingsParentPage"] = null
            } else if (!wasStatsOpen) {
                requestScrollToTop()
            }
            return
        }

        if (nextTab == "settings") {
            scrollMemory["settings:root"] = 0 to 0
            _settingsSubPage.value = null
            _settingsParentPage.value = null
            savedStateHandle["settingsSubPage"] = null
            savedStateHandle["settingsParentPage"] = null
        }

        if (nextTab == "shelf" && (_activeTab.value == "shelf" || _activeTab.value == "diary")) {
            if (_shelfSection.value != "shelf" || _activeTab.value == "diary") {
                _shelfSection.value = "shelf"
                savedStateHandle["shelfSection"] = "shelf"
                _activeTab.value = "shelf"
                savedStateHandle["activeTab"] = "shelf"
            } else if (!wasStatsOpen) {
                requestScrollToTop()
            }
            return
        }

        if (nextTab == _activeTab.value) {
            if(nextTab == "explore") _exploreReselectEvents.tryEmit(Unit)
            if (!wasStatsOpen) requestScrollToTop()
            return
        }

        val capsuleIdx = when (nextTab) { "home" -> 0; "explore" -> 1; "profile", "shelf", "diary", "settings" -> 2; else -> -1 }
        if (capsuleIdx >= 0) {
            _lastCapsuleIndex.value = capsuleIdx
            savedStateHandle["lastCapsuleIndex"] = capsuleIdx
        }
        _activeTab.value = nextTab
        savedStateHandle["activeTab"] = nextTab
    }

    fun openSettingsCategory(page: String, parent: String? = null) {
        if (page == "profile") {
            resetUsernameVerification(cancelPendingJob = false)
        }
        scrollMemory["settings:$page"] = 0 to 0
        _settingsParentPage.value = parent
        _settingsSubPage.value = page
        savedStateHandle["settingsParentPage"] = parent
        savedStateHandle["settingsSubPage"] = page
    }

    fun goBackSettings() {
        resetUsernameVerification(cancelPendingJob = false)
        val parent = _settingsParentPage.value
        if (parent != null) {
            _settingsSubPage.value = parent
            _settingsParentPage.value = null
            savedStateHandle["settingsSubPage"] = parent
            savedStateHandle["settingsParentPage"] = null
        } else {
            _settingsSubPage.value = null
            savedStateHandle["settingsSubPage"] = null
        }
    }

    fun setSidebarOpen(open: Boolean) {
        _isSidebarOpen.value = open
    }

    fun resetUsernameVerification(cancelPendingJob: Boolean = false) {
        if (cancelPendingJob) {
            handleCheckJob?.cancel()
        }
        val currentHandle = _profile.value.handle
        val norm = UsernameValidator.normalizeHandleKey(currentHandle)
        _usernameVerification.value = UsernameVerificationState(
            inputHandle = UsernameValidator.formatDisplayHandle(currentHandle),
            normalizedHandle = norm,
            status = UsernameAvailabilityStatus.IDLE,
            message = ""
        )
    }

    fun onHandleInputChanged(rawInput: String) {
        handleCheckJob?.cancel()
        val key = UsernameValidator.normalizeHandleKey(rawInput)
        val formatted = UsernameValidator.formatDisplayHandle(rawInput)
        val session = captureSession()
        fun result(status: UsernameAvailabilityStatus, message: String = "") =
            UsernameVerificationState(formatted, key, status, message)
        if (key == UsernameValidator.normalizeHandleKey(_profile.value.handle) ||
            (key.isEmpty() && isCurrentSessionGuest())) {
            _usernameVerification.value = result(UsernameAvailabilityStatus.IDLE)
            return
        }
        if (isCurrentSessionGuest()) {
            _usernameVerification.value = result(UsernameAvailabilityStatus.UNAVAILABLE, "Entre para mudar seu identificador")
            return
        }
        UsernameValidator.validateHandle(rawInput)?.let {
            _usernameVerification.value = result(UsernameAvailabilityStatus.INVALID, it)
            return
        }
        _usernameVerification.value = result(UsernameAvailabilityStatus.CHECKING, "Verificando disponibilidade de $formatted…")
        val remoteUid = activeCloudUid()
        val repo = cloudRepo
        val localAccount = session.owner.startsWith("email_") && remoteUid == null
        handleCheckJob = viewModelScope.launch {
            delay(180)
            val verification = withContext(Dispatchers.IO) {
                val localOwner = storage.getLocalHandleOwner(key)
                when {
                    localOwner != null && localOwner != session.owner ->
                        result(UsernameAvailabilityStatus.TAKEN, "$formatted já está em uso por outro leitor")
                    remoteUid != null && repo != null && repo.currentAuthUser()?.uid == remoteUid ->
                        repo.checkUsernameAvailability(formatted, remoteUid)
                    localAccount -> result(UsernameAvailabilityStatus.AVAILABLE_NEW, "$formatted disponível")
                    else -> result(UsernameAvailabilityStatus.UNAVAILABLE, "Não foi possível verificar agora")
                }
            }
            if (isCurrent(session) && _usernameVerification.value.normalizedHandle == key) {
                _usernameVerification.value = verification
            }
        }
    }

    private var profileDraftSaving: SessionStamp? = null

    fun profileEditorKey(): String = "${activeOwnerUid()}:$authSessionGeneration"

    suspend fun commitProfileChanges(
        ownerKey: String, edit: com.example.ui.screens.ProfileEditSubmission
    ): Boolean = viewModelScope.async {
        if (ownerKey != profileEditorKey()) return@async false
        try {
            saveProfileDraft(edit.profile, edit.banner, edit)
        } catch (_: ProfileEditConflict) {
            showNotice("O perfil mudou durante a edição. Revise os dados antes de salvar.")
            false
        }
    }.await()

    suspend fun commitProfileDraft(draft: ReaderProfile, banner: String): Boolean =
        viewModelScope.async { saveProfileDraft(draft, banner) }.await()

    private suspend fun saveProfileDraft(
        requested: ReaderProfile,
        requestedBanner: String,
        edit: com.example.ui.screens.ProfileEditSubmission? = null
    ): Boolean {
        val session = captureSession()
        if (profileDraftSaving == session) return false
        val previous = _profile.value
        val previousSettings = _appSettings.value
        val merged = edit?.mergeWith(previous, previousSettings, isCurrentSessionGuest())
        val draft = merged?.profile ?: requested
        val banner = merged?.settings?.profileBannerUrl ?: requestedBanner
        val previousKey = UsernameValidator.normalizeHandleKey(previous.handle)
        val guest = isCurrentSessionGuest()
        // The guest presentation hides its handle. Saving a preference must
        // neither rename the guest nor reserve a public name on this device.
        val nextHandle = if (guest && UsernameValidator.normalizeHandleKey(draft.handle).isEmpty()) {
            previous.handle
        } else UsernameValidator.formatDisplayHandle(draft.handle)
        val nextKey = UsernameValidator.normalizeHandleKey(nextHandle)
        val remoteUid = activeCloudUid()
        val repo = cloudRepo
        fun reject(status: UsernameAvailabilityStatus, message: String): Boolean {
            if (isCurrent(session)) _usernameVerification.value = UsernameVerificationState(nextHandle, nextKey, status, message)
            return false
        }
        if (draft.name.isBlank()) return false
        if (nextKey != previousKey) {
            if (guest) return reject(UsernameAvailabilityStatus.UNAVAILABLE, "Entre para mudar seu identificador")
            UsernameValidator.validateHandle(draft.handle, isGuest = guest)?.let {
                return reject(UsernameAvailabilityStatus.INVALID, it)
            }
            if (storage.getLocalHandleOwner(nextKey)?.let { it != session.owner } == true) {
                return reject(UsernameAvailabilityStatus.TAKEN, "$nextHandle já está em uso por outro leitor")
            }
        }
        if (!guest && remoteUid == null && !session.owner.startsWith("email_")) {
            return reject(UsernameAvailabilityStatus.SAVE_FAILED, "Entre novamente para salvar seu perfil")
        }

        profileDraftSaving = session
        val revision = maxOf(System.currentTimeMillis(), previous.updatedAt + 1)
        fun applyFields(base: ReaderProfile, live: AppSettings): ReaderProfile {
            val fields = edit?.mergeWith(base, live, guest)?.profile ?: draft
            return fields.copy(
                name = fields.name.trim(),
                handle = if (fields.handle == draft.handle) nextHandle else fields.handle,
                updatedAt = maxOf(revision, base.updatedAt),
                isDirty = base.isDirty && base.updatedAt > revision
            )
        }
        fun applySettings(base: AppSettings): AppSettings {
            val fields = edit?.mergeWith(_profile.value, base, guest)?.settings
                ?: base.copy(profileBannerUrl = banner)
            return if (fields == base) base else fields.copy(
                settingsUpdatedAt = maxOf(revision, base.settingsUpdatedAt + 1),
                profileShowcaseUpdatedAt = maxOf(revision, base.profileShowcaseUpdatedAt + 1)
            )
        }
        return try {
            val submittedProfile = applyFields(previous, previousSettings)
            val submittedSettings = applySettings(previousSettings)
            if (submittedProfile.copy(updatedAt = previous.updatedAt, isDirty = previous.isDirty) == previous &&
                submittedSettings == previousSettings) return true
            if (remoteUid != null) {
                check(repo != null && repo.currentAuthUser()?.uid == remoteUid)
                cloudProfileSaveJob?.cancel()
                repo.commitProfileDraft(remoteUid, submittedProfile, submittedSettings, previous.updatedAt) {
                    isCurrent(session)
                }
            }
            if (!isCurrent(session)) return false
            if (nextKey != previousKey && !storage.reserveLocalHandle(nextKey, session.owner, previousKey) && remoteUid == null) {
                return reject(UsernameAvailabilityStatus.TAKEN, "$nextHandle já está em uso por outro leitor")
            }
            // A library update may supersede a snapshot while it is being encoded.
            // Rebase locally without repeating the remote transaction. Keep the draft
            // open under sustained contention instead of acknowledging a deferred save.
            var attempts = 0
            while (true) {
                if (!isCurrent(session)) return false
                if (++attempts > 3) throw ProfileEditConflict()
                val current = _profile.value
                val currentSettings = _appSettings.value
                val nextSettings = applySettings(currentSettings)
                val nextProfile = applyFields(current, currentSettings)
                val comics = _comics.value
                val writeVersion = persistRevision.incrementAndGet()
                persistJob?.cancel()
                val written = withContext(Dispatchers.IO) {
                    storage.saveState(comics, nextProfile, nextSettings, session.owner,
                        preserveNewerComics = true, durableProfileEdit = true,
                        canCommit = { isCurrent(session) && writeVersion == persistRevision.get() })
                }
                if (!isCurrent(session)) return false
                if (!written || writeVersion != persistRevision.get()) continue
                _appSettings.value = nextSettings
                _profile.value = nextProfile
                break
            }
            publishAuthProfile(_profile.value)
            if (_profile.value.isDirty) scheduleCloudProfileSave()
            QuadrinheiroWidgetsSync.refreshAllWidgetsAsync(appContext)
            resetUsernameVerification(cancelPendingJob = true)
            if (previous.favoriteUniverse != draft.favoriteUniverse) triggerRecommendationRefreshIfNeeded()
            showNotice("Perfil salvo")
            true
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (error: Exception) {
            if (error is ProfileEditConflict || error is QuadrinheiroCloudRepository.ProfileRevisionConflict) {
                showNotice("O perfil mudou durante a edição. Revise os dados antes de salvar.")
                false
            } else if (generateSequence<Throwable>(error) { it.cause }.any { it is QuadrinheiroCloudRepository.UsernameAlreadyReserved }) {
                reject(UsernameAvailabilityStatus.TAKEN, "$nextHandle já está em uso por outro leitor")
            } else {
                reject(UsernameAvailabilityStatus.SAVE_FAILED, "Não foi possível salvar o perfil. Tente novamente.")
            }
        } finally {
            if (profileDraftSaving == session) profileDraftSaving = null
        }
    }

    private fun publishAuthProfile(profile: ReaderProfile) {
        val current = _currentUserProfile.value?.takeUnless { it.isGuest } ?: return
        val next = current.copy(
            displayName = profile.name.ifBlank { current.displayName },
            photoUrl = profile.avatarUrl.ifBlank { current.photoUrl.orEmpty() }.ifBlank { null }
        )
        if (next != current) {
            _currentUserProfile.value = next
            storage.saveAuthSession(next)
        }
    }

    fun updateProfile(transform: (ReaderProfile) -> ReaderProfile) {
        val previous = _profile.value
        val candidate = transform(previous).copy(handle = previous.handle)
        if (candidate == previous) return
        val nowMs = maxOf(System.currentTimeMillis(), previous.updatedAt + 1)
        val next = candidate.copy(updatedAt = nowMs, isDirty = true)
        _profile.value = next
        if (next.activeReadingComicId.isNotBlank() && _activeReadingComicId.value != next.activeReadingComicId) {
            _activeReadingComicId.value = next.activeReadingComicId
            savedStateHandle["activeReadingComicId"] = next.activeReadingComicId
        }
        publishAuthProfile(next)
        persistAll()
        scheduleCloudProfileSave()
        if (previous.favoriteUniverse != next.favoriteUniverse) triggerRecommendationRefreshIfNeeded()
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val prevSettings = _appSettings.value
        val nowMs = maxOf(System.currentTimeMillis(), _profile.value.updatedAt + 1, prevSettings.settingsUpdatedAt + 1)
        val candidateSettings = transform(prevSettings)
        val showcaseChanged = com.example.data.ProfileShowcase.differs(prevSettings, candidateSettings)
        val aiPrefChanged = prevSettings.aiRecommendationsEnabled != candidateSettings.aiRecommendationsEnabled
        var nextSettings = if (showcaseChanged) candidateSettings.copy(profileShowcaseUpdatedAt = maxOf(nowMs, prevSettings.profileShowcaseUpdatedAt + 1)) else candidateSettings
        nextSettings = nextSettings.copy(settingsUpdatedAt = nowMs)
        if (showcaseChanged) storage.saveShowcase(activeOwnerUid(), nextSettings)
        _appSettings.value = nextSettings
        if (nextSettings.shelfLayout.isNotBlank() && _shelfLayout.value != nextSettings.shelfLayout) {
            _shelfLayout.value = nextSettings.shelfLayout
            savedStateHandle["shelfLayout"] = nextSettings.shelfLayout
        }
        if (_shelfSort.value != nextSettings.defaultShelfSort) {
            _shelfSort.value = nextSettings.defaultShelfSort
        }

        // Sincroniza LauncherAppearance com as preferências visuais
        runCatching {
            LauncherAppearance.setLauncherMode(appContext, nextSettings.launcherIconMode, nextSettings.themeId, nextSettings.colorScheme)
        }

        val nextProfile = _profile.value.copy(
            updatedAt = nowMs,
            isDirty = true
        )
        _profile.value = nextProfile
        persistAll()
        scheduleCloudProfileSave()
        if (prevSettings.searchLanguage != nextSettings.searchLanguage || prevSettings.searchProvider != nextSettings.searchProvider ||
            prevSettings.hdCovers != nextSettings.hdCovers) {
            _remoteResults.value = emptyList()
            triggerOnlineSearchIfNeeded()
        }
        if (showcaseChanged) {
            triggerRecommendationRefreshIfNeeded(forceRefresh = false)
        } else if (aiPrefChanged) {
            triggerRecommendationRefreshIfNeeded(forceRefresh = true)
        }
    }

    private fun scheduleCloudProfileSave() {
        cloudProfileSaveJob?.cancel()
        if (isCurrentSessionGuest()) return
        val session = captureSession()
        val uid = activeCloudUid()
        val repo = cloudRepo
        if (uid != null && repo != null) {
            cloudProfileSaveJob = viewModelScope.launch {
                delay(350)
                if (!isCurrent(session) || profileDraftSaving == session || repo.currentAuthUser()?.uid != uid) return@launch
                val profileSnap = _profile.value
                val settingsSnap = _appSettings.value
                val activeKey = UsernameValidator.normalizeHandleKey(profileSnap.handle)
                if (UsernameValidator.isValidHandleKey(activeKey)) {
                    storage.reserveLocalHandle(activeKey, uid)
                }
                try {
                    repo.saveUserProfile(uid, profileSnap, settingsSnap, strictHandleReservation = false)
                    if (isCurrent(session)) markProfileCleanInMemoryAndStorage(profileSnap.updatedAt, uid)
                } catch (cancel: kotlinx.coroutines.CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    if (isCurrent(session)) QuadrinheiroSyncWorker.enqueueDirtySync(appContext, uid)
                }
            }
        } else {
            QuadrinheiroSyncWorker.enqueueDirtySync(appContext)
        }
    }

    fun setShelfSection(section: String) {
        if (section != _shelfSection.value && section == "diary") {
            scrollMemory["tab:shelf:diary"] = 0 to 0
        }
        _shelfSection.value = section
        savedStateHandle["shelfSection"] = section
    }

    fun setShelfStatus(status: String) {
        _shelfStatus.value = status
        savedStateHandle["shelfStatus"] = status
    }

    fun setShelfGenre(genre: String) {
        _shelfGenre.value = genre
        savedStateHandle["shelfGenre"] = genre
    }

    fun toggleShelfLayout() {
        val next = when (_shelfLayout.value) {
            "grid" -> "list"
            "list" -> "sequences"
            else -> "grid"
        }
        setShelfLayout(next)
    }

    fun setShelfLayout(layout: String) {
        _shelfLayout.value = layout
        savedStateHandle["shelfLayout"] = layout
        if (_appSettings.value.shelfLayout != layout) {
            updateSettings { it.copy(shelfLayout = layout) }
        }
    }

    fun setShelfSort(sort: String) {
        _shelfSort.value = sort
        if (_appSettings.value.defaultShelfSort != sort) {
            updateSettings { it.copy(defaultShelfSort = sort) }
        }
    }

    fun setShelfFilterQuery(q: String) {
        _shelfFilterQuery.value = q
    }

    fun setSearchSourceFilter(f: String) {
        _searchSourceFilter.value = f
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
        savedStateHandle["searchQuery"] = q
        val isQuickPill = CuratedCatalog.quickSearchSuggestions.any { it.equals(q.trim(), ignoreCase = true) }
        triggerOnlineSearchIfNeeded(immediate = isQuickPill || q.isBlank())
    }

    fun triggerImmediateSearch() {
        triggerOnlineSearchIfNeeded(immediate = true)
    }

    internal fun searchCatalogForList(query: String): kotlinx.coroutines.flow.Flow<List<ComicEntry>> {
        val settings = _appSettings.value
        return searchEngine.searchForUser(query, settings.searchLanguage, settings.searchProvider, settings.hdCovers)
    }

    private fun triggerOnlineSearchIfNeeded(immediate: Boolean = false) {
        searchJob?.cancel()
        val q = _searchQuery.value.trim()
        _searchUnavailable.value = false
        if (q != activeSearchTerm) {
            activeSearchTerm = q
            _remoteResults.value = emptyList()
        }
        if (q.isEmpty()) {
            _remoteResults.value = emptyList()
            _isSearchingApi.value = false
            return
        }
        val s = _appSettings.value
        val session = captureSession()
        val cacheKey = searchEngine.searchCacheKey(q, s.searchLanguage, s.searchProvider, s.hdCovers)
        val cached = searchEngine.getCached(cacheKey, s.hdCovers)
        if (cached != null) {
            _remoteResults.value = cached
            _isSearchingApi.value = false
            prefetchCovers(cached.take(12))
            return
        }

        searchJob = viewModelScope.launch {
            _isSearchingApi.value = true
            if (!immediate) {
                delay(260)
            }
            searchEngine.searchForUser(
                query = q,
                provider = s.searchProvider,
                searchLanguage = s.searchLanguage,
                hdCovers = s.hdCovers
            ).catch {
                if (isCurrent(session) && activeSearchTerm == q) _searchUnavailable.value = true
            }.collectLatest { list ->
                if (!isCurrent(session) || activeSearchTerm != q) return@collectLatest
                _remoteResults.value = list
                if (list.isNotEmpty()) {
                    _isSearchingApi.value = false
                    prefetchCovers(list.take(12))
                }
            }
            if (isCurrent(session) && activeSearchTerm == q) _isSearchingApi.value = false
        }
    }

    fun runOnlineApiDiagnostics() {
        if (_isTestingApis.value) return
        viewModelScope.launch {
            _isTestingApis.value = true
            _apiDiagnostics.value = searchEngine.runOnlineApiDiagnostics()
            _isTestingApis.value = false
            showNotice("Diagnóstico de APIs concluído")
        }
    }

    fun showNotice(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        toastJob?.cancel()
        val notice = ToastNotice(System.currentTimeMillis(), message, actionLabel, onAction)
        _toast.value = notice
        toastJob = viewModelScope.launch {
            delay(3200)
            if (_toast.value?.id == notice.id) {
                _toast.value = null
            }
        }
    }

    fun clearToast() {
        _toast.value = null
    }

    private fun loadSequenceIssuesForComic(comic: ComicEntry?) {
        sequenceJob?.cancel()
        if (comic == null) {
            _onlineSequencePool.value = emptyList()
            return
        }
        val localGroup = SeriesSequenceEngine.findSequenceForComic(
            target = comic,
            userComics = _comics.value,
            catalogComics = CuratedCatalog.curatedComicsCatalog + com.example.data.ModernCatalog.current
        )
        val localSequence = localGroup.issues.map { it.comic }
        if (localSequence.size > 1) {
            _onlineSequencePool.value = localSequence
            return
        }
        sequenceJob = viewModelScope.launch(Dispatchers.IO) {
            // Busca apenas se não houver dados locais de sequência
            val fetched = searchEngine.fetchSequenceIssuesOnline(comic, _appSettings.value.hdCovers)
            _onlineSequencePool.value = fetched
        }
    }

    fun openInfoSynopsisModal(comic: ComicEntry?, recommendation: com.example.data.RecommendedComic? = null) {
        _selectedComic.value = null
        if (comic == null) {
            _infoModalComic.value = null
            _activeRecommendationContext.value = null
            loadSequenceIssuesForComic(null)
            _isSheetExpanded.value = false
            return
        }
        _activeRecommendationContext.value = recommendation
        val localized = PortugueseComicTranslator.localizeComic(comic, allowNetworkTranslation = false)
        _infoModalComic.value = localized
        loadSequenceIssuesForComic(localized)
        if (localized.synopsisPtBr.isBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                val enriched = PortugueseComicTranslator.localizeComic(comic, allowNetworkTranslation = true)
                persistTranslatedComic(enriched)
                if (_infoModalComic.value?.id == comic.id) {
                    _infoModalComic.value = enriched
                }
            }
        } else {
            persistTranslatedComic(localized)
        }
    }

    fun selectComicForSheet(comic: ComicEntry?) {
        _infoModalComic.value = null
        _activeRecommendationContext.value = null
        if (comic == null) {
            _selectedComic.value = null
            loadSequenceIssuesForComic(null)
            _isSheetExpanded.value = false
            return
        }
        val localized = PortugueseComicTranslator.localizeComic(comic, allowNetworkTranslation = false)
        _selectedComic.value = localized
        loadSequenceIssuesForComic(localized)
        if (localized.synopsisPtBr.isBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                val enriched = PortugueseComicTranslator.localizeComic(comic, allowNetworkTranslation = true)
                persistTranslatedComic(enriched)
                if (_selectedComic.value?.id == comic.id) {
                    _selectedComic.value = enriched
                }
            }
        } else {
            persistTranslatedComic(localized)
        }
    }

    fun updateSelectedComic(transform: (ComicEntry) -> ComicEntry) {
        val current = _selectedComic.value ?: return
        _selectedComic.value = transform(current)
    }

    fun setSheetExpanded(expanded: Boolean) {
        _isSheetExpanded.value = expanded
    }

    fun setShowManualModal(show: Boolean) {
        _showManualModal.value = show
        if (!show) {
            _isSheetExpanded.value = false
        }
    }

    fun openSocialShareSheet(request: SocialShareRequest) {
        _socialShareRequest.value = request.copy(sessionOwner = activeOwnerUid())
    }

    fun closeSocialShareSheet() {
        _socialShareRequest.value = null
    }

    fun updateManualForm(transform: (ManualComicForm) -> ManualComicForm) {
        _manualForm.value = transform(_manualForm.value)
    }

    /**
     * Opens the cataloging sheet for a comic:
     * - If chosenStatus == WANT_TO_READ, saves directly to Queue (Fila) without asking for rating, review, or date!
     * - Otherwise opens the sheet with rating = 0 (unless already rated in collection).
     */
    fun openCatalogSheetForComic(itemData: ComicEntry, chosenStatus: ReadingStatus) {
        _infoModalComic.value = null
        val activeRec = _activeRecommendationContext.value
        if (activeRec != null) {
            val matchesRec = (itemData.id.isNotBlank() && activeRec.comic.id == itemData.id) ||
                (itemData.externalId.isNotBlank() && activeRec.comic.externalId == itemData.externalId)
            if (!matchesRec) _activeRecommendationContext.value = null
        }
        val existing = _comics.value.firstOrNull { c ->
            (itemData.id.isNotBlank() && c.id == itemData.id) ||
                (itemData.externalId.isNotBlank() && c.externalId == itemData.externalId)
        }
        val base = existing ?: itemData
        val pageCount = base.pageCount.coerceAtLeast(0)
        val defaultFmt = _appSettings.value.defaultFormat

        if (chosenStatus == ReadingStatus.WANT_TO_READ) {
            val uid = base.id.ifBlank { base.externalId.ifBlank { "hq-${System.currentTimeMillis()}" } }
            val extId = base.externalId.ifBlank { uid }
            saveComic(
                base.copy(
                    id = uid,
                    externalId = extId,
                    status = ReadingStatus.WANT_TO_READ,
                    pageCount = pageCount,
                    currentPage = existing?.currentPage?.coerceIn(0, pageCount) ?: 0,
                    format = base.format.ifBlank { defaultFmt },
                    rating = existing?.rating ?: 0f,
                    favorite = existing?.favorite ?: false,
                    rereadCount = existing?.rereadCount ?: 0,
                    tags = existing?.tags ?: base.tags,
                    review = existing?.review ?: "",
                    readDate = existing?.readDate ?: ""
                )
            )
            return
        }

        val currentPage = when (chosenStatus) {
            ReadingStatus.READ -> pageCount
            ReadingStatus.READING -> if (base.currentPage in 1..pageCount) base.currentPage else 0
            ReadingStatus.WANT_TO_READ -> 0
        }

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val uid = base.id.ifBlank { base.externalId.ifBlank { "hq-${System.currentTimeMillis()}" } }
        val extId = base.externalId.ifBlank { uid }

        _selectedComic.value = base.copy(
            id = uid,
            externalId = extId,
            status = chosenStatus,
            pageCount = pageCount,
            currentPage = currentPage,
            format = base.format.ifBlank { defaultFmt },
            rating = existing?.rating ?: 0f, // 0 stars by default for new additions!
            tags = existing?.tags ?: emptyList(),
            review = existing?.review ?: "",
            favorite = existing?.favorite ?: false,
            rereadCount = existing?.rereadCount ?: 0,
            readDate = existing?.readDate?.ifBlank { if (_appSettings.value.autoFillReadDate) today else "" }
                ?: if (_appSettings.value.autoFillReadDate) today else ""
        )
    }

    fun updateComicCover(item: ComicEntry, url: String) {
        if (!url.startsWith("https://") || url.length > 2000) return
        val owner = activeOwnerUid()
        val old = _comics.value.firstOrNull { it.id == item.id || (item.externalId.isNotBlank() && it.externalId == item.externalId) } ?: return
        if (old.coverUrl == url) return
        val updated = old.copy(coverUrl = url, updatedAt = storage.nextComicRevision(old.updatedAt), isDirty = true)
        _comics.value = _comics.value.map { if (it.id == old.id) updated else it }
        _infoModalComic.value?.takeIf { it.id == item.id }?.let { _infoModalComic.value = it.copy(coverUrl = url) }
        if (old.id in _appSettings.value.profileFavoriteComicIds) updateSettings { settings ->
            settings.copy(profileShowcaseDetails = settings.profileShowcaseDetails + ("comic:${old.id}" to com.example.data.ProfileShowcase.comicSnapshot(updated)))
        }
        persistComicsNow(owner)
    }

    fun saveComic(itemData: ComicEntry) = saveComic(itemData, closePanels = true)

    fun saveComicInPlace(itemData: ComicEntry) = saveComic(itemData, closePanels = false)

    private fun saveComic(itemData: ComicEntry, closePanels: Boolean) {
        val uniqueId = itemData.id.ifBlank {
            itemData.externalId.ifBlank { "hq-${System.currentTimeMillis()}" }
        }
        val extId = itemData.externalId.ifBlank { uniqueId }
        val pageCount = itemData.pageCount.coerceAtLeast(0)
        val status = itemData.status
        val isWantToRead = status == ReadingStatus.WANT_TO_READ
        val isRead = status == ReadingStatus.READ
        val currentPage = when (status) {
            ReadingStatus.READ -> pageCount
            ReadingStatus.WANT_TO_READ -> 0
            ReadingStatus.READING -> itemData.currentPage.coerceIn(0, pageCount)
        }
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())

        val normTitle = PortugueseComicTranslator.translateTitleToPtBr(itemData.title.trim().ifBlank { "Sem Título" })
        val normPub = PortugueseComicTranslator.normalizePublisher(
            itemData.publisher.trim().ifBlank { "Editora" },
            normTitle,
            itemData.authors,
            itemData.genre
        )
        val normGenre = PortugueseComicTranslator.normalizeGenre(
            itemData.genre.ifBlank { "Graphic Novel" },
            normTitle,
            itemData.authors,
            normPub
        )

        val resolvedSynopsisPtBr = itemData.synopsisPtBr.ifBlank {
            val cached = PortugueseComicTranslator.getCachedTranslationForComicId(uniqueId)
                ?: PortugueseComicTranslator.getCachedTranslationForComicId(extId)
            cached?.synopsisPtBr?.ifBlank {
                if (itemData.synopsis.isNotBlank() && PortugueseComicTranslator.isPortugueseText(itemData.synopsis)) {
                    itemData.synopsis
                } else {
                    ""
                }
            } ?: if (itemData.synopsis.isNotBlank() && PortugueseComicTranslator.isPortugueseText(itemData.synopsis)) {
                itemData.synopsis
            } else {
                ""
            }
        }

        val nowMs = System.currentTimeMillis()
        val entry = itemData.copy(
            id = uniqueId,
            externalId = extId,
            title = itemData.title.trim().ifBlank { normTitle },
            titlePtBr = itemData.titlePtBr.trim().ifBlank { normTitle },
            authors = itemData.authors.trim().ifBlank { "Autor Desconhecido" },
            publisher = normPub,
            genre = normGenre,
            format = itemData.format.ifBlank { _appSettings.value.defaultFormat },
            releaseYear = if (itemData.releaseYear > 0) itemData.releaseYear else 2026,
            pageCount = pageCount,
            currentPage = currentPage,
            status = status,
            favorite = itemData.favorite,
            rereadCount = itemData.rereadCount.coerceAtLeast(0),
            rating = itemData.rating.coerceIn(0f, 5f),
            tags = itemData.tags,
            review = itemData.review,
            readDate = if (isRead) itemData.readDate.ifBlank { today } else itemData.readDate,
            addedAt = itemData.addedAt.ifBlank { nowIso },
            synopsis = itemData.synopsis.ifBlank { resolvedSynopsisPtBr },
            synopsisPtBr = resolvedSynopsisPtBr,
            updatedAt = nowMs,
            isDirty = true
        )

        val currentList = _comics.value.toMutableList()
        val idx = currentList.indexOfFirst { c ->
            c.id == entry.id || (c.externalId.isNotBlank() && c.externalId == entry.externalId)
        }
        val previousReview=currentList.getOrNull(idx)
        val revisedEntry = entry.copy(updatedAt = storage.nextComicRevision(previousReview?.updatedAt ?: 0L))
        if (idx >= 0) {
            currentList[idx] = revisedEntry
        } else {
            currentList.add(0, revisedEntry)
        }
        _comics.value = currentList
        if(previousReview?.rating!=entry.rating || previousReview?.review!=entry.review)com.example.data.CommunityAutoSync.enqueue(storage,activeOwnerUid(),revisedEntry)
        persistComicsNow(activeOwnerUid())
        val currentRecs = _exploreRecommendationState.value.recommendations
        if (currentRecs.isNotEmpty()) {
            val unowned = filterOwnedFromRecommendations(currentRecs, currentList)
            if (unowned.size != currentRecs.size) {
                _exploreRecommendationState.value = _exploreRecommendationState.value.copy(recommendations = unowned)
            }
        }
        triggerRecommendationRefreshIfNeeded(forceRefresh = false)
        if (closePanels) {
            _selectedComic.value = null
            _infoModalComic.value = null
            _activeRecommendationContext.value = null
            _showManualModal.value = false
            _isSheetExpanded.value = false
        }

        if (isRead) {
            showNotice(
                message = "\"${entry.title}\" concluída! Que tal compartilhar seu card?",
                actionLabel = "Compartilhar Card",
                onAction = {
                    openSocialShareSheet(
                        SocialShareRequest(
                            initialCardType = SocialShareCardType.COMPLETED_READING,
                            comic = entry
                        )
                    )
                    clearToast()
                }
            )
        } else {
            showNotice(
                message = if (isWantToRead) "\"${entry.title}\" adicionada à sua Fila (Quero Ler)"
                else "\"${entry.title}\" salva na Biblioteca",
                actionLabel = "Ver Biblioteca",
                onAction = {
                    if (isWantToRead) {
                        _shelfStatus.value = "WANT_TO_READ"
                        savedStateHandle["shelfStatus"] = "WANT_TO_READ"
                    }
                    switchMainTab("shelf")
                    clearToast()
                }
            )
        }
    }

    fun deleteComic(id: String) = deleteComic(id, closePanels = true)

    fun deleteComicInPlace(id: String) = deleteComic(id, closePanels = false)

    private fun deleteComic(id: String, closePanels: Boolean) {
        val removed = _comics.value.firstOrNull { it.id == id } ?: return
        _comics.value = _comics.value.filterNot { it.id == id }
        persistComicsNow(activeOwnerUid(), mapOf(id to storage.nextComicRevision(removed.updatedAt)))
        triggerRecommendationRefreshIfNeeded()
        if (closePanels) {
            _selectedComic.value = null
            _infoModalComic.value = null
            _activeRecommendationContext.value = null
        }
        showNotice("Edição removida da Biblioteca")
    }

    fun quickUpdateReadingPage(comicItem: ComicEntry, nextPage: Int) {
        if(comicItem.pageCount<=0){selectComicForSheet(comicItem);showNotice("Informe o total de páginas para atualizar o progresso.");return}
        val total = comicItem.pageCount.coerceAtLeast(1)
        val clamped = nextPage.coerceIn(0, total)
        val wasFinishedNow = clamped >= total && comicItem.status != ReadingStatus.READ
        val nextStatus = if (clamped >= total) ReadingStatus.READ else ReadingStatus.READING
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        var updatedComic: ComicEntry? = null
        _comics.value = _comics.value.map { c ->
            if (c.id == comicItem.id && (c.currentPage != clamped || c.status != nextStatus)) {
                c.copy(
                    currentPage = clamped,
                    status = nextStatus,
                    readDate = if (nextStatus == ReadingStatus.READ && c.readDate.isBlank()) today else c.readDate,
                    updatedAt = storage.nextComicRevision(c.updatedAt),
                    isDirty = true
                ).also { updatedComic = it }
            } else {
                c
            }
        }
        updatedComic?.let { target ->
            persistComicsNow(activeOwnerUid())
            if (wasFinishedNow) triggerRecommendationRefreshIfNeeded()
            if (wasFinishedNow) {
                showNotice(
                    message = "Parabéns! Você concluiu \"${target.title}\"!",
                    actionLabel = "Compartilhar Card",
                    onAction = {
                        openSocialShareSheet(
                            SocialShareRequest(
                                initialCardType = SocialShareCardType.COMPLETED_READING,
                                comic = target
                            )
                        )
                        clearToast()
                    }
                )
            }
        }
    }

    fun clearAllComics() {
        val revision = storage.nextComicRevision(_comics.value.maxOfOrNull { it.updatedAt } ?: 0L)
        _comics.value = emptyList()
        persistComicsNow(activeOwnerUid(), clearRevision = revision)
        triggerRecommendationRefreshIfNeeded()
        showNotice("Acervo limpo")
    }

    fun resetAppearanceDefaults() {
        updateSettings { prev ->
            prev.copy(
                glassLevel = 26,
                glassVariant = "regular",
                themeId = "midnightSlate",
                colorScheme = "dark",
                edgeRefraction = true,
                reduceTransparency = false,
                increaseContrast = false,
                boldText = false,
                dynamicTypeScale = 100,
                shelfColumns = 3
            )
        }
        showNotice("Aparência original restaurada")
    }

    suspend fun exportBackupJson(): String {
        val session = captureSession()
        val comics = _comics.value
        val profile = _profile.value
        val settings = _appSettings.value
        val json = withContext(Dispatchers.IO) {
            check(isCurrent(session))
            org.json.JSONObject(storage.buildBackupJsonString(comics, profile, settings, pretty = false))
                .put("personalCuration", curation.export()).toString(2)
        }
        check(isCurrent(session))
        return json
    }

    suspend fun importBackupJson(rawJson: String): Boolean {
        val session = captureSession()
        val version = persistRevision.get()
        val profile = _profile.value
        val settings = _appSettings.value
        val remote = activeCloudUid() != null
        val (restored, privateBackup) = try {
            withContext(Dispatchers.Default) {
                val root = org.json.JSONObject(rawJson)
                val personal = if (root.has("personalCuration")) curation.validateBackup(root.getJSONObject("personalCuration")) else null
                val parsed = storage.decodeBackup(root, profile, settings)
                val snapshot = if (!remote) parsed else parsed.copy(
                    comics = parsed.comics.map { it.copy(updatedAt = storage.nextComicRevision(it.updatedAt), isDirty = true) },
                    profile = parsed.profile.copy(updatedAt = storage.nextComicRevision(parsed.profile.updatedAt), isDirty = true)
                )
                snapshot to personal
            }
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (_: Exception) {
            if (isCurrent(session)) showNotice("Backup inválido ou incompatível. O acervo foi preservado.")
            return false
        }
        if (!isCurrent(session)) return false
        if (version != persistRevision.get()) {
            showNotice("Seu acervo mudou. Selecione o backup novamente.")
            return false
        }
        // Finish atomically in the ViewModel even if the settings route is dismissed.
        return viewModelScope.async {
            if (!isCurrent(session) || version != persistRevision.get()) return@async false
            val revision = persistRevision.incrementAndGet()
            persistJob?.cancel()
            val success = withContext(Dispatchers.IO) {
                storage.saveState(restored.comics, restored.profile, restored.settings, session.owner,
                    durableProfileEdit = true, canCommit = { isCurrent(session) && persistRevision.get() == revision })
            }
            if (!isCurrent(session)) return@async false
            if (!success || persistRevision.get() != revision) {
                showNotice("O acervo mudou durante a importação. Revise os dados e tente novamente.")
                return@async false
            }
            _comics.value = restored.comics
            _profile.value = restored.profile
            _appSettings.value = restored.settings
            com.example.reading.ReadingLiveActivity.refreshAsync(appContext)
            QuadrinheiroWidgetsSync.refreshAllWidgetsAsync(appContext)
            if (session.owner != "guest_local") QuadrinheiroSyncWorker.enqueueDirtySync(appContext, session.owner)
            triggerRecommendationRefreshIfNeeded()
            val listsReady = privateBackup == null || curation.restore(privateBackup, session.owner)
            if (isCurrent(session)) showNotice(if (listsReady) "Backup restaurado com sucesso"
                else "Acervo restaurado. Listas pendentes. Abra Listas para tentar de novo.")
            true
        }.await()
    }

    fun buildAndroidZipBytes(): ByteArray {
        return storage.buildStandaloneIOS27ZipBytes(_comics.value, _profile.value, _appSettings.value)
    }

    /**
     * Restaura assincronamente as recomendações salvas em filesDir sem bloquear a Main Thread
     * e sem depender da sincronização remota do Firestore.
     */
    suspend fun hydrateRecommendationsForActiveAccountAsync() = withContext(Dispatchers.Main.immediate) {
        val session = captureSession()
        curation.awaitLocal()
        if (!isCurrent(session) || !curation.isReady(session.owner)) return@withContext
        if (restoringRecommendationSession == session) return@withContext
        restoringRecommendationSession = session
        val snapshot = try {
            withContext(Dispatchers.IO) { storage.loadAccountRecommendationsSnapshot(session.owner) }
        } finally {
            if (restoringRecommendationSession == session) restoringRecommendationSession = null
        }
        if (!isCurrent(session)) return@withContext
        restoredRecommendationSession = session
        if (snapshot != null && recommendationJob?.isActive != true && !_exploreRecommendationState.value.hasComputed) {
            val fingerprint = recommendationFingerprint()
            val matches = !snapshot.isLegacyProvisional && snapshot.tasteFingerprint == fingerprint
            val universe = _profile.value.favoriteUniverse
            if (matches || snapshot.favoriteUniverse == universe || (snapshot.favoriteUniverse == null && universe.isBlank())) {
                _exploreRecommendationState.value = ExploreRecommendationUiState(
                    ownerUid = session.owner,
                    recommendations = filterOwnedFromRecommendations(snapshot.recommendations.filter {
                        com.example.data.PersonalizedDiscovery.verifiedCandidate(it.comic) != null
                    }, _comics.value),
                    favoriteUniverse = universe,
                    tasteFingerprint = snapshot.tasteFingerprint,
                    isLegacyProvisional = !matches,
                    hasComputed = matches
                )
            }
        }
        triggerRecommendationRefreshIfNeeded()
    }

    private fun filterOwnedFromRecommendations(
        recs: List<com.example.data.RecommendedComic>,
        library: List<ComicEntry>
    ): List<com.example.data.RecommendedComic> {
        val ownedIds = library.flatMap { listOf(it.id, it.externalId) }.filter { it.isNotBlank() }.toSet()
        val ownedWorks = library.map(com.example.data.PersonalizedDiscovery::recommendationWorkKey).toSet()
        val feedback = curationFeedback()
        return recs.filter { rec ->
            !feedback.hides(rec.comic) && rec.comic.id !in ownedIds && rec.comic.externalId !in ownedIds &&
                com.example.data.PersonalizedDiscovery.recommendationWorkKey(rec.comic) !in ownedWorks
        }
    }

    private fun recommendationFingerprint() = com.example.data.PersonalizedDiscovery.computeCanonicalTasteFingerprint(
        _comics.value, _appSettings.value, _profile.value.favoriteUniverse, curationFeedback()
    )

    private fun observeRecommendationConnectivity() = viewModelScope.launch {
        kotlinx.coroutines.flow.callbackFlow<Boolean> {
            val manager = appContext.getSystemService(android.net.ConnectivityManager::class.java)
            if (manager == null) {
                close()
                return@callbackFlow
            }
            val observer = object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: android.net.Network, caps: android.net.NetworkCapabilities) {
                    trySend(caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED))
                }
                override fun onLost(network: android.net.Network) {
                    trySend(false)
                }
            }
            manager.registerDefaultNetworkCallback(observer)
            awaitClose { manager.unregisterNetworkCallback(observer) }
        }.distinctUntilChanged().collect { online ->
            if (online && recommendationJob?.isActive != true && !_exploreRecommendationState.value.hasComputed) {
                refreshRecommendations(forceRefresh = true)
            }
        }
    }

    private data class RecommendationRequest(val session: SessionStamp, val fingerprint: String)
    @Volatile private var activeRecommendationRequest: RecommendationRequest? = null
    private var lastRecommendationFailureAt = 0L

    fun triggerRecommendationRefreshIfNeeded(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            refreshRecommendations(forceRefresh)
        }
    }

    private fun refreshRecommendations(forceRefresh: Boolean) {
        val session = captureSession()
        if (!_isLocalRestoreComplete.value || !curation.isReady(session.owner)) return
        // A validated network can be reported before disk restoration finishes.
        // Let local cards arrive first, even if the provider is slow or offline.
        if (restoredRecommendationSession != session) {
            if (restoringRecommendationSession != session) {
                viewModelScope.launch { hydrateRecommendationsForActiveAccountAsync() }
            }
            return
        }
        val library = _comics.value
        val settings = _appSettings.value
        val universe = _profile.value.favoriteUniverse
        val feedback = curationFeedback()
        val fingerprint = recommendationFingerprint()
        val request = RecommendationRequest(session, fingerprint)
        val existing = _exploreRecommendationState.value
        if (!forceRefresh) {
            if (activeRecommendationRequest == request && recommendationJob?.isActive == true) return
            if (existing.ownerUid == session.owner && existing.tasteFingerprint == fingerprint && existing.hasComputed) return
            if (activeRecommendationRequest == request && android.os.SystemClock.elapsedRealtime() - lastRecommendationFailureAt < 30_000L) return
        }

        recommendationJob?.cancel()
        activeRecommendationRequest = request
        val compatible = existing.ownerUid == session.owner && existing.favoriteUniverse == universe
        val provisional = if (compatible) filterOwnedFromRecommendations(existing.recommendations, library) else emptyList()
        _exploreRecommendationState.value = ExploreRecommendationUiState(
            ownerUid = session.owner,
            recommendations = provisional,
            favoriteUniverse = universe,
            tasteFingerprint = if (compatible) existing.tasteFingerprint else "",
            isRefreshing = true,
            isLegacyProvisional = provisional.isNotEmpty()
        )
        fun stillCurrent() = isCurrent(session) && activeRecommendationRequest === request
        recommendationJob = viewModelScope.launch {
            try {
                val (verified, coverage) = withContext(Dispatchers.IO) {
                    val taste = com.example.data.PersonalizedDiscovery.extractTasteProfile(library, settings, universe, feedback)
                    val retrieved = com.example.data.RecommendationCandidateRetriever.retrieveCandidateResult(
                        taste, com.example.data.MultiApiSearchEngine(), session.owner
                    )
                    val ranked = com.example.data.PersonalizedDiscovery.recommendWithReasons(
                        catalog = retrieved.items, library = library, favoriteUniverse = universe,
                        settings = settings, feedback = feedback
                    ).take(42)
                    val enriched = com.example.data.FirebaseAiRecommendationEnhancer.enhanceOrFallback(
                        taste, ranked, appContext, settings.aiRecommendationsEnabled
                    )
                    val filtered = com.example.data.RecommendationCoverCheck.filter(appContext, enriched)
                    val required = minOf(ranked.size, com.example.data.RecommendationCoverCheck.INITIAL_FAST_BATCH_TARGET)
                    val coverage = when {
                        ranked.isNotEmpty() && filtered.isEmpty() -> MultiApiSearchEngine.SearchCoverage.UNAVAILABLE
                        retrieved.coverage == MultiApiSearchEngine.SearchCoverage.COMPLETE && filtered.size < required ->
                            MultiApiSearchEngine.SearchCoverage.PARTIAL
                        else -> retrieved.coverage
                    }
                    filtered to coverage
                }
                if (!stillCurrent() || recommendationFingerprint() != fingerprint) return@launch
                val visible = filterOwnedFromRecommendations(verified, _comics.value)
                if (coverage != MultiApiSearchEngine.SearchCoverage.COMPLETE) {
                    lastRecommendationFailureAt = android.os.SystemClock.elapsedRealtime()
                    _exploreRecommendationState.value = _exploreRecommendationState.value.copy(
                        recommendations = visible.ifEmpty { filterOwnedFromRecommendations(provisional, _comics.value) },
                        isLegacyProvisional = true,
                        coverage = coverage
                    )
                    return@launch
                }
                val saved = withContext(Dispatchers.IO) {
                    storage.saveAccountRecommendationsSnapshot(
                        ownerUid = session.owner, tasteFingerprint = fingerprint, items = visible,
                        libraryCount = library.size, favoriteUniverse = universe, canCommit = ::stillCurrent
                    )
                }
                if (!stillCurrent() || recommendationFingerprint() != fingerprint) return@launch
                _exploreRecommendationState.value = ExploreRecommendationUiState(
                    ownerUid = session.owner,
                    recommendations = visible,
                    favoriteUniverse = universe,
                    tasteFingerprint = fingerprint,
                    hasComputed = true,
                    coverage = coverage
                )
                if (saved) {
                    _appSettings.value = _appSettings.value.copy(
                        cachedRecommendationsJson = com.example.data.PersonalizedDiscovery.encodeCachedRecommendations(visible),
                        recommendationTasteHash = fingerprint
                    )
                    persistAll(session.owner)
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (stillCurrent()) {
                    lastRecommendationFailureAt = android.os.SystemClock.elapsedRealtime()
                    _exploreRecommendationState.value = _exploreRecommendationState.value.copy(
                        coverage = MultiApiSearchEngine.SearchCoverage.UNAVAILABLE
                    )
                }
            } finally {
                if (stillCurrent()) {
                    _exploreRecommendationState.value = _exploreRecommendationState.value.copy(
                        isRefreshing = false
                    )
                }
            }
        }
    }
}
