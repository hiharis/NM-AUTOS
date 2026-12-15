package com.nmautos.billing.ui.pastbills

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nmautos.billing.R
import com.nmautos.billing.domain.Shop
import com.nmautos.billing.ui.theme.PlaceholderModuleScaffold

@Composable
fun PastBillsScreen(
    activeShop: Shop?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderModuleScaffold(
        title = stringResource(R.string.btn_past_bills),
        description = stringResource(R.string.placeholder_past_bills_msg),
        icon = Icons.Filled.History,
        activeShop = activeShop,
        onBack = onBack,
        modifier = modifier,
    )
}
