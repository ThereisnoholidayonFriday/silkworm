package com.silkworm.app.ui.screens

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.silkworm.app.data.SilkwormSettings
import com.silkworm.app.data.SkipRecord
import com.silkworm.app.ui.PermissionSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    settings: SilkwormSettings,
    permissions: PermissionSnapshot,
    serviceConnected: Boolean,
    logs: List<SkipRecord>,
    onToggleMaster: (Boolean) -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onRequestBatteryWhitelist: () -> Unit,
    onClearLogs: () -> Unit,
    onResetStats: () -> Unit
) {
    val isActive = serviceConnected && settings.masterEnabled
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    var showGrantGuideDialog by remember { mutableStateOf(false) }

    // 首次或未授无障碍时点击大按钮，直接弹出极简一步直达向导
    if (showGrantGuideDialog && !serviceConnected) {
        GrantAccessibilityGuideDialog(
            settingAlreadyChecked = permissions.accessibilitySettingEnabled,
            onGoAccessibility = {
                showGrantGuideDialog = false
                onOpenAccessibility()
            },
            onGoRestrictedUnlock = {
                showGrantGuideDialog = false
                onOpenAppDetails()
            },
            onDismiss = { showGrantGuideDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OneTapPowerHero(
                serviceConnected = serviceConnected,
                isActive = isActive,
                onMainButtonClick = {
                    if (!serviceConnected) {
                        showGrantGuideDialog = true
                    } else {
                        onToggleMaster(!settings.masterEnabled)
                    }
                }
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    modifier = Modifier.weight(1f),
                    title = "累计跳过",
                    value = "${settings.totalSkipCount}",
                    unit = "次",
                    subtitle = "本地实时统计"
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    title = "预计节省",
                    value = formatSavedTime(settings.estimatedSavedSeconds),
                    unit = "",
                    subtitle = "按每次 3.5 秒估算"
                )
            }
        }

        // 仅当未关闭电池优化时显示一行轻量防杀后台提示，保持首页简洁
        if (!permissions.ignoringBatteryOptimization) {
            item {
                CompactKeepAliveTip(onClick = onRequestBatteryWhitelist)
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "最近跳过记录（${logs.size}）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (settings.totalSkipCount > 0) {
                        TextButton(onClick = onResetStats) {
                            Text("重置计数")
                        }
                    }
                    if (logs.isNotEmpty()) {
                        TextButton(onClick = onClearLogs) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("清空")
                        }
                    }
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "暂无跳过记录",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "点击上方大按钮开启广告屏蔽后，打开带开屏广告的应用即可在此查看记录。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(logs.take(20), key = { "${it.timestampMs}-${it.packageName}" }) { record ->
                SkipRecordRow(
                    record = record,
                    formattedTime = timeFormatter.format(Date(record.timestampMs))
                )
            }
        }
    }
}

@Composable
private fun OneTapPowerHero(
    serviceConnected: Boolean,
    isActive: Boolean,
    onMainButtonClick: () -> Unit
) {
    val cardBg by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        label = "hero_card_bg"
    )
    val circleBg by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        label = "power_circle_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.primary
        },
        label = "power_icon_tint"
    )
    val textColor = if (isActive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                onClick = onMainButtonClick,
                shape = CircleShape,
                color = circleBg,
                border = BorderStroke(
                    width = if (isActive) 6.dp else 2.dp,
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    }
                ),
                shadowElevation = if (isActive) 6.dp else 1.dp,
                modifier = Modifier.size(116.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.PowerSettingsNew,
                        contentDescription = if (isActive) "点击暂停广告屏蔽" else "点击开启广告屏蔽",
                        tint = iconTint,
                        modifier = Modifier.size(52.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = when {
                    isActive -> "广告屏蔽已开启"
                    !serviceConnected -> "点击开启广告屏蔽"
                    else -> "广告屏蔽已暂停"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = textColor
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = when {
                    isActive -> "自动跳过开屏广告中 · 再次点击可随时暂停"
                    !serviceConnected -> "首次开启会直达系统无障碍页，点一次「允许」即可永久一键开关"
                    else -> "再次点击上方按钮即可立即恢复屏蔽"
                },
                style = MaterialTheme.typography.bodySmall,
                color = textColor.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )

            if (!serviceConnected) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onMainButtonClick,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "一键去开启",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun GrantAccessibilityGuideDialog(
    settingAlreadyChecked: Boolean,
    onGoAccessibility: () -> Unit,
    onGoRestrictedUnlock: () -> Unit,
    onDismiss: () -> Unit
) {
    val isAndroid13Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val isAndroid15Plus = Build.VERSION.SDK_INT >= 35

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (settingAlreadyChecked) "重新激活自动跳过" else "只需 1 次系统授权",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (settingAlreadyChecked) {
                        "系统刚刚回收了后台服务，请点击下方按钮进入无障碍页，把「Silkworm 自动跳过辅助」关掉再重新打开即可。"
                    } else if (isAndroid15Plus) {
                        "检测到当前为 Android 15+ 系统。点击下方按钮会自动跳到无障碍页并高亮「Silkworm 自动跳过辅助」："
                    } else {
                        "Android 系统规定必须由你手动点一次允许。点击下方按钮会自动跳转并高亮定位到「Silkworm 自动跳过辅助」："
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "1. 找到高亮的「Silkworm 自动跳过辅助」并尝试打开",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        if (isAndroid13Plus) {
                            Text(
                                text = "2. 若提示「受限制的设置」点不动，先点一下它，再回来点下方「解锁受限制设置」-> 右上角 ⋮ -> 允许受限制的设置",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "3. 再次打开开关点「允许」，之后首页即可永久一键开关",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            Text(
                                text = "2. 打开开关并点「允许」，返回首页即永久一键开关",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                if (isAndroid13Plus) {
                    OutlinedButton(
                        onClick = onGoRestrictedUnlock,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "开关是灰色的？点此去应用详情解锁",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onGoAccessibility) {
                Text("立即前往开启")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("稍后再说")
            }
        }
    )
}

@Composable
private fun CompactKeepAliveTip(onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.BatteryChargingFull,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "防锁屏失效：建议关闭本应用的电池优化",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onClick,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("一键设置", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun MetricTile(
    modifier: Modifier,
    title: String,
    value: String,
    unit: String,
    subtitle: String
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (unit.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SkipRecordRow(
    record: SkipRecord,
    formattedTime: String
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.appLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${record.tierLabel} · ${record.executionMethod} · 「${record.matchedLabel}」",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatSavedTime(seconds: Int): String {
    if (seconds < 60) return "${seconds}秒"
    val mins = seconds / 60
    val remSec = seconds % 60
    return if (remSec == 0) "${mins}分钟" else "${mins}分${remSec}秒"
}
