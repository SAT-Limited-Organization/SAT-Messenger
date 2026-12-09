package com.example.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.example.R
import org.json.JSONObject

enum class ChatThemeCategory(val label: String) {
    FEATURED("Featured"),
    NATURE("Nature"),
    MINIMAL("Minimal")
}

enum class ChatWallpaperPattern(val storageKey: String) {
    NONE("none"),
    STARS_DOODLE("stars_doodle"),
    SUNSET_BIRDS("sunset_birds"),
    TOPO_WAVES("topo_waves"),
    RADIAL_GLOW("radial_glow"),
    GRID_SOFT("grid_soft");

    companion object {
        fun fromStorageKey(raw: String?): ChatWallpaperPattern {
            return entries.firstOrNull { it.storageKey.equals(raw, ignoreCase = true) } ?: NONE
        }
    }
}

enum class ChatMessageAnimationStyle(
    val storageKey: String,
    val label: String,
    val description: String
) {
    SPRING_POP(
        storageKey = "spring_pop",
        label = "Spring Swoop",
        description = "Playful directional spring bounce as new messages arrive"
    ),
    SLIDE_GLIDE(
        storageKey = "slide_glide",
        label = "Smooth Glide",
        description = "Crisp directional slide and soft scale-in"
    ),
    FADE_MINIMAL(
        storageKey = "fade_minimal",
        label = "Subtle Fade",
        description = "Gentle opacity transition with minimal motion"
    );

    companion object {
        fun fromStorageKey(raw: String?): ChatMessageAnimationStyle {
            return entries.firstOrNull { it.storageKey.equals(raw, ignoreCase = true) } ?: SPRING_POP
        }
    }
}

data class ChatThemePreset(
    val id: String,
    val name: String,
    val category: ChatThemeCategory,
    val outgoingBubbleColor: Color,
    val outgoingTextColor: Color,
    val incomingBubbleColor: Color,
    val incomingTextColor: Color,
    val backgroundStartColor: Color,
    val backgroundEndColor: Color,
    @DrawableRes val wallpaperDrawableRes: Int? = null,
    val patternStyle: ChatWallpaperPattern = ChatWallpaperPattern.NONE,
    val isDarkWallpaper: Boolean = false
)

data class ChatThemeConfig(
    val presetId: String = ChatThemeCatalog.DEFAULT_PRESET_ID,
    val customOutgoingHex: Long? = null,
    val customIncomingHex: Long? = null,
    val customWallpaperUri: String? = null,
    val aiThemeName: String? = null,
    val aiBackgroundStartHex: Long? = null,
    val aiBackgroundEndHex: Long? = null,
    val aiPattern: ChatWallpaperPattern? = null,
    val wallpaperDimAlpha: Float = 0.08f
) {
    fun toJsonString(): String {
        val obj = JSONObject()
        obj.put("presetId", presetId)
        customOutgoingHex?.let { obj.put("customOutgoingHex", it) }
        customIncomingHex?.let { obj.put("customIncomingHex", it) }
        customWallpaperUri?.takeIf { it.isNotBlank() }?.let { obj.put("customWallpaperUri", it) }
        aiThemeName?.takeIf { it.isNotBlank() }?.let { obj.put("aiThemeName", it) }
        aiBackgroundStartHex?.let { obj.put("aiBackgroundStartHex", it) }
        aiBackgroundEndHex?.let { obj.put("aiBackgroundEndHex", it) }
        aiPattern?.let { obj.put("aiPattern", it.storageKey) }
        obj.put("wallpaperDimAlpha", wallpaperDimAlpha.toDouble())
        return obj.toString()
    }

    companion object {
        fun fromJsonString(raw: String?): ChatThemeConfig? {
            if (raw.isNullOrBlank()) return null
            return try {
                val obj = JSONObject(raw)
                ChatThemeConfig(
                    presetId = obj.optString("presetId", ChatThemeCatalog.DEFAULT_PRESET_ID)
                        .ifBlank { ChatThemeCatalog.DEFAULT_PRESET_ID },
                    customOutgoingHex = if (obj.has("customOutgoingHex")) obj.getLong("customOutgoingHex") else null,
                    customIncomingHex = if (obj.has("customIncomingHex")) obj.getLong("customIncomingHex") else null,
                    customWallpaperUri = obj.optString("customWallpaperUri", "").takeIf { it.isNotBlank() },
                    aiThemeName = obj.optString("aiThemeName", "").takeIf { it.isNotBlank() },
                    aiBackgroundStartHex = if (obj.has("aiBackgroundStartHex")) obj.getLong("aiBackgroundStartHex") else null,
                    aiBackgroundEndHex = if (obj.has("aiBackgroundEndHex")) obj.getLong("aiBackgroundEndHex") else null,
                    aiPattern = if (obj.has("aiPattern")) {
                        ChatWallpaperPattern.fromStorageKey(obj.optString("aiPattern"))
                    } else null,
                    wallpaperDimAlpha = obj.optDouble("wallpaperDimAlpha", 0.08).toFloat().coerceIn(0f, 0.65f)
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class ResolvedChatTheme(
    val id: String,
    val name: String,
    val outgoingBubbleColor: Color,
    val outgoingTextColor: Color,
    val incomingBubbleColor: Color,
    val incomingTextColor: Color,
    val backgroundStartColor: Color,
    val backgroundEndColor: Color,
    @DrawableRes val wallpaperDrawableRes: Int? = null,
    val customWallpaperUri: String? = null,
    val patternStyle: ChatWallpaperPattern = ChatWallpaperPattern.NONE,
    val wallpaperDimAlpha: Float = 0.08f,
    val isDarkWallpaper: Boolean = false
)

object ChatThemeCatalog {
    const val DEFAULT_PRESET_ID = "default_minimal"
    const val AI_CUSTOM_PRESET_ID = "ai_generated_theme"

    val bubbleColorSwatches: List<Pair<String, Color>> = listOf(
        "SAT Blue" to SatOutgoingBubble,
        "Terracotta" to Color(0xFFD96D4B),
        "Burgundy" to Color(0xFF5D1323),
        "Sky Ice" to Color(0xFFCDE4FF),
        "Emerald" to Color(0xFF007A68),
        "Graphite" to Color(0xFF282B30),
        "Blush" to Color(0xFFFFD8E4),
        "Violet" to Color(0xFF5E47D2),
        "Mint" to Color(0xFF10B981),
        "Amber" to Color(0xFFE07A16)
    )

    val presets: List<ChatThemePreset> = listOf(
        // Featured
        ChatThemePreset(
            id = "desert_dusk",
            name = "Desert Dusk",
            category = ChatThemeCategory.FEATURED,
            outgoingBubbleColor = Color(0xFFD96D4B),
            outgoingTextColor = Color.White,
            incomingBubbleColor = Color(0xFFFCFCFD),
            incomingTextColor = Color(0xFF101828),
            backgroundStartColor = Color(0xFF2B59B0),
            backgroundEndColor = Color(0xFFF3B198),
            wallpaperDrawableRes = R.drawable.img_theme_desert_dusk,
            isDarkWallpaper = false
        ),
        ChatThemePreset(
            id = "terracotta_agave",
            name = "Terracotta",
            category = ChatThemeCategory.FEATURED,
            outgoingBubbleColor = Color(0xFF5D1323),
            outgoingTextColor = Color.White,
            incomingBubbleColor = Color(0xFFFFFFFF),
            incomingTextColor = Color(0xFF1A1C1E),
            backgroundStartColor = Color(0xFFE86627),
            backgroundEndColor = Color(0xFFCA4B17),
            wallpaperDrawableRes = R.drawable.img_theme_terracotta_agave,
            isDarkWallpaper = false
        ),
        ChatThemePreset(
            id = "sunny_stars",
            name = "Amber Stars",
            category = ChatThemeCategory.FEATURED,
            outgoingBubbleColor = Color(0xFFCDE4FF),
            outgoingTextColor = Color(0xFF0A2540),
            incomingBubbleColor = Color(0xFFFFFFFF),
            incomingTextColor = Color(0xFF101828),
            backgroundStartColor = Color(0xFFFFC81A),
            backgroundEndColor = Color(0xFFFFAF00),
            patternStyle = ChatWallpaperPattern.STARS_DOODLE,
            isDarkWallpaper = false
        ),
        ChatThemePreset(
            id = "obsidian_waves",
            name = "Obsidian",
            category = ChatThemeCategory.FEATURED,
            outgoingBubbleColor = Color(0xFF2A2E35),
            outgoingTextColor = Color.White,
            incomingBubbleColor = Color(0xFFF8FAFC),
            incomingTextColor = Color(0xFF0F172A),
            backgroundStartColor = Color(0xFF04060A),
            backgroundEndColor = Color(0xFF111827),
            wallpaperDrawableRes = R.drawable.img_theme_obsidian_waves,
            isDarkWallpaper = true
        ),
        ChatThemePreset(
            id = "sat_aurora",
            name = "SAT Aurora",
            category = ChatThemeCategory.FEATURED,
            outgoingBubbleColor = SatElectricBlue,
            outgoingTextColor = Color.White,
            incomingBubbleColor = Color(0xFF132743),
            incomingTextColor = Color(0xFFF1F5F9),
            backgroundStartColor = Color(0xFF071326),
            backgroundEndColor = Color(0xFF0E4768),
            patternStyle = ChatWallpaperPattern.TOPO_WAVES,
            isDarkWallpaper = true
        ),

        // Nature
        ChatThemePreset(
            id = "red_canyon",
            name = "Red Canyon",
            category = ChatThemeCategory.NATURE,
            outgoingBubbleColor = Color(0xFF6B1528),
            outgoingTextColor = Color.White,
            incomingBubbleColor = Color(0xFFFFFFFF),
            incomingTextColor = Color(0xFF1C1917),
            backgroundStartColor = Color(0xFFEBAAA0),
            backgroundEndColor = Color(0xFFD99589),
            wallpaperDrawableRes = R.drawable.img_theme_red_canyon,
            isDarkWallpaper = false
        ),
        ChatThemePreset(
            id = "crimson_sunset",
            name = "Sunset Birds",
            category = ChatThemeCategory.NATURE,
            outgoingBubbleColor = Color(0xFF2B2D30),
            outgoingTextColor = Color.White,
            incomingBubbleColor = Color(0xFFFFFFFF),
            incomingTextColor = Color(0xFF111827),
            backgroundStartColor = Color(0xFF645452),
            backgroundEndColor = Color(0xFF473A38),
            patternStyle = ChatWallpaperPattern.SUNSET_BIRDS,
            isDarkWallpaper = true
        ),
        ChatThemePreset(
            id = "coastal_cliffs",
            name = "Coastal Cove",
            category = ChatThemeCategory.NATURE,
            outgoingBubbleColor = Color(0xFF007A68),
            outgoingTextColor = Color.White,
            incomingBubbleColor = Color(0xFFFFFFFF),
            incomingTextColor = Color(0xFF0F172A),
            backgroundStartColor = Color(0xFF184D47),
            backgroundEndColor = Color(0xFF0F766E),
            wallpaperDrawableRes = R.drawable.img_theme_coastal_cliffs,
            isDarkWallpaper = false
        ),
        ChatThemePreset(
            id = "alpine_mist",
            name = "Alpine Mist",
            category = ChatThemeCategory.NATURE,
            outgoingBubbleColor = Color(0xFF1E5B4C),
            outgoingTextColor = Color.White,
            incomingBubbleColor = Color(0xFFFFFFFF),
            incomingTextColor = Color(0xFF102A24),
            backgroundStartColor = Color(0xFFD6EEF0),
            backgroundEndColor = Color(0xFFE7F2E8),
            patternStyle = ChatWallpaperPattern.RADIAL_GLOW,
            isDarkWallpaper = false
        ),

        // Minimal
        ChatThemePreset(
            id = DEFAULT_PRESET_ID,
            name = "Classic SAT",
            category = ChatThemeCategory.MINIMAL,
            outgoingBubbleColor = SatOutgoingBubble,
            outgoingTextColor = Color.White,
            incomingBubbleColor = SatIncomingBubbleLight,
            incomingTextColor = SatSlate900,
            backgroundStartColor = SatSlate50,
            backgroundEndColor = SatSlate50,
            patternStyle = ChatWallpaperPattern.NONE,
            isDarkWallpaper = false
        ),
        ChatThemePreset(
            id = "charcoal_minimal",
            name = "Graphite",
            category = ChatThemeCategory.MINIMAL,
            outgoingBubbleColor = Color(0xFF2B2D31),
            outgoingTextColor = Color.White,
            incomingBubbleColor = Color(0xFFECEFF3),
            incomingTextColor = Color(0xFF111827),
            backgroundStartColor = Color(0xFFFCFCFD),
            backgroundEndColor = Color(0xFFF8FAFC),
            patternStyle = ChatWallpaperPattern.GRID_SOFT,
            isDarkWallpaper = false
        ),
        ChatThemePreset(
            id = "blush_minimal",
            name = "Blush",
            category = ChatThemeCategory.MINIMAL,
            outgoingBubbleColor = Color(0xFFFFDCE5),
            outgoingTextColor = Color(0xFF431626),
            incomingBubbleColor = Color(0xFFF1F3F6),
            incomingTextColor = Color(0xFF18181B),
            backgroundStartColor = Color(0xFFFFFCFD),
            backgroundEndColor = Color(0xFFFFF7FA),
            patternStyle = ChatWallpaperPattern.NONE,
            isDarkWallpaper = false
        ),
        ChatThemePreset(
            id = "violet_minimal",
            name = "Electric Violet",
            category = ChatThemeCategory.MINIMAL,
            outgoingBubbleColor = Color(0xFF5D46D8),
            outgoingTextColor = Color.White,
            incomingBubbleColor = Color(0xFFF0F1F5),
            incomingTextColor = Color(0xFF111827),
            backgroundStartColor = Color(0xFFFCFCFF),
            backgroundEndColor = Color(0xFFF5F3FF),
            patternStyle = ChatWallpaperPattern.NONE,
            isDarkWallpaper = false
        ),
        ChatThemePreset(
            id = "emerald_minimal",
            name = "Mint Minimal",
            category = ChatThemeCategory.MINIMAL,
            outgoingBubbleColor = SatOnlineGreen,
            outgoingTextColor = Color.White,
            incomingBubbleColor = Color(0xFFEDF4F1),
            incomingTextColor = Color(0xFF0F241D),
            backgroundStartColor = Color(0xFFF8FCFA),
            backgroundEndColor = Color(0xFFF0FBF6),
            patternStyle = ChatWallpaperPattern.NONE,
            isDarkWallpaper = false
        )
    )

    fun presetById(id: String?): ChatThemePreset {
        return presets.firstOrNull { it.id == id } ?: presets.first { it.id == DEFAULT_PRESET_ID }
    }

    fun contrastingTextColor(bubbleColor: Color): Color {
        return if (bubbleColor.luminance() > 0.52f) Color(0xFF0F172A) else Color.White
    }

    fun resolve(config: ChatThemeConfig?, isAppDarkTheme: Boolean): ResolvedChatTheme {
        val activeConfig = config ?: ChatThemeConfig()
        val isAi = activeConfig.presetId == AI_CUSTOM_PRESET_ID &&
            activeConfig.aiBackgroundStartHex != null &&
            activeConfig.aiBackgroundEndHex != null

        val basePreset = presetById(activeConfig.presetId)

        val defaultBg = if (isAppDarkTheme) SatNavyDark else SatSlate50
        val defaultIncoming = if (isAppDarkTheme) SatIncomingBubbleDark else SatIncomingBubbleLight
        val defaultIncomingText = if (isAppDarkTheme) SatSlate100 else SatSlate900

        val bgStart = when {
            isAi -> Color(activeConfig.aiBackgroundStartHex!!.toInt())
            activeConfig.presetId == DEFAULT_PRESET_ID -> defaultBg
            else -> basePreset.backgroundStartColor
        }
        val bgEnd = when {
            isAi -> Color(activeConfig.aiBackgroundEndHex!!.toInt())
            activeConfig.presetId == DEFAULT_PRESET_ID -> defaultBg
            else -> basePreset.backgroundEndColor
        }

        val outgoing = activeConfig.customOutgoingHex?.let { Color(it.toInt()) }
            ?: basePreset.outgoingBubbleColor
        val outgoingText = if (activeConfig.customOutgoingHex != null) {
            contrastingTextColor(outgoing)
        } else {
            basePreset.outgoingTextColor
        }

        val incoming = activeConfig.customIncomingHex?.let { Color(it.toInt()) }
            ?: if (activeConfig.presetId == DEFAULT_PRESET_ID) defaultIncoming else basePreset.incomingBubbleColor
        val incomingText = if (activeConfig.customIncomingHex != null) {
            contrastingTextColor(incoming)
        } else if (activeConfig.presetId == DEFAULT_PRESET_ID) {
            defaultIncomingText
        } else {
            basePreset.incomingTextColor
        }

        val hasCustomWallpaper = !activeConfig.customWallpaperUri.isNullOrBlank()
        val darkWallpaper = when {
            hasCustomWallpaper -> activeConfig.wallpaperDimAlpha >= 0.25f
            isAi -> bgStart.luminance() < 0.35f
            activeConfig.presetId == DEFAULT_PRESET_ID -> isAppDarkTheme
            else -> basePreset.isDarkWallpaper
        }

        return ResolvedChatTheme(
            id = activeConfig.presetId,
            name = activeConfig.aiThemeName ?: basePreset.name,
            outgoingBubbleColor = outgoing,
            outgoingTextColor = outgoingText,
            incomingBubbleColor = incoming,
            incomingTextColor = incomingText,
            backgroundStartColor = bgStart,
            backgroundEndColor = bgEnd,
            wallpaperDrawableRes = if (hasCustomWallpaper || isAi) null else basePreset.wallpaperDrawableRes,
            customWallpaperUri = activeConfig.customWallpaperUri,
            patternStyle = activeConfig.aiPattern ?: if (hasCustomWallpaper) ChatWallpaperPattern.NONE else basePreset.patternStyle,
            wallpaperDimAlpha = if (activeConfig.presetId == DEFAULT_PRESET_ID && !hasCustomWallpaper) 0f else activeConfig.wallpaperDimAlpha,
            isDarkWallpaper = darkWallpaper
        )
    }

    fun colorToArgbLong(color: Color): Long = color.toArgb().toLong() and 0xFFFFFFFFL
}
