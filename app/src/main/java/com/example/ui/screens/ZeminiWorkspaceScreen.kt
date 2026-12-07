package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.firebase.signOut
import com.example.model.DraftType
import com.example.model.LegalCase
import com.example.model.UiState
import com.example.ui.ZeminiViewModel
import com.example.ui.components.ZeminiTopBar
import com.example.ui.theme.BgDeep
import com.example.ui.theme.BgHeader
import com.example.ui.theme.BgSurface
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.TextMuted
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ZeminiTab(val title: String) {
    CHAT("የሕግ ምክክር እና ውይይት"),
    SUMMARY("ክስና መልስ ማጠቃለያ"),
    DRAFT("የውሳኔ / ብይን ረቂቅ"),
    STYLE("የአጻጻፍ መመሪያ (Style Docs)")
}

@Composable
fun ZeminiWorkspaceScreen(
    viewModel: ZeminiViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val workspaceState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val casesState by viewModel.casesState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val styleDocsState by viewModel.styleDocsState.collectAsStateWithLifecycle()
    val selectedCaseId by viewModel.selectedCaseId.collectAsStateWithLifecycle()

    val chatAiState by viewModel.chatAiState.collectAsStateWithLifecycle()
    val summaryAiState by viewModel.summaryAiState.collectAsStateWithLifecycle()
    val draftAiState by viewModel.draftAiState.collectAsStateWithLifecycle()
    val styleAiState by viewModel.styleAiState.collectAsStateWithLifecycle()

    val chatAttachments by viewModel.chatAttachments.collectAsStateWithLifecycle()
    val summaryAttachments by viewModel.summaryAttachments.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()

    val workspace = (workspaceState as? UiState.Success)?.data
    val cases = (casesState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val styleDocs = (styleDocsState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(cases) {
        viewModel.syncDefaultSelectedCase(cases)
    }

    val activeCase: LegalCase? = remember(cases, selectedCaseId) {
        cases.firstOrNull { it.id == selectedCaseId } ?: cases.firstOrNull()
    }

    var currentTab by remember { mutableStateOf(ZeminiTab.CHAT) }
    var showNewCaseDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var caseToDelete by remember { mutableStateOf<LegalCase?>(null) }
    var pendingTxtContent by remember { mutableStateOf("") }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    // Back handler returns secondary tabs to Chat tab
    BackHandler(enabled = currentTab != ZeminiTab.CHAT) {
        currentTab = ZeminiTab.CHAT
    }

    // TextToSpeech setup for Amharic readout
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.Builder().setLanguage("am").setRegion("ET").build()
                ttsReady = true
            }
        }
        instance
    }
    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }
    fun speakAmharic(text: String) {
        val clean = text.trim().take(2500)
        if (clean.isEmpty()) return
        if (!ttsReady) {
            viewModel.showBanner("የድምጽ ንባብ በመዘጋጀት ላይ ነው ወይም በዚህ መሣሪያ አይደገፍም።")
            return
        }
        tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "zemini_tts")
    }

    // SpeechRecognizer setup for Amharic dictation
    var isRecording by remember { mutableStateOf(false) }
    var dictatedTick by remember { mutableIntStateOf(0) }
    var latestDictatedText by remember { mutableStateOf("") }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }
    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isRecording = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isRecording = false }
            override fun onError(error: Int) {
                isRecording = false
                viewModel.showBanner("የድምጽ ትርጉም አልተሳካም፤ የስልክህን ኪቦርድ ማይክሮፎን መጠቀም ትችላለህ።")
            }
            override fun onResults(results: Bundle?) {
                isRecording = false
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!text.isNullOrEmpty()) {
                    latestDictatedText = text
                    dictatedTick++
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    fun startSpeechCapture() {
        if (speechRecognizer == null) {
            viewModel.showBanner("በዚህ መሣሪያ ላይ ቀጥታ የድምጽ ወደ ጽሁፍ አገልግሎት የለም፤ የኪቦርድ ማይክሮፎን ይጠቀሙ።")
            return
        }
        if (isRecording) {
            speechRecognizer.stopListening()
            isRecording = false
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "am-ET")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        isRecording = true
        speechRecognizer.startListening(intent)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startSpeechCapture()
        } else {
            viewModel.showBanner("በድምጽ ለመጻፍ የማይክሮፎን ፈቃድ ያስፈልጋል።")
        }
    }

    // Zero-permission Photo Pickers
    val chatPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addChatImages(context, uris)
        }
    }

    val summaryPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addSummaryImages(context, uris)
        }
    }

    // Style Document Picker
    val styleDocsPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addStyleDocuments(context, uris)
        }
    }

    // Backup Export / Import & TXT Export launchers
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupJson(context, uri, workspace, cases, styleDocs)
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackupJson(context, uri)
        }
    }

    val exportTxtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null && pendingTxtContent.isNotEmpty()) {
            viewModel.exportTextToUri(context, uri, pendingTxtContent)
        }
    }

    fun triggerCaseTxtExport() {
        val c = activeCase ?: return
        pendingTxtContent = buildString {
            appendLine("መዝገብ፡ ${c.title}")
            appendLine("የጉዳይ ዓይነት፡ ${c.category}")
            appendLine("==================================================")
            appendLine("1. የክስ፣ የመልስ እና የክርክር ማጠቃለያ")
            appendLine("==================================================")
            appendLine(c.summary.ifBlank { "(ማጠቃለያ አልተቀመጠም)" })
            appendLine()
            appendLine("==================================================")
            appendLine("2. የውሳኔ / የብይን ረቂቅ (${c.draftType})")
            appendLine("==================================================")
            appendLine(c.draft.ifBlank { "(ረቂቅ አልተቀመጠም)" })
        }
        val safeTitle = c.title.replace(Regex("[\\\\/:*?\"<>|]+"), "_").take(50)
        exportTxtLauncher.launch("${safeTitle}_ዘመናይ.txt")
    }

    val activeBanner = activeCase?.let { "${it.title} • ${it.category}" } ?: "መዝገብ አልተመረጠም"
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(BgDeep)) {
        val isWideScreen = maxWidth >= 840.dp

        val mainContent: @Composable () -> Unit = {
            Scaffold(
                containerColor = BgDeep,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    Column {
                        ZeminiTopBar(
                            activeCaseBanner = activeBanner,
                            showDrawerButton = !isWideScreen,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onOpenSettings = { showSettingsDialog = true }
                        )

                        ScrollableTabRow(
                            selectedTabIndex = currentTab.ordinal,
                            containerColor = BgHeader,
                            contentColor = GoldLight,
                            edgePadding = 8.dp,
                            indicator = { tabPositions ->
                                if (currentTab.ordinal < tabPositions.size) {
                                    TabRowDefaults.SecondaryIndicator(
                                        modifier = Modifier.tabIndicatorOffset(tabPositions[currentTab.ordinal]),
                                        color = GoldPrimary
                                    )
                                }
                            },
                            divider = { HorizontalDivider(color = BorderSubtle) }
                        ) {
                            ZeminiTab.entries.forEach { tab ->
                                val selected = tab == currentTab
                                Tab(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    text = {
                                        Text(
                                            text = tab.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) GoldLight else TextMuted
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (currentTab) {
                        ZeminiTab.CHAT -> {
                            ChatTabScreen(
                                messagesState = messagesState,
                                chatAiState = chatAiState,
                                attachments = chatAttachments,
                                isRecording = isRecording,
                                dictatedTextTick = dictatedTick,
                                latestDictatedText = latestDictatedText,
                                onSendMessage = { prompt ->
                                    val c = activeCase
                                    if (c != null) {
                                        viewModel.sendChatMessage(c, workspace, messages, prompt)
                                    } else {
                                        viewModel.showBanner("እባክህ መጀመሪያ መዝገብ ምረጥ ወይም ክፈት።")
                                    }
                                },
                                onPickPhotos = {
                                    chatPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onRemoveAttachment = { idx -> viewModel.removeChatImage(idx) },
                                onToggleVoiceInput = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        startSpeechCapture()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onSpeakText = { speakAmharic(it) },
                                onAppendToSummary = { msgText ->
                                    activeCase?.let {
                                        viewModel.appendToSummary(it, msgText)
                                        currentTab = ZeminiTab.SUMMARY
                                    }
                                },
                                onAppendToDraft = { msgText ->
                                    activeCase?.let {
                                        viewModel.appendToDraft(it, msgText)
                                        currentTab = ZeminiTab.DRAFT
                                    }
                                },
                                onNavigateToDraft = { currentTab = ZeminiTab.DRAFT },
                                onDismissError = { viewModel.dismissChatError() }
                            )
                        }

                        ZeminiTab.SUMMARY -> {
                            SummaryTabScreen(
                                activeCase = activeCase,
                                summaryAiState = summaryAiState,
                                attachments = summaryAttachments,
                                onPickPhotos = {
                                    summaryPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onRemoveAttachment = { idx -> viewModel.removeSummaryImage(idx) },
                                onSummarizeWithAi = { raw, onStream ->
                                    activeCase?.let {
                                        viewModel.generateSummaryWithAi(it, workspace, raw, onStream)
                                    }
                                },
                                onSaveSummary = { text ->
                                    activeCase?.let { viewModel.saveSummary(it.id, text) }
                                }
                            )
                        }

                        ZeminiTab.DRAFT -> {
                            DraftTabScreen(
                                activeCase = activeCase,
                                draftAiState = draftAiState,
                                onGenerateDraft = { type, currentText, onStream ->
                                    activeCase?.let {
                                        viewModel.generateDraftWithAi(it, workspace, type, currentText, onStream)
                                    }
                                },
                                onSaveDraft = { text, type ->
                                    activeCase?.let { viewModel.saveDraft(it.id, text, type) }
                                },
                                onSpeakDraft = { speakAmharic(it) },
                                onDownloadTxt = { text, type ->
                                    val c = activeCase ?: return@DraftTabScreen
                                    pendingTxtContent = "መዝገብ፡ ${c.title}\nዓይነት፡ ${type.storedValue}\n\n$text"
                                    val safeTitle = c.title.replace(Regex("[\\\\/:*?\"<>|]+"), "_").take(45)
                                    exportTxtLauncher.launch("${safeTitle}_${type.storedValue}.txt")
                                },
                                onCopiedNotice = { viewModel.showBanner("ረቂቁ ወደ Clipboard ተቀድቷል።") }
                            )
                        }

                        ZeminiTab.STYLE -> {
                            StyleTabScreen(
                                workspace = workspace,
                                styleDocs = styleDocs,
                                styleAiState = styleAiState,
                                onUploadStyleDocs = {
                                    styleDocsPicker.launch(arrayOf("text/*", "application/json"))
                                },
                                onDeleteStyleDoc = { docId -> viewModel.deleteStyleDoc(docId) },
                                onLearnStyleWithAi = { onStream ->
                                    viewModel.learnStyleFromDocs(activeCase, workspace, styleDocs, onStream)
                                },
                                onSaveStyleGuide = { guide -> viewModel.saveStyleGuide(guide) }
                            )
                        }
                    }
                }
            }
        }

        val sidebarContent: @Composable () -> Unit = {
            CasesSidebarContent(
                cases = cases,
                selectedCaseId = activeCase?.id,
                onSelectCase = { caseId ->
                    viewModel.selectCase(caseId)
                    scope.launch { drawerState.close() }
                },
                onNewCaseClick = { showNewCaseDialog = true },
                onDeleteCaseClick = { caseToDelete = it },
                onExportJsonClick = {
                    val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    exportJsonLauncher.launch("zemini_backup_$stamp.json")
                },
                onImportJsonClick = {
                    importJsonLauncher.launch(arrayOf("application/json", "text/plain"))
                },
                onExportCaseTxtClick = { triggerCaseTxtExport() }
            )
        }

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight()
                ) {
                    sidebarContent()
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(BorderSubtle)
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    mainContent()
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = BgSurface,
                        modifier = Modifier.width(300.dp)
                    ) {
                        sidebarContent()
                    }
                },
                content = mainContent
            )
        }
    }

    if (showNewCaseDialog) {
        NewCaseDialog(
            onDismiss = { showNewCaseDialog = false },
            onCreate = { title, category ->
                showNewCaseDialog = false
                viewModel.createNewCase(title, category)
                scope.launch { drawerState.close() }
            }
        )
    }

    caseToDelete?.let { target ->
        DeleteCaseConfirmDialog(
            legalCase = target,
            onDismiss = { caseToDelete = null },
            onConfirmDelete = {
                caseToDelete = null
                viewModel.deleteCase(target.id)
            }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            workspace = workspace,
            userEmail = Firebase.auth.currentUser?.email,
            onDismiss = { showSettingsDialog = false },
            onSave = { courtName, model ->
                showSettingsDialog = false
                viewModel.saveSettings(courtName, model)
            },
            onSignOut = {
                showSettingsDialog = false
                signOut(credentialManager = credentialManager, scope = scope)
            }
        )
    }
}
