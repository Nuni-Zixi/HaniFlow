package com.haniglass.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.HaniGlassTheme
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.util.LocaleHelper

/**
 * 官方 hanime1.me 账号登录页：
 * 直接加载官方 /login 页面（完整支持 CSRF 与 Cloudflare），登录跳转离开 /login 后自动同步会话 Cookie。
 */
class LoginActivity : ComponentActivity() {

    companion object {
        @Volatile
        var onLoginSuccess: (() -> Unit)? = null
    }

    private val progressState = mutableIntStateOf(0)
    private var finished = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as HaniGlassApp
        val baseUrl = app.network.currentBaseUrl()
        val loginUrl = "${baseUrl}login"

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
                                        onClick = { finish() },
                                        backdrop = null,
                                        size = 36.dp,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.login_title),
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
                userAgentString = HanimeMirrors.USER_AGENT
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

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    val current = url.orEmpty()
                    if (!finished && current.startsWith(baseUrl) && !current.contains("/login") && !current.contains("/register")) {
                        val cookies = cookieManager.getCookie(baseUrl).orEmpty()
                        if (cookies.isNotBlank()) {
                            finished = true
                            cookieManager.flush()
                            app.prefs.updateNetworkSettings {
                                it.copy(
                                    loginCookie = cookies,
                                    cloudflareCookie = if (cookies.contains("cf_clearance")) cookies else it.cloudflareCookie,
                                )
                            }
                            onLoginSuccess?.invoke()
                            onLoginSuccess = null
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
