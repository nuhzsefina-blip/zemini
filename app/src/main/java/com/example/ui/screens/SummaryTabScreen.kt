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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AiTaskState
import com.example.model.AttachedImage
import com.example.model.LegalCase
import com.example.ui.components.AttachmentStrip
import com.example.ui.components.ZeminiNoticeBanner
import com.example.ui.theme.BgCard
import com.example.ui.theme.BgSurface
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.CyanLight
import com.example.ui.theme.DangerRose
import com.example.ui.theme.DangerSurface
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary

@Composable
fun SummaryTabScreen(
    activeCase: LegalCase?,
    summaryAiState: AiTaskState,
    attachments: List<AttachedImage>,
    onPickPhotos: () -> Unit,
    onRemoveAttachment: (Int) -> Unit,
    onSummarizeWithAi: (rawPleadings: String, onStream: (String) -> Unit) -> Unit,
    onSaveSummary: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var rawPleadings by remember(activeCase?.id) { mutableStateOf("") }
    var summaryText by remember(activeCase?.id) { mutableStateOf(activeCase?.summary.orEmpty()) }

    LaunchedEffect(activeCase?.summary) {
        val remote = activeCase?.summary.orEmpty()
        if (summaryAiState !is AiTaskState.Streaming && summaryAiState !is AiTaskState.Loading) {
            summaryText = remote
        }
    }

    val isBusy = summaryAiState is AiTaskState.Loading || summaryAiState is AiTaskState.Streaming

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
                    text = "የተጠቃለለ የክስ፣ የመልስ እና የክርክር ማስታወሻ",
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldLight
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPickPhotos,
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("summary_photo_button")
                    ) {
                        Icon(
                            Icons.Filled.CameraAlt,
                            contentDescription = null,
                            tint = CyanLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("ፎቶዎች ጨምር", color = CyanLight, style = MaterialTheme.typography.labelLarge)
                    }

                    Button(
                        onClick = {
                            onSummarizeWithAi(rawPleadings) { streamed ->
                                summaryText = streamed
                            }
                        },
                        enabled = !isBusy && activeCase != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldPrimary,
                            contentColor = Color(0xFF090D16)
                        ),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("ai_summarize_button")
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
                        Text("አጠቃልል (AI)", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { onSaveSummary(summaryText) },
                        enabled = activeCase != null,
                        border = BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("save_summary_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("አስቀምጥ")
                    }
                }

                ZeminiNoticeBanner(
                    text = "የክስና መልስ ጽሁፍ በመለጠፍ ወይም ብዙ ፎቶዎችን በአንድ ጊዜ በመምረጥ ባለጉዳዮችን፣ ዋና ክርክሮችን፣ ቀኖችን እና ማስረጃዎችን አጠቃልለህ ማስቀመጥ ትችላለህ።"
                )

                if (summaryAiState is AiTaskState.Error) {
                    Surface(
                        color = DangerSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DangerRose),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = summaryAiState.message,
                            color = Color(0xFFFECDD3),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                AttachmentStrip(images = attachments, onRemove = onRemoveAttachment)

                OutlinedTextField(
                    value = rawPleadings,
                    onValueChange = { rawPleadings = it },
                    label = { Text("የክስ ወይም የመልስ ጽሁፍ (አማራጭ)") },
                    placeholder = { Text("ጽሁፍ እዚህ ለጥፍ — ፎቶ ብቻም መጠቀም ይቻላል...") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = BgSurface,
                        unfocusedContainerColor = BgSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 110.dp)
                        .testTag("raw_pleadings_input")
                )

                Text(
                    text = "የተቀመጠ ማጠቃለያ:",
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldLight
                )

                OutlinedTextField(
                    value = summaryText,
                    onValueChange = { summaryText = it },
                    placeholder = { Text("የመዝገቡ የተጠቃለለ ፍሬ ነገር እዚህ ይቀመጣል...") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = BgSurface,
                        unfocusedContainerColor = BgSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp)
                        .testTag("summary_editor")
                )
            }
        }
    }
}
