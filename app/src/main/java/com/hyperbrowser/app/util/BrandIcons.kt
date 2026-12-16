package com.hyperbrowser.app.util

import com.hyperbrowser.app.R

/** Maps the stored shortcut icon key to one of the bundled brand drawables. */
fun brandIconRes(key: String): Int? = when (key.lowercase()) {
    "google" -> R.drawable.ic_brand_google
    "youtube" -> R.drawable.ic_brand_youtube
    "facebook" -> R.drawable.ic_brand_facebook
    "x" -> R.drawable.ic_brand_x
    "instagram" -> R.drawable.ic_brand_instagram
    "tiktok" -> R.drawable.ic_brand_tiktok
    "whatsapp" -> R.drawable.ic_brand_whatsapp
    "amazon" -> R.drawable.ic_brand_amazon
    "wikipedia" -> R.drawable.ic_brand_wikipedia
    else -> null
}

val shortcutIconChoices: List<Pair<String, String>> = listOf(
    "google" to "Google",
    "youtube" to "YouTube",
    "facebook" to "Facebook",
    "x" to "X",
    "instagram" to "Instagram",
    "tiktok" to "TikTok",
    "whatsapp" to "WhatsApp",
    "amazon" to "Amazon",
    "wikipedia" to "Wikipedia",
    "custom" to "Custom"
)
