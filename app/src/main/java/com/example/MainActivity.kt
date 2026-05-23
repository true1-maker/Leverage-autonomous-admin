package com.example

import android.annotation.SuppressLint
import android.os.Bundle
import android.util.Base64
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AutomationLog
import com.example.data.VaultSecret
import com.example.ui.AutomationViewModel
import com.example.ui.theme.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainContent()
            }
        }
    }
}

enum class ActiveTab {
    AGENTS, VAULT, CONSOLE
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MainContent() {
    val context = LocalContext.current
    val viewModel: AutomationViewModel = viewModel(
        factory = AutomationViewModel.Factory(context.applicationContext as android.app.Application)
    )

    val secrets by viewModel.secrets.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val isExecuting by viewModel.isExecuting.collectAsState()
    val currentStep by viewModel.currentStep.collectAsState()
    val lastResponse by viewModel.lastExtractedMessage.collectAsState()

    var activeTab by remember { mutableStateOf(ActiveTab.AGENTS) }
    var showAddKeyDialog by remember { mutableStateOf(false) }
    var showLivePreview by remember { mutableStateOf(false) }

    // Floating/invisible WebView for programmatic automation execution
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }

    // Screen-level container in Natural Bg
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(NaturalBg),
        bottomBar = {
            // Elegant styled Bottom Navigation matching MD3 bar specs
            NavigationBar(
                containerColor = Color.White,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .border(width = 1.dp, color = BorderGray)
            ) {
                NavigationBarItem(
                    selected = activeTab == ActiveTab.AGENTS,
                    onClick = { activeTab = ActiveTab.AGENTS },
                    icon = { Icon(Icons.Default.PlayArrow, contentDescription = "Agents") },
                    label = { Text("Agents", fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = NaturalOlive,
                        selectedTextColor = NaturalText,
                        indicatorColor = OlivePill,
                        unselectedIconColor = TextSub,
                        unselectedTextColor = TextSub
                    ),
                    modifier = Modifier.testTag("nav_agents_tab")
                )

                NavigationBarItem(
                    selected = activeTab == ActiveTab.VAULT,
                    onClick = { activeTab = ActiveTab.VAULT },
                    icon = { Icon(Icons.Default.Lock, contentDescription = "Vault") },
                    label = { Text("Vault", fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = NaturalOlive,
                        selectedTextColor = NaturalText,
                        indicatorColor = OlivePill,
                        unselectedIconColor = TextSub,
                        unselectedTextColor = TextSub
                    ),
                    modifier = Modifier.testTag("nav_vault_tab")
                )

                NavigationBarItem(
                    selected = activeTab == ActiveTab.CONSOLE,
                    onClick = { activeTab = ActiveTab.CONSOLE },
                    icon = { Icon(Icons.Default.Menu, contentDescription = "Console") },
                    label = { Text("Console", fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = NaturalOlive,
                        selectedTextColor = NaturalText,
                        indicatorColor = OlivePill,
                        unselectedIconColor = TextSub,
                        unselectedTextColor = TextSub
                    ),
                    modifier = Modifier.testTag("nav_console_tab")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(NaturalBg)
                .padding(innerPadding)
        ) {
            // HEADER: Top application design bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(NaturalOlive, shape = CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Leverage Icon",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Leverage",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = NaturalText,
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = "ON-DEVICE AUTONOMOUS ADMIN",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextSub,
                            letterSpacing = 1.sp
                        )
                    }
                }

                // Header Profile or Info Button
                IconButton(
                    onClick = {
                        Toast.makeText(
                            context,
                            "Leverage Client Sandbox Instance Node-01 Active",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .background(BorderGray, shape = CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Profile or sandbox info",
                        tint = TextSub
                    )
                }
            }

            // Zero Trust Environment Status Card (Fixed visual element across screens)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .background(OliveSecondary, shape = RoundedCornerShape(24.dp))
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Shield Guard",
                                tint = NaturalOlive,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Zero Trust Environment",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = NaturalText
                            )
                        }
                        Box(
                            modifier = Modifier
                                .background(NaturalOlive, shape = RoundedCornerShape(100.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "ACTIVE",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    // Progress Loader / Status Gauge
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { if (isExecuting) 0.65f else 1.0f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = NaturalOlive,
                            trackColor = Color.Black.copy(alpha = 0.1f)
                        )
                        Text(
                            text = if (isExecuting) "Executing: $currentStep" else "Runtime Sandbox: Isolated Webview Node-01 Ready",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSub
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Viewport icon",
                        tint = NaturalOlive,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Live Sandbox Viewport",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = NaturalText
                    )
                }

                Switch(
                    checked = showLivePreview,
                    onCheckedChange = { showLivePreview = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = NaturalOlive,
                        uncheckedThumbColor = TextSub,
                        uncheckedTrackColor = BorderGray
                    ),
                    modifier = Modifier.testTag("live_viewport_toggle")
                )
            }

            val webViewHeight = if (showLivePreview) 260.dp else 1.dp
            val webViewAlpha = if (showLivePreview) 1f else 0x00f.toFloat()
            val webViewPadding = if (showLivePreview) 8.dp else 0.dp

            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = webViewPadding)
                    .height(webViewHeight)
                    .alpha(webViewAlpha)
                    .border(width = 1.dp, color = BorderGray, shape = RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewInstance = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // TAB VIEWS
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        fadeIn() togetherWith fadeOut()
                    },
                    label = "TabTransition"
                ) { targetTab ->
                    when (targetTab) {
                        ActiveTab.AGENTS -> AgentsTab(
                            isExecuting = isExecuting,
                            currentStep = currentStep,
                            lastResponse = lastResponse,
                            secretsCount = secrets.size,
                            onRunPipeline = {
                                webViewInstance?.let { view ->
                                    viewModel.runAutomationPipeline(view, context)
                                } ?: Toast.makeText(context, "Sandbox client not found", Toast.LENGTH_SHORT).show()
                            }
                        )
                        ActiveTab.VAULT -> VaultTab(
                            secrets = secrets,
                            onAddSecret = { name, user, pass, key ->
                                viewModel.addSecret(name, user, pass, key)
                            },
                            onDeleteSecret = { viewModel.removeSecret(it) },
                            showAddKeyDialog = showAddKeyDialog,
                            onShowDialogChange = { showAddKeyDialog = it }
                        )
                        ActiveTab.CONSOLE -> ConsoleTab(
                            logs = logs,
                            onClearLogs = { viewModel.clearAllLogs() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AgentsTab(
    isExecuting: Boolean,
    currentStep: String,
    lastResponse: String?,
    secretsCount: Int,
    onRunPipeline: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Active Automation Agents",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = NaturalText,
            modifier = Modifier.padding(start = 2.dp)
        )

        // Agent Card 1: BankScraperAgent
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 1.dp, color = BorderGray, shape = RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(BorderGray, shape = RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Bank Scraper",
                                tint = NaturalOlive
                            )
                        }
                        Column {
                            Text(
                                text = "BankScraperAgent",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = NaturalText
                            )
                            Text(
                                text = if (isExecuting) "Scraping mock_portal.html..." else "Idle. Waiting trigger.",
                                fontSize = 12.sp,
                                color = TextSub
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (isExecuting) "EXECUTING" else "IDLE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isExecuting) NaturalOlive else TextSub
                        )
                        Text(
                            text = if (isExecuting) "Active Steps" else "Standard",
                            fontSize = 10.sp,
                            color = TextSub
                        )
                    }
                }

                if (isExecuting) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BorderGray.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Step Status: $currentStep",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NaturalOlive
                        )
                    }
                }

                if (lastResponse != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(OlivePill, shape = RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Extracted Cancel Output:\n$lastResponse",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NaturalText
                        )
                    }
                }

                Button(
                    onClick = onRunPipeline,
                    enabled = !isExecuting && secretsCount > 0,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NaturalOlive,
                        disabledContainerColor = BorderGray
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("run_pipeline_button")
                ) {
                    Text(
                        text = if (isExecuting) "Executing Local Pipeline..." else "Execute Secure Web Scraper",
                        fontWeight = FontWeight.Bold
                    )
                }

                if (secretsCount == 0) {
                    Text(
                        text = "⚠️ Please add secure credentials in the Vault tab first to run automation.",
                        fontSize = 11.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        // Agent Card 2: UtilityBillAgent
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 1.dp, color = BorderGray, shape = RoundedCornerShape(24.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(BorderGray, shape = RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Utility Bill Agent",
                            tint = TextSub
                        )
                    }
                    Column {
                        Text(
                            text = "UtilityBillAgent",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = NaturalText
                        )
                        Text(
                            text = "Awaiting schedule (2h 14m)",
                            fontSize = 12.sp,
                            color = TextSub
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Menu Icon Options",
                    tint = BorderGray
                )
            }
        }
    }
}

@Composable
fun VaultTab(
    secrets: List<VaultSecret>,
    onAddSecret: (String, String, String, String) -> Unit,
    onDeleteSecret: (VaultSecret) -> Unit,
    showAddKeyDialog: Boolean,
    onShowDialogChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "On-Device Secure Key Vault",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = NaturalText
            )

            Button(
                onClick = { onShowDialogChange(true) },
                colors = ButtonDefaults.buttonColors(containerColor = NaturalOlive),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .testTag("add_key_button")
                    .height(36.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Item",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("New Key", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (secrets.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Empty Lock",
                        tint = BorderGray,
                        modifier = Modifier.size(48.dp)
                    )
                    Text("No secure keys found inside vault.", fontSize = 13.sp, color = TextSub)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("secrets_list"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(secrets) { secret ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(width = 1.dp, color = BorderGray, shape = RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = secret.accountName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NaturalText
                                )
                                Text(
                                    text = "Username: ${secret.username}",
                                    fontSize = 12.sp,
                                    color = TextSub
                                )
                                Text(
                                    text = "Secret Key: ${secret.targetAccountSecretKey}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = NaturalOlive
                                )
                            }

                            IconButton(
                                onClick = { onDeleteSecret(secret) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = Color.Red.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Add Key dialog setup
        if (showAddKeyDialog) {
            var label by remember { mutableStateOf("") }
            var user by remember { mutableStateOf("") }
            var pass by remember { mutableStateOf("") }
            var secretKey by remember { mutableStateOf("") }

            AlertDialog(
                onDismissRequest = { onShowDialogChange(false) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (label.isNotBlank() && user.isNotBlank()) {
                                onAddSecret(label, user, pass, secretKey)
                                onShowDialogChange(false)
                            }
                        }
                    ) {
                        Text("Add Key")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onShowDialogChange(false) }) {
                        Text("Cancel")
                    }
                },
                title = { Text("Add Secure Credentials") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            label = { Text("Identifier Name (e.g. Bank Account)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = user,
                            onValueChange = { user = it },
                            label = { Text("Access Key Username") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = pass,
                            onValueChange = { pass = it },
                            label = { Text("Passcode String") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = secretKey,
                            onValueChange = { secretKey = it },
                            label = { Text("Client Private Endpoint Key") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            )
        }
    }
}

@Composable
fun ConsoleTab(
    logs: List<AutomationLog>,
    onClearLogs: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Live Sandbox Terminal Output",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = NaturalText
            )

            TextButton(
                onClick = onClearLogs,
                colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
            ) {
                Text("Clear History", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        // Output Monospace Terminal styled box matching the design preview HTML precisely
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(TerminalBg, shape = RoundedCornerShape(24.dp))
                .border(width = 1.dp, color = BorderGray, shape = RoundedCornerShape(24.dp))
                .padding(16.dp)
        ) {
            if (logs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No real-time session logs recorded.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = TerminalText.copy(alpha = 0.5f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    reverseLayout = true
                ) {
                    items(logs) { log ->
                        val categoryPrefix = when (log.category) {
                            "NAV" -> "[NAV]"
                            "SEC" -> "[SEC]"
                            "MUTATION" -> "[DOM]"
                            "SUCCESS" -> "[LOG]"
                            "FAILURE" -> "[ERROR]"
                            else -> "[NATIVE]"
                        }

                        val prefixColor = when (log.category) {
                            "NAV", "SEC", "DOM" -> NaturalOlive
                            "SUCCESS" -> Color(0xFFE3E8D3)
                            "FAILURE" -> Color(0xFFFF4D4D)
                            else -> NaturalOlive
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = categoryPrefix,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = prefixColor
                                )
                                Text(
                                    text = log.message,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = TerminalText
                                )
                            }

                            // Capture and show image state screenshot if present from error recovery
                            log.screenshotBase64?.let { base64 ->
                                val bitmap = remember(base64) {
                                    try {
                                        val decoded = Base64.decode(base64, Base64.DEFAULT)
                                        android.graphics.BitmapFactory.decodeByteArray(decoded, 0, decoded.size)
                                    } catch (e: Exception) {
                                        null
                                    }
                                }
                                bitmap?.let {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "[AUTO SCREENSHOT ATTIME DEFAIL STATE]:",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = Color.Yellow
                                    )
                                    androidx.compose.foundation.Image(
                                        painter = BitmapPainter(it.asImageBitmap()),
                                        contentDescription = "Failure State Screenshot",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(180.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(1.dp, Color.Yellow.copy(alpha = 0.5f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
