package com.nmautos.billing.ui.billing

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nmautos.billing.R
import com.nmautos.billing.domain.Shop
import com.nmautos.billing.ui.theme.PlaceholderModuleScaffold

@Composable
fun NewBillScreen(
    activeShop: Shop?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderModuleScaffold(
        title = stringResource(R.string.btn_new_bill),
        description = stringResource(R.string.placeholder_new_bill_msg),
        icon = Icons.Filled.ReceiptLong,
        activeShop = activeShop,
        onBack = onBack,
        modifier = modifier,
    )
}
