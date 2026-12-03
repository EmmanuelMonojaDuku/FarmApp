package com.example.ui.reports

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.EmptyStateView
import com.example.ui.platform.ScreenHeader

private enum class RangePreset(val label: String, val range: () -> DateRange) {
    D30("30 days", { DateRange.lastDays(30) }),
    D90("90 days", { DateRange.lastDays(90) }),
    YTD("This year", {
        val cal = java.util.Calendar.getInstance().apply { set(java.util.Calendar.DAY_OF_YEAR, 1); set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0) }
        DateRange(cal.timeInMillis, System.currentTimeMillis())
    }),
    ALL("All time", { DateRange.ALL })
}

@Composable
fun ReportsScreen(data: ReportData) {
    var type by remember { mutableStateOf(ReportType.FARM_PERFORMANCE) }
    var preset by remember { mutableStateOf(RangePreset.D30) }
    val context = LocalContext.current
    val table = remember(type, preset, data) { ReportBuilder.build(type, data, preset.range()) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Reports & analytics", "Pick a report and date range, then export")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ReportType.entries.forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.title) }) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                RangePreset.entries.forEach { p -> AssistChip(onClick = { preset = p }, label = { Text(p.label) },
                    colors = if (preset == p) AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else AssistChipDefaults.assistChipColors()) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Export:", style = MaterialTheme.typography.labelLarge)
                ExportFormat.entries.forEach { f ->
                    OutlinedButton(onClick = {
                        runCatching { ReportSharer.share(context, table, f) }
                            .onFailure { Toast.makeText(context, "Export failed: ${it.message}", Toast.LENGTH_LONG).show() }
                    }) { Text(f.label) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (table.rows.isEmpty() && table.summary.isEmpty()) {
            Box(Modifier.padding(16.dp)) { EmptyStateView("No data for this report", "Nothing was recorded in the selected period. Try a longer date range.", Icons.Default.BarChart) }
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item {
                    Text(table.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    table.summary.forEach { (k, v) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text(k, Modifier.weight(1f), fontWeight = FontWeight.SemiBold); Text(v, fontWeight = FontWeight.Bold)
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                }
                itemsIndexed(table.rows) { _, row ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp)) {
                            row.forEachIndexed { i, cell ->
                                if (cell.isNotBlank()) Row {
                                    Text(table.headers.getOrElse(i) { "" } + ": ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(cell, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}
