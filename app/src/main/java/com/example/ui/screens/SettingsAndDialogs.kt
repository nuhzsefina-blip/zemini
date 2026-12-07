package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.model.GeminiModelOption
import com.example.model.LegalCase
import com.example.model.UserWorkspace
import com.example.ui.theme.BgSurface
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.DangerRose
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.TextMuted

@Composable
fun NewCaseDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, category: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("ፍትሐብሔር") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgSurface,
        title = {
            Text(
                text = "አዲስ መዝገብ ክፈት",
                color = GoldLight,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("የመዝገቡ ርዕስ ወይም ቁጥር") },
                    placeholder = { Text("ለምሳሌ፡ መ/ቁ 24189") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_case_title_input")
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("የጉዳዩ ዓይነት") },
                    placeholder = { Text("ፍትሐብሔር፣ ይግባኝ፣ ብይን...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_case_category_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalTitle = title.trim().ifEmpty { "አዲስ መዝገብ" }
                    onCreate(finalTitle, category.trim().ifEmpty { "አጠቃላይ" })
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPrimary,
                    contentColor = Color(0xFF090D16)
                ),
                modifier = Modifier.testTag("confirm_new_case_button")
            ) {
                Text("ክፈት", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("ተው")
            }
        }
    )
}

@Composable
fun DeleteCaseConfirmDialog(
    legalCase: LegalCase,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgSurface,
        title = { Text("መዝገብ ይሰረዝ?", color = GoldLight) },
        text = {
            Text("«${legalCase.title}» እና የውይይት መዝገቦቹ እስከመጨረሻው ይሰረዛሉ።")
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = DangerRose, contentColor = Color.White)
            ) {
                Text("ሰርዝ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("ተው")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDialog(
    workspace: UserWorkspace?,
    userEmail: String?,
    onDismiss: () -> Unit,
    onSave: (courtName: String, model: GeminiModelOption) -> Unit,
    onSignOut: () -> Unit
) {
    var courtName by remember(workspace) {
        mutableStateOf(workspace?.courtName ?: "ፍርድ ቤት")
    }
    var selectedModel by remember(workspace) {
        mutableStateOf(GeminiModelOption.fromModelId(workspace?.preferredModel))
    }
    var modelDropdownExpanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = BgSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, BorderGlow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "የዘመናይ • Zemini ቅንብር",
                    style = MaterialTheme.typography.titleLarge,
                    color = GoldLight
                )

                if (!userEmail.isNullOrBlank()) {
                    Text(
                        text = "መለያ፡ $userEmail",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }

                OutlinedTextField(
                    value = courtName,
                    onValueChange = { courtName = it },
                    label = { Text("የፍርድ ቤት / የችሎት መለያ") },
                    placeholder = { Text("ለምሳሌ፡ የሐረሪ ከፍተኛ ፍርድ ቤት") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("court_name_input")
                )

                ExposedDropdownMenuBox(
                    expanded = modelDropdownExpanded,
                    onExpandedChange = { modelDropdownExpanded = !modelDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedModel.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("ሞዴል (Gemini AI Logic)") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelDropdownExpanded)
                        },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = modelDropdownExpanded,
                        onDismissRequest = { modelDropdownExpanded = false }
                    ) {
                        GeminiModelOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    selectedModel = option
                                    modelDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Text(
                    text = "Gemini AI በ Firebase AI Logic እና App Check በራስ-ሰር የተገናኘ ስለሆነ API Key ማስገባት አያስፈልግም።",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = onSignOut,
                        border = BorderStroke(1.dp, DangerRose.copy(alpha = 0.6f))
                    ) {
                        Text("ውጣ (Sign Out)", color = DangerRose)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text("ዝጋ")
                        }
                        Button(
                            onClick = { onSave(courtName, selectedModel) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldPrimary,
                                contentColor = Color(0xFF090D16)
                            ),
                            modifier = Modifier.testTag("save_settings_button")
                        ) {
                            Text("አስቀምጥ", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
