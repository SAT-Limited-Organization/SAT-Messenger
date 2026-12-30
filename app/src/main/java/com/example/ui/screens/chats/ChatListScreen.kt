package com.example.ui.screens.chats

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AvailabilityStatus
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.Channel
import com.example.data.model.Chat
import com.example.data.model.Community
import com.example.data.model.ContactEntry
import com.example.data.model.FriendRequest
import com.example.data.model.StatusItem
import com.example.data.model.UserProfile
import com.example.data.repository.DeviceContactMatch
import com.example.data.repository.SatAiMessage
import com.example.ui.components.EmptyStateView
import com.example.ui.components.UserAvatar
import com.example.ui.screens.calls.CallsHistoryScreen
import com.example.ui.screens.channels.ChannelsScreen
import com.example.ui.screens.communities.CommunitiesScreen
import com.example.ui.screens.contacts.ContactsScreen
import com.example.ui.screens.status.StatusScreen
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatErrorRed
import com.example.ui.theme.SatOnlineGreen
import com.example.ui.theme.SatTeal
import com.example.util.UserSearchMatcher
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MainNavTab {
    CHATS,
    CALLS,
    UPDATES,
    COMMUNITIES,
    CONTACTS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    currentUserId: String,
    userProfile: UserProfile?,
    chats: List<Chat>,
    directoryUsers: List<UserProfile>,
    savedContacts: List<ContactEntry> = emptyList(),
    statuses: List<StatusItem>,
    channels: List<Channel>,
    communities: List<Community>,
    unreadCounts: Map<String, Int> = emptyMap(),
    totalUnreadCount: Int = 0,
    onChatClick: (Chat) -> Unit,
    onDeleteChat: ((String) -> Unit)? = null,
    onClearChat: ((String) -> Unit)? = null,
    onTogglePinChat: ((chatId: String, isPinned: Boolean) -> Unit)? = null,
    onToggleMuteChat: ((chatId: String, isMuted: Boolean) -> Unit)? = null,
    onProfileClick: () -> Unit,
    onNewChatClick: () -> Unit,
    onManualClick: () -> Unit,
    onPostStatus: (text: String?, mediaUrl: String?, backgroundColor: String?) -> Unit,
    onPostScopedStatus: ((text: String?, mediaUrl: String?, backgroundColor: String?, scopeType: String, targetId: String?, targetName: String?) -> Unit)? = null,
    onDeleteStatus: (String) -> Unit,
    onMarkStatusViewed: (String) -> Unit,
    onReplyToStatus: (authorId: String, text: String) -> Unit,
    onToggleFollowChannel: (Channel) -> Unit,
    onCreateChannel: (name: String, desc: String?, iconUrl: String?, category: String, isPublic: Boolean, allowFollowerPosts: Boolean, allowReactions: Boolean) -> Unit,
    onOpenChannel: (Channel) -> Unit,
    onShareChannelInvite: (Channel) -> Unit = {},
    onCreateCommunity: (name: String, desc: String?, subgroups: List<String>) -> Unit,
    onCreateCommunityWithIcon: ((name: String, desc: String?, iconUrl: String?, subgroups: List<String>) -> Unit)? = null,
    onJoinCommunity: (String) -> Unit,
    onShareCommunityInvite: (Community) -> Unit = {},
    onUpdateCommunityIcon: (communityId: String, iconUrl: String?) -> Unit = { _, _ -> },
    onOpenJoinInvite: () -> Unit = {},
    onOpenUserSearch: () -> Unit,
    onDirectMessageUser: (UserProfile) -> Unit,
    onUpdateAvailability: (AvailabilityStatus) -> Unit = {},
    onToggleFriendContact: (UserProfile) -> Unit = {},
    onOpenSatAi: () -> Unit = {},
    onToggleCommunityAdmin: (communityId: String, targetUserId: String, makeAdmin: Boolean) -> Unit = { _, _, _ -> },
    friendRequests: List<FriendRequest> = emptyList(),
    deviceContactMatches: Map<String, DeviceContactMatch> = emptyMap(),
    isSyncingDeviceContacts: Boolean = false,
    hasDeviceContactsPermission: Boolean = false,
    deviceContactsScannedCount: Int = 0,
    onSyncDeviceContacts: () -> Unit = {},
    onOpenFindFriends: () -> Unit = {},
    onSendFriendRequest: (UserProfile) -> Unit = onToggleFriendContact,
    onRespondToFriendRequest: (FriendRequest, Boolean) -> Unit = { _, _ -> },
    onCancelOrRemoveFriend: (UserProfile) -> Unit = onToggleFriendContact,
    isSyncingDirectory: Boolean = false,
    isDirectoryFromCache: Boolean = false,
    directorySyncError: String? = null,
    onRefreshDirectory: () -> Unit = {},
    showNotificationPermissionBanner: Boolean = false,
    onEnableNotificationsClick: () -> Unit = {},
    onDismissNotificationBanner: () -> Unit = {},
    calls: List<CallSession> = emptyList(),
    onStartVoiceCallWithUser: ((UserProfile) -> Unit)? = null,
    onStartVideoCallWithUser: ((UserProfile) -> Unit)? = null,
    onDeleteCallLog: ((String) -> Unit)? = null,
    onStartCommunityVoiceCall: ((Community) -> Unit)? = null,
    onStartCommunityVideoCall: ((Community) -> Unit)? = null,
    onJoinActiveCall: ((CallSession) -> Unit)? = null,
    onAddCommunitySubgroup: ((Community, String) -> Unit)? = null,
    onUpdateCommunitySettings: ((communityId: String, name: String, description: String?) -> Unit)? = null,
    onRedialGroupOrCommunityCall: ((CallSession, Boolean) -> Unit)? = null,
    requestedNavTab: MainNavTab? = null,
    onNavTabConsumed: () -> Unit = {},
    requestedOpenCreateCommunity: Boolean = false,
    onCreateCommunityRequestConsumed: () -> Unit = {},
    onOpenChatThemes: (() -> Unit)? = null,
    onOpenVideoTutorials: (() -> Unit)? = null,
    onOpenTermsOfService: (() -> Unit)? = null,
    onOpenLiveTranslation: (() -> Unit)? = null,
    satAiLastMessage: SatAiMessage? = null,
    modifier: Modifier = Modifier
) {
    var selectedNavTab by remember { mutableStateOf(MainNavTab.CHATS) }
    var openCreateCommunitySignal by remember { mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(requestedNavTab) {
        if (requestedNavTab != null) {
            selectedNavTab = requestedNavTab
            onNavTabConsumed()
        }
    }
    androidx.compose.runtime.LaunchedEffect(requestedOpenCreateCommunity) {
        if (requestedOpenCreateCommunity) {
            selectedNavTab = MainNavTab.COMMUNITIES
            openCreateCommunitySignal++
            onCreateCommunityRequestConsumed()
        }
    }
    var updatesSubTab by remember { mutableIntStateOf(0) } // 0: Status, 1: Channels
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") } // "All", "Direct", "Group Rooms"
    var showTopOverflowMenu by remember { mutableStateOf(false) }

    val activeStatusUserIds = remember(statuses) {
        statuses.map { it.userId }.toSet()
    }

    val filteredChats = remember(chats, searchQuery, directoryUsers, selectedFilter, userProfile) {
        chats.filter { chat ->
            val matchesFilter = when (selectedFilter) {
                "Pinned" -> chat.isPinned
                "Direct" -> chat.type != "group"
                "Group Rooms" -> chat.type == "group"
                else -> true
            }
            if (!matchesFilter) return@filter false

            val query = searchQuery.trim()
            if (query.isBlank()) {
                true
            } else {
                val otherMemberId = chat.memberIds.firstOrNull { it != currentUserId }
                val isSelfChat = chat.type != "group" && otherMemberId == null && chat.memberIds.contains(currentUserId)
                val otherUser = directoryUsers.firstOrNull { it.userId == otherMemberId }
                val title = when {
                    chat.type == "group" -> chat.name ?: "Group Chat"
                    isSelfChat -> "${userProfile?.displayName?.takeIf { it.isNotBlank() } ?: "You"} (You)"
                    else -> otherUser?.displayName ?: "Direct Message"
                }
                title.contains(query, ignoreCase = true) ||
                    (otherUser != null && UserSearchMatcher.matches(otherUser, query)) ||
                    (chat.lastMessageText?.contains(query, ignoreCase = true) == true)
            }
        }.sortedWith(
            compareByDescending<Chat> { it.isPinned }
                .thenByDescending {
                    it.lastTimestamp?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: it.pinnedAtMs ?: 0L
                }
                .thenByDescending { it.pinnedAtMs ?: 0L }
        )
    }

    val missedCallsCount = remember(calls, currentUserId) {
        calls.count { session ->
            val st = session.resolvedStatus()
            if (session.isGroupOrCommunityCall()) {
                session.callerId != currentUserId &&
                    !session.activeParticipantIds.contains(currentUserId) &&
                    (st == CallStatus.MISSED || st == CallStatus.DECLINED || session.declinedParticipantIds.contains(currentUserId))
            } else {
                session.calleeId == currentUserId &&
                    (st == CallStatus.MISSED || st == CallStatus.DECLINED)
            }
        }
    }

    val incomingFriendRequestsCount = remember(friendRequests, currentUserId) {
        friendRequests.count { it.status == "pending" && it.toUserId == currentUserId }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
            TopAppBar(
                title = {
                    if (isSearchActive && selectedNavTab == MainNavTab.CHATS) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Name, @username, email, phone...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_search_input_topbar")
                        )
                    } else {
                        Column {
                            Text(
                                text = when (selectedNavTab) {
                                    MainNavTab.CHATS -> stringResource(R.string.app_name)
                                    MainNavTab.CALLS -> stringResource(R.string.calls_history_title)
                                    MainNavTab.UPDATES -> "Updates"
                                    MainNavTab.COMMUNITIES -> "Communities"
                                    MainNavTab.CONTACTS -> stringResource(R.string.contacts_title)
                                },
                                fontSize = if (selectedNavTab == MainNavTab.CHATS) 23.sp else 20.sp,
                                letterSpacing = if (selectedNavTab == MainNavTab.CHATS) (-0.4).sp else 0.sp,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedNavTab == MainNavTab.CHATS) SatOnlineGreen else MaterialTheme.colorScheme.onSurface
                            )
                            if (selectedNavTab != MainNavTab.CHATS) {
                                Text(
                                    text = "SAT LIMITED ENTERPRISE",
                                    style = MaterialTheme.typography.labelSmall,
                                    letterSpacing = 1.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (selectedNavTab != MainNavTab.CHATS || isSearchActive) {
                        IconButton(
                            onClick = {
                                isSearchActive = !isSearchActive
                                if (!isSearchActive) searchQuery = ""
                            },
                            modifier = Modifier.testTag("toggle_search_button")
                        ) {
                            Icon(
                                imageVector = if (isSearchActive) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = "Search"
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenUserSearch,
                        modifier = Modifier.testTag("open_global_user_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonSearch,
                            contentDescription = "Search Users by Name, Email, Phone",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showTopOverflowMenu = true },
                            modifier = Modifier.testTag("topbar_more_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More options"
                            )
                        }
                        DropdownMenu(
                            expanded = showTopOverflowMenu,
                            onDismissRequest = { showTopOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Ask SAT Limited AI") },
                                leadingIcon = {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = SatElectricBlue)
                                },
                                onClick = {
                                    showTopOverflowMenu = false
                                    onOpenSatAi()
                                }
                            )
                            if (onOpenLiveTranslation != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.live_translation_menu_label)) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Translate, contentDescription = null, tint = SatTeal)
                                    },
                                    onClick = {
                                        showTopOverflowMenu = false
                                        onOpenLiveTranslation()
                                    },
                                    modifier = Modifier.testTag("topbar_live_translation_button")
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Join via Invite Link") },
                                leadingIcon = {
                                    Icon(Icons.Default.Link, contentDescription = null, tint = SatElectricBlue)
                                },
                                onClick = {
                                    showTopOverflowMenu = false
                                    onOpenJoinInvite()
                                },
                                modifier = Modifier.testTag("topbar_join_invite_button")
                            )
                            if (onOpenChatThemes != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_theme_menu_label)) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Palette, contentDescription = null, tint = SatElectricBlue)
                                    },
                                    onClick = {
                                        showTopOverflowMenu = false
                                        onOpenChatThemes()
                                    },
                                    modifier = Modifier.testTag("topbar_chat_themes_button")
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("App Manual & User Guide") },
                                leadingIcon = {
                                    Icon(Icons.Default.HelpOutline, contentDescription = null)
                                },
                                onClick = {
                                    showTopOverflowMenu = false
                                    onManualClick()
                                },
                                modifier = Modifier.testTag("open_manual_button")
                            )
                            if (onOpenVideoTutorials != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.video_tutorials_menu_label)) },
                                    leadingIcon = {
                                        Icon(Icons.Default.OndemandVideo, contentDescription = null, tint = SatTeal)
                                    },
                                    onClick = {
                                        showTopOverflowMenu = false
                                        onOpenVideoTutorials()
                                    },
                                    modifier = Modifier.testTag("open_video_tutorials_button")
                                )
                            }
                            if (onOpenTermsOfService != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.terms_menu_label)) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Gavel, contentDescription = null, tint = SatElectricBlue)
                                    },
                                    onClick = {
                                        showTopOverflowMenu = false
                                        onOpenTermsOfService()
                                    },
                                    modifier = Modifier.testTag("open_terms_button")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .clickable { onProfileClick() }
                            .testTag("open_profile_button")
                    ) {
                        UserAvatar(
                            name = userProfile?.displayName ?: "Me",
                            avatarUrl = userProfile?.avatarUrl,
                            isOnline = userProfile?.isOnline ?: true,
                            availabilityStatus = userProfile?.resolvedAvailability(),
                            size = 32.dp
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (!useNavigationRail) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.testTag("whatsapp_bottom_navigation")
                ) {
                    NavigationBarItem(
                        selected = selectedNavTab == MainNavTab.CHATS,
                        onClick = { selectedNavTab = MainNavTab.CHATS },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (totalUnreadCount > 0) {
                                        Badge(
                                            containerColor = SatOnlineGreen,
                                            contentColor = Color.White
                                        ) {
                                            Text(if (totalUnreadCount > 99) "99+" else totalUnreadCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(imageVector = Icons.Default.Chat, contentDescription = "Chats")
                            }
                        },
                        label = {
                            Text(
                                text = "Chats",
                                fontWeight = if (selectedNavTab == MainNavTab.CHATS) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = SatOnlineGreen,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = SatOnlineGreen.copy(alpha = 0.20f)
                        ),
                        modifier = Modifier.testTag("tab_chats")
                    )

                    NavigationBarItem(
                        selected = selectedNavTab == MainNavTab.UPDATES,
                        onClick = { selectedNavTab = MainNavTab.UPDATES },
                        icon = { Icon(imageVector = Icons.Default.DonutLarge, contentDescription = "Updates") },
                        label = {
                            Text(
                                text = "Updates",
                                fontWeight = if (selectedNavTab == MainNavTab.UPDATES) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = SatOnlineGreen,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = SatOnlineGreen.copy(alpha = 0.20f)
                        ),
                        modifier = Modifier.testTag("tab_updates")
                    )

                    NavigationBarItem(
                        selected = selectedNavTab == MainNavTab.COMMUNITIES,
                        onClick = { selectedNavTab = MainNavTab.COMMUNITIES },
                        icon = { Icon(imageVector = Icons.Default.Groups, contentDescription = "Communities") },
                        label = {
                            Text(
                                text = "Communities",
                                fontWeight = if (selectedNavTab == MainNavTab.COMMUNITIES) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = SatOnlineGreen,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = SatOnlineGreen.copy(alpha = 0.20f)
                        ),
                        modifier = Modifier.testTag("tab_communities")
                    )

                    NavigationBarItem(
                        selected = selectedNavTab == MainNavTab.CALLS,
                        onClick = { selectedNavTab = MainNavTab.CALLS },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (missedCallsCount > 0) {
                                        Badge(
                                            containerColor = SatErrorRed,
                                            contentColor = Color.White
                                        ) {
                                            Text(if (missedCallsCount > 99) "99+" else missedCallsCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Call,
                                    contentDescription = stringResource(R.string.calls_tab_label)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.calls_tab_label),
                                fontWeight = if (selectedNavTab == MainNavTab.CALLS) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = SatOnlineGreen,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = SatOnlineGreen.copy(alpha = 0.20f)
                        ),
                        modifier = Modifier.testTag("tab_calls")
                    )

                    NavigationBarItem(
                        selected = selectedNavTab == MainNavTab.CONTACTS,
                        onClick = { selectedNavTab = MainNavTab.CONTACTS },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (incomingFriendRequestsCount > 0) {
                                        Badge(
                                            containerColor = SatElectricBlue,
                                            contentColor = Color.White
                                        ) {
                                            Text(
                                                if (incomingFriendRequestsCount > 99) "99+"
                                                else incomingFriendRequestsCount.toString()
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.People,
                                    contentDescription = stringResource(R.string.contacts_tab_label)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.contacts_tab_label),
                                fontWeight = if (selectedNavTab == MainNavTab.CONTACTS) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = SatOnlineGreen,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = SatOnlineGreen.copy(alpha = 0.20f)
                        ),
                        modifier = Modifier.testTag("tab_contacts")
                    )
                }
            }
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = selectedNavTab == MainNavTab.CHATS,
                enter = scaleIn(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // SAT Limited AI Floating Action Button stacked directly above (+)
                    Surface(
                        onClick = onOpenSatAi,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shadowElevation = 6.dp,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .size(46.dp)
                            .minimumInteractiveComponentSize()
                            .semantics(mergeDescendants = true) {}
                            .testTag("sat_ai_fab")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Canvas(modifier = Modifier.size(23.dp)) {
                                drawCircle(
                                    brush = Brush.sweepGradient(
                                        colors = listOf(
                                            Color(0xFF4F46E5),
                                            Color(0xFF8B5CF6),
                                            Color(0xFF06B6D4),
                                            Color(0xFF3B82F6),
                                            Color(0xFF4F46E5)
                                        )
                                    ),
                                    style = Stroke(width = 4.4.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Open SAT Limited AI",
                                tint = Color.Transparent,
                                modifier = Modifier.size(1.dp)
                            )
                        }
                    }

                    // Primary New Chat / Select Contact (+) FAB
                    FloatingActionButton(
                        onClick = onNewChatClick,
                        containerColor = SatOnlineGreen,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("new_chat_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddComment,
                            contentDescription = "New Chat",
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (useNavigationRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxHeight()
                        .testTag("tablet_navigation_rail")
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    NavigationRailItem(
                        selected = selectedNavTab == MainNavTab.CHATS,
                        onClick = { selectedNavTab = MainNavTab.CHATS },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (totalUnreadCount > 0) {
                                        Badge(containerColor = SatOnlineGreen, contentColor = Color.White) {
                                            Text(if (totalUnreadCount > 99) "99+" else totalUnreadCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(imageVector = Icons.Default.Chat, contentDescription = "Chats")
                            }
                        },
                        label = { Text("Chats", maxLines = 1) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = SatOnlineGreen,
                            indicatorColor = SatOnlineGreen.copy(alpha = 0.20f)
                        ),
                        modifier = Modifier.testTag("tab_chats")
                    )
                    NavigationRailItem(
                        selected = selectedNavTab == MainNavTab.UPDATES,
                        onClick = { selectedNavTab = MainNavTab.UPDATES },
                        icon = { Icon(imageVector = Icons.Default.DonutLarge, contentDescription = "Updates") },
                        label = { Text("Updates", maxLines = 1) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = SatOnlineGreen,
                            indicatorColor = SatOnlineGreen.copy(alpha = 0.20f)
                        ),
                        modifier = Modifier.testTag("tab_updates")
                    )
                    NavigationRailItem(
                        selected = selectedNavTab == MainNavTab.COMMUNITIES,
                        onClick = { selectedNavTab = MainNavTab.COMMUNITIES },
                        icon = { Icon(imageVector = Icons.Default.Groups, contentDescription = "Communities") },
                        label = { Text("Communities", maxLines = 1) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = SatOnlineGreen,
                            indicatorColor = SatOnlineGreen.copy(alpha = 0.20f)
                        ),
                        modifier = Modifier.testTag("tab_communities")
                    )
                    NavigationRailItem(
                        selected = selectedNavTab == MainNavTab.CALLS,
                        onClick = { selectedNavTab = MainNavTab.CALLS },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (missedCallsCount > 0) {
                                        Badge(containerColor = SatErrorRed, contentColor = Color.White) {
                                            Text(if (missedCallsCount > 99) "99+" else missedCallsCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(imageVector = Icons.Default.Call, contentDescription = stringResource(R.string.calls_tab_label))
                            }
                        },
                        label = { Text(stringResource(R.string.calls_tab_label), maxLines = 1) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = SatOnlineGreen,
                            indicatorColor = SatOnlineGreen.copy(alpha = 0.20f)
                        ),
                        modifier = Modifier.testTag("tab_calls")
                    )
                    NavigationRailItem(
                        selected = selectedNavTab == MainNavTab.CONTACTS,
                        onClick = { selectedNavTab = MainNavTab.CONTACTS },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (incomingFriendRequestsCount > 0) {
                                        Badge(containerColor = SatElectricBlue, contentColor = Color.White) {
                                            Text(
                                                if (incomingFriendRequestsCount > 99) "99+"
                                                else incomingFriendRequestsCount.toString()
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(imageVector = Icons.Default.People, contentDescription = stringResource(R.string.contacts_tab_label))
                            }
                        },
                        label = { Text(stringResource(R.string.contacts_tab_label), maxLines = 1) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = SatOnlineGreen,
                            indicatorColor = SatOnlineGreen.copy(alpha = 0.20f)
                        ),
                        modifier = Modifier.testTag("tab_contacts")
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 880.dp)
                ) {
                    Crossfade(
                        targetState = selectedNavTab,
                        animationSpec = tween(durationMillis = 200),
                        label = "main_tab_crossfade"
                    ) { activeTab ->
                        when (activeTab) {
                            MainNavTab.CHATS -> {
                                ChatsTabContent(
                                    chats = chats,
                                    filteredChats = filteredChats,
                                    searchQuery = searchQuery,
                                    onSearchQueryChange = { searchQuery = it },
                                    selectedFilter = selectedFilter,
                                    currentUserId = currentUserId,
                                    userProfile = userProfile,
                                    directoryUsers = directoryUsers,
                                    activeStatusUserIds = activeStatusUserIds,
                                    unreadCounts = unreadCounts,
                                    onDeleteChat = onDeleteChat,
                                    onClearChat = onClearChat,
                                    onTogglePinChat = onTogglePinChat,
                                    onToggleMuteChat = onToggleMuteChat,
                                    onFilterChange = { selectedFilter = it },
                                    onChatClick = onChatClick,
                                    onNewChatClick = onNewChatClick,
                                    onOpenSatAi = onOpenSatAi,
                                    satAiLastMessage = satAiLastMessage,
                                    showNotificationPermissionBanner = showNotificationPermissionBanner,
                                    onEnableNotificationsClick = onEnableNotificationsClick,
                                    onDismissNotificationBanner = onDismissNotificationBanner
                                )
                            }

                            MainNavTab.CALLS -> {
                                CallsHistoryScreen(
                                    currentUserId = currentUserId,
                                    calls = calls,
                                    directoryUsers = directoryUsers,
                                    onStartVoiceCall = { user -> onStartVoiceCallWithUser?.invoke(user) },
                                    onStartVideoCall = { user -> onStartVideoCallWithUser?.invoke(user) },
                                    onDeleteCallLog = onDeleteCallLog,
                                    onRedialGroupOrCommunityCall = onRedialGroupOrCommunityCall,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            MainNavTab.UPDATES -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    TabRow(selectedTabIndex = updatesSubTab) {
                                        Tab(
                                            selected = updatesSubTab == 0,
                                            onClick = { updatesSubTab = 0 },
                                            text = { Text("Status (${statuses.size})") }
                                        )
                                        Tab(
                                            selected = updatesSubTab == 1,
                                            onClick = { updatesSubTab = 1 },
                                            text = { Text("Channels (${channels.size})") }
                                        )
                                    }

                                    if (updatesSubTab == 0) {
                                        StatusScreen(
                                            currentUserId = currentUserId,
                                            currentUserProfile = userProfile,
                                            statuses = statuses,
                                            onPostStatus = onPostStatus,
                                            onDeleteStatus = onDeleteStatus,
                                            onMarkStatusViewed = onMarkStatusViewed,
                                            onReplyToStatus = onReplyToStatus,
                                            chats = chats,
                                            communities = communities,
                                            channels = channels,
                                            onPostScopedStatus = onPostScopedStatus,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        ChannelsScreen(
                                            currentUserId = currentUserId,
                                            channels = channels,
                                            onToggleFollow = onToggleFollowChannel,
                                            onCreateChannel = onCreateChannel,
                                            onOpenChannel = onOpenChannel,
                                            onShareInvite = onShareChannelInvite,
                                            onOpenJoinInvite = onOpenJoinInvite,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }

                            MainNavTab.COMMUNITIES -> {
                                CommunitiesScreen(
                                    currentUserId = currentUserId,
                                    communities = communities,
                                    allChats = chats,
                                    directoryUsers = directoryUsers,
                                    onOpenChat = onChatClick,
                                    onCreateCommunity = onCreateCommunity,
                                    onCreateCommunityWithIcon = onCreateCommunityWithIcon,
                                    onJoinCommunity = onJoinCommunity,
                                    onShareCommunityInvite = onShareCommunityInvite,
                                    onOpenJoinInvite = onOpenJoinInvite,
                                    onToggleCommunityAdmin = onToggleCommunityAdmin,
                                    onUpdateCommunityIcon = onUpdateCommunityIcon,
                                    calls = calls,
                                    onStartCommunityVoiceCall = onStartCommunityVoiceCall,
                                    onStartCommunityVideoCall = onStartCommunityVideoCall,
                                    onJoinActiveCall = onJoinActiveCall,
                                    onAddCommunitySubgroup = onAddCommunitySubgroup,
                                    onUpdateCommunitySettings = onUpdateCommunitySettings,
                                    statuses = statuses,
                                    onPostCommunityStatus = onPostScopedStatus?.let { postScoped ->
                                        { community, text, mediaUrl, bgColor ->
                                            postScoped(
                                                text,
                                                mediaUrl,
                                                bgColor,
                                                com.example.data.model.StatusItem.STATUS_SCOPE_COMMUNITY,
                                                community.id,
                                                community.name
                                            )
                                        }
                                    },
                                    onDeleteStatus = onDeleteStatus,
                                    onMarkStatusViewed = onMarkStatusViewed,
                                    openCreateDialogSignal = openCreateCommunitySignal,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            MainNavTab.CONTACTS -> {
                                ContactsScreen(
                                    currentUserId = currentUserId,
                                    currentUserProfile = userProfile,
                                    directoryUsers = directoryUsers,
                                    savedContacts = savedContacts,
                                    onDirectMessageUser = onDirectMessageUser,
                                    onUpdateAvailability = onUpdateAvailability,
                                    onToggleFriend = onToggleFriendContact,
                                    friendRequests = friendRequests,
                                    deviceContactMatches = deviceContactMatches,
                                    isSyncingDeviceContacts = isSyncingDeviceContacts,
                                    hasDeviceContactsPermission = hasDeviceContactsPermission,
                                    deviceContactsScannedCount = deviceContactsScannedCount,
                                    onSyncDeviceContacts = onSyncDeviceContacts,
                                    onOpenFindFriends = onOpenFindFriends,
                                    onSendFriendRequest = onSendFriendRequest,
                                    onRespondToFriendRequest = onRespondToFriendRequest,
                                    onCancelOrRemoveFriend = onCancelOrRemoveFriend,
                                    isSyncingDirectory = isSyncingDirectory,
                                    isDirectoryFromCache = isDirectoryFromCache,
                                    directorySyncError = directorySyncError,
                                    onRefreshDirectory = onRefreshDirectory,
                                    onStartVoiceCall = onStartVoiceCallWithUser,
                                    onStartVideoCall = onStartVideoCallWithUser,
                                    modifier = Modifier.fillMaxSize()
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatsTabContent(
    chats: List<Chat>,
    filteredChats: List<Chat>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedFilter: String,
    currentUserId: String,
    userProfile: UserProfile?,
    directoryUsers: List<UserProfile>,
    activeStatusUserIds: Set<String>,
    unreadCounts: Map<String, Int> = emptyMap(),
    onDeleteChat: ((String) -> Unit)? = null,
    onClearChat: ((String) -> Unit)? = null,
    onTogglePinChat: ((chatId: String, isPinned: Boolean) -> Unit)? = null,
    onToggleMuteChat: ((chatId: String, isMuted: Boolean) -> Unit)? = null,
    onFilterChange: (String) -> Unit,
    onChatClick: (Chat) -> Unit,
    onNewChatClick: () -> Unit,
    onOpenSatAi: () -> Unit = {},
    satAiLastMessage: SatAiMessage? = null,
    showNotificationPermissionBanner: Boolean = false,
    onEnableNotificationsClick: () -> Unit = {},
    onDismissNotificationBanner: () -> Unit = {}
) {
    var selectedChatForActions by remember { mutableStateOf<Chat?>(null) }
    var showClearConfirm by remember { mutableStateOf<Chat?>(null) }
    var showDeleteConfirm by remember { mutableStateOf<Chat?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = showNotificationPermissionBanner,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = SatElectricBlue.copy(alpha = 0.12f)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("notification_permission_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = SatElectricBlue,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enable Phone Notifications",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Get incoming message alerts in your phone's Notification Center.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onEnableNotificationsClick,
                        modifier = Modifier.testTag("enable_notifications_banner_button")
                    ) {
                        Text("Allow", fontWeight = FontWeight.Bold, color = SatElectricBlue)
                    }
                    IconButton(onClick = onDismissNotificationBanner) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        // Pill search + SAT Limited AI bar matching reference layout
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("ask_ai_search_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 7.dp, bottom = 7.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search chats",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Ask SAT Limited AI or Search",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(SatOnlineGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Surface(
                    onClick = onOpenSatAi,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    modifier = Modifier.testTag("pinned_sat_ai_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Canvas(modifier = Modifier.size(14.dp)) {
                            drawCircle(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color(0xFF4F46E5),
                                        Color(0xFF8B5CF6),
                                        Color(0xFF06B6D4),
                                        Color(0xFF4F46E5)
                                    )
                                ),
                                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "AI",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        val directCount = remember(chats) { chats.count { it.type != "group" } }
        val groupCount = remember(chats) { chats.count { it.type == "group" } }
        val pinnedCount = remember(chats) { chats.count { it.isPinned } }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                FilterChip(
                    selected = selectedFilter == "All",
                    onClick = { onFilterChange("All") },
                    label = { Text("All (${chats.size})") },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SatOnlineGreen.copy(alpha = 0.18f),
                        selectedLabelColor = SatOnlineGreen
                    ),
                    border = null,
                    modifier = Modifier.testTag("filter_chip_all")
                )
            }
            item {
                FilterChip(
                    selected = selectedFilter == "Pinned",
                    onClick = { onFilterChange("Pinned") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = { Text("Pinned ($pinnedCount)") },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SatOnlineGreen.copy(alpha = 0.18f),
                        selectedLabelColor = SatOnlineGreen,
                        selectedLeadingIconColor = SatOnlineGreen
                    ),
                    border = null,
                    modifier = Modifier.testTag("filter_chip_pinned")
                )
            }
            item {
                FilterChip(
                    selected = selectedFilter == "Direct",
                    onClick = { onFilterChange("Direct") },
                    label = { Text("Direct ($directCount)") },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SatOnlineGreen.copy(alpha = 0.18f),
                        selectedLabelColor = SatOnlineGreen
                    ),
                    border = null,
                    modifier = Modifier.testTag("filter_chip_direct")
                )
            }
            item {
                FilterChip(
                    selected = selectedFilter == "Group Rooms",
                    onClick = { onFilterChange("Group Rooms") },
                    label = { Text("Groups ($groupCount)") },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SatOnlineGreen.copy(alpha = 0.18f),
                        selectedLabelColor = SatOnlineGreen
                    ),
                    border = null,
                    modifier = Modifier.testTag("filter_chip_groups")
                )
            }
        }

        val showSatAiRow = remember(selectedFilter, searchQuery) {
            val matchesFilter = selectedFilter == "All" || selectedFilter == "Pinned"
            val q = searchQuery.trim()
            val matchesQuery = q.isBlank() ||
                "SAT Limited AI".contains(q, ignoreCase = true) ||
                "assistant".contains(q, ignoreCase = true) ||
                "gemini".contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            if (filteredChats.isEmpty() && !showSatAiRow) {
                EmptyStateView(
                    icon = Icons.Default.ChatBubbleOutline,
                    title = if (searchQuery.isNotBlank()) "No Matching Chats"
                    else if (selectedFilter == "Pinned") "No Pinned Chats"
                    else if (selectedFilter == "Group Rooms") "No Group Rooms Yet"
                    else "No Conversations Yet",
                    message = if (searchQuery.isNotBlank()) "Try searching by colleague name, email address, or phone number."
                    else if (selectedFilter == "Pinned") "Long-press any chat or tap its pin icon to keep important conversations at the top."
                    else if (selectedFilter == "Group Rooms") "Create a departmental group room in 'chatRooms' by tapping '+'."
                    else "Connect with your SAT Limited team members. Tap the '+' button below to start a direct message or create a group room.",
                    actionLabel = if (searchQuery.isBlank() && selectedFilter != "Pinned") "Start Conversation" else null,
                    onAction = if (searchQuery.isBlank() && selectedFilter != "Pinned") onNewChatClick else null,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 148.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (showSatAiRow) {
                        item(key = "pinned_sat_ai_row") {
                            SatLimitedAiChatRow(
                                lastMessage = satAiLastMessage,
                                onClick = onOpenSatAi,
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                    items(filteredChats, key = { it.id }) { chat ->
                        val isGroup = chat.type == "group"
                        val otherMemberId = chat.memberIds.firstOrNull { it != currentUserId }
                        val isSelfChat = !isGroup && otherMemberId == null && chat.memberIds.contains(currentUserId)
                        val otherUser = if (isSelfChat) userProfile else directoryUsers.firstOrNull { it.userId == otherMemberId }

                        val otherNameOrUsername = when {
                            isSelfChat -> {
                                val selfName = userProfile?.displayName?.takeIf { it.isNotBlank() }
                                    ?: chat.participantNames[currentUserId]?.takeIf { it.isNotBlank() }
                                    ?: "You"
                                "$selfName (You)"
                            }
                            otherUser != null && otherUser.displayName.isNotBlank() -> otherUser.displayName
                            otherUser != null && otherUser.email.isNotBlank() -> otherUser.email.substringBefore("@")
                            !otherMemberId.isNullOrBlank() && !chat.participantNames[otherMemberId].isNullOrBlank() -> chat.participantNames[otherMemberId]!!
                            chat.lastSenderId == otherMemberId && !chat.lastSenderName.isNullOrBlank() -> chat.lastSenderName
                            !otherMemberId.isNullOrBlank() -> "User_${otherMemberId.take(6)}"
                            else -> "User"
                        }

                        val title = if (isGroup) {
                            chat.name?.takeIf { it.isNotBlank() } ?: "Group Room"
                        } else {
                            otherNameOrUsername
                        }

                        val isOtherOnline = if (isSelfChat) false else (otherUser?.isOnline ?: false)
                        val timeStr = formatTimestamp(chat.lastTimestamp?.toDate())

                        // Active typing in this chat
                        val isAnyoneTyping = chat.isTyping.any { (uid, typing) -> uid != currentUserId && typing }

                        // WhatsApp Status Ring Indicator on Avatar
                        val hasActiveStatus = !isSelfChat && otherMemberId != null && activeStatusUserIds.contains(otherMemberId)

                        val unread = unreadCounts[chat.id] ?: 0
                        val rowBackground by animateColorAsState(
                            targetValue = if (chat.isPinned) SatOnlineGreen.copy(alpha = 0.04f) else Color.Transparent,
                            animationSpec = tween(durationMillis = 220),
                            label = "chat_row_bg_${chat.id}"
                        )

                        Column(modifier = Modifier.animateItem()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBackground)
                                .combinedClickable(
                                    onClick = { onChatClick(chat) },
                                    onLongClick = { selectedChatForActions = chat }
                                )
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("chat_item_${chat.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                name = title,
                                avatarUrl = if (isGroup) chat.iconUrl else otherUser?.avatarUrl,
                                isOnline = if (isGroup || isSelfChat) false else isOtherOnline,
                                availabilityStatus = if (isGroup || isSelfChat) null else otherUser?.resolvedAvailability(),
                                isGroup = isGroup,
                                hasStatus = hasActiveStatus,
                                statusRingColor = SatOnlineGreen,
                                size = 50.dp
                            )

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )

                                    if (chat.isMuted) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .padding(horizontal = 3.dp)
                                                .size(16.dp)
                                                .semantics(mergeDescendants = true) {}
                                                .testTag("chat_muted_indicator_${chat.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.NotificationsOff,
                                                contentDescription = stringResource(R.string.chat_muted_status),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }

                                    if (chat.isPinned) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .padding(horizontal = 4.dp)
                                                .size(16.dp)
                                                .semantics(mergeDescendants = true) {}
                                                .testTag("chat_pinned_indicator_${chat.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PushPin,
                                                contentDescription = stringResource(R.string.chat_pinned_badge),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }

                                    if (timeStr.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = timeStr,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (unread > 0) SatOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(3.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AnimatedContent(
                                        targetState = isAnyoneTyping,
                                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                                        label = "chat_preview_or_typing_${chat.id}",
                                        modifier = Modifier.weight(1f)
                                    ) { typingNow ->
                                        if (typingNow) {
                                            Text(
                                                text = "Typing...",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = SatOnlineGreen,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        } else {
                                            val prefix = if (isGroup && !chat.lastSenderName.isNullOrBlank()) {
                                                "${chat.lastSenderName}: "
                                            } else ""
                                            val isSentByMe = chat.lastSenderId == currentUserId
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (isSentByMe) {
                                                    Icon(
                                                        imageVector = Icons.Default.DoneAll,
                                                        contentDescription = null,
                                                        tint = SatElectricBlue,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                }
                                                Text(
                                                    text = prefix + (chat.lastMessageText ?: "No messages yet"),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (unread > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    if (unread > 0) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = SatOnlineGreen,
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .testTag("chat_unread_badge_${chat.id}")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = if (unread > 99) "99+" else unread.toString(),
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    if (onTogglePinChat != null) {
                                        IconButton(
                                            onClick = { onTogglePinChat(chat.id, !chat.isPinned) },
                                            modifier = Modifier
                                                .size(28.dp)
                                                .minimumInteractiveComponentSize()
                                                .testTag("pin_chat_button_${chat.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (chat.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                                                contentDescription = if (chat.isPinned) {
                                                    stringResource(R.string.chat_unpin)
                                                } else {
                                                    stringResource(R.string.chat_pin_to_top)
                                                },
                                                tint = if (chat.isPinned) {
                                                    SatOnlineGreen
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                },
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f),
                            modifier = Modifier.padding(start = 80.dp)
                        )
                        }
                    }
                }
            }
        }
    }

    if (selectedChatForActions != null) {
        val targetChat = selectedChatForActions!!
        val isGroupTarget = targetChat.type == "group"
        val otherMemberId = targetChat.memberIds.firstOrNull { it != currentUserId }
        val otherUser = directoryUsers.firstOrNull { it.userId == otherMemberId }
        val chatName = if (isGroupTarget) targetChat.name ?: "Group Room" else otherUser?.displayName ?: "Chat"

        AlertDialog(
            onDismissRequest = { selectedChatForActions = null },
            title = { Text(chatName) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("Select an action for this conversation:")
                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(
                        onClick = {
                            selectedChatForActions = null
                            onChatClick(targetChat)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("action_open_chat")
                    ) {
                        Text("Open Conversation", modifier = Modifier.fillMaxWidth())
                    }
                    if (onTogglePinChat != null) {
                        TextButton(
                            onClick = {
                                val c = targetChat
                                selectedChatForActions = null
                                onTogglePinChat(c.id, !c.isPinned)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("action_toggle_pin_chat")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = null,
                                tint = SatElectricBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (targetChat.isPinned) {
                                    stringResource(R.string.chat_unpin)
                                } else {
                                    stringResource(R.string.chat_pin_to_top)
                                },
                                color = SatElectricBlue,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (onToggleMuteChat != null) {
                        TextButton(
                            onClick = {
                                val c = targetChat
                                selectedChatForActions = null
                                onToggleMuteChat(c.id, !c.isMuted)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("action_toggle_mute_chat")
                        ) {
                            Icon(
                                imageVector = if (targetChat.isMuted) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = SatElectricBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (targetChat.isMuted) {
                                    stringResource(R.string.unmute_chat_action)
                                } else {
                                    stringResource(R.string.mute_chat_action)
                                },
                                color = SatElectricBlue,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (onClearChat != null) {
                        TextButton(
                            onClick = {
                                val c = targetChat
                                selectedChatForActions = null
                                showClearConfirm = c
                            },
                            modifier = Modifier.fillMaxWidth().testTag("action_clear_chat")
                        ) {
                            Text("Clear Chat History", color = SatErrorRed, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    if (onDeleteChat != null) {
                        TextButton(
                            onClick = {
                                val c = targetChat
                                selectedChatForActions = null
                                showDeleteConfirm = c
                            },
                            modifier = Modifier.fillMaxWidth().testTag("action_delete_chat")
                        ) {
                            Text(if (isGroupTarget) "Delete Group Room" else "Delete Chat", color = SatErrorRed, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { selectedChatForActions = null }) {
                    Text("Close")
                }
            }
        )
    }

    if (showClearConfirm != null) {
        val chatToClear = showClearConfirm!!
        AlertDialog(
            onDismissRequest = { showClearConfirm = null },
            title = { Text("Clear Chat History?") },
            text = { Text("Are you sure you want to clear all messages in this conversation? Messages will be deleted for all participants.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cid = chatToClear.id
                        showClearConfirm = null
                        onClearChat?.invoke(cid)
                    }
                ) {
                    Text("Clear", color = SatErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteConfirm != null) {
        val chatToDelete = showDeleteConfirm!!
        val isGroupDel = chatToDelete.type == "group"
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = null },
            title = { Text(if (isGroupDel) "Delete Group Room?" else "Delete Chat?") },
            text = { Text("Are you sure you want to delete this ${if (isGroupDel) "group room" else "chat"}? All messages and records will be permanently removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cid = chatToDelete.id
                        showDeleteConfirm = null
                        onDeleteChat?.invoke(cid)
                    }
                ) {
                    Text("Delete", color = SatErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SatLimitedAiChatRow(
    lastMessage: SatAiMessage?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeStr = remember(lastMessage?.timestampMs) {
        lastMessage?.timestampMs?.let { millis ->
            formatTimestamp(Date(millis))
        }.orEmpty()
    }
    val previewText = when {
        lastMessage != null && lastMessage.text.isNotBlank() -> lastMessage.text.trim()
        else -> "Smart Mode • Google Search & Vision"
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SatTeal.copy(alpha = 0.06f))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 11.dp)
                .testTag("sat_ai_chat_row"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(SatTeal, SatElectricBlue)
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        color = SatTeal.copy(alpha = 0.45f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "SAT Limited AI",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SAT Limited AI",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = SatTeal.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "AI",
                            color = SatTeal,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = stringResource(R.string.chat_pinned_badge),
                        tint = SatTeal,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(13.dp)
                    )
                    if (timeStr.isNotBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = timeStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = SatTeal,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.10f),
            modifier = Modifier.padding(start = 80.dp)
        )
    }
}

private fun formatTimestamp(date: Date?): String {
    if (date == null) return ""
    val now = Date()
    val diffMs = now.time - date.time
    val oneDayMs = 24 * 60 * 60 * 1000L
    return when {
        diffMs < oneDayMs -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        diffMs < 7 * oneDayMs -> SimpleDateFormat("EEE", Locale.getDefault()).format(date)
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
    }
}
