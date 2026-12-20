package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OrangeWarm

@Composable
fun InteractiveWorldMap(
    selectedCountryCode: String?,
    modifier: Modifier = Modifier,
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    val eastAfricaFocused = selectedCountryCode in listOf("TZ", "KE", "UG")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(215.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(ObsidianCard)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            val w = size.width
            val h = size.height
            val baseLand = Color(0xFF28342D)

            val focusX = if (eastAfricaFocused || zoom > 1.15f) w * 0.56f else w * 0.5f
            val focusY = if (eastAfricaFocused || zoom > 1.15f) h * 0.58f else h * 0.5f

            translate(left = w * 0.5f - focusX * zoom, top = h * 0.5f - focusY * zoom) {
                scale(scale = zoom, pivot = Offset.Zero) {
                    // North America
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.05f, h * 0.18f)
                            lineTo(w * 0.28f, h * 0.12f)
                            lineTo(w * 0.30f, h * 0.30f)
                            lineTo(w * 0.21f, h * 0.44f)
                            lineTo(w * 0.14f, h * 0.40f)
                            lineTo(w * 0.06f, h * 0.28f)
                            close()
                        },
                        color = if (selectedCountryCode == "INTL") CyanTelemetry.copy(alpha = 0.7f) else baseLand,
                    )
                    // South America
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.22f, h * 0.49f)
                            lineTo(w * 0.31f, h * 0.55f)
                            lineTo(w * 0.28f, h * 0.86f)
                            lineTo(w * 0.22f, h * 0.82f)
                            lineTo(w * 0.19f, h * 0.56f)
                            close()
                        },
                        color = if (selectedCountryCode == "INTL") CyanTelemetry.copy(alpha = 0.55f) else baseLand,
                    )
                    // Europe
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.44f, h * 0.16f)
                            lineTo(w * 0.59f, h * 0.14f)
                            lineTo(w * 0.58f, h * 0.31f)
                            lineTo(w * 0.45f, h * 0.32f)
                            close()
                        },
                        color = if (selectedCountryCode == "INTL") CyanTelemetry.copy(alpha = 0.75f) else baseLand,
                    )
                    // Africa continent
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.43f, h * 0.35f)
                            lineTo(w * 0.58f, h * 0.34f)
                            lineTo(w * 0.64f, h * 0.48f)
                            lineTo(w * 0.57f, h * 0.80f)
                            lineTo(w * 0.49f, h * 0.78f)
                            lineTo(w * 0.44f, h * 0.56f)
                            lineTo(w * 0.40f, h * 0.46f)
                            close()
                        },
                        color = if (selectedCountryCode == "AF") OrangeWarm.copy(alpha = 0.7f) else Color(0xFF33473C),
                    )
                    // Asia
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.60f, h * 0.13f)
                            lineTo(w * 0.90f, h * 0.17f)
                            lineTo(w * 0.86f, h * 0.46f)
                            lineTo(w * 0.72f, h * 0.50f)
                            lineTo(w * 0.60f, h * 0.36f)
                            close()
                        },
                        color = if (selectedCountryCode == "INTL") CyanTelemetry.copy(alpha = 0.6f) else baseLand,
                    )
                    // Australia
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.78f, h * 0.66f)
                            lineTo(w * 0.91f, h * 0.67f)
                            lineTo(w * 0.90f, h * 0.82f)
                            lineTo(w * 0.79f, h * 0.80f)
                            close()
                        },
                        color = baseLand,
                    )

                    // Priority East Africa markers: Uganda, Kenya, Tanzania
                    val ug = Offset(w * 0.555f, h * 0.525f)
                    val ke = Offset(w * 0.585f, h * 0.54f)
                    val tz = Offset(w * 0.575f, h * 0.605f)

                    drawCircle(NelyticsEmerald.copy(alpha = if (selectedCountryCode == "UG") 0.45f else 0.25f), radius = 12f, center = ug)
                    drawCircle(NelyticsEmerald, radius = 5f, center = ug)

                    drawCircle(NelyticsGold.copy(alpha = if (selectedCountryCode == "KE") 0.5f else 0.25f), radius = 13f, center = ke)
                    drawCircle(NelyticsGold, radius = 5.5f, center = ke)

                    drawCircle(NelyticsEmerald.copy(alpha = if (selectedCountryCode == "TZ" || selectedCountryCode == null) 0.55f else 0.3f), radius = 18f, center = tz)
                    drawCircle(Color(0xFF2AF568), radius = 7f, center = tz)
                }
            }
        }

        // Map legend pill
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(50))
                .background(ObsidianElevated.copy(alpha = 0.92f))
                .border(1.dp, ObsidianBorder, RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendDot("TZ/UG", NelyticsEmerald)
            LegendDot("KE", NelyticsGold)
            LegendDot("Africa", OrangeWarm)
            LegendDot("Intl", CyanTelemetry)
        }

        // Zoom controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianElevated.copy(alpha = 0.92f))
                .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp)),
        ) {
            IconButton(onClick = { zoom = (zoom + 0.35f).coerceAtMost(2.4f) }) {
                Icon(Icons.Rounded.Add, contentDescription = "Zoom in map", tint = InkPrimary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { zoom = (zoom - 0.35f).coerceAtLeast(1f) }) {
                Icon(Icons.Rounded.Remove, contentDescription = "Zoom out map", tint = InkPrimary, modifier = Modifier.size(18.dp))
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(50))
                .background(ObsidianElevated.copy(alpha = 0.9f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = when (selectedCountryCode) {
                    "TZ" -> "Focus: Tanzania"
                    "KE" -> "Focus: Kenya"
                    "UG" -> "Focus: Uganda"
                    "AF" -> "Focus: Other Africa"
                    "INTL" -> "Focus: International"
                    else -> "Priority: East Africa"
                },
                style = MaterialTheme.typography.labelSmall,
                color = NelyticsEmerald,
            )
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
    }
}
