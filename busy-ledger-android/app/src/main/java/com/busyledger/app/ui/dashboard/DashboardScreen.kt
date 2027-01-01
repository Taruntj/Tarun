package com.busyledger.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class KpiSummary(
    val title: String,
    val amount: String,
    val subtitle: String,
    val accent: Color,
    val icon: ImageVector
)

@Composable
fun DashboardScreen(
    activeCompanyName: String,
    activeFy: String,
    onCreateSaleInvoice: () -> Unit,
    onAddParty: () -> Unit,
    onOpenLogoStudio: () -> Unit,
    onOpenBackup: () -> Unit
) {
    val kpis = remember {
        listOf(
            KpiSummary("Receivables", "₹ 2,48,500", "14 Bills Pending", Color(0xFF059669), Icons.Default.ArrowDownward),
            KpiSummary("Payables", "₹ 94,200", "6 Suppliers Due", Color(0xFFDC2626), Icons.Default.ArrowUpward),
            KpiSummary("Today's Sales", "₹ 42,850", "9 Invoices", Color(0xFF1E3A8A), Icons.Default.ReceiptLong),
            KpiSummary("Cash & Bank", "₹ 3,15,900", "Synced Offline", Color(0xFF0284C7), Icons.Default.AccountBalanceWallet)
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            activeCompanyName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "FY $activeFy • GST Regular • Offline Encrypted DB",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    FilledTonalButton(onClick = onOpenLogoStudio) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Logo")
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(kpis) { kpi ->
                    KpiCard(kpi)
                }
            }
        }

        item {
            Text("Quick Actions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(Modifier.weight(1f), "New Bill", Icons.Default.AddShoppingCart, onCreateSaleInvoice)
                QuickActionTile(Modifier.weight(1f), "Add Party", Icons.Default.PersonAdd, onAddParty)
                QuickActionTile(Modifier.weight(1f), "Backup", Icons.Default.CloudUpload, onOpenBackup)
            }
        }

        item {
            Text("Recent Vouchers (FY $activeFy)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }

        val sampleVouchers = listOf(
            Triple("INV-2026-0142", "Shree Ganesh Traders • GSTIN: 27AABCU9603R1ZM", "₹ 18,450"),
            Triple("INV-2026-0141", "Mahalaxmi Retail (Walk-in) • Cash", "₹ 3,200"),
            Triple("PUR-2026-0089", "Bharat Electronics Wholesale • IGST 18%", "₹ 64,900")
        )
        items(sampleVouchers) { (no, desc, amt) ->
            Card(shape = RoundedCornerShape(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(no, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(amt, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun KpiCard(kpi: KpiSummary) {
    Card(
        modifier = Modifier.width(172.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(kpi.icon, contentDescription = null, tint = kpi.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(kpi.title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            Text(kpi.amount, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(kpi.subtitle, style = MaterialTheme.typography.labelSmall, color = kpi.accent)
        }
    }
}

@Composable
private fun QuickActionTile(
    modifier: Modifier = Modifier,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    ElevatedCard(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(14.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
        }
    }
}
