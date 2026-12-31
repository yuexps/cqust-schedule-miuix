package top.msfxp.schedule.data.api

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import top.msfxp.schedule.platform.PlatformConfig
import top.msfxp.schedule.platform.createPlatformHttpClient
import top.msfxp.schedule.util.AppLogger
import top.msfxp.schedule.util.currentEpochMillis

// Release 资源文件模型
@Serializable
data class AppAsset(
    @SerialName("name")
    val name: String = "",
    @SerialName("browser_download_url")
    val browserDownloadUrl: String = "",
    @SerialName("github_download_url")
    val githubDownloadUrl: String = "",
    @SerialName("gitee_download_url")
    val giteeDownloadUrl: String = "",
    @SerialName("size")
    val size: Long = 0L,
    @SerialName("sha256")
    val sha256: String = "",
    @SerialName("digest")
    val digest: String = "",
    @SerialName("download_urls")
    val downloadUrls: List<String> = emptyList()
) {
    // 统一提取 sha256 字段或 GitHub digest 字段中的哈希值
    val resolvedSha256: String
        get() {
            val direct = sha256.trim()
            if (direct.isNotEmpty()) return direct
            val rawDigest = digest.trim()
            return if (rawDigest.startsWith("sha256:", ignoreCase = true)) {
                rawDigest.substring(7).trim()
            } else {
                ""
            }
        }
}

// Release 数据模型
@Serializable
data class AppRelease(
    @SerialName("tag_name")
    val tagName: String = "",
    @SerialName("name")
    val name: String? = null,
    @SerialName("body")
    val body: String? = null,
    @SerialName("html_url")
    val htmlUrl: String = "",
    @SerialName("assets")
    val assets: List<AppAsset> = emptyList(),
    @SerialName("min_supported_version")
    val minSupportedVersion: String = "",
    @SerialName("force_update_reason")
    val forceUpdateReason: String = ""
)

typealias GithubAsset = AppAsset
typealias GithubRelease = AppRelease

// 应用更新检查服务：按官网、Gitee、GitHub 依次降级
object UpdateCheckService {
    private const val WEBSITE_MANIFEST_URL = "https://cqust.msfxp.top/latest.json"
    private const val GITEE_API_BASE = "https://gitee.com/api/v5/repos"
    private const val GITHUB_API_BASE = "https://api.github.com/repos"
    private const val DEFAULT_OWNER = "yuexps"
    private const val DEFAULT_REPO = "cqust-schedule-miuix"

    private val HTML_COMMENT_REGEX = Regex("<!--[\\s\\S]*?-->")
    private val MIN_SUPPORTED_COMMENT_REGEX =
        Regex("<!--\\s*min_supported_version\\s*:\\s*([^\\r\\n>]+?)\\s*-->", RegexOption.IGNORE_CASE)
    private val FORCE_REASON_COMMENT_REGEX =
        Regex("<!--\\s*force_update_reason\\s*:\\s*([^\\r\\n>]+?)\\s*-->", RegexOption.IGNORE_CASE)
    private val EXTRA_BLANK_LINES_REGEX = Regex("\\n{3,}")

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client by lazy {
        createPlatformHttpClient(
            followRedirects = true,
            requestTimeoutMs = 6000L,
            connectTimeoutMs = 3000L,
            socketTimeoutMs = 6000L
        )
    }

    // 检查新版本 Release：按官网、Gitee、GitHub 依次降级
    suspend fun fetchLatestRelease(
        owner: String = DEFAULT_OWNER,
        repo: String = DEFAULT_REPO,
        onFallbackToGithub: (() -> Unit)? = null
    ): Result<AppRelease> {
        val manifestUrl = "$WEBSITE_MANIFEST_URL?_=${currentEpochMillis()}"
        val manifestResult = try {
            Result.success(fetchReleaseFromUrl(manifestUrl))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.w("UpdateCheck", "Website manifest check failed, fallback to Gitee", e)
            Result.failure(e)
        }
        if (manifestResult.isSuccess) {
            return manifestResult
        }

        val giteeUrl = "$GITEE_API_BASE/$owner/$repo/releases/latest"
        val giteeResult = try {
            val release = fetchReleaseFromUrl(giteeUrl)
            val resolved = if (release.htmlUrl.isBlank()) {
                release.copy(htmlUrl = "https://gitee.com/$owner/$repo/releases/tag/${release.tagName}")
            } else {
                release
            }
            Result.success(resolved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.w("UpdateCheck", "Gitee release check failed, fallback to GitHub", e)
            Result.failure(e)
        }

        if (giteeResult.isSuccess) {
            return giteeResult
        }

        // 官网与 Gitee 均失败，通知降级回调
        onFallbackToGithub?.invoke()

        // 平滑降级至 GitHub 官方源
        val githubUrl = "$GITHUB_API_BASE/$owner/$repo/releases/latest"
        return try {
            Result.success(fetchReleaseFromUrl(githubUrl))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("UpdateCheck", "GitHub release check failed", e)
            Result.failure(e)
        }
    }

    // 请求指定地址的 Release 信息
    private suspend fun fetchReleaseFromUrl(url: String): AppRelease {
        val response = client.get(url) {
            header("Accept", "application/json")
            header("User-Agent", "cqust-schedule-app")
        }

        return when (response.status) {
            HttpStatusCode.OK -> {
                val bodyText = response.bodyAsText()
                val release = json.decodeFromString<AppRelease>(bodyText)
                if (release.tagName.isBlank()) {
                    throw IllegalStateException("Empty tag_name")
                }
                applyBodyMetadataAndClean(release)
            }
            HttpStatusCode.NotFound -> throw IllegalStateException("HTTP 404 Not Found")
            HttpStatusCode.Forbidden -> throw IllegalStateException("HTTP 403 Forbidden")
            else -> throw IllegalStateException("HTTP ${response.status.value}")
        }
    }

    // 从正文 HTML 注释补全强更元信息，顶层字段非空时优先保留
    internal fun applyBodyMetadataAndClean(release: AppRelease): AppRelease {
        val rawBody = release.body.orEmpty()
        val commentMinVersion = MIN_SUPPORTED_COMMENT_REGEX.find(rawBody)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val commentReason = FORCE_REASON_COMMENT_REGEX.find(rawBody)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        return release.copy(
            body = stripPackageGuideSection(release.body),
            minSupportedVersion = release.minSupportedVersion.ifBlank { commentMinVersion },
            forceUpdateReason = release.forceUpdateReason.ifBlank { commentReason }
        )
    }

    // 提取更新日志正文：剥离安装包说明表格、HTML 注释与开头的“### 更新日志”标题
    internal fun stripPackageGuideSection(body: String?): String? {
        val raw = body ?: return null
        val markerIndex = raw.indexOf("### 安装包说明")
        val withoutGuide = if (markerIndex >= 0) raw.substring(0, markerIndex) else raw
        val withoutComments = withoutGuide.replace(HTML_COMMENT_REGEX, "")
        val withoutHeader = withoutComments.trimStart().removePrefix("### 更新日志")
        return withoutHeader.replace("\r\n", "\n").replace(EXTRA_BLANK_LINES_REGEX, "\n\n").trim()
    }

    // 按 download_urls、Gitee、GitHub、原生链接优先级返回去重后的候选下载地址
    fun resolveDownloadUrls(asset: AppAsset): List<String> {
        return buildList {
            addAll(asset.downloadUrls)
            add(asset.giteeDownloadUrl)
            add(asset.githubDownloadUrl)
            add(asset.browserDownloadUrl)
        }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    // 返回首个可用的资源下载地址
    fun resolveDownloadUrl(asset: AppAsset): String {
        return resolveDownloadUrls(asset).firstOrNull().orEmpty()
    }

    // 严格按设备支持 ABI 匹配对应 APK 资源，未命中返回 null
    fun resolveApkAsset(
        release: AppRelease,
        preferredAbis: List<String> = listOf("arm64-v8a")
    ): AppAsset? {
        val apkAssets = release.assets.filter {
            it.name.endsWith(".apk", ignoreCase = true) && resolveDownloadUrl(it).isNotBlank()
        }
        for (abi in preferredAbis) {
            val matched = apkAssets.firstOrNull { it.name.contains(abi, ignoreCase = true) }
            if (matched != null) return matched
        }
        return null
    }

    // 解析直链 APK 地址，无匹配架构时返回发布页地址
    fun resolveApkDownloadUrl(
        release: AppRelease,
        preferredAbis: List<String> = listOf("arm64-v8a")
    ): String {
        return resolveApkAsset(release, preferredAbis)?.let(::resolveDownloadUrl) ?: release.htmlUrl
    }

    // 判定当前客户端是否必须强制更新，防止误配门槛锁死最新版
    fun isForceUpdateRequired(
        release: AppRelease,
        localVersionName: String
    ): Boolean {
        val minVersion = release.minSupportedVersion.trim()
        if (minVersion.isEmpty()) return false
        return isNewerVersion(release.tagName, localVersionName) &&
            isNewerVersion(minVersion, localVersionName)
    }

    // 序列化完整 Release 信息供本地更新缓存使用
    fun encodeReleaseCache(release: AppRelease): String {
        return runCatching { json.encodeToString(AppRelease.serializer(), release) }.getOrDefault("")
    }

    // 从本地更新缓存反序列化完整 Release 信息
    fun decodeReleaseCache(raw: String): AppRelease? {
        if (raw.isBlank()) return null
        return runCatching { json.decodeFromString(AppRelease.serializer(), raw) }.getOrNull()
    }

    // 版本号比较逻辑，任一侧非法时返回 false
    fun isNewerVersion(remoteTag: String, localVersionName: String): Boolean {
        val remoteNums = extractVersionNumbers(remoteTag)
        val localNums = extractVersionNumbers(localVersionName)
        if (remoteNums.isEmpty() || localNums.isEmpty()) return false
        val maxLen = maxOf(remoteNums.size, localNums.size)

        for (i in 0 until maxLen) {
            val r = remoteNums.getOrElse(i) { 0 }
            val l = localNums.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }

        val remotePre = extractPreReleaseTag(remoteTag)
        val localPre = extractPreReleaseTag(localVersionName)
        if (remotePre.isEmpty() && localPre.isNotEmpty()) return true
        if (remotePre.isNotEmpty() && localPre.isEmpty()) return false
        if (remotePre.isNotEmpty() && localPre.isNotEmpty()) return remotePre > localPre
        return false
    }

    // 提取纯数字版本分段
    private fun extractVersionNumbers(raw: String): List<Int> {
        val clean = raw.trim().trimStart('v', 'V').split("-", "_", "+")[0]
        return clean.split(".").mapNotNull { it.trim().toIntOrNull() }
    }

    // 提取预发布后缀标签
    private fun extractPreReleaseTag(raw: String): String {
        val withoutBuild = raw.trim().trimStart('v', 'V').substringBefore('+')
        val dashIdx = withoutBuild.indexOf('-')
        return if (dashIdx >= 0) withoutBuild.substring(dashIdx + 1).trim().lowercase() else ""
    }

    // 满足冷却条件时后台静默检查更新，cooldownHours <= 0 时跳过冷却；仅成功后刷新时间戳
    suspend fun silentCheckUpdateIfNeeded(
        settingsRepository: top.msfxp.schedule.data.repository.SettingsRepository,
        localVersionName: String,
        cooldownHours: Long = 24L
    ): AppRelease? {
        val settings = settingsRepository.getAppSettingsOnce()
        val now = currentEpochMillis()
        val lastCheck = settings.lastUpdateCheckTime
        if (cooldownHours > 0L && (now - lastCheck) < (cooldownHours * 3600L * 1000L)) {
            return null
        }

        val result = fetchLatestRelease()
        if (result.isFailure) return null
        val release = result.getOrNull() ?: return null

        settingsRepository.updateLastUpdateCheckTime(now)

        if (isNewerVersion(release.tagName, localVersionName)) {
            val cachedUrl = if (PlatformConfig.capabilities.supportsInAppApkUpdate) {
                resolveApkDownloadUrl(release)
            } else {
                release.htmlUrl
            }
            settingsRepository.saveLatestReleaseInfo(
                tag = release.tagName,
                downloadUrl = cachedUrl,
                body = release.body.orEmpty(),
                releaseJson = encodeReleaseCache(release)
            )
            return release
        } else {
            settingsRepository.clearLatestReleaseInfo()
            return null
        }
    }
}
