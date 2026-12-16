package com.hyperbrowser.app.util

import com.hyperbrowser.app.data.ShortcutEntity

/** In-memory default shortcuts (used before seed or in the Incognito process). */
fun defaultShortcutList(): List<ShortcutEntity> = listOf(
    Triple("Google", "https://www.google.com", "google"),
    Triple("YouTube", "https://www.youtube.com", "youtube"),
    Triple("Facebook", "https://www.facebook.com", "facebook"),
    Triple("X", "https://x.com", "x"),
    Triple("Instagram", "https://www.instagram.com", "instagram"),
    Triple("TikTok", "https://www.tiktok.com", "tiktok"),
    Triple("WhatsApp", "https://web.whatsapp.com", "whatsapp"),
    Triple("Amazon", "https://www.amazon.com", "amazon")
).mapIndexed { index, (name, url, icon) ->
    ShortcutEntity(id = -(index + 1).toLong(), name = name, url = url, iconKey = icon, position = index)
}
