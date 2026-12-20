package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.mtz.MtzXmlHelper
import com.example.domain.model.ConversionOptions
import com.example.domain.model.ConversionResult
import com.example.domain.model.DeviceCompatInfo
import com.example.domain.model.MtzComponentInfo
import com.example.domain.model.MtzComponentType
import com.example.domain.model.MtzInspection
import com.example.domain.model.TargetProfile
import com.example.ui.StudioPhase
import com.example.ui.components.ConversionLogRow
import com.example.ui.components.DeviceStatusStrip
import com.example.ui.components.LocalBitmapImage
import com.example.ui.components.StudioToggleRow
import com.example.ui.components.componentIcon
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MtzTheme
import com.example.ui.util.formatBytes

@Composable
fun StudioScreen(
    phase: StudioPhase,
    options: ConversionOptions,
    deviceInfo: DeviceCompatInfo?,
    onPickMtz: () -> Unit,
    onLoadSample: () -> Unit,
    onUpdateProfile: (TargetProfile) -> Unit,
    onUpdateTitle: (String) -> Unit,
    onUpdateAuthor: (String) -> Unit,
    onUpdateDesigner: (String) -> Unit,
    onUpdateVersion: (String) -> Unit,
    onToggleOption: ((ConversionOptions) -> ConversionOptions) -> Unit,
    onToggleComponent: (MtzComponentType) -> Unit,
    onConvert: () -> Unit,
    onOpenInThemeManager: (String) -> Unit,
    onExportMtz: (String, String) -> Unit,
    onShareMtz: (String, String) -> Unit,
    onInspectXml: (String, String, String?) -> Unit,
    onSelectWallpaper: (String) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedContent(
            targetState = phase,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
            label = "studio_phase"
        ) { current ->
            when (current) {
                StudioPhase.Idle -> IdleStudioContent(
                    deviceInfo = deviceInfo,
                    onPickMtz = onPickMtz,
                    onLoadSample = onLoadSample
                )

                is StudioPhase.Loading -> LoadingStudioContent(message = current.message)

                is StudioPhase.Inspecting -> InspectingStudioContent(
                    inspection = current.inspection,
                    options = options,
                    onPickAnother = onPickMtz,
                    onUpdateProfile = onUpdateProfile,
                    onUpdateTitle = onUpdateTitle,
                    onUpdateAuthor = onUpdateAuthor,
                    onUpdateDesigner = onUpdateDesigner,
                    onUpdateVersion = onUpdateVersion,
                    onToggleOption = onToggleOption,
                    onToggleComponent = onToggleComponent,
                    onInspectXml = onInspectXml,
                    onSelectWallpaper = onSelectWallpaper,
                    onConvert = onConvert
                )

                is StudioPhase.Converting -> ConvertingStudioContent(
                    progress = current.progress,
                    stepMessage = current.stepMessage
                )

                is StudioPhase.Converted -> ConvertedStudioContent(
                    result = current.result,
                    onOpenInThemeManager = onOpenInThemeManager,
                    onExportMtz = onExportMtz,
                    onShareMtz = onShareMtz,
                    onInspectXml = onInspectXml,
                    onSelectWallpaper = onSelectWallpaper,
                    onReset = onReset,
                    onPickAnother = onPickMtz
                )

                is StudioPhase.Error -> ErrorStudioContent(
                    message = current.message,
                    onPickMtz = onPickMtz,
                    onReset = onReset
                )
            }
        }
    }
}

@Composable
private fun IdleStudioContent(
    deviceInfo: DeviceCompatInfo?,
    onPickMtz: () -> Unit,
    onLoadSample: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MtzTheme.extended.border)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_studio_1797807008019),
                        contentDescription = stringResource(R.string.cd_hero_art),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                    )
                    // Strong left-to-right obsidian scrim so typography has crisp readability
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .background(
                                Brush.horizontalGradient(
                                    0f to MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                                    0.58f to MaterialTheme.colorScheme.background.copy(alpha = 0.80f),
                                    1f to MaterialTheme.colorScheme.background.copy(alpha = 0.25f)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.72f to Color.Transparent,
                                    1f to MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.hero_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.hero_title),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.fillMaxWidth(0.84f)
                        )
                        Text(
                            text = stringResource(R.string.hero_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(0.82f)
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onPickMtz,
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(52.dp)
                                    .testTag("pick_mtz_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.action_pick_mtz),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Sample MTZ test button
        item {
            Surface(
                onClick = onLoadSample,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sample_mtz_button"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.action_sample_generate),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Hazır bir eski sürüm MTZ paketi üretip dönüştürücüyü hemen dene",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Device compatibility strip
        item {
            DeviceStatusStrip(deviceInfo = deviceInfo)
        }

        // Pipeline overview cards
        item {
            Text(
                text = "Dönüştürme Modülü Neler Yapar?",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PipelineFeatureCard(
                    step = "01",
                    icon = Icons.Rounded.Code,
                    accent = MaterialTheme.colorScheme.primary,
                    title = "XML ve Sürüm Normalizasyonu",
                    description = "description.xml ile alt modüllerdeki BOM ve kaçış hatalarını temizler; HyperOS 2 / MIUI 14 uyumlu uiVersion ve miuiAdapterVersion alanlarını yazar."
                )
                PipelineFeatureCard(
                    step = "02",
                    icon = Icons.Rounded.Image,
                    accent = MaterialTheme.colorScheme.secondary,
                    title = "Görsel ve Önizleme Optimizasyonu",
                    description = "Yüksek boyutlu duvar kağıtları ve preview görsellerini yerel Tema Yöneticisinin hızlıca tanıyacağı JPEG ve 1080p/2400p sınırlarına ölçekler."
                )
                PipelineFeatureCard(
                    step = "03",
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    accent = MaterialTheme.colorScheme.tertiary,
                    title = "Rootsuz Doğrudan Aktarım",
                    description = "İç içe modül arşivlerini (STORED + CRC32) yeniden paketler, Shizuku veya depolama izni olmadan Tema Yöneticisine gönderir ve duvar kağıdını tek dokunuşla uygular."
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun PipelineFeatureCard(
    step: String,
    icon: ImageVector,
    accent: Color,
    title: String,
    description: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MtzTheme.extended.borderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = step,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LoadingStudioContent(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MtzTheme.extended.border)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 240.dp)
                    .padding(horizontal = 32.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun InspectingStudioContent(
    inspection: MtzInspection,
    options: ConversionOptions,
    onPickAnother: () -> Unit,
    onUpdateProfile: (TargetProfile) -> Unit,
    onUpdateTitle: (String) -> Unit,
    onUpdateAuthor: (String) -> Unit,
    onUpdateDesigner: (String) -> Unit,
    onUpdateVersion: (String) -> Unit,
    onToggleOption: ((ConversionOptions) -> ConversionOptions) -> Unit,
    onToggleComponent: (MtzComponentType) -> Unit,
    onInspectXml: (String, String, String?) -> Unit,
    onSelectWallpaper: (String) -> Unit,
    onConvert: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Archive Header Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MtzTheme.extended.border)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            LocalBitmapImage(
                                path = inspection.previewFiles.firstOrNull()
                                    ?: inspection.wallpaperFiles.firstOrNull(),
                                contentDescription = stringResource(R.string.cd_theme_preview),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = inspection.metadata.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = inspection.sourceFileName,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatMiniPill(text = formatBytes(inspection.sourceSizeBytes))
                                StatMiniPill(text = "${inspection.components.size} modül")
                                StatMiniPill(
                                    text = "ui:${inspection.metadata.uiVersion.ifBlank { "?" }}",
                                    accent = if ((inspection.metadata.uiVersion.toIntOrNull() ?: 0) < 14) {
                                        MtzTheme.extended.warning
                                    } else {
                                        MtzTheme.extended.success
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickAnother,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reselect_mtz_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MtzTheme.extended.border)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_reselect_mtz), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val normalized = MtzXmlHelper.buildNormalizedDescriptionXml(
                                    inspection.metadata,
                                    options
                                )
                                onInspectXml(
                                    "description.xml Karşılaştırma",
                                    normalized,
                                    inspection.metadata.rawXml
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preview_xml_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_inspect_xml),
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Detected issues alert card
        if (inspection.detectedIssues.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MtzTheme.extended.warningContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MtzTheme.extended.warning.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MtzTheme.extended.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${inspection.detectedIssues.size} Uyumluluk Sorunu Tespit Edildi",
                                style = MaterialTheme.typography.titleSmall,
                                color = MtzTheme.extended.warning
                            )
                        }
                        inspection.detectedIssues.take(5).forEach { issue ->
                            Text(
                                text = "• $issue",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Target System Profile Selector
        item {
            SectionCard(title = stringResource(R.string.section_profile)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TargetProfile.entries.forEach { profile ->
                        val selected = options.targetProfile == profile
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateProfile(profile) },
                            label = {
                                Text(
                                    text = profile.label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MtzTheme.extended.borderSubtle,
                                selectedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("profile_chip_${profile.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = options.targetProfile.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        // Editable Metadata Card
        item {
            SectionCard(title = stringResource(R.string.section_metadata)) {
                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MtzTheme.extended.border,
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = options.customTitle,
                    onValueChange = onUpdateTitle,
                    label = { Text(stringResource(R.string.label_theme_title)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_theme_title")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = options.customAuthor,
                        onValueChange = onUpdateAuthor,
                        label = { Text(stringResource(R.string.label_theme_author)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_theme_author")
                    )
                    OutlinedTextField(
                        value = options.customVersion,
                        onValueChange = onUpdateVersion,
                        label = { Text(stringResource(R.string.label_theme_version)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .width(108.dp)
                            .testTag("input_theme_version")
                    )
                }
                OutlinedTextField(
                    value = options.customDesigner,
                    onValueChange = onUpdateDesigner,
                    label = { Text(stringResource(R.string.label_theme_designer)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_theme_designer")
                )
            }
        }

        // Components List
        item {
            Text(
                text = "${stringResource(R.string.section_components)} (${options.selectedComponents.size}/${inspection.components.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp, start = 2.dp)
            )
        }

        items(inspection.components, key = { it.type.name }) { comp ->
            ComponentSelectionCard(
                info = comp,
                checked = comp.type in options.selectedComponents,
                onToggle = { onToggleComponent(comp.type) }
            )
        }

        // Previews & Wallpapers strip (if any extracted)
        if (inspection.wallpaperFiles.isNotEmpty() || inspection.previewFiles.isNotEmpty()) {
            item {
                SectionCard(
                    title = if (inspection.wallpaperFiles.isNotEmpty()) {
                        stringResource(R.string.section_wallpapers)
                    } else {
                        stringResource(R.string.section_previews)
                    }
                ) {
                    val itemsToShow = inspection.wallpaperFiles.ifEmpty { inspection.previewFiles }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsToShow.forEach { path ->
                            Box(
                                modifier = Modifier
                                    .width(108.dp)
                                    .height(172.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectWallpaper(path) }
                            ) {
                                LocalBitmapImage(
                                    path = path,
                                    contentDescription = stringResource(R.string.cd_theme_preview),
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(6.dp),
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.Black.copy(alpha = 0.65f)
                                ) {
                                    Text(
                                        text = "Uygula",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // XML & Visual Fix Toggles
        item {
            SectionCard(title = stringResource(R.string.section_visual_fixes)) {
                StudioToggleRow(
                    title = stringResource(R.string.toggle_rewrite_xml),
                    checked = options.rewriteDescriptionXml,
                    onCheckedChange = { checked -> onToggleOption { it.copy(rewriteDescriptionXml = checked) } },
                    testTag = "toggle_rewrite_xml"
                )
                StudioToggleRow(
                    title = stringResource(R.string.toggle_clean_component_xml),
                    checked = options.cleanComponentXml,
                    onCheckedChange = { checked -> onToggleOption { it.copy(cleanComponentXml = checked) } },
                    testTag = "toggle_clean_component_xml"
                )
                StudioToggleRow(
                    title = stringResource(R.string.toggle_ensure_theme_values),
                    checked = options.ensureThemeValuesXml,
                    onCheckedChange = { checked -> onToggleOption { it.copy(ensureThemeValuesXml = checked) } },
                    testTag = "toggle_ensure_theme_values"
                )
                StudioToggleRow(
                    title = stringResource(R.string.toggle_normalize_previews),
                    checked = options.normalizePreviews,
                    onCheckedChange = { checked -> onToggleOption { it.copy(normalizePreviews = checked) } },
                    testTag = "toggle_normalize_previews"
                )
                StudioToggleRow(
                    title = stringResource(R.string.toggle_normalize_wallpapers),
                    checked = options.normalizeWallpapers,
                    onCheckedChange = { checked -> onToggleOption { it.copy(normalizeWallpapers = checked) } },
                    testTag = "toggle_normalize_wallpapers"
                )
                StudioToggleRow(
                    title = stringResource(R.string.toggle_strip_junk),
                    checked = options.stripJunkEntries,
                    onCheckedChange = { checked -> onToggleOption { it.copy(stripJunkEntries = checked) } },
                    testTag = "toggle_strip_junk"
                )
            }
        }

        // Primary Convert CTA
        item {
            Button(
                onClick = onConvert,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("convert_theme_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoFixHigh,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_convert_theme),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun ComponentSelectionCard(
    info: MtzComponentInfo,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onToggle() },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MtzTheme.extended.borderSubtle
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (info.hasXmlIssue) MtzTheme.extended.warningContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = componentIcon(info.type),
                    contentDescription = null,
                    tint = if (info.hasXmlIssue) MtzTheme.extended.warning
                    else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(info.type.labelRes),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${info.type.archiveKey} • ${formatBytes(info.sizeBytes)}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (info.issueSummary != null) {
                    Text(
                        text = info.issueSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MtzTheme.extended.warning
                    )
                }
            }
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary,
                    uncheckedColor = MtzTheme.extended.border
                ),
                modifier = Modifier.testTag("comp_check_${info.type.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun ConvertingStudioContent(
    progress: Float,
    stepMessage: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MtzTheme.extended.border)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.status_converting),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stepMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ConvertedStudioContent(
    result: ConversionResult,
    onOpenInThemeManager: (String) -> Unit,
    onExportMtz: (String, String) -> Unit,
    onShareMtz: (String, String) -> Unit,
    onInspectXml: (String, String, String?) -> Unit,
    onSelectWallpaper: (String) -> Unit,
    onReset: () -> Unit,
    onPickAnother: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MtzTheme.extended.success.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MtzTheme.extended.successContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MtzTheme.extended.success,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Aktarıma Hazır!",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MtzTheme.extended.success
                            )
                            Text(
                                text = "${result.title} • ${result.profileLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(92.dp)
                                .height(132.dp)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            LocalBitmapImage(
                                path = result.previewFilePath,
                                contentDescription = stringResource(R.string.cd_theme_preview),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricTile(
                                label = "Onarılan Sorun",
                                value = "${result.fixedIssuesCount} düzeltme",
                                accent = MtzTheme.extended.success
                            )
                            MetricTile(
                                label = "Paket Boyutu",
                                value = "${formatBytes(result.originalSizeBytes)} → ${formatBytes(result.outputSizeBytes)}",
                                accent = MaterialTheme.colorScheme.secondary
                            )
                            MetricTile(
                                label = "Çıktı Dosyası",
                                value = result.outputFileName,
                                accent = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Button(
                        onClick = { onOpenInThemeManager(result.outputFilePath) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("open_in_theme_manager_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_open_theme_manager),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExportMtz(result.outputFilePath, result.outputFileName) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_mtz_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MtzTheme.extended.border)
                        ) {
                            Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(stringResource(R.string.action_export_mtz), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onShareMtz(result.outputFilePath, result.title) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_mtz_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MtzTheme.extended.border)
                        ) {
                            Icon(Icons.Rounded.Share, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(stringResource(R.string.action_share_mtz), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onInspectXml("Oluşturulan description.xml", result.generatedXml, null)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("result_xml_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Üretilen description.xml Dosyasını İncele",
                            color = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        if (result.wallpaperFilePaths.isNotEmpty()) {
            item {
                SectionCard(title = stringResource(R.string.section_wallpapers)) {
                    Text(
                        text = "İstersen tema duvar kağıdını doğrudan ana/kilit ekranına uygulayabilirsin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        result.wallpaperFilePaths.forEach { path ->
                            Surface(
                                onClick = { onSelectWallpaper(path) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(176.dp)
                                    .testTag("result_wallpaper_card")
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    LocalBitmapImage(
                                        path = path,
                                        contentDescription = stringResource(R.string.cd_theme_preview),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(8.dp),
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color.Black.copy(alpha = 0.7f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Wallpaper,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Uygula",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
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

        item {
            SectionCard(title = stringResource(R.string.section_log)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    result.logs.forEach { log ->
                        ConversionLogRow(entry = log)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reset_studio_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MtzTheme.extended.border)
                ) {
                    Text("Ana Ekran")
                }
                Button(
                    onClick = onPickAnother,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pick_another_after_convert_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Text(stringResource(R.string.action_reselect_mtz), maxLines = 1)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun ErrorStudioContent(
    message: String,
    onPickMtz: () -> Unit,
    onReset: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Text(
                    text = "İşlem Tamamlanamadı",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReset,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Geri")
                    }
                    Button(
                        onClick = onPickMtz,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Tekrar Seç")
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MtzTheme.extended.borderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

@Composable
private fun StatMiniPill(
    text: String,
    accent: Color? = null
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent?.copy(alpha = 0.14f) ?: MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = accent ?: MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
