package fi.jaakkonen.etuilija.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fi.jaakkonen.etuilija.R

const val REPO_URL = "https://github.com/Jaakkonen/etuilija"

private const val APACHE_2_0 = "Apache License 2.0"
private const val APACHE_2_0_URL = "https://www.apache.org/licenses/LICENSE-2.0"

/**
 * Third-party code shipped in the APK, grouped by project. Keep in sync with the release runtime
 * classpath: `./gradlew :app:dependencies --configuration releaseRuntimeClasspath`.
 */
private data class OssComponent(val name: String, val modules: String, val license: String, val licenseUrl: String)

private val OSS_COMPONENTS = listOf(
    OssComponent("AndroidX & Jetpack Compose", "androidx.*", APACHE_2_0, APACHE_2_0_URL),
    OssComponent("Kotlin Standard Library", "org.jetbrains.kotlin:kotlin-stdlib", APACHE_2_0, APACHE_2_0_URL),
    OssComponent("kotlinx.coroutines", "org.jetbrains.kotlinx:kotlinx-coroutines-*", APACHE_2_0, APACHE_2_0_URL),
    OssComponent("JetBrains Java Annotations", "org.jetbrains:annotations", APACHE_2_0, APACHE_2_0_URL),
    OssComponent("ZXing", "com.google.zxing:core", APACHE_2_0, APACHE_2_0_URL),
    OssComponent("Guava ListenableFuture", "com.google.guava:listenablefuture", APACHE_2_0, APACHE_2_0_URL),
    OssComponent("javax.inject", "javax.inject:javax.inject", APACHE_2_0, APACHE_2_0_URL),
    OssComponent("Firebase Components & Encoders", "com.google.firebase:firebase-components, firebase-encoders*", APACHE_2_0, APACHE_2_0_URL),
    OssComponent("Google Data Transport", "com.google.android.datatransport:transport-*", APACHE_2_0, APACHE_2_0_URL),
    OssComponent(
        "Google Play services",
        "com.google.android.gms:play-services-base, -basement, -tasks; com.google.android.odml:image",
        "Android Software Development Kit License",
        "https://developer.android.com/studio/terms",
    ),
    OssComponent(
        "ML Kit Text Recognition",
        "com.google.mlkit:*, com.google.android.gms:play-services-mlkit-text-recognition*",
        "ML Kit Terms of Service",
        "https://developers.google.com/ml-kit/terms",
    ),
)

private fun Context.versionName(): String = try {
    packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
} catch (_: PackageManager.NameNotFoundException) {
    ""
}

@Composable
fun AboutDialog(onDismiss: () -> Unit, onShowLicenses: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val version = remember { context.versionName() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.about_version, version))
                Text(
                    stringResource(R.string.about_copyright) + "\n" + stringResource(R.string.about_license),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = REPO_URL.removePrefix("https://"),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { runCatching { uriHandler.openUri(REPO_URL) } },
                )
                TextButton(onClick = onShowLicenses, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.about_licenses))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

/** Full-screen page shown in place of the wallet (a Dialog window would not get the system bar insets). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OssLicensesScreen(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val apacheText = remember {
        context.resources.openRawResource(R.raw.apache_license_2_0).bufferedReader().use { it.readText() }
    }

    BackHandler(onBack = onDismiss)
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.about_licenses)) },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(OSS_COMPONENTS, key = { it.name }) { component ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(component.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        component.modules,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        component.license,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { runCatching { uriHandler.openUri(component.licenseUrl) } },
                    )
                }
            }
            item(key = "apache_text") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider()
                    Text(APACHE_2_0, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(apacheText, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
