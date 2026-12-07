package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AiTaskState
import com.example.model.DraftType
import com.example.model.LegalCase
import com.example.ui.components.ZeminiNoticeBanner
import com.example.ui.theme.BgCard
import com.example.ui.theme.BgSurface
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanLight
import com.example.ui.theme.DangerRose
import com.example.ui.theme.DangerSurface
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldSurface

@Composable
fun DraftTabScreen(
    activeCase: LegalCase?,
    draftAiState: AiTaskState,
    onGenerateDraft: (DraftType, currentText: String, onStream: (String) -> Unit) -> Unit,
    onSaveDraft: (String, DraftType) -> Unit,
    onSpeakDraft: (String) -> Unit,
    onDownloadTxt: (String, DraftType) -> Unit,
    onCopiedNotice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var selectedType by remember(activeCase?.id) {
        mutableStateOf(DraftType.fromStored(activeCase?.draftType))
    }
    var draftText by remember(activeCase?.id) { mutableStateOf(activeCase?.draft.orEmpty()) }

    LaunchedEffect(activeCase?.draft) {
        val remote = activeCase?.draft.orEmpty()
        if (draftAiState !is AiTaskState.Streaming && draftAiState !is AiTaskState.Loading) {
            draftText = remote
        }
    }

    val isBusy = draftAiState is AiTaskState.Loading || draftAiState is AiTaskState.Streaming

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = BgCard,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "የውሳኔ / የብይን ረቂቅ (በአጻጻፍ መመሪያህ መሠረት)",
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldLight
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DraftType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.displayLabel, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldSurface,
                                selectedLabelColor = GoldLight
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onGenerateDraft(selectedType, draftText) { streamed ->
                                draftText = streamed
                            }
                        },
                        enabled = !isBusy && activeCase != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldPrimary,
                            contentColor = Color(0xFF090D16)
                        ),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("generate_draft_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = Color(0xFF090D16),
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("ረቂቅ አመንጭ", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { onSpeakDraft(draftText) },
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("speak_draft_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = "አንብብ",
                            tint = CyanLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("አንብብ", color = CyanLight)
                    }

                    OutlinedButton(
                        onClick = {
                            if (draftText.isNotBlank()) {
                                clipboard.setText(AnnotatedString(draftText))
                                onCopiedNotice()
                            }
                        },
                        border = BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "ቅዳ", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("ቅዳ")
                    }

                    OutlinedButton(
                        onClick = { onDownloadTxt(draftText, selectedType) },
                        enabled = draftText.isNotBlank() && activeCase != null,
                        border = BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = ".txt አውርድ", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(".txt አውርድ")
                    }

                    OutlinedButton(
                        onClick = { onSaveDraft(draftText, selectedType) },
                        enabled = activeCase != null,
                        border = BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("save_draft_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = "አስቀምጥ", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("አስቀምጥ")
                    }
                }

                ZeminiNoticeBanner(
                    text = "ዘመናይ በ «የአጻጻፍ መመሪያ» ክፍል የጫንካቸውን የቀደሙ መዛግብት ስልትና መዋቅር በመከተል ረቂቁን ያዘጋጃል። የመጨረሻው የፍሬ ነገር ምዘናና ውሳኔ የዳኛው ብቻ ኃላፊነት ነው።"
                )

                if (draftAiState is AiTaskState.Error) {
                    Surface(
                        color = DangerSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DangerRose),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = draftAiState.message,
                            color = Color(0xFFFECDD3),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = { Text("የውሳኔ ወይም የብይን ረቂቅ እዚህ ይታያል...") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = BgSurface,
                        unfocusedContainerColor = BgSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 320.dp)
                        .testTag("draft_editor")
                )
            }
        }
    }
}
