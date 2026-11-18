package fi.jaakkonen.etuilija.ui

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.common.BitMatrix
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.qr.QrUtils

@Composable
fun LidlQrDialog(cardNumber: String, onDismiss: () -> Unit) {
    MaxBrightnessEffect()
    val matrix = remember(cardNumber) { QrUtils.encodeToBitMatrix(cardNumber) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 480.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.dialog_qr_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.dialog_close))
                    }
                }
                Text(
                    stringResource(R.string.dialog_qr_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))

                // Always black-on-white regardless of theme for maximum scanner contrast.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(Color.White, RoundedCornerShape(16.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (matrix != null) {
                        val description = stringResource(R.string.qr_content_description, cardNumber.takeLast(4))
                        QrCodeCanvas(
                            matrix,
                            Modifier
                                .fillMaxSize()
                                .semantics { contentDescription = description },
                        )
                    } else {
                        Text(
                            stringResource(R.string.qr_generate_failed),
                            color = Color(0xFFB3261E),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    CardFormatter.formatDisplay(cardNumber),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace, letterSpacing = 1.sp),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.dialog_close), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** Draws QR modules directly: crisp at any size and no per-pixel Bitmap work on the main thread. */
@Composable
private fun QrCodeCanvas(matrix: BitMatrix, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val cell = minOf(size.width / matrix.width, size.height / matrix.height)
        val origin = Offset((size.width - cell * matrix.width) / 2f, (size.height - cell * matrix.height) / 2f)
        // Slight overdraw avoids hairline gaps between adjacent modules from anti-aliasing.
        val moduleSize = Size(cell + 0.5f, cell + 0.5f)
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix[x, y]) {
                    drawRect(Color.Black, topLeft = Offset(origin.x + x * cell, origin.y + y * cell), size = moduleSize)
                }
            }
        }
    }
}

/** Boosts screen brightness and keeps the screen on while composed; restores both on dispose. */
@Composable
private fun MaxBrightnessEffect() {
    val window = (LocalContext.current as? Activity)?.window ?: return
    DisposableEffect(window) {
        val params = window.attributes
        val previous = params.screenBrightness
        params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        window.attributes = params
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window.attributes = window.attributes.also { it.screenBrightness = previous }
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}
