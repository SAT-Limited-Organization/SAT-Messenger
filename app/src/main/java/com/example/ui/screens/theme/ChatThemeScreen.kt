package com.example.ui.screens.theme

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.ChatThemeBackdrop
import com.example.ui.theme.ChatMessageAnimationStyle
import com.example.ui.theme.ChatThemeCatalog
import com.example.ui.theme.ChatThemeCategory
import com.example.ui.theme.ChatThemeConfig
import com.example.ui.theme.ChatThemePreset
import com.example.ui.theme.ResolvedChatTheme
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatErrorRed
import com.example.ui.theme.SatOnlineGreen
import com.example.ui.theme.SatTeal
import com.example.ui.viewmodel.AiChatThemeGenState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThemeScreen(
    currentConfig: ChatThemeConfig,
    isDarkTheme: Boolean,
    chatTitle: String? = null,
    selectedAnimationStyle: ChatMessageAnimationStyle = ChatMessageAnimationStyle.SPRING_POP,
    aiThemeState: AiChatThemeGenState = AiChatThemeGenState.Idle,
    onBack: () -> Unit,
    onSelectConfig: (ChatThemeConfig) -> Unit,
    onApplyToAllChats: (ChatThemeConfig) -> Unit,
    onResetToDefault: () -> Unit,
    onSelectAnimationStyle: (ChatMessageAnimationStyle) -> Unit = {},
    onImportWallpaperUri: (Uri, (String) -> Unit) -> Unit = { _, _ -> },
    onGenerateAiTheme: (prompt: String, includeWallpaperImage: Boolean) -> Unit = { _, _ -> },
    onDismissAiThemeState: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showBubblePickerSheet by remember { mutableStateOf(false) }
    var showWallpaperSheet by remember { mutableStateOf(false) }
    var showAiThemeSheet by remember { mutableStateOf(false) }

    var aiPromptInput by remember { mutableStateOf("") }
    var includeAiWallpaper by remember { mutableStateOf(false) }

    val resolvedCurrent = remember(currentConfig, isDarkTheme) {
        ChatThemeCatalog.resolve(currentConfig, isDarkTheme)
    }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportWallpaperUri(uri) { savedFileUri ->
                onSelectConfig(
                    currentConfig.copy(
                        customWallpaperUri = savedFileUri,
                        wallpaperDimAlpha = currentConfig.wallpaperDimAlpha.coerceAtLeast(0.15f)
                    )
                )
            }
        }
    }

    BackHandler {
        when {
            showAiThemeSheet -> {
                showAiThemeSheet = false
                onDismissAiThemeState()
            }
            showBubblePickerSheet -> showBubblePickerSheet = false
            showWallpaperSheet -> showWallpaperSheet = false
            else -> onBack()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_theme_back_button")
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
                                text = stringResource(R.string.chat_theme_screen_title),
                                fontWeight = FontWeight.Medium,
                                fontSize = 21.sp
                            )
                            if (!chatTitle.isNullOrBlank()) {
                                Text(
                                    text = "Customizing $chatTitle",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SatTeal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("chat_theme_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Theme options"
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_theme_apply_all)) },
                                    leadingIcon = {
                                        Icon(Icons.Default.DoneAll, contentDescription = null, tint = SatElectricBlue)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onApplyToAllChats(currentConfig)
                                    },
                                    modifier = Modifier.testTag("chat_theme_apply_all_menu")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_theme_reset_default)) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Refresh, contentDescription = null, tint = SatErrorRed)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onResetToDefault()
                                    },
                                    modifier = Modifier.testTag("chat_theme_reset_menu")
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .testTag("chat_theme_list")
                ) {
                // Top 3 Action Circles matching reference layout: Chat bubble, Wallpaper, Use AI
                item(key = "top_quick_actions") {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Top
                    ) {
                        ThemeQuickActionCircle(
                            label = stringResource(R.string.chat_theme_action_bubble),
                            onClick = { showBubblePickerSheet = true },
                            modifier = Modifier.testTag("chat_theme_bubble_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 30.dp, height = 22.dp)
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = 10.dp,
                                            topEnd = 3.dp,
                                            bottomStart = 10.dp,
                                            bottomEnd = 10.dp
                                        )
                                    )
                                    .background(resolvedCurrent.outgoingBubbleColor.copy(alpha = 0.85f))
                            )
                        }

                        ThemeQuickActionCircle(
                            label = stringResource(R.string.chat_theme_action_wallpaper),
                            onClick = { showWallpaperSheet = true },
                            modifier = Modifier.testTag("chat_theme_wallpaper_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 24.dp, height = 30.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(
                                        1.5.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        RoundedCornerShape(6.dp)
                                    )
                            ) {
                                ChatThemeBackdrop(
                                    theme = resolvedCurrent,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        ThemeQuickActionCircle(
                            label = stringResource(R.string.chat_theme_action_use_ai),
                            onClick = { showAiThemeSheet = true },
                            modifier = Modifier.testTag("chat_theme_use_ai_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                }

                // Active AI or Custom Wallpaper Banner if active
                if (currentConfig.presetId == ChatThemeCatalog.AI_CUSTOM_PRESET_ID ||
                    !currentConfig.customWallpaperUri.isNullOrBlank()
                ) {
                    item(key = "active_custom_theme_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, SatElectricBlue.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 16.dp)
                                .testTag("active_custom_theme_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 44.dp, height = 56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                ) {
                                    ChatThemeBackdrop(
                                        theme = resolvedCurrent,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = resolvedCurrent.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (!currentConfig.customWallpaperUri.isNullOrBlank()) {
                                            "Custom wallpaper active"
                                        } else {
                                            "AI-generated theme active"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = onResetToDefault) {
                                    Text("Reset", color = SatErrorRed)
                                }
                            }
                        }
                    }
                }

                // Categorized Horizontal Rows: Featured, Nature, Minimal
                ChatThemeCategory.entries.forEach { category ->
                    val categoryPresets = ChatThemeCatalog.presets.filter { it.category == category }
                    item(key = "cat_header_${category.name}") {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(top = 6.dp, bottom = 12.dp)
                                .testTag("chat_theme_category_${category.name.lowercase()}")
                        )
                    }
                    item(key = "cat_row_${category.name}") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 22.dp)
                                .testTag("chat_theme_row_${category.name.lowercase()}")
                        ) {
                            items(categoryPresets, key = { it.id }) { preset ->
                                val isSelected = currentConfig.presetId == preset.id &&
                                    currentConfig.customOutgoingHex == null &&
                                    currentConfig.customWallpaperUri == null
                                val presetPreview = remember(preset, isDarkTheme) {
                                    ChatThemeCatalog.resolve(
                                        ChatThemeConfig(presetId = preset.id),
                                        isAppDarkTheme = isDarkTheme
                                    )
                                }
                                ChatThemePreviewCard(
                                    preset = preset,
                                    resolvedTheme = presetPreview,
                                    selected = isSelected,
                                    onClick = {
                                        onSelectConfig(ChatThemeConfig(presetId = preset.id))
                                    },
                                    modifier = Modifier.testTag("chat_theme_card_${preset.id}")
                                )
                            }
                        }
                    }
                }

                // Chat Message Animation Style Section
                item(key = "message_animation_section") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("chat_animation_section")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Animation,
                                    contentDescription = null,
                                    tint = SatElectricBlue
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.chat_animation_section_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = selectedAnimationStyle.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChatMessageAnimationStyle.entries.forEach { style ->
                                    val selected = style == selectedAnimationStyle
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectAnimationStyle(style) },
                                        label = {
                                            Text(
                                                text = style.label,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SatElectricBlue.copy(alpha = 0.2f),
                                            selectedLabelColor = SatElectricBlue
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("chat_animation_style_${style.storageKey}")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            AnimatedThemePreviewBox(
                                theme = resolvedCurrent,
                                animationStyle = selectedAnimationStyle
                            )
                        }
                    }
                }
            }
            }
        }

        // Chat Bubble Color Modal
        AnimatedVisibility(
            visible = showBubblePickerSheet,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { showBubblePickerSheet = false }
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .clickable(enabled = false, onClick = {})
                        .testTag("chat_bubble_picker_dialog")
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Customize Chat Bubble",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { showBubblePickerSheet = false }) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                                .clip(RoundedCornerShape(16.dp))
                        ) {
                            ChatThemeBackdrop(theme = resolvedCurrent, modifier = Modifier.fillMaxSize())
                            Column(
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = resolvedCurrent.incomingBubbleColor,
                                    modifier = Modifier.align(Alignment.Start)
                                ) {
                                    Text(
                                        text = "Looking crisp!",
                                        color = resolvedCurrent.incomingTextColor,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = resolvedCurrent.outgoingBubbleColor,
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text(
                                        text = "Custom bubble tint applied",
                                        color = resolvedCurrent.outgoingTextColor,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Outgoing Bubble Accent",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(ChatThemeCatalog.bubbleColorSwatches, key = { it.first }) { (name, color) ->
                                val argb = ChatThemeCatalog.colorToArgbLong(color)
                                val isCurrent = ChatThemeCatalog.colorToArgbLong(resolvedCurrent.outgoingBubbleColor) == argb
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onSelectConfig(currentConfig.copy(customOutgoingHex = argb))
                                        }
                                        .padding(4.dp)
                                        .testTag("bubble_swatch_${name.lowercase().replace(" ", "_")}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .border(
                                                width = if (isCurrent) 3.dp else 1.dp,
                                                color = if (isCurrent) SatElectricBlue else Color.Black.copy(alpha = 0.15f),
                                                shape = CircleShape
                                            )
                                    ) {
                                        if (isCurrent) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = name,
                                                tint = ChatThemeCatalog.contrastingTextColor(color),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            if (currentConfig.customOutgoingHex != null) {
                                TextButton(
                                    onClick = {
                                        onSelectConfig(currentConfig.copy(customOutgoingHex = null))
                                    }
                                ) {
                                    Text("Reset Bubble")
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(onClick = { showBubblePickerSheet = false }) {
                                Text("Done")
                            }
                        }
                    }
                }
            }
        }

        // Wallpaper Customization Modal
        AnimatedVisibility(
            visible = showWallpaperSheet,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            var dimValue by remember(currentConfig.wallpaperDimAlpha) {
                mutableFloatStateOf(currentConfig.wallpaperDimAlpha.coerceIn(0f, 0.65f))
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { showWallpaperSheet = false }
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = false, onClick = {})
                        .testTag("chat_wallpaper_picker_dialog")
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Chat Wallpaper",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { showWallpaperSheet = false }) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .clip(RoundedCornerShape(16.dp))
                        ) {
                            ChatThemeBackdrop(
                                theme = resolvedCurrent.copy(wallpaperDimAlpha = dimValue),
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                wallpaperPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("pick_wallpaper_photo_button")
                        ) {
                            Icon(imageVector = Icons.Default.PhotoLibrary, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Choose Photo from Gallery")
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Wallpaper Dimming (${(dimValue * 100).toInt()}%)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Slider(
                            value = dimValue,
                            onValueChange = { dimValue = it },
                            valueRange = 0f..0.6f,
                            onValueChangeFinished = {
                                onSelectConfig(currentConfig.copy(wallpaperDimAlpha = dimValue))
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            if (!currentConfig.customWallpaperUri.isNullOrBlank()) {
                                TextButton(
                                    onClick = {
                                        onSelectConfig(currentConfig.copy(customWallpaperUri = null))
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = SatErrorRed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Remove Photo", color = SatErrorRed)
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onSelectConfig(currentConfig.copy(wallpaperDimAlpha = dimValue))
                                    showWallpaperSheet = false
                                }
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }
            }
        }

        // Use AI Theme Generator Modal (uses in-Box Surface overlay so OutlinedTextField renders cleanly)
        AnimatedVisibility(
            visible = showAiThemeSheet,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f))
                    .clickable {
                        showAiThemeSheet = false
                        onDismissAiThemeState()
                    }
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = false, onClick = {})
                        .testTag("use_ai_theme_dialog")
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = SatElectricBlue
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "AI Chat Theme Studio",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(
                                onClick = {
                                    showAiThemeSheet = false
                                    onDismissAiThemeState()
                                },
                                modifier = Modifier.testTag("ai_theme_close_button")
                            ) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Describe a mood, place, or palette. AI generates matching bubble colors and atmospheric art.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = aiPromptInput,
                            onValueChange = { aiPromptInput = it },
                            label = { Text("Theme style prompt") },
                            placeholder = { Text("e.g. Northern lights over snowy mountains") },
                            singleLine = false,
                            maxLines = 2,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_theme_prompt_input")
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            listOf(
                                "Aurora Midnight",
                                "Sahara Sunset",
                                "Emerald Rainforest",
                                "Pastel Sakura"
                            ).forEach { suggestion ->
                                AssistChip(
                                    onClick = { aiPromptInput = suggestion },
                                    label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Include AI wallpaper illustration",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Synthesizes a custom background image (30–60s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = includeAiWallpaper,
                                onCheckedChange = { includeAiWallpaper = it },
                                modifier = Modifier.testTag("ai_theme_include_wallpaper_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        when (aiThemeState) {
                            AiChatThemeGenState.GeneratingPalette -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp)
                                        .testTag("ai_theme_loading")
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Crafting AI color palette & patterns...")
                                }
                            }
                            is AiChatThemeGenState.GeneratingWallpaper -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp)
                                        .testTag("ai_theme_loading_wallpaper")
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Palette ready! Painting custom AI wallpaper (up to 60s)...")
                                }
                            }
                            is AiChatThemeGenState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_theme_error_card")
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = aiThemeState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                            is AiChatThemeGenState.Preview -> {
                                val resolvedPreview = remember(aiThemeState.config, isDarkTheme) {
                                    ChatThemeCatalog.resolve(aiThemeState.config, isDarkTheme)
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.5.dp, SatElectricBlue.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_theme_preview_card")
                                ) {
                                    Column {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(124.dp)
                                        ) {
                                            ChatThemeBackdrop(
                                                theme = resolvedPreview,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Column(
                                                verticalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(14.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = resolvedPreview.incomingBubbleColor,
                                                    modifier = Modifier.align(Alignment.Start)
                                                ) {
                                                    Text(
                                                        text = resolvedPreview.name,
                                                        color = resolvedPreview.incomingTextColor,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = resolvedPreview.outgoingBubbleColor,
                                                    modifier = Modifier.align(Alignment.End)
                                                ) {
                                                    Text(
                                                        text = "Ready to apply",
                                                        color = resolvedPreview.outgoingTextColor,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = aiThemeState.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                            AiChatThemeGenState.Idle -> Unit
                        }

                        val isGenerating = aiThemeState is AiChatThemeGenState.GeneratingPalette ||
                            aiThemeState is AiChatThemeGenState.GeneratingWallpaper
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            if (aiThemeState is AiChatThemeGenState.Preview) {
                                OutlinedButton(
                                    onClick = {
                                        onGenerateAiTheme(aiPromptInput, includeAiWallpaper)
                                    },
                                    enabled = aiPromptInput.isNotBlank()
                                ) {
                                    Text("Regenerate")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        onSelectConfig(aiThemeState.config)
                                        showAiThemeSheet = false
                                        onDismissAiThemeState()
                                    },
                                    modifier = Modifier.testTag("ai_theme_apply_button")
                                ) {
                                    Text("Apply Theme")
                                }
                            } else {
                                Button(
                                    onClick = {
                                        onGenerateAiTheme(aiPromptInput, includeAiWallpaper)
                                    },
                                    enabled = !isGenerating && aiPromptInput.isNotBlank(),
                                    modifier = Modifier.testTag("ai_theme_generate_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (isGenerating) "Generating..." else "Generate Theme")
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
private fun ThemeQuickActionCircle(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                content()
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ChatThemePreviewCard(
    preset: ChatThemePreset,
    resolvedTheme: ResolvedChatTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardScale by animateFloatAsState(
        targetValue = if (selected) 1.03f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "theme_card_scale_${preset.id}"
    )
    val borderStroke = when {
        selected -> BorderStroke(2.5.dp, SatElectricBlue)
        preset.category == ChatThemeCategory.MINIMAL -> BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        )
        else -> null
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        border = borderStroke,
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 4.dp else 1.dp),
        modifier = modifier
            .size(width = 114.dp, height = 186.dp)
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            ChatThemeBackdrop(
                theme = resolvedTheme,
                modifier = Modifier.fillMaxSize()
            )

            // Dual incoming + outgoing bubble silhouettes matching reference screenshot
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 18.dp)
            ) {
                Surface(
                    color = resolvedTheme.incomingBubbleColor,
                    shape = RoundedCornerShape(
                        topStart = 2.dp,
                        topEnd = 12.dp,
                        bottomStart = 12.dp,
                        bottomEnd = 12.dp
                    ),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .align(Alignment.Start)
                        .size(width = 58.dp, height = 26.dp)
                ) {}

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    color = resolvedTheme.outgoingBubbleColor,
                    shape = RoundedCornerShape(
                        topStart = 12.dp,
                        topEnd = 2.dp,
                        bottomStart = 12.dp,
                        bottomEnd = 12.dp
                    ),
                    shadowElevation = 1.5.dp,
                    modifier = Modifier
                        .align(Alignment.End)
                        .size(width = 58.dp, height = 26.dp)
                ) {}
            }

            if (selected) {
                Surface(
                    shape = CircleShape,
                    color = SatElectricBlue,
                    border = BorderStroke(2.dp, Color.White),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected theme",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedThemePreviewBox(
    theme: ResolvedChatTheme,
    animationStyle: ChatMessageAnimationStyle
) {
    val infiniteTransition = rememberInfiniteTransition(label = "animation_style_preview")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "anim_preview_pulse"
    )
    var triggerKey by remember(animationStyle) { mutableStateOf(0) }
    LaunchedEffect(animationStyle) {
        delay(60)
        triggerKey++
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(14.dp))
    ) {
        ChatThemeBackdrop(theme = theme, modifier = Modifier.fillMaxSize())
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 12.dp),
                color = theme.incomingBubbleColor,
                modifier = Modifier
                    .align(Alignment.Start)
                    .graphicsLayer {
                        when (animationStyle) {
                            ChatMessageAnimationStyle.SPRING_POP -> {
                                translationY = -pulse * 4f
                                val s = 0.97f + pulse * 0.04f
                                scaleX = s
                                scaleY = s
                            }
                            ChatMessageAnimationStyle.SLIDE_GLIDE -> {
                                translationX = -(1f - pulse) * 10f
                            }
                            ChatMessageAnimationStyle.FADE_MINIMAL -> {
                                alpha = 0.72f + pulse * 0.28f
                            }
                        }
                    }
            ) {
                Text(
                    text = "Hey! Love this theme",
                    color = theme.incomingTextColor,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(topStart = 12.dp, topEnd = 4.dp, bottomStart = 12.dp, bottomEnd = 12.dp),
                color = theme.outgoingBubbleColor,
                modifier = Modifier
                    .align(Alignment.End)
                    .graphicsLayer {
                        when (animationStyle) {
                            ChatMessageAnimationStyle.SPRING_POP -> {
                                translationY = pulse * 3f
                                val s = 1.01f - pulse * 0.03f
                                scaleX = s
                                scaleY = s
                            }
                            ChatMessageAnimationStyle.SLIDE_GLIDE -> {
                                translationX = (1f - pulse) * 10f
                            }
                            ChatMessageAnimationStyle.FADE_MINIMAL -> {
                                alpha = 0.78f + pulse * 0.22f
                            }
                        }
                    }
            ) {
                Text(
                    text = "${animationStyle.label} active ✨",
                    color = theme.outgoingTextColor,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
