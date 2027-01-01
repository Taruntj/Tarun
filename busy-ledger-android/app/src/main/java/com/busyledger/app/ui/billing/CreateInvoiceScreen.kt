package com.busyledger.app.ui.billing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.busyledger.app.data.local.db.CompanyEntity
import com.busyledger.app.data.local.db.InvoiceTemplateConfigEntity
import com.busyledger.app.data.local.db.PartyEntity
import com.busyledger.app.data.local.db.VoucherEntity
import com.busyledger.app.data.local.db.VoucherLineEntity
import kotlin.math.roundToInt

@Composable
fun CreateInvoiceScreen() {
    val context = LocalContext.current

    var taxMode by remember { mutableStateOf("EXCLUSIVE") } // EXCLUSIVE, INCLUSIVE, MRP
    var isInterState by remember { mutableStateOf(false) }
    var selectedTemplate by remember { mutableStateOf(InvoiceTemplateStyle.CLASSIC) }
    var accentHex by remember { mutableStateOf("#1E3A8A") }

    var showLogo by remember { mutableStateOf(true) }
    var showBank by remember { mutableStateOf(true) }
    var showUpiQr by remember { mutableStateOf(true) }
    var showSignature by remember { mutableStateOf(true) }
    var showPartyIds by remember { mutableStateOf(true) }

    // Sample Company & Party demonstrating BUSY PC-style identifier rule (PAN is blank -> omitted)
    val sampleCompany = remember {
        CompanyEntity(
            id = 1,
            name = "Apex Hardware & Electricals",
            address = "42 Industrial Estate, Pune",
            stateCode = "27",
            stateName = "Maharashtra",
            phone = "+91 98220 12345",
            gstin = "27AABCA1234F1Z5",
            bankName = "HDFC Bank",
            bankAccountNo = "50200012345678",
            ifscCode = "HDFC0001234",
            upiId = "apexhardware@okhdfcbank"
        )
    }
    val sampleParty = remember {
        PartyEntity(
            id = 1,
            companyId = 1,
            name = "Shree Ganesh Traders",
            billingAddress = "MG Road, Nashik",
            stateCode = "27",
            stateName = "Maharashtra",
            gstin = "27AABCU9603R1ZM",
            pan = "",        // Blank -> automatically omitted on PDF!
            aadhaar = ""     // Blank -> automatically omitted on PDF!
        )
    }

    var lines by remember {
        mutableStateOf(
            listOf(
                VoucherLineEntity(
                    voucherId = 1, itemId = 1, itemName = "Bosch Angle Grinder GWS 600",
                    hsnSac = "8467", qty = 2.0, unit = "PCS", rate = 2400.0, gstRate = 18.0,
                    taxableValue = 4800.0, cgstAmount = 432.0, sgstAmount = 432.0, lineTotal = 5664.0
                ),
                VoucherLineEntity(
                    voucherId = 1, itemId = 2, itemName = "LED Flood Light 50W",
                    hsnSac = "9405", qty = 5.0, unit = "PCS", rate = 450.0, gstRate = 12.0,
                    taxableValue = 2250.0, cgstAmount = 135.0, sgstAmount = 135.0, lineTotal = 2520.0
                )
            )
        )
    }

    val subtotal = lines.sumOf { it.taxableValue }
    val cgst = if (isInterState) 0.0 else lines.sumOf { it.cgstAmount }
    val sgst = if (isInterState) 0.0 else lines.sumOf { it.sgstAmount }
    val igst = if (isInterState) lines.sumOf { it.cgstAmount + it.sgstAmount } else 0.0
    val rawTotal = subtotal + cgst + sgst + igst
    val grandTotal = rawTotal.roundToInt().toDouble()

    val voucher = VoucherEntity(
        companyId = 1, fyId = 1, voucherType = "SALES", voucherNo = "INV-2026-0143",
        dateEpoch = System.currentTimeMillis(), partyId = sampleParty.id,
        partyNameSnapshot = sampleParty.name, taxMode = taxMode, isInterState = isInterState,
        subtotal = subtotal, cgstTotal = cgst, sgstTotal = sgst, igstTotal = igst,
        roundOff = grandTotal - rawTotal, grandTotal = grandTotal
    )
    val templateConfig = InvoiceTemplateConfigEntity(
        companyId = 1, templateType = selectedTemplate.id, accentHex = accentHex,
        showLogo = showLogo, showBankDetails = showBank, showUpiQr = showUpiQr,
        showSignature = showSignature, showPartyIdentifiers = showPartyIds
    )

    val themeColors = listOf(
        "#1E3A8A" to "Indigo",
        "#059669" to "Emerald",
        "#1E293B" to "Charcoal",
        "#881337" to "Maroon"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Create Tax Invoice", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            IconButton(onClick = { /* CameraX + ML Kit Barcode Scan hook */ }) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Barcode")
            }
        }

        // Tax Mode & Inter-State Toggle
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("EXCLUSIVE", "INCLUSIVE", "MRP").forEachIndexed { idx, mode ->
                SegmentedButton(
                    selected = taxMode == mode,
                    onClick = { taxMode = mode },
                    shape = SegmentedButtonDefaults.itemShape(idx, 3)
                ) { Text(mode) }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Inter-State Supply (IGST vs CGST/SGST)", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = isInterState, onCheckedChange = { isInterState = it })
        }

        // 4 Selectable Invoice Templates
        Text("Select A4 Invoice Design (4 Templates)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(InvoiceTemplateStyle.entries) { tmpl ->
                val selected = selectedTemplate == tmpl
                FilterChip(
                    selected = selected,
                    onClick = { selectedTemplate = tmpl },
                    label = { Text("${tmpl.displayName} (${tmpl.subtitle})") }
                )
            }
        }

        // Theme Color Picker
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Accent:", style = MaterialTheme.typography.labelLarge)
            themeColors.forEach { (hex, _) ->
                val c = Color(android.graphics.Color.parseColor(hex))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (accentHex == hex) 3.dp else 0.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                        .clickable { accentHex = hex }
                )
            }
        }

        // Visibility Toggles
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(selected = showLogo, onClick = { showLogo = !showLogo }, label = { Text("Logo") }) }
            item { FilterChip(selected = showUpiQr, onClick = { showUpiQr = !showUpiQr }, label = { Text("UPI QR") }) }
            item { FilterChip(selected = showBank, onClick = { showBank = !showBank }, label = { Text("Bank") }) }
            item { FilterChip(selected = showSignature, onClick = { showSignature = !showSignature }, label = { Text("Sign") }) }
            item { FilterChip(selected = showPartyIds, onClick = { showPartyIds = !showPartyIds }, label = { Text("Party IDs") }) }
        }

        // Live Summary Preview Card (mirrors BUSY PC-style identifier rule)
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Live Preview • ${selectedTemplate.displayName}", fontWeight = FontWeight.Bold, color = Color(android.graphics.Color.parseColor(accentHex)))
                Text("Party: ${sampleParty.name}", fontWeight = FontWeight.SemiBold)
                val visibleIds = InvoicePdfGenerator.buildVisiblePartyIdentifiers(sampleParty, showPartyIds)
                if (visibleIds.isNotEmpty()) {
                    Text(visibleIds.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
                lines.forEach { l ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${l.itemName} (${l.qty.toInt()}×)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text("₹ %.2f".format(l.lineTotal), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Grand Total (Round-off)", fontWeight = FontWeight.Bold)
                    Text("₹ %.2f".format(grandTotal), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Print A4 & 1-Tap Share
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val pdf = InvoicePdfGenerator.generateInvoicePdf(context, sampleCompany, sampleParty, voucher, lines, templateConfig)
                    InvoicePdfGenerator.printPdfWithAndroidPrintManager(context, pdf, voucher.voucherNo)
                },
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Default.Print, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Print A4 PDF")
            }

            OutlinedButton(
                onClick = {
                    val pdf = InvoicePdfGenerator.generateInvoicePdf(context, sampleCompany, sampleParty, voucher, lines, templateConfig)
                    InvoicePdfGenerator.sharePdf(context, pdf)
                },
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Share PDF")
            }
        }

        OutlinedButton(
            onClick = {
                lines = lines + VoucherLineEntity(
                    voucherId = 1, itemId = 3, itemName = "PVC Insulated Wire 1.5mm",
                    hsnSac = "8544", qty = 1.0, unit = "BOX", rate = 1200.0, gstRate = 18.0,
                    taxableValue = 1200.0, cgstAmount = 108.0, sgstAmount = 108.0, lineTotal = 1416.0
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Add Sample Item Line")
        }
    }
}
