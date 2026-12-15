package com.nmautos.billing.ui.billing

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nmautos.billing.R
import com.nmautos.billing.data.db.AppDatabase
import com.nmautos.billing.data.repository.BillRepository
import com.nmautos.billing.domain.PartItem
import com.nmautos.billing.domain.PkrFormatter
import com.nmautos.billing.domain.Shop
import com.nmautos.billing.pdf.InvoicePdfData
import com.nmautos.billing.pdf.InvoicePdfGenerator
import com.nmautos.billing.pdf.InvoicePdfLineItem
import com.nmautos.billing.pdf.SavedInvoicePdf
import com.nmautos.billing.ui.theme.Dimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun NewBillScreen(
    activeShop: Shop?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current.applicationContext
    val billRepository = remember(context) {
        val db = AppDatabase.getInstance(context)
        BillRepository(
            db = db,
            billDao = db.billDao(),
            billItemDao = db.billItemDao(),
            shopDao = db.shopDao(),
            partDao = db.partDao(),
        )
    }
    val viewModel: NewBillViewModel = viewModel(
        factory = NewBillViewModel.Factory(billRepository),
    )

    LaunchedEffect(activeShop?.id) {
        viewModel.setActiveShopId(activeShop?.id)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view) {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            val previousLightStatusBars = controller?.isAppearanceLightStatusBars
            controller?.isAppearanceLightStatusBars = false
            onDispose {
                if (previousLightStatusBars != null) {
                    controller.isAppearanceLightStatusBars = previousLightStatusBars
                }
            }
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val finalizedNumber = uiState.finalizedBillNumber

    when {
        finalizedNumber != null -> {
            val pdfData = remember(finalizedNumber, activeShop, uiState) {
                val discount = uiState.discountInput.trim().toLongOrNull() ?: 0L
                val addition = uiState.additionInput.trim().toLongOrNull() ?: 0L
                val labor = uiState.laborInput.trim().takeIf { it.isNotEmpty() }?.toLong()
                InvoicePdfData(
                    shopName = activeShop?.name ?: "",
                    shopPrefix = activeShop?.prefix ?: "",
                    ownerName = null,
                    tagline = "",
                    address = "",
                    phone = "",
                    billNumber = finalizedNumber,
                    date = uiState.dateText,
                    customerName = uiState.customerName.trim().ifEmpty { BillRepository.DEFAULT_CUSTOMER_NAME },
                    items = uiState.items.map { item ->
                        InvoicePdfLineItem(
                            qty = item.quantity,
                            name = item.partName,
                            unitPrice = item.unitPricePkr,
                            lineTotal = item.lineTotalPkr,
                        )
                    },
                    subtotal = uiState.subtotalPkr,
                    adjustment = addition - discount,
                    labor = labor,
                    total = uiState.totalPkr,
                )
            }
            FinalizedBillScreen(
                activeShop = activeShop,
                billNumber = finalizedNumber,
                pdfData = pdfData,
                onGoHome = onBack,
                modifier = modifier,
            )
        }

        uiState.showItemPicker -> {
            BillItemPickerScreen(
                activeShop = activeShop,
                searchQuery = uiState.itemSearchQuery,
                totalPartsCount = uiState.totalShopPartsCount,
                parts = uiState.filteredParts,
                billItems = uiState.items,
                alreadyInInventoryNotice = uiState.alreadyInInventoryNotice,
                onSearchQueryChange = viewModel::onItemSearchQueryChange,
                onSelectPart = viewModel::addPartToBill,
                onDecrementPart = viewModel::decrementPartInBill,
                onAddCustomItem = viewModel::addCustomItem,
                onBack = viewModel::closeItemPicker,
                modifier = modifier,
            )
        }

        else -> {
            RetailBillFormScreen(
                activeShop = activeShop,
                uiState = uiState,
                onBack = onBack,
                onCustomerNameChange = viewModel::onCustomerNameChange,
                onOpenItemPicker = viewModel::openItemPicker,
                onIncrementQty = viewModel::incrementQty,
                onDecrementQty = viewModel::decrementQty,
                onRemoveItem = viewModel::removeItem,
                onLaborChange = viewModel::onLaborChange,
                onDiscountChange = viewModel::onDiscountChange,
                onAdditionChange = viewModel::onAdditionChange,
                onSaveDraft = viewModel::saveDraft,
                onFinalize = viewModel::finalizeBill,
                modifier = modifier,
            )
        }
    }

    val pendingSave = uiState.pendingInventorySave
    if (pendingSave != null) {
        SaveCustomPartToInventoryDialog(
            partName = pendingSave.name,
            isSaving = uiState.isSavingToInventory,
            onConfirmYes = viewModel::confirmSaveToInventory,
            onDismissNo = viewModel::dismissSaveToInventory,
        )
    }
}

@Composable
private fun BillTopBar(
    title: String,
    activeShop: Shop?,
    onBack: (() -> Unit)?,
) {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = Dimens.BorderThick * 2,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = Dimens.SmallSpacing, vertical = Dimens.ItemSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(Dimens.TouchTargetMin)
                        .testTag("top_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back_button),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(Dimens.IconSizeLarge),
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(Dimens.ItemSpacing))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = Dimens.SmallSpacing),
            ) {
                Text(
                    text = title,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (activeShop != null) {
                    Text(
                        text = activeShop.name,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (activeShop != null) {
                Surface(
                    shape = RoundedCornerShape(Dimens.BadgeCornerRadius),
                    color = Color.Transparent,
                    border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.padding(end = Dimens.SmallSpacing),
                ) {
                    Text(
                        text = activeShop.prefix,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = Dimens.CardPadding, vertical = Dimens.SmallSpacing),
                    )
                }
            }
        }
    }
}

@Composable
private fun RetailBillFormScreen(
    activeShop: Shop?,
    uiState: NewBillUiState,
    onBack: () -> Unit,
    onCustomerNameChange: (String) -> Unit,
    onOpenItemPicker: () -> Unit,
    onIncrementQty: (Long) -> Unit,
    onDecrementQty: (Long) -> Unit,
    onRemoveItem: (Long) -> Unit,
    onLaborChange: (String) -> Unit,
    onDiscountChange: (String) -> Unit,
    onAdditionChange: (String) -> Unit,
    onSaveDraft: () -> Unit,
    onFinalize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            BillTopBar(
                title = stringResource(R.string.new_bill_title),
                activeShop = activeShop,
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = Dimens.MaxContentWidth)
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SectionSpacing),
            ) {
                Surface(
                    shape = RoundedCornerShape(Dimens.CardCornerRadius),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.CardPadding),
                        verticalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
                    ) {
                        OutlinedTextField(
                            value = uiState.customerName,
                            onValueChange = onCustomerNameChange,
                            label = { Text(stringResource(R.string.bill_field_to)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Done,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Dimens.TouchTargetMin)
                                .testTag("bill_customer_input"),
                        )

                        Surface(
                            shape = RoundedCornerShape(Dimens.BadgeCornerRadius),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Dimens.TouchTargetMin),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Dimens.CardPadding, vertical = Dimens.ItemSpacing),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.bill_field_date),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = uiState.dateText,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("bill_date_text"),
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onOpenItemPicker,
                    enabled = activeShop != null,
                    shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dimens.ButtonHeightPrimary)
                        .testTag("bill_add_item_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.IconSizeMedium),
                    )
                    Spacer(modifier = Modifier.width(Dimens.SmallSpacing))
                    Text(
                        text = stringResource(R.string.bill_add_item_btn),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                Text(
                    text = "${stringResource(R.string.bill_items_header)} (${uiState.items.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                if (uiState.items.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(Dimens.CardCornerRadius),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.bill_empty_items),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Dimens.ScreenPadding),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing)) {
                        uiState.items.forEach { item ->
                            BillItemRowCard(
                                item = item,
                                onIncrement = { onIncrementQty(item.lineId) },
                                onDecrement = { onDecrementQty(item.lineId) },
                                onDelete = { onRemoveItem(item.lineId) },
                            )
                        }
                    }
                }

                if (uiState.alreadyInInventoryNotice) {
                    Surface(
                        shape = RoundedCornerShape(Dimens.CardCornerRadius),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.bill_already_in_inventory),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .padding(Dimens.CardPadding)
                                .testTag("bill_already_in_inventory_banner"),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(Dimens.CardCornerRadius),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.CardPadding),
                        verticalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
                    ) {
                        OutlinedTextField(
                            value = uiState.laborInput,
                            onValueChange = onLaborChange,
                            label = { Text(stringResource(R.string.bill_labor_label)) },
                            placeholder = { Text(stringResource(R.string.bill_labor_hint)) },
                            prefix = { Text("Rs ") },
                            singleLine = true,
                            isError = uiState.laborError != null,
                            supportingText = uiState.laborError?.let { err ->
                                { Text(text = err, color = MaterialTheme.colorScheme.error) }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Dimens.TouchTargetMin)
                                .testTag("bill_labor_input"),
                        )

                        OutlinedTextField(
                            value = uiState.discountInput,
                            onValueChange = onDiscountChange,
                            label = { Text(stringResource(R.string.bill_discount_label)) },
                            prefix = { Text("Rs ") },
                            singleLine = true,
                            isError = uiState.discountError != null,
                            supportingText = uiState.discountError?.let { err ->
                                { Text(text = err, color = MaterialTheme.colorScheme.error) }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Dimens.TouchTargetMin)
                                .testTag("bill_discount_input"),
                        )

                        OutlinedTextField(
                            value = uiState.additionInput,
                            onValueChange = onAdditionChange,
                            label = { Text(stringResource(R.string.bill_addition_label)) },
                            prefix = { Text("Rs ") },
                            singleLine = true,
                            isError = uiState.additionError != null,
                            supportingText = uiState.additionError?.let { err ->
                                { Text(text = err, color = MaterialTheme.colorScheme.error) }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Dimens.TouchTargetMin)
                                .testTag("bill_addition_input"),
                        )

                        HorizontalDivider(
                            thickness = Dimens.BorderThin,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.bill_subtotal_label),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = PkrFormatter.format(uiState.subtotalPkr),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("bill_subtotal_text"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.bill_total_label),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = PkrFormatter.format(uiState.totalPkr),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("bill_total_text"),
                            )
                        }
                    }
                }

                if (uiState.draftSavedNotice) {
                    Surface(
                        shape = RoundedCornerShape(Dimens.CardCornerRadius),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.bill_draft_saved_msg),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .padding(Dimens.CardPadding)
                                .testTag("bill_draft_saved_banner"),
                        )
                    }
                }

                if (uiState.errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(Dimens.CardCornerRadius),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(Dimens.CardPadding),
                        )
                    }
                }

                OutlinedButton(
                    onClick = onSaveDraft,
                    enabled = uiState.canSubmit,
                    shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                    border = BorderStroke(
                        Dimens.BorderThick,
                        if (uiState.canSubmit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dimens.TouchTargetMin)
                        .testTag("bill_save_draft_button"),
                ) {
                    Text(
                        text = stringResource(R.string.bill_save_draft_btn),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                Button(
                    onClick = onFinalize,
                    enabled = uiState.canSubmit,
                    shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dimens.ButtonHeightPrimary)
                        .testTag("bill_finalize_button"),
                ) {
                    Text(
                        text = if (uiState.isSaving) "Saving…" else stringResource(R.string.bill_finalize_btn),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun BillItemRowCard(
    item: BillLineUiItem,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(Dimens.CardCornerRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bill_item_row_${item.lineId}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.partName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Unit: ${PkrFormatter.format(item.unitPricePkr)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = PkrFormatter.format(item.lineTotalPkr),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
                ) {
                    OutlinedButton(
                        onClick = onDecrement,
                        enabled = item.quantity > 1,
                        shape = RoundedCornerShape(Dimens.BadgeCornerRadius),
                        contentPadding = PaddingValues(Dimens.SmallSpacing),
                        border = BorderStroke(
                            Dimens.BorderMedium,
                            if (item.quantity > 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .size(Dimens.TouchTargetMin)
                            .testTag("bill_qty_minus_${item.lineId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = stringResource(R.string.bill_decrease_qty),
                        )
                    }

                    Text(
                        text = "${item.quantity}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("bill_qty_value_${item.lineId}"),
                    )

                    Button(
                        onClick = onIncrement,
                        shape = RoundedCornerShape(Dimens.BadgeCornerRadius),
                        contentPadding = PaddingValues(Dimens.SmallSpacing),
                        modifier = Modifier
                            .size(Dimens.TouchTargetMin)
                            .testTag("bill_qty_plus_${item.lineId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.bill_increase_qty),
                        )
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(Dimens.TouchTargetMin)
                        .testTag("bill_delete_item_${item.lineId}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.bill_delete_item),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(Dimens.IconSizeLarge),
                    )
                }
            }
        }
    }
}

@Composable
private fun BillItemPickerScreen(
    activeShop: Shop?,
    searchQuery: String,
    totalPartsCount: Int,
    parts: List<PartItem>,
    billItems: List<BillLineUiItem>,
    alreadyInInventoryNotice: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectPart: (PartItem) -> Unit,
    onDecrementPart: (Long) -> Unit,
    onAddCustomItem: (name: String, quantity: Int, sellingPricePkr: Long, purchasePricePkr: Long?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    var showCustomItemDialog by remember { mutableStateOf(false) }

    val partQuantities = remember(billItems) {
        buildMap<Long, Int> {
            billItems.forEach { item ->
                val pid = item.partId
                if (pid != null) {
                    put(pid, (get(pid) ?: 0) + item.quantity)
                }
            }
        }
    }
    val totalAddedCount = remember(billItems) { billItems.sumOf { it.quantity } }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            BillTopBar(
                title = stringResource(R.string.bill_pick_item_title),
                activeShop = activeShop,
                onBack = onBack,
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                border = BorderStroke(Dimens.BorderThin, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.ItemSpacing),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = Dimens.MaxContentWidth)
                            .heightIn(min = Dimens.TouchTargetMin),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (totalAddedCount == 1) {
                                stringResource(R.string.bill_picker_one_item_added)
                            } else {
                                stringResource(R.string.bill_picker_many_items_added, totalAddedCount)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bill_picker_added_count"),
                        )
                        Spacer(modifier = Modifier.width(Dimens.ItemSpacing))
                        Button(
                            onClick = onBack,
                            shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .heightIn(min = Dimens.TouchTargetMin)
                                .testTag("bill_picker_done_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.bill_picker_done_btn),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = Dimens.SmallSpacing),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = Dimens.MaxContentWidth)
                    .padding(horizontal = Dimens.ScreenPadding),
            ) {
                Spacer(modifier = Modifier.height(Dimens.ItemSpacing))

                OutlinedButton(
                    onClick = { showCustomItemDialog = true },
                    shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                    border = BorderStroke(Dimens.BorderThick, MaterialTheme.colorScheme.primary),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dimens.TouchTargetMin)
                        .testTag("bill_custom_item_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.IconSizeMedium),
                    )
                    Spacer(modifier = Modifier.width(Dimens.SmallSpacing))
                    Text(
                        text = stringResource(R.string.bill_custom_item_btn),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                if (alreadyInInventoryNotice) {
                    Spacer(modifier = Modifier.height(Dimens.SmallSpacing))
                    Surface(
                        shape = RoundedCornerShape(Dimens.CardCornerRadius),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.bill_already_in_inventory),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .padding(Dimens.CardPadding)
                                .testTag("bill_picker_already_in_inventory_banner"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(Dimens.ItemSpacing))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.parts_search_placeholder)) },
                    leadingIcon = {
                        Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.size(Dimens.TouchTargetMin),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.parts_clear_search),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(Dimens.CardCornerRadius),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.TouchTargetMin)
                        .testTag("bill_item_search_input"),
                )

                Spacer(modifier = Modifier.height(Dimens.SmallSpacing))

                val countLabel = if (parts.size == 1) "1 part" else "${parts.size} parts"
                val countText = if (searchQuery.isNotBlank() && parts.size != totalPartsCount) {
                    "$countLabel (of $totalPartsCount)"
                } else {
                    countLabel
                }
                Text(
                    text = countText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(Dimens.SmallSpacing))

                if (parts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(
                                if (searchQuery.isNotBlank()) R.string.parts_no_matches_title else R.string.parts_empty_title
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("bill_picker_parts_list"),
                        contentPadding = PaddingValues(bottom = Dimens.ScreenPadding),
                        verticalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
                    ) {
                        items(items = parts, key = { it.id }) { part ->
                            val qtyInBill = partQuantities[part.id] ?: 0
                            Surface(
                                onClick = { onSelectPart(part) },
                                shape = RoundedCornerShape(Dimens.CardCornerRadius),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    if (qtyInBill > 0) Dimens.BorderThick else Dimens.BorderMedium,
                                    if (qtyInBill > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Dimens.TouchTargetMin)
                                    .testTag("bill_picker_part_${part.id}"),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.CardPadding),
                                    verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = part.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            part.aliases.firstOrNull()?.let { alias ->
                                                Text(
                                                    text = alias,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Text(
                                            text = PkrFormatter.format(part.unitPricePkr),
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (qtyInBill > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(Dimens.BadgeCornerRadius),
                                                color = MaterialTheme.colorScheme.primary,
                                            ) {
                                                Text(
                                                    text = "x$qtyInBill",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier
                                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                                        .testTag("bill_picker_qty_badge_${part.id}"),
                                                )
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.width(1.dp))
                                        }

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            OutlinedButton(
                                                onClick = { onDecrementPart(part.id) },
                                                enabled = qtyInBill > 0,
                                                shape = RoundedCornerShape(Dimens.BadgeCornerRadius),
                                                contentPadding = PaddingValues(0.dp),
                                                border = BorderStroke(
                                                    Dimens.BorderMedium,
                                                    if (qtyInBill > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                ),
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("bill_picker_minus_${part.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Remove,
                                                    contentDescription = stringResource(R.string.bill_decrease_qty),
                                                )
                                            }

                                            Button(
                                                onClick = { onSelectPart(part) },
                                                shape = RoundedCornerShape(Dimens.BadgeCornerRadius),
                                                contentPadding = PaddingValues(0.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                                ),
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("bill_picker_plus_${part.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Add,
                                                    contentDescription = stringResource(R.string.bill_increase_qty),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomItemDialog) {
        CustomItemDialog(
            onDismiss = { showCustomItemDialog = false },
            onAdd = { name, qty, sellingPrice, purchasePrice ->
                showCustomItemDialog = false
                onAddCustomItem(name, qty, sellingPrice, purchasePrice)
            },
        )
    }
}

@Composable
private fun CustomItemDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, quantity: Int, sellingPricePkr: Long, purchasePricePkr: Long?) -> Unit,
) {
    var nameInput by remember { mutableStateOf("") }
    var qtyInput by remember { mutableStateOf("1") }
    var sellingPriceInput by remember { mutableStateOf("") }
    var purchasePriceInput by remember { mutableStateOf("") }

    var nameErrorRes by remember { mutableStateOf<Int?>(null) }
    var qtyErrorRes by remember { mutableStateOf<Int?>(null) }
    var sellingErrorRes by remember { mutableStateOf<Int?>(null) }
    var purchaseErrorRes by remember { mutableStateOf<Int?>(null) }

    fun validateName(raw: String): Int? =
        if (raw.trim().isEmpty()) R.string.bill_custom_err_name_required else null

    fun validateQty(raw: String): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return R.string.bill_custom_err_qty_required
        if (trimmed.startsWith("-")) return R.string.bill_custom_err_qty_min
        if (!trimmed.all { it.isDigit() }) return R.string.bill_custom_err_qty_whole
        val parsed = trimmed.toIntOrNull()
        if (parsed == null || parsed < 1) return R.string.bill_custom_err_qty_min
        return null
    }

    fun validateSelling(raw: String): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return R.string.bill_custom_err_selling_required
        if (trimmed.startsWith("-")) return R.string.bill_custom_err_selling_negative
        if (!trimmed.all { it.isDigit() }) return R.string.bill_custom_err_selling_whole
        if (trimmed.toLongOrNull() == null) return R.string.bill_custom_err_selling_large
        return null
    }

    fun validatePurchase(raw: String): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("-")) return R.string.bill_custom_err_purchase_negative
        if (!trimmed.all { it.isDigit() }) return R.string.bill_custom_err_purchase_whole
        if (trimmed.toLongOrNull() == null) return R.string.bill_custom_err_purchase_large
        return null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.bill_custom_item_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
            ) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        nameErrorRes = validateName(it)
                    },
                    label = { Text(stringResource(R.string.bill_custom_item_name_label)) },
                    singleLine = true,
                    isError = nameErrorRes != null,
                    supportingText = nameErrorRes?.let { res ->
                        { Text(text = stringResource(res), color = MaterialTheme.colorScheme.error) }
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.TouchTargetMin)
                        .testTag("custom_item_name_input"),
                )

                OutlinedTextField(
                    value = qtyInput,
                    onValueChange = {
                        qtyInput = it
                        qtyErrorRes = validateQty(it)
                    },
                    label = { Text(stringResource(R.string.bill_custom_item_qty_label)) },
                    singleLine = true,
                    isError = qtyErrorRes != null,
                    supportingText = qtyErrorRes?.let { res ->
                        { Text(text = stringResource(res), color = MaterialTheme.colorScheme.error) }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.TouchTargetMin)
                        .testTag("custom_item_qty_input"),
                )

                OutlinedTextField(
                    value = sellingPriceInput,
                    onValueChange = {
                        sellingPriceInput = it
                        sellingErrorRes = validateSelling(it)
                    },
                    label = { Text(stringResource(R.string.bill_custom_item_selling_price_label)) },
                    prefix = { Text("Rs ") },
                    singleLine = true,
                    isError = sellingErrorRes != null,
                    supportingText = sellingErrorRes?.let { res ->
                        { Text(text = stringResource(res), color = MaterialTheme.colorScheme.error) }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.TouchTargetMin)
                        .testTag("custom_item_selling_price_input"),
                )

                OutlinedTextField(
                    value = purchasePriceInput,
                    onValueChange = {
                        purchasePriceInput = it
                        purchaseErrorRes = validatePurchase(it)
                    },
                    label = { Text(stringResource(R.string.bill_custom_item_purchase_price_label)) },
                    prefix = { Text("Rs ") },
                    singleLine = true,
                    isError = purchaseErrorRes != null,
                    supportingText = purchaseErrorRes?.let { res ->
                        { Text(text = stringResource(res), color = MaterialTheme.colorScheme.error) }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.TouchTargetMin)
                        .testTag("custom_item_purchase_price_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val nErr = validateName(nameInput)
                    val qErr = validateQty(qtyInput)
                    val sErr = validateSelling(sellingPriceInput)
                    val pErr = validatePurchase(purchasePriceInput)
                    nameErrorRes = nErr
                    qtyErrorRes = qErr
                    sellingErrorRes = sErr
                    purchaseErrorRes = pErr
                    if (nErr == null && qErr == null && sErr == null && pErr == null) {
                        val qty = qtyInput.trim().toInt()
                        val selling = sellingPriceInput.trim().toLong()
                        val purchase = purchasePriceInput.trim().takeIf { it.isNotEmpty() }?.toLong()
                        onAdd(nameInput.trim(), qty, selling, purchase)
                    }
                },
                shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .heightIn(min = Dimens.TouchTargetMin)
                    .testTag("custom_item_add_button"),
            ) {
                Text(
                    text = stringResource(R.string.bill_custom_item_add_btn),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .heightIn(min = Dimens.TouchTargetMin)
                    .testTag("custom_item_cancel_button"),
            ) {
                Text(
                    text = stringResource(R.string.cancel),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
    )
}

@Composable
private fun SaveCustomPartToInventoryDialog(
    partName: String,
    isSaving: Boolean,
    onConfirmYes: () -> Unit,
    onDismissNo: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismissNo() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.bill_save_to_inventory_title, partName),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmYes,
                enabled = !isSaving,
                shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .heightIn(min = Dimens.TouchTargetMin)
                    .testTag("save_to_inventory_yes_button"),
            ) {
                Text(
                    text = stringResource(R.string.bill_save_to_inventory_yes),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismissNo,
                enabled = !isSaving,
                shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .heightIn(min = Dimens.TouchTargetMin)
                    .testTag("save_to_inventory_no_button"),
            ) {
                Text(
                    text = stringResource(R.string.bill_save_to_inventory_no),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
    )
}

@Composable
private fun FinalizedBillScreen(
    activeShop: Shop?,
    billNumber: String,
    pdfData: InvoicePdfData,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onGoHome() }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val pdfGenerator = remember { InvoicePdfGenerator() }

    var cachedPdfFile by remember(billNumber) { mutableStateOf<File?>(null) }
    var resolvedShopName by remember(billNumber) { mutableStateOf(pdfData.shopName) }
    var previewPages by remember(billNumber) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isRenderingPreview by remember(billNumber) { mutableStateOf(true) }
    var previewError by remember(billNumber) { mutableStateOf<String?>(null) }

    var isDownloading by remember(billNumber) { mutableStateOf(false) }
    var savedPdf by remember(billNumber) { mutableStateOf<SavedInvoicePdf?>(null) }
    var downloadError by remember(billNumber) { mutableStateOf<String?>(null) }

    val trackedBitmaps = remember { mutableListOf<Bitmap>() }
    DisposableEffect(Unit) {
        onDispose {
            trackedBitmaps.forEach { bitmap ->
                if (!bitmap.isRecycled) bitmap.recycle()
            }
            trackedBitmaps.clear()
        }
    }

    suspend fun resolveInvoicePdfData(): InvoicePdfData {
        val shopEntity = activeShop?.id?.let { id ->
            AppDatabase.getInstance(context.applicationContext)
                .shopDao()
                .getShopById(id)
        }
        return pdfData.copy(
            shopName = shopEntity?.name ?: pdfData.shopName,
            shopPrefix = shopEntity?.prefix ?: activeShop?.prefix.orEmpty(),
            ownerName = shopEntity?.ownerName,
            tagline = shopEntity?.tagline ?: "",
            address = shopEntity?.address ?: "",
            phone = shopEntity?.phone ?: "",
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            BillTopBar(
                title = stringResource(R.string.new_bill_title),
                activeShop = activeShop,
                onBack = null,
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val density = LocalDensity.current
            val targetRenderWidthPx = remember(maxWidth, density) {
                val contentDp = minOf(maxWidth, Dimens.MaxContentWidth) - (Dimens.ScreenPadding * 2)
                with(density) { contentDp.roundToPx() }.coerceIn(320, 1440)
            }

            LaunchedEffect(billNumber, activeShop?.id) {
                isRenderingPreview = true
                previewError = null
                try {
                    val file = withContext(Dispatchers.IO) {
                        val resolved = resolveInvoicePdfData()
                        resolvedShopName = resolved.shopName
                        pdfGenerator.generateToCache(context, resolved)
                    }
                    cachedPdfFile = file

                    val bitmaps = withContext(Dispatchers.IO) {
                        renderPdfPagesToBitmaps(file, targetRenderWidthPx)
                    }
                    trackedBitmaps.addAll(bitmaps)
                    previewPages = bitmaps
                } catch (e: Exception) {
                    previewError = context.getString(
                        R.string.bill_pdf_preview_error,
                        e.message ?: "Unknown error",
                    )
                } finally {
                    isRenderingPreview = false
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = Dimens.MaxContentWidth)
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SectionSpacing),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(Dimens.CardCornerRadius),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.CardPadding),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(Dimens.IconSizeLarge),
                        )
                        Spacer(modifier = Modifier.width(Dimens.ItemSpacing))
                        Text(
                            text = stringResource(R.string.bill_finalized_heading, billNumber),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("bill_saved_heading"),
                        )
                    }
                }

                when {
                    isRenderingPreview -> {
                        Surface(
                            shape = RoundedCornerShape(Dimens.CardCornerRadius),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = stringResource(R.string.bill_pdf_loading_preview),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    previewError != null -> {
                        Surface(
                            shape = RoundedCornerShape(Dimens.CardCornerRadius),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = previewError.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(Dimens.CardPadding)
                                    .testTag("bill_pdf_preview_error_text"),
                            )
                        }
                    }

                    previewPages.isNotEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bill_pdf_preview_pages"),
                            verticalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
                        ) {
                            previewPages.forEachIndexed { index, bitmap ->
                                Surface(
                                    shape = RoundedCornerShape(Dimens.BadgeCornerRadius),
                                    color = Color.White,
                                    shadowElevation = 2.dp,
                                    border = BorderStroke(Dimens.BorderThin, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = stringResource(R.string.bill_pdf_page_desc, index + 1),
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("bill_pdf_preview_page_${index + 1}"),
                                    )
                                }
                            }
                        }
                    }
                }

                val currentSavedPdf = savedPdf
                if (currentSavedPdf != null) {
                    Surface(
                        shape = RoundedCornerShape(Dimens.CardCornerRadius),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Dimens.CardPadding),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(
                                    if (currentSavedPdf.savedToPublicDownloads) {
                                        R.string.bill_pdf_saved_downloads
                                    } else {
                                        R.string.bill_pdf_saved_documents
                                    }
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("bill_pdf_saved_banner"),
                            )
                            Spacer(modifier = Modifier.width(Dimens.ItemSpacing))
                            Button(
                                onClick = {
                                    downloadError = null
                                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(currentSavedPdf.uri, "application/pdf")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    try {
                                        context.startActivity(viewIntent)
                                    } catch (_: ActivityNotFoundException) {
                                        downloadError = context.getString(R.string.bill_pdf_no_viewer)
                                    }
                                },
                                shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary,
                                ),
                                modifier = Modifier
                                    .heightIn(min = Dimens.TouchTargetMin)
                                    .testTag("bill_open_pdf_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(Dimens.IconSizeMedium),
                                )
                                Spacer(modifier = Modifier.width(Dimens.SmallSpacing))
                                Text(
                                    text = stringResource(R.string.bill_pdf_open_btn),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                    }
                }

                if (downloadError != null) {
                    Surface(
                        shape = RoundedCornerShape(Dimens.CardCornerRadius),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = downloadError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Dimens.CardPadding)
                                .testTag("bill_pdf_status_text"),
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (isDownloading) return@OutlinedButton
                        isDownloading = true
                        downloadError = null
                        coroutineScope.launch {
                            try {
                                val saved = withContext(Dispatchers.IO) {
                                    val existingCached = cachedPdfFile?.takeIf { it.exists() }
                                    val fileToCopy = if (existingCached != null) {
                                        existingCached
                                    } else {
                                        val resolved = resolveInvoicePdfData()
                                        resolvedShopName = resolved.shopName
                                        pdfGenerator.generateToCache(context, resolved).also {
                                            cachedPdfFile = it
                                        }
                                    }
                                    pdfGenerator.copyCachedPdfToDownloads(
                                        context = context,
                                        cachedFile = fileToCopy,
                                        billNumber = billNumber,
                                        shopName = resolvedShopName,
                                    )
                                }
                                savedPdf = saved
                            } catch (e: Exception) {
                                downloadError = context.getString(
                                    R.string.bill_pdf_error,
                                    e.message ?: "Unknown error",
                                )
                            } finally {
                                isDownloading = false
                            }
                        }
                    },
                    enabled = !isDownloading,
                    shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                    border = BorderStroke(Dimens.BorderThick, MaterialTheme.colorScheme.primary),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dimens.TouchTargetMin)
                        .testTag("bill_download_pdf_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.IconSizeMedium),
                    )
                    Spacer(modifier = Modifier.width(Dimens.SmallSpacing))
                    Text(
                        text = stringResource(
                            if (isDownloading) R.string.bill_downloading_pdf else R.string.bill_download_pdf_btn
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                Button(
                    onClick = onGoHome,
                    shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dimens.ButtonHeightPrimary)
                        .testTag("bill_home_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Home,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.IconSizeMedium),
                    )
                    Spacer(modifier = Modifier.width(Dimens.SmallSpacing))
                    Text(
                        text = stringResource(R.string.bill_home_btn),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

private fun renderPdfPagesToBitmaps(
    pdfFile: File,
    targetWidthPx: Int,
): List<Bitmap> {
    val pages = mutableListOf<Bitmap>()
    ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
        PdfRenderer(pfd).use { renderer ->
            for (pageIndex in 0 until renderer.pageCount) {
                renderer.openPage(pageIndex).use { page ->
                    val width = targetWidthPx.coerceAtLeast(320)
                    val height = ((width.toFloat() / page.width.toFloat()) * page.height.toFloat())
                        .toInt()
                        .coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    pages.add(bitmap)
                }
            }
        }
    }
    return pages
}
