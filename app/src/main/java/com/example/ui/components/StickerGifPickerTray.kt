package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CustomSticker
import com.example.media.GifAsset
import com.example.media.StickerAsset
import com.example.media.StickerGifCatalog
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatTeal
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StickerGifPickerTray(
    onSelectSticker: (StickerAsset) -> Unit,
    onSelectGif: (GifAsset) -> Unit,
    onPickCustomSticker: () -> Unit,
    onPickDeviceGif: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    customStickers: List<CustomSticker> = emptyList(),
    onSelectCustomSticker: (CustomSticker) -> Unit = {},
    onDeleteCustomSticker: (CustomSticker) -> Unit = {},
    onOpenWhatsAppImport: (() -> Unit)? = null
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Stickers, 1 = GIFs
    var searchQuery by remember { mutableStateOf("") }
    var selectedStickerCategory by remember { mutableStateOf("All") }
    var selectedGifCategory by remember { mutableStateOf("All") }

    val filteredCustomStickers = remember(customStickers, searchQuery, selectedStickerCategory) {
        if (selectedStickerCategory != "All" && selectedStickerCategory != "My Vault") {
            emptyList()
        } else {
            val trimmed = searchQuery.trim().lowercase()
            customStickers.filter { item ->
                trimmed.isEmpty() ||
                    item.label.lowercase().contains(trimmed) ||
                    item.sourceType.lowercase().contains(trimmed) ||
                    (item.linkedPhoneNumber?.lowercase()?.contains(trimmed) == true)
            }
        }
    }
    val filteredStickers = remember(searchQuery, selectedStickerCategory) {
        if (selectedStickerCategory == "My Vault") {
            emptyList()
        } else {
            StickerGifCatalog.searchStickers(searchQuery, selectedStickerCategory)
        }
    }
    val filteredGifs = remember(searchQuery, selectedGifCategory) {
        StickerGifCatalog.searchGifs(searchQuery, selectedGifCategory)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(312.dp)
            .testTag("sticker_gif_picker_tray")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            // Top Tabs + Import Action + Close
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        PickerTabPill(
                            label = stringResource(R.string.stickers_tab_label),
                            icon = Icons.Default.EmojiEmotions,
                            selected = selectedTab == 0,
                            accentColor = SatElectricBlue,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier.testTag("picker_tab_stickers")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        PickerTabPill(
                            label = stringResource(R.string.gifs_tab_label),
                            icon = Icons.Default.Gif,
                            selected = selectedTab == 1,
                            accentColor = SatTeal,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.testTag("picker_tab_gifs")
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                OutlinedButton(
                    onClick = {
                        if (selectedTab == 0) onPickCustomSticker() else onPickDeviceGif()
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(if (selectedTab == 0) "pick_custom_sticker_button" else "pick_device_gif_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = null,
                        tint = if (selectedTab == 0) SatElectricBlue else SatTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(
                            if (selectedTab == 0) R.string.pick_custom_sticker else R.string.pick_device_gif
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("close_sticker_gif_picker_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close picker"
                    )
                }
            }

            // Search Input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.sticker_gif_search_placeholder),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = if (selectedTab == 0) SatElectricBlue else SatTeal,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.testTag("sticker_gif_search_clear")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = if (selectedTab == 0) SatElectricBlue else SatTeal,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .testTag("sticker_gif_search_input")
            )

            // Category Filter Chips
            val categories = if (selectedTab == 0) {
                StickerGifCatalog.stickerCategories
            } else {
                StickerGifCatalog.gifCategories
            }
            val activeCategory = if (selectedTab == 0) selectedStickerCategory else selectedGifCategory

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (selectedTab == 0 && onOpenWhatsAppImport != null) {
                    item(key = "whatsapp_import_chip") {
                        AssistChip(
                            onClick = onOpenWhatsAppImport,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = null,
                                    tint = Color(0xFF25D366),
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.whatsapp_stickers_button),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = Color(0xFF25D366).copy(alpha = 0.14f),
                                labelColor = Color(0xFF158A42)
                            ),
                            border = BorderStroke(1.dp, Color(0xFF25D366).copy(alpha = 0.4f)),
                            modifier = Modifier.testTag("open_whatsapp_stickers_button")
                        )
                    }
                }
                items(categories) { category ->
                    val isSelected = activeCategory == category
                    val chipLabel = if (selectedTab == 0 && category == "My Vault" && customStickers.isNotEmpty()) {
                        "$category (${customStickers.size})"
                    } else {
                        category
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (selectedTab == 0) {
                                selectedStickerCategory = category
                            } else {
                                selectedGifCategory = category
                            }
                        },
                        label = {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = (if (selectedTab == 0) SatElectricBlue else SatTeal).copy(alpha = 0.2f),
                            selectedLabelColor = if (selectedTab == 0) SatElectricBlue else SatTeal
                        ),
                        modifier = Modifier.testTag("picker_category_$category")
                    )
                }
            }

            // Grid Content
            if (selectedTab == 0) {
                if (filteredCustomStickers.isEmpty() && filteredStickers.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp)
                            .testTag("sticker_picker_empty")
                    ) {
                        Text(
                            text = if (selectedStickerCategory == "My Vault") {
                                stringResource(R.string.whatsapp_vault_empty)
                            } else {
                                "No matching stickers found"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (selectedStickerCategory == "My Vault" && onOpenWhatsAppImport != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onOpenWhatsAppImport,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF25D366),
                                    contentColor = Color(0xFF062E18)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("vault_empty_import_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.whatsapp_vault_import_files),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    val trayScope = rememberCoroutineScope()
                    val trayFloatTransition = rememberInfiniteTransition(label = "sticker_tray_float")
                    val trayFloatPhase by trayFloatTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = (2f * PI).toFloat(),
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 2800, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "sticker_tray_phase"
                    )

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("sticker_picker_grid")
                    ) {
                        itemsIndexed(filteredCustomStickers, key = { _, it -> "vault_${it.id}" }) { index, customSticker ->
                            val tileScale = remember(customSticker.id) { Animatable(1f) }
                            val phase = trayFloatPhase + index * 0.7f
                            val floatY = sin(phase) * 2.2f
                            val tilt = sin(phase * 0.5f) * 1.8f

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, Color(0xFF25D366).copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .minimumInteractiveComponentSize()
                                    .graphicsLayer {
                                        scaleX = tileScale.value
                                        scaleY = tileScale.value
                                    }
                                    .clip(RoundedCornerShape(14.dp))
                                    .combinedClickable(
                                        onClick = {
                                            trayScope.launch {
                                                tileScale.animateTo(1.1f, tween(70))
                                                tileScale.animateTo(
                                                    1f,
                                                    spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                                                )
                                            }
                                            onSelectCustomSticker(customSticker)
                                        },
                                        onLongClick = { onDeleteCustomSticker(customSticker) }
                                    )
                                    .testTag("custom_sticker_item_${customSticker.id}")
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp)
                                    ) {
                                        val stickerRequest = rememberDecodedImageRequest(customSticker.imageUrl, crossfade = false)
                                        AsyncImage(
                                            model = stickerRequest ?: customSticker.imageUrl,
                                            contentDescription = customSticker.label,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    translationY = floatY
                                                    rotationZ = tilt
                                                }
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = customSticker.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = Color(0xFF25D366).copy(alpha = 0.85f),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(4.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.whatsapp_sticker_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                        itemsIndexed(filteredStickers, key = { _, it -> it.id }) { index, sticker ->
                            val tileScale = remember(sticker.id) { Animatable(1f) }
                            val phase = trayFloatPhase + index * 0.65f
                            val floatY = sin(phase) * 2.2f
                            val tilt = sin(phase * 0.5f) * 1.8f

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .minimumInteractiveComponentSize()
                                    .graphicsLayer {
                                        scaleX = tileScale.value
                                        scaleY = tileScale.value
                                    }
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        trayScope.launch {
                                            tileScale.animateTo(1.1f, tween(70))
                                            tileScale.animateTo(
                                                1f,
                                                spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                                            )
                                        }
                                        onSelectSticker(sticker)
                                    }
                                    .testTag("sticker_item_${sticker.id}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(6.dp)
                                ) {
                                    val stickerRequest = rememberDecodedImageRequest(sticker.uri, crossfade = false)
                                    AsyncImage(
                                        model = stickerRequest ?: sticker.uri,
                                        contentDescription = sticker.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                translationY = floatY
                                                rotationZ = tilt
                                            }
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = sticker.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (filteredGifs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("gif_picker_empty"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No matching GIFs found",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("gif_picker_grid")
                    ) {
                        items(filteredGifs, key = { it.id }) { gif ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF0A2540),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectGif(gif) }
                                    .testTag("gif_item_${gif.id}")
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    val gifRequest = rememberDecodedImageRequest(gif.uri, crossfade = false)
                                    AsyncImage(
                                        model = gifRequest ?: gif.uri,
                                        contentDescription = gif.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color.Black.copy(alpha = 0.65f),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.gif_badge_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SatTeal,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                    ) {
                                        Text(
                                            text = gif.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
private fun PickerTabPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = if (selected) accentColor else Color.Transparent,
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
