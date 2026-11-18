package fi.jaakkonen.etuilija

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.model.CardProvider
import fi.jaakkonen.etuilija.qr.QrUtils
import fi.jaakkonen.etuilija.ui.CardFormatter
import fi.jaakkonen.etuilija.ui.CardNumberVisualTransformation
import fi.jaakkonen.etuilija.ui.theme.EtuilijaTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_SHOW_LIDL_QR = "extra_show_lidl_qr"
    }

    private var initialShowLidlQr by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            EtuilijaTheme {
                Scaffold(
                    topBar = {
                        @OptIn(ExperimentalMaterial3Api::class)
                        TopAppBar(
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Nfc,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        stringResource(R.string.app_name),
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    }
                ) { innerPadding ->
                    MainScreen(
                        modifier = Modifier.padding(innerPadding),
                        initialOpenLidlQr = initialShowLidlQr,
                        onLidlQrClosed = { initialShowLidlQr = false }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_SHOW_LIDL_QR, false) == true) {
            initialShowLidlQr = true
        }
    }
}

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    initialOpenLidlQr: Boolean = false,
    onLidlQrClosed: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val repository = remember { LoyaltyCardRepository(context) }

    var sBonusNumber by remember { mutableStateOf(repository.getCardNumber(CardProvider.S_BONUS)) }
    var plussaNumber by remember { mutableStateOf(repository.getCardNumber(CardProvider.K_PLUSSA)) }
    var lidlNumber by remember { mutableStateOf(repository.getCardNumber(CardProvider.LIDL_PLUS)) }

    var showLidlQrDialog by remember { mutableStateOf(initialOpenLidlQr) }

    LaunchedEffect(initialOpenLidlQr) {
        if (initialOpenLidlQr) {
            showLidlQrDialog = true
        }
    }

    // Active provider being scanned via Camera or Gallery
    var targetScanningProvider by remember { mutableStateOf<CardProvider?>(null) }

    // Image Picker for scanning barcode/QR from gallery
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val provider = targetScanningProvider ?: return@rememberLauncherForActivityResult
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
                    repository.saveCardNumber(provider, clean)
                    when (provider) {
                        CardProvider.S_BONUS -> sBonusNumber = clean
                        CardProvider.K_PLUSSA -> plussaNumber = clean
                        CardProvider.LIDL_PLUS -> lidlNumber = clean
                    }
                    Toast.makeText(context, context.getString(R.string.toast_qr_scanned_image, clean), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, context.getString(R.string.toast_no_qr_in_image), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, context.getString(R.string.toast_image_error, e.message ?: ""), Toast.LENGTH_SHORT).show()
            }
        }
        targetScanningProvider = null
    }

    // Camera launcher for taking a photo of a barcode / QR
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        val provider = targetScanningProvider ?: return@rememberLauncherForActivityResult
        if (bitmap != null) {
            val result = QrUtils.decodeBarcodeFromBitmap(bitmap)
            if (result != null) {
                val clean = CardProvider.sanitize(result)
                repository.saveCardNumber(provider, clean)
                when (provider) {
                    CardProvider.S_BONUS -> sBonusNumber = clean
                    CardProvider.K_PLUSSA -> plussaNumber = clean
                    CardProvider.LIDL_PLUS -> lidlNumber = clean
                }
                Toast.makeText(context, context.getString(R.string.toast_qr_camera_scanned, clean), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, context.getString(R.string.toast_no_qr_camera), Toast.LENGTH_LONG).show()
            }
        }
        targetScanningProvider = null
    }

    fun startCameraScan(provider: CardProvider) {
        targetScanningProvider = provider
        takePictureLauncher.launch(null)
    }

    fun startGalleryScan(provider: CardProvider) {
        targetScanningProvider = provider
        imagePickerLauncher.launch("image/*")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Modern Material 3 Hero Status Card
        HeroNfcStatusCard()

        // 1. S-Etukortti Card
        LoyaltyWalletCard(
            provider = CardProvider.S_BONUS,
            cardNumber = sBonusNumber,
            cardTitle = stringResource(R.string.s_bonus_title),
            cardSubtitle = stringResource(R.string.s_bonus_subtitle),
            cardGradient = listOf(Color(0xFF095A31), Color(0xFF158349)),
            accentColor = Color(0xFF80D499),
            placeholder = stringResource(R.string.s_bonus_placeholder),
            onSave = {
                sBonusNumber = it
                repository.saveCardNumber(CardProvider.S_BONUS, it)
                Toast.makeText(context, context.getString(R.string.toast_card_saved, CardProvider.S_BONUS.displayName), Toast.LENGTH_SHORT).show()
            },
            onDelete = {
                sBonusNumber = ""
                repository.clearCardNumber(CardProvider.S_BONUS)
                Toast.makeText(context, context.getString(R.string.toast_card_deleted, CardProvider.S_BONUS.displayName), Toast.LENGTH_SHORT).show()
            },
            onScanCamera = { startCameraScan(CardProvider.S_BONUS) },
            onScanGallery = { startGalleryScan(CardProvider.S_BONUS) }
        )

        // 2. K-Plussa Card
        LoyaltyWalletCard(
            provider = CardProvider.K_PLUSSA,
            cardNumber = plussaNumber,
            cardTitle = stringResource(R.string.k_plussa_title),
            cardSubtitle = stringResource(R.string.k_plussa_subtitle),
            cardGradient = listOf(Color(0xFF002F6C), Color(0xFF0055B8)),
            accentColor = Color(0xFFFF7A00),
            placeholder = stringResource(R.string.k_plussa_placeholder),
            onSave = {
                plussaNumber = it
                repository.saveCardNumber(CardProvider.K_PLUSSA, it)
                Toast.makeText(context, context.getString(R.string.toast_card_saved, CardProvider.K_PLUSSA.displayName), Toast.LENGTH_SHORT).show()
            },
            onDelete = {
                plussaNumber = ""
                repository.clearCardNumber(CardProvider.K_PLUSSA)
                Toast.makeText(context, context.getString(R.string.toast_card_deleted, CardProvider.K_PLUSSA.displayName), Toast.LENGTH_SHORT).show()
            },
            onScanCamera = { startCameraScan(CardProvider.K_PLUSSA) },
            onScanGallery = { startGalleryScan(CardProvider.K_PLUSSA) }
        )

        // 3. Lidl Plus Card (with prominent QR action)
        LoyaltyWalletCard(
            provider = CardProvider.LIDL_PLUS,
            cardNumber = lidlNumber,
            cardTitle = stringResource(R.string.lidl_title),
            cardSubtitle = stringResource(R.string.lidl_subtitle),
            cardGradient = listOf(Color(0xFF003D7A), Color(0xFF0058A8)),
            accentColor = Color(0xFFFFD500),
            placeholder = stringResource(R.string.lidl_number_placeholder),
            onSave = {
                lidlNumber = it
                repository.saveCardNumber(CardProvider.LIDL_PLUS, it)
                Toast.makeText(context, context.getString(R.string.toast_card_saved, CardProvider.LIDL_PLUS.displayName), Toast.LENGTH_SHORT).show()
            },
            onDelete = {
                lidlNumber = ""
                repository.clearCardNumber(CardProvider.LIDL_PLUS)
                Toast.makeText(context, context.getString(R.string.toast_card_deleted, CardProvider.LIDL_PLUS.displayName), Toast.LENGTH_SHORT).show()
            },
            onScanCamera = { startCameraScan(CardProvider.LIDL_PLUS) },
            onScanGallery = { startGalleryScan(CardProvider.LIDL_PLUS) },
            extraAction = {
                if (lidlNumber.isNotBlank()) {
                    Button(
                        onClick = { showLidlQrDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFFD500),
                            contentColor = Color(0xFF002855)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.btn_show_qr),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(24.dp))
    }

    // Modal Dialog displaying generated QR code with automatic screen brightness boost
    if (showLidlQrDialog && lidlNumber.isNotBlank()) {
        DisposableEffect(Unit) {
            val window = activity?.window
            val prevBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window?.let {
                val params = it.attributes
                params.screenBrightness = 1.0f
                it.attributes = params
            }
            onDispose {
                window?.let {
                    val params = it.attributes
                    params.screenBrightness = prevBrightness
                    it.attributes = params
                }
                onLidlQrClosed()
            }
        }

        val qrBitmap = remember(lidlNumber) {
            QrUtils.generateQrBitmap(lidlNumber, 800)
        }

        Dialog(
            onDismissRequest = { showLidlQrDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .clip(RoundedCornerShape(28.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.dialog_qr_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { showLidlQrDialog = false }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.dialog_close))
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.dialog_qr_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // White box for ultra high-contrast QR display
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Lidl Plus QR Code",
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(stringResource(R.string.qr_generate_failed), color = Color.Red)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        CardFormatter.formatDisplay(lidlNumber),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp
                        ),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { showLidlQrDialog = false },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(stringResource(R.string.dialog_close), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun HeroNfcStatusCard() {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE8F5E9)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2E7D32))
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.hce_active_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    stringResource(R.string.hce_active_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
fun LoyaltyWalletCard(
    provider: CardProvider,
    cardNumber: String,
    cardTitle: String,
    cardSubtitle: String,
    cardGradient: List<Color>,
    accentColor: Color,
    placeholder: String,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
    onScanCamera: () -> Unit,
    onScanGallery: () -> Unit,
    extraAction: @Composable (() -> Unit)? = null
) {
    var isEditing by remember { mutableStateOf(cardNumber.isBlank()) }
    var inputNumber by remember(cardNumber) { mutableStateOf(cardNumber) }

    val hasValidCard = cardNumber.isNotBlank()
    val isValid = CardProvider.validate(provider, inputNumber)

    Card(
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(24.dp), ambientColor = cardGradient[0], spotColor = cardGradient[0])
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(cardGradient))
                .padding(20.dp)
        ) {
            // Header: Brand Title & NFC Indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        cardTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        cardSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                }

                // Contactless Icon & Status Badge
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Contactless,
                        contentDescription = "Contactless",
                        tint = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Middle: Smart Card Chip Visual
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Gold EMV Chip glyph
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFDEB841))
                        .border(1.dp, Color(0xFFC49A28), RoundedCornerShape(6.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .border(0.5.dp, Color(0x66000000))
                    )
                }

                // Active badge
                Surface(
                    color = if (hasValidCard) Color(0x33000000) else Color(0x22FFFFFF),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (hasValidCard) stringResource(R.string.status_configured) else stringResource(R.string.status_not_set),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (hasValidCard) accentColor else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Body: Display Mode vs Edit Mode
            AnimatedVisibility(
                visible = !isEditing && hasValidCard,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        CardFormatter.maskCardNumber(cardNumber),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 2.sp
                        ),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(
                            onClick = { isEditing = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_edit), fontSize = 13.sp)
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        OutlinedButton(
                            onClick = onDelete,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFFB4AB)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66FFB4AB)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_delete), fontSize = 13.sp)
                        }
                    }

                    extraAction?.invoke()
                }
            }

            AnimatedVisibility(
                visible = isEditing || !hasValidCard,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = inputNumber,
                        onValueChange = {
                            inputNumber = CardProvider.sanitize(it)
                        },
                        label = { Text(stringResource(R.string.card_number_label), color = Color.White) },
                        placeholder = { Text(placeholder, color = Color.White.copy(alpha = 0.4f)) },
                        visualTransformation = CardNumberVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        trailingIcon = {
                            if (inputNumber.isNotEmpty()) {
                                if (isValid) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = stringResource(R.string.validation_valid), tint = Color(0xFF69F0AE))
                                } else {
                                    Icon(Icons.Default.Info, contentDescription = stringResource(R.string.validation_invalid), tint = Color(0xFFFFD54F))
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                            cursorColor = accentColor
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Scanner buttons: Camera & Gallery
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onScanCamera,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.White.copy(alpha = 0.2f),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_scan_camera), fontSize = 12.sp)
                        }

                        FilledTonalButton(
                            onClick = onScanGallery,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.White.copy(alpha = 0.2f),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_scan_image), fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Save / Cancel row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (hasValidCard) {
                            TextButton(
                                onClick = {
                                    inputNumber = cardNumber
                                    isEditing = false
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.8f))
                            ) {
                                Text(stringResource(R.string.action_cancel))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        Button(
                            onClick = {
                                onSave(inputNumber)
                                isEditing = false
                            },
                            enabled = inputNumber.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color(0xFF1E1E1E)
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(stringResource(R.string.action_save), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
