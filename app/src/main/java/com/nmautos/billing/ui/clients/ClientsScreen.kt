package com.nmautos.billing.ui.clients

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nmautos.billing.R
import com.nmautos.billing.domain.Shop
import com.nmautos.billing.ui.theme.PlaceholderModuleScaffold

@Composable
fun ClientsScreen(
    activeShop: Shop?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderModuleScaffold(
        title = stringResource(R.string.btn_contracts_clients),
        description = stringResource(R.string.placeholder_clients_msg),
        icon = Icons.Filled.Groups,
        activeShop = activeShop,
        onBack = onBack,
        modifier = modifier,
    )
}
