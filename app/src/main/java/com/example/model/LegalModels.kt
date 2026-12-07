package com.example.model

import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class Streaming(val text: String) : AiTaskState
    data class Success(val text: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

enum class DraftType(val storedValue: String, val displayLabel: String) {
    RULING("ብይን", "ብይን (Preliminary / Procedural Ruling)"),
    JUDGMENT("ውሳኔ", "ውሳኔ (Final Judgment)");

    companion object {
        fun fromStored(raw: String?): DraftType =
            entries.firstOrNull { it.storedValue == raw } ?: RULING
    }
}

enum class GeminiModelOption(val modelId: String, val label: String) {
    HYDROGEN("gemini-4-hydrogen", "gemini-4-hydrogen (ጥልቅ ትንተና)"),
    FLASH_LITE("gemini-3.5-flash-lite", "gemini-3.5-flash-lite (ፈጣን እና ቀላል)"),
    FLASH_38("gemini-3.8-flash", "gemini-3.8-flash (መደበኛ)");

    companion object {
        fun fromModelId(raw: String?): GeminiModelOption =
            entries.firstOrNull { it.modelId == raw } ?: HYDROGEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserWorkspace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courtName: String = "ፍርድ ቤት",
    val preferredModel: String = GeminiModelOption.HYDROGEN.modelId,
    val styleGuide: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LegalCase(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "ፍትሐብሔር",
    val summary: String = "",
    val draft: String = "",
    val draftType: String = DraftType.RULING.storedValue,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CaseMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val imageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StyleDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val content: String = "",
    val charCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class AttachedImage(
    val uri: Uri,
    val bitmap: Bitmap
)
