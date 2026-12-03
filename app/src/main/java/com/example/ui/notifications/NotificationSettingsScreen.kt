package com.example.ui.notifications

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.NotificationPrefsEntity
import com.example.ui.platform.ScreenHeader

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f)); Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Alert-type switches plus SMS / email / WhatsApp channel configuration. */
@Composable
fun NotificationPreferencesScreen(
    farmId: String,
    prefs: NotificationPrefsEntity?,
    canEdit: Boolean,
    onSave: (NotificationPrefsEntity) -> Unit
) {
    var p by remember(prefs, farmId) { mutableStateOf(prefs ?: NotificationPrefsEntity(farmId = farmId)) }
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ScreenHeader("Notification preferences", if (canEdit) "Choose which alerts you receive" else "Only the farm owner can change these")
        Text("Alert types", fontWeight = FontWeight.Bold)
        SwitchRow("Vaccination reminders", p.vaccinationReminders) { p = p.copy(vaccinationReminders = it) }
        SwitchRow("Medication & treatment reminders", p.medicationReminders) { p = p.copy(medicationReminders = it) }
        SwitchRow("Low-stock alerts", p.lowStockAlerts) { p = p.copy(lowStockAlerts = it) }
        SwitchRow("Payment & loan reminders", p.paymentReminders) { p = p.copy(paymentReminders = it) }
        SwitchRow("Task deadlines & overdue", p.taskDeadlines) { p = p.copy(taskDeadlines = it) }
        SwitchRow("Equipment service", p.equipmentService) { p = p.copy(equipmentService = it) }
        SwitchRow("Production & breeding alerts", p.productionAlerts) { p = p.copy(productionAlerts = it) }
        SwitchRow("Weather alerts", p.weatherAlerts) { p = p.copy(weatherAlerts = it) }
        SwitchRow("AI-generated alerts", p.aiAlerts) { p = p.copy(aiAlerts = it) }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("External channels", fontWeight = FontWeight.Bold)
        Text(
            "Messages are handed to the SMS, email or WhatsApp app on this device, where you confirm sending. " +
                "No provider account is needed. Automatic server-side delivery needs a provider (e.g. Twilio, SendGrid, WhatsApp Business) to be connected.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SwitchRow("SMS", p.smsEnabled) { p = p.copy(smsEnabled = it) }
        if (p.smsEnabled) OutlinedTextField(p.smsNumber, { p = p.copy(smsNumber = it) }, label = { Text("Phone number (e.g. +2567…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        SwitchRow("Email", p.emailEnabled) { p = p.copy(emailEnabled = it) }
        if (p.emailEnabled) OutlinedTextField(p.emailAddress, { p = p.copy(emailAddress = it) }, label = { Text("Email address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        SwitchRow("WhatsApp", p.whatsappEnabled) { p = p.copy(whatsappEnabled = it) }
        if (p.whatsappEnabled) OutlinedTextField(p.whatsappNumber, { p = p.copy(whatsappNumber = it) }, label = { Text("WhatsApp number with country code") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Channel.entries.forEach { ch ->
                OutlinedButton(enabled = ExternalChannels.isConfigured(p, ch), onClick = {
                    val ok = ExternalChannels.send(context, p, ch, "ShambaHub test", "Test alert from ShambaHub.")
                    if (!ok) Toast.makeText(context, "No app available for ${ch.label}", Toast.LENGTH_SHORT).show()
                }) { Text("Test ${ch.label}") }
            }
        }
        Button(onClick = { onSave(p) }, enabled = canEdit, modifier = Modifier.fillMaxWidth()) { Text("Save preferences") }
    }
}
