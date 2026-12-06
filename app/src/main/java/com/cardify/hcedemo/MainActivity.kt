package com.cardify.hcedemo

import android.content.Intent
import android.net.Uri
import android.nfc.NfcAdapter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class DeepLinkProfile(
    val fullUri: String,
    val profileId: String
)

enum class NfcHardwareStatus(val label: String) {
    ENABLED("NFC Supported & Enabled"),
    DISABLED("NFC Supported (Disabled in Settings)"),
    NOT_SUPPORTED("NFC Not Supported on Device")
}

class MainActivity : ComponentActivity() {

    private var incomingDeepLink by mutableStateOf<DeepLinkProfile?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CardifyHceScreen(
                        incomingDeepLink = incomingDeepLink,
                        onDismissDeepLink = { incomingDeepLink = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    internal fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val data: Uri? = intent.data
            if (data != null && data.host == "cardify.app") {
                val segments = data.pathSegments
                val profileId = if (segments.size >= 2 && segments[0] == "u") {
                    segments[1]
                } else {
                    data.lastPathSegment ?: "unknown"
                }
                incomingDeepLink = DeepLinkProfile(
                    fullUri = data.toString(),
                    profileId = profileId
                )
            }
        }
    }
}

@Composable
fun CardifyHceScreen(
    incomingDeepLink: DeepLinkProfile?,
    onDismissDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { CardifyPrefs(context) }

    var selectedMode by remember { mutableStateOf(prefs.getMode()) }
    var urlInput by remember { mutableStateOf(prefs.getUrl()) }
    var vCardInput by remember { mutableStateOf(prefs.getVCardProfile()) }
    var activePayloadPreview by remember { mutableStateOf(prefs.getActivePayload()) }
    var activeModePreview by remember { mutableStateOf(prefs.getMode()) }

    val nfcStatus = remember {
        val adapter = NfcAdapter.getDefaultAdapter(context)
        when {
            adapter == null -> NfcHardwareStatus.NOT_SUPPORTED
            adapter.isEnabled -> NfcHardwareStatus.ENABLED
            else -> NfcHardwareStatus.DISABLED
        }
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Cardify NFC HCE",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = when (nfcStatus) {
                        NfcHardwareStatus.ENABLED -> MaterialTheme.colorScheme.primaryContainer
                        NfcHardwareStatus.DISABLED -> MaterialTheme.colorScheme.tertiaryContainer
                        NfcHardwareStatus.NOT_SUPPORTED -> MaterialTheme.colorScheme.errorContainer
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = nfcStatus.label,
                    modifier = Modifier
                        .padding(12.dp)
                        .testTag("nfc_status_text"),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }

            if (incomingDeepLink != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deep_link_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Incoming Profile Tap",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Profile ID: ${incomingDeepLink.profileId}",
                            modifier = Modifier.testTag("deep_link_profile_id"),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = incomingDeepLink.fullUri,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(onClick = onDismissDeepLink) {
                            Text("Dismiss")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedMode == NfcMode.URL,
                    onClick = { selectedMode = NfcMode.URL },
                    label = { Text("Mode A: Smart URL") },
                    modifier = Modifier.testTag("mode_url_chip")
                )
                FilterChip(
                    selected = selectedMode == NfcMode.VCARD,
                    onClick = { selectedMode = NfcMode.VCARD },
                    label = { Text("Mode B: Static vCard") },
                    modifier = Modifier.testTag("mode_vcard_chip")
                )
            }

            if (selectedMode == NfcMode.URL) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Profile URL") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("url_input")
                )
            } else {
                OutlinedTextField(
                    value = vCardInput.name,
                    onValueChange = { vCardInput = vCardInput.copy(name = it) },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vcard_name_input")
                )
                OutlinedTextField(
                    value = vCardInput.phone,
                    onValueChange = { vCardInput = vCardInput.copy(phone = it) },
                    label = { Text("Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vCardInput.email,
                    onValueChange = { vCardInput = vCardInput.copy(email = it) },
                    label = { Text("Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vCardInput.company,
                    onValueChange = { vCardInput = vCardInput.copy(company = it) },
                    label = { Text("Company") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vCardInput.website,
                    onValueChange = { vCardInput = vCardInput.copy(website = it) },
                    label = { Text("Website") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                onClick = {
                    prefs.saveAndActivate(selectedMode, urlInput, vCardInput)
                    activeModePreview = prefs.getMode()
                    activePayloadPreview = prefs.getActivePayload()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_activate_button")
            ) {
                Text("Save & Activate NFC")
            }

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Active Payload Preview (${activeModePreview.name})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = activePayloadPreview,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.testTag("payload_preview_text")
                    )
                }
            }
        }
    }
}
