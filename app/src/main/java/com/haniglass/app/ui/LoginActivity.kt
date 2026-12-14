package com.haniglass.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.net.http.SslError
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.haniglass.app.HaniGlassApp
import com.haniglass.app.R
import com.haniglass.app.data.HanimeMirrors
import com.haniglass.app.data.SiteSource
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.HaniGlassTheme
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.util.LocaleHelper

/**
 * 多站点独立官方账号登录页（支持 Hanime1 / JavChu / DaraDara 各自独立会话）：
 * - 登录成功后自动同步当前站点独立 Cookie、提示成功并自动返回原页面；
 * - 登录失败、网络/HTTP/SSL 报错或未登录退出时，Toast 明确提示失败与报错原因。
 */
class LoginActivity : ComponentActivity() {

    companion object {
        const val EXTRA_SITE_ID = "extra_site_id"

        @Volatile
        var onLoginSuccess: (() -> Unit)? = null
    }

    private val progressState = mutableIntStateOf(0)
    private var finished = false
    private var lastErrorReason: String? = null
    private lateinit var targetSite: SiteSource

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as HaniGlassApp
        targetSite = intent.getStringExtra(EXTRA_SITE_ID)?.let { SiteSource.fromId(it) }
            ?: app.prefs.activeSite.value
        val baseUrl = app.prefs.getSiteBaseUrl(targetSite)
        val loginUrl = "${baseUrl}login"

        if (!targetSite.supportsLogin) {
            Toast.makeText(
                this,
                getString(R.string.toast_site_no_login, targetSite.displayName),
                Toast.LENGTH_SHORT,
            ).show()
            finish()
            return
        }

        setContent {
            val glassConfig by app.prefs.glassConfig.collectAsState()
            HaniGlassTheme(config = glassConfig) {
                val cs = MaterialTheme.colorScheme
                Box(modifier = Modifier.fillMaxSize()) {
                    MonetGlassCanvas(modifier = Modifier.fillMaxSize())
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(22.dp),
                            backdrop = null,
                            elevated = true,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    LiquidGlassIconButton(
                                        icon = GlassIcons.Back,
                                        contentDescription = stringResource(R.string.action_close),
                                        onClick = {
                                            if (!finished) {
                                                val reason = lastErrorReason ?: getString(R.string.toast_login_canceled)
                                                Toast.makeText(
                                                    this@LoginActivity,
                                                    getString(R.string.toast_login_failed, reason),
                                                    Toast.LENGTH_LONG,
                                                ).show()
                                                onLoginSuccess = null
                                                finished = true
                                                finish()
                                            }
                                        },
                                        backdrop = null,
                                        size = 42.dp,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "${targetSite.displayName} · ${stringResource(R.string.login_title)}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = cs.onSurface,
                                        )
                                        Text(
                                            text = stringResource(R.string.login_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        if (progressState.intValue in 1..99) {
                            LinearProgressIndicator(
                                progress = { progressState.intValue / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp),
                            )
                        }

                        AndroidView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            factory = { createLoginWebView(app, baseUrl, loginUrl) },
                        )
                    }
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createLoginWebView(app: HaniGlassApp, baseUrl: String, loginUrl: String): WebView {
        return WebView(this).apply {
            val webView = this
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                userAgentString = app.network.browserUserAgent
            }
            val cookieManager = CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(webView, true)
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean = false

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame == true) {
                        val desc = error?.description?.toString().orEmpty()
                        val code = error?.errorCode ?: -1
                        lastErrorReason = "Network error ($code): $desc"
                        Toast.makeText(
                            this@LoginActivity,
                            getString(R.string.toast_login_failed, lastErrorReason),
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?,
                ) {
                    if (request?.isForMainFrame == true) {
                        val code = errorResponse?.statusCode ?: 0
                        if (code >= 400 && code != 403 && code != 422 && code != 503) {
                            lastErrorReason = "HTTP $code ${errorResponse?.reasonPhrase.orEmpty()}".trim()
                            Toast.makeText(
                                this@LoginActivity,
                                getString(R.string.toast_login_failed, lastErrorReason),
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
                }

                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?,
                ) {
                    lastErrorReason = "SSL error (${error?.primaryError ?: -1})"
                    Toast.makeText(
                        this@LoginActivity,
                        getString(R.string.toast_login_failed, lastErrorReason),
                        Toast.LENGTH_LONG,
                    ).show()
                    handler?.cancel()
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    val current = url.orEmpty()
                    // 修复 DaraDara 登录/注册页移动端底部黑色页脚遮挡输入框与“创建账户”按钮的布局 Bug
                    if (targetSite == SiteSource.DARADARA && view != null) {
                        view.evaluateJavascript(
                            """
                            (function(){
                              if(document.getElementById('hf-dd-fix')) return;
                              var st = document.createElement('style');
                              st.id = 'hf-dd-fix';
                              st.textContent = 'html,body{height:auto!important;min-height:100%!important;overflow-y:auto!important;} ' +
                                'footer,.footer,.site-footer,[class*="footer"]{position:relative!important;top:auto!important;bottom:auto!important;margin-top:48px!important;z-index:1!important;} ' +
                                'form,.login-form,.register-form,.auth-card,.card,main{position:relative!important;z-index:20!important;margin-bottom:32px!important;} ' +
                                'a[href*="register"],a[href*="login"],button[type="submit"]{position:relative!important;z-index:30!important;pointer-events:auto!important;}';
                              document.head.appendChild(st);
                            })();
                            """.trimIndent(),
                            null,
                        )
                    }
                    val host = targetSite.displayHost
                    val onTargetHost = current.contains(host, ignoreCase = true) || current.startsWith(baseUrl)
                    val leftAuthPage = !current.contains("/login") && !current.contains("/register") && !current.contains("/password")
                    if (!finished && onTargetHost && leftAuthPage) {
                        val cookies = cookieManager.getCookie(current)
                            ?.takeIf { it.isNotBlank() }
                            ?: cookieManager.getCookie(baseUrl).orEmpty()
                        if (cookies.isNotBlank()) {
                            finished = true
                            cookieManager.flush()
                            app.prefs.setSiteLoginCookie(targetSite, cookies)
                            if (cookies.contains("cf_clearance") || cookies.contains("_chg_waf_pow")) {
                                app.prefs.setSiteCfCookie(targetSite, cookies)
                            }
                            app.network.onCookiesUpdated(targetSite)
                            Toast.makeText(
                                this@LoginActivity,
                                getString(R.string.toast_login_success, targetSite.displayName),
                                Toast.LENGTH_SHORT,
                            ).show()
                            val cb = onLoginSuccess
                            onLoginSuccess = null
                            cb?.invoke()
                            finish()
                        }
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progressState.intValue = newProgress
                }
            }
            loadUrl(loginUrl)
        }
    }
}
