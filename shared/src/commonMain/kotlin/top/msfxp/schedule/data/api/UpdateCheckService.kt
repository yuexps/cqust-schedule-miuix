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
    val size: Long = 0L
)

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
    val assets: List<AppAsset> = emptyList()
)

typealias GithubAsset = AppAsset
typealias GithubRelease = AppRelease

// 应用更新检查服务 (优先官网 latest.json，降级 Gitee，再降级 GitHub)
object UpdateCheckService {
    private const val WEBSITE_MANIFEST_URL = "https://cqust.msfxp.top/latest.json"
    private const val GITEE_API_BASE = "https://gitee.com/api/v5/repos"
    private const val GITHUB_API_BASE = "https://api.github.com/repos"
    private const val DEFAULT_OWNER = "yuexps"
    private const val DEFAULT_REPO = "cqust-schedule-miuix"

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

    // 检查是否有新版本 Release (优先官网 latest.json，依次降级 Gitee 与 GitHub)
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
                release.copy(body = stripPackageGuideSection(release.body))
            }
            HttpStatusCode.NotFound -> throw IllegalStateException("HTTP 404 Not Found")
            HttpStatusCode.Forbidden -> throw IllegalStateException("HTTP 403 Forbidden")
            else -> throw IllegalStateException("HTTP ${response.status.value}")
        }
    }

    // 提取更新日志正文：剥离末尾的安装包说明表格与开头的“### 更新日志”标题
    internal fun stripPackageGuideSection(body: String?): String? {
        val raw = body ?: return null
        val markerIndex = raw.indexOf("### 安装包说明")
        val withoutGuide = if (markerIndex >= 0) raw.substring(0, markerIndex) else raw
        val withoutHeader = withoutGuide.trimStart().removePrefix("### 更新日志")
        return withoutHeader.trim()
    }

    // 按优先级解析单个资源的下载地址 (Gitee -> GitHub -> 原生 browser_download_url)
    fun resolveDownloadUrl(asset: AppAsset): String {
        return listOf(asset.giteeDownloadUrl, asset.githubDownloadUrl, asset.browserDownloadUrl)
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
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

    // 版本号比较逻辑
    fun isNewerVersion(remoteTag: String, localVersionName: String): Boolean {
        val remoteNums = extractVersionNumbers(remoteTag)
        val localNums = extractVersionNumbers(localVersionName)
        val maxLen = maxOf(remoteNums.size, localNums.size)

        for (i in 0 until maxLen) {
            val r = remoteNums.getOrElse(i) { 0 }
            val l = localNums.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    // 提取纯数字版本分段
    private fun extractVersionNumbers(raw: String): List<Int> {
        val clean = raw.trim().trimStart('v', 'V').split("-", "_", "+")[0]
        return clean.split(".").mapNotNull { it.trim().toIntOrNull() }
    }

    // 满足冷却时间条件时后台静默检查更新 (默认冷却 24 小时)
    suspend fun silentCheckUpdateIfNeeded(
        settingsRepository: top.msfxp.schedule.data.repository.SettingsRepository,
        localVersionName: String,
        cooldownHours: Long = 24L
    ): AppRelease? {
        val settings = settingsRepository.getAppSettingsOnce()
        val now = currentEpochMillis()
        val lastCheck = settings.lastUpdateCheckTime
        if ((now - lastCheck) < (cooldownHours * 3600L * 1000L)) {
            return null
        }

        settingsRepository.updateLastUpdateCheckTime(now)

        val result = fetchLatestRelease()
        val release = result.getOrNull() ?: return null

        if (isNewerVersion(release.tagName, localVersionName)) {
            val cachedUrl = if (PlatformConfig.capabilities.supportsInAppApkUpdate) {
                resolveApkDownloadUrl(release)
            } else {
                release.htmlUrl
            }
            settingsRepository.saveLatestReleaseInfo(
                tag = release.tagName,
                downloadUrl = cachedUrl,
                body = release.body.orEmpty()
            )
            return release
        } else {
            settingsRepository.clearLatestReleaseInfo()
            return null
        }
    }
}
