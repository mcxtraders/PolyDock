package com.mcxtraders.polydock

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.security.SecureRandom
import com.mcxtraders.polydock.bridge.BlenderBridgeClient
import com.mcxtraders.polydock.bridge.McpHttpServer
import com.mcxtraders.polydock.bridge.McpRequestDispatcher
import com.mcxtraders.polydock.assets.AssetImportManager
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RuStudioDiagnostics.recordRecentProcessExits(this)
        RuStudioDiagnostics.record(this, "POLYDOCK_PROCESS", "MainActivity onCreate; process=${android.app.Application.getProcessName()}; pid=${android.os.Process.myPid()}; SDK=${android.os.Build.VERSION.SDK_INT}; device=${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}; ABIs=${android.os.Build.SUPPORTED_ABIS.joinToString()}")
        application.registerActivityLifecycleCallbacks(object : android.app.Application.ActivityLifecycleCallbacks {
            private fun track(activity: Activity, stage: String) {
                if (activity.javaClass.name == "io.github.rippelz.rustudio.RustudioActivity") {
                    RuStudioDiagnostics.record(this@MainActivity, "RUSTUDIO_LIFECYCLE", stage)
                }
            }
            override fun onActivityCreated(activity: Activity, state: Bundle?) = track(activity, "onCreate")
            override fun onActivityStarted(activity: Activity) = track(activity, "onStart")
            override fun onActivityResumed(activity: Activity) = track(activity, "onResume")
            override fun onActivityPaused(activity: Activity) = track(activity, "onPause")
            override fun onActivityStopped(activity: Activity) = track(activity, "onStop")
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = track(activity, "onSaveInstanceState")
            override fun onActivityDestroyed(activity: Activity) = track(activity, "onDestroy")
        })
        setContent { PolyDockTheme { PolyDockHome() } }
    }
}

@Composable
private fun PolyDockTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Color(0xFFB6F36B),
        onPrimary = Color(0xFF17210A),
        secondary = Color(0xFF9AA4B2),
        background = Color(0xFF090B0F),
        surface = Color(0xFF141820),
        surfaceVariant = Color(0xFF202733),
        onSurface = Color(0xFFE8ECF2)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun PolyDockHome() {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val preferences = remember { context.getSharedPreferences("polydock_workspace", 0) }
    var projectUri by remember {
        mutableStateOf(preferences.getString("project_tree_uri", null))
    }
    var assetLabel by remember { mutableStateOf("No asset selected") }
    var assetStatus by remember { mutableStateOf("Choose a project folder before importing an asset.") }
    var lastImportedUri by remember { mutableStateOf<Uri?>(null) }
    var diagnosticsText by remember { mutableStateOf(RuStudioDiagnostics.read(context)) }
    val pairingToken = remember { newBridgeToken() }
    val mcpServer = remember(pairingToken) {
        McpHttpServer(
            dispatcher = McpRequestDispatcher(BlenderBridgeClient(token = pairingToken)),
            bearerToken = pairingToken
        )
    }
    var mcpState by remember { mutableStateOf("Starting…") }
    LaunchedEffect(mcpServer) {
        runCatching { mcpServer.start() }
            .onSuccess { mcpState = "Listening on 127.0.0.1:8766/mcp" }
            .onFailure { mcpState = "Unavailable: ${it.message ?: "startup failed"}" }
    }
    DisposableEffect(mcpServer) {
        onDispose { mcpServer.stop() }
    }
    var bridgeState by remember { mutableStateOf("Not connected") }
    var bridgeDetails by remember { mutableStateOf("Open Blender with the PolyDock Bridge add-on enabled, then test the connection.") }
    var isChecking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            projectUri = uri.toString()
            preferences.edit().putString("project_tree_uri", uri.toString()).apply()
        }
    }

    val assetPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val selectedProject = projectUri
            if (selectedProject == null) {
                assetStatus = "Import blocked: choose a project folder first."
                android.widget.Toast.makeText(context, assetStatus, android.widget.Toast.LENGTH_LONG).show()
            } else {
                assetLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected asset"
                assetStatus = "Staging asset and verifying SHA-256…"
                scope.launch {
                    runCatching { AssetImportManager.importAsset(context, uri, Uri.parse(selectedProject)) }
                        .onSuccess { imported ->
                            lastImportedUri = imported.destinationUri
                            assetLabel = imported.fileName
                            assetStatus = "Verified · " + imported.sizeBytes + " bytes · SHA-256 " + imported.sha256.take(16) + "…"
                            RuStudioDiagnostics.record(context, "ASSET_IMPORT", "Verified " + imported.fileName + "; " + imported.sizeBytes + " bytes; sha256=" + imported.sha256)
                        }
                        .onFailure { failure ->
                            assetStatus = "Import failed: " + (failure.message ?: "integrity check failed")
                            RuStudioDiagnostics.record(context, "ASSET_IMPORT_FAILED", assetStatus)
                        }
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("PolyDock", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("Creative workstation for Android", color = MaterialTheme.colorScheme.secondary)
                }
                Text("0.2 · FOUNDATION", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2420))
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("YOUR CREATIVE PIPELINE", style = MaterialTheme.typography.labelMedium, color = Color(0xFFB6F36B))
                    Text("Model in Blender. Build in PolyStudio.", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        "One workspace for 3D assets, Roblox projects, and AI-assisted development.",
                        color = Color(0xFFC4CEC7),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            SectionHeading("ENGINES")
            EngineCard(
                title = "Blender ARM64",
                subtitle = "3D modeling · materials · rigging · animation",
                status = "Bundled in APK · device QA pending",
                detail = "Blender 5.3 Android ARM64 runtime is packaged inside PolyDock. First launch extracts its private runtime files; landscape mode is used."
            )
            Button(
                onClick = {
                    RuStudioDiagnostics.record(context, "BLENDER_LAUNCH_REQUEST", "Launch Blender button pressed")
                    runCatching {
                        context.startActivity(Intent().setClassName(context, "org.blender.blender.BlenderActivity"))
                        RuStudioDiagnostics.record(context, "BLENDER_LAUNCH_RETURNED", "Blender NativeActivity launch accepted")
                    }.onFailure { failure ->
                        RuStudioDiagnostics.record(context, "BLENDER_LAUNCH_FAILED", failure.javaClass.name + ": " + (failure.message ?: "no message"))
                        android.widget.Toast.makeText(context, "Blender could not start: " + (failure.message ?: "runtime unavailable"), android.widget.Toast.LENGTH_LONG).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Launch Blender") }
            EngineCard(
                title = "PolyStudio",
                subtitle = "Roblox editor · Luau · physics · play testing",
                status = "Packaged · device QA pending",
                detail = "PolyStudio is bundled as a separate native editor Activity. First launch and on-device stability still require device QA."
            )
            Button(
                onClick = {
                    RuStudioDiagnostics.record(context, "LAUNCH_REQUEST", "Launch RuStudio button pressed")
                    runCatching {
                        context.startActivity(
                            Intent().setClassName(
                                context,
                                "io.github.rippelz.rustudio.RustudioActivity"
                            )
                        )
                        RuStudioDiagnostics.record(context, "LAUNCH_RETURNED", "startActivity returned without throwing")
                    }.onFailure {
                        RuStudioDiagnostics.record(context, "LAUNCH_EXCEPTION", "${it.javaClass.name}: ${it.message ?: "no message"}")
                        diagnosticsText = RuStudioDiagnostics.read(context)
                        android.widget.Toast.makeText(
                            context,
                            "RuStudio could not start: ${it.message ?: "runtime unavailable"}",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Launch PolyStudio Editor") }
            EngineCard(
                title = "Claude Code Assistant",
                subtitle = "Read-only code analysis · explanations · patch suggestions",
                status = "Assistant mode",
                detail = "No silent file edits or terminal execution. Service availability and supported integration must be verified."
            )

            SectionHeading("POLYSTUDIO DIAGNOSTICS")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Launch trace", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Saved launch and Activity lifecycle checkpoints. If RuStudio crashes, reopen PolyDock and share the last recorded events.",
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(diagnosticsText, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { diagnosticsText = RuStudioDiagnostics.read(context) }) {
                            Text("Refresh log")
                        }
                        Button(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "PolyDock RuStudio crash diagnostics")
                                putExtra(Intent.EXTRA_TEXT, RuStudioDiagnostics.read(context))
                            }
                            context.startActivity(Intent.createChooser(send, "Share RuStudio diagnostics"))
                        }) { Text("Share log") }
                    }
                }
            }

            SectionHeading("PROJECT WORKSPACE")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Shared project folder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        projectUri?.let { "Folder permission saved" } ?: "Choose a project folder. PolyDock stores the Android document permission.",
                        color = MaterialTheme.colorScheme.secondary
                    )
                    OutlinedButton(onClick = { folderPicker.launch(null) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (projectUri == null) "Choose project folder" else "Change project folder")
                    }
                    Text("Asset handoff", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(assetLabel, color = MaterialTheme.colorScheme.secondary)
                    Text(assetStatus, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(
                        onClick = { assetPicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Select 3D asset to import") }
                    if (lastImportedUri != null) {
                        Button(
                            onClick = {
                                val uri = lastImportedUri
                                if (uri != null) {
                                    val mime = context.contentResolver.getType(uri) ?: "*/*"
                                    val launch = Intent(Intent.ACTION_VIEW).apply {
                                        setClassName(context, "io.github.rippelz.rustudio.RustudioActivity")
                                        setDataAndType(uri, mime)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching {
                                        RuStudioDiagnostics.record(context, "ASSET_OPEN_REQUEST", "Opening verified asset in PolyStudio: $assetLabel; mime=$mime")
                                        context.startActivity(launch)
                                    }.onFailure { failure ->
                                        assetStatus = "Could not open in PolyStudio: " + (failure.message ?: failure.javaClass.simpleName)
                                        RuStudioDiagnostics.record(context, "ASSET_OPEN_FAILED", assetStatus)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Open imported asset in PolyStudio") }
                    }
                    Text(
                        "Assets are staged, size-checked, SHA-256 verified, and copied into the selected project folder without overwriting existing names. Format conversion is not included.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            SectionHeading("MCP SERVER")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Streamable HTTP · local only", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(mcpState, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    Text("POST http://127.0.0.1:8766/mcp", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                    Text("Authorization: Bearer [pairing token]", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                    Text("The endpoint is reachable only from this Android device. GET/SSE and remote network access are not enabled.", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                }
            }

            SectionHeading("BLENDER MCP BRIDGE")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Local scene connection", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text(bridgeState, color = if (bridgeState == "Connected") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelMedium)
                    }
                    Text(bridgeDetails, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = {
                            scope.launch {
                                isChecking = true
                                bridgeState = "Checking…"
                                val result = BlenderBridgeClient(token = pairingToken).inspectScene()
                                result.onSuccess {
                                    bridgeState = "Connected"
                                    bridgeDetails = "Blender scene response received:\n$it"
                                }.onFailure {
                                    bridgeState = "Not connected"
                                    bridgeDetails = it.message ?: "No Blender bridge response."
                                }
                                isChecking = false
                            }
                        },
                        enabled = !isChecking,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (isChecking) "Checking bridge…" else "Test Blender connection") }
                    Text("Pairing token", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        pairingToken,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                            clipboard.setPrimaryClip(ClipData.newPlainText("PolyDock Blender pairing token", pairingToken))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Copy pairing token") }
                    Text(
                        "Paste this token into the PolyDock Bridge add-on preferences in Blender. The token is temporary and changes when PolyDock restarts. Tools are allowlisted; arbitrary Python execution is disabled.",
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            SectionHeading("CURRENT BUILD STATUS")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusLine("Android shell", "Implemented")
                    StatusLine("Workspace folder grant", "Implemented")
                    StatusLine("Blender loopback bridge", "Code added · device test pending")
                    StatusLine("PolyStudio ARM64 runtime", "Bundled by CI · launch QA pending")
                    StatusLine("Blender runtime bundling", "Bundled by CI · device QA pending")
                    StatusLine("Single-APK packaging", "CI verification pending")
                }
            }
            Text(
                "PolyDock is an early engineering build. Engine integrations are not represented as complete until they pass device tests.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 20.dp)
            )
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
}

@Composable
private fun EngineCard(title: String, subtitle: String, status: String, detail: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
            Text(status, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            Text(detail, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
    }
}


private fun newBridgeToken(): String {
    val bytes = ByteArray(32)
    SecureRandom().nextBytes(bytes)
    return bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
