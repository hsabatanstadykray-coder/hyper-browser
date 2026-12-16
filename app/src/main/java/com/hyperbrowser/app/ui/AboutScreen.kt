package com.hyperbrowser.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperbrowser.app.BuildConfig
import com.hyperbrowser.app.data.BrowserSettings
import com.hyperbrowser.app.data.DeveloperConfig
import com.hyperbrowser.app.ui.theme.HyperTheme

@Composable
private fun AboutLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowIcon(icon = icon)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, color = colors.textSecondary, fontSize = 11.sp)
        }
        Text(
            text = "Open",
            color = colors.primary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun AboutScreen(
    settings: BrowserSettings,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val colors = HyperTheme.colors
    val context = LocalContext.current

    fun shareApp() {
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Hyper Browser")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Hyper Browser — fast, private, powerful browsing.\nDownload it here: ${DeveloperConfig.SHARE_APP_URL}"
                )
            }
            context.startActivity(Intent.createChooser(send, "Share Hyper Browser"))
        } catch (_: Exception) {
            onMessage("No app available to share")
        }
    }

    fun rateApp() {
        val packageName = context.packageName
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
        try {
            if (market.resolveActivity(context.packageManager) != null) {
                context.startActivity(market)
            } else {
                onOpenUrl(DeveloperConfig.RATE_APP_URL)
            }
        } catch (_: Exception) {
            onOpenUrl(DeveloperConfig.RATE_APP_URL)
        }
    }

    fun contact() {
        try {
            val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${DeveloperConfig.CONTACT_EMAIL}")).apply {
                putExtra(Intent.EXTRA_SUBJECT, "Hyper Browser feedback")
            }
            if (mail.resolveActivity(context.packageManager) != null) {
                context.startActivity(mail)
            } else {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("Hyper Browser email", DeveloperConfig.CONTACT_EMAIL))
                onMessage("No email app found. Address copied: ${DeveloperConfig.CONTACT_EMAIL}")
            }
        } catch (_: Exception) {
            onMessage("Unable to open email. Write to ${DeveloperConfig.CONTACT_EMAIL}")
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            HyperTopBar(title = "About", onBack = onBack)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PlanetOrbitArt(modifier = Modifier.fillMaxSize())
                }
                Text(
                    text = "Hyper Browser",
                    color = colors.textPrimary,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.primary.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Version ${DeveloperConfig.VERSION_NAME}",
                        color = colors.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Fast. Private. Yours.",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Hyper Browser is a powerful, privacy-minded Android browser built with a real WebView engine, incognito sessions, a built-in ad blocker, downloads, bookmarks and history.",
                    color = colors.textSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AboutLinkRow(
                        icon = Icons.Default.Share,
                        title = "Share App",
                        subtitle = "Tell friends about Hyper Browser",
                        onClick = { shareApp() }
                    )
                    AboutLinkRow(
                        icon = Icons.Default.Star,
                        title = "Rate App",
                        subtitle = "Rate Hyper Browser on the Play Store",
                        onClick = { rateApp() }
                    )
                    AboutLinkRow(
                        icon = Icons.Default.Email,
                        title = "Contact",
                        subtitle = DeveloperConfig.CONTACT_EMAIL,
                        onClick = { contact() }
                    )
                    AboutLinkRow(
                        icon = Icons.Default.Language,
                        title = "Website",
                        subtitle = "Developer website & source",
                        onClick = { onOpenUrl(DeveloperConfig.DEVELOPER_WEBSITE) }
                    )
                    AboutLinkRow(
                        icon = Icons.Default.Lock,
                        title = "Privacy Policy",
                        subtitle = "How Hyper Browser protects your data",
                        onClick = { onOpenUrl(DeveloperConfig.PRIVACY_POLICY_URL) }
                    )
                    AboutLinkRow(
                        icon = Icons.Default.Description,
                        title = "Terms of Service",
                        subtitle = "Rules for using Hyper Browser",
                        onClick = { onOpenUrl(DeveloperConfig.TERMS_OF_SERVICE_URL) }
                    )
                }

                Spacer(Modifier.height(26.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.border)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Designed and built by ${DeveloperConfig.DEVELOPER_NAME}",
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "© ${DeveloperConfig.COPYRIGHT_YEAR} ${DeveloperConfig.DEVELOPER_NAME}. All rights reserved.",
                    color = colors.textSecondary.copy(alpha = 0.75f),
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Build ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    color = colors.textSecondary.copy(alpha = 0.6f),
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(26.dp))
            }
        }
    }
}
