package com.nmautos.billing.ui.parts

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nmautos.billing.R
import com.nmautos.billing.domain.Shop
import com.nmautos.billing.ui.theme.PlaceholderModuleScaffold

@Composable
fun PartsScreen(
    activeShop: Shop?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderModuleScaffold(
        title = stringResource(R.string.btn_parts_inventory),
        description = stringResource(R.string.placeholder_parts_msg),
        icon = Icons.Filled.Build,
        activeShop = activeShop,
        onBack = onBack,
        modifier = modifier,
    )
}
