package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AttachedImage
import com.example.ui.theme.BgElevated
import com.example.ui.theme.BgHeader
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.CyanLight
import com.example.ui.theme.DangerRose
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldSurface
import com.example.ui.theme.TextMuted

@Composable
fun ZeminiPrismLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF0B132B), Color(0xFF1E293B))
            ),
            cornerRadius = CornerRadius(w * 0.23f, h * 0.23f)
        )
        drawRoundRect(
            color = GoldPrimary.copy(alpha = 0.45f),
            cornerRadius = CornerRadius(w * 0.23f, h * 0.23f),
            style = Stroke(width = w * 0.025f)
        )

        val outerDiamond = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.88f, h * 0.50f)
            lineTo(w * 0.50f, h * 0.92f)
            lineTo(w * 0.12f, h * 0.50f)
            close()
        }
        drawPath(
            path = outerDiamond,
            brush = Brush.linearGradient(listOf(CyanAccent, CyanLight)),
            style = Stroke(width = w * 0.022f),
            alpha = 0.82f
        )

        val innerDiamond = Path().apply {
            moveTo(w * 0.50f, h * 0.18f)
            lineTo(w * 0.78f, h * 0.50f)
            lineTo(w * 0.50f, h * 0.82f)
            lineTo(w * 0.22f, h * 0.50f)
            close()
        }
        drawPath(
            path = innerDiamond,
            brush = Brush.linearGradient(listOf(GoldLight, GoldPrimary, GoldDark)),
            style = Stroke(width = w * 0.018f),
            alpha = 0.90f
        )

        val zPath = Path().apply {
            moveTo(w * 0.32f, h * 0.33f)
            lineTo(w * 0.68f, h * 0.33f)
            lineTo(w * 0.35f, h * 0.67f)
            lineTo(w * 0.68f, h * 0.67f)
        }
        drawPath(
            path = zPath,
            brush = Brush.linearGradient(listOf(GoldLight, GoldPrimary, GoldDark)),
            style = Stroke(
                width = w * 0.068f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        drawCircle(color = CyanLight, radius = w * 0.036f, center = Offset(w * 0.50f, h * 0.08f))
        drawCircle(color = GoldPrimary, radius = w * 0.036f, center = Offset(w * 0.50f, h * 0.92f))
        drawCircle(color = GoldPrimary, radius = w * 0.03f, center = Offset(w * 0.12f, h * 0.50f))
        drawCircle(color = CyanLight, radius = w * 0.03f, center = Offset(w * 0.88f, h * 0.50f))
    }
}

@Composable
fun ZeminiTopBar(
    activeCaseBanner: String,
    showDrawerButton: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = BgHeader,
        tonalElevation = 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    ZeminiPrismLogo(modifier = Modifier.size(38.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ዘመናይ • Zemini",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                brush = Brush.horizontalGradient(
                                    listOf(GoldLight, GoldPrimary, CyanAccent)
                                )
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeCaseBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (showDrawerButton) {
                        OutlinedButton(
                            onClick = onOpenDrawer,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, BorderSubtle),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("toggle_cases_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = "መዛግብት",
                                modifier = Modifier.size(16.dp),
                                tint = GoldLight
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("መዛግብት", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("open_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "ቅንብር",
                            modifier = Modifier.size(16.dp),
                            tint = CyanLight
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ቅንብር",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanLight
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BorderSubtle)
                    .padding(top = 1.dp)
            )
        }
    }
}

@Composable
fun ZeminiNoticeBanner(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = GoldSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BorderGlow),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = GoldLight,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
    }
}

@Composable
fun AttachmentStrip(
    images: List<AttachedImage>,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (images.isEmpty()) return
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .background(BgElevated.copy(alpha = 0.7f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(images) { idx, item ->
            Box(modifier = Modifier.size(58.dp)) {
                Image(
                    bitmap = item.bitmap.asImageBitmap(),
                    contentDescription = "የተያያዘ ፎቶ ${idx + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, GoldPrimary, RoundedCornerShape(8.dp))
                )
                IconButton(
                    onClick = { onRemove(idx) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(22.dp)
                        .background(DangerRose, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "ፎቶ አስወግድ",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}
