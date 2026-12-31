package top.msfxp.schedule.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import top.msfxp.schedule.data.api.AppAsset
import top.msfxp.schedule.data.api.AppRelease
import top.msfxp.schedule.data.api.UpdateCheckService
import top.msfxp.schedule.data.repository.SettingsRepository
import top.msfxp.schedule.platform.PlatformConfig
import top.msfxp.schedule.platform.PlatformExternalActions
import top.msfxp.schedule.platform.PlatformReleaseInstaller
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.about_error_network_failed
import top.msfxp.schedule.shared.resources.about_error_network_timeout
import top.msfxp.schedule.shared.resources.about_error_rate_limited
import top.msfxp.schedule.shared.resources.about_fallback_to_github_toast
import top.msfxp.schedule.util.currentEpochMillis

// 更新状态枚举
enum class UpdateCheckState {
    IDLE,
    CHECKING,
    LATEST,
    HAS_NEW_VERSION,
    FAILED
}

// 关于界面 UI 状态
data class AboutUiState(
    val localVersionName: String = "",
    val checkState: UpdateCheckState = UpdateCheckState.IDLE,
    val latestRelease: AppRelease? = null,
    val showUpdateDialog: Boolean = false,
    val isForceUpdate: Boolean = false,
    val directApkDownloadUrl: String? = null,
    val showTestFeatures: Boolean = false,
    val errorMessageRes: StringResource? = null,
    val errorMessage: String? = null
)

// 关于界面视图模型
class AboutViewModel(
    private val releaseInstaller: PlatformReleaseInstaller,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AboutUiState(
            localVersionName = PlatformConfig.appVersionName
        )
    )
    val uiState: StateFlow<AboutUiState> = _uiState.asStateFlow()

    private val _toastMessageRes = MutableSharedFlow<StringResource>()
    val toastMessageRes: SharedFlow<StringResource> = _toastMessageRes.asSharedFlow()

    init {
        viewModelScope.launch {
            settingsRepository.appSettingsFlow.collect { settings ->
                _uiState.update { it.copy(showTestFeatures = settings.showTestFeatures) }

                // 首次处于 IDLE 时优先从完整 JSON 恢复本地更新缓存
                if (_uiState.value.checkState == UpdateCheckState.IDLE) {
                    val decoded = UpdateCheckService.decodeReleaseCache(settings.latestReleaseJson)
                    val cachedTag = decoded?.tagName?.takeIf { it.isNotBlank() } ?: settings.latestVersionTag
                    val cachedUrl = settings.latestVersionDownloadUrl
                    if (cachedTag.isNotBlank()) {
                        if (UpdateCheckService.isNewerVersion(cachedTag, _uiState.value.localVersionName)) {
                            val cachedRelease = decoded ?: AppRelease(
                                tagName = cachedTag,
                                body = settings.latestVersionBody,
                                htmlUrl = "https://cqust.msfxp.top/#/download?platform=android"
                            )
                            val force = UpdateCheckService.isForceUpdateRequired(
                                cachedRelease,
                                _uiState.value.localVersionName
                            )
                            _uiState.update {
                                it.copy(
                                    checkState = UpdateCheckState.HAS_NEW_VERSION,
                                    latestRelease = cachedRelease,
                                    directApkDownloadUrl = cachedUrl.ifBlank { cachedRelease.htmlUrl },
                                    showUpdateDialog = force,
                                    isForceUpdate = force
                                )
                            }
                        } else {
                            settingsRepository.clearLatestReleaseInfo()
                        }
                    }
                }
            }
        }
    }

    // 切换测试功能开关
    fun updateShowTestFeatures(show: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateShowTestFeatures(show)
        }
    }

    // 实时联网检查最新版本
    fun onCheckUpdateClicked() {
        if (_uiState.value.checkState == UpdateCheckState.CHECKING) return
        checkForUpdates(manual = true)
    }

    // 按官网、Gitee、GitHub 依次检查最新版本
    fun checkForUpdates(manual: Boolean = true) {
        if (_uiState.value.checkState == UpdateCheckState.CHECKING) return

        _uiState.update {
            it.copy(
                checkState = UpdateCheckState.CHECKING,
                errorMessageRes = null,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            val result = UpdateCheckService.fetchLatestRelease(
                onFallbackToGithub = {
                    viewModelScope.launch {
                        _toastMessageRes.emit(Res.string.about_fallback_to_github_toast)
                    }
                }
            )
            result.onSuccess { release ->
                settingsRepository.updateLastUpdateCheckTime(currentEpochMillis())
                if (UpdateCheckService.isNewerVersion(release.tagName, _uiState.value.localVersionName)) {
                    val directUrl = if (PlatformConfig.capabilities.supportsInAppApkUpdate) {
                        UpdateCheckService.resolveApkDownloadUrl(release)
                    } else {
                        release.htmlUrl
                    }

                    val force = UpdateCheckService.isForceUpdateRequired(release, _uiState.value.localVersionName)
                    _uiState.update {
                        it.copy(
                            checkState = UpdateCheckState.HAS_NEW_VERSION,
                            latestRelease = release,
                            directApkDownloadUrl = directUrl,
                            showUpdateDialog = manual || force,
                            isForceUpdate = force,
                            errorMessageRes = null,
                            errorMessage = null
                        )
                    }

                    // 持久化完整版本信息至本地缓存
                    settingsRepository.saveLatestReleaseInfo(
                        tag = release.tagName,
                        downloadUrl = directUrl,
                        body = release.body.orEmpty(),
                        releaseJson = UpdateCheckService.encodeReleaseCache(release)
                    )
                } else {
                    _uiState.update {
                        it.copy(
                            checkState = UpdateCheckState.LATEST,
                            latestRelease = release,
                            showUpdateDialog = false,
                            isForceUpdate = false,
                            errorMessageRes = null,
                            errorMessage = null
                        )
                    }
                    // 已是最新版，清理本地旧版本缓存
                    settingsRepository.clearLatestReleaseInfo()
                }
            }.onFailure { throwable ->
                val errRes = resolveFriendlyErrorMessageRes(throwable)
                _uiState.update {
                    it.copy(
                        checkState = UpdateCheckState.FAILED,
                        showUpdateDialog = false,
                        errorMessageRes = errRes,
                        errorMessage = null
                    )
                }
            }
        }
    }

    // 执行安装包下载操作，防重入交由平台下载状态查询
    fun executeDownload(
        onNotify: (String) -> Unit
    ) {
        val current = _uiState.value
        val release = current.latestRelease ?: return
        if (!current.isForceUpdate) {
            dismissUpdateDialog()
        }
        releaseInstaller.processReleaseDownload(release) { message ->
            if (_uiState.value.isForceUpdate) {
                PlatformExternalActions.showToast(message)
            } else {
                onNotify(message)
            }
        }
    }

    // 解析用户友好的错误文本资源
    private fun resolveFriendlyErrorMessageRes(throwable: Throwable): StringResource {
        val causes = generateSequence(throwable) { it.cause }
        for (cause in causes) {
            val msg = cause.message.orEmpty().lowercase()
            val className = cause::class.simpleName.orEmpty().lowercase()
            if (className.contains("timeout") || msg.contains("timeout") || msg.contains("timed out")) {
                return Res.string.about_error_network_timeout
            }
            if (msg.contains("403") || msg.contains("rate limit")) {
                return Res.string.about_error_rate_limited
            }
            if (className.contains("unknownhost") || className.contains("connectexception") || msg.contains("failed to connect")) {
                return Res.string.about_error_network_failed
            }
        }
        return Res.string.about_error_network_failed
    }

    // 关闭更新弹窗，强更模式下禁止关闭
    fun dismissUpdateDialog() {
        if (_uiState.value.isForceUpdate) return
        _uiState.update { it.copy(showUpdateDialog = false) }
    }
}
