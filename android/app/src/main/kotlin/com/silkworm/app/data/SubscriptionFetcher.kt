package com.silkworm.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object SubscriptionFetcher {

    suspend fun fetchRawJson(urlString: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = urlString.trim()
            require(trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
                "订阅地址必须以 https:// 或 http:// 开头"
            }
            val connection = (URL(trimmed).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json, text/plain")
                setRequestProperty("User-Agent", "Silkworm-Android/0.1")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    error("拉取失败，HTTP 状态码：$code")
                }
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }
    }
}
