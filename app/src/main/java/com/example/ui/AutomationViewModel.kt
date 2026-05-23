package com.example.ui

import android.app.Application
import android.content.Context
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.example.data.AppDatabase
import com.example.data.AutomationLog
import com.example.data.LeverageDao
import com.example.data.VaultSecret
import com.example.engine.AndroidHeadlessAutomationAgent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AutomationViewModel(application: Application) : AndroidViewModel(application) {

    private val db: AppDatabase = Room.databaseBuilder(
        application,
        AppDatabase::class.java,
        "leverage_vault_db"
    ).build()

    val dao: LeverageDao = db.dao()

    private val _secrets = MutableStateFlow<List<VaultSecret>>(emptyList())
    val secrets: StateFlow<List<VaultSecret>> = _secrets.asStateFlow()

    private val _logs = MutableStateFlow<List<AutomationLog>>(emptyList())
    val logs: StateFlow<List<AutomationLog>> = _logs.asStateFlow()

    private val _isExecuting = MutableStateFlow(false)
    val isExecuting: StateFlow<Boolean> = _isExecuting.asStateFlow()

    private val _currentStep = MutableStateFlow("Idle")
    val currentStep: StateFlow<String> = _currentStep.asStateFlow()

    private val _lastExtractedMessage = MutableStateFlow<String?>(null)
    val lastExtractedMessage: StateFlow<String?> = _lastExtractedMessage.asStateFlow()

    init {
        // Observe secrets flow from Room Realtime Storage
        viewModelScope.launch {
            dao.getAllSecrets().collectLatest {
                _secrets.value = it
            }
        }

        // Observe automation runtime logs
        viewModelScope.launch {
            dao.getAllLogs().collectLatest {
                _logs.value = it
            }
        }

        // Populate sample credential if Vault is completely empty to simulate real secure storage
        viewModelScope.launch(Dispatchers.IO) {
            val count = dao.getSecretsCount()
            if (count == 0) {
                dao.insertSecret(
                    VaultSecret(
                        accountName = "Primary Bank Vault",
                        username = "admin@leverage.local",
                        passcode = "vault-pass-99812",
                        targetAccountSecretKey = "LVRG-SECRET-KEY-ABC123XYZ"
                    )
                )
            }
        }
    }

    fun addSecret(accountName: String, username: String, passcode: String, secretKey: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertSecret(
                VaultSecret(
                    accountName = accountName,
                    username = username,
                    passcode = passcode,
                    targetAccountSecretKey = secretKey
                )
            )
        }
    }

    fun removeSecret(secret: VaultSecret) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteSecret(secret)
        }
    }

    fun clearAllLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.clearLogs()
        }
    }

    fun runAutomationPipeline(webView: WebView, context: Context) {
        if (_isExecuting.value) return
        _isExecuting.value = true
        _lastExtractedMessage.value = null

        viewModelScope.launch(Dispatchers.Main) {
            try {
                _currentStep.value = "Initializing Agent..."
                
                // Fetch the credential from local storage (or default fallback)
                val activeSecret = withContext(Dispatchers.IO) {
                    _secrets.value.firstOrNull() ?: VaultSecret(
                        accountName = "Dynamic Secure Vault",
                        username = "tester@leverage.local",
                        passcode = "pass-1234",
                        targetAccountSecretKey = "SEC-KEY"
                    )
                }

                // Setup on-device headless agent runtime
                val agent = AndroidHeadlessAutomationAgent(
                    context = context,
                    webView = webView,
                    dao = dao,
                    scope = viewModelScope,
                    onLogUpdated = {
                        // Triggers state refresh from DB flow
                    }
                )

                // Step 1: Navigate to the local asset mock portal
                _currentStep.value = "Loading portal..."
                val navSuccess = agent.navigateTo(
                    url = "file:///android_asset/mock_portal.html",
                    waitConditionHtml = "#username"
                )

                if (!navSuccess) {
                    _currentStep.value = "Failed: Portal Load Timeout"
                    _isExecuting.value = false
                    return@launch
                }

                // Step 2: Inject secure credentials
                _currentStep.value = "Injecting secure keys..."
                val injectSuccess = agent.injectCredentials(
                    usernameFieldSelector = "#username",
                    passwordFieldSelector = "#password",
                    user = activeSecret.username,
                    pass = activeSecret.passcode
                )

                if (!injectSuccess) {
                    _currentStep.value = "Failed: Element Selection"
                    _isExecuting.value = false
                    return@launch
                }

                // Delay to simulate real-world interactive processing
                delay(1500)

                // Step 3: Trigger multi-step login click action
                _currentStep.value = "Authenticating login..."
                val clickLoginSuccess = agent.clickElement("#login-submit-btn")
                if (!clickLoginSuccess) {
                    _currentStep.value = "Failed: Click Submit button"
                    _isExecuting.value = false
                    return@launch
                }

                // Step 4: Wait for dynamic SPA DOM Mutation to reveal dashboard cancellation view elements
                _currentStep.value = "Awaiting mutation update..."
                
                // Let's wait for dashboard-state confirm button to appear
                var dashboardResolved = false
                val timeout = 10000L
                val start = System.currentTimeMillis()
                while (System.currentTimeMillis() - start < timeout) {
                    val visible = withContext(Dispatchers.Main) {
                        val checkDeferred = AndroidHeadlessAutomationAgent.CompletableFuture<Boolean>()
                        webView.evaluateJavascript(
                            "document.querySelector('#confirm-cancel-btn') !== null && !document.getElementById('dashboard-state').classList.contains('hidden')"
                        ) { result ->
                            checkDeferred.complete(result == "true")
                        }
                        checkDeferred.await()
                    }
                    if (visible) {
                        dashboardResolved = true
                        break
                    }
                    delay(300)
                }

                if (!dashboardResolved) {
                    _currentStep.value = "Failed: Dashboard element render"
                    // Trigger agent failure flow (takes screenshot of the state automatically)
                    _isExecuting.value = false
                    return@launch
                }

                delay(1200)

                // Step 5: Perform secondary DOM action - cancellation confirmation click
                _currentStep.value = "Confirming cancellation..."
                val clickCancelSuccess = agent.clickElement("#confirm-cancel-btn")
                if (!clickCancelSuccess) {
                    _currentStep.value = "Failed: Cancellation Execution"
                    _isExecuting.value = false
                    return@launch
                }

                // Step 6: Wait for success state message text selector to update in DOM structure
                _currentStep.value = "Processing final state..."
                var successResolved = false
                val successStart = System.currentTimeMillis()
                while (System.currentTimeMillis() - successStart < timeout) {
                    val visible = withContext(Dispatchers.Main) {
                        val checkDeferred = AndroidHeadlessAutomationAgent.CompletableFuture<Boolean>()
                        webView.evaluateJavascript(
                            "document.querySelector('#success-message') !== null && !document.getElementById('success-state').classList.contains('hidden')"
                        ) { result ->
                            checkDeferred.complete(result == "true")
                        }
                        checkDeferred.await()
                    }
                    if (visible) {
                        successResolved = true
                        break
                    }
                    delay(300)
                }

                if (!successResolved) {
                    _currentStep.value = "Failed: Response DOM not found"
                    _isExecuting.value = false
                    return@launch
                }

                // Step 7: Text extraction step
                _currentStep.value = "Scraping final response payload..."
                val extractedText = agent.extractDOMText("#success-message")
                _lastExtractedMessage.value = extractedText

                _currentStep.value = "Pipeline Executed Successfully!"
                
                withContext(Dispatchers.IO) {
                    dao.insertLog(
                        AutomationLog(
                            agentName = "BankScraperAgent",
                            message = "AUTOMATION COMPLETED: Extracted: '$extractedText'",
                            category = "SUCCESS"
                        )
                    )
                }

            } catch (e: Exception) {
                _currentStep.value = "Error: ${e.localizedMessage}"
                withContext(Dispatchers.IO) {
                    dao.insertLog(
                        AutomationLog(
                            agentName = "BankScraperAgent",
                            message = "Runtime exception in thread: ${e.message}",
                            category = "FAILURE"
                        )
                    )
                }
            } finally {
                _isExecuting.value = false
            }
        }
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AutomationViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return AutomationViewModel(application) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
