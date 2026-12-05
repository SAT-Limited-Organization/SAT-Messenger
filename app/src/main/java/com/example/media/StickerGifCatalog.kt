package com.example.media

import com.example.util.MediaAttachmentHelper

data class StickerAsset(
    val id: String,
    val label: String,
    val category: String,
    val tags: List<String>
) {
    val uri: String get() = "${MediaAttachmentHelper.STICKER_URI_PREFIX}$id"
}

data class GifAsset(
    val id: String,
    val label: String,
    val category: String,
    val tags: List<String>
) {
    val uri: String get() = "${MediaAttachmentHelper.GIF_URI_PREFIX}$id"
}

object StickerGifCatalog {

    val stickerCategories = listOf("All", "My Vault", "Reactions", "Work", "Cheers")
    val gifCategories = listOf("All", "Reactions", "Celebration", "Status")

    val stickers: List<StickerAsset> = listOf(
        StickerAsset(
            id = "sat_rocket",
            label = "Ship It",
            category = "Work",
            tags = listOf("rocket", "launch", "ship", "deploy", "fast", "go")
        ),
        StickerAsset(
            id = "sat_thumbs_up",
            label = "Approved",
            category = "Reactions",
            tags = listOf("thumbs", "up", "yes", "approve", "good", "nice", "agree")
        ),
        StickerAsset(
            id = "sat_celebrate",
            label = "Celebrate",
            category = "Cheers",
            tags = listOf("party", "confetti", "celebrate", "congrats", "win", "cheers")
        ),
        StickerAsset(
            id = "sat_coffee",
            label = "Coffee Break",
            category = "Work",
            tags = listOf("coffee", "tea", "break", "morning", "cafe", "mug")
        ),
        StickerAsset(
            id = "sat_fire",
            label = "On Fire",
            category = "Cheers",
            tags = listOf("fire", "lit", "hot", "awesome", "flame", "energy")
        ),
        StickerAsset(
            id = "sat_heart",
            label = "Appreciated",
            category = "Reactions",
            tags = listOf("heart", "love", "thanks", "like", "care")
        ),
        StickerAsset(
            id = "sat_mind_blown",
            label = "Mind Blown",
            category = "Reactions",
            tags = listOf("wow", "mind", "blown", "amazing", "shock", "boom")
        ),
        StickerAsset(
            id = "sat_laugh",
            label = "LOL",
            category = "Reactions",
            tags = listOf("lol", "haha", "laugh", "funny", "smile", "joy")
        ),
        StickerAsset(
            id = "sat_sync_ok",
            label = "All Synced",
            category = "Work",
            tags = listOf("ok", "done", "check", "synced", "ready", "verified")
        ),
        StickerAsset(
            id = "sat_standup",
            label = "Standup Go",
            category = "Work",
            tags = listOf("standup", "meeting", "notes", "team", "go", "sync")
        ),
        StickerAsset(
            id = "sat_focus",
            label = "On Target",
            category = "Work",
            tags = listOf("target", "focus", "goal", "bullseye", "deep", "work")
        ),
        StickerAsset(
            id = "sat_wave",
            label = "Hello!",
            category = "Cheers",
            tags = listOf("hi", "hello", "hey", "wave", "welcome", "greet")
        )
    )

    val gifs: List<GifAsset> = listOf(
        GifAsset(
            id = "gif_rocket_launch",
            label = "Rocket Launch",
            category = "Celebration",
            tags = listOf("rocket", "launch", "deploy", "ship", "space", "go")
        ),
        GifAsset(
            id = "gif_confetti_burst",
            label = "Confetti Burst",
            category = "Celebration",
            tags = listOf("confetti", "party", "celebrate", "congrats", "win", "sparkle")
        ),
        GifAsset(
            id = "gif_heart_pulse",
            label = "Heart Pulse",
            category = "Reactions",
            tags = listOf("heart", "love", "pulse", "thanks", "care", "sweet")
        ),
        GifAsset(
            id = "gif_thumbs_bounce",
            label = "Thumbs Bounce",
            category = "Reactions",
            tags = listOf("thumbs", "up", "yes", "approved", "agree", "great")
        ),
        GifAsset(
            id = "gif_fire_blaze",
            label = "Blazing",
            category = "Celebration",
            tags = listOf("fire", "lit", "flame", "hot", "hype", "streak")
        ),
        GifAsset(
            id = "gif_wave_spark",
            label = "Hi Sparkle",
            category = "Reactions",
            tags = listOf("hi", "hello", "hey", "wave", "greet", "chat")
        ),
        GifAsset(
            id = "gif_radar_ping",
            label = "Live Ping",
            category = "Status",
            tags = listOf("ping", "radar", "online", "live", "signal", "sync")
        ),
        GifAsset(
            id = "gif_coffee_steam",
            label = "Coffee Steam",
            category = "Status",
            tags = listOf("coffee", "steam", "break", "morning", "brb", "mug")
        )
    )

    fun searchStickers(query: String, category: String = "All"): List<StickerAsset> {
        val trimmed = query.trim().lowercase()
        return stickers.filter { item ->
            val matchesCat = category == "All" || item.category.equals(category, ignoreCase = true)
            val matchesQuery = trimmed.isEmpty() ||
                item.label.lowercase().contains(trimmed) ||
                item.category.lowercase().contains(trimmed) ||
                item.tags.any { it.contains(trimmed) }
            matchesCat && matchesQuery
        }
    }

    fun searchGifs(query: String, category: String = "All"): List<GifAsset> {
        val trimmed = query.trim().lowercase()
        return gifs.filter { item ->
            val matchesCat = category == "All" || item.category.equals(category, ignoreCase = true)
            val matchesQuery = trimmed.isEmpty() ||
                item.label.lowercase().contains(trimmed) ||
                item.category.lowercase().contains(trimmed) ||
                item.tags.any { it.contains(trimmed) }
            matchesCat && matchesQuery
        }
    }
}
