package com.busyledger.app.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.busyledger.app.core.security.CryptoBackupEngine
import com.busyledger.app.data.backup.BackupRepository
import com.busyledger.app.data.local.db.AppDatabase
import com.busyledger.app.ui.backup.BackupRestoreScreen
import com.busyledger.app.ui.billing.CreateInvoiceScreen
import com.busyledger.app.ui.company.CompanyLogoStudioScreen
import com.busyledger.app.ui.dashboard.DashboardScreen
import com.busyledger.app.ui.party.AddEditPartyScreen
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

sealed class AppRoute(val route: String, val label: String, val icon: ImageVector) {
    data object Home : AppRoute("home", "Home", Icons.Default.Home)
    data object Parties : AppRoute("parties", "Parties", Icons.Default.Groups)
    data object Billing : AppRoute("billing", "Billing", Icons.Default.Receipt)
    data object Inventory : AppRoute("inventory", "Inventory", Icons.Default.Inventory2)
    data object More : AppRoute("more", "More", Icons.Default.Menu)
    data object LogoStudio : AppRoute("logo_studio", "Logo Studio", Icons.Default.AutoAwesome)
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BackupEntryPoint {
    fun backupRepository(): BackupRepository
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavGraph() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val backupRepo = remember {
        EntryPointAccessors.fromApplication(context.applicationContext, BackupEntryPoint::class.java)
            .backupRepository()
    }

    val companies = listOf("Apex Hardware & Electricals", "Apex Retail Mart (Non-GST)")
    val financialYears = listOf("2026-27", "2025-26")
    var activeCompany by remember { mutableStateOf(companies.first()) }
    var activeFy by remember { mutableStateOf(financialYears.first()) }
    var showCompanyMenu by remember { mutableStateOf(false) }
    var showFyMenu by remember { mutableStateOf(false) }
    var showSearchDialog by remember { mutableStateOf(false) }

    val bottomTabs = listOf(AppRoute.Home, AppRoute.Parties, AppRoute.Billing, AppRoute.Inventory, AppRoute.More)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box {
                            AssistChip(
                                onClick = { showCompanyMenu = true },
                                label = { Text(activeCompany.take(18), maxLines = 1, fontWeight = FontWeight.SemiBold) },
                                trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) }
                            )
                            DropdownMenu(expanded = showCompanyMenu, onDismissRequest = { showCompanyMenu = false }) {
                                companies.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text(c) },
                                        onClick = { activeCompany = c; showCompanyMenu = false }
                                    )
                                }
                            }
                        }
                        Box {
                            AssistChip(
                                onClick = { showFyMenu = true },
                                label = { Text("FY $activeFy") }
                            )
                            DropdownMenu(expanded = showFyMenu, onDismissRequest = { showFyMenu = false }) {
                                financialYears.forEach { fy ->
                                    DropdownMenuItem(
                                        text = { Text("FY $fy") },
                                        onClick = { activeFy = fy; showFyMenu = false }
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showSearchDialog = true }) {
                        Icon(Icons.Default.Search, contentDescription = "Global Search")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate(AppRoute.Billing.route) },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Quick Add Voucher")
            }
        },
        bottomBar = {
            NavigationBar {
                bottomTabs.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(AppRoute.Home.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppRoute.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(AppRoute.Home.route) {
                DashboardScreen(
                    activeCompanyName = activeCompany,
                    activeFy = activeFy,
                    onCreateSaleInvoice = { navController.navigate(AppRoute.Billing.route) },
                    onAddParty = { navController.navigate(AppRoute.Parties.route) },
                    onOpenLogoStudio = { navController.navigate(AppRoute.LogoStudio.route) },
                    onOpenBackup = { navController.navigate(AppRoute.More.route) }
                )
            }
            composable(AppRoute.Parties.route) {
                AddEditPartyScreen(onPartySaved = { navController.popBackStack() })
            }
            composable(AppRoute.Billing.route) {
                CreateInvoiceScreen()
            }
            composable(AppRoute.Inventory.route) {
                Box(Modifier.fillMaxSize().padding(24.dp)) {
                    Text(
                        "Inventory Master: Items, HSN/SAC, Multi-Unit (Box ↔ Pcs), Godowns, Batch/Expiry, Serial & FIFO Valuation",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            composable(AppRoute.More.route) {
                BackupRestoreScreen(backupRepository = backupRepo)
            }
            composable(AppRoute.LogoStudio.route) {
                CompanyLogoStudioScreen(
                    initialBusinessName = activeCompany,
                    onLogoSaved = { _, _ -> }
                )
            }
        }
    }

    if (showSearchDialog) {
        var query by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            title = { Text("Global Fast Search") },
            text = {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search Parties, Invoices, HSN, Items...") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = { showSearchDialog = false }) { Text("Close") }
            }
        )
    }
}
