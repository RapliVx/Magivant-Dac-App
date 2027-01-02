package com.rapli.magivant.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rapli.magivant.about.MagivantAboutInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import java.awt.Desktop
import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.TimeUnit

private const val DESKTOP_VERSION_BADGE = "4.5-Desktop-Expressive"

@Volatile
private var cachedAvatarUrl: String? = null

@Volatile
private var cachedAvatarBitmap: ImageBitmap? = null

private suspend fun loadGitHubAvatar(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
    if (cachedAvatarUrl == url && cachedAvatarBitmap != null) {
        return@withContext cachedAvatarBitmap
    }
    val bitmap = runCatching {
        val connection = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "Magivant-DAC-App")
        }
        try {
            if (connection.responseCode !in 200..299) return@runCatching null
            val bytes = connection.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return@runCatching null
            SkiaImage.makeFromEncoded(bytes).use { it.toComposeImageBitmap() }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
    if (bitmap != null) {
        cachedAvatarUrl = url
        cachedAvatarBitmap = bitmap
    }
    bitmap
}

internal fun openExternalUrl(url: String, scope: kotlinx.coroutines.CoroutineScope) {
    scope.launch(Dispatchers.IO) {
        if (DesktopPlatform.isWindows) {
            val openedDesktop = runCatching {
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().browse(URI(url))
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (!openedDesktop) {
                runCatching {
                    ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url)
                        .redirectErrorStream(true)
                        .start()
                }
            }
            return@launch
        }
        val candidates = buildList {
            add(listOf("xdg-open", url))
            add(listOf("gio", "open", url))
            add(listOf("kde-open", url))
            val envBrowser = System.getenv("BROWSER")?.trim()
            if (!envBrowser.isNullOrEmpty()) {
                val parts = envBrowser.split(Regex("\\s+")).filter(String::isNotBlank)
                if (parts.isNotEmpty()) add(parts + url)
            }
        }
        val opened = candidates.any { command ->
            runCatching {
                val process = ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .start()
                val finished = process.waitFor(5, TimeUnit.SECONDS)
                !finished || process.exitValue() == 0
            }.getOrDefault(false)
        }
        if (!opened) {
            runCatching {
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().browse(URI(url))
                }
            }
        }
    }
}

@Composable
fun AboutWorkspace(appLogo: ImageVector?) {
    val cs = MaterialTheme.colorScheme
    val themeMeta = LocalDesktopThemeMeta.current
    val strings = LocalDesktopStrings.current
    val scope = rememberCoroutineScope()
    val primaryPaneColor = if (themeMeta.isAmoled) Color.Black else if (themeMeta.isDark) cs.surface else cs.surfaceContainerLowest

    var profile by remember { mutableStateOf(MagivantAboutInfo.defaultProfile) }
    var avatarBitmap by remember { mutableStateOf(cachedAvatarBitmap) }

    LaunchedEffect(Unit) {
        val live = withContext(Dispatchers.IO) { MagivantAboutInfo.fetchLiveProfile() }
        profile = live
        val avatar = loadGitHubAvatar(live.avatarUrl)
        if (avatar != null) avatarBitmap = avatar
    }

    RoundedPane(color = primaryPaneColor, isPrimary = true, modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 820.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                PaneHeader(strings.get("about_title"), strings.get("about_subtitle"))

                DesktopExpressiveList(
                    content = listOf {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cs.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                if (appLogo != null) {
                                    Icon(
                                        imageVector = appLogo,
                                        contentDescription = "Leteciel Magivant Logo",
                                        tint = cs.onPrimaryContainer,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                scaleX = 1.45f
                                                scaleY = 1.45f
                                            }
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.GraphicEq,
                                        contentDescription = null,
                                        tint = cs.onPrimaryContainer,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Magivant DAC",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = cs.secondaryContainer
                                    ) {
                                        Text(
                                            text = DESKTOP_VERSION_BADGE,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = strings.get("about_desktop_desc"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                )

                DesktopExpressiveList(
                    title = strings.get("about_developer_section"),
                    content = listOf {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { openExternalUrl(profile.profileUrl, scope) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(cs.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = profile.name.firstOrNull()?.uppercase() ?: "R",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onPrimaryContainer
                                )
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = avatarBitmap != null,
                                    enter = fadeIn(DesktopMotion.slowEffectsSpec())
                                ) {
                                    avatarBitmap?.let { bmp ->
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = "${profile.name} GitHub avatar",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface
                                )
                                Text(
                                    text = "@${profile.login}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = cs.primary
                                )
                                Text(
                                    text = profile.bio,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = { openExternalUrl(profile.profileUrl, scope) },
                                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                            ) {
                                Text(
                                    text = strings.get("about_open_github"),
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                )

                val projectCard: @Composable (Modifier) -> Unit = { mod ->
                    DesktopExpressiveList(
                        title = strings.get("about_project_section"),
                        modifier = mod,
                        fillItemHeight = false,
                        content = listOf(
                            {
                                AboutLinkRow(
                                    icon = Icons.Filled.Code,
                                    title = strings.get("about_github_repo"),
                                    subtitle = "${profile.login}/Magivant-Dac-App",
                                    onClick = { openExternalUrl(profile.repositoryUrl, scope) }
                                )
                            },
                            {
                                AboutLinkRow(
                                    icon = Icons.Filled.NewReleases,
                                    title = strings.get("about_releases"),
                                    subtitle = strings.get("about_releases_summary"),
                                    onClick = { openExternalUrl(profile.releasesUrl, scope) }
                                )
                            },
                            {
                                AboutLinkRow(
                                    icon = Icons.Filled.BugReport,
                                    title = strings.get("about_report_issue"),
                                    subtitle = strings.get("about_report_issue_summary"),
                                    onClick = { openExternalUrl(profile.issuesUrl, scope) }
                                )
                            }
                        )
                    )
                }

                val hardwareCard: @Composable (Modifier) -> Unit = { mod ->
                    DesktopExpressiveList(
                        title = strings.get("about_hardware_section"),
                        modifier = mod,
                        fillItemHeight = isWide,
                        content = listOf(
                            {
                                AboutInfoRow(
                                    icon = Icons.Filled.Memory,
                                    title = strings.get("hardware_dac_chip"),
                                    subtitle = strings.get("about_dac_chip_subtitle")
                                )
                            },
                            {
                                AboutInfoRow(
                                    icon = Icons.Filled.Usb,
                                    title = strings.get("hardware_usb_bridge"),
                                    subtitle = strings.get("about_usb_bridge_subtitle")
                                )
                            }
                        )
                    )
                }

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        projectCard(Modifier.weight(1f).fillMaxHeight())
                        hardwareCard(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    projectCard(Modifier.fillMaxWidth())
                    hardwareCard(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun AboutLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, color = cs.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = cs.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun AboutInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, color = cs.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
    }
}
