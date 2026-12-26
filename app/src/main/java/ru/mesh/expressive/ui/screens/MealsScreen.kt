package ru.mesh.expressive.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mesh.expressive.data.model.MealMenuItem
import ru.mesh.expressive.data.model.MealPreorderItem
import ru.mesh.expressive.data.model.MealTransaction
import ru.mesh.expressive.data.model.MealTransactionItem
import ru.mesh.expressive.data.model.MealsBalance
import ru.mesh.expressive.data.remote.RegionRegistry
import ru.mesh.expressive.data.repository.ObrkartaUiState
import ru.mesh.expressive.ui.components.Button
import ru.mesh.expressive.ui.components.ExpressiveEmptyState
import ru.mesh.expressive.ui.components.FilledTonalButton
import ru.mesh.expressive.ui.components.M3ExpandingIconToolbar
import ru.mesh.expressive.ui.components.M3ExpressiveToggleChip
import ru.mesh.expressive.ui.components.ObrkartaCabinetDialog
import ru.mesh.expressive.ui.components.cardBackdropBlur
import ru.mesh.expressive.ui.theme.LocalIsDarkTheme
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.theme.ScoreGreenContainerDark
import ru.mesh.expressive.ui.theme.ScoreGreenContainerLight
import ru.mesh.expressive.ui.theme.ScoreGreenDark
import ru.mesh.expressive.ui.theme.ScoreGreenLight
import ru.mesh.expressive.ui.theme.expressiveSheetSegmentShape
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

enum class MealsTab(val label: String) {
    HISTORY("История"),
    PREORDERS("Обеды"),
    MENU("Меню")
}

@Composable
fun MealsScreen(viewModel: MeshMainViewModel) {
    val meals by viewModel.mealsBalance.collectAsState()
    val obrkartaState by viewModel.obrkartaState.collectAsState()
    val region = RegionRegistry.currentRegion
    val uriHandler = LocalUriHandler.current
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    var obrkartaUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(region.usesObrkarta) {
        if (region.usesObrkarta) viewModel.loadObrkarta()
    }
    LaunchedEffect(Unit) {
        viewModel.refreshMealsMenu()
    }

    MealsContent(
        meals = meals,
        obrkartaState = obrkartaState,
        campusCardTitle = region.campusCardTitle,
        usesObrkarta = region.usesObrkarta,
        onCopyCardId = {
            if (meals.cardId.isNotBlank()) {
                clipboardManager.setText(AnnotatedString(meals.cardId))
                Toast.makeText(context, "Лицевой счёт скопирован", Toast.LENGTH_SHORT).show()
            }
        },
        onTopUp = {
            if (region.usesObrkarta) {
                obrkartaUrl = region.campusCardRechargeUrl
            } else {
                uriHandler.openUri(region.campusCardRechargeUrl)
            }
        },
        onOpenObrkartaCabinet = {
            obrkartaUrl = region.campusCardCabinetUrl
        }
    )

    obrkartaUrl?.let { url ->
        ObrkartaCabinetDialog(
            url = url,
            onDismiss = { obrkartaUrl = null },
            onSessionCaptured = viewModel::captureObrkartaSession
        )
    }
}

@Composable
fun MealsContent(
    meals: MealsBalance,
    obrkartaState: ObrkartaUiState = ObrkartaUiState(),
    campusCardTitle: String = "Москвёнок",
    usesObrkarta: Boolean = false,
    initialTab: MealsTab = MealsTab.HISTORY,
    onCopyCardId: () -> Unit = {},
    onTopUp: () -> Unit = {},
    onOpenObrkartaCabinet: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val preorders = meals.preorders.orEmpty()
    val todayStr = remember { LocalDate.now().toString() }
    val menuList = meals.menuItems.orEmpty()
    val todayMenu = remember(menuList, todayStr) {
        menuList.filter { it.date.isBlank() || it.date == todayStr }.ifEmpty { menuList }
    }

    val tabs = remember(preorders.isNotEmpty()) {
        if (preorders.isNotEmpty()) {
            listOf(MealsTab.HISTORY, MealsTab.PREORDERS, MealsTab.MENU)
        } else {
            listOf(MealsTab.HISTORY, MealsTab.MENU)
        }
    }
    var activeTab by remember(tabs) {
        mutableStateOf(if (initialTab in tabs) initialTab else tabs.first())
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp)
    ) {
        // 1. Segmented Hero Balance + Hot Meal Status (2dp gap)
        item(key = "meals_hero") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                MealsBalanceHeroCard(
                    meals = meals,
                    obrkartaState = obrkartaState,
                    campusCardTitle = campusCardTitle,
                    usesObrkarta = usesObrkarta,
                    onCopyCardId = onCopyCardId,
                    onTopUp = onTopUp,
                    onOpenObrkartaCabinet = onOpenObrkartaCabinet
                )

                HotMealStatusRow(
                    subscribed = meals.hotMealSubscribed,
                    isDark = isDark
                )
            }
        }

        // 2. M3 Expanding Icon Toolbar (same as Settings / Gradebook / Attendance)
        item(key = "meals_tabs") {
            M3ExpandingIconToolbar(
                items = tabs,
                selectedItem = activeTab,
                onItemSelected = { activeTab = it },
                label = { it.label },
                icon = { tab ->
                    when (tab) {
                        MealsTab.HISTORY -> Icons.Rounded.ReceiptLong
                        MealsTab.PREORDERS -> Icons.Rounded.LunchDining
                        MealsTab.MENU -> Icons.Rounded.RestaurantMenu
                    }
                },
                expandAllIfFits = true
            )
        }

        // 3. Active tab content
        when (activeTab) {
            MealsTab.HISTORY -> {
                item(key = "meals_history") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MealsSectionLabel("Операции")
                        if (meals.transactions.isEmpty()) {
                            ExpressiveEmptyState(
                                title = "Операций пока нет",
                                subtitle = "Покупки, пополнения и льготное питание появятся здесь",
                                icon = Icons.Rounded.ReceiptLong
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                meals.transactions.forEachIndexed { idx, tx ->
                                    MealTransactionRow(
                                        tx = tx,
                                        isDark = isDark,
                                        shape = expressiveSheetSegmentShape(idx, meals.transactions.size)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            MealsTab.PREORDERS -> {
                item(key = "meals_preorders") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MealsSectionLabel("Заказанные обеды")
                        if (preorders.isEmpty()) {
                            ExpressiveEmptyState(
                                title = "Предзаказов нет",
                                subtitle = "Оформленные комплексные обеды появятся в этом разделе",
                                icon = Icons.Rounded.LunchDining
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                preorders.forEachIndexed { idx, preorder ->
                                    MealPreorderRow(
                                        preorder = preorder,
                                        shape = expressiveSheetSegmentShape(idx, preorders.size)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            MealsTab.MENU -> {
                item(key = "meals_menu") {
                    MealsMenuSection(todayMenu = todayMenu)
                }
            }
        }
    }
}

@Composable
private fun MealsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 2.dp)
    )
}

@Composable
private fun MealsBalanceHeroCard(
    meals: MealsBalance,
    obrkartaState: ObrkartaUiState,
    campusCardTitle: String,
    usesObrkarta: Boolean,
    onCopyCardId: () -> Unit,
    onTopUp: () -> Unit,
    onOpenObrkartaCabinet: () -> Unit
) {
    val obrkartaChild = obrkartaState.children.firstOrNull()
    val obrkartaCard = obrkartaChild?.cards?.firstOrNull { it.type == 1 }
        ?: obrkartaChild?.cards?.firstOrNull()
    val heroShape = RoundedCornerShape(
        topStart = 28.dp,
        topEnd = 28.dp,
        bottomStart = 8.dp,
        bottomEnd = 8.dp
    )

    Surface(
        shape = heroShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(heroShape)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = campusCardTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val balanceText = when {
                        !usesObrkarta -> formatRublesDisplay(meals.clientBalanceRub)
                        obrkartaChild != null -> formatRublesDisplay((obrkartaChild.balanceKopecks ?: 0L) / 100.0)
                        else -> "—"
                    }
                    Text(
                        text = balanceText,
                        fontSize = 38.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CreditCard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            if (usesObrkarta) {
                Text(
                    text = when {
                        obrkartaState.isLoading -> "Загружаем данные карты…"
                        obrkartaChild != null -> buildString {
                            append(obrkartaChild.displayName)
                            obrkartaCard?.number?.takeIf { it.isNotBlank() }?.let {
                                append(" · карта ")
                                append(it)
                            }
                        }
                        obrkartaState.hasSession -> "В аккаунте нет привязанных детей"
                        else -> "Войдите в кабинет для просмотра баланса и истории"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                obrkartaState.error?.takeIf { it.isNotBlank() }?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (meals.cardId.isNotBlank()) {
                        Surface(
                            onClick = onCopyCardId,
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "Счёт ${meals.cardId}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Копировать лицевой счёт",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = if (meals.dailyLimitRub != null && meals.dailyLimitRub > 0) {
                                "Лимит ${meals.dailyLimitRub.toInt()} ₽"
                            } else {
                                "Без лимита"
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTopUp,
                    shape = PillShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (usesObrkarta) "Пополнить" else "Пополнить (СБП)",
                        maxLines = 1
                    )
                }

                if (usesObrkarta) {
                    FilledTonalButton(
                        onClick = onOpenObrkartaCabinet,
                        shape = PillShape
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (obrkartaState.hasSession) "Кабинет" else "Войти")
                    }
                }
            }
        }
    }
}

@Composable
private fun HotMealStatusRow(
    subscribed: Boolean,
    isDark: Boolean
) {
    val (greenBg, greenFg) = mealsGreen(isDark)
    val rowShape = RoundedCornerShape(
        topStart = 8.dp,
        topEnd = 8.dp,
        bottomStart = 28.dp,
        bottomEnd = 28.dp
    )

    Surface(
        shape = rowShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(rowShape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (subscribed) greenBg else MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Restaurant,
                        contentDescription = null,
                        tint = if (subscribed) greenFg else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Горячее питание",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (subscribed) "Комплексный обед подключён" else "Комплексный обед не подключён",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = PillShape,
                color = if (subscribed) greenBg else MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                Text(
                    text = if (subscribed) "Активно" else "Нет",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (subscribed) greenFg else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MealTransactionRow(
    tx: MealTransaction,
    isDark: Boolean,
    shape: Shape
) {
    val (greenBg, greenFg) = mealsGreen(isDark)
    val isTopUp = !tx.isDebit && tx.amountRub > 0.0
    val isFree = tx.isPreferential || tx.amountRub <= 0.0

    val (iconVec, iconBg, iconFg) = when {
        isTopUp -> Triple(Icons.Rounded.ArrowDownward, greenBg, greenFg)
        isFree -> Triple(Icons.Rounded.Verified, greenBg, greenFg)
        else -> Triple(Icons.Rounded.Restaurant, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    val amountText = when {
        isFree -> "Льгота"
        tx.isDebit -> "−${formatRublesDisplay(tx.amountRub)}"
        else -> "+${formatRublesDisplay(tx.amountRub)}"
    }
    val amountColor = if (isTopUp || isFree) greenFg else MaterialTheme.colorScheme.onSurface

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = iconBg,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = iconVec,
                        contentDescription = null,
                        tint = iconFg,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (tx.items.size > 1 || (tx.items.size == 1 && tx.items.first().amount > 1)) {
                    Column(
                        modifier = Modifier.padding(top = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        tx.items.forEach { item ->
                            val qty = if (item.amount > 1) "${item.amount}× " else ""
                            val price = item.priceRub?.takeIf { it > 0.0 }?.let { p ->
                                " · ${formatRublesShort(p * item.amount.coerceAtLeast(1))}"
                            }.orEmpty()
                            Text(
                                text = "$qty${item.name}$price",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (tx.timestamp.isNotBlank()) {
                    Text(
                        text = tx.timestamp,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = amountText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = amountColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MealPreorderRow(
    preorder: MealPreorderItem,
    shape: Shape
) {
    val dateFmt = if (preorder.date.length >= 10) {
        "${preorder.date.substring(8, 10)}.${preorder.date.substring(5, 7)}"
    } else {
        preorder.date
    }
    val statusLabel = when (preorder.status) {
        1 -> "Собран"
        2 -> "Загружен"
        3 -> "Выдан"
        else -> "Заказан"
    }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (dateFmt.isNotBlank()) "$dateFmt · ${preorder.title}" else preorder.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = if (preorder.priceRub > 0.0) {
                            "$statusLabel · ${preorder.priceRub.toInt()} ₽"
                        } else {
                            statusLabel
                        },
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            if (preorder.dishes.isNotEmpty()) {
                Text(
                    text = preorder.dishes.joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MealsMenuSection(todayMenu: List<MealMenuItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (todayMenu.isEmpty()) {
            ExpressiveEmptyState(
                title = "Меню не опубликовано",
                subtitle = "На сегодня столовая ещё не выложила список блюд",
                icon = Icons.Rounded.RestaurantMenu
            )
            return@Column
        }

        var menuFilter by remember { mutableStateOf("ALL") }
        var menuQuery by remember { mutableStateOf("") }
        val hasBuffet = remember(todayMenu) {
            todayMenu.any { it.category.equals("Буфет", ignoreCase = true) }
        }
        val hasCanteen = remember(todayMenu) {
            todayMenu.any { !it.category.equals("Буфет", ignoreCase = true) }
        }

        if (hasBuffet && hasCanteen) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("ALL" to "Всё", "CANTEEN" to "Столовая", "BUFFET" to "Буфет").forEach { (id, label) ->
                    M3ExpressiveToggleChip(
                        selected = menuFilter == id,
                        onClick = { menuFilter = id },
                        label = label,
                        showCheckmark = true
                    )
                }
            }
        }

        val totalDishes = remember(todayMenu) { todayMenu.sumOf { it.dishes.size } }
        if (totalDishes > 15) {
            OutlinedTextField(
                value = menuQuery,
                onValueChange = { menuQuery = it },
                placeholder = { Text("Поиск по блюдам") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        val q = menuQuery.trim()
        val filteredMenu = remember(todayMenu, menuFilter, q) {
            todayMenu.mapNotNull { item ->
                val isBuffet = item.category.equals("Буфет", ignoreCase = true)
                val matchesFilter = when (menuFilter) {
                    "CANTEEN" -> !isBuffet
                    "BUFFET" -> isBuffet
                    else -> true
                }
                if (!matchesFilter) return@mapNotNull null
                if (q.isBlank()) {
                    item
                } else {
                    val titleMatch = item.title.contains(q, ignoreCase = true) ||
                        item.category.contains(q, ignoreCase = true)
                    val matchedDishes = item.dishes.filter { it.contains(q, ignoreCase = true) }
                    when {
                        matchedDishes.isNotEmpty() -> item.copy(dishes = matchedDishes)
                        titleMatch -> item
                        else -> null
                    }
                }
            }
        }

        if (filteredMenu.isEmpty()) {
            ExpressiveEmptyState(
                title = "Ничего не найдено",
                subtitle = "Попробуйте изменить фильтр или запрос",
                icon = Icons.Rounded.Search
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                filteredMenu.forEachIndexed { idx, menu ->
                    MealMenuCard(
                        menu = menu,
                        query = q,
                        shape = expressiveSheetSegmentShape(idx, filteredMenu.size)
                    )
                }
            }
        }
    }
}

@Composable
private fun MealMenuCard(
    menu: MealMenuItem,
    query: String,
    shape: Shape
) {
    val isLargeList = menu.dishes.size > 8 && query.isBlank()
    var expanded by remember(menu.category, menu.title, query) {
        mutableStateOf(!isLargeList)
    }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(shape)
            .clip(shape)
            .then(
                if (isLargeList) Modifier.clickable { expanded = !expanded } else Modifier
            )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = if (isLargeList) "${menu.category} · ${menu.dishes.size}" else menu.category,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    menu.priceRub?.let { price ->
                        Text(
                            text = formatRublesShort(price),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (isLargeList) {
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (expanded) "Свернуть" else "Развернуть",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }

            if (menu.title.isNotBlank() && !menu.title.equals(menu.category, ignoreCase = true)) {
                Text(
                    text = menu.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            AnimatedVisibility(
                visible = expanded && menu.dishes.isNotEmpty(),
                enter = fadeIn(spring(dampingRatio = 1.0f, stiffness = 1600f)) +
                    expandVertically(spring(dampingRatio = 0.9f, stiffness = 700f)),
                exit = fadeOut(spring(dampingRatio = 1.0f, stiffness = 1600f)) +
                    shrinkVertically(spring(dampingRatio = 0.9f, stiffness = 700f))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    menu.dishes.forEachIndexed { i, dish ->
                        if (i > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                        }
                        Text(
                            text = dish,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }

            if (!expanded && menu.dishes.isNotEmpty()) {
                Text(
                    text = "Показать ${menu.dishes.size} поз.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

private fun mealsGreen(isDark: Boolean): Pair<Color, Color> =
    if (isDark) ScoreGreenContainerDark to ScoreGreenDark
    else ScoreGreenContainerLight to ScoreGreenLight

private fun formatRublesDisplay(value: Double): String {
    val negative = value < 0
    val absVal = abs(value)
    val totalKop = Math.round(absVal * 100.0)
    val rubles = totalKop / 100
    val kop = (totalKop % 100).toString().padStart(2, '0')
    val grouped = rubles.toString().reversed().chunked(3).joinToString("\u00A0").reversed()
    return (if (negative) "−" else "") + "$grouped,$kop ₽"
}

private fun formatRublesShort(value: Double): String {
    val isWhole = abs(value - Math.round(value)) < 0.01
    return if (isWhole) {
        "${Math.round(value)} ₽"
    } else {
        String.format(Locale.US, "%.2f", value).replace('.', ',') + " ₽"
    }
}

private fun sampleMealsBalance() = MealsBalance(
    clientBalanceRub = 1245.50,
    dailyLimitRub = 300.0,
    hotMealSubscribed = true,
    cardId = "1048295173",
    preorders = listOf(
        MealPreorderItem(
            id = "pr1",
            date = "2026-12-27",
            title = "Комплексный обед",
            dishes = listOf("Борщ со сметаной", "Котлета куриная с пюре", "Компот из сухофруктов"),
            priceRub = 240.0,
            status = 1
        )
    ),
    menuItems = listOf(
        MealMenuItem(
            category = "Столовая",
            title = "Обед (старшие классы)",
            priceRub = 240.0,
            dishes = listOf(
                "Салат из свежей капусты",
                "Суп-лапша с курицей",
                "Котлета домашняя с гречкой",
                "Чай с лимоном"
            )
        ),
        MealMenuItem(
            category = "Буфет",
            title = "Выпечка и напитки",
            dishes = listOf(
                "Пирожок с яблоком · 45 ₽",
                "Сосиска в тесте · 65 ₽",
                "Вода негазированная 0.5л · 40 ₽"
            )
        )
    ),
    transactions = listOf(
        MealTransaction(
            id = "t1",
            title = "Покупка в буфете",
            amountRub = 110.0,
            timestamp = "26 дек, 11:25",
            isDebit = true,
            items = listOf(
                MealTransactionItem(name = "Пирожок с яблоком", amount = 1, priceRub = 45.0),
                MealTransactionItem(name = "Сосиска в тесте", amount = 1, priceRub = 65.0)
            )
        ),
        MealTransaction(
            id = "t2",
            title = "Горячее питание",
            amountRub = 0.0,
            timestamp = "26 дек, 13:10",
            isDebit = true,
            isPreferential = true
        ),
        MealTransaction(
            id = "t3",
            title = "Пополнение СБП",
            amountRub = 1000.0,
            timestamp = "24 дек, 18:40",
            isDebit = false
        )
    )
)

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun MealsScreenHistoryDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.surface) {
            MealsContent(meals = sampleMealsBalance(), initialTab = MealsTab.HISTORY)
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun MealsScreenMenuDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.surface) {
            MealsContent(meals = sampleMealsBalance(), initialTab = MealsTab.MENU)
        }
    }
}
