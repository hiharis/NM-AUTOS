package com.nmautos.billing

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.nmautos.billing.data.db.AppDatabase
import com.nmautos.billing.data.repository.ShopPreferencesRepository
import com.nmautos.billing.data.repository.ShopRepository
import com.nmautos.billing.ui.billing.NewBillScreen
import com.nmautos.billing.ui.clients.ClientsScreen
import com.nmautos.billing.ui.home.HomeScreen
import com.nmautos.billing.ui.home.HomeViewModel
import com.nmautos.billing.ui.parts.PartsScreen
import com.nmautos.billing.ui.pastbills.PastBillsScreen
import com.nmautos.billing.ui.settings.ShopSettingsScreen
import com.nmautos.billing.ui.theme.NMBillingTheme

object Routes {
    const val HOME = "home"
    const val NEW_BILL = "new_bill"
    const val PARTS = "parts"
    const val PAST_BILLS = "past_bills"
    const val CLIENTS = "clients"
    const val SHOP_SETTINGS = "shop_settings"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NMBillingTheme {
                NMBillingApp()
            }
        }
    }
}

@Composable
fun NMBillingApp() {
    val context = LocalContext.current.applicationContext
    val shopRepository = remember(context) {
        val db = AppDatabase.getInstance(context)
        val prefs = ShopPreferencesRepository(context)
        ShopRepository(db.shopDao(), prefs)
    }
    val homeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.Factory(shopRepository),
    )
    val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                uiState = uiState,
                onSelectShop = homeViewModel::onSelectShop,
                onOpenShopSettings = { navController.navigate(Routes.SHOP_SETTINGS) },
                onOpenNewBill = { navController.navigate(Routes.NEW_BILL) },
                onOpenPartsInventory = { navController.navigate(Routes.PARTS) },
                onOpenPastBills = { navController.navigate(Routes.PAST_BILLS) },
                onOpenContractsClients = { navController.navigate(Routes.CLIENTS) },
            )
        }
        composable(Routes.SHOP_SETTINGS) {
            ShopSettingsScreen(
                activeShop = uiState.selectedShop,
                shopRepository = shopRepository,
                onBack = { navController.popBackStack(Routes.HOME, inclusive = false) },
            )
        }
        composable(Routes.NEW_BILL) {
            NewBillScreen(
                activeShop = uiState.selectedShop,
                onBack = { navController.popBackStack(Routes.HOME, inclusive = false) },
            )
        }
        composable(Routes.PARTS) {
            PartsScreen(
                activeShop = uiState.selectedShop,
                onBack = { navController.popBackStack(Routes.HOME, inclusive = false) },
            )
        }
        composable(Routes.PAST_BILLS) {
            PastBillsScreen(
                activeShop = uiState.selectedShop,
                onBack = { navController.popBackStack(Routes.HOME, inclusive = false) },
            )
        }
        composable(Routes.CLIENTS) {
            ClientsScreen(
                activeShop = uiState.selectedShop,
                onBack = { navController.popBackStack(Routes.HOME, inclusive = false) },
            )
        }
    }
}
