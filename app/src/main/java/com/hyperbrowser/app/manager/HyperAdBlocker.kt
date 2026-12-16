package com.hyperbrowser.app.manager

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Lightweight host based ad/tracker blocker. The list lives in assets/adblock_hosts.txt.
 */
class HyperAdBlocker(context: Context) {
    private val blockedHosts: List<String> = try {
        context.assets.open("adblock_hosts.txt").bufferedReader().useLines { lines ->
            lines.map { it.trim().lowercase() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .toList()
        }
    } catch (_: Exception) {
        listOf("doubleclick.net", "googlesyndication.com", "googleadservices.com", "adnxs.com")
    }

    private val _blockedCount = MutableStateFlow(0)
    val blockedCount: StateFlow<Int> = _blockedCount

    fun shouldBlock(url: String): Boolean {
        val host = try { Uri.parse(url).host?.lowercase() } catch (_: Exception) { null } ?: return false
        for (pattern in blockedHosts) {
            if (SecurityManager.hostMatches(host, pattern)) return true
        }
        return false
    }

    fun recordBlocked() {
        _blockedCount.value = _blockedCount.value + 1
    }

    fun resetCounter() {
        _blockedCount.value = 0
    }
}
