package com.nmautos.billing.ui.settings

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nmautos.billing.R
import com.nmautos.billing.data.repository.ShopRepository
import com.nmautos.billing.domain.Shop
import com.nmautos.billing.ui.theme.Dimens

@Composable
fun ShopSettingsScreen(
    activeShop: Shop?,
    shopRepository: ShopRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: ShopSettingsViewModel = viewModel(
        factory = ShopSettingsViewModel.Factory(shopRepository),
    )

    LaunchedEffect(activeShop?.id) {
        viewModel.loadShop(activeShop?.id)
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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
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
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(Dimens.TouchTargetMin)
                            .testTag("shop_settings_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_button),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(Dimens.IconSizeLarge),
                        )
                    }
                    Text(
                        text = stringResource(R.string.shop_settings_title),
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = Dimens.SmallSpacing),
                    )
                    if (uiState.prefix.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(Dimens.BadgeCornerRadius),
                            color = Color.Transparent,
                            border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier.padding(end = Dimens.SmallSpacing),
                        ) {
                            Text(
                                text = uiState.prefix,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier
                                    .padding(horizontal = Dimens.CardPadding, vertical = Dimens.SmallSpacing)
                                    .testTag("shop_settings_top_prefix_badge"),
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
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (uiState.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else {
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
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.TouchTargetMin),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Dimens.CardPadding, vertical = Dimens.CardPadding),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.shop_settings_prefix_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = uiState.prefix,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("shop_settings_readonly_prefix"),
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
                                value = uiState.name,
                                onValueChange = viewModel::onNameChange,
                                label = { Text(stringResource(R.string.shop_settings_name_label)) },
                                singleLine = true,
                                isError = uiState.nameError,
                                supportingText = if (uiState.nameError) {
                                    {
                                        Text(
                                            text = stringResource(R.string.shop_settings_name_required),
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                } else {
                                    null
                                },
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Dimens.TouchTargetMin)
                                    .testTag("shop_settings_name_input"),
                            )

                            OutlinedTextField(
                                value = uiState.ownerName,
                                onValueChange = viewModel::onOwnerNameChange,
                                label = { Text(stringResource(R.string.shop_settings_owner_name_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Dimens.TouchTargetMin)
                                    .testTag("shop_settings_owner_name_input"),
                            )

                            OutlinedTextField(
                                value = uiState.tagline,
                                onValueChange = viewModel::onTaglineChange,
                                label = { Text(stringResource(R.string.shop_settings_tagline_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Next,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Dimens.TouchTargetMin)
                                    .testTag("shop_settings_tagline_input"),
                            )

                            OutlinedTextField(
                                value = uiState.address,
                                onValueChange = viewModel::onAddressChange,
                                label = { Text(stringResource(R.string.shop_settings_address_label)) },
                                minLines = 2,
                                maxLines = 3,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Dimens.TouchTargetMin)
                                    .testTag("shop_settings_address_input"),
                            )

                            OutlinedTextField(
                                value = uiState.phone,
                                onValueChange = viewModel::onPhoneChange,
                                label = { Text(stringResource(R.string.shop_settings_phone_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Next,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Dimens.TouchTargetMin)
                                    .testTag("shop_settings_phone_input"),
                            )

                            OutlinedTextField(
                                value = uiState.ntnStrn,
                                onValueChange = viewModel::onNtnStrnChange,
                                label = { Text(stringResource(R.string.shop_settings_ntn_strn_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters,
                                    imeAction = ImeAction.Done,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Dimens.TouchTargetMin)
                                    .testTag("shop_settings_ntn_strn_input"),
                            )
                        }
                    }

                    if (uiState.savedNotice) {
                        Surface(
                            shape = RoundedCornerShape(Dimens.CardCornerRadius),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(Dimens.BorderMedium, MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.shop_settings_saved_msg),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .padding(Dimens.CardPadding)
                                    .testTag("shop_settings_saved_banner"),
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
                                text = uiState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(Dimens.CardPadding),
                            )
                        }
                    }

                    Button(
                        onClick = viewModel::save,
                        enabled = !uiState.isSaving,
                        shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Dimens.ButtonHeightPrimary)
                            .testTag("shop_settings_save_button"),
                    ) {
                        Text(
                            text = stringResource(
                                if (uiState.isSaving) R.string.shop_settings_saving else R.string.shop_settings_save_btn
                            ),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
    }
}
