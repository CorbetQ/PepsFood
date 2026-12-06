package fr.pepsfood.app

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.json.JSONTokener

/** Exécute le même réducteur validé que Fastify. Le rendu reste entièrement Compose. */
internal class LocalDomain(private val context: Context) {
    private val source by lazy {
        context.assets.open("domain.js").bufferedReader().use { it.readText() }
    }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun apply(previous: JSONObject?, action: JSONObject?): JSONObject {
        val expr =
            if (previous == null || action == null) "FoodDomain.empty()"
            else {
                val args =
                    listOf(
                            previous.toString(),
                            action.toString(),
                            Instant.now().toString(),
                            LocalDate.now(ZoneId.of(previous.getString("zone"))).toString(),
                        )
                        .joinToString(",") { JSONObject.quote(it) }
                "FoodDomain.apply(" + args + ")"
            }
        return evaluate(expr)
    }

    suspend fun query(book: JSONObject, request: JSONObject): JSONObject {
        return evaluate(
            "FoodDomain.query(" +
                JSONObject.quote(book.toString()) +
                "," +
                JSONObject.quote(request.toString()) +
                ")"
        )
    }

    private suspend fun evaluate(expr: String): JSONObject {
        val bundle = withContext(Dispatchers.IO) { source }
        return withContext(Dispatchers.Main) {
            val web = WebView(context)
            try {
                web.settings.apply {
                    javaScriptEnabled = true
                    blockNetworkLoads = true
                    allowFileAccess = false
                    allowContentAccess = false
                    domStorageEnabled = false
                }
                withTimeout(60000) {
                    suspendCancellableCoroutine<Unit> { ready ->
                        web.webViewClient =
                            object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    req: WebResourceRequest,
                                ) = true

                                override fun onPageFinished(view: WebView, url: String) {
                                    if (ready.isActive) ready.resume(Unit)
                                }
                            }
                        web.loadDataWithBaseURL(
                            "https://local.invalid/",
                            "<!doctype html><meta http-equiv='Content-Security-Policy' content=\"default-src 'none'\">",
                            "text/html",
                            "UTF-8",
                            null,
                        )
                    }
                    val result =
                        suspendCancellableCoroutine<String> { done ->
                            web.evaluateJavascript(
                                bundle +
                                    "\n;(()=>{try{return JSON.stringify({book:" +
                                    expr +
                                    "})}catch(e){return JSON.stringify({error:e.message})}})()"
                            ) {
                                if (done.isActive) done.resume(it)
                            }
                        }
                    val data = JSONObject(JSONTokener(result).nextValue() as String)
                    check(!data.has("error")) { data.getString("error") }
                    data.getJSONObject("book")
                }
            } finally {
                web.destroy()
            }
        }
    }
}
