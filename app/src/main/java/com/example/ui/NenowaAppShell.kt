package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.material3.minimumInteractiveComponentSize
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DRAWER_PRIMARY_ROUTES
import com.example.data.DRAWER_SECONDARY_ROUTES
import com.example.data.InternalRefData
import com.example.notifications.NenowaNotifier
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.NenowaCard
import com.example.ui.components.NotificationBubbleBanner
import com.example.ui.components.RightTrendingSidebar
import com.example.ui.components.ShareToChatDialog
import com.example.ui.components.SoundPickerSheet
import com.example.ui.components.SpinningVinylDisc
import com.example.ui.screens.AdminCenterScreen
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.CreatorStudioScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.EcosystemScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FilteredFeedScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.GoLiveSetupScreen
import com.example.ui.screens.HelpSupportScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveRoomScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.MediaHubScreen
import com.example.ui.screens.MenuHubScreen
import com.example.ui.screens.MessagingScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ai.PanzChatViewModel
import com.example.ui.screens.PanzChatScreen
import com.example.ui.screens.PanzImageStudioScreen
import com.example.ui.screens.PanzPromptBuilderScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PublicProfileScreen
import com.example.ui.screens.ReelsFeedScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WalletScreen
import com.google.firebase.firestore.FirebaseFirestore
import com.example.ui.theme.AdminAccent
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaAccent
import com.example.ui.theme.NenowaBadgeRed
import com.example.ui.theme.NenowaCtaGradient
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaHotGradient
import com.example.ui.theme.NenowaIndigo
import com.example.ui.theme.NenowaMagenta
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaTheme
import com.example.ui.theme.NenowaViolet
import com.example.viewmodel.NenowaViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NenowaAppShell(
    vm: NenowaViewModel,
    pendingDeepLink: Pair<String, String?>? = null,
    onDeepLinkConsumed: () -> Unit = {},
    isDarkMode: Boolean = true,
    onToggleDarkMode: () -> Unit = {},
    linkedProviders: List<String> = emptyList(),
    onLinkGoogle: ((Boolean, String?) -> Unit) -> Unit = { _ -> },
    onDeleteAccount: ((Boolean, String?) -> Unit) -> Unit = { _ -> },
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val panzUid = state.profile?.uid.orEmpty()
    val panzFirestore = remember(context) {
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    }
    val panzVm: PanzChatViewModel = viewModel(
        key = "panz_${panzUid}_${state.isAdmin}",
        factory = PanzChatViewModel.provideFactory(
            firestore = panzFirestore,
            appContext = context.applicationContext,
            userId = panzUid,
            isAdmin = state.isAdmin
        )
    )
    var rawRoute by remember { mutableStateOf("home") }
    val backStack = remember { mutableStateListOf<String>() }
    val saveableStateHolder = rememberSaveableStateHolder()
    var searchQuery by remember { mutableStateOf("") }
    var shareItem by remember { mutableStateOf<InternalRefData?>(null) }
    var showSoundBrowser by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* handled gracefully; in-app bubbles still display even if denied */ }

    LaunchedEffect(Unit) {
        vm.loadMutedStoryAuthors(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NenowaNotifier.hasNotificationPermission(context)
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val baseRoute = rawRoute.substringBefore("/").lowercase()
    val routeArg = rawRoute.substringAfter("/", "")
    val isAdminMode = baseRoute == "admin" && state.isAdmin

    val navigate: (String) -> Unit = { next ->
        val clean = next.removePrefix("#").ifBlank { "home" }
        if (clean != rawRoute) {
            val nextBase = clean.substringBefore("/").lowercase()
            if (nextBase in TOP_LEVEL_TAB_ROUTES && !clean.contains("/")) {
                backStack.clear()
            } else {
                backStack.add(rawRoute)
                if (backStack.size > 16) backStack.removeAt(0)
            }
            rawRoute = clean
        }
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        }
    }

    val navigateBack: () -> Unit = {
        if (backStack.isNotEmpty()) {
            rawRoute = backStack.removeAt(backStack.lastIndex)
        } else if (rawRoute != "home") {
            rawRoute = "home"
        }
    }

    LaunchedEffect(rawRoute) {
        vm.setActiveRoute(rawRoute)
    }

    LaunchedEffect(pendingDeepLink) {
        val deepLink = pendingDeepLink ?: return@LaunchedEffect
        val (route, docId) = deepLink
        if (!docId.isNullOrBlank()) {
            vm.markNotificationRead(docId)
        }
        navigate(route)
        onDeepLinkConsumed()
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.sendPresenceBeat()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (state.rightSidebarOpen) {
        BackHandler { vm.setRightSidebarOpen(false) }
    } else if (backStack.isNotEmpty() || (baseRoute != "home" && baseRoute != "messages")) {
        BackHandler { navigateBack() }
    }

    NenowaTheme(adminMode = isAdminMode, darkTheme = isDarkMode) {
        val extras = LocalNenowaColors.current

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(drawerContainerColor = extras.card) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF141028),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_nenowa_logo),
                                    contentDescription = "NENOWA logo",
                                    modifier = Modifier.padding(4.dp)
                                )
                            }
                            Column {
                                Text("Nenowa", style = MaterialTheme.typography.titleMedium, color = extras.text, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    text = if (isAdminMode) "Admin Control Center" else "Connect • Create • Grow",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isAdminMode) AdminAccent else NenowaPinkHighlight
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = extras.line)
                        // Facebook-style profile shortcut card
                        Surface(
                            onClick = { navigate("profile") },
                            shape = RoundedCornerShape(16.dp),
                            color = extras.cardHover,
                            border = BorderStroke(1.dp, extras.line),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .testTag("drawer_profile_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                NenowaAvatar(
                                    name = state.profile?.displayName ?: "You",
                                    photoUrl = state.profile?.photoURL.orEmpty(),
                                    size = 42.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = state.profile?.displayName?.ifBlank { "Creator" } ?: "Creator",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = extras.text,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "View your profile",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NenowaPinkHighlight
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        // Facebook-style 2-column Shortcuts grid
                        Text(
                            text = "Your shortcuts",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.dim,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                        )
                        val drawerShortcuts = listOf(
                            "watch" to "Watch",
                            "discover" to "Discover",
                            "communities" to "Groups",
                            "marketplace" to "Marketplace",
                            "opportunities" to "Jobs",
                            "agriculture" to "Agriculture"
                        ).filter { (id, _) -> state.isPageEnabled(id) }
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            drawerShortcuts.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { (id, label) ->
                                        val selected = baseRoute == id
                                        Surface(
                                            onClick = { navigate(id) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selected) NenowaViolet.copy(alpha = 0.2f) else extras.cardHover,
                                            border = BorderStroke(1.dp, if (selected) NenowaPinkHighlight.copy(alpha = 0.55f) else extras.line),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("drawer_shortcut_$id")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = iconForRoute(id),
                                                    contentDescription = null,
                                                    tint = if (selected) NenowaPinkHighlight else NenowaViolet,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = extras.text,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = extras.line)
                        Text(
                            text = "All menu",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.dim,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                        )
                        DRAWER_PRIMARY_ROUTES
                            .filter { (id, _) -> id == "help" || state.isPageEnabled(id) }
                            .forEach { (id, label) ->
                                val badgeCount = when (id) {
                                    "messages" -> state.totalUnreadMessages
                                    "notifications" -> state.unreadNotifications
                                    else -> 0
                                }
                                NavigationDrawerItem(
                                    label = { Text(label) },
                                    selected = baseRoute == id,
                                    icon = { Icon(iconForRoute(id), contentDescription = null) },
                                    badge = if (badgeCount > 0) {
                                        { Badge { Text(if (badgeCount > 99) "99+" else "$badgeCount") } }
                                    } else null,
                                    onClick = { navigate(id) },
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 1.dp)
                                        .testTag("drawer_item_$id")
                                )
                            }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = extras.line)
                        Text(
                            text = "More on Nenowa",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.dim,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                        )
                        DRAWER_SECONDARY_ROUTES
                            .filter { (id, _) -> state.isPageEnabled(id) }
                            .forEach { (id, label) ->
                                NavigationDrawerItem(
                                    label = { Text(label) },
                                    selected = baseRoute == id,
                                    icon = { Icon(iconForRoute(id), contentDescription = null) },
                                    onClick = { navigate(id) },
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 1.dp)
                                        .testTag("drawer_item_$id")
                                )
                            }
                        if (state.isAdmin) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = extras.line)
                            NavigationDrawerItem(
                                label = { Text("Admin Center") },
                                selected = baseRoute == "admin",
                                icon = { Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = AdminAccent) },
                                onClick = { navigate("admin") },
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .testTag("drawer_item_admin")
                            )
                        }
                    }
                }
            }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 840.dp
                val dockRightSidebar = maxWidth >= 960.dp
                Scaffold(
                    containerColor = extras.bg,
                    contentWindowInsets = WindowInsets.navigationBars,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        if (baseRoute != "panz") {
                        Column(modifier = Modifier.background(extras.navBg)) {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent,
                                    titleContentColor = extras.text
                                ),
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .clickable { navigate("home") }
                                            .padding(start = 2.dp)
                                            .testTag("header_brand_logo")
                                    ) {
                                        Text(
                                            text = if (isAdminMode) "nenowa admin" else "nenowa",
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontSize = 27.sp,
                                                lineHeight = 30.sp,
                                                letterSpacing = (-1.0).sp
                                            ),
                                            color = if (isAdminMode) AdminAccent else if (extras.isDark) Color.White else extras.accent,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1
                                        )
                                    }
                                },
                                actions = {
                                    if (state.isPageEnabled("panz") || state.isAdmin) {
                                        IconButton(
                                            onClick = { navigate("panz") },
                                            modifier = Modifier.testTag("header_panz_ai_button")
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(extras.accent.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Filled.AutoAwesome,
                                                    contentDescription = "PANZ AI",
                                                    tint = extras.accent,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (state.isPageEnabled("explore")) {
                                        IconButton(
                                            onClick = { navigate("explore") },
                                            modifier = Modifier.testTag("header_search_button")
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(extras.cardHover),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Filled.Search,
                                                    contentDescription = "Search",
                                                    tint = extras.text,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (state.isPageEnabled("messages")) {
                                        IconButton(
                                            onClick = { navigate("messages") },
                                            modifier = Modifier.testTag("header_messages_button")
                                        ) {
                                            val chatCircle: @Composable () -> Unit = {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(CircleShape)
                                                        .background(extras.cardHover),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Filled.ChatBubble,
                                                        contentDescription = "Messages",
                                                        tint = extras.text,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                            }
                                            if (state.totalUnreadMessages > 0) {
                                                BadgedBox(
                                                    badge = {
                                                        Badge(
                                                            containerColor = NenowaBadgeRed,
                                                            contentColor = Color.White
                                                        ) {
                                                            Text(
                                                                text = if (state.totalUnreadMessages > 9) "9+" else "${state.totalUnreadMessages}",
                                                                fontSize = 9.5.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                ) {
                                                    chatCircle()
                                                }
                                            } else {
                                                chatCircle()
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = { navigate("notifications") },
                                        modifier = Modifier.testTag("header_notifications_button")
                                    ) {
                                        val bellCircle: @Composable () -> Unit = {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(extras.cardHover),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Filled.Notifications,
                                                    contentDescription = "Notifications",
                                                    tint = extras.text,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        if (state.unreadNotifications > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(
                                                        containerColor = NenowaBadgeRed,
                                                        contentColor = Color.White
                                                    ) {
                                                        Text(
                                                            text = if (state.unreadNotifications > 9) "9+" else "${state.unreadNotifications}",
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            ) {
                                                bellCircle()
                                            }
                                        } else {
                                            bellCircle()
                                        }
                                    }
                                    if (dockRightSidebar) {
                                        IconButton(
                                            onClick = { vm.toggleRightSidebar() },
                                            modifier = Modifier.testTag("toggle_right_sidebar_button")
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(extras.cardHover),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (state.rightSidebarOpen) Icons.Filled.ViewSidebar else Icons.Filled.LocalFireDepartment,
                                                    contentDescription = if (state.rightSidebarOpen) "Hide trending sidebar" else "Show trending sidebar",
                                                    tint = if (state.rightSidebarOpen) extras.accent else extras.text,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .padding(end = 10.dp)
                                            .clickable { navigate("profile") }
                                            .testTag("header_profile_avatar"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box {
                                            NenowaAvatar(
                                                name = state.profile?.displayName ?: "Me",
                                                photoUrl = state.profile?.photoURL ?: "",
                                                size = 36.dp
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(11.dp)
                                                    .align(Alignment.BottomEnd)
                                                    .clip(CircleShape)
                                                    .background(extras.navBg)
                                                    .padding(2.dp)
                                                    .clip(CircleShape)
                                                    .background(NenowaEmerald)
                                                    .testTag("header_online_indicator")
                                            )
                                        }
                                    }
                                }
                            )
                            HorizontalDivider(color = extras.line.copy(alpha = 0.7f))
                        }
                        }
                    },
                    bottomBar = {
                        Column {
                            state.playingTrack?.let { track ->
                                Surface(color = extras.cardHover, tonalElevation = 4.dp) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (track.artworkUrl.startsWith("https://")) {
                                            AsyncImage(
                                                model = track.artworkUrl,
                                                contentDescription = track.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                        } else {
                                            SpinningVinylDisc(isSpinning = true)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(track.title, style = MaterialTheme.typography.labelLarge, color = extras.text, maxLines = 1)
                                            Text(track.artist, style = MaterialTheme.typography.bodySmall, color = extras.dim, maxLines = 1)
                                        }
                                        IconButton(onClick = { vm.playTrack(null) }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Stop audio", tint = extras.dim)
                                        }
                                    }
                                }
                            }
                            if (!useRail && baseRoute != "panz") {
                                NenowaBottomNavBar(
                                    currentRoute = baseRoute,
                                    unreadMessages = state.totalUnreadMessages,
                                    onNavigate = navigate
                                )
                            }
                        }
                    }
                ) { padding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        if (useRail) {
                            NavigationRail(containerColor = extras.card) {
                                Spacer(Modifier.height(12.dp))
                                BOTTOM_NAV_ITEMS.forEach { (id, label, icon) ->
                                    val badgeCount = if (id == "messages") state.totalUnreadMessages else 0
                                    NavigationRailItem(
                                        selected = baseRoute == id,
                                        onClick = { navigate(id) },
                                        icon = {
                                            if (badgeCount > 0) {
                                                BadgedBox(badge = { Badge { Text(if (badgeCount > 9) "9+" else "$badgeCount") } }) {
                                                    Icon(icon, contentDescription = label)
                                                }
                                            } else {
                                                Icon(icon, contentDescription = label)
                                            }
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(
                                        max = when {
                                            baseRoute == "messages" || (baseRoute == "live" && routeArg.isNotBlank() && routeArg != "go") -> 980.dp
                                            useRail -> 760.dp
                                            else -> 720.dp
                                        }
                                    )
                            ) {
                                if (!state.isReady) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = extras.accent)
                                    }
                                } else if (!state.isPageEnabled(baseRoute) && !state.isAdmin) {
                                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                        NenowaCard(modifier = Modifier.fillMaxWidth()) {
                                            Text("This page is temporarily unavailable.", style = MaterialTheme.typography.titleMedium, color = extras.text)
                                        }
                                    }
                                } else {
                                    val cacheKey = if (baseRoute in TOP_LEVEL_TAB_ROUTES && routeArg.isBlank()) baseRoute else rawRoute
                                    saveableStateHolder.SaveableStateProvider(key = cacheKey) {
                                        when (baseRoute) {
                                        "home" -> HomeScreen(
                                            state = state,
                                            vm = vm,
                                            onNavigate = navigate,
                                            onShareToChat = { shareItem = it },
                                            onHashtagClick = { tag ->
                                                searchQuery = tag
                                                navigate("explore")
                                            }
                                        )
                                        "explore" -> ExploreScreen(
                                            initialQuery = routeArg.ifBlank { searchQuery },
                                            state = state,
                                            vm = vm,
                                            onNavigate = navigate,
                                            onShareToChat = { shareItem = it }
                                        )
                                        "watch" -> ReelsFeedScreen(
                                            state = state,
                                            vm = vm,
                                            onCreateVideo = { navigate("create/video") },
                                            onAuthorClick = { uid -> navigate("user/$uid") },
                                            onShareToChat = { shareItem = it },
                                            onHashtagClick = { searchQuery = it; navigate("explore") }
                                        )
                                        "media" -> MediaHubScreen(
                                            state = state,
                                            vm = vm,
                                            onNavigate = navigate,
                                            onShareToChat = { shareItem = it },
                                            onHashtagClick = { searchQuery = it; navigate("explore") }
                                        )
                                        "friends" -> FriendsScreen(
                                            state = state,
                                            vm = vm,
                                            onNavigate = navigate,
                                            onShareToChat = { shareItem = it }
                                        )
                                        "panz" -> when (routeArg) {
                                            "images" -> PanzImageStudioScreen(
                                                vm = panzVm,
                                                onBack = navigateBack
                                            )
                                            "prompts" -> PanzPromptBuilderScreen(
                                                vm = panzVm,
                                                onBack = navigateBack,
                                                onUseInImageStudio = { prompt ->
                                                    panzVm.sendPromptToImageStudio(prompt)
                                                    navigate("panz/images")
                                                },
                                                onUseInChat = { prompt ->
                                                    panzVm.sendPromptToChat(prompt)
                                                    navigate("panz")
                                                }
                                            )
                                            else -> PanzChatScreen(
                                                vm = panzVm,
                                                onBack = navigateBack,
                                                onOpenImageStudio = { navigate("panz/images") },
                                                onOpenPromptBuilder = { navigate("panz/prompts") }
                                            )
                                        }
                                        "menu" -> MenuHubScreen(
                                            state = state,
                                            isDarkMode = isDarkMode,
                                            onToggleDarkMode = onToggleDarkMode,
                                            onNavigate = navigate
                                        )
                                        "music" -> FilteredFeedScreen(
                                            title = "Music",
                                            subtitle = "Fresh tracks, beats, and audio drops.",
                                            posts = state.posts.filter { it.type == "music" },
                                            state = state,
                                            vm = vm,
                                            onShareToChat = { shareItem = it },
                                            onHashtagClick = { searchQuery = it; navigate("explore") },
                                            onAuthorClick = { uid -> navigate("user/$uid") }
                                        )
                                        "saved" -> FilteredFeedScreen(
                                            title = "Saved Posts",
                                            subtitle = "Your bookmarked content on NENOWA.",
                                            posts = state.posts.filter { it.id in state.savedIds },
                                            state = state,
                                            vm = vm,
                                            onShareToChat = { shareItem = it },
                                            onHashtagClick = { searchQuery = it; navigate("explore") },
                                            onAuthorClick = { uid -> navigate("user/$uid") }
                                        )
                                        "discover" -> DiscoverScreen(state, vm, navigate) { shareItem = it }
                                        "create" -> CreateScreen(
                                            state = state,
                                            vm = vm,
                                            initialType = routeArg.takeIf { it in listOf("text", "photo", "video", "music", "link") } ?: "text",
                                            onCreated = { navigate("home") }
                                        )
                                        "live" -> when {
                                            routeArg == "go" -> GoLiveSetupScreen(
                                                vm = vm,
                                                onBack = navigateBack,
                                                onStreamStarted = { id -> navigate("live/$id") }
                                            )
                                            routeArg.isNotBlank() -> LiveRoomScreen(
                                                streamId = routeArg,
                                                state = state,
                                                vm = vm,
                                                onBack = navigateBack,
                                                onOpenProfile = { uid -> navigate("user/$uid") },
                                                onShareToChat = { shareItem = it }
                                            )
                                            else -> LiveScreen(
                                                state = state,
                                                onGoLiveClick = { navigate("live/go") },
                                                onOpenStream = { id -> navigate("live/$id") },
                                                onOpenProfile = { uid -> navigate("user/$uid") }
                                            )
                                        }
                                        "wallet" -> WalletScreen(state, vm)
                                        "notifications" -> NotificationsScreen(state, vm, navigate)
                                        "communities", "opportunities", "agriculture", "learning", "events", "marketplace" ->
                                            EcosystemScreen(baseRoute, state, vm) { shareItem = it }
                                        "help" -> HelpSupportScreen(vm = vm, onNavigate = navigate)
                                        "messages" -> MessagingScreen(
                                            selectedConvId = routeArg.ifBlank { null },
                                            onSelectConv = { id -> navigate(if (id.isNullOrBlank()) "messages" else "messages/$id") },
                                            state = state,
                                            vm = vm
                                        )
                                        "user" -> PublicProfileScreen(
                                            userId = routeArg,
                                            state = state,
                                            vm = vm,
                                            onBack = navigateBack,
                                            onNavigate = navigate,
                                            onShareToChat = { shareItem = it },
                                            onHashtagClick = { searchQuery = it; navigate("explore") }
                                        )
                                        "profile" -> ProfileScreen(
                                            state = state,
                                            vm = vm,
                                            onNavigate = navigate,
                                            onShareToChat = { shareItem = it },
                                            onHashtagClick = { searchQuery = it; navigate("explore") }
                                        )
                                        "settings" -> SettingsScreen(
                                            state = state,
                                            vm = vm,
                                            isDarkMode = isDarkMode,
                                            onToggleDarkMode = onToggleDarkMode,
                                            linkedProviders = linkedProviders,
                                            onLinkGoogle = onLinkGoogle,
                                            onDeleteAccount = onDeleteAccount,
                                            onSignOut = onSignOut
                                        )
                                        "studio" -> CreatorStudioScreen(state, vm, navigate)
                                        "admin" -> AdminCenterScreen(state, vm, panzVm)
                                        else -> HomeScreen(
                                            state = state,
                                            vm = vm,
                                            onNavigate = navigate,
                                            onShareToChat = { shareItem = it },
                                            onHashtagClick = { searchQuery = it; navigate("explore") }
                                        )
                                        }
                                    }
                                }
                            }
                        }

                        // Docked right sidebar on wide screens (tablet/desktop width)
                        AnimatedVisibility(
                            visible = dockRightSidebar && state.rightSidebarOpen,
                            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
                        ) {
                            RightTrendingSidebar(
                                state = state,
                                onClose = { vm.setRightSidebarOpen(false) },
                                onNavigate = navigate,
                                onHashtagClick = { tag ->
                                    searchQuery = tag
                                    navigate("explore")
                                },
                                onFollowUser = { vm.toggleFollow(it) },
                                onPlayTrack = { vm.playTrack(it) },
                                onOpenSoundBrowser = { showSoundBrowser = true },
                                modifier = Modifier.width(300.dp)
                            )
                        }
                    }

                    // Overlay right sidebar drawer on compact / phone screens
                    if (!dockRightSidebar) {
                        AnimatedVisibility(
                            visible = state.rightSidebarOpen,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(padding)
                                    .background(Color.Black.copy(alpha = 0.52f))
                                    .clickable { vm.setRightSidebarOpen(false) }
                            )
                        }
                        AnimatedVisibility(
                            visible = state.rightSidebarOpen,
                            enter = slideInHorizontally(initialOffsetX = { it }),
                            exit = slideOutHorizontally(targetOffsetX = { it })
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(padding),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                RightTrendingSidebar(
                                    state = state,
                                    onClose = { vm.setRightSidebarOpen(false) },
                                    onNavigate = navigate,
                                    onHashtagClick = { tag ->
                                        searchQuery = tag
                                        navigate("explore")
                                    },
                                    onFollowUser = { vm.toggleFollow(it) },
                                    onPlayTrack = { vm.playTrack(it) },
                                    onOpenSoundBrowser = {
                                        vm.setRightSidebarOpen(false)
                                        showSoundBrowser = true
                                    },
                                    modifier = Modifier.width(310.dp)
                                )
                            }
                        }
                    }
                }

                // Floating on-screen heads-up notification bubble
                NotificationBubbleBanner(
                    alert = state.inAppAlert,
                    onOpen = { alert ->
                        alert.notificationDocId?.let { vm.markNotificationRead(it) }
                        vm.dismissInAppAlert()
                        navigate(alert.route)
                    },
                    onDismiss = { vm.dismissInAppAlert() },
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }

        if (showSoundBrowser) {
            SoundPickerSheet(
                sounds = state.sounds,
                isLoading = state.soundsLoading,
                error = state.soundsError,
                selectedCategory = state.selectedSoundCategory,
                searchQuery = state.soundSearchQuery,
                playingTrack = state.playingTrack,
                selectedSoundId = state.draftSound?.id,
                onEnsureLoaded = { vm.ensureSoundsLoaded() },
                onCategorySelected = { vm.loadSoundsForCategory(it) },
                onSearchQueryChange = { vm.searchSounds(it) },
                onPreviewTrack = { vm.playTrack(it) },
                onUseSound = { sound ->
                    vm.selectDraftSound(sound)
                    navigate("create")
                },
                onDismiss = { showSoundBrowser = false }
            )
        }

        shareItem?.let { item ->
            ShareToChatDialog(
                refData = item,
                conversations = state.conversations,
                currentUid = state.profile?.uid.orEmpty(),
                onDismiss = { shareItem = null },
                onSelectConversation = { convId ->
                    vm.shareToChat(convId, item)
                    shareItem = null
                    navigate("messages/$convId")
                }
            )
        }
    }
}

@Composable
private fun NenowaBottomNavBar(
    currentRoute: String,
    unreadMessages: Int,
    onNavigate: (String) -> Unit
) {
    val extras = LocalNenowaColors.current
    Surface(
        color = extras.navBg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = extras.line.copy(alpha = 0.7f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BOTTOM_NAV_ITEMS.forEach { (id, label, icon) ->
                    val selected = currentRoute == id
                    val badgeCount = if (id == "messages") unreadMessages else 0
                    val tint = if (selected) extras.accent else extras.dim
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .minimumInteractiveComponentSize()
                            .clickable { onNavigate(id) }
                            .testTag("bottom_nav_$id"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                                .background(if (selected) extras.accent else Color.Transparent)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (badgeCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = NenowaBadgeRed, contentColor = Color.White) {
                                            Text(if (badgeCount > 9) "9+" else "$badgeCount", fontSize = 9.sp)
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = tint,
                                        modifier = Modifier.size(25.dp)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = tint,
                                    modifier = Modifier.size(25.dp)
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = tint,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private val TOP_LEVEL_TAB_ROUTES = setOf("home", "watch", "create", "messages", "menu")

private val BOTTOM_NAV_ITEMS = listOf(
    Triple("home", "Home", Icons.Filled.Home),
    Triple("watch", "Watch", Icons.Filled.PlayArrow),
    Triple("create", "Create", Icons.Filled.AddCircle),
    Triple("messages", "Chat", Icons.Filled.ChatBubble),
    Triple("menu", "Menu", Icons.Filled.GridView)
)

private fun iconForRoute(route: String): ImageVector = when (route) {
    "home" -> Icons.Filled.Home
    "explore" -> Icons.Filled.Search
    "watch" -> Icons.Filled.PlayArrow
    "media" -> Icons.Filled.PhotoLibrary
    "music" -> Icons.Filled.MusicNote
    "live" -> Icons.Filled.Sensors
    "discover" -> Icons.Filled.Explore
    "communities" -> Icons.Filled.Groups
    "opportunities" -> Icons.Filled.Work
    "agriculture" -> Icons.Filled.Agriculture
    "learning" -> Icons.Filled.School
    "events" -> Icons.Filled.Event
    "marketplace" -> Icons.Filled.Storefront
    "messages" -> Icons.Filled.ChatBubble
    "notifications" -> Icons.Filled.Notifications
    "saved" -> Icons.Filled.Bookmark
    "wallet" -> Icons.Filled.AccountBalanceWallet
    "studio" -> Icons.Filled.Analytics
    "profile" -> Icons.Filled.Person
    "settings" -> Icons.Filled.Settings
    "help" -> Icons.Filled.HelpOutline
    "panz" -> Icons.Filled.AutoAwesome
    else -> Icons.Filled.Home
}
