package com.example.ui.screens.dialogs

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.theme.SatErrorRed
import com.example.ui.theme.SatOnlineGreen
import com.example.ui.theme.SatTeal
import com.example.util.MediaAttachmentHelper
import com.example.util.UserSearchMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatDialog(
    users: List<UserProfile>,
    onDismiss: () -> Unit,
    onSelectUser: (UserProfile) -> Unit,
    onCreateGroup: (String, List<String>, String?) -> Unit,
    onCreateGroupWithIcon: ((String, List<String>, String?, String?) -> Unit)? = null,
    onOpenJoinInvite: (() -> Unit)? = null,
    onOpenFindFriends: (() -> Unit)? = null,
    isSyncingDirectory: Boolean = false,
    isDirectoryFromCache: Boolean = false,
    onRefreshDirectory: (() -> Unit)? = null,
    currentUserProfile: UserProfile? = null,
    onMessageYourself: (() -> Unit)? = null,
    onOpenUserSearch: (() -> Unit)? = null,
    onOpenNewCommunity: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    // 0 = Select contact, 1 = Create group room
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }

    var groupName by remember { mutableStateOf("") }
    var groupDescription by remember { mutableStateOf("") }
    var groupIconUrl by remember { mutableStateOf<String?>(null) }
    val selectedGroupMembers = remember { mutableStateListOf<String>() }

    val groupIconPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    MediaAttachmentHelper.encodeIconOrAvatarDataUrl(context, uri)
                }
                if (encoded != null) {
                    groupIconUrl = encoded
                } else {
                    Toast.makeText(context, "Could not process selected icon.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val otherUsers = remember(users, currentUserProfile?.userId) {
        val myUid = currentUserProfile?.userId
        if (myUid.isNullOrBlank()) users else users.filter { it.userId != myUid }
    }

    val filteredUsers = remember(otherUsers, searchQuery) {
        val query = searchQuery.trim()
        if (query.isBlank()) otherUsers
        else otherUsers.filter { UserSearchMatcher.matches(it, query) }
    }

    val showSelfRow = remember(currentUserProfile, searchQuery, selectedTab) {
        if (selectedTab != 0 || currentUserProfile == null) false
        else {
            val q = searchQuery.trim()
            q.isBlank() ||
                "message yourself".contains(q, ignoreCase = true) ||
                "you".equals(q, ignoreCase = true) ||
                UserSearchMatcher.matches(currentUserProfile, q)
        }
    }

    val totalContactsCount = otherUsers.size + (if (currentUserProfile != null) 1 else 0)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler {
            if (selectedTab == 1) {
                selectedTab = 0
            } else if (searchExpanded) {
                searchExpanded = false
                searchQuery = ""
            } else {
                onDismiss()
            }
        }

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            modifier = Modifier
                .fillMaxSize()
                .testTag("select_contact_screen"),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (selectedTab == 1) {
                                    selectedTab = 0
                                } else {
                                    onDismiss()
                                }
                            },
                            modifier = Modifier.testTag("new_chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = if (selectedTab == 0) "Select contact" else "New Group",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (selectedTab == 0) {
                                    when {
                                        isSyncingDirectory -> "Syncing directory..."
                                        isDirectoryFromCache -> "$totalContactsCount contacts (cached)"
                                        else -> "$totalContactsCount contacts"
                                    }
                                } else {
                                    if (selectedGroupMembers.isEmpty()) "Add participants"
                                    else "${selectedGroupMembers.size} selected"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                searchExpanded = !searchExpanded
                                if (!searchExpanded) searchQuery = ""
                            },
                            modifier = Modifier.testTag("select_contact_search_button")
                        ) {
                            Icon(
                                imageVector = if (searchExpanded) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = if (searchExpanded) "Close search" else "Search contacts"
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("select_contact_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "More options"
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                if (onRefreshDirectory != null) {
                                    DropdownMenuItem(
                                        text = { Text(if (isSyncingDirectory) "Syncing..." else "Refresh contacts") },
                                        leadingIcon = {
                                            Icon(imageVector = Icons.Default.Sync, contentDescription = null)
                                        },
                                        enabled = !isSyncingDirectory,
                                        onClick = {
                                            showOverflowMenu = false
                                            onRefreshDirectory()
                                        }
                                    )
                                }
                                if (onOpenFindFriends != null) {
                                    DropdownMenuItem(
                                        text = { Text("Device Contacts Match") },
                                        leadingIcon = {
                                            Icon(imageVector = Icons.Default.PersonAdd, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            onDismiss()
                                            onOpenFindFriends()
                                        }
                                    )
                                }
                                if (onOpenJoinInvite != null) {
                                    DropdownMenuItem(
                                        text = { Text("Join via Invite Link") },
                                        leadingIcon = {
                                            Icon(imageVector = Icons.Default.Link, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            onDismiss()
                                            onOpenJoinInvite()
                                        }
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (selectedTab == 1) {
                    Surface(
                        tonalElevation = 4.dp,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Button(
                                onClick = {
                                    if (onCreateGroupWithIcon != null) {
                                        onCreateGroupWithIcon(
                                            groupName.trim(),
                                            selectedGroupMembers.toList(),
                                            groupDescription.trim().ifBlank { null },
                                            groupIconUrl
                                        )
                                    } else {
                                        onCreateGroup(
                                            groupName.trim(),
                                            selectedGroupMembers.toList(),
                                            groupDescription.trim().ifBlank { null }
                                        )
                                    }
                                },
                                enabled = groupName.trim().isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 760.dp)
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("create_group_button")
                            ) {
                                Text(
                                    if (selectedGroupMembers.isEmpty()) "Create Group"
                                    else "Create Group (${selectedGroupMembers.size} selected)",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
                if (searchExpanded || selectedTab == 1) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search name, @username, email or phone...") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(imageVector = Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("colleague_search_input")
                    )
                }

                if (selectedTab == 1) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                name = groupName.ifBlank { "Group" },
                                avatarUrl = groupIconUrl,
                                isGroup = true,
                                size = 52.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            OutlinedButton(
                                onClick = {
                                    groupIconPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("create_group_pick_icon_button")
                            ) {
                                Icon(imageVector = Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (groupIconUrl != null) "Change Group Icon" else "Pick Group Icon")
                            }
                            if (groupIconUrl != null) {
                                IconButton(
                                    onClick = { groupIconUrl = null },
                                    modifier = Modifier.testTag("create_group_remove_icon_button")
                                ) {
                                    Icon(imageVector = Icons.Default.DeleteOutline, contentDescription = "Remove group icon", tint = SatErrorRed)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = groupName,
                            onValueChange = { groupName = it },
                            label = { Text("Chat Room Name") },
                            placeholder = { Text("e.g. SAT Operations, Space Logistics") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("group_name_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = groupDescription,
                            onValueChange = { groupDescription = it },
                            label = { Text("Room Charter / Topic (Optional)") },
                            placeholder = { Text("e.g. Daily team dispatch and coordination") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("group_description_input")
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (selectedTab == 0 && searchQuery.isBlank()) {
                        item(key = "quick_actions") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                QuickSelectActionRow(
                                    icon = Icons.Default.GroupAdd,
                                    label = "New Group",
                                    onClick = {
                                        selectedTab = 1
                                    },
                                    modifier = Modifier.testTag("new_chat_new_group_row")
                                )

                                if (onOpenFindFriends != null || onOpenUserSearch != null) {
                                    QuickSelectActionRow(
                                        icon = Icons.Default.PersonAdd,
                                        label = "New contact",
                                        trailingContent = {
                                            IconButton(
                                                onClick = {
                                                    onDismiss()
                                                    (onOpenUserSearch ?: onOpenFindFriends)?.invoke()
                                                },
                                                modifier = Modifier.testTag("new_chat_find_friends_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.QrCode2,
                                                    contentDescription = "Find contact by handle or directory",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        onClick = {
                                            onDismiss()
                                            (onOpenFindFriends ?: onOpenUserSearch)?.invoke()
                                        },
                                        modifier = Modifier.testTag("new_chat_new_contact_row")
                                    )
                                }

                                if (onOpenNewCommunity != null) {
                                    QuickSelectActionRow(
                                        icon = Icons.Default.Groups,
                                        label = "New community",
                                        onClick = {
                                            onDismiss()
                                            onOpenNewCommunity()
                                        },
                                        modifier = Modifier.testTag("new_chat_new_community_row")
                                    )
                                }

                                if (onOpenJoinInvite != null) {
                                    QuickSelectActionRow(
                                        icon = Icons.Default.Link,
                                        label = "Join via invite link",
                                        onClick = {
                                            onDismiss()
                                            onOpenJoinInvite()
                                        },
                                        modifier = Modifier.testTag("new_chat_join_invite_button")
                                    )
                                }
                            }
                        }

                        item(key = "contacts_section_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Contacts on SAT Messenger",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isSyncingDirectory) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                }
                            }
                        }
                    }

                    if (showSelfRow && currentUserProfile != null) {
                        item(key = "self_chat_${currentUserProfile.userId}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (onMessageYourself != null) {
                                            onMessageYourself()
                                        } else {
                                            onSelectUser(currentUserProfile)
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("select_contact_self_chat_row"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    name = currentUserProfile.displayName.ifBlank { "You" },
                                    avatarUrl = currentUserProfile.avatarUrl,
                                    isOnline = currentUserProfile.isOnline,
                                    size = 44.dp
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${currentUserProfile.displayName.ifBlank { currentUserProfile.username }} (You)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Message yourself",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (filteredUsers.isEmpty() && !showSelfRow) {
                        item(key = "empty_directory") {
                            Text(
                                text = "No colleagues found in directory.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                            )
                        }
                    } else {
                        items(filteredUsers, key = { it.userId }) { user ->
                            val userName = user.username
                            val subtitle = user.statusMessage
                                ?.takeIf { it.isNotBlank() && !it.equals("Available", ignoreCase = true) }
                                ?: user.phoneNumber?.takeIf { it.isNotBlank() }
                                ?: ""

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (selectedTab == 0) {
                                            onSelectUser(user)
                                        } else {
                                            if (selectedGroupMembers.contains(user.userId)) {
                                                selectedGroupMembers.remove(user.userId)
                                            } else {
                                                selectedGroupMembers.add(user.userId)
                                            }
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("select_contact_row_${user.userId}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    name = userName,
                                    avatarUrl = user.avatarUrl,
                                    isOnline = user.isOnline,
                                    size = 44.dp
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = userName,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (subtitle.isNotBlank()) {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (selectedTab == 1) {
                                    Checkbox(
                                        checked = selectedGroupMembers.contains(user.userId),
                                        onCheckedChange = { checked ->
                                            if (checked) {
                                                if (!selectedGroupMembers.contains(user.userId)) {
                                                    selectedGroupMembers.add(user.userId)
                                                }
                                            } else {
                                                selectedGroupMembers.remove(user.userId)
                                            }
                                        }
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
}

@Composable
private fun QuickSelectActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(SatOnlineGreen),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        trailingContent?.invoke()
    }
}
