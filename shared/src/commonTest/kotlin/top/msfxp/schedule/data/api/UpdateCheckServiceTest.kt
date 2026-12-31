package top.msfxp.schedule.data.api

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdateCheckServiceTest {

    @Test
    fun isNewerVersion_handlesSemanticAndEdgeCases() {
        assertTrue(UpdateCheckService.isNewerVersion("v1.2.1", "1.2.0"))
        assertTrue(UpdateCheckService.isNewerVersion("1.10.0", "1.2.9"))
        assertTrue(UpdateCheckService.isNewerVersion("v1.2.0.1", "1.2.0"))
        assertFalse(UpdateCheckService.isNewerVersion("v1.2.0", "1.2.0"))
        assertFalse(UpdateCheckService.isNewerVersion("v1.1.9", "1.2.0"))

        assertFalse(UpdateCheckService.isNewerVersion("v1.2.0", ""))
        assertFalse(UpdateCheckService.isNewerVersion("", "1.2.0"))
        assertFalse(UpdateCheckService.isNewerVersion("invalid", "1.2.0"))

        assertTrue(UpdateCheckService.isNewerVersion("v1.2.0", "1.2.0-beta1"))
        assertFalse(UpdateCheckService.isNewerVersion("v1.2.0-rc1", "1.2.0"))
        assertTrue(UpdateCheckService.isNewerVersion("v1.2.0-rc2", "1.2.0-rc1"))
    }

    @Test
    fun resolveDownloadUrls_ordersAndDeduplicates() {
        val asset = AppAsset(
            name = "cqust-schedule-v1.2.0-arm64-v8a.apk",
            giteeDownloadUrl = "https://gitee.example/app.apk",
            githubDownloadUrl = "https://github.example/app.apk",
            browserDownloadUrl = "https://gitee.example/app.apk"
        )
        assertEquals(
            listOf("https://gitee.example/app.apk", "https://github.example/app.apk"),
            UpdateCheckService.resolveDownloadUrls(asset)
        )
        assertEquals("https://gitee.example/app.apk", UpdateCheckService.resolveDownloadUrl(asset))
    }

    @Test
    fun resolveApkAsset_matchesPreferredAbiStrictly() {
        val arm64 = AppAsset(
            name = "cqust-schedule-v1.2.0-arm64-v8a.apk",
            giteeDownloadUrl = "https://gitee.example/arm64.apk"
        )
        val x86 = AppAsset(
            name = "cqust-schedule-v1.2.0-x86_64.apk",
            githubDownloadUrl = "https://github.example/x86.apk"
        )
        val release = AppRelease(tagName = "v1.2.0", assets = listOf(arm64, x86))

        assertEquals(arm64, UpdateCheckService.resolveApkAsset(release, listOf("arm64-v8a")))
        assertEquals(x86, UpdateCheckService.resolveApkAsset(release, listOf("x86_64")))
        assertNull(UpdateCheckService.resolveApkAsset(release, listOf("armeabi-v7a")))
    }

    @Test
    fun releaseCache_roundTripsSha256AndDualUrls() {
        val release = AppRelease(
            tagName = "v1.2.1",
            name = "v1.2.1",
            body = "修复更新逻辑",
            htmlUrl = "https://cqust.msfxp.top/#/download",
            assets = listOf(
                AppAsset(
                    name = "cqust-schedule-v1.2.1-arm64-v8a.apk",
                    size = 4096L,
                    sha256 = "abcdef123456",
                    giteeDownloadUrl = "https://gitee.example/v1.2.1.apk",
                    githubDownloadUrl = "https://github.example/v1.2.1.apk"
                )
            )
        )
        val encoded = UpdateCheckService.encodeReleaseCache(release)
        val decoded = UpdateCheckService.decodeReleaseCache(encoded)
        assertNotNull(decoded)
        assertEquals(release, decoded)
        assertNull(UpdateCheckService.decodeReleaseCache(""))
        assertNull(UpdateCheckService.decodeReleaseCache("{bad-json"))
    }

    @Test
    fun stripPackageGuideSection_removesHeaderAndTable() {
        val raw = """
            ### 更新日志
            - 修复问题

            ### 安装包说明
            | 文件 | 说明 |
        """.trimIndent()
        assertEquals("- 修复问题", UpdateCheckService.stripPackageGuideSection(raw))
    }

    @Test
    fun resolvedSha256_supportsManifestAndGithubDigest() {
        assertEquals("abc123", AppAsset(sha256 = "abc123", digest = "sha256:def456").resolvedSha256)
        assertEquals("def456", AppAsset(digest = "sha256:def456").resolvedSha256)
        assertEquals("DEF789", AppAsset(digest = "SHA256: DEF789 ").resolvedSha256)
        assertEquals("", AppAsset(digest = "md5:123456").resolvedSha256)
    }

    @Test
    fun resolveDownloadUrls_prefersCustomDownloadUrlsArray() {
        val asset = AppAsset(
            name = "cqust-schedule-v1.2.1-arm64-v8a.apk",
            downloadUrls = listOf(
                "https://cdn1.example/app.apk",
                "https://cdn2.example/app.apk",
                "https://cdn1.example/app.apk",
                " "
            ),
            giteeDownloadUrl = "https://gitee.example/app.apk",
            githubDownloadUrl = "https://github.example/app.apk",
            browserDownloadUrl = "https://gitee.example/app.apk"
        )
        assertEquals(
            listOf(
                "https://cdn1.example/app.apk",
                "https://cdn2.example/app.apk",
                "https://gitee.example/app.apk",
                "https://github.example/app.apk"
            ),
            UpdateCheckService.resolveDownloadUrls(asset)
        )
    }

    @Test
    fun isForceUpdateRequired_checksThresholdAndPreventsSelfLock() {
        val release = AppRelease(
            tagName = "v1.3.0",
            minSupportedVersion = "1.2.0",
            forceUpdateReason = "接口已升级"
        )
        assertTrue(UpdateCheckService.isForceUpdateRequired(release, "1.1.9"))
        assertFalse(UpdateCheckService.isForceUpdateRequired(release, "1.2.0"))
        assertFalse(
            UpdateCheckService.isForceUpdateRequired(
                AppRelease(tagName = "v1.3.0", minSupportedVersion = ""),
                "1.1.0"
            )
        )
        assertFalse(
            UpdateCheckService.isForceUpdateRequired(
                AppRelease(tagName = "v1.3.0", minSupportedVersion = "9.9.9"),
                "1.3.0"
            )
        )
    }

    @Test
    fun releaseCache_roundTripsDownloadUrlsAndForceUpdateFields() {
        val release = AppRelease(
            tagName = "v1.3.0",
            minSupportedVersion = "1.2.0",
            forceUpdateReason = "修复数据同步异常",
            assets = listOf(
                AppAsset(
                    name = "cqust-schedule-v1.3.0-arm64-v8a.apk",
                    downloadUrls = listOf("https://cdn.example/v1.3.0.apk")
                )
            )
        )
        val decoded = UpdateCheckService.decodeReleaseCache(UpdateCheckService.encodeReleaseCache(release))
        assertEquals(release, decoded)
    }

    @Test
    fun applyBodyMetadataAndClean_extractsForceCommentsAndStripsFromBody() {
        val raw = """
            <!-- min_supported_version: 1.2.0 -->
            <!-- force_update_reason: 教务接口升级，请更新后继续使用 -->
            ### 更新日志
            - 适配新版接口

            ### 安装包说明
            | 文件 | 说明 |
        """.trimIndent()

        val cleaned = UpdateCheckService.applyBodyMetadataAndClean(
            AppRelease(tagName = "v1.3.0", body = raw)
        )
        assertEquals("1.2.0", cleaned.minSupportedVersion)
        assertEquals("教务接口升级，请更新后继续使用", cleaned.forceUpdateReason)
        assertEquals("- 适配新版接口", cleaned.body)

        val topLevelPriority = UpdateCheckService.applyBodyMetadataAndClean(
            AppRelease(
                tagName = "v1.3.0",
                body = raw,
                minSupportedVersion = "1.2.5",
                forceUpdateReason = "官网配置原因"
            )
        )
        assertEquals("1.2.5", topLevelPriority.minSupportedVersion)
        assertEquals("官网配置原因", topLevelPriority.forceUpdateReason)
        assertEquals("- 适配新版接口", topLevelPriority.body)
    }
}
