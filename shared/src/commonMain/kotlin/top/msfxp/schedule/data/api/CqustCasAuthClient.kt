package top.msfxp.schedule.data.api

import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import top.msfxp.schedule.util.AppLogger
import top.msfxp.schedule.util.currentEpochMillis

// 图形验证码挑战上下文（复用同一 WebVPN 会话）
class CasCaptchaChallenge(
    val session: CqustWebVpnSession,
    val loginUrl: String,
    val authBase: String,
    val salt: String,
    val execution: String,
    val imageBytes: ByteArray
)

// 统一身份认证登录结果
data class CasAuthResult(
    val success: Boolean,
    val errorMessage: String? = null,
    val statusCode: Int? = null,
    val isNetworkError: Boolean = false,
    val isNeedCaptcha: Boolean = false,
    val captchaChallenge: CasCaptchaChallenge? = null,
    val session: CqustWebVpnSession? = null
)

// 统一身份认证客户端
object CqustCasAuthClient {
    private const val GATEWAY = "https://web.cqust.edu.cn"
    private const val JWNEW_HOST = "jwnew.cqust.edu.cn"

    // 建立教务会话（通过统一身份认证与 WebVPN 单点登录）
    suspend fun connect(
        studentId: String,
        passwordRaw: String,
        onProgress: ((String) -> Unit)? = null
    ): Result<CqustWebVpnSession> {
        // 1. 统一身份认证登录
        onProgress?.invoke("正在登录")
        val casResult = login(studentId, passwordRaw)
        if (!casResult.success || casResult.session == null) {
            val errMsg = casResult.errorMessage ?: "登录失败，请检查账号或网络"
            return Result.failure(Exception(errMsg))
        }

        // 2. 接入教务系统
        onProgress?.invoke("正在接入系统")
        return connectEams(casResult.session)
    }

    // 使用已有 WebVPN 会话接入教务系统单点登录
    suspend fun connectEams(session: CqustWebVpnSession): Result<CqustWebVpnSession> {
        val vpnEamsBase = CqustVpnCrypto.buildVpnUrl("http", JWNEW_HOST, "/eams")
        val unifiedLoginUrl = "$vpnEamsBase/unifiedLogin.action"

        return try {
            val (homeUrl, ssoResp) = session.getFollowingRedirects(unifiedLoginUrl)
            val hasEnteredEams = homeUrl.contains("eams") &&
                    ssoResp.status.value in 200..399 &&
                    !homeUrl.contains("/login")
            if (hasEnteredEams) {
                session.eamsBaseUrl = if (homeUrl.contains("/eams")) {
                    homeUrl.substring(0, homeUrl.indexOf("/eams") + 5)
                } else {
                    vpnEamsBase
                }
                AppLogger.i("CasAuth", "EAMS SSO succeeded")
                Result.success(session)
            } else {
                AppLogger.w("CasAuth", "EAMS SSO failed (HTTP ${ssoResp.status.value})")
                Result.failure(Exception("教务系统单点登录失败，请稍后重试"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("CasAuth", "EAMS SSO exception", e)
            Result.failure(Exception("接入教务系统失败，请检查网络", e))
        }
    }

    // 执行统一身份认证登录流程（支持携带图形验证码上下文续登）
    suspend fun login(
        studentId: String,
        passwordRaw: String,
        existingSession: CqustWebVpnSession? = null,
        captchaChallenge: CasCaptchaChallenge? = null,
        captchaInput: String = ""
    ): CasAuthResult {
        val session = captchaChallenge?.session ?: existingSession ?: CqustWebVpnSession()
        return try {
            val actualUrl: String
            val authBase: String
            val salt: String
            val execution: String

            if (captchaChallenge != null) {
                actualUrl = captchaChallenge.loginUrl
                authBase = captchaChallenge.authBase
                salt = captchaChallenge.salt
                execution = captchaChallenge.execution
            } else {
                // 1. 访问网关登录入口，获取网关初始 Cookie 并跟随重定向至 CAS 登录页
                val (resolvedUrl, loginPageResp) = session.getFollowingRedirects("$GATEWAY/login")
                if (loginPageResp.status.value == 403) {
                    AppLogger.w("CasAuth", "CAS login entry blocked (HTTP 403)")
                    return CasAuthResult(
                        success = false,
                        errorMessage = "访问被网关拦截(403)，请切换网络后重试",
                        statusCode = 403,
                        isNetworkError = true
                    )
                }
                if (loginPageResp.status != HttpStatusCode.OK) {
                    AppLogger.w("CasAuth", "CAS login entry unreachable (HTTP ${loginPageResp.status.value})")
                    return CasAuthResult(
                        success = false,
                        errorMessage = "认证服务不可达(HTTP ${loginPageResp.status.value})",
                        statusCode = loginPageResp.status.value,
                        isNetworkError = true
                    )
                }

                val html = loginPageResp.bodyAsText()
                val extractedSalt = Regex("""id=["']pwdEncryptSalt["']\s+value=["']([^"']*)["']""").find(html)?.groupValues?.get(1)
                    ?: extractInputValue(html, "pwdEncryptSalt")

                if (extractedSalt.isNullOrBlank()) {
                    if (session.hasVpnTicket()) {
                        AppLogger.i("CasAuth", "CAS login skipped: existing VPN ticket")
                        return CasAuthResult(success = true, session = session)
                    }
                    AppLogger.w("CasAuth", "CAS login page missing pwdEncryptSalt (htmlLen=${html.length})")
                    return CasAuthResult(
                        success = false,
                        errorMessage = "认证页面解析失败，请稍后重试",
                        isNetworkError = true
                    )
                }

                actualUrl = resolvedUrl
                authBase = resolvedUrl.substringBefore('?').replace(Regex("/login$"), "")
                salt = extractedSalt
                execution = Regex("""id=["']execution["'][^>]*value=["']([^"']*)["']""").find(html)?.groupValues?.get(1)
                    ?: extractInputValue(html, "execution") ?: "e1s1"

                // 2. 预检是否需要验证码
                if (checkNeedCaptcha(session, actualUrl, studentId)) {
                    val imgBytes = fetchCaptchaImage(session, authBase, actualUrl)
                    return CasAuthResult(
                        success = false,
                        errorMessage = if (imgBytes != null) "请输入图形验证码" else "需要图形验证码，请稍后重试",
                        isNeedCaptcha = true,
                        captchaChallenge = imgBytes?.let {
                            CasCaptchaChallenge(session, actualUrl, authBase, salt, execution, it)
                        }
                    )
                }
            }

            // 3. 密码加密与登录表单提交
            val encryptedPassword = CqustVpnCrypto.encryptCasPassword(passwordRaw, salt)
            val postBody = listOf(
                "username" to studentId,
                "password" to encryptedPassword,
                "lt" to "",
                "execution" to execution,
                "_eventId" to "submit",
                "cllt" to "userNameLogin",
                "dllt" to "generalLogin",
                "captcha" to captchaInput.trim(),
                "rememberMe" to "true"
            ).joinToString("&") { (k, v) -> "$k=${v.encodeURLParameter()}" }

            val postResp = session.post(
                url = actualUrl,
                body = postBody,
                referer = actualUrl,
                headers = mapOf("Origin" to GATEWAY)
            )

            val redirectLocation = postResp.headers[HttpHeaders.Location]

            // 4. 判定认证结果：若成功，CAS 一定会下发重定向且带有 ticket=ST-
            if (redirectLocation != null && redirectLocation.contains("ticket=ST-")) {
                val startTarget = session.resolveUrl(actualUrl, redirectLocation)
                promoteSession(session, startTarget)
                AppLogger.i("CasAuth", "CAS login succeeded")
                return CasAuthResult(success = true, session = session)
            }

            // 若未返回 ST 票据，解析错误提示并提取最新表单令牌
            val failHtml = postResp.bodyAsText()
            val errorMsg = extractCasErrorMessage(failHtml)
            val isCaptchaError = errorMsg?.contains("验证码") == true || errorMsg?.contains("动态码") == true
            val stillNeedCaptcha = isCaptchaError || checkNeedCaptcha(session, actualUrl, studentId)
            val nextSalt = Regex("""id=["']pwdEncryptSalt["']\s+value=["']([^"']*)["']""").find(failHtml)?.groupValues?.get(1)
                ?: extractInputValue(failHtml, "pwdEncryptSalt")
                ?: salt
            val nextExecution = Regex("""id=["']execution["'][^>]*value=["']([^"']*)["']""").find(failHtml)?.groupValues?.get(1)
                ?: extractInputValue(failHtml, "execution")
                ?: execution

            val nextChallenge = if (stillNeedCaptcha) {
                fetchCaptchaImage(session, authBase, actualUrl)?.let {
                    CasCaptchaChallenge(session, actualUrl, authBase, nextSalt, nextExecution, it)
                }
            } else {
                null
            }

            val friendlyMsg = when {
                !errorMsg.isNullOrBlank() -> errorMsg
                failHtml.contains("密码错误") || failHtml.contains("账号或密码错误") -> "学号或密码错误"
                stillNeedCaptcha -> "请输入图形验证码"
                else -> "登录失败，请核对学号或密码"
            }

            CasAuthResult(
                success = false,
                errorMessage = friendlyMsg,
                statusCode = postResp.status.value,
                isNetworkError = false,
                isNeedCaptcha = stillNeedCaptcha,
                captchaChallenge = nextChallenge
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("CasAuth", "CAS login network exception", e)
            CasAuthResult(
                success = false,
                errorMessage = "登录网络异常，请检查网络",
                isNetworkError = true
            )
        }
    }

    // 刷新图形验证码图片（沿用当前挑战会话与表单令牌）
    suspend fun refreshCaptcha(challenge: CasCaptchaChallenge): Result<CasCaptchaChallenge> {
        val bytes = fetchCaptchaImage(challenge.session, challenge.authBase, challenge.loginUrl)
            ?: return Result.failure(Exception("验证码图片获取失败，请重试"))
        return Result.success(
            CasCaptchaChallenge(
                session = challenge.session,
                loginUrl = challenge.loginUrl,
                authBase = challenge.authBase,
                salt = challenge.salt,
                execution = challenge.execution,
                imageBytes = bytes
            )
        )
    }

    // 拉取 CAS 图形验证码 JPEG 字节流
    private suspend fun fetchCaptchaImage(
        session: CqustWebVpnSession,
        authBase: String,
        loginUrl: String
    ): ByteArray? {
        return try {
            val url = "$authBase/getCaptcha.htl?${currentEpochMillis()}"
            val resp = session.get(url, referer = loginUrl)
            if (resp.status == HttpStatusCode.OK) {
                val bytes = resp.readRawBytes()
                if (bytes.isNotEmpty()) bytes else null
            } else {
                AppLogger.w("CasAuth", "Fetch captcha image failed (HTTP ${resp.status.value})")
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.w("CasAuth", "Fetch captcha image exception", e)
            null
        }
    }

    // 提取 CAS 登录失败页中的错误提示文本
    private fun extractCasErrorMessage(html: String): String? {
        val showError = Regex("""id=["']showErrorTip["'][^>]*>([\s\S]*?)</span>""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.replace(Regex("<[^>]+>"), "")?.trim()
        if (!showError.isNullOrBlank()) return showError

        val msg = Regex("""id=["']msg["'][^>]*>([\s\S]*?)</span>""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.replace(Regex("<[^>]+>"), "")?.trim()
        if (!msg.isNullOrBlank()) return msg

        return Regex("""class=["'][^"']*auth_error[^"']*["'][^>]*>([\s\S]*?)</""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.replace(Regex("<[^>]+>"), "")?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    // 跟随 CAS 票据至网关会话提升点
    private suspend fun promoteSession(session: CqustWebVpnSession, startUrl: String) {
        var current = startUrl
        for (hop in 0 until 6) {
            val result = session.get(current)
            if (current.contains("/token-login")) return
            val location = result.headers[HttpHeaders.Location] ?: return
            current = session.resolveUrl(current, location)
        }
    }

    // 预检是否需要验证码
    private suspend fun checkNeedCaptcha(session: CqustWebVpnSession, loginUrl: String, studentId: String): Boolean {
        return try {
            val authBase = loginUrl.substringBefore('?').replace(Regex("/login$"), "")
            val checkUrl = "$authBase/checkNeedCaptcha.htl?username=${studentId.encodeURLParameter()}&_=${currentEpochMillis()}"
            val resp = session.get(checkUrl, referer = loginUrl, isAjax = true)
            if (resp.status == HttpStatusCode.OK) {
                val text = resp.bodyAsText()
                Regex(""""isNeed"\s*:\s*true""").containsMatchIn(text)
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.w("CasAuth", "checkNeedCaptcha exception", e)
            false
        }
    }

    // 提取隐藏表单字段
    private fun extractInputValue(html: String, idOrName: String): String? {
        val pattern1 = Regex("""<input[^>]+id=["']$idOrName["'][^>]+value=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
        val m1 = pattern1.find(html)
        if (m1 != null) return m1.groupValues[1]

        val pattern2 = Regex("""<input[^>]+value=["']([^"']*)["'][^>]+id=["']$idOrName["']""", RegexOption.IGNORE_CASE)
        val m2 = pattern2.find(html)
        if (m2 != null) return m2.groupValues[1]

        val pattern3 = Regex("""<input[^>]+name=["']$idOrName["'][^>]+value=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
        return pattern3.find(html)?.groupValues?.get(1)
    }
}
