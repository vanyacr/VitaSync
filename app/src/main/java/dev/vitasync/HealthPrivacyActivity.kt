package dev.vitasync

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.vitasync.ui.VitaTheme

class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VitaTheme("System") {
                Scaffold { insets ->
                    Column(Modifier.padding(insets).padding(20.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("VitaSync and Health Connect", style = MaterialTheme.typography.headlineMedium)
                        Text("VitaSync reads the steps, distance, exercise duration, sleep or weight you authorize in Health Connect.")
                        Text("The Activity screen displays these summaries on-device. VitaSync keeps your manual entries separate and does not copy, export or upload Health Connect records.")
                        Text("You can change or remove VitaSync’s access at any time in Health Connect.")
                        Button(onClick = ::finish) { Text("Done") }
                    }
                }
            }
        }
    }
}
