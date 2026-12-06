package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.DemoMessengerBackend
import com.example.data.FirebaseMessengerBackend
import com.example.data.MessengerBackend
import com.example.data.MessengerRepository
import com.example.data.UserDirectoryEntry
import com.example.data.attemptAutoSignIn
import com.example.data.authStateFlow
import com.example.data.checkPendingFirebaseAuthResult
import com.example.data.signOutUser
import com.example.ui.ChatThreadViewModel
import com.example.ui.MessengerViewModel
import com.example.ui.components.NewChatBottomSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.ChatsTabScreen
import com.example.ui.screens.PeopleTabScreen
import com.example.ui.screens.ProfileTabScreen
import com.example.ui.theme.PulseChatTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_CHATS = "chats"
private const val ROUTE_PEOPLE = "people"
private const val ROUTE_PROFILE = "profile"
private const val ROUTE_CHAT_THREAD = "chat/{conversationId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PulseChatTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    var isDemoMode by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        checkPendingFirebaseAuthResult(scope = this)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = this
        )
    }

    val user = currentUser
    when {
        user != null -> {
            isDemoMode = false
            key(user.uid) {
                val firebaseBackend = remember(user.uid) {
                    val db = FirebaseFirestore.getInstance(
                        context.applicationContext.getString(R.string.firestore_database_id)
                    )
                    FirebaseMessengerBackend(MessengerRepository(db))
                }
                val scope = rememberCoroutineScope()
                MessengerShell(
                    userId = user.uid,
                    displayName = user.displayName ?: "PulseChat User",
                    email = user.email,
                    photoUrl = user.photoUrl?.toString(),
                    isDemoMode = false,
                    backend = firebaseBackend,
                    onSignOut = { vm ->
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope,
                            onBeforeFirebaseSignOut = { vm.goOfflineBeforeSignOut() }
                        )
                    }
                )
            }
        }

        isDemoMode -> {
            BackHandler { isDemoMode = false }
            key(DemoMessengerBackend.DEMO_USER_ID) {
                val demoBackend = remember { DemoMessengerBackend() }
                MessengerShell(
                    userId = DemoMessengerBackend.DEMO_USER_ID,
                    displayName = DemoMessengerBackend.DEMO_USER_NAME,
                    email = DemoMessengerBackend.DEMO_USER_EMAIL,
                    photoUrl = null,
                    isDemoMode = true,
                    backend = demoBackend,
                    onSignOut = { isDemoMode = false }
                )
            }
        }

        else -> {
            AuthScreen(
                onAuthSuccess = {},
                onDemoLoginClick = { isDemoMode = true }
            )
        }
    }
}

@Composable
private fun MessengerShell(
    userId: String,
    displayName: String,
    email: String?,
    photoUrl: String?,
    isDemoMode: Boolean,
    backend: MessengerBackend,
    onSignOut: (MessengerViewModel) -> Unit
) {
    val context = LocalContext.current
    val sessionKey = if (isDemoMode) "demo:$userId" else "auth:$userId"

    val messengerViewModel: MessengerViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer {
                MessengerViewModel(backend, userId)
            }
        }
    )

    LaunchedEffect(sessionKey) {
        messengerViewModel.syncSignedInProfile(
            displayName = displayName,
            email = email,
            photoUrl = photoUrl
        )
    }

    val ownProfile by messengerViewModel.ownProfile.collectAsStateWithLifecycle()
    val ownPrivateProfile by messengerViewModel.ownPrivateProfile.collectAsStateWithLifecycle()
    val conversationsState by messengerViewModel.filteredConversationsState.collectAsStateWithLifecycle()
    val directoryState by messengerViewModel.directoryState.collectAsStateWithLifecycle()
    val otherPeople by messengerViewModel.otherPeople.collectAsStateWithLifecycle()
    val filteredPeople by messengerViewModel.filteredPeople.collectAsStateWithLifecycle()
    val unreadCount by messengerViewModel.unreadConversationCount.collectAsStateWithLifecycle()
    val searchQuery by messengerViewModel.searchQuery.collectAsStateWithLifecycle()
    val peopleQuery by messengerViewModel.peopleQuery.collectAsStateWithLifecycle()
    val feedbackMessage by messengerViewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isBusy by messengerViewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showNewChatSheet by remember { mutableStateOf(false) }
    var selectedTabletConversationId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        messengerViewModel.clearFeedback()
    }

    val effectiveSelf = remember(ownProfile, userId, displayName, photoUrl) {
        ownProfile ?: UserDirectoryEntry(
            uid = userId,
            displayName = displayName,
            photoUrl = photoUrl
        )
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_CHATS

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        if (isExpanded) {
            var activeTab by rememberSaveable { mutableStateOf(ROUTE_CHATS) }
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isDemoMode) {
                        DemoPreviewBanner()
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            NavigationRailItem(
                                selected = activeTab == ROUTE_CHATS,
                                onClick = { activeTab = ROUTE_CHATS },
                                icon = {
                                    ChatsTabIcon(selected = activeTab == ROUTE_CHATS, unreadCount = unreadCount)
                                },
                                label = { Text(stringResource(R.string.tab_chats)) },
                                modifier = Modifier.testTag("nav_chats")
                            )
                            NavigationRailItem(
                                selected = activeTab == ROUTE_PEOPLE,
                                onClick = { activeTab = ROUTE_PEOPLE },
                                icon = {
                                    Icon(
                                        imageVector = if (activeTab == ROUTE_PEOPLE) Icons.Rounded.People else Icons.Outlined.PeopleOutline,
                                        contentDescription = stringResource(R.string.tab_people)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_people)) },
                                modifier = Modifier.testTag("nav_people")
                            )
                            NavigationRailItem(
                                selected = activeTab == ROUTE_PROFILE,
                                onClick = { activeTab = ROUTE_PROFILE },
                                icon = {
                                    Icon(
                                        imageVector = if (activeTab == ROUTE_PROFILE) Icons.Rounded.Person else Icons.Outlined.PersonOutline,
                                        contentDescription = stringResource(R.string.tab_profile)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_profile)) },
                                modifier = Modifier.testTag("nav_profile")
                            )
                        }

                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        when (activeTab) {
                            ROUTE_CHATS -> {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    ChatsTabScreen(
                                        currentUserId = userId,
                                        ownProfile = effectiveSelf,
                                        conversationsState = conversationsState,
                                        people = otherPeople,
                                        searchQuery = searchQuery,
                                        selectedConversationId = selectedTabletConversationId,
                                        onSearchQueryChange = messengerViewModel::updateSearchQuery,
                                        onConversationClick = { convId ->
                                            selectedTabletConversationId = convId
                                        },
                                        onActivePersonClick = { peer ->
                                            messengerViewModel.openDirectChat(
                                                peer = peer,
                                                fallbackName = effectiveSelf.displayName,
                                                fallbackPhotoUrl = effectiveSelf.photoUrl
                                            ) { convId ->
                                                selectedTabletConversationId = convId
                                            }
                                        },
                                        onNewChatClick = { showNewChatSheet = true },
                                        modifier = Modifier.width(360.dp)
                                    )
                                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    val activeConvId = selectedTabletConversationId
                                    if (activeConvId != null) {
                                        key("$sessionKey:$activeConvId") {
                                            val threadVm: ChatThreadViewModel = viewModel(
                                                key = "$sessionKey:$activeConvId",
                                                factory = viewModelFactory {
                                                    initializer {
                                                        ChatThreadViewModel(
                                                            backend,
                                                            userId,
                                                            activeConvId
                                                        )
                                                    }
                                                }
                                            )
                                            ChatThreadScreen(
                                                viewModel = threadVm,
                                                ownProfile = effectiveSelf,
                                                people = otherPeople,
                                                showBackButton = false,
                                                applyBottomNavInsets = false,
                                                onBackClick = { selectedTabletConversationId = null },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Forum,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                                    modifier = Modifier.size(64.dp)
                                                )
                                                Spacer(modifier = Modifier.height(12.dp))
                                                Text(
                                                    text = stringResource(R.string.select_chat_prompt),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            ROUTE_PEOPLE -> {
                                PeopleTabScreen(
                                    directoryState = directoryState,
                                    filteredPeople = filteredPeople,
                                    searchQuery = peopleQuery,
                                    onSearchQueryChange = messengerViewModel::updatePeopleQuery,
                                    onPersonClick = { peer ->
                                        messengerViewModel.openDirectChat(
                                            peer = peer,
                                            fallbackName = effectiveSelf.displayName,
                                            fallbackPhotoUrl = effectiveSelf.photoUrl
                                        ) { convId ->
                                            selectedTabletConversationId = convId
                                            activeTab = ROUTE_CHATS
                                        }
                                    },
                                    onCreateGroupClick = { showNewChatSheet = true }
                                )
                            }

                            ROUTE_PROFILE -> {
                                ProfileTabScreen(
                                    ownProfile = ownProfile,
                                    ownPrivateProfile = ownPrivateProfile,
                                    fallbackName = displayName,
                                    fallbackEmail = email,
                                    fallbackPhotoUrl = photoUrl,
                                    isBusy = isBusy,
                                    onSaveProfile = { name, bio, online, discoverable, readReceipts ->
                                        messengerViewModel.saveProfileSettings(
                                            displayName = name,
                                            bio = bio,
                                            online = online,
                                            discoverable = discoverable,
                                            readReceiptsEnabled = readReceipts,
                                            successMessage = context.getString(R.string.profile_saved)
                                        )
                                    },
                                    onSignOutClick = { onSignOut(messengerViewModel) }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val isTopLevelTab = currentRoute == ROUTE_CHATS ||
                currentRoute == ROUTE_PEOPLE ||
                currentRoute == ROUTE_PROFILE

            Scaffold(
                contentWindowInsets = if (isTopLevelTab) {
                    WindowInsets.safeDrawing
                } else {
                    WindowInsets(0, 0, 0, 0)
                },
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (isTopLevelTab) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_CHATS,
                                onClick = {
                                    navController.navigate(ROUTE_CHATS) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    ChatsTabIcon(
                                        selected = currentRoute == ROUTE_CHATS,
                                        unreadCount = unreadCount
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_chats)) },
                                modifier = Modifier.testTag("nav_chats")
                            )
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_PEOPLE,
                                onClick = {
                                    navController.navigate(ROUTE_PEOPLE) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (currentRoute == ROUTE_PEOPLE) Icons.Rounded.People else Icons.Outlined.PeopleOutline,
                                        contentDescription = stringResource(R.string.tab_people)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_people)) },
                                modifier = Modifier.testTag("nav_people")
                            )
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_PROFILE,
                                onClick = {
                                    navController.navigate(ROUTE_PROFILE) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (currentRoute == ROUTE_PROFILE) Icons.Rounded.Person else Icons.Outlined.PersonOutline,
                                        contentDescription = stringResource(R.string.tab_profile)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_profile)) },
                                modifier = Modifier.testTag("nav_profile")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isDemoMode && isTopLevelTab) {
                        DemoPreviewBanner()
                    }
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_CHATS,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        composable(ROUTE_CHATS) {
                            ChatsTabScreen(
                                currentUserId = userId,
                                ownProfile = effectiveSelf,
                                conversationsState = conversationsState,
                                people = otherPeople,
                                searchQuery = searchQuery,
                                selectedConversationId = null,
                                onSearchQueryChange = messengerViewModel::updateSearchQuery,
                                onConversationClick = { convId ->
                                    navController.navigate("chat/$convId")
                                },
                                onActivePersonClick = { peer ->
                                    messengerViewModel.openDirectChat(
                                        peer = peer,
                                        fallbackName = effectiveSelf.displayName,
                                        fallbackPhotoUrl = effectiveSelf.photoUrl
                                    ) { convId ->
                                        navController.navigate("chat/$convId")
                                    }
                                },
                                onNewChatClick = { showNewChatSheet = true }
                            )
                        }

                        composable(ROUTE_PEOPLE) {
                            PeopleTabScreen(
                                directoryState = directoryState,
                                filteredPeople = filteredPeople,
                                searchQuery = peopleQuery,
                                onSearchQueryChange = messengerViewModel::updatePeopleQuery,
                                onPersonClick = { peer ->
                                    messengerViewModel.openDirectChat(
                                        peer = peer,
                                        fallbackName = effectiveSelf.displayName,
                                        fallbackPhotoUrl = effectiveSelf.photoUrl
                                    ) { convId ->
                                        navController.navigate("chat/$convId")
                                    }
                                },
                                onCreateGroupClick = { showNewChatSheet = true }
                            )
                        }

                        composable(ROUTE_PROFILE) {
                            ProfileTabScreen(
                                ownProfile = ownProfile,
                                ownPrivateProfile = ownPrivateProfile,
                                fallbackName = displayName,
                                fallbackEmail = email,
                                fallbackPhotoUrl = photoUrl,
                                isBusy = isBusy,
                                onSaveProfile = { name, bio, online, discoverable, readReceipts ->
                                    messengerViewModel.saveProfileSettings(
                                        displayName = name,
                                        bio = bio,
                                        online = online,
                                        discoverable = discoverable,
                                        readReceiptsEnabled = readReceipts,
                                        successMessage = context.getString(R.string.profile_saved)
                                    )
                                },
                                onSignOutClick = { onSignOut(messengerViewModel) }
                            )
                        }

                        composable(
                            route = ROUTE_CHAT_THREAD,
                            arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                        ) { entry ->
                            val conversationId = entry.arguments?.getString("conversationId") ?: return@composable
                            key("$sessionKey:$conversationId") {
                                val threadVm: ChatThreadViewModel = viewModel(
                                    key = "$sessionKey:$conversationId",
                                    factory = viewModelFactory {
                                        initializer {
                                            ChatThreadViewModel(
                                                backend,
                                                userId,
                                                conversationId
                                            )
                                        }
                                    }
                                )
                                ChatThreadScreen(
                                    viewModel = threadVm,
                                    ownProfile = effectiveSelf,
                                    people = otherPeople,
                                    showBackButton = true,
                                    applyBottomNavInsets = true,
                                    onBackClick = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showNewChatSheet) {
            NewChatBottomSheet(
                people = otherPeople,
                onDismiss = { showNewChatSheet = false },
                onStartDirectChat = { peer ->
                    showNewChatSheet = false
                    messengerViewModel.openDirectChat(
                        peer = peer,
                        fallbackName = effectiveSelf.displayName,
                        fallbackPhotoUrl = effectiveSelf.photoUrl
                    ) { convId ->
                        if (isExpanded) {
                            selectedTabletConversationId = convId
                        } else {
                            navController.navigate("chat/$convId")
                        }
                    }
                },
                onCreateGroupChat = { peers, title ->
                    showNewChatSheet = false
                    messengerViewModel.createGroupChat(
                        peers = peers,
                        title = title,
                        fallbackName = effectiveSelf.displayName,
                        fallbackPhotoUrl = effectiveSelf.photoUrl
                    ) { convId ->
                        if (isExpanded) {
                            selectedTabletConversationId = convId
                        } else {
                            navController.navigate("chat/$convId")
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun DemoPreviewBanner() {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.demo_mode_badge),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ChatsTabIcon(
    selected: Boolean,
    unreadCount: Int
) {
    BadgedBox(
        badge = {
            if (unreadCount > 0) {
                Badge {
                    Text(text = if (unreadCount > 99) "99+" else unreadCount.toString())
                }
            }
        }
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.ChatBubble else Icons.Outlined.ChatBubbleOutline,
            contentDescription = stringResource(R.string.tab_chats)
        )
    }
}
