package com.rifsxd.ksunext.ui.util

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.rifsxd.ksunext.ksuApp
import com.rifsxd.ksunext.ui.util.module.LatestVersionInfo

/**
 * @author weishu
 * @date 2023/6/22.
 */
@SuppressLint("Range")
fun download(
    context: Context,
    url: String,
    fileName: String,
    description: String,
    onDownloaded: (Uri) -> Unit = {},
    onDownloading: () -> Unit = {}
) {
    val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    val query = DownloadManager.Query()
    query.setFilterByStatus(DownloadManager.STATUS_RUNNING or DownloadManager.STATUS_PAUSED or DownloadManager.STATUS_PENDING)
    downloadManager.query(query).use { cursor ->
        while (cursor.moveToNext()) {
            val uri = cursor.getString(cursor.getColumnIndex(DownloadManager.COLUMN_URI))
            val localUri = cursor.getString(cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI))
            val status = cursor.getInt(cursor.getColumnIndex(DownloadManager.COLUMN_STATUS))
            val columnTitle = cursor.getString(cursor.getColumnIndex(DownloadManager.COLUMN_TITLE))
            if (url == uri || fileName == columnTitle) {
                if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PENDING) {
                    onDownloading()
                    return
                } else if (status == DownloadManager.STATUS_SUCCESSFUL) {
                    onDownloaded(localUri.toUri())
                    return
                }
            }
        }
    }

    val request = DownloadManager.Request(url.toUri())
        .setDestinationInExternalPublicDir(
            Environment.DIRECTORY_DOWNLOADS,
            fileName
        )
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setMimeType("application/zip")
        .setTitle(fileName)
        .setDescription(description)

    downloadManager.enqueue(request)
}

fun checkNewVersion(preferSpoofed: Boolean? = null): LatestVersionInfo {
    val defaultValue = LatestVersionInfo()
    val client = ksuApp.okhttpClient.newBuilder()
        .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    fun parseGithubReleaseJson(body: String): LatestVersionInfo? {
        val json = org.json.JSONObject(body)
        val changelog = json.optString("body")
        val versionTag = json.optString("tag_name", "")
        val assets = json.optJSONArray("assets") ?: return null

        val mainApk = mutableListOf<Triple<String, String, String>>()
        val spoofedApk = mutableListOf<Triple<String, String, String>>()
        val regex = Regex("v(.+?)_(\\d+)(?:-|\\.)")

        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            val name = asset.optString("name")
            if (!name.endsWith(".apk")) continue

            val matchResult = regex.find(name) ?: continue
            val versionName = matchResult.groupValues[1]
            val versionCode = matchResult.groupValues[2]
            val downloadUrl = asset.optString("browser_download_url")
            if (downloadUrl.isBlank()) continue

            val isSpoofed = name.contains("spoofed", ignoreCase = true)
            val apkInfo = Triple(versionName, versionCode, downloadUrl)
            if (isSpoofed) {
                spoofedApk.add(apkInfo)
            } else {
                mainApk.add(apkInfo)
            }
        }

        val selectedApk = when (preferSpoofed) {
            true -> spoofedApk.firstOrNull() ?: mainApk.firstOrNull()
            false -> mainApk.firstOrNull() ?: spoofedApk.firstOrNull()
            null -> mainApk.firstOrNull() ?: spoofedApk.firstOrNull()
        } ?: return null

        val versionCode = selectedApk.second.toIntOrNull() ?: return null
        if (versionCode <= 0) return null
        return LatestVersionInfo(
            versionCode = versionCode,
            downloadUrl = selectedApk.third,
            changelog = changelog,
            versionTag = versionTag
        )
    }

    fun compareSemVer(a: String, b: String): Int {
        val pa = a.removePrefix("v").substringBefore("-").split('.').map { it.toIntOrNull() ?: 0 }
        val pb = b.removePrefix("v").substringBefore("-").split('.').map { it.toIntOrNull() ?: 0 }
        val len = maxOf(pa.size, pb.size)
        for (i in 0 until len) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    val releaseEndpoints = listOf(
        "https://api.github.com/repos/HydraKernelo/HydraSU/releases/latest",
        "https://gh-proxy.com/https://api.github.com/repos/HydraKernelo/HydraSU/releases/latest",
        "https://ghfast.top/https://api.github.com/repos/HydraKernelo/HydraSU/releases/latest",
    )

    for (endpoint in releaseEndpoints) {
        val parsed = runCatching {
            val req = okhttp3.Request.Builder()
                .url(endpoint)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "HydraSU-Manager")
                .build()
            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string() ?: return@use null
                parseGithubReleaseJson(body)
            }
        }.getOrNull()
        if (parsed != null && parsed.versionCode > 0) {
            return parsed
        }
    }

    // China-direct CDN fallback via jsDelivr package metadata + VERSION_CODE
    val jsDelivrInfo = runCatching {
        val metaReq = okhttp3.Request.Builder()
            .url("https://data.jsdelivr.com/v1/packages/gh/HydraKernelo/HydraSU")
            .header("User-Agent", "HydraSU-Manager")
            .build()
        val latestVer = client.newCall(metaReq).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = response.body?.string() ?: return@use null
            val obj = org.json.JSONObject(body)
            val versions = obj.optJSONArray("versions") ?: return@use null
            var best: String? = null
            for (i in 0 until versions.length()) {
                val ver = versions.optJSONObject(i)?.optString("version")?.trim().orEmpty()
                if (ver.isEmpty()) continue
                if (best == null || compareSemVer(ver, best) > 0) {
                    best = ver
                }
            }
            best?.removePrefix("v")
        } ?: return@runCatching null

        val codeReq = okhttp3.Request.Builder()
            .url("https://cdn.jsdelivr.net/gh/HydraKernelo/HydraSU@v$latestVer/VERSION_CODE")
            .header("User-Agent", "HydraSU-Manager")
            .build()
        val versionCode = client.newCall(codeReq).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.string()?.trim()?.toIntOrNull()
        } ?: return@runCatching null

        if (versionCode > 0) {
            LatestVersionInfo(
                versionCode = versionCode,
                downloadUrl = "https://github.com/HydraKernelo/HydraSU/releases/tag/v$latestVer",
                changelog = "检测到新版本 v$latestVer ($versionCode)，点击前往 GitHub Release 下载更新。",
                versionTag = "v$latestVer"
            )
        } else {
            null
        }
    }.getOrNull()

    return jsDelivrInfo ?: defaultValue
}

@Composable
fun DownloadListener(context: Context, onDownloaded: (Uri) -> Unit) {
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            @SuppressLint("Range")
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == DownloadManager.ACTION_DOWNLOAD_COMPLETE) {
                    val id = intent.getLongExtra(
                        DownloadManager.EXTRA_DOWNLOAD_ID, -1
                    )
                    val query = DownloadManager.Query().setFilterById(id)
                    val downloadManager =
                        context?.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                    val cursor = downloadManager.query(query)
                    if (cursor.moveToFirst()) {
                        val status = cursor.getInt(
                            cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        )
                        if (status == DownloadManager.STATUS_SUCCESSFUL) {
                            val uri = cursor.getString(
                                cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
                            )
                            onDownloaded(uri.toUri())
                        }
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose {
            context.unregisterReceiver(receiver)
        }
    }
}
