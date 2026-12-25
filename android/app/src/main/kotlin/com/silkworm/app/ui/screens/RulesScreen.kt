package com.silkworm.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.silkworm.app.data.SilkwormSettings
import com.silkworm.rule.RuleSubscription
import kotlin.math.roundToLong

@Composable
fun RulesScreen(
    settings: SilkwormSettings,
    importing: Boolean,
    onToggleHeuristic: (Boolean) -> Unit,
    onToggleShowToast: (Boolean) -> Unit,
    onChangeSplashWindowMs: (Long) -> Unit,
    onImportUrl: (String) -> Unit,
    onImportJson: (String) -> Unit,
    onRemoveSubscription: (String) -> Unit
) {
    var urlInput by remember { mutableStateOf("") }
    var showJsonDialog by remember { mutableStateOf(false) }
    var jsonInput by remember { mutableStateOf("") }

    if (showJsonDialog) {
        AlertDialog(
            onDismissRequest = { showJsonDialog = false },
            title = { Text("粘贴规则订阅 JSON") },
            text = {
                Column {
                    Text(
                        text = "遵循 rules/schema/android-rules.schema.json 规范，客户端不内置商业 App 硬编码规则。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        placeholder = { Text("粘贴完整 JSON 内容...") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportJson(jsonInput)
                        showJsonDialog = false
                        jsonInput = ""
                    },
                    enabled = jsonInput.isNotBlank()
                ) {
                    Text("导入")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = { jsonInput = SAMPLE_SUBSCRIPTION_JSON }
                    ) {
                        Text("填入示例")
                    }
                    TextButton(onClick = { showJsonDialog = false }) {
                        Text("取消")
                    }
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "检测引擎设置",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    SettingToggleRow(
                        title = "通用「跳过」启发式识别（L2）",
                        subtitle = "开屏窗内自动识别“跳过 / Skip / 跳过广告”，附带四重防误触过滤",
                        checked = settings.heuristicEnabled,
                        onCheckedChange = onToggleHeuristic
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    SettingToggleRow(
                        title = "跳过成功时弹出轻提示",
                        subtitle = "调试与验证效果时可开启，日常建议关闭保持无感体验",
                        checked = settings.showSkipToast,
                        onCheckedChange = onToggleShowToast
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    val windowSec = settings.splashWindowMs / 1000f
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "开屏活跃检测时间窗",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${windowSec.toInt()} 秒",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "切换应用后仅在该窗口期内执行高敏扫描，超时自动休眠以省电防误触",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = windowSec,
                        onValueChange = { value ->
                            onChangeSplashWindowMs((value.roundToLong()) * 1000L)
                        },
                        valueRange = 3f..10f,
                        steps = 6
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "导入精准规则订阅（L1 / L3）",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Silkworm 客户端保持工具中立，你可以导入自己编写或社区维护的 JSON 订阅规则。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("远程 JSON 订阅链接") },
                        placeholder = { Text("https://.../rules.json") }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onImportUrl(urlInput)
                                urlInput = ""
                            },
                            enabled = urlInput.isNotBlank() && !importing,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (importing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("拉取 URL")
                        }
                        OutlinedButton(
                            onClick = { showJsonDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("粘贴 JSON")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "已加载订阅（${settings.subscriptions.size}）",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (settings.subscriptions.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "尚未导入自定义规则订阅",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "即使不导入订阅，L2 通用启发式识别也已可覆盖大多数常见“跳过”开屏按钮。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(settings.subscriptions, key = { it.id }) { sub ->
                SubscriptionCard(
                    subscription = sub,
                    onRemove = { onRemoveSubscription(sub.id) }
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SubscriptionCard(
    subscription: RuleSubscription,
    onRemove: () -> Unit
) {
    val totalRuleCount = subscription.apps.sumOf { it.rules.size }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subscription.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "ID: ${subscription.id} · v${subscription.version} · ${subscription.apps.size} 个应用 / $totalRuleCount 条规则",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "删除订阅",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private val SAMPLE_SUBSCRIPTION_JSON = """
{
  "id": "silkworm-demo-sub",
  "name": "Silkworm 示例规则集",
  "version": 1,
  "author": "Silkworm",
  "apps": [
    {
      "packageName": "com.example.demoapp",
      "name": "示例应用",
      "enabled": true,
      "rules": [
        {
          "key": "demo_splash_skip",
          "name": "开屏跳过",
          "activityIds": [".SplashActivity"],
          "matchType": "NODE",
          "viewId": "com.example.demoapp:id/btn_skip",
          "textRegex": "^(\\d+\\s*[s秒]?\\s*)?(跳过|Skip).*$",
          "region": { "minX": 0.5, "maxX": 1.0, "minY": 0.0, "maxY": 0.25 },
          "clickMode": "AUTO_FALLBACK_GESTURE"
        }
      ]
    }
  ]
}
""".trimIndent()
