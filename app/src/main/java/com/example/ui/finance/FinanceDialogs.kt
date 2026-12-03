package com.example.ui.finance

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.*
import com.example.ui.theme.ShambaGreen800

@Composable
private fun ShambaFinanceModalDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dismissButton()
                    Spacer(modifier = Modifier.width(8.dp))
                    confirmButton()
                }
            }
        }
    }
}

@Composable
fun RecordSaleDialog(
    batches: List<PoultryBatchEntity>,
    enterprises: List<EnterpriseEntity>,
    selectedEnterpriseId: String?,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (
        isBirdSale: Boolean,
        batch: PoultryBatchEntity?,
        qty: Int,
        unitPriceMinor: Long,
        customer: String,
        paymentMethod: String,
        enterpriseId: String?
    ) -> Unit
) {
    var isBirdSale by remember { mutableStateOf(false) }
    var selectedBatch by remember(batches) { mutableStateOf(batches.firstOrNull()) }
    var targetEntId by remember(selectedEnterpriseId, enterprises) {
        mutableStateOf(selectedEnterpriseId ?: enterprises.firstOrNull()?.id)
    }
    var quantity by remember { mutableStateOf("10") }
    var unitPrice by remember { mutableStateOf(if (currency == "USD") "4.00" else "13000") }
    var customer by remember { mutableStateOf("Local Market Buyer") }
    var paymentMethod by remember { mutableStateOf("Mobile Money") }
    val methods = listOf("Cash", "Mobile Money", "Bank", "Other")

    ShambaFinanceModalDialog(
        title = "Record Farm Sale",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val qty = quantity.toIntOrNull() ?: 0
                    val priceMinor = MoneyMath.parseToMinorUnits(unitPrice) ?: 0L
                    if (qty > 0 && priceMinor > 0L) {
                        onConfirm(
                            isBirdSale,
                            selectedBatch,
                            qty,
                            priceMinor,
                            customer.trim().ifBlank { "Walk-in Customer" },
                            paymentMethod,
                            targetEntId
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_record_sale_button")
            ) { Text("Confirm Sale") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !isBirdSale,
                onClick = {
                    isBirdSale = false
                    unitPrice = if (currency == "USD") "4.00" else "13000"
                },
                label = { Text("Produce / Egg Trays") }
            )
            FilterChip(
                selected = isBirdSale,
                onClick = {
                    isBirdSale = true
                    unitPrice = if (currency == "USD") "6.50" else "22000"
                },
                label = { Text("Live Birds") }
            )
        }

        if (enterprises.isNotEmpty()) {
            Text("Enterprise:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                enterprises.forEach { ent ->
                    FilterChip(
                        selected = targetEntId == ent.id,
                        onClick = { targetEntId = ent.id },
                        label = { Text(ent.name, fontSize = 11.sp) }
                    )
                }
            }
        }

        if (isBirdSale && batches.isNotEmpty()) {
            Text("Source Flock Batch:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                batches.forEach { batch ->
                    FilterChip(
                        selected = selectedBatch?.id == batch.id,
                        onClick = { selectedBatch = batch },
                        label = { Text("${batch.batchName} (${batch.currentQuantity})", fontSize = 11.sp) }
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = quantity,
                onValueChange = { quantity = it },
                label = { Text(if (isBirdSale) "Birds Qty *" else "Units / Trays *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = unitPrice,
                onValueChange = { unitPrice = it },
                label = { Text("Unit Price ($currency)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = customer,
            onValueChange = { customer = it },
            label = { Text("Customer Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Payment Method:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            methods.forEach { m ->
                FilterChip(selected = paymentMethod == m, onClick = { paymentMethod = m }, label = { Text(m, fontSize = 11.sp) })
            }
        }
    }
}

@Composable
fun RecordTransactionDialog(
    currency: String,
    enterprises: List<EnterpriseEntity>,
    selectedEnterpriseId: String?,
    onDismiss: () -> Unit,
    onConfirm: (
        type: TransactionType,
        category: String,
        description: String,
        amountMinor: Long,
        enterpriseId: String?,
        paymentMethod: String,
        counterparty: String
    ) -> Unit
) {
    var txType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var category by remember { mutableStateOf("Poultry Feed") }
    var description by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var targetEntId by remember(selectedEnterpriseId) { mutableStateOf(selectedEnterpriseId) }
    var paymentMethod by remember { mutableStateOf("Mobile Money") }
    var counterparty by remember { mutableStateOf("") }

    ShambaFinanceModalDialog(
        title = "Record Farm Transaction",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val minor = MoneyMath.parseToMinorUnits(amount) ?: 0L
                    if (category.isNotBlank() && minor > 0L) {
                        onConfirm(
                            txType,
                            category.trim(),
                            description.trim().ifBlank { category.trim() },
                            minor,
                            targetEntId,
                            paymentMethod,
                            counterparty.trim()
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_record_transaction_button")
            ) { Text("Save Entry") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = txType == TransactionType.EXPENSE,
                onClick = {
                    txType = TransactionType.EXPENSE
                    category = "Poultry Feed"
                },
                label = { Text("Expense (-)") }
            )
            FilterChip(
                selected = txType == TransactionType.INCOME,
                onClick = {
                    txType = TransactionType.INCOME
                    category = "Crop / Livestock Sale"
                },
                label = { Text("Income (+)") }
            )
        }
        if (enterprises.isNotEmpty()) {
            Text("Enterprise Allocation:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = targetEntId == null, onClick = { targetEntId = null }, label = { Text("Farm-Wide", fontSize = 11.sp) })
                enterprises.forEach { ent ->
                    FilterChip(selected = targetEntId == ent.id, onClick = { targetEntId = ent.id }, label = { Text(ent.name, fontSize = 11.sp) })
                }
            }
        }
        OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            label = { Text("Amount ($currency) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(value = counterparty, onValueChange = { counterparty = it }, label = { Text("Supplier / Customer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Cash", "Mobile Money", "Bank").forEach { m ->
                FilterChip(selected = paymentMethod == m, onClick = { paymentMethod = m }, label = { Text(m, fontSize = 11.sp) })
            }
        }
    }
}

@Composable
fun RecordEggCollectionDialog(
    batches: List<PoultryBatchEntity>,
    onDismiss: () -> Unit,
    onConfirm: (batch: PoultryBatchEntity?, good: Int, broken: Int, spoiled: Int, notes: String) -> Unit
) {
    var selectedBatch by remember(batches) { mutableStateOf(batches.firstOrNull()) }
    var goodEggs by remember { mutableStateOf("120") }
    var brokenEggs by remember { mutableStateOf("2") }
    var spoiledEggs by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }

    ShambaFinanceModalDialog(
        title = "Log Egg Collection",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val good = goodEggs.toIntOrNull() ?: 0
                    val broken = brokenEggs.toIntOrNull() ?: 0
                    val spoiled = spoiledEggs.toIntOrNull() ?: 0
                    if (good + broken + spoiled > 0) {
                        onConfirm(selectedBatch, good, broken, spoiled, notes.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800)
            ) { Text("Save Collection") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        if (batches.isNotEmpty()) {
            Text("Flock Batch:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                batches.forEach { batch ->
                    FilterChip(
                        selected = selectedBatch?.id == batch.id,
                        onClick = { selectedBatch = batch },
                        label = { Text(batch.batchName, fontSize = 11.sp) }
                    )
                }
            }
        }
        OutlinedTextField(
            value = goodEggs,
            onValueChange = { goodEggs = it },
            label = { Text("Good / Saleable Eggs *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = brokenEggs,
                onValueChange = { brokenEggs = it },
                label = { Text("Broken") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = spoiledEggs,
                onValueChange = { spoiledEggs = it },
                label = { Text("Spoiled") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun AddBudgetDialog(
    currency: String,
    enterprises: List<EnterpriseEntity>,
    onDismiss: () -> Unit,
    onConfirm: (enterpriseId: String?, category: String, periodLabel: String, allocatedMinor: Long, thresholdPct: Int, notes: String) -> Unit
) {
    var targetEntId by remember { mutableStateOf<String?>(enterprises.firstOrNull()?.id) }
    var category by remember { mutableStateOf("Poultry Feed") }
    var period by remember { mutableStateOf("December 2026") }
    var amount by remember { mutableStateOf("") }
    var threshold by remember { mutableIntStateOf(80) }
    var notes by remember { mutableStateOf("") }

    ShambaFinanceModalDialog(
        title = "Create Enterprise Budget",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val minor = MoneyMath.parseToMinorUnits(amount) ?: 0L
                    if (category.isNotBlank() && minor > 0L) {
                        onConfirm(targetEntId, category, period, minor, threshold, notes)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_add_budget_button")
            ) { Text("Save Budget") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        if (enterprises.isNotEmpty()) {
            Text("Enterprise Scope:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = targetEntId == null, onClick = { targetEntId = null }, label = { Text("Farm-Wide", fontSize = 11.sp) })
                enterprises.forEach { ent ->
                    FilterChip(selected = targetEntId == ent.id, onClick = { targetEntId = ent.id }, label = { Text(ent.name, fontSize = 11.sp) })
                }
            }
        }
        OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text("Expense Category *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("budget_category_input")
        )
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            label = { Text("Allocated Limit ($currency) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("budget_amount_input")
        )
        OutlinedTextField(value = period, onValueChange = { period = it }, label = { Text("Period Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Alert Threshold:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(75, 80, 90).forEach { pct ->
                FilterChip(selected = threshold == pct, onClick = { threshold = pct }, label = { Text("$pct%") })
            }
        }
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun AddInvoiceDialog(
    currency: String,
    enterprises: List<EnterpriseEntity>,
    onDismiss: () -> Unit,
    onConfirm: (enterpriseId: String?, type: InvoiceType, counterparty: String, phone: String, description: String, totalMinor: Long, dueDays: Int, notes: String) -> Unit
) {
    var invoiceType by remember { mutableStateOf(InvoiceType.RECEIVABLE) }
    var targetEntId by remember { mutableStateOf<String?>(enterprises.firstOrNull()?.id) }
    var counterparty by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var dueDays by remember { mutableIntStateOf(14) }

    ShambaFinanceModalDialog(
        title = "Create Receivable / Payable",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val minor = MoneyMath.parseToMinorUnits(amount) ?: 0L
                    if (counterparty.isNotBlank() && description.isNotBlank() && minor > 0L) {
                        onConfirm(targetEntId, invoiceType, counterparty, phone, description, minor, dueDays, "")
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_add_invoice_button")
            ) { Text("Create Invoice") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = invoiceType == InvoiceType.RECEIVABLE,
                onClick = { invoiceType = InvoiceType.RECEIVABLE },
                label = { Text("Receivable (Owed to Farm)") }
            )
            FilterChip(
                selected = invoiceType == InvoiceType.PAYABLE,
                onClick = { invoiceType = InvoiceType.PAYABLE },
                label = { Text("Payable (Owed by Farm)") }
            )
        }
        if (enterprises.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                enterprises.forEach { ent ->
                    FilterChip(selected = targetEntId == ent.id, onClick = { targetEntId = ent.id }, label = { Text(ent.name, fontSize = 11.sp) })
                }
            }
        }
        OutlinedTextField(
            value = counterparty,
            onValueChange = { counterparty = it },
            label = { Text("Customer / Supplier Name *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("invoice_counterparty_input")
        )
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Items / Description *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("invoice_description_input")
        )
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            label = { Text("Total Amount ($currency) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("invoice_amount_input")
        )
        Text("Due In:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7, 14, 30).forEach { days ->
                FilterChip(selected = dueDays == days, onClick = { dueDays = days }, label = { Text("$days days") })
            }
        }
    }
}

@Composable
fun RecordInvoicePaymentDialog(
    invoice: FinancialInvoiceEntity,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (paymentMinor: Long, method: String) -> Unit
) {
    val defaultPayStr = remember(invoice) {
        MoneyMath.toMajorString(invoice.balanceMinor, if (currency == "USD") 2 else 0)
    }
    var amount by remember { mutableStateOf(defaultPayStr) }
    var method by remember { mutableStateOf("Mobile Money") }

    ShambaFinanceModalDialog(
        title = "Settle ${invoice.invoiceNumber}",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val minor = MoneyMath.parseToMinorUnits(amount) ?: 0L
                    if (minor > 0L) onConfirm(minor, method)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_invoice_payment_button")
            ) { Text("Post Payment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Text("${invoice.counterpartyName} • Balance: ${MoneyMath.formatMinor(invoice.balanceMinor, currency)}", fontWeight = FontWeight.SemiBold)
        Text("Payment auto-posts to your Farm Ledger.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            label = { Text("Payment Amount ($currency) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("invoice_payment_amount_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Mobile Money", "Cash", "Bank").forEach { m ->
                FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m, fontSize = 11.sp) })
            }
        }
    }
}

@Composable
fun CsvPreviewDialog(
    csvContent: String,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    ShambaFinanceModalDialog(
        title = "Financial CSV Statement",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = onShare,
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("share_csv_button")
            ) { Text("Share / Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    ) {
        Text(
            text = csvContent,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            modifier = Modifier.testTag("csv_preview_text")
        )
    }
}
