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
 * 统一 Cloudflare / WAF 安全验证页：
 * - 校验通过后自动同步 Cookie 至对应站点、弹出成功提示并自动返回软件原页面；
 * - 验证失败或网络/HTTP/SSL 报错时弹出 Toast 明确告知失败原因与错误详情。
 */
class CloudflareActivity : ComponentActivity() {

    companion object {
        const val EXTRA_URL = "extra_url"
        const val EXTRA_SITE_ID = "extra_site_id"

        @Volatile
        var onVerificationDone: ((cookie: String?, errorReason: String?) -> Unit)? = null
    }

    private val progressState = mutableIntStateOf(0)
    private var completed = false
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
        val targetUrl = intent.getStringExtra(EXTRA_URL) ?: app.prefs.getSiteBaseUrl(targetSite)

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
                                            finishWithResult(
                                                cookie = null,
                                                errorReason = lastErrorReason ?: getString(R.string.toast_cf_canceled),
                                            )
                                        },
                                        backdrop = null,
                                        size = 42.dp,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "${targetSite.displayName} · ${stringResource(R.string.cf_title)}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = cs.onSurface,
                                        )
                                        Text(
                                            text = stringResource(R.string.cf_subtitle),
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
                            factory = { createVerificationWebView(app, targetUrl) },
                        )
                    }
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createVerificationWebView(app: HaniGlassApp, url: String): WebView {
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
                            this@CloudflareActivity,
                            getString(R.string.toast_cf_failed, lastErrorReason),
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
                        if (code >= 400 && code != 403 && code != 492 && code != 503) {
                            lastErrorReason = "HTTP $code ${errorResponse?.reasonPhrase.orEmpty()}".trim()
                            Toast.makeText(
                                this@CloudflareActivity,
                                getString(R.string.toast_cf_failed, lastErrorReason),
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
                        this@CloudflareActivity,
                        getString(R.string.toast_cf_failed, lastErrorReason),
                        Toast.LENGTH_LONG,
                    ).show()
                    handler?.cancel()
                }

                override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                    super.onPageFinished(view, loadedUrl)
                    checkVerificationPassed(app, view, cookieManager, loadedUrl ?: url)
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progressState.intValue = newProgress
                    if (newProgress >= 90 && !completed) {
                        view?.postDelayed({
                            checkVerificationPassed(app, view, cookieManager, view.url ?: url)
                        }, 700)
                    }
                }
            }
            loadUrl(url)
        }
    }

    private fun checkVerificationPassed(
        app: HaniGlassApp,
        view: WebView?,
        cookieManager: CookieManager,
        currentUrl: String,
    ) {
        if (completed) return
        val baseUrl = app.prefs.getSiteBaseUrl(targetSite)
        val cookies = cookieManager.getCookie(currentUrl)
            ?.takeIf { it.isNotBlank() }
            ?: cookieManager.getCookie(baseUrl).orEmpty()
        val pageTitle = view?.title.orEmpty()
        val isChallengeTitle = pageTitle.contains("Just a moment", ignoreCase = true) ||
            pageTitle.contains("安全防御", ignoreCase = true) ||
            pageTitle.contains("验证", ignoreCase = true) ||
            pageTitle.contains("Cloudflare", ignoreCase = true)

        val passed = cookies.contains("cf_clearance") ||
            cookies.contains("_chg_waf_pow") ||
            (cookies.isNotBlank() && !isChallengeTitle && pageTitle.isNotBlank())

        if (passed) {
            cookieManager.flush()
            app.prefs.setSiteCfCookie(targetSite, cookies)
            finishWithResult(cookie = cookies, errorReason = null)
        }
    }

    private fun finishWithResult(cookie: String?, errorReason: String?) {
        if (completed) return
        completed = true
        if (!cookie.isNullOrBlank()) {
            Toast.makeText(this, getString(R.string.toast_cf_success), Toast.LENGTH_SHORT).show()
        } else if (!errorReason.isNullOrBlank()) {
            Toast.makeText(this, getString(R.string.toast_cf_failed, errorReason), Toast.LENGTH_LONG).show()
        }
        val callback = onVerificationDone
        onVerificationDone = null
        callback?.invoke(cookie, errorReason)
        finish()
    }

    override fun onDestroy() {
        if (!completed) {
            val callback = onVerificationDone
            onVerificationDone = null
            callback?.invoke(null, lastErrorReason ?: getString(R.string.toast_cf_canceled))
        }
        super.onDestroy()
    }
}
