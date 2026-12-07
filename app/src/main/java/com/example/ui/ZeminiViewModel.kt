package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ZeminiAiService
import com.example.data.ZeminiRepository
import com.example.model.AiTaskState
import com.example.model.AttachedImage
import com.example.model.CaseMessage
import com.example.model.DraftType
import com.example.model.GeminiModelOption
import com.example.model.LegalCase
import com.example.model.StyleDoc
import com.example.model.UiState
import com.example.model.UserWorkspace
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "ZeminiViewModel"
private const val STOP_TIMEOUT_MS = 5_000L

@OptIn(ExperimentalCoroutinesApi::class)
class ZeminiViewModel(
    private val repository: ZeminiRepository,
    private val aiService: ZeminiAiService,
    val currentUserId: String
) : ViewModel() {

    val workspaceState: StateFlow<UiState<UserWorkspace?>> =
        repository.observeWorkspace(currentUserId)
            .map<UserWorkspace?, UiState<UserWorkspace?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing workspace", root)
                emit(UiState.Error(root.message ?: "የሥራ ቦታን መጫን አልተቻለም።"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val casesState: StateFlow<UiState<List<LegalCase>>> =
        repository.observeCases(currentUserId)
            .map<List<LegalCase>, UiState<List<LegalCase>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing cases", root)
                emit(UiState.Error(root.message ?: "መዛግብትን መጫን አልተቻለም።"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val styleDocsState: StateFlow<UiState<List<StyleDoc>>> =
        repository.observeStyleDocs(currentUserId)
            .map<List<StyleDoc>, UiState<List<StyleDoc>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing styleDocs", root)
                emit(UiState.Error(root.message ?: "የአጻጻፍ ዶክመንቶችን መጫን አልተቻለም።"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _selectedCaseId = MutableStateFlow<String?>(null)
    val selectedCaseId: StateFlow<String?> = _selectedCaseId.asStateFlow()

    val messagesState: StateFlow<UiState<List<CaseMessage>>> =
        _selectedCaseId
            .flatMapLatest { caseId ->
                if (caseId.isNullOrBlank()) {
                    flowOf<UiState<List<CaseMessage>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeMessages(currentUserId, caseId)
                        .map<List<CaseMessage>, UiState<List<CaseMessage>>> { UiState.Success(it) }
                        .catch { error ->
                            val firestoreError = unwrapFirestoreException(error)
                            if (firestoreError == null && error is CancellationException) throw error
                            val root = firestoreError ?: error
                            Log.w(TAG, "Error observing messages", root)
                            emit(UiState.Error(root.message ?: "ውይይቱን መጫን አልተቻለም።"))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _chatAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val chatAiState: StateFlow<AiTaskState> = _chatAiState.asStateFlow()

    private val _summaryAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val summaryAiState: StateFlow<AiTaskState> = _summaryAiState.asStateFlow()

    private val _draftAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val draftAiState: StateFlow<AiTaskState> = _draftAiState.asStateFlow()

    private val _styleAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val styleAiState: StateFlow<AiTaskState> = _styleAiState.asStateFlow()

    private val _chatAttachments = MutableStateFlow<List<AttachedImage>>(emptyList())
    val chatAttachments: StateFlow<List<AttachedImage>> = _chatAttachments.asStateFlow()

    private val _summaryAttachments = MutableStateFlow<List<AttachedImage>>(emptyList())
    val summaryAttachments: StateFlow<List<AttachedImage>> = _summaryAttachments.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureWorkspaceInitialized(currentUserId)
                .onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "መነሻ መዝገብ መፍጠር አልተቻለም።"
                }
        }
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showBanner(msg: String) {
        _bannerMessage.value = msg
    }

    fun selectCase(caseId: String) {
        _selectedCaseId.value = caseId
    }

    fun syncDefaultSelectedCase(cases: List<LegalCase>) {
        val current = _selectedCaseId.value
        if (cases.isNotEmpty() && (current == null || cases.none { it.id == current })) {
            _selectedCaseId.value = cases.first().id
        }
    }

    fun createNewCase(title: String, category: String) {
        viewModelScope.launch {
            repository.createCase(currentUserId, title, category)
                .onSuccess { newId ->
                    _selectedCaseId.value = newId
                    _bannerMessage.value = "አዲስ መዝገብ ተከፍቷል።"
                }
                .onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "መዝገብ መክፈት አልተቻለም።"
                }
        }
    }

    fun deleteCase(caseId: String) {
        viewModelScope.launch {
            repository.deleteCase(currentUserId, caseId)
                .onSuccess {
                    if (_selectedCaseId.value == caseId) {
                        _selectedCaseId.value = null
                    }
                    _bannerMessage.value = "መዝገቡ ተሰርዟል።"
                }
                .onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "መዝገብ መሰረዝ አልተቻለም።"
                }
        }
    }

    fun addChatImages(context: Context, uris: List<Uri>) {
        viewModelScope.launch {
            val loaded = decodeScaledBitmaps(context, uris)
            if (loaded.isNotEmpty()) {
                _chatAttachments.value = (_chatAttachments.value + loaded).take(10)
            }
        }
    }

    fun removeChatImage(index: Int) {
        _chatAttachments.value = _chatAttachments.value.filterIndexed { idx, _ -> idx != index }
    }

    fun addSummaryImages(context: Context, uris: List<Uri>) {
        viewModelScope.launch {
            val loaded = decodeScaledBitmaps(context, uris)
            if (loaded.isNotEmpty()) {
                _summaryAttachments.value = (_summaryAttachments.value + loaded).take(10)
            }
        }
    }

    fun removeSummaryImage(index: Int) {
        _summaryAttachments.value = _summaryAttachments.value.filterIndexed { idx, _ -> idx != index }
    }

    private suspend fun decodeScaledBitmaps(
        context: Context,
        uris: List<Uri>,
        maxDim: Int = 1400
    ): List<AttachedImage> = withContext(Dispatchers.IO) {
        val resolver = context.applicationContext.contentResolver
        uris.mapNotNull { uri ->
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                var sampleSize = 1
                while (bounds.outWidth / sampleSize > maxDim * 2 ||
                    bounds.outHeight / sampleSize > maxDim * 2
                ) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val raw = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@mapNotNull null

                val scaled = if (raw.width > maxDim || raw.height > maxDim) {
                    val ratio = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height)
                    val w = (raw.width * ratio).toInt().coerceAtLeast(1)
                    val h = (raw.height * ratio).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(raw, w, h, true).also {
                        if (it !== raw) raw.recycle()
                    }
                } else {
                    raw
                }
                AttachedImage(uri = uri, bitmap = scaled)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to decode attached image: $uri", e)
                null
            }
        }
    }

    fun sendChatMessage(
        activeCase: LegalCase,
        workspace: UserWorkspace?,
        history: List<CaseMessage>,
        rawInput: String
    ) {
        val attached = _chatAttachments.value
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() && attached.isEmpty()) return

        val prompt = trimmed.ifEmpty { "(የተያያዙ የመዝገብ ፎቶዎች ተልከዋል — አንብበህ አጠቃልል)" }
        val bitmaps = attached.map { it.bitmap }
        _chatAttachments.value = emptyList()

        viewModelScope.launch {
            repository.addMessage(
                userId = currentUserId,
                caseId = activeCase.id,
                role = "user",
                text = prompt,
                imageCount = bitmaps.size
            ).onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "መልእክት ማስቀመጥ አልተቻለም።"
                return@launch
            }

            _chatAiState.value = AiTaskState.Loading
            try {
                val modelId = workspace?.preferredModel ?: GeminiModelOption.HYDROGEN.modelId
                val systemPrompt = aiService.buildAssistantSystemPrompt(
                    courtName = workspace?.courtName ?: "ፍርድ ቤት",
                    activeCase = activeCase,
                    styleGuide = workspace?.styleGuide.orEmpty()
                )
                val fullReply = aiService.streamChatReply(
                    preferredModelId = modelId,
                    systemInstruction = systemPrompt,
                    history = history,
                    userPrompt = prompt,
                    images = bitmaps,
                    onChunk = { streamed ->
                        _chatAiState.value = AiTaskState.Streaming(streamed)
                    }
                )
                repository.addMessage(
                    userId = currentUserId,
                    caseId = activeCase.id,
                    role = "bot",
                    text = fullReply,
                    imageCount = 0
                )
                _chatAiState.value = AiTaskState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat generation timed out", e)
                _chatAiState.value = AiTaskState.Error("ምላሹ ጊዜ ወስዷል (Timeout)፤ እባክህ እንደገና ሞክር።")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _chatAiState.value = AiTaskState.Error(e.localizedMessage ?: "የ AI ምላሽ ማግኘት አልተቻለም።")
            }
        }
    }

    fun dismissChatError() {
        if (_chatAiState.value is AiTaskState.Error) {
            _chatAiState.value = AiTaskState.Idle
        }
    }

    fun saveSummary(caseId: String, summaryText: String) {
        viewModelScope.launch {
            repository.updateCaseSummary(currentUserId, caseId, summaryText)
                .onSuccess { _bannerMessage.value = "ማጠቃለያው ተቀምጧል።" }
                .onFailure { err -> _bannerMessage.value = err.localizedMessage ?: "ማስቀመጥ አልተቻለም።" }
        }
    }

    fun appendToSummary(activeCase: LegalCase, addition: String) {
        val combined = if (activeCase.summary.isBlank()) addition else "${activeCase.summary}\n\n$addition"
        saveSummary(activeCase.id, combined)
    }

    fun generateSummaryWithAi(
        activeCase: LegalCase,
        workspace: UserWorkspace?,
        rawPleadings: String,
        onSummaryUpdated: (String) -> Unit
    ) {
        val bitmaps = _summaryAttachments.value.map { it.bitmap }
        if (rawPleadings.isBlank() && bitmaps.isEmpty()) {
            _bannerMessage.value = "እባክህ የክስ/መልስ ጽሁፍ አስገባ ወይም ፎቶዎችን አያይዝ።"
            return
        }

        viewModelScope.launch {
            _summaryAiState.value = AiTaskState.Loading
            try {
                val modelId = workspace?.preferredModel ?: GeminiModelOption.HYDROGEN.modelId
                val systemPrompt = aiService.buildAssistantSystemPrompt(
                    courtName = workspace?.courtName ?: "ፍርድ ቤት",
                    activeCase = activeCase,
                    styleGuide = workspace?.styleGuide.orEmpty()
                )
                val prompt = aiService.buildSummaryPrompt(rawPleadings)
                val result = aiService.streamSinglePrompt(
                    preferredModelId = modelId,
                    systemInstruction = systemPrompt,
                    userPrompt = prompt,
                    images = bitmaps,
                    onChunk = { streamed ->
                        _summaryAiState.value = AiTaskState.Streaming(streamed)
                        onSummaryUpdated(streamed)
                    }
                )
                _summaryAttachments.value = emptyList()
                repository.updateCaseSummary(currentUserId, activeCase.id, result)
                _summaryAiState.value = AiTaskState.Success(result)
                _bannerMessage.value = "የመዝገቡ ማጠቃለያ ተዘጋጅቶ ተቀምጧል።"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Summary generation timed out", e)
                _summaryAiState.value = AiTaskState.Error("ማጠቃለያው ጊዜ ወስዷል (Timeout)፤ እባክህ እንደገና ሞክር።")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Summary generation failed", e)
                _summaryAiState.value = AiTaskState.Error(e.localizedMessage ?: "ማጠቃለያ ማዘጋጀት አልተቻለም።")
            }
        }
    }

    fun saveDraft(caseId: String, draftText: String, draftType: DraftType) {
        viewModelScope.launch {
            repository.updateCaseDraft(currentUserId, caseId, draftText, draftType)
                .onSuccess { _bannerMessage.value = "ረቂቁ ተቀምጧል።" }
                .onFailure { err -> _bannerMessage.value = err.localizedMessage ?: "ማስቀመጥ አልተቻለም።" }
        }
    }

    fun appendToDraft(activeCase: LegalCase, addition: String) {
        val combined = if (activeCase.draft.isBlank()) addition else "${activeCase.draft}\n\n$addition"
        saveDraft(activeCase.id, combined, DraftType.fromStored(activeCase.draftType))
    }

    fun generateDraftWithAi(
        activeCase: LegalCase,
        workspace: UserWorkspace?,
        draftType: DraftType,
        currentDraftText: String,
        onDraftUpdated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _draftAiState.value = AiTaskState.Loading
            try {
                val modelId = workspace?.preferredModel ?: GeminiModelOption.HYDROGEN.modelId
                val systemPrompt = aiService.buildAssistantSystemPrompt(
                    courtName = workspace?.courtName ?: "ፍርድ ቤት",
                    activeCase = activeCase,
                    styleGuide = workspace?.styleGuide.orEmpty()
                )
                val prompt = aiService.buildDraftPrompt(
                    draftType = draftType,
                    caseSummary = activeCase.summary,
                    currentDraftNotes = currentDraftText
                )
                val result = aiService.streamSinglePrompt(
                    preferredModelId = modelId,
                    systemInstruction = systemPrompt,
                    userPrompt = prompt,
                    onChunk = { streamed ->
                        _draftAiState.value = AiTaskState.Streaming(streamed)
                        onDraftUpdated(streamed)
                    }
                )
                repository.updateCaseDraft(currentUserId, activeCase.id, result, draftType)
                _draftAiState.value = AiTaskState.Success(result)
                _bannerMessage.value = "ረቂቁ ተዘጋጅቶ ተቀምጧል።"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Draft generation timed out", e)
                _draftAiState.value = AiTaskState.Error("ረቂቁ ጊዜ ወስዷል (Timeout)፤ እባክህ እንደገና ሞክር።")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Draft generation failed", e)
                _draftAiState.value = AiTaskState.Error(e.localizedMessage ?: "ረቂቅ ማዘጋጀት አልተቻለም።")
            }
        }
    }

    fun addStyleDocuments(context: Context, uris: List<Uri>) {
        viewModelScope.launch {
            var count = 0
            withContext(Dispatchers.IO) {
                val resolver = context.applicationContext.contentResolver
                for (uri in uris) {
                    try {
                        val name = queryDisplayName(context, uri) ?: "document_${System.currentTimeMillis()}.txt"
                        val text = resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText()
                        }?.trim().orEmpty()
                        if (text.isNotEmpty()) {
                            repository.addStyleDoc(currentUserId, name, text)
                            count++
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed reading style document $uri", e)
                    }
                }
            }
            if (count > 0) {
                _bannerMessage.value = "$count ዶክመንቶች ተጭነዋል።"
            } else {
                _bannerMessage.value = "ጽሁፍ ያለው ዶክመንት ማንበብ አልተቻለም።"
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun deleteStyleDoc(docId: String) {
        viewModelScope.launch {
            repository.deleteStyleDoc(currentUserId, docId)
                .onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "ዶክመንቱን ማስወገድ አልተቻለም።"
                }
        }
    }

    fun saveStyleGuide(styleGuide: String) {
        viewModelScope.launch {
            repository.updateStyleGuide(currentUserId, styleGuide)
                .onSuccess { _bannerMessage.value = "የአጻጻፍ ስርዓት መመሪያ ተቀምጧል።" }
                .onFailure { err -> _bannerMessage.value = err.localizedMessage ?: "ማስቀመጥ አልተቻለም።" }
        }
    }

    fun learnStyleFromDocs(
        activeCase: LegalCase?,
        workspace: UserWorkspace?,
        styleDocs: List<StyleDoc>,
        onStyleUpdated: (String) -> Unit
    ) {
        if (styleDocs.isEmpty()) {
            _bannerMessage.value = "እባክህ መጀመሪያ ቢያንስ አንድ የናሙና ዶክመንት ጫን።"
            return
        }
        viewModelScope.launch {
            _styleAiState.value = AiTaskState.Loading
            try {
                val modelId = workspace?.preferredModel ?: GeminiModelOption.HYDROGEN.modelId
                val systemPrompt = aiService.buildAssistantSystemPrompt(
                    courtName = workspace?.courtName ?: "ፍርድ ቤት",
                    activeCase = activeCase,
                    styleGuide = workspace?.styleGuide.orEmpty()
                )
                val prompt = aiService.buildStyleLearningPrompt(styleDocs)
                val learned = aiService.streamSinglePrompt(
                    preferredModelId = modelId,
                    systemInstruction = systemPrompt,
                    userPrompt = prompt,
                    onChunk = { streamed ->
                        _styleAiState.value = AiTaskState.Streaming(streamed)
                        onStyleUpdated(streamed)
                    }
                )
                repository.updateStyleGuide(currentUserId, learned)
                _styleAiState.value = AiTaskState.Success(learned)
                _bannerMessage.value = "የአጻጻፍ ስርዓት መመሪያው ተተንትኖ ተቀምጧል።"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Style learning timed out", e)
                _styleAiState.value = AiTaskState.Error("ትንተናው ጊዜ ወስዷል (Timeout)፤ እባክህ እንደገና ሞክር።")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Style learning failed", e)
                _styleAiState.value = AiTaskState.Error(e.localizedMessage ?: "ስልቱን መማር አልተቻለም።")
            }
        }
    }

    fun saveSettings(courtName: String, modelOption: GeminiModelOption) {
        viewModelScope.launch {
            repository.updateSettings(currentUserId, courtName, modelOption)
                .onSuccess { _bannerMessage.value = "ቅንብር ተቀምጧል።" }
                .onFailure { err -> _bannerMessage.value = err.localizedMessage ?: "ቅንብር ማስቀመጥ አልተቻለም።" }
        }
    }

    fun exportBackupJson(
        context: Context,
        targetUri: Uri,
        workspace: UserWorkspace?,
        cases: List<LegalCase>,
        styleDocs: List<StyleDoc>
    ) {
        viewModelScope.launch {
            val result = repository.exportWorkspaceToJson(currentUserId, workspace, cases, styleDocs)
            result.onSuccess { jsonText ->
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(targetUri)?.bufferedWriter(Charsets.UTF_8)?.use {
                        it.write(jsonText)
                    }
                }
                _bannerMessage.value = "የመዛግብት JSON ቅጂ ወርዷል።"
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Export አልተሳካም።"
            }
        }
    }

    fun importBackupJson(context: Context, sourceUri: Uri) {
        viewModelScope.launch {
            val jsonText = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(sourceUri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                }.orEmpty()
            }
            if (jsonText.isBlank()) {
                _bannerMessage.value = "ፋይሉ ባዶ ነው።"
                return@launch
            }
            repository.importWorkspaceFromJson(currentUserId, jsonText)
                .onSuccess { (casesAdded, docsAdded) ->
                    _bannerMessage.value = "ተጠናቋል፡ $casesAdded መዛግብት እና $docsAdded ዶክመንቶች ተጨምረዋል።"
                }
                .onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "ፋይሉን ማንበብ አልተቻለም።"
                }
        }
    }

    fun exportTextToUri(context: Context, targetUri: Uri, text: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(targetUri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(text)
                }
            }
            _bannerMessage.value = "ፋይሉ ተቀምጧል።"
        }
    }
}
