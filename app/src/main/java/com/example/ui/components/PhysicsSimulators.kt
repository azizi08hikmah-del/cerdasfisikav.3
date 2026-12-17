package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MarigoldAmber
import com.example.ui.theme.SuccessGreen
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun VernierCaliperSimWidget(modifier: Modifier = Modifier) {
    var readingMm by remember { mutableFloatStateOf(23.4f) }
    val suCm = (readingMm.toInt() / 10f)
    val noniusDigit = ((readingMm * 10).roundToInt() % 10)
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    InteractiveCardContainer(
        title = "Simulasi Jangka Sorong (Ketelitian 0,1 mm)",
        subtitle = "Geser rahang pengukur untuk melihat bacaan Skala Utama dan Skala Nonius.",
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
        ) {
            val scaleLeft = 24f
            val scaleWidth = size.width - 48f
            val mainY = size.height * 0.42f
            drawLine(primary, Offset(scaleLeft, mainY), Offset(scaleLeft + scaleWidth, mainY), 5f)
            for (i in 0..40) {
                val x = scaleLeft + (i / 40f) * scaleWidth
                val tickH = if (i % 10 == 0) 24f else if (i % 5 == 0) 17f else 11f
                drawLine(primary, Offset(x, mainY), Offset(x, mainY - tickH), 2.5f)
            }
            val sliderX = scaleLeft + (readingMm / 40f) * scaleWidth
            drawRoundRect(
                color = secondary.copy(alpha = 0.25f),
                topLeft = Offset(sliderX, mainY + 4f),
                size = Size(scaleWidth * 0.22f, 38f),
                cornerRadius = CornerRadius(8f, 8f)
            )
            drawLine(secondary, Offset(sliderX, mainY), Offset(sliderX, mainY + 42f), 5f)
        }

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "SU = ${"%.1f".format(suCm)} cm  |  SN = $noniusDigit × 0,01 cm  →  Total = ${"%.2f".format(readingMm / 10f)} cm",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(12.dp)
            )
        }
        Slider(value = readingMm, onValueChange = { readingMm = it }, valueRange = 5f..35f)
    }
}

@Composable
fun KinematicsGlbbSimWidget(modifier: Modifier = Modifier) {
    var v0 by remember { mutableFloatStateOf(4f) }
    var accel by remember { mutableFloatStateOf(2f) }
    val time = 5f
    val vt = v0 + accel * time
    val distance = v0 * time + 0.5f * accel * time * time
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    InteractiveCardContainer(
        title = "Grafik Kecepatan-Waktu (GLBB, t = 5 s)",
        subtitle = "Atur kecepatan awal (v₀) dan percepatan (a) untuk melihat perubahan grafik v–t dan jarak tempuh.",
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .padding(16.dp)
        ) {
            val baseY = size.height
            val maxV = 35f
            val yStart = baseY - (v0 / maxV) * size.height
            val yEnd = baseY - (vt.coerceAtMost(maxV) / maxV) * size.height

            val areaPath = Path().apply {
                moveTo(0f, baseY)
                lineTo(0f, yStart)
                lineTo(size.width, yEnd)
                lineTo(size.width, baseY)
                close()
            }
            drawPath(areaPath, color = primary.copy(alpha = 0.18f))
            drawLine(primary, Offset(0f, baseY), Offset(size.width, baseY), 4f)
            drawLine(primary, Offset(0f, 0f), Offset(0f, baseY), 4f)
            drawLine(secondary, Offset(0f, yStart), Offset(size.width, yEnd), 7f)
        }

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "vₜ = ${"%.1f".format(vt)} m/s  |  Jarak (Luas grafik) s = ${"%.1f".format(distance)} m",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(12.dp)
            )
        }
        Text("Kecepatan Awal v₀ = ${v0.roundToInt()} m/s", style = MaterialTheme.typography.labelLarge)
        Slider(value = v0, onValueChange = { v0 = it }, valueRange = 0f..15f)
        Text("Percepatan a = ${accel.roundToInt()} m/s²", style = MaterialTheme.typography.labelLarge)
        Slider(value = accel, onValueChange = { accel = it }, valueRange = 0f..5f)
    }
}

@Composable
fun NewtonForceSimulatorWidget(modifier: Modifier = Modifier) {
    var force by remember { mutableFloatStateOf(24f) }
    var mass by remember { mutableFloatStateOf(4f) }
    val accel = force / mass
    val progress by animateFloatAsState(
        targetValue = (accel / 15f).coerceIn(0.1f, 1f),
        animationSpec = spring(),
        label = "cart_pos"
    )
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    InteractiveCardContainer(
        title = "Simulator Hukum II Newton (a = F / m)",
        subtitle = "Ubah gaya dorong (F) dan massa benda (m) untuk mengamati percepatan gerak.",
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
        ) {
            val groundY = size.height * 0.78f
            drawLine(primary.copy(alpha = 0.4f), Offset(16f, groundY), Offset(size.width - 16f, groundY), 4f)
            val cartW = 60f + mass * 4f
            val cartH = 42f
            val cartX = 30f + (size.width - cartW - 70f) * progress
            drawRoundRect(
                color = primary,
                topLeft = Offset(cartX, groundY - cartH),
                size = Size(cartW, cartH),
                cornerRadius = CornerRadius(12f, 12f)
            )
            val arrowLen = 20f + force * 1.3f
            val arrowY = groundY - cartH / 2f
            drawLine(secondary, Offset(cartX + cartW, arrowY), Offset(cartX + cartW + arrowLen, arrowY), 7f)
        }

        Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "a = ${force.roundToInt()} N ÷ ${mass.roundToInt()} kg = ${"%.2f".format(accel)} m/s²",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(12.dp)
            )
        }
        Text("Gaya (F) = ${force.roundToInt()} N", style = MaterialTheme.typography.labelLarge)
        Slider(value = force, onValueChange = { force = it }, valueRange = 10f..60f)
        Text("Massa (m) = ${mass.roundToInt()} kg", style = MaterialTheme.typography.labelLarge)
        Slider(value = mass, onValueChange = { mass = it }, valueRange = 2f..12f)
    }
}

@Composable
fun HydrostaticPressureSimWidget(modifier: Modifier = Modifier) {
    var depth by remember { mutableFloatStateOf(4f) }
    var fluidIdx by remember { mutableIntStateOf(0) }
    val fluids = listOf("Air (1000)" to 1000, "Minyak (800)" to 800, "Air Laut (1030)" to 1030)
    val rho = fluids[fluidIdx].second
    val pressure = rho * 10 * depth
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    InteractiveCardContainer(
        title = "Simulator Tekanan Hidrostatis (P = ρ·g·h)",
        subtitle = "Ubah jenis fluida dan kedalaman sensor untuk melihat perubahan tekanan zat cair.",
        modifier = modifier
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            fluids.forEachIndexed { idx, (label, _) ->
                FilterChip(
                    selected = fluidIdx == idx,
                    onClick = { fluidIdx = idx },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(primary.copy(alpha = 0.12f))
        ) {
            val sensorY = 18f + (depth / 10f) * (size.height - 36f)
            drawLine(primary, Offset(0f, 16f), Offset(size.width, 16f), 4f)
            drawLine(secondary, Offset(size.width / 2f, 16f), Offset(size.width / 2f, sensorY), 3f)
            drawCircle(secondary, radius = 14f, center = Offset(size.width / 2f, sensorY))
        }
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "h = ${"%.1f".format(depth)} m  |  P_h = ${pressure.roundToInt()} Pa (${"%.1f".format(pressure / 1000f)} kPa)",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(12.dp)
            )
        }
        Slider(value = depth, onValueChange = { depth = it }, valueRange = 1f..10f)
    }
}

@Composable
fun WaveOscillationSimWidget(modifier: Modifier = Modifier) {
    var wavelength by remember { mutableFloatStateOf(2f) }
    var freq by remember { mutableFloatStateOf(4f) }
    val speed = wavelength * freq
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    InteractiveCardContainer(
        title = "Visualizer Gelombang Transversal (v = λ × f)",
        subtitle = "Ubah panjang gelombang (λ) dan frekuensi (f) untuk melihat profil gelombang dan cepat rambat.",
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            val midY = size.height / 2f
            drawLine(primary.copy(alpha = 0.35f), Offset(0f, midY), Offset(size.width, midY), 3f)
            val path = Path()
            val cycles = (6f / wavelength).coerceIn(1.5f, 8f)
            val amp = size.height * 0.34f
            for (px in 0..size.width.toInt() step 4) {
                val t = px / size.width
                val y = midY - sin(t * cycles * 2.0 * PI).toFloat() * amp
                if (px == 0) path.moveTo(px.toFloat(), y) else path.lineTo(px.toFloat(), y)
            }
            drawPath(path, color = secondary, style = Stroke(width = 6f))
        }
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "λ = ${"%.1f".format(wavelength)} m  |  f = ${"%.1f".format(freq)} Hz  →  v = ${"%.1f".format(speed)} m/s",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(12.dp)
            )
        }
        Text("Panjang Gelombang (λ) = ${"%.1f".format(wavelength)} m", style = MaterialTheme.typography.labelLarge)
        Slider(value = wavelength, onValueChange = { wavelength = it }, valueRange = 1f..5f)
        Text("Frekuensi (f) = ${"%.1f".format(freq)} Hz", style = MaterialTheme.typography.labelLarge)
        Slider(value = freq, onValueChange = { freq = it }, valueRange = 1f..10f)
    }
}

@Composable
fun ElectricCircuitWidget(modifier: Modifier = Modifier) {
    var isParallel by remember { mutableStateOf(false) }
    var switchClosed by remember { mutableStateOf(true) }
    val voltage = 12
    val rTotal = if (isParallel) 3 else 12
    val current = if (switchClosed) voltage.toFloat() / rTotal else 0f
    val primary = MaterialTheme.colorScheme.primary

    InteractiveCardContainer(
        title = "Laboratorium Rangkaian Seri vs Paralel",
        subtitle = "Ubah jenis rangkaian dan sakelar (V = 12 V, R₁ = R₂ = 6 Ω) untuk melihat nyala lampu & arus.",
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !isParallel,
                onClick = { isParallel = false },
                label = { Text("Rangkaian Seri") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = isParallel,
                onClick = { isParallel = true },
                label = { Text("Rangkaian Paralel") },
                modifier = Modifier.weight(1f)
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
        ) {
            val left = size.width * 0.16f
            val right = size.width * 0.84f
            val top = size.height * 0.25f
            val bottom = size.height * 0.78f
            val bulbColor = if (!switchClosed) Color.Gray else if (isParallel) MarigoldAmber else MarigoldAmber.copy(alpha = 0.65f)

            drawRect(
                color = primary,
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                style = Stroke(width = 6f)
            )
            if (isParallel) {
                val midY = (top + bottom) / 2f
                drawLine(primary, Offset(left, midY), Offset(right, midY), strokeWidth = 6f)
                drawCircle(bulbColor, radius = 16f, center = Offset(size.width * 0.5f, top))
                drawCircle(bulbColor, radius = 16f, center = Offset(size.width * 0.5f, midY))
            } else {
                drawCircle(bulbColor, radius = 16f, center = Offset(size.width * 0.38f, top))
                drawCircle(bulbColor, radius = 16f, center = Offset(size.width * 0.62f, top))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = if (switchClosed) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = if (switchClosed) "Sakelar Tertutup (Menyala)" else "Sakelar Terbuka (Padam)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Switch(checked = switchClosed, onCheckedChange = { switchClosed = it })
        }

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "R_total = $rTotal Ω  |  Kuat Arus (I) = ${"%.1f".format(current)} A",
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
internal fun InteractiveCardContainer(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}
