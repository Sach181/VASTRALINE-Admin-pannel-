package com.example.components.ui

import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.lib.ToastMessage
import com.example.lib.ToastType
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSemanticColors

enum class ButtonVariant {
    PRIMARY,
    SECONDARY,
    OUTLINE,
    APPROVE,
    DESTRUCTIVE,
}

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    testTag: String? = null,
) {
    val semantic = LocalSemanticColors.current
    val baseModifier = if (testTag != null) modifier.testTag(testTag) else modifier
    val content: @Composable RowScope.() -> Unit = {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = LocalContentColor.current,
            )
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

    when (variant) {
        ButtonVariant.PRIMARY -> Button(
            onClick = onClick,
            enabled = enabled && !loading,
            modifier = baseModifier.heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.small,
            content = content,
        )
        ButtonVariant.SECONDARY -> FilledTonalButton(
            onClick = onClick,
            enabled = enabled && !loading,
            modifier = baseModifier.heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.small,
            content = content,
        )
        ButtonVariant.OUTLINE -> OutlinedButton(
            onClick = onClick,
            enabled = enabled && !loading,
            modifier = baseModifier.heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            content = content,
        )
        ButtonVariant.APPROVE -> Button(
            onClick = onClick,
            enabled = enabled && !loading,
            modifier = baseModifier.heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(
                containerColor = semantic.success,
                contentColor = Color.White,
            ),
            content = content,
        )
        ButtonVariant.DESTRUCTIVE -> Button(
            onClick = onClick,
            enabled = enabled && !loading,
            modifier = baseModifier.heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(
                containerColor = semantic.danger,
                contentColor = Color.White,
            ),
            content = content,
        )
    }
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    error: String? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    val mod = if (testTag != null) modifier.testTag(testTag) else modifier
    Column(modifier = mod) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = if (placeholder.isNotEmpty()) {
                { Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else null,
            isError = error != null,
            leadingIcon = leadingIcon?.let {
                { Icon(it, contentDescription = null, modifier = Modifier.size(18.dp)) }
            },
            trailingIcon = trailingIcon,
            singleLine = singleLine,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions,
            enabled = enabled,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        )
        if (error != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
fun AppSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = "search_input",
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = "Search",
                modifier = Modifier.size(18.dp),
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear search",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> AppSelectDropdown(
    label: String,
    selected: T,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        ExposedDropdownMenuBox(
            expanded = expanded && enabled,
            onExpandedChange = { if (enabled) expanded = !expanded },
        ) {
            OutlinedTextField(
                value = optionLabel(selected),
                onValueChange = {},
                readOnly = true,
                enabled = enabled,
                label = { Text(label) },
                isError = error != null,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth(),
            )
            ExposedDropdownMenu(
                expanded = expanded && enabled,
                onDismissRequest = { expanded = false },
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(optionLabel(option)) },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        },
                    )
                }
            }
        }
        if (error != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
fun ImagePlaceholder(
    label: String = "No Image",
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, semantic.borderSubtle, MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(4.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Checkroom,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

enum class BadgeTone {
    SUCCESS,
    WARNING,
    INFO,
    DANGER,
    NEUTRAL,
}

@Composable
fun StatusBadge(
    label: String,
    tone: BadgeTone,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    val (fg, bg) = when (tone) {
        BadgeTone.SUCCESS -> semantic.success to semantic.successContainer
        BadgeTone.WARNING -> semantic.warning to semantic.warningContainer
        BadgeTone.INFO -> semantic.info to semantic.infoContainer
        BadgeTone.DANGER -> semantic.danger to semantic.dangerContainer
        BadgeTone.NEUTRAL -> semantic.neutral to semantic.neutralContainer
    }
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(fg),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

fun OrderStatus.badgeTone(): BadgeTone = when (this) {
    OrderStatus.PLACED -> BadgeTone.NEUTRAL
    OrderStatus.PACKED -> BadgeTone.WARNING
    OrderStatus.SHIPPED -> BadgeTone.INFO
    OrderStatus.DELIVERED -> BadgeTone.SUCCESS
    OrderStatus.CANCELLED, OrderStatus.RTO, OrderStatus.RETURNED -> BadgeTone.DANGER
}

fun ProductPublishStatus.badgeTone(): BadgeTone = when (this) {
    ProductPublishStatus.PUBLISHED -> BadgeTone.SUCCESS
    ProductPublishStatus.SCHEDULED -> BadgeTone.WARNING
    ProductPublishStatus.DRAFT -> BadgeTone.NEUTRAL
}

fun ReturnStatus.badgeTone(): BadgeTone = when (this) {
    ReturnStatus.PENDING -> BadgeTone.WARNING
    ReturnStatus.APPROVED, ReturnStatus.REFUNDED -> BadgeTone.SUCCESS
    ReturnStatus.EXCHANGED -> BadgeTone.INFO
    ReturnStatus.REJECTED -> BadgeTone.DANGER
}

fun SettlementStatus.badgeTone(): BadgeTone = when (this) {
    SettlementStatus.SETTLED -> BadgeTone.SUCCESS
    SettlementStatus.PROCESSING -> BadgeTone.WARNING
    SettlementStatus.ON_HOLD -> BadgeTone.DANGER
}

fun CodRemittanceStatus.badgeTone(): BadgeTone = when (this) {
    CodRemittanceStatus.RECEIVED -> BadgeTone.SUCCESS
    CodRemittanceStatus.PENDING -> BadgeTone.WARNING
}

fun ReviewStatus.badgeTone(): BadgeTone = when (this) {
    ReviewStatus.APPROVED -> BadgeTone.SUCCESS
    ReviewStatus.PENDING -> BadgeTone.WARNING
    ReviewStatus.HIDDEN -> BadgeTone.DANGER
}

fun SalesChannel.badgeTone(): BadgeTone = when (this) {
    SalesChannel.WEBSITE -> BadgeTone.INFO
    SalesChannel.FLIPKART -> BadgeTone.WARNING
    SalesChannel.AMAZON -> BadgeTone.NEUTRAL
    SalesChannel.MEESHO -> BadgeTone.SUCCESS
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val semantic = LocalSemanticColors.current
    val base = modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .border(1.dp, semantic.borderSubtle, MaterialTheme.shapes.medium)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = if (onClick != null) base.clickable(onClick = onClick) else base,
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun KpiCard(
    title: String,
    value: String,
    deltaLabel: String,
    deltaPositive: Boolean,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val semantic = LocalSemanticColors.current
    SectionCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.small,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(6.dp)
                        .size(16.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = deltaLabel,
            style = MaterialTheme.typography.bodySmall,
            color = if (deltaPositive) semantic.success else semantic.danger,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    SectionCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(16.dp)
                        .size(28.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                AppButton(
                    text = actionLabel,
                    onClick = onAction,
                    variant = ButtonVariant.OUTLINE,
                    testTag = "empty_state_action_button",
                )
            }
        }
    }
}

@Composable
fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    SectionCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(color = semantic.dangerContainer, shape = CircleShape) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = "Error",
                    tint = semantic.danger,
                    modifier = Modifier
                        .padding(16.dp)
                        .size(30.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(text = "Something went wrong", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            AppButton(
                text = "Retry",
                onClick = onRetry,
                icon = Icons.Default.Refresh,
                testTag = "retry_button",
            )
        }
    }
}

@Composable
fun SkeletonLoader(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "skeleton")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )
    val shimmerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(100.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(shimmerColor),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(shimmerColor),
        )
        repeat(4) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(shimmerColor),
            )
        }
    }
}

@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDestructive: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (isDestructive) Icons.Outlined.WarningAmber else Icons.Outlined.HelpOutline,
                contentDescription = null,
                tint = if (isDestructive) LocalSemanticColors.current.danger else MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            AppButton(
                text = confirmLabel,
                onClick = onConfirm,
                variant = if (isDestructive) ButtonVariant.DESTRUCTIVE else ButtonVariant.APPROVE,
                testTag = "confirm_dialog_button",
            )
        },
        dismissButton = {
            AppButton(
                text = "Cancel",
                onClick = onDismiss,
                variant = ButtonVariant.OUTLINE,
            )
        },
    )
}

@Composable
fun ToastOverlay(
    toast: ToastMessage?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    AnimatedVisibility(
        visible = toast != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier,
    ) {
        if (toast != null) {
            val (bg, fg, icon) = when (toast.type) {
                ToastType.SUCCESS -> Triple(semantic.successContainer, semantic.success, Icons.Default.CheckCircle)
                ToastType.ERROR -> Triple(semantic.dangerContainer, semantic.danger, Icons.Default.Error)
                ToastType.INFO -> Triple(semantic.infoContainer, semantic.info, Icons.Default.Info)
            }
            Surface(
                color = bg,
                contentColor = fg,
                shadowElevation = 6.dp,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, fg.copy(alpha = 0.28f)),
                modifier = Modifier
                    .padding(16.dp)
                    .widthIn(max = 460.dp)
                    .testTag("toast_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = toast.text,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss notification",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CsvPreviewShareDialog(
    title: String,
    filename: String,
    csvContent: String,
    onDismiss: () -> Unit,
    onCopied: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = filename,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
            ) {
                Box(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(
                        text = csvContent,
                        fontFamily = JetBrainsMono,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            AppButton(
                text = "Share CSV",
                icon = Icons.Outlined.Share,
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_SUBJECT, filename)
                        putExtra(Intent.EXTRA_TEXT, csvContent)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Export $filename"))
                    onDismiss()
                },
            )
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton(
                    text = "Copy",
                    variant = ButtonVariant.OUTLINE,
                    onClick = {
                        clipboard.setText(AnnotatedString(csvContent))
                        onCopied()
                    },
                )
                AppButton(
                    text = "Close",
                    variant = ButtonVariant.SECONDARY,
                    onClick = onDismiss,
                )
            }
        },
    )
}
