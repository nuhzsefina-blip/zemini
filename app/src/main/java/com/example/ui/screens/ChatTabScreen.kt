package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AiTaskState
import com.example.model.AttachedImage
import com.example.model.CaseMessage
import com.example.model.UiState
import com.example.ui.components.AttachmentStrip
import com.example.ui.theme.BgCard
import com.example.ui.theme.BgElevated
import com.example.ui.theme.BgHeader
import com.example.ui.theme.BgSurface
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanLight
import com.example.ui.theme.DangerRose
import com.example.ui.theme.DangerSurface
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted

@Composable
fun ChatTabScreen(
    messagesState: UiState<List<CaseMessage>>,
    chatAiState: AiTaskState,
    attachments: List<AttachedImage>,
    isRecording: Boolean,
    dictatedTextTick: Int,
    latestDictatedText: String,
    onSendMessage: (String) -> Unit,
    onPickPhotos: () -> Unit,
    onRemoveAttachment: (Int) -> Unit,
    onToggleVoiceInput: () -> Unit,
    onSpeakText: (String) -> Unit,
    onAppendToSummary: (String) -> Unit,
    onAppendToDraft: (String) -> Unit,
    onNavigateToDraft: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(dictatedTextTick) {
        if (dictatedTextTick > 0 && latestDictatedText.isNotBlank()) {
            inputText = if (inputText.isBlank()) latestDictatedText else "$inputText $latestDictatedText"
        }
    }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(messages.size, chatAiState) {
        val total = messages.size + if (chatAiState is AiTaskState.Loading || chatAiState is AiTaskState.Streaming) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(
                        color = GoldPrimary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                is UiState.Error -> {
                    Surface(
                        color = DangerSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, DangerRose),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = messagesState.message,
                            color = Color(0xFFFECDD3),
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                is UiState.Success -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            ChatBubble(
                                message = msg,
                                onSpeak = { onSpeakText(msg.text) },
                                onToSummary = { onAppendToSummary(msg.text) },
                                onToDraft = { onAppendToDraft(msg.text) }
                            )
                        }

                        if (chatAiState is AiTaskState.Loading) {
                            item(key = "ai_loading") {
                                StreamingBotBubble(text = "ዘመናይ እየተነተነ ነው...", isLoading = true)
                            }
                        } else if (chatAiState is AiTaskState.Streaming) {
                            item(key = "ai_streaming") {
                                StreamingBotBubble(text = chatAiState.text, isLoading = false)
                            }
                        } else if (chatAiState is AiTaskState.Error) {
                            item(key = "ai_error") {
                                Surface(
                                    color = DangerSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, DangerRose),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = chatAiState.message,
                                            color = Color(0xFFFECDD3),
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedButton(onClick = onDismissError) {
                                            Text("ዝጋ", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Prompts Bar
        HorizontalDivider(color = BorderSubtle)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface.copy(alpha = 0.9f))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickChip(
                text = "የተያያዙ ፎቶዎችን/ጽሁፍን አጠቃልል",
                onClick = {
                    onSendMessage("የቀረቡትን ፎቶዎች እና ጽሁፎች አንብበህ ባለጉዳዮችን፣ ዋና ክርክሮችን፣ ቀኖችን እና ማስረጃዎችን በግልጽ አጠቃልል።")
                }
            )
            QuickChip(
                text = "የክርክር ጭብጥ እና ክፍተት ፈትሽ",
                onClick = {
                    onSendMessage("በዚህ መዝገብ የተቀመጠውን ክርክር መሠረት በማድረግ ዋና የክርክር ጭብጦችን፣ የማስረጃ ወይም የሕግ ክፍተቶችን እና ልንመረምራቸው የሚገቡ ነጥቦችን ዘርዝርልኝ።")
                }
            )
            QuickChip(
                text = "ወደ ውሳኔ / ብይን ረቂቅ ሂድ",
                onClick = onNavigateToDraft
            )
        }

        AttachmentStrip(images = attachments, onRemove = onRemoveAttachment)

        // Composer
        Surface(
            color = BgHeader,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onPickPhotos,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = CyanContainer,
                        contentColor = CyanLight
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = "ብዙ ፎቶዎችን አያይዝ"
                    )
                }

                IconButton(
                    onClick = onToggleVoiceInput,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (isRecording) DangerSurface else BgElevated,
                        contentColor = if (isRecording) DangerRose else TextMain
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_dictate_button")
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (isRecording) "ቀረጻ አቁም" else "በድምጽ ጻፍ"
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = "ክስ/መልስ ጻፍ፣ ፎቶ አያይዝ...",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    },
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = BgSurface,
                        unfocusedContainerColor = BgSurface
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("chat_input_field")
                )

                Button(
                    onClick = {
                        val toSend = inputText
                        if (toSend.isNotBlank() || attachments.isNotEmpty()) {
                            inputText = ""
                            onSendMessage(toSend)
                        }
                    },
                    enabled = chatAiState !is AiTaskState.Loading && chatAiState !is AiTaskState.Streaming,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldPrimary,
                        contentColor = Color(0xFF090D16)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("send_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "ላክ",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickChip(
    text: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = BgElevated,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFCBD5E1),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun ChatBubble(
    message: CaseMessage,
    onSpeak: () -> Unit,
    onToSummary: () -> Unit,
    onToDraft: () -> Unit
) {
    val isUser = message.role == "user"
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 14.dp,
                bottomStart = if (isUser) 14.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 14.dp
            ),
            border = BorderStroke(
                1.dp,
                if (isUser) CyanAccent.copy(alpha = 0.38f) else BorderGlow
            ),
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(if (isUser) 0.88f else 0.94f)
                .background(
                    brush = if (isUser) {
                        Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A)))
                    } else {
                        Brush.linearGradient(listOf(BgCard, BgSurface))
                    },
                    shape = RoundedCornerShape(
                        topStart = 14.dp,
                        topEnd = 14.dp,
                        bottomStart = if (isUser) 14.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 14.dp
                    )
                )
        ) {
            Column(
                modifier = Modifier.padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (message.imageCount > 0) {
                    Surface(
                        color = CyanContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "📷 ${message.imageCount} ፎቶዎች ተያይዘዋል",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyanLight,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMain
                )

                if (!isUser) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        OutlinedButton(
                            onClick = onSpeak,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BorderSubtle),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = "አንብብ",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("አንብብ", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onToSummary,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BorderSubtle),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("ወደ ማጠቃለያ", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onToDraft,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BorderSubtle),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("ወደ ረቂቅ", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingBotBubble(
    text: String,
    isLoading: Boolean
) {
    Surface(
        color = BgCard,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 4.dp),
        border = BorderStroke(1.dp, BorderGlow),
        modifier = Modifier.fillMaxWidth(0.94f)
    ) {
        Row(
            modifier = Modifier.padding(13.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = GoldPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isLoading) GoldLight else TextMain
            )
        }
    }
}
