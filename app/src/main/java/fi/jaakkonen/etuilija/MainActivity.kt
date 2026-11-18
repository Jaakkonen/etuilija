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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.core.*
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.alpha
import fi.jaakkonen.etuilija.ui.theme.CardBrandColors
import fi.jaakkonen.etuilija.ui.theme.CardBrands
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
            brand = CardBrands.SBonus,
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
            brand = CardBrands.KPlussa,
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
            brand = CardBrands.LidlPlus,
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
                            containerColor = CardBrands.LidlPlus.accent,
                            contentColor = CardBrands.LidlPlus.onAccent
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                        Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                        Text(
                            stringResource(R.string.btn_show_qr),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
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
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { heading() }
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
                                contentDescription = stringResource(R.string.qr_content_description),
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(stringResource(R.string.qr_generate_failed), color = MaterialTheme.colorScheme.error)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        CardFormatter.formatDisplay(lidlNumber),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp
                        ),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { showLidlQrDialog = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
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
    // Gentle "breathing" halo around the status dot signals the HCE service is live.
    val pulse = rememberInfiniteTransition(label = "nfcPulse")
    val haloScale by pulse.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "haloScale"
    )
    val haloAlpha by pulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "haloAlpha"
    )

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(44.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(haloScale)
                        .alpha(haloAlpha)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.hce_active_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    stringResource(R.string.hce_active_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
    brand: CardBrandColors,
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
    val showEditor = isEditing || !hasValidCard

    // A number arriving from camera / gallery scan closes the editor automatically.
    LaunchedEffect(cardNumber) {
        if (cardNumber.isNotBlank()) isEditing = false
    }

    val cardShape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = cardShape,
                ambientColor = brand.gradientStart,
                spotColor = brand.gradientStart
            )
            .clip(cardShape)
            .background(Brush.linearGradient(listOf(brand.gradientStart, brand.gradientEnd)))
            // Subtle top sheen for a laminated-plastic look
            .background(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.10f),
                    0.45f to Color.Transparent
                )
            )
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header: Brand Title & contactless glyph
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        cardTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        cardSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                // Purely decorative: card state is announced by the status badge.
                Icon(
                    Icons.Default.Contactless,
                    contentDescription = null,
                    tint = brand.accent,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // EMV chip + status badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                EmvChip()
                Spacer(modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(12.dp))
                StatusBadge(configured = hasValidCard, accent = brand.accent)
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Body: crossfade + size morph between display mode and edit mode
            AnimatedContent(
                targetState = showEditor,
                transitionSpec = {
                    (fadeIn(tween(220, delayMillis = 90)) + slideInVertically(tween(260)) { it / 8 })
                        .togetherWith(fadeOut(tween(90)))
                        .using(SizeTransform(clip = false))
                },
                label = "cardBody"
            ) { editing ->
                if (!editing) {
                    CardDisplayBody(
                        cardNumber = cardNumber,
                        onEdit = { isEditing = true },
                        onDelete = onDelete,
                        extraAction = extraAction
                    )
                } else {
                    CardEditBody(
                        inputNumber = inputNumber,
                        onInputChange = { inputNumber = CardProvider.sanitize(it) },
                        isValid = isValid,
                        placeholder = placeholder,
                        brand = brand,
                        canCancel = hasValidCard,
                        onCancel = {
                            inputNumber = cardNumber
                            isEditing = false
                        },
                        onSave = {
                            onSave(inputNumber)
                            isEditing = false
                        },
                        onScanCamera = onScanCamera,
                        onScanGallery = onScanGallery
                    )
                }
            }
        }
    }
}

@Composable
private fun EmvChip() {
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(
                Brush.linearGradient(listOf(Color(0xFFF1D77A), CardBrands.ChipGold, Color(0xFFC9A230)))
            )
            .border(1.dp, CardBrands.ChipGoldEdge, RoundedCornerShape(7.dp))
    ) {
        // Contact pad grid
        Column(Modifier.fillMaxSize().padding(5.dp), verticalArrangement = Arrangement.SpaceEvenly) {
            repeat(2) {
                HorizontalDivider(thickness = 0.75.dp, color = CardBrands.ChipGoldEdge)
            }
        }
        VerticalDivider(
            thickness = 0.75.dp,
            color = CardBrands.ChipGoldEdge,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(vertical = 5.dp)
        )
    }
}

@Composable
private fun StatusBadge(configured: Boolean, accent: Color) {
    Surface(
        color = if (configured) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.16f),
        shape = CircleShape
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (configured) accent else Color.White.copy(alpha = 0.6f))
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(if (configured) R.string.status_configured else R.string.status_not_set),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = if (configured) accent else Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CardDisplayBody(
    cardNumber: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    extraAction: @Composable (() -> Unit)?
) {
    val numberDescription = stringResource(R.string.card_number_masked_cd, cardNumber.takeLast(4))
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            CardFormatter.maskCardNumber(cardNumber),
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.5.sp
            ),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { contentDescription = numberDescription }
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onEdit,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                shape = CircleShape,
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.action_edit), style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }

            OutlinedButton(
                onClick = onDelete,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CardBrands.DeleteTint),
                border = BorderStroke(1.dp, CardBrands.DeleteTint.copy(alpha = 0.55f)),
                shape = CircleShape,
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.action_delete), style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }

        extraAction?.invoke()
    }
}

@Composable
private fun CardEditBody(
    inputNumber: String,
    onInputChange: (String) -> Unit,
    isValid: Boolean,
    placeholder: String,
    brand: CardBrandColors,
    canCancel: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onScanCamera: () -> Unit,
    onScanGallery: () -> Unit
) {
    val showValidation = inputNumber.isNotEmpty()
    val validationColor = if (isValid) CardBrands.ValidTint else CardBrands.WarningTint

    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = inputNumber,
            onValueChange = onInputChange,
            label = { Text(stringResource(R.string.card_number_label)) },
            placeholder = { Text(placeholder, fontFamily = FontFamily.Monospace) },
            visualTransformation = CardNumberVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            ),
            trailingIcon = if (showValidation) {
                {
                    // Supporting text below carries the message; icon is decorative.
                    Icon(
                        if (isValid) Icons.Default.CheckCircle else Icons.Default.Info,
                        contentDescription = null,
                        tint = validationColor
                    )
                }
            } else null,
            supportingText = if (showValidation) {
                {
                    Text(
                        stringResource(if (isValid) R.string.validation_valid else R.string.validation_invalid),
                        color = validationColor
                    )
                }
            } else null,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = brand.accent,
                unfocusedBorderColor = Color.White.copy(alpha = 0.55f),
                focusedLabelColor = brand.accent,
                unfocusedLabelColor = Color.White.copy(alpha = 0.85f),
                focusedPlaceholderColor = Color.White.copy(alpha = 0.45f),
                unfocusedPlaceholderColor = Color.White.copy(alpha = 0.45f),
                cursorColor = brand.accent,
                focusedContainerColor = Color.Black.copy(alpha = 0.12f),
                unfocusedContainerColor = Color.Black.copy(alpha = 0.12f)
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Scanner buttons: Camera & Gallery
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScanButton(Icons.Default.PhotoCamera, stringResource(R.string.action_scan_camera), onScanCamera, Modifier.weight(1f))
            ScanButton(Icons.Default.Image, stringResource(R.string.action_scan_image), onScanGallery, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Save / Cancel row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (canCancel) {
                TextButton(
                    onClick = onCancel,
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
                ) {
                    Text(stringResource(R.string.action_cancel), style = MaterialTheme.typography.labelLarge)
                }
            }

            Button(
                onClick = onSave,
                enabled = inputNumber.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = brand.accent,
                    contentColor = brand.onAccent,
                    disabledContainerColor = Color.White.copy(alpha = 0.18f),
                    disabledContentColor = Color.White.copy(alpha = 0.6f)
                ),
                shape = CircleShape,
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.action_save), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ScanButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = Color.White.copy(alpha = 0.16f),
            contentColor = Color.White
        ),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
