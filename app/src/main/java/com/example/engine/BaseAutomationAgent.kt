package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.Base64
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.AutomationLog
import com.example.data.LeverageDao
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

interface BaseAutomationAgent {
    suspend fun navigateTo(url: String, waitConditionHtml: String): Boolean
    suspend fun injectCredentials(usernameFieldSelector: String, passwordFieldSelector: String, user: String, pass: String): Boolean
    suspend fun clickElement(cssSelector: String): Boolean
    suspend fun extractDOMText(cssSelector: String): String?
}

class AndroidHeadlessAutomationAgent(
    private val context: Context,
    private val webView: WebView,
    private val dao: LeverageDao,
    private val scope: CoroutineScope,
    private val onLogUpdated: () -> Unit
) : BaseAutomationAgent {

    private val tag = "HeadlessAgent"
    private var isPageLoaded = false

    init {
        // Initialize WebView configuration synchronously on Main Thread
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        
        // Add native communication interface channel
        webView.addJavascriptInterface(object {
            @JavascriptInterface
            fun log(message: String) {
                Log.d(tag, "WebView Logs: $message")
                scope.launch {
                    dao.insertLog(
                        AutomationLog(
                            agentName = "BankScraperAgent",
                            message = message,
                            category = "DOM"
                        )
                    )
                    onLogUpdated()
                }
            }

            @JavascriptInterface
            fun onMutation(elementInfo: String) {
                Log.d(tag, "DOM HTML Mutation Detected: $elementInfo")
                scope.launch {
                    dao.insertLog(
                        AutomationLog(
                            agentName = "BankScraperAgent",
                            message = "DOM changed: $elementInfo",
                            category = "MUTATION"
                        )
                    )
                    onLogUpdated()
                }
            }
        }, "NativeBridge")

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                isPageLoaded = true
                Log.d(tag, "WebView URL loaded successfully: $url")
                
                // Inject MutationObserver and element stream script safely
                val observerScript = """
                    (function() {
                        if (window.MutationObserverHasLoaded) {
                            return;
                        }
                        window.MutationObserverHasLoaded = true;
                        if (window.NativeBridge) {
                            window.NativeBridge.log("Mutation observer injected in local context.");
                        }
                        
                        const targetNode = document.body;
                        const config = { attributes: true, childList: true, subtree: true };

                        const callback = function(mutationsList, observer) {
                            for (const mutation of mutationsList) {
                                if (mutation.type === 'childList') {
                                    const nodeNames = Array.from(mutation.addedNodes)
                                        .filter(n => n.nodeType === 1)
                                        .map(n => n.tagName + (n.id ? '#' + n.id : ''));
                                    if (nodeNames.length > 0 && window.NativeBridge) {
                                        window.NativeBridge.onMutation('Added: ' + nodeNames.join(', '));
                                    }
                                }
                            }
                        };

                        const observer = new MutationObserver(callback);
                        observer.observe(targetNode, config);
                    })();
                """.trimIndent()
                
                webView.evaluateJavascript(observerScript, null)
            }
        }
    }

    override suspend fun navigateTo(url: String, waitConditionHtml: String): Boolean = withContext(Dispatchers.Main) {
        isPageLoaded = false
        dao.insertLog(
            AutomationLog(
                agentName = "BankScraperAgent",
                message = "Navigating to: $url",
                category = "NAV"
            )
        )
        onLogUpdated()

        webView.loadUrl(url)

        // Awaiting page load and waitCondition block with safe 15 seconds timeout
        val startTime = System.currentTimeMillis()
        val timeout = 15000L
        
        while (!isPageLoaded) {
            if (System.currentTimeMillis() - startTime > timeout) {
                handleFailure("Navigation timed out. Web element failed to load within 15 seconds.")
                return@withContext false
            }
            delay(200)
        }

        // Wait specifically for element matching waitConditionHtml to exist in DOM page hierarchy
        while (true) {
            if (System.currentTimeMillis() - startTime > timeout) {
                handleFailure("Wait condition element ($waitConditionHtml) not resolved under timeout.")
                return@withContext false
            }

            val deferred = CompletableFuture<Boolean>()
            webView.evaluateJavascript(
                "document.querySelector('$waitConditionHtml') !== null"
            ) { result ->
                deferred.complete(result == "true")
            }

            if (deferred.await()) {
                break
            }
            delay(300)
        }

        dao.insertLog(
            AutomationLog(
                agentName = "BankScraperAgent",
                message = "Successfully loaded page containing $waitConditionHtml",
                category = "INFO"
            )
        )
        onLogUpdated()
        return@withContext true
    }

    override suspend fun injectCredentials(
        usernameFieldSelector: String,
        passwordFieldSelector: String,
        user: String,
        pass: String
    ): Boolean = withContext(Dispatchers.Main) {
        dao.insertLog(
            AutomationLog(
                agentName = "BankScraperAgent",
                message = "Injecting secret credentials via element node selectors",
                category = "SEC"
            )
        )
        onLogUpdated()

        val escapedUser = user.replace("'", "\\'")
        val escapedPass = pass.replace("'", "\\'")

        val injectScript = """
            (function() {
                const uInput = document.querySelector('$usernameFieldSelector');
                const pInput = document.querySelector('$passwordFieldSelector');
                if (uInput && pInput) {
                    uInput.value = '$escapedUser';
                    pInput.value = '$escapedPass';
                    // Trigger input change events for single-page SPA visual frame framework validation
                    uInput.dispatchEvent(new Event('input', { bubbles: true }));
                    pInput.dispatchEvent(new Event('input', { bubbles: true }));
                    uInput.dispatchEvent(new Event('change', { bubbles: true }));
                    pInput.dispatchEvent(new Event('change', { bubbles: true }));
                    return true;
                }
                return false;
            })()
        """.trimIndent()

        val deferred = CompletableFuture<Boolean>()
        webView.evaluateJavascript(injectScript) { result ->
            deferred.complete(result == "true")
        }

        val success = deferred.await()
        if (success) {
            dao.insertLog(
                AutomationLog(
                    agentName = "BankScraperAgent",
                    message = "Credentials injection completed successfully.",
                    category = "INFO"
                )
            )
        } else {
            handleFailure("Failed to target selection elements: $usernameFieldSelector / $passwordFieldSelector")
        }
        onLogUpdated()
        return@withContext success
    }

    override suspend fun clickElement(cssSelector: String): Boolean = withContext(Dispatchers.Main) {
        dao.insertLog(
            AutomationLog(
                agentName = "BankScraperAgent",
                message = "Initiating click task on: $cssSelector",
                category = "INFO"
            )
        )
        onLogUpdated()

        val clickScript = """
            (function() {
                const element = document.querySelector('$cssSelector');
                if (element) {
                    element.click();
                    return true;
                }
                return false;
            })()
        """.trimIndent()

        val deferred = CompletableFuture<Boolean>()
        webView.evaluateJavascript(clickScript) { result ->
            deferred.complete(result == "true")
        }

        val success = deferred.await()
        if (!success) {
            handleFailure("Could not locate click target element: $cssSelector")
        } else {
            dao.insertLog(
                AutomationLog(
                    agentName = "BankScraperAgent",
                    message = "clickElement('$cssSelector') invoked successfully.",
                    category = "INFO"
                )
            )
        }
        onLogUpdated()
        return@withContext success
    }

    override suspend fun extractDOMText(cssSelector: String): String? = withContext(Dispatchers.Main) {
        val extractScript = """
            (function() {
                const element = document.querySelector('$cssSelector');
                return element ? element.innerText : null;
            })()
        """.trimIndent()

        val deferred = CompletableFuture<String?>()
        webView.evaluateJavascript(extractScript) { result ->
            // evaluateJavascript returns raw clean JSON string
            val cleanResult = if (result == "null" || result == null) {
                null
            } else {
                result.trim('"').replace("\\n", "\n").replace("\\\"", "\"")
            }
            deferred.complete(cleanResult)
        }

        val text = deferred.await()
        if (text != null) {
            dao.insertLog(
                AutomationLog(
                    agentName = "BankScraperAgent",
                    message = "Successfully extracted target payload DOM text",
                    category = "SUCCESS"
                )
            )
        } else {
            handleFailure("Selector text extraction element target invalid: $cssSelector")
        }
        onLogUpdated()
        return@withContext text
    }

    private suspend fun handleFailure(failureMsg: String) {
        val screenshot = captureWebViewScreenshot()
        dao.insertLog(
            AutomationLog(
                agentName = "BankScraperAgent",
                message = "Automation Failure: $failureMsg",
                category = "FAILURE",
                screenshotBase64 = screenshot
            )
        )
        onLogUpdated()
    }

    private fun captureWebViewScreenshot(): String? {
        return try {
            val width = webView.width.takeIf { it > 0 } ?: 1000
            val height = webView.height.takeIf { it > 0 } ?: 1500
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            webView.draw(canvas)
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 80, outputStream)
            val bytes = outputStream.toByteArray()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            null
        }
    }

    // Helper Deferred wrapper for simple Javascript Callback syncs inside suspended tasks
    class CompletableFuture<T> {
        private var isCompleted = false
        private var result: T? = null
        private var continuation: CancellableContinuation<T>? = null

        fun complete(value: T) {
            if (isCompleted) return
            isCompleted = true
            result = value
            continuation?.resume(value)
        }

        suspend fun await(): T = suspendCancellableCoroutine { cont ->
            if (isCompleted) {
                @Suppress("UNCHECKED_CAST")
                cont.resume(result as T)
            } else {
                continuation = cont
            }
        }
    }
}
