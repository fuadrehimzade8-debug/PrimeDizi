package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.firebase.signOutUser
import com.example.data.model.PlaybackRequest
import com.example.data.model.UiState
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.UserSettings
import com.example.data.repository.CatalogRepository
import com.example.data.repository.ChannelLiveRepository
import com.example.data.repository.MediaUploadRepository
import com.example.data.repository.UserLibraryRepository
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CatalogExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryProfileScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.TitleDetailScreen
import com.example.ui.theme.PrimeBlue
import com.example.ui.theme.PrimeDiziTheme
import com.example.viewmodel.DetailViewModel
import com.example.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val LIVE = "live"
    const val LIBRARY = "library"
    const val ADMIN = "admin"
    const val NOTIFICATIONS = "notifications"
    const val DETAIL = "detail/{titleId}"
    const val PLAYER = "player"

    fun detail(titleId: String) = "detail/${Uri.encode(titleId)}"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PrimeDiziApp()
        }
    }
}

@Composable
fun PrimeDiziApp(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { UserPreferencesRepository(context.applicationContext) }
    val settings by prefsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())
    val strings = remember(settings.language) { stringsFor(settings.language) }

    var currentUser by remember { mutableStateOf(auth.currentUser) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    CompositionLocalProvider(LocalAppStrings provides strings) {
        PrimeDiziTheme(nightModeStyle = settings.nightMode) {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    currentLanguage = settings.language,
                    onLanguageChange = { lang -> scope.launch { prefsRepo.setLanguage(lang) } },
                    onAuthSuccess = { currentUser = auth.currentUser }
                )
            } else {
                key(user.uid) {
                    AuthenticatedPrimeDiziScaffold(
                        currentUserId = user.uid,
                        fallbackEmail = user.email.orEmpty(),
                        fallbackName = user.displayName ?: "PrimeDizi",
                        fallbackPhoto = user.photoUrl?.toString().orEmpty()
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedPrimeDiziScaffold(
    currentUserId: String,
    fallbackEmail: String,
    fallbackName: String,
    fallbackPhoto: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainViewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                MainViewModel(
                    catalogRepo = CatalogRepository(db),
                    channelRepo = ChannelLiveRepository(db),
                    userRepo = UserLibraryRepository(db),
                    prefsRepo = UserPreferencesRepository(app),
                    uploadRepo = MediaUploadRepository(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val userProfile by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val isAdmin by mainViewModel.isAdmin.collectAsStateWithLifecycle()
    val titlesState by mainViewModel.titlesState.collectAsStateWithLifecycle()
    val channelsState by mainViewModel.channelsState.collectAsStateWithLifecycle()
    val watchlistState by mainViewModel.watchlistState.collectAsStateWithLifecycle()
    val historyState by mainViewModel.historyState.collectAsStateWithLifecycle()
    val playlistsState by mainViewModel.playlistsState.collectAsStateWithLifecycle()
    val subscriptionsState by mainViewModel.subscriptionsState.collectAsStateWithLifecycle()
    val notificationsState by mainViewModel.notificationsState.collectAsStateWithLifecycle()
    val adminUsersState by mainViewModel.adminUsersState.collectAsStateWithLifecycle()
    val selectedLiveChannelId by mainViewModel.selectedLiveChannelId.collectAsStateWithLifecycle()
    val selectedChannelSchedule by mainViewModel.selectedChannelSchedule.collectAsStateWithLifecycle()
    val selectedChannelChat by mainViewModel.selectedChannelChat.collectAsStateWithLifecycle()
    val uploadProgress by mainViewModel.uploadProgress.collectAsStateWithLifecycle()
    val uploadedMediaUrl by mainViewModel.uploadedMediaUrl.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(mainViewModel) {
        mainViewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route

    var activePlaybackRequest by remember { mutableStateOf<PlaybackRequest?>(null) }

    val topLevelRoutes = listOfNotNull(
        Triple(Routes.HOME, strings.navHome, Icons.Default.Home),
        Triple(Routes.EXPLORE, strings.navExplore, Icons.Default.Explore),
        Triple(Routes.LIVE, strings.navLive, Icons.Default.LiveTv),
        Triple(Routes.LIBRARY, strings.navLibrary, Icons.Default.VideoLibrary),
        if (isAdmin) Triple(Routes.ADMIN, strings.navAdmin, Icons.Default.AdminPanelSettings) else null
    )
    val showBottomOrRailNav = currentRoute in topLevelRoutes.map { it.first }

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openPlayer: (PlaybackRequest) -> Unit = { req ->
        activePlaybackRequest = req
        navController.navigate(Routes.PLAYER)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            bottomBar = {
                if (showBottomOrRailNav && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        topLevelRoutes.forEach { (route, label, icon) ->
                            NavigationBarItem(
                                selected = currentRoute == route,
                                onClick = { navigateTopLevel(route) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = PrimeBlue,
                                    indicatorColor = PrimeBlue
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showBottomOrRailNav && useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        topLevelRoutes.forEach { (route, label, icon) ->
                            NavigationRailItem(
                                selected = currentRoute == route,
                                onClick = { navigateTopLevel(route) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            titlesState = titlesState,
                            channelsState = channelsState,
                            historyState = historyState,
                            watchlistState = watchlistState,
                            notificationsState = notificationsState,
                            userPhotoUrl = userProfile?.photoUrl?.ifBlank { fallbackPhoto } ?: fallbackPhoto,
                            isAdmin = isAdmin,
                            onTitleClick = { id -> navController.navigate(Routes.detail(id)) },
                            onPlayRequest = openPlayer,
                            onToggleWatchLater = { title -> mainViewModel.toggleWatchLater(title) },
                            onChannelClick = { ch ->
                                mainViewModel.selectLiveChannel(ch.id)
                                navigateTopLevel(Routes.LIVE)
                            },
                            onSearchClick = { navigateTopLevel(Routes.EXPLORE) },
                            onNotificationsClick = { navController.navigate(Routes.NOTIFICATIONS) },
                            onProfileClick = { navigateTopLevel(Routes.LIBRARY) },
                            onSeedCatalogClick = { mainViewModel.seedStarterCatalog() },
                            onAdminClick = { navigateTopLevel(Routes.ADMIN) }
                        )
                    }

                    composable(Routes.EXPLORE) {
                        CatalogExploreScreen(
                            titlesState = titlesState,
                            onTitleClick = { id -> navController.navigate(Routes.detail(id)) }
                        )
                    }

                    composable(Routes.LIVE) {
                        LiveTvScreen(
                            channelsState = channelsState,
                            selectedChannelId = selectedLiveChannelId,
                            schedule = selectedChannelSchedule,
                            chatMessages = selectedChannelChat,
                            subscriptionsState = subscriptionsState,
                            preferredQuality = settings.preferredQuality,
                            subtitlesEnabled = settings.subtitlesEnabled,
                            currentUserId = currentUserId,
                            isAdmin = isAdmin,
                            onSelectChannel = { cid -> mainViewModel.selectLiveChannel(cid) },
                            onToggleSubscribe = { ch -> mainViewModel.toggleChannelSubscription(ch) },
                            onSendChat = { cid, text -> mainViewModel.sendLiveChat(cid, text) },
                            onDeleteChat = { cid, mid -> mainViewModel.deleteLiveChatMessage(cid, mid) },
                            onQualityChanged = { q -> mainViewModel.setPreferredQuality(q) },
                            onSubtitlesChanged = { en -> mainViewModel.setSubtitlesEnabled(en) }
                        )
                    }

                    composable(Routes.LIBRARY) {
                        val allTitles = (titlesState as? UiState.Success)?.data.orEmpty()
                        LibraryProfileScreen(
                            userProfile = userProfile,
                            fallbackEmail = fallbackEmail,
                            fallbackName = fallbackName,
                            fallbackPhoto = fallbackPhoto,
                            settings = settings,
                            watchlistState = watchlistState,
                            historyState = historyState,
                            playlistsState = playlistsState,
                            subscriptionsState = subscriptionsState,
                            allTitles = allTitles,
                            onTitleClick = { id -> navController.navigate(Routes.detail(id)) },
                            onPlayRequest = openPlayer,
                            onDeleteHistory = { hid -> mainViewModel.deleteHistoryItem(hid) },
                            onCreatePlaylist = { n, d -> mainViewModel.createPlaylist(n, d) },
                            onDeletePlaylist = { pid -> mainViewModel.deletePlaylist(pid) },
                            onUpdateProfile = { name, photo -> mainViewModel.updateProfile(name, photo) },
                            onSetLanguage = { lang -> mainViewModel.setLanguage(lang) },
                            onSetNightMode = { mode -> mainViewModel.setNightMode(mode) },
                            onSetQuality = { q -> mainViewModel.setPreferredQuality(q) },
                            onSignOut = {
                                signOutUser(credentialManager, scope)
                            }
                        )
                    }

                    composable(Routes.ADMIN) {
                        if (isAdmin) {
                            AdminPanelScreen(
                                titlesState = titlesState,
                                channelsState = channelsState,
                                usersState = adminUsersState,
                                uploadEndpoint = settings.adminUploadEndpoint,
                                uploadProgress = uploadProgress,
                                uploadedMediaUrl = uploadedMediaUrl,
                                onSeedStarterCatalog = { mainViewModel.seedStarterCatalog() },
                                onSaveTitle = { t, id -> mainViewModel.saveTitle(t, id) },
                                onDeleteTitle = { id -> mainViewModel.deleteTitle(id) },
                                onSaveEpisode = { ep, id -> mainViewModel.saveEpisode(ep, id) },
                                onSaveChannel = { ch, id -> mainViewModel.saveChannel(ch, id) },
                                onToggleChannelLive = { cid, live -> mainViewModel.toggleChannelLive(cid, live) },
                                onDeleteChannel = { cid -> mainViewModel.deleteChannel(cid) },
                                onAddScheduleProgram = { prog -> mainViewModel.addScheduleProgram(prog) },
                                onSetUserAdmin = { u, admin -> mainViewModel.setUserAdmin(u, admin) },
                                onSetUserBanned = { uid, banned -> mainViewModel.setUserBanned(uid, banned) },
                                onSetUploadEndpoint = { ep -> mainViewModel.setAdminUploadEndpoint(ep) },
                                onUploadMediaFile = { ctx, ep, uri -> mainViewModel.uploadMediaFile(ctx, ep, uri) }
                            )
                        }
                    }

                    composable(Routes.NOTIFICATIONS) {
                        NotificationsScreen(
                            notificationsState = notificationsState,
                            onBackClick = { navController.popBackStack() },
                            onNotificationClick = { notif ->
                                mainViewModel.markNotificationRead(notif.id)
                                if (notif.targetTitleId.isNotBlank()) {
                                    navController.navigate(Routes.detail(notif.targetTitleId))
                                }
                            }
                        )
                    }

                    composable(
                        route = Routes.DETAIL,
                        arguments = listOf(navArgument("titleId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val titleId = Uri.decode(backStackEntry.arguments?.getString("titleId").orEmpty())
                        val detailVm: DetailViewModel = viewModel(
                            key = "${currentUserId}_$titleId",
                            factory = viewModelFactory {
                                initializer {
                                    val app = checkNotNull(this[APPLICATION_KEY])
                                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                    DetailViewModel(CatalogRepository(db), titleId, currentUserId)
                                }
                            }
                        )
                        TitleDetailScreen(
                            detailViewModel = detailVm,
                            watchlistState = watchlistState,
                            historyState = historyState,
                            playlistsState = playlistsState,
                            channelsState = channelsState,
                            subscriptionsState = subscriptionsState,
                            currentUserName = userProfile?.displayName?.ifBlank { fallbackName } ?: fallbackName,
                            currentUserPhoto = userProfile?.photoUrl?.ifBlank { fallbackPhoto } ?: fallbackPhoto,
                            isAdmin = isAdmin,
                            onBackClick = { navController.popBackStack() },
                            onPlayRequest = openPlayer,
                            onToggleFavorite = { t -> mainViewModel.toggleFavorite(t) },
                            onToggleWatchLater = { t -> mainViewModel.toggleWatchLater(t) },
                            onToggleChannelSubscription = { ch -> mainViewModel.toggleChannelSubscription(ch) },
                            onTogglePlaylistTitle = { pl, tid -> mainViewModel.toggleTitleInPlaylist(pl, tid) },
                            onCreatePlaylist = { n, d, tid -> mainViewModel.createPlaylist(n, d, tid) }
                        )
                    }

                    composable(Routes.PLAYER) {
                        val req = activePlaybackRequest
                        if (req == null) {
                            LaunchedEffect(Unit) { navController.popBackStack() }
                        } else {
                            val detailVm: DetailViewModel? = if (req.titleId.isNotBlank() && !req.isLive) {
                                viewModel(
                                    key = "${currentUserId}_player_${req.titleId}",
                                    factory = viewModelFactory {
                                        initializer {
                                            val app = checkNotNull(this[APPLICATION_KEY])
                                            val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                            DetailViewModel(CatalogRepository(db), req.titleId, currentUserId)
                                        }
                                    }
                                )
                            } else null

                            PlayerScreen(
                                initialRequest = req,
                                detailViewModel = detailVm,
                                initialQuality = settings.preferredQuality,
                                initialSubtitlesEnabled = settings.subtitlesEnabled,
                                onQualityChanged = { q -> mainViewModel.setPreferredQuality(q) },
                                onSubtitlesChanged = { en -> mainViewModel.setSubtitlesEnabled(en) },
                                onProgressUpdate = { currentReq, posMs, durMs ->
                                    if (!currentReq.isLive && !currentReq.isTrailer) {
                                        mainViewModel.saveWatchProgress(
                                            titleId = currentReq.titleId,
                                            episodeId = currentReq.episodeId,
                                            titleName = currentReq.titleName,
                                            episodeTitle = currentReq.subtitleName,
                                            posterUrl = currentReq.posterUrl,
                                            videoUrl = currentReq.videoUrl,
                                            positionMs = posMs,
                                            durationMs = durMs
                                        )
                                    }
                                },
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
