package com.busyledger.app.ui.party

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.busyledger.app.core.utils.IndianGstValidator
import com.busyledger.app.data.local.db.PartyEntity

/**
 * Simple BUSY PC-Style Add/Edit Party Form:
 * - NO KYC workflow, NO verification status badges, NO Aadhaar/PAN document photo uploads.
 * - GSTIN (15-char), PAN (10-char), and Aadhaar (12-digit) are all optional and validated only when entered.
 * - Invoice printing rule: ONLY provided identifiers are printed; blank fields are completely omitted.
 */
@Composable
fun AddEditPartyScreen(
    companyId: Long = 1L,
    onPartySaved: (PartyEntity) -> Unit
) {
    var partyType by remember { mutableStateOf("CUSTOMER") }
    var name by remember { mutableStateOf("") }
    var alias by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var billingAddress by remember { mutableStateOf("") }
    var shippingAddress by remember { mutableStateOf("") }
    var stateName by remember { mutableStateOf("Maharashtra") }
    var stateCode by remember { mutableStateOf("27") }

    // Simple optional identifiers (no KYC, no photo upload)
    var gstin by remember { mutableStateOf("") }
    var pan by remember { mutableStateOf("") }
    var aadhaar by remember { mutableStateOf("") }

    var openingBalance by remember { mutableStateOf("0") }
    var creditLimit by remember { mutableStateOf("50000") }
    var creditDays by remember { mutableStateOf("30") }

    val gstinError = remember(gstin) { IndianGstValidator.validateOptionalGstin(gstin) }
    val panError = remember(pan) { IndianGstValidator.validateOptionalPan(pan) }
    val aadhaarError = remember(aadhaar) { IndianGstValidator.validateOptionalAadhaar(aadhaar) }

    val canSave = name.isNotBlank() && gstinError == null && panError == null && aadhaarError == null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Add / Edit Party", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "BUSY PC-style simple party master. All tax & identity numbers are optional; only entered fields print on invoices.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("CUSTOMER", "SUPPLIER", "BOTH").forEachIndexed { idx, type ->
                SegmentedButton(
                    selected = partyType == type,
                    onClick = { partyType = type },
                    shape = SegmentedButtonDefaults.itemShape(idx, 3)
                ) { Text(type) }
            }
        }

        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Party Name *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = alias, onValueChange = { alias = it }, label = { Text("Party Alias / Print Name (Optional)") }, modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(value = billingAddress, onValueChange = { billingAddress = it }, label = { Text("Billing Address") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = shippingAddress, onValueChange = { shippingAddress = it }, label = { Text("Shipping Address") }, modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = stateName, onValueChange = { stateName = it }, label = { Text("State (GST Place of Supply)") }, modifier = Modifier.weight(2f))
            OutlinedTextField(value = stateCode, onValueChange = { stateCode = it }, label = { Text("Code") }, modifier = Modifier.weight(1f))
        }

        HorizontalDivider()
        Text("Optional Identifiers (Encrypted Locally • Printed Only If Entered)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)

        OutlinedTextField(
            value = gstin,
            onValueChange = { gstin = it.uppercase().take(15) },
            label = { Text("GST Number (GSTIN) - Optional") },
            isError = gstinError != null,
            supportingText = gstinError?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = pan,
            onValueChange = { pan = it.uppercase().take(10) },
            label = { Text("PAN Card Number - Optional") },
            isError = panError != null,
            supportingText = panError?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = aadhaar,
            onValueChange = { aadhaar = it.filter(Char::isDigit).take(12) },
            label = { Text("Aadhaar Card Number - Optional") },
            isError = aadhaarError != null,
            supportingText = aadhaarError?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )

        HorizontalDivider()
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = openingBalance,
                onValueChange = { openingBalance = it },
                label = { Text("Opening Bal (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = creditLimit,
                onValueChange = { creditLimit = it },
                label = { Text("Credit Limit (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = creditDays,
                onValueChange = { creditDays = it },
                label = { Text("Days") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.7f)
            )
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                onPartySaved(
                    PartyEntity(
                        companyId = companyId,
                        partyType = partyType,
                        name = name.trim(),
                        alias = alias.trim(),
                        phone = phone.trim(),
                        email = email.trim(),
                        billingAddress = billingAddress.trim(),
                        shippingAddress = shippingAddress.trim(),
                        stateCode = stateCode.trim(),
                        stateName = stateName.trim(),
                        gstin = gstin.trim(),
                        pan = pan.trim(),
                        aadhaar = aadhaar.trim(),
                        openingBalance = openingBalance.toDoubleOrNull() ?: 0.0,
                        creditLimit = creditLimit.toDoubleOrNull() ?: 0.0,
                        creditDays = creditDays.toIntOrNull() ?: 30
                    )
                )
            },
            enabled = canSave,
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Icon(Icons.Default.Save, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Save Party")
        }
    }
}
