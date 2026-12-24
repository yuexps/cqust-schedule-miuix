package top.msfxp.schedule.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.msfxp.schedule.data.api.CaptchaRequiredException
import top.msfxp.schedule.data.api.CasCaptchaChallenge
import top.msfxp.schedule.data.api.CqustCasAuthClient
import top.msfxp.schedule.data.api.CqustSyncManager
import top.msfxp.schedule.data.repository.SettingsRepository
import top.msfxp.schedule.platform.PlatformStringProvider

// 登录界面状态
data class LoginUiState(
    val studentId: String = "",
    val passwordRaw: String = "",
    val isLoading: Boolean = false,
    val progressMessage: String = "",
    val errorMessage: String? = null,
    val isLoginSuccess: Boolean = false,
    val captchaChallenge: CasCaptchaChallenge? = null,
    val captchaInput: String = "",
    val captchaError: String? = null,
    val isRefreshingCaptcha: Boolean = false
)

// 统一身份认证与教务课表导入视图模型
class CqustLoginViewModel(
    private val strings: PlatformStringProvider,
    private val cqustSyncManager: CqustSyncManager,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = settingsRepository.getAppSettingsOnce()
            if (settings.studentId.isNotEmpty()) {
                _uiState.update { it.copy(studentId = settings.studentId) }
            }
        }
    }

    // 更新输入的学号
    fun onStudentIdChanged(id: String) {
        _uiState.update { it.copy(studentId = id, errorMessage = null) }
    }

    // 更新输入的密码
    fun onPasswordChanged(pwd: String) {
        _uiState.update { it.copy(passwordRaw = pwd, errorMessage = null) }
    }

    // 更新图形验证码输入
    fun onCaptchaInputChanged(input: String) {
        _uiState.update { it.copy(captchaInput = input, captchaError = null) }
    }

    // 关闭图形验证码弹窗
    fun dismissCaptchaDialog() {
        _uiState.update {
            it.copy(
                captchaChallenge = null,
                captchaInput = "",
                captchaError = null,
                isRefreshingCaptcha = false
            )
        }
    }

    // 刷新图形验证码图片
    fun refreshCaptcha() {
        val challenge = _uiState.value.captchaChallenge ?: return
        if (_uiState.value.isRefreshingCaptcha) return
        _uiState.update { it.copy(isRefreshingCaptcha = true, captchaError = null) }
        viewModelScope.launch {
            try {
                val res = CqustCasAuthClient.refreshCaptcha(challenge)
                if (res.isSuccess) {
                    _uiState.update {
                        it.copy(
                            captchaChallenge = res.getOrThrow(),
                            captchaInput = "",
                            isRefreshingCaptcha = false
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isRefreshingCaptcha = false,
                            captchaError = res.exceptionOrNull()?.message
                        )
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isRefreshingCaptcha = false) }
                throw e
            }
        }
    }

    // 提交图形验证码后立即关闭弹窗，由主按钮承接登录与同步进度
    fun submitCaptcha(onSuccess: () -> Unit) {
        val challenge = _uiState.value.captchaChallenge ?: return
        val input = _uiState.value.captchaInput.trim()
        if (input.isEmpty()) return
        _uiState.update {
            it.copy(
                captchaChallenge = null,
                captchaInput = "",
                captchaError = null
            )
        }
        executeLogin(
            captchaChallenge = challenge,
            captchaInput = input,
            onSuccess = onSuccess
        )
    }

    // 执行登录并同步课表数据
    fun performLogin(onSuccess: () -> Unit) {
        if (_uiState.value.isLoading) return
        val sid = _uiState.value.studentId.trim()
        val pwd = _uiState.value.passwordRaw

        if (sid.isEmpty()) {
            _uiState.update { it.copy(errorMessage = strings.loginEmptyStudentId()) }
            return
        }
        if (pwd.isEmpty()) {
            _uiState.update { it.copy(errorMessage = strings.loginEmptyPassword()) }
            return
        }

        executeLogin(captchaChallenge = null, captchaInput = "", onSuccess = onSuccess)
    }

    // 执行认证同步请求并处理图形验证码挑战
    private fun executeLogin(
        captchaChallenge: CasCaptchaChallenge?,
        captchaInput: String,
        onSuccess: () -> Unit
    ) {
        if (_uiState.value.isLoading) return
        val sid = _uiState.value.studentId.trim()
        val pwd = _uiState.value.passwordRaw

        _uiState.update {
            it.copy(
                isLoading = true,
                progressMessage = strings.loginConnectingHint(),
                errorMessage = null,
                captchaError = null
            )
        }

        viewModelScope.launch {
            try {
                val result = cqustSyncManager.syncCourses(
                    studentId = sid,
                    passwordRaw = pwd,
                    captchaChallenge = captchaChallenge,
                    captchaInput = captchaInput,
                    onProgress = { msg ->
                        _uiState.update { it.copy(progressMessage = msg) }
                    }
                )

                if (result.isSuccess) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isLoginSuccess = true,
                            captchaChallenge = null,
                            captchaInput = "",
                            captchaError = null
                        )
                    }
                    onSuccess()
                } else {
                    val err = result.exceptionOrNull()
                    if (err is CaptchaRequiredException) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                captchaChallenge = err.challenge,
                                captchaInput = "",
                                captchaError = if (captchaChallenge != null) err.message else null
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                captchaChallenge = null,
                                captchaInput = "",
                                captchaError = null,
                                errorMessage = err?.message ?: strings.loginFailedGeneral()
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isLoading = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: strings.loginFailedGeneral()
                    )
                }
            }
        }
    }
}
