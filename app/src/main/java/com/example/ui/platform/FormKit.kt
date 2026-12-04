package com.example.ui.platform

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FieldKind { TEXT, NUMBER, MONEY, DATE, CHOICE }

data class Field(
    val key: String,
    val label: String,
    val kind: FieldKind = FieldKind.TEXT,
    val required: Boolean = false,
    val initial: String = "",
    val options: List<String> = emptyList(),
    val multiline: Boolean = false
)

object FormParse {
    private val fmt get() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    fun date(s: String): Long? = if (s.isBlank()) null else runCatching { fmt.parse(s.trim())?.time }.getOrNull()
    fun dateText(t: Long?): String = if (t == null) "" else fmt.format(Date(t))
}

/** Generic validated form dialog. Values are returned as strings keyed by [Field.key]. */
@Composable
fun FormDialog(
    title: String,
    fields: List<Field>,
    confirmLabel: String = "Save",
    onDismiss: () -> Unit,
    extra: (@Composable ColumnScope.() -> Unit)? = null,
    onSubmit: (Map<String, String>) -> Unit
) {
    val values = remember { mutableStateMapOf<String, String>().apply { fields.forEach { put(it.key, it.initial.ifBlank { if (it.kind == FieldKind.CHOICE) it.options.firstOrNull().orEmpty() else "" }) } } }
    var error by remember { mutableStateOf<String?>(null) }

    fun validate(): String? {
        for (f in fields) {
            val v = values[f.key].orEmpty().trim()
            if (f.required && v.isEmpty()) return "${f.label} is required"
            if (v.isNotEmpty()) when (f.kind) {
                FieldKind.NUMBER -> if (v.toDoubleOrNull() == null) return "${f.label} must be a number"
                FieldKind.MONEY -> if (com.example.data.model.MoneyMath.parseToMinorUnits(v) == null) return "${f.label} must be an amount"
                FieldKind.DATE -> if (FormParse.date(v) == null) return "${f.label} must be yyyy-MM-dd"
                else -> {}
            }
        }
        return null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fields.forEach { f ->
                    if (f.kind == FieldKind.CHOICE) {
                        Text(f.label, style = MaterialTheme.typography.labelMedium)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            f.options.forEach { o ->
                                FilterChip(selected = values[f.key] == o, onClick = { values[f.key] = o }, label = { Text(o) })
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = values[f.key].orEmpty(),
                            onValueChange = { values[f.key] = it },
                            label = { Text(f.label + (if (f.required) " *" else "") + (if (f.kind == FieldKind.DATE) " (yyyy-MM-dd)" else "")) },
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = if (f.kind == FieldKind.NUMBER || f.kind == FieldKind.MONEY) KeyboardType.Decimal else KeyboardType.Text
                            ),
                            singleLine = !f.multiline,
                            minLines = if (f.multiline) 2 else 1,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                extra?.invoke(this)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val e = validate()
                if (e != null) error = e else onSubmit(values.mapValues { it.value.trim() })
            }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Sub-navigation for complex modules, so the drawer stays at 12 entries. */
@Composable
fun SubNav(tabs: List<String>, content: @Composable (index: Int, label: String) -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val idx = selected.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    Column(Modifier.fillMaxSize()) {
        if (tabs.size > 1) {
            ScrollableTabRow(selectedTabIndex = idx, edgePadding = 8.dp) {
                tabs.forEachIndexed { i, t -> Tab(selected = idx == i, onClick = { selected = i }, text = { Text(t) }) }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { if (tabs.isNotEmpty()) content(idx, tabs[idx]) }
    }
}

@Composable
fun ScreenHeader(title: String, subtitle: String = "", actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (actionLabel != null && onAction != null) Button(onClick = onAction) { Text(actionLabel) }
    }
}

@Composable
fun InfoCard(
    title: String,
    detail: String,
    trailing: String? = null,
    highlight: Boolean = false,
    media: (@Composable ColumnScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = if (highlight) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (trailing != null) Text(trailing, style = MaterialTheme.typography.labelMedium)
            }
            Text(detail, style = MaterialTheme.typography.bodySmall)
            media?.invoke(this)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), content = actions)
        }
    }
}
