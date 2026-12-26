package ru.mesh.expressive.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import ru.mesh.expressive.ui.components.Button
import ru.mesh.expressive.ui.components.FilledTonalButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mesh.expressive.data.remote.RegionRegistry
import ru.mesh.expressive.ui.components.M3ExpandingIconToolbar
import ru.mesh.expressive.ui.components.ObrkartaCabinetDialog
import ru.mesh.expressive.ui.components.cardBackdropBlur
import ru.mesh.expressive.ui.theme.*
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealsScreen(viewModel: MeshMainViewModel) {
    val meals by viewModel.mealsBalance.collectAsState()
    val obrkartaState by viewModel.obrkartaState.collectAsState()
    val region = RegionRegistry.currentRegion
    val uriHandler = LocalUriHandler.current
    var obrkartaUrl by remember { mutableStateOf<String?>(null) }
    val obrkartaChild = obrkartaState.children.firstOrNull()
    val obrkartaCard = obrkartaChild?.cards?.firstOrNull { it.type == 1 }
        ?: obrkartaChild?.cards?.firstOrNull()
    val heroContainer = if (region.usesObrkarta) Color(0xFFFFD400) else MoskvionokBlueContainer
    val heroOn = if (region.usesObrkarta) Color(0xFF1A1A1A) else Color(0xFF01579B)
    val heroSecondary = if (region.usesObrkarta) Color(0xFF4A3D00) else Color(0xFF0277BD)
    val heroAction = if (region.usesObrkarta) Color(0xFF1F1F1F) else MoskvionokBlue
    LaunchedEffect(region.usesObrkarta) {
        if (region.usesObrkarta) viewModel.loadObrkarta()
    }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    var showTodayMenuSheet by remember { mutableStateOf(false) }
    val todayStr = remember { java.time.LocalDate.now().toString() }
    val menuList = meals.menuItems.orEmpty()
    val todayMenu = remember(menuList, todayStr) {
        menuList.filter { it.date.isBlank() || it.date == todayStr }.ifEmpty { menuList }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.refreshMealsMenu()
    }
    val copyCardId = {
        if (meals.cardId.isNotBlank()) {
            clipboardManager.setText(AnnotatedString(meals.cardId))
            Toast.makeText(context, "Лицевой счёт скопирован", Toast.LENGTH_SHORT).show()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp)
    ) {
        // Hero Moskvionok Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .cardBackdropBlur(ExpressiveHeroShape),
                shape = ExpressiveHeroShape,
                colors = CardDefaults.cardColors(
                    containerColor = heroContainer
                )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = region.campusCardTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = heroOn
                            )
                            Text(
                                text = if (!region.usesObrkarta) {
                                    "${String.format("%.2f", meals.clientBalanceRub)} ₽"
                                } else if (obrkartaChild != null) {
                                    "${String.format("%.2f", (obrkartaChild.balanceKopecks ?: 0L) / 100.0)} ₽"
                                } else {
                                    "Баланс в кабинете"
                                },
                                style = if (region.usesObrkarta) {
                                    MaterialTheme.typography.titleLarge
                                } else {
                                    MaterialTheme.typography.headlineLarge
                                },
                                fontWeight = FontWeight.Bold,
                                color = heroOn
                            )
                        }

                        Icon(
                            imageVector = Icons.Rounded.CreditCard,
                            contentDescription = null,
                            tint = heroOn,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (region.usesObrkarta) {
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
                                obrkartaState.hasSession ->
                                    "В аккаунте нет привязанных детей. Войдите под аккаунтом " +
                                        "родителя, к которому привязана карта ребёнка."
                                else ->
                                    "Войдите в личный кабинет, чтобы видеть баланс, лимит и " +
                                        "историю операций."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = heroSecondary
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = meals.cardId.isNotBlank()) { copyCardId() }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "Лицевой счет: ${meals.cardId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF0277BD)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Копировать лицевой счёт",
                                    tint = Color(0xFF0277BD),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Лимит: ${if (meals.dailyLimitRub != null && meals.dailyLimitRub!! > 0) "${meals.dailyLimitRub!!.toInt()} ₽/день" else "Не установлен"}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0277BD)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            if (region.usesObrkarta) {
                                obrkartaUrl = region.campusCardRechargeUrl
                            } else {
                                uriHandler.openUri(region.campusCardRechargeUrl)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = heroAction,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (region.usesObrkarta) {
                                "Пополнить карту"
                            } else {
                                "Пополнить через MosPay (СБП)"
                            }
                        )
                    }
                    if (region.usesObrkarta) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = { obrkartaUrl = region.campusCardCabinetUrl },
                            modifier = Modifier.fillMaxWidth(),
                            shape = PillShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xB3FFFFFF),
                                contentColor = heroOn
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (obrkartaState.hasSession) {
                                    "Личный кабинет"
                                } else {
                                    "Войти в личный кабинет"
                                }
                            )
                        }
                    }
                }
            }
        }

        // Canteen Status Section
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .cardBackdropBlur(ExpressiveCardShape),
                shape = ExpressiveCardShape,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Restaurant,
                            contentDescription = null,
                            tint = if (meals.hotMealSubscribed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Горячее школьное питание",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (meals.hotMealSubscribed) "Комплексный обед подключен" else "Комплексный обед не подключен",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (meals.hotMealSubscribed) ScoreGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = PillShape,
                        color = if (meals.hotMealSubscribed) ScoreGreenContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = if (meals.hotMealSubscribed) "Активно" else "Не активно",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (meals.hotMealSubscribed) ScoreGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Заказанные обеды (предзаказы)
        val preorders = meals.preorders.orEmpty()
        if (preorders.isNotEmpty()) {
            item {
                Text(
                    text = "Заказанные обеды",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(preorders, key = { "${it.id}_${it.date}_${it.title}" }) { preorder ->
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
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .cardBackdropBlur(ExpressiveCardShape),
                    shape = ExpressiveCardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (dateFmt.isNotBlank()) "$dateFmt • ${preorder.title}" else preorder.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = if (preorder.priceRub > 0.0) {
                                        "$statusLabel • ${preorder.priceRub.toInt()} ₽"
                                    } else {
                                        statusLabel
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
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
        }

        // Кнопка меню питания на сегодня
        item {
            FilledTonalButton(
                onClick = { showTodayMenuSheet = true },
                modifier = Modifier.fillMaxWidth(),
                shape = PillShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestaurantMenu,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (todayMenu.isNotEmpty()) {
                        "Меню столовой на сегодня (${todayMenu.size})"
                    } else {
                        "Меню столовой на сегодня"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Transactions History
        item {
            Text(
                text = "История питания и покупок",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        if (meals.transactions.isEmpty()) {
            item {
                ru.mesh.expressive.ui.components.ExpressiveEmptyState(
                    title = "Здесь ничего нет",
                    subtitle = "История покупок и операций пуста",
                    icon = Icons.Rounded.Restaurant
                )
            }
        } else {
            items(meals.transactions) { tx ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .cardBackdropBlur(ExpressiveCardShape),
                    shape = ExpressiveCardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (tx.items.size > 1 || (tx.items.size == 1 && tx.items.first().amount > 1)) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    tx.items.forEach { item ->
                                        val qtyPrefix = if (item.amount > 1) "${item.amount} × " else ""
                                        val unitPrice = item.priceRub?.takeIf { it > 0.0 }?.let { p ->
                                            val totalItem = p * item.amount.coerceAtLeast(1)
                                            if (item.amount > 1) {
                                                String.format(
                                                    java.util.Locale.getDefault(),
                                                    " (%.2f ₽/шт · %.2f ₽)",
                                                    p,
                                                    totalItem
                                                )
                                            } else {
                                                String.format(java.util.Locale.getDefault(), " (%.2f ₽)", p)
                                            }
                                        }.orEmpty()
                                        Text(
                                            text = "$qtyPrefix${item.name}$unitPrice",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            Text(
                                text = tx.timestamp,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Text(
                            text = when {
                                tx.isPreferential || tx.amountRub <= 0.0 -> "Льгота"
                                tx.isDebit -> String.format(java.util.Locale.getDefault(), "-%.2f ₽", tx.amountRub)
                                else -> String.format(java.util.Locale.getDefault(), "+%.2f ₽", tx.amountRub)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (tx.isPreferential || tx.amountRub <= 0.0 || !tx.isDebit) ScoreGreen else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    if (showTodayMenuSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTodayMenuSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            windowInsets = WindowInsets(0, 0, 0, 0),
            shape = ExpressiveBottomSheetShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f),
            dragHandle = {
                BottomSheetDefaults.DragHandle(
                    width = 32.dp,
                    height = 4.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.RestaurantMenu,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Меню столовой на сегодня",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Комплексные обеды и буфет",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (todayMenu.isEmpty()) {
                    ru.mesh.expressive.ui.components.ExpressiveEmptyState(
                        title = "Меню не найдено",
                        subtitle = "На сегодня столовая ещё не опубликовала меню",
                        icon = Icons.Rounded.Restaurant
                    )
                } else {
                    var menuFilter by remember { mutableStateOf("ALL") }
                    var menuQuery by remember { mutableStateOf("") }
                    val hasBuffet = remember(todayMenu) {
                        todayMenu.any { it.category.equals("Буфет", ignoreCase = true) }
                    }
                    val hasCanteen = remember(todayMenu) {
                        todayMenu.any { !it.category.equals("Буфет", ignoreCase = true) }
                    }

                    if (hasBuffet && hasCanteen) {
                        M3ExpandingIconToolbar(
                            items = listOf("ALL", "CANTEEN", "BUFFET"),
                            selectedItem = menuFilter,
                            onItemSelected = { menuFilter = it },
                            label = {
                                when (it) {
                                    "CANTEEN" -> "Столовая"
                                    "BUFFET" -> "Буфет"
                                    else -> "Всё"
                                }
                            },
                            icon = {
                                when (it) {
                                    "CANTEEN" -> Icons.Rounded.Restaurant
                                    "BUFFET" -> Icons.Rounded.RestaurantMenu
                                    else -> Icons.Rounded.Apps
                                }
                            },
                            useBackdropBlur = false,
                            expandAllIfFits = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    val totalDishes = remember(todayMenu) { todayMenu.sumOf { it.dishes.size } }
                    if (totalDishes > 15) {
                        OutlinedTextField(
                            value = menuQuery,
                            onValueChange = { menuQuery = it },
                            placeholder = { Text("Поиск по блюдам и напиткам") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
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
                        ru.mesh.expressive.ui.components.ExpressiveEmptyState(
                            title = "Ничего не найдено",
                            subtitle = "Попробуйте изменить фильтр или запрос",
                            icon = Icons.Rounded.Search
                        )
                    } else {
                        filteredMenu.forEach { menu ->
                            val isLargeList = menu.dishes.size > 8 && q.isBlank()
                            var expanded by remember(menu.category, menu.title, q) {
                                mutableStateOf(!isLargeList)
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .cardBackdropBlur(ExpressiveCardShape)
                                    .then(
                                        if (menu.dishes.size > 8) {
                                            Modifier.clickable { expanded = !expanded }
                                        } else {
                                            Modifier
                                        }
                                    ),
                                shape = ExpressiveCardShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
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
                                                text = if (menu.dishes.size > 8) "${menu.category} · ${menu.dishes.size}" else menu.category,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            menu.priceRub?.let { price ->
                                                Text(
                                                    text = String.format(java.util.Locale.getDefault(), "%.0f ₽", price),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (menu.dishes.size > 8) {
                                                Icon(
                                                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                    contentDescription = if (expanded) "Свернуть" else "Развернуть",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    if (menu.title.isNotBlank() && !menu.title.equals(menu.category, ignoreCase = true)) {
                                        Text(
                                            text = menu.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (expanded && menu.dishes.isNotEmpty()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            menu.dishes.forEach { dish ->
                                                Text(
                                                    text = "• $dish",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    } else if (!expanded && menu.dishes.isNotEmpty()) {
                                        Text(
                                            text = "Нажмите, чтобы показать ${menu.dishes.size} поз.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

    obrkartaUrl?.let { url ->
        ObrkartaCabinetDialog(
            url = url,
            onDismiss = { obrkartaUrl = null },
            onSessionCaptured = viewModel::captureObrkartaSession
        )
    }
}
