package fi.jaakkonen.etuilija

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.model.CardProvider
import fi.jaakkonen.etuilija.qr.QrUtils
import fi.jaakkonen.etuilija.ui.theme.EtuilijaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EtuilijaTheme {
                Scaffold(
                    topBar = {
                        @OptIn(ExperimentalMaterial3Api::class)
                        TopAppBar(
                            title = {
                                Text(
                                    stringResource(R.string.app_name),
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            )
                        )
                    }
                ) { innerPadding ->
                    MainScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun MainScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repository = remember { LoyaltyCardRepository(context) }

    var sBonusNumber by remember { mutableStateOf(repository.getCardNumber(CardProvider.S_BONUS)) }
    var plussaNumber by remember { mutableStateOf(repository.getCardNumber(CardProvider.K_PLUSSA)) }
    var lidlNumber by remember { mutableStateOf(repository.getCardNumber(CardProvider.LIDL_PLUS)) }

    var showLidlQrDialog by remember { mutableStateOf(false) }

    // Image Picker for scanning Lidl QR code from gallery / picture
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val bitmap: Bitmap = if (Build.VERSION.SDK_INT < 28) {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                } else {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.isMutableRequired = true
                    }
                }
                val result = QrUtils.decodeBarcodeFromBitmap(bitmap)
                if (result != null) {
                    val clean = CardProvider.sanitize(result)
                    lidlNumber = clean
                    repository.saveCardNumber(CardProvider.LIDL_PLUS, clean)
                    Toast.makeText(context, context.getString(R.string.toast_qr_scanned_image), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, context.getString(R.string.toast_no_qr_in_image), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, context.getString(R.string.toast_image_error, e.message ?: ""), Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Camera launcher for taking a photo of a barcode / QR
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            val result = QrUtils.decodeBarcodeFromBitmap(bitmap)
            if (result != null) {
                val clean = CardProvider.sanitize(result)
                lidlNumber = clean
                repository.saveCardNumber(CardProvider.LIDL_PLUS, clean)
                Toast.makeText(context, context.getString(R.string.toast_qr_camera_scanned, clean), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, context.getString(R.string.toast_no_qr_camera), Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Status Card explaining passive background NFC
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Nfc,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        stringResource(R.string.hce_active_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.hce_active_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // 1. S-Etukortti Card
        LoyaltyCardItem(
            title = stringResource(R.string.s_bonus_title),
            subtitle = stringResource(R.string.s_bonus_subtitle),
            icon = Icons.Default.CreditCard,
            value = sBonusNumber,
            placeholder = stringResource(R.string.s_bonus_placeholder),
            onValueChange = {
                sBonusNumber = it
                repository.saveCardNumber(CardProvider.S_BONUS, it)
            }
        )

        // 2. K-Plussa Card
        LoyaltyCardItem(
            title = stringResource(R.string.k_plussa_title),
            subtitle = stringResource(R.string.k_plussa_subtitle),
            icon = Icons.Default.Loyalty,
            value = plussaNumber,
            placeholder = stringResource(R.string.k_plussa_placeholder),
            onValueChange = {
                plussaNumber = it
                repository.saveCardNumber(CardProvider.K_PLUSSA, it)
            }
        )

        // 3. Lidl Plus Card (QR Code support)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.QrCode2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            stringResource(R.string.lidl_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            stringResource(R.string.lidl_subtitle),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = lidlNumber,
                    onValueChange = {
                        lidlNumber = it
                        repository.saveCardNumber(CardProvider.LIDL_PLUS, it)
                    },
                    label = { Text(stringResource(R.string.lidl_number_label)) },
                    placeholder = { Text(stringResource(R.string.lidl_number_placeholder)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { takePictureLauncher.launch(null) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_camera), style = MaterialTheme.typography.labelMedium)
                    }

                    FilledTonalButton(
                        onClick = { imagePickerLauncher.launch("image/*") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_gallery), style = MaterialTheme.typography.labelMedium)
                    }

                    if (lidlNumber.isNotBlank()) {
                        Button(
                            onClick = { showLidlQrDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.btn_show_qr), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }

    // Modal Dialog displaying generated QR code
    if (showLidlQrDialog && lidlNumber.isNotBlank()) {
        val qrBitmap = remember(lidlNumber) {
            QrUtils.generateQrBitmap(lidlNumber, 600)
        }

        AlertDialog(
            onDismissRequest = { showLidlQrDialog = false },
            confirmButton = {
                TextButton(onClick = { showLidlQrDialog = false }) {
                    Text(stringResource(R.string.dialog_close))
                }
            },
            title = {
                Text(
                    stringResource(R.string.dialog_qr_title),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (qrBitmap != null) {
                        Box(
                            modifier = Modifier
                                .padding(8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(androidx.compose.ui.graphics.Color.White)
                                .padding(12.dp)
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Lidl Plus QR Code",
                                modifier = Modifier.size(240.dp)
                            )
                        }
                    } else {
                        Text(stringResource(R.string.qr_generate_failed))
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        lidlNumber,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }
}

@Composable
fun LoyaltyCardItem(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(stringResource(R.string.card_number_label)) },
                placeholder = { Text(placeholder) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
    }
}
