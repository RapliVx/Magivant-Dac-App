package com.rapli.magivant.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.rapli.magivant.R
import com.rapli.magivant.about.MagivantAboutInfo
import com.rapli.magivant.ui.components.ExpressiveList
import com.rapli.magivant.ui.components.ExpressiveListItem
import com.rapli.magivant.ui.components.TonalCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MagivantAboutScreen(
    bottomInnerPadding: Dp,
    onScrollabilityChanged: (Boolean, Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    val minOverflowPx = with(LocalDensity.current) { 96.dp.roundToPx() }
    val canScroll by remember(scrollState, minOverflowPx) {
        derivedStateOf { scrollState.maxValue > minOverflowPx }
    }
    val isAtTop by remember(scrollState) {
        derivedStateOf { scrollState.value == 0 }
    }
    LaunchedEffect(canScroll, isAtTop) {
        onScrollabilityChanged(canScroll, isAtTop)
    }

    var profile by remember { mutableStateOf(MagivantAboutInfo.defaultProfile) }
    val imageLoader = remember(context) { MagivantImageLoader.get(context) }
    val versionName = remember(context) { readAppVersionName(context) }

    LaunchedEffect(Unit) {
        profile = withContext(Dispatchers.IO) {
            MagivantAboutInfo.fetchLiveProfile()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomInnerPadding + 24.dp
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TonalCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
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
                    Icon(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = "Leteciel Magivant Logo",
                        tint = cs.onPrimaryContainer,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.45f
                                scaleY = 1.45f
                            }
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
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
                            text = versionName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.about_android_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }

        ExpressiveList(
            title = stringResource(R.string.about_developer_section),
            content = listOf {
                ExpressiveListItem(
                    onClick = { openUrl(context, profile.profileUrl) },
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(cs.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = profile.name.firstOrNull()?.uppercase() ?: "R",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = cs.onPrimaryContainer
                            )
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(profile.avatarUrl)
                                    .crossfade(true)
                                    .build(),
                                imageLoader = imageLoader,
                                contentDescription = "${profile.name} GitHub avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }
                    },
                    headlineContent = {
                        Text(
                            text = profile.name,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface
                        )
                    },
                    supportingContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "@${profile.login}",
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.primary
                            )
                            Text(
                                text = profile.bio,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    },
                    trailingContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open GitHub profile",
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        )

        ExpressiveList(
            title = stringResource(R.string.about_project_section),
            content = listOf(
                {
                    ExpressiveListItem(
                        onClick = { openUrl(context, profile.repositoryUrl) },
                        leadingContent = {
                            Icon(Icons.Filled.Code, contentDescription = null, tint = cs.primary)
                        },
                        headlineContent = { Text(stringResource(R.string.about_github_repo), color = cs.onSurface) },
                        supportingContent = { Text("${profile.login}/Magivant-Dac-App", color = cs.onSurfaceVariant) },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    )
                },
                {
                    ExpressiveListItem(
                        onClick = { openUrl(context, profile.releasesUrl) },
                        leadingContent = {
                            Icon(Icons.Filled.NewReleases, contentDescription = null, tint = cs.primary)
                        },
                        headlineContent = { Text(stringResource(R.string.about_releases), color = cs.onSurface) },
                        supportingContent = { Text(stringResource(R.string.about_releases_summary), color = cs.onSurfaceVariant) },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    )
                },
                {
                    ExpressiveListItem(
                        onClick = { openUrl(context, profile.issuesUrl) },
                        leadingContent = {
                            Icon(Icons.Filled.BugReport, contentDescription = null, tint = cs.primary)
                        },
                        headlineContent = { Text(stringResource(R.string.about_report_issue), color = cs.onSurface) },
                        supportingContent = { Text(stringResource(R.string.about_report_issue_summary), color = cs.onSurfaceVariant) },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    )
                }
            )
        )

        ExpressiveList(
            title = stringResource(R.string.about_hardware_section),
            content = listOf(
                {
                    ExpressiveListItem(
                        leadingContent = {
                            Icon(Icons.Filled.Memory, contentDescription = null, tint = cs.primary)
                        },
                        headlineContent = { Text(stringResource(R.string.hardware_dac_chip), color = cs.onSurface) },
                        supportingContent = { Text(stringResource(R.string.about_dac_chip_subtitle), color = cs.onSurfaceVariant) }
                    )
                },
                {
                    ExpressiveListItem(
                        leadingContent = {
                            Icon(Icons.Filled.Usb, contentDescription = null, tint = cs.primary)
                        },
                        headlineContent = { Text(stringResource(R.string.hardware_usb_bridge), color = cs.onSurface) },
                        supportingContent = { Text(stringResource(R.string.about_usb_bridge_subtitle), color = cs.onSurfaceVariant) }
                    )
                }
            )
        )

        Spacer(modifier = Modifier.height(4.dp))
    }
}

private fun readAppVersionName(context: Context): String = runCatching {
    val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    pkgInfo.versionName?.takeIf(String::isNotBlank) ?: "4.1-Expressive"
}.getOrDefault("4.1-Expressive")

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
