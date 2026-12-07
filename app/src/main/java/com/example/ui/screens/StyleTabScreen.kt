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
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AiTaskState
import com.example.model.StyleDoc
import com.example.model.UserWorkspace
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
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted

@Composable
fun StyleTabScreen(
    workspace: UserWorkspace?,
    styleDocs: List<StyleDoc>,
    styleAiState: AiTaskState,
    onUploadStyleDocs: () -> Unit,
    onDeleteStyleDoc: (String) -> Unit,
    onLearnStyleWithAi: (onStream: (String) -> Unit) -> Unit,
    onSaveStyleGuide: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var styleGuideText by remember(workspace?.userId) {
        mutableStateOf(workspace?.styleGuide.orEmpty())
    }

    LaunchedEffect(workspace?.styleGuide) {
        val remote = workspace?.styleGuide.orEmpty()
        if (styleAiState !is AiTaskState.Streaming && styleAiState !is AiTaskState.Loading) {
            styleGuideText = remote
        }
    }

    val isBusy = styleAiState is AiTaskState.Loading || styleAiState is AiTaskState.Streaming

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
                    text = "የአጻጻፍ ስርዓት መመሪያ እና የናሙና መዛግብት",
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
                        onClick = onUploadStyleDocs,
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("upload_style_docs_button")
                    ) {
                        Icon(
                            Icons.Filled.UploadFile,
                            contentDescription = null,
                            tint = CyanLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("ዶክመንቶች ጫን (Multiple)", color = CyanLight)
                    }

                    Button(
                        onClick = {
                            onLearnStyleWithAi { streamed ->
                                styleGuideText = streamed
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldPrimary,
                            contentColor = Color(0xFF090D16)
                        ),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("learn_style_button")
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
                        Text("ስልቱን ተማር እና አስቀምጥ (AI)", fontWeight = FontWeight.Bold)
                    }
                }

                ZeminiNoticeBanner(
                    text = "አብረን የሰራናቸውን ውሳኔዎች፣ ብይኖች ወይም የአጻጻፍ ናሙና ፋይሎች በብዛት (Multiple Upload) ጫን። «ስልቱን ተማር እና አስቀምጥ» ስትጫን ዘመናይ የአጻጻፍ ቅርጹን እና የሕግ አገላለጽ ስልትህን አጠቃሎ በቋሚነት ይማራል።"
                )

                if (styleAiState is AiTaskState.Error) {
                    Surface(
                        color = DangerSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DangerRose),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = styleAiState.message,
                            color = Color(0xFFFECDD3),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (styleDocs.isEmpty()) {
                    Text(
                        text = "እስካሁን የናሙና ዶክመንት አልተጫነም (.txt, .md, .json ወዘተ)።",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        styleDocs.forEach { doc ->
                            Surface(
                                color = BgSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, BorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.Description,
                                        contentDescription = null,
                                        tint = CyanLight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${doc.name} (${doc.charCount} ፊደላት)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMain,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onDeleteStyleDoc(doc.id) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Delete,
                                            contentDescription = "ዶክመንት አስወግድ",
                                            tint = TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "የተማረው የአጻጻፍ ስርዓት መመሪያ (በሁሉም ረቂቆች ላይ የሚተገበር):",
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldLight
                )

                OutlinedTextField(
                    value = styleGuideText,
                    onValueChange = { styleGuideText = it },
                    placeholder = { Text("የተጫኑ ዶክመንቶች የአጻጻፍ ዘይቤ ማጠቃለያ እዚህ ይቀመጣል...") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = BgSurface,
                        unfocusedContainerColor = BgSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 210.dp)
                        .testTag("style_guide_editor")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { onSaveStyleGuide(styleGuideText) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldPrimary,
                            contentColor = Color(0xFF090D16)
                        ),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.testTag("save_style_guide_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("መመሪያውን አስቀምጥ", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
