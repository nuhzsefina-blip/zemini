package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.CaseMessage
import com.example.model.DraftType
import com.example.model.GeminiModelOption
import com.example.model.LegalCase
import com.example.model.StyleDoc
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "ZeminiAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class ZeminiAiService {

    private val fallbackModel by lazy {
        createModel(
            modelName = GeminiModelOption.FLASH_LITE.modelId,
            level = ThinkingLevel.MINIMAL,
            systemInstructionText = null
        )
    }

    private fun thinkingLevelFor(modelName: String): ThinkingLevel {
        return when (modelName) {
            GeminiModelOption.FLASH_LITE.modelId -> ThinkingLevel.MINIMAL
            // gemini-4-hydrogen and gemini-3.8-flash reject MINIMAL with HTTP 400; use LOW.
            else -> ThinkingLevel.LOW
        }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String?
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemInstructionText?.let { text ->
                content { text(text) }
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun buildAssistantSystemPrompt(
        courtName: String,
        activeCase: LegalCase?,
        styleGuide: String
    ): String {
        val cleanStyle = styleGuide.trim()
        val caseLabel = if (activeCase != null) {
            "${activeCase.title} (${activeCase.category})"
        } else {
            "አልተመረጠም"
        }
        val summaryText = activeCase?.summary?.ifBlank { "እስካሁን አልተቀመጠም" } ?: "እስካሁን አልተቀመጠም"
        val styleBlock = if (cleanStyle.isNotEmpty()) {
            "\nየተማርከው የአጻጻፍ ስርዓት መመሪያ (ይህን ስልት እና መዋቅር ተከተል):\n$cleanStyle\n"
        } else {
            ""
        }

        return """አንተ «ዘመናይ • Zemini» የተሰኘህ የሕግ ምክክር፣ የመዝገብ ማጠቃለያ እና የረቂቅ AI ረዳት ነህ።
ፍርድ ቤት / ችሎት፡ $courtName
የተመረጠ መዝገብ፡ $caseLabel

የተቀመጠ የመዝገብ ማጠቃለያ:
$summaryText
$styleBlock
መመሪያዎች፡
1. በጥልቅ የሕግ አስተሳሰብ፣ በግልጽ አማርኛ እና ተግባራዊ የዳኝነት ቋንቋ ተወያይ።
2. ክስና መልስ በጽሁፍም ሆነ በብዙ ፎቶዎች ሲቀርብ ባለጉዳዮችን፣ ዋና ክርክሮችን፣ ቀኖችን፣ ማስረጃዎችን እና ሊታዩ የሚገቡ ጭብጦችን በጥንቃቄ አጠቃልሎ አቅርብ።
3. የውሳኔ ወይም የብይን ረቂቅ ስትሰራ የተማርከውን የአጻጻፍ ስልት ተጠቀም፤ በመዝገቡ ያልተጠቀሰ ቀን ወይም ፍሬ ነገር አትፍጠር።
4. የመጨረሻ ውሳኔ እና የማስረጃ ምዘና የዳኛው ብቻ ኃላፊነት መሆኑን አክብር።"""
    }

    suspend fun streamChatReply(
        preferredModelId: String,
        systemInstruction: String,
        history: List<CaseMessage>,
        userPrompt: String,
        images: List<Bitmap>,
        onChunk: (String) -> Unit
    ): String {
        val primary = createModel(
            modelName = preferredModelId,
            level = thinkingLevelFor(preferredModelId),
            systemInstructionText = systemInstruction
        )
        val fallback = if (preferredModelId == GeminiModelOption.FLASH_LITE.modelId) {
            primary
        } else {
            createModel(
                modelName = GeminiModelOption.FLASH_LITE.modelId,
                level = ThinkingLevel.MINIMAL,
                systemInstructionText = systemInstruction
            )
        }

        val chatHistory: List<Content> = history.takeLast(8).map { msg ->
            content(role = if (msg.role == "user") "user" else "model") {
                text(msg.text)
            }
        }

        val userMessageContent = content("user") {
            images.forEach { bmp -> image(bmp) }
            text(userPrompt)
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userMessageContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            val result = accumulated.toString()
            if (result.isBlank()) {
                throw IllegalStateException("ሞዴሉ ባዶ ምላሽ ሰጥቷል።")
            }
            result
        }
    }

    suspend fun streamSinglePrompt(
        preferredModelId: String,
        systemInstruction: String,
        userPrompt: String,
        images: List<Bitmap> = emptyList(),
        onChunk: (String) -> Unit
    ): String {
        val primary = createModel(
            modelName = preferredModelId,
            level = thinkingLevelFor(preferredModelId),
            systemInstructionText = systemInstruction
        )
        val fallback = if (preferredModelId == GeminiModelOption.FLASH_LITE.modelId) {
            primary
        } else {
            createModel(
                modelName = GeminiModelOption.FLASH_LITE.modelId,
                level = ThinkingLevel.MINIMAL,
                systemInstructionText = systemInstruction
            )
        }

        val promptContent = content {
            images.forEach { bmp -> image(bmp) }
            text(userPrompt)
        }

        return runWithFallback(primary, fallback) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            val result = accumulated.toString()
            if (result.isBlank()) {
                throw IllegalStateException("ሞዴሉ ባዶ ምላሽ ሰጥቷል።")
            }
            result
        }
    }

    fun buildSummaryPrompt(rawPleadingsText: String): String {
        val trimmed = rawPleadingsText.trim()
        return """የቀረቡትን የክስና የመልስ ጽሁፎች እና/ወይም የተያያዙ ፎቶዎች አንብበህ ለዳኛው ግልጽ የሆነ የተዋቀረ የመዝገብ ማጠቃለያ አዘጋጅ።
የሚከተሉትን ነጥቦች በቅደም ተከተል አካትት፡
1. የባለጉዳዮች መለያ (ከሳሽ / አመልካች እና ተከሳሽ / መልስ ሰጪ)
2. የክሱ ዋና ጭብጥና ዳኝነት የተጠየቀበት ነጥብ
3. የተከሳሽ / የመልስ ሰጪ ዋና መቃወሚያና መልስ
4. የተጠቀሱ ቀኖች፣ የማስረጃ ዝርዝሮችና ምስክሮች
5. የክርክር ጭብጦችና ክፍተቶች (ካሉ)

የቀረበ ጽሁፍ:
${if (trimmed.isNotEmpty()) trimmed else "(ከተያያዙ ፎቶዎች ብቻ አንብበህ አጠቃልል)"}"""
    }

    fun buildDraftPrompt(
        draftType: DraftType,
        caseSummary: String,
        currentDraftNotes: String
    ): String {
        return """በተቀመጠው የመዝገብ ማጠቃለያ እና በተማርከው የአጻጻፍ ስርዓት መመሪያ መሠረት የተሟላ የ ${draftType.displayLabel} ረቂቅ በአማርኛ አዘጋጅ።
በመዝገቡ ያልተጠቀሰ ቀን፣ የማስረጃ ቁጥር ወይም ፍሬ ነገር አትፍጠር፤ ክፍት ቦታዎች ካሉ በ[…] ምልክት አመልክት።

የመዝገብ ማጠቃለያ:
${caseSummary.ifBlank { "(ማጠቃለያ ገና አልተቀመጠም)" }}

ተጨማሪ ማስታወሻ (ካለ):
${currentDraftNotes.take(1500).ifBlank { "የለም" }}"""
    }

    fun buildStyleLearningPrompt(styleDocs: List<StyleDoc>): String {
        val combinedDocs = styleDocs.mapIndexed { index, doc ->
            "--- ዶክመንት ${index + 1}: ${doc.name} ---\n${doc.content.take(7000)}"
        }.joinToString("\n\n")

        return """ከታች የቀረቡት የፍርድ ቤት ውሳኔዎች፣ ብይኖች እና የአጻጻፍ ናሙናዎች ተመርምረው ለወደፊት ረቂቆች መመሪያ የሚሆን የአጻጻፍ ስርዓት መመሪያ (Style & Structure Blueprint) አውጣ።
የሚከተሉትን በግልጽ ለይተህ ጻፍ፡
1. የራስጌ እና የመግቢያ አቀራረብ
2. የክርክር ፍሬ ነገር አጠቃለል ዘይቤ
3. የጭብጥ አወጣጥ እና የሕግ ትንተና አገላለጽ ቃላት
4. የውሳኔ/ትዕዛዝ መደምደሚያ ቅርጽ እና የአጻጻፍ ቃና

ናሙና ዶክመንቶች፡
$combinedDocs"""
    }
}
