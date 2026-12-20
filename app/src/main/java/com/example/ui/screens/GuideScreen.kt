package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.DeviceCompatInfo
import com.example.ui.components.DeviceStatusStrip
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MtzTheme

@Composable
fun GuideScreen(
    deviceInfo: DeviceCompatInfo?,
    onOpenNativeManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.guide_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.guide_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                DeviceStatusStrip(deviceInfo = deviceInfo)
            }

            item {
                Button(
                    onClick = onOpenNativeManager,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("guide_open_manager_button"),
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
                        text = stringResource(R.string.action_open_manager_direct),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item {
                Text(
                    text = "Adım Adım Kullanım",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            item {
                GuideStepCard(
                    number = "1",
                    icon = Icons.Rounded.FolderOpen,
                    accent = MaterialTheme.colorScheme.primary,
                    title = "MTZ Dosyasını Güvenle Seç",
                    body = "Sistem dosya seçici (SAF) ile .mtz dosyanı aç. Uygulama hiçbir depolama izni, Shizuku veya root erişimi istemez."
                )
            }
            item {
                GuideStepCard(
                    number = "2",
                    icon = Icons.Rounded.AutoFixHigh,
                    accent = MaterialTheme.colorScheme.secondary,
                    title = "Profilini Seç ve Dönüştür",
                    body = "Cihazına göre HyperOS 2, HyperOS 1 veya MIUI 14 profilini belirle. Dönüştürücü description.xml, BOM hataları, eksik theme_values.xml dosyaları ve büyük önizleme görsellerini otomatik düzeltir."
                )
            }
            item {
                GuideStepCard(
                    number = "3",
                    icon = Icons.Rounded.Palette,
                    accent = MaterialTheme.colorScheme.tertiary,
                    title = "Yerel Tema Yöneticisine Aktar",
                    body = "“Tema Yöneticisinde Aç” butonu ile dönüştürülmüş paketi doğrudan Temalar uygulamasına gönder veya “Cihaza Kaydet” ile Download klasörüne kaydedip Temalar > Profil > Temalar > İçe Aktar yolunu izle."
                )
            }
            item {
                GuideStepCard(
                    number = "4",
                    icon = Icons.Rounded.Wallpaper,
                    accent = MtzTheme.extended.success,
                    title = "Duvar Kağıdını Doğrudan Uygula",
                    body = "Global ROM kısıtlaması olsa bile paketin içinden çıkarılan yüksek çözünürlüklü duvar kağıtlarını tek dokunuşla ana veya kilit ekranına atayabilirsin."
                )
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MtzTheme.extended.border)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Şeffaf Teknik Not (Global ROM)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Xiaomi'nin Global HyperOS/MIUI sürümlerinde yerel Tema Yöneticisi, mağaza dışından gelen üçüncü taraf paketlerde sunucu taraflı imza kontrolü yapabilir. MTZ Studio, Shizuku veya root gerektirmeden arşiv/XML/görsel uyumsuzluklarını tamamen giderir ve paketi yerel yöneticinin doğrudan tanıyabileceği temiz formata getirir; ancak sistem imza kilidi yalnızca cihazın kendi Tema Yöneticisi kuralları (ör. İçe Aktar desteği veya geliştirici/bölge ayarları) çerçevesinde çalışır.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MtzTheme.extended.successContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MtzTheme.extended.success.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MtzTheme.extended.success,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Tüm işlemler %100 cihaz üzerinde çevrimdışı yapılır. Dosyaların hiçbir sunucuya gönderilmez.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun GuideStepCard(
    number: String,
    icon: ImageVector,
    accent: Color,
    title: String,
    body: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MtzTheme.extended.borderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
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
                        text = "ADIM $number",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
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
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
