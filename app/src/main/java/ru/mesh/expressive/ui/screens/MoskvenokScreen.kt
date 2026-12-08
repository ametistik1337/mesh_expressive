package ru.mesh.expressive.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ru.mesh.expressive.data.remote.ObrkartaChild
import ru.mesh.expressive.data.remote.RegionRegistry
import ru.mesh.expressive.data.repository.ObrkartaUiState
import ru.mesh.expressive.ui.components.ObrkartaCabinetDialog
import ru.mesh.expressive.ui.components.cardBackdropBlur
import ru.mesh.expressive.ui.viewmodel.MainTab
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel
import java.util.Locale

@Composable
fun MoskvenokScreen(viewModel: MeshMainViewModel) {
    val state by viewModel.moskvenokState.collectAsState()
    val canUseCard by viewModel.cookieSessionLogin.collectAsState()
    val obrkartaState by viewModel.obrkartaState.collectAsState()
    val region = RegionRegistry.currentRegion
    val snapshot = state.snapshot
    val error = state.error
    val payload = snapshot.barcodePayload
    val qr = remember(payload) { payload?.let { encodeQrBitmap(it) } }
    var remainingMs by remember { mutableLongStateOf(0L) }
    var obrkartaUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(canUseCard, region.rgn, RegionRegistry.campusCardOverride) {
        if (canUseCard && region.supportsCampusCardQr) viewModel.loadMoskvenok()
    }

    LaunchedEffect(region.usesObrkarta, obrkartaState.hasSession) {
        if (region.usesObrkarta && obrkartaState.hasSession) viewModel.loadObrkarta()
    }

    LaunchedEffect(payload, snapshot.validTimeMs) {
        val total = snapshot.validTimeMs
        if (total <= 0L || payload.isNullOrBlank()) {
            remainingMs = 0L
            return@LaunchedEffect
        }
        val startedAt = System.currentTimeMillis()
        while (true) {
            val left = (total - (System.currentTimeMillis() - startedAt)).coerceAtLeast(0L)
            remainingMs = left
            if (left <= 0L) break
            delay(250L)
        }
    }

    val expired = snapshot.validTimeMs > 0L && remainingMs <= 0L

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp)
    ) {
        item {
            MoskvenokHeaderCard(
                title = region.campusCardTitle,
                subtitle = when {
                    region.usesObrkarta -> "Школьная карта питания и прохода"
                    region.supportsCampusCardQr -> "Школьный документ и QR-код для прохода"
                    else -> "Карта школьника"
                }
            )
        }

        when {
            region.usesObrkarta -> item {
                ObrkartaPortalCard(
                    state = obrkartaState,
                    onLogin = { obrkartaUrl = region.campusCardCabinetUrl },
                    onRecharge = { obrkartaUrl = region.campusCardRechargeUrl },
                    onRefresh = { viewModel.loadObrkarta() },
                    onLogout = { viewModel.logoutObrkarta() }
                )
            }

            !region.supportsCampusCardQr -> item {
                CampusCardUnavailableCard(cardName = region.campusCardName)
            }

            !canUseCard -> item {
                MoskvenokCookieOnlyCard(
                    onOpenAuth = { viewModel.openQrAuth() }
                )
            }

            state.isLoading && !snapshot.enabled && !snapshot.processing -> item {
                MoskvenokLoadingCard()
            }

            snapshot.processing -> item {
                LaunchedEffect(snapshot.processing) {
                    kotlinx.coroutines.delay(5_000L)
                    if (!state.isLoading) {
                        viewModel.loadMoskvenok(forceRefresh = false)
                    }
                }
                MoskvenokProcessingCard(
                    isRefreshing = state.isLoading,
                    onRefresh = { viewModel.loadMoskvenok(forceRefresh = true) },
                    onOpenAuth = { viewModel.openQrAuth() }
                )
            }

            !snapshot.enabled -> item {
                MoskvenokEnableCard(
                    isEnabling = state.isEnabling,
                    error = error,
                    onEnable = { viewModel.enableMoskvenok() },
                    onRetry = { viewModel.loadMoskvenok(forceRefresh = true) }
                )
            }

            else -> {
                item {
                    MoskvenokQrCard(
                        docName = snapshot.docName,
                        qr = qr,
                        payload = payload,
                        expired = expired,
                        validTimeMs = snapshot.validTimeMs,
                        remainingMs = remainingMs,
                        isRefreshing = state.isRefreshingQr,
                        onRefresh = { viewModel.refreshMoskvenokQr() }
                    )
                }
                if (snapshot.fields.isNotEmpty()) {
                    item {
                        MoskvenokFieldsCard(fields = snapshot.fields)
                    }
                }
                if (error != null) {
                    item {
                        MoskvenokErrorCard(
                            message = error,
                            onRetry = { viewModel.loadMoskvenok(forceRefresh = true) }
                        )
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

@Composable
private fun MoskvenokHeaderCard(title: String, subtitle: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Badge,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(36.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun MoskvenokCookieOnlyCard(onOpenAuth: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Badge,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    text = "QR-карта недоступна",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "QR-код и карта «Москвёнок» работают только при входе по QR-ссылке. " +
                    "Веб-вход не создаёт сессию id.mos.ru, поэтому QR здесь " +
                    "не показываем.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FilledTonalButton(
                onClick = onOpenAuth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Войти по QR-ссылке")
            }
        }
    }
}

@Composable
private fun ObrkartaPortalCard(
    state: ObrkartaUiState,
    onLogin: () -> Unit,
    onRecharge: () -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Badge,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Обркарта",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            state.isLoading -> "Загружаем данные карты…"
                            state.hasSession -> "Аккаунт подключён"
                            state.sessionExpired -> "Нужно войти заново"
                            else -> "Личный кабинет и баланс"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            when {
                state.children.isNotEmpty() -> {
                    state.children.forEach { child -> ObrkartaChildSummary(child) }
                }

                state.isLoading -> Unit

                else -> Text(
                    text = when {
                        state.sessionExpired ->
                            "Сессия личного кабинета истекла. Войдите снова — карта и баланс " +
                                "подтянутся автоматически."
                        state.hasSession ->
                            "В этом аккаунте нет привязанных детей. Войдите в личный кабинет " +
                                "под аккаунтом родителя, к которому привязана карта ребёнка."
                        else ->
                            "В Республике Татарстан карта школьника — это «Обркарта». Войдите " +
                                "по номеру телефона: приложение сохранит только сессию, а карта " +
                                "и баланс подтянутся автоматически."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            state.error?.takeIf { it.isNotBlank() }?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (state.hasSession) {
                Button(
                    onClick = onRecharge,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Пополнить карту")
                }
                FilledTonalButton(
                    onClick = onRefresh,
                    enabled = !state.isLoading,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Обновить данные")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    androidx.compose.material3.TextButton(onClick = onLogin) {
                        Text("Личный кабинет")
                    }
                    androidx.compose.material3.TextButton(onClick = onLogout) {
                        Text("Выйти")
                    }
                }
            } else {
                Button(
                    onClick = onLogin,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Войти в личный кабинет")
                }
                FilledTonalButton(
                    onClick = onRecharge,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Пополнить карту")
                }
            }

            Text(
                text = "Баланс и номер карты читаются из официального аккаунта. Пополнение " +
                    "проходит на защищённой странице Обркарты, платёжные данные приложение " +
                    "не сохраняет.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ObrkartaChildSummary(child: ObrkartaChild) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = child.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Баланс",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatRubles(child.balanceKopecks),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            val cardNumber = child.primaryCard?.number
            if (!cardNumber.isNullOrBlank()) {
                Text(
                    text = "Карта № ${formatCardNumber(cardNumber)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatRubles(kopecks: Long?): String {
    if (kopecks == null) return "—"
    val negative = kopecks < 0
    val absolute = kotlin.math.abs(kopecks)
    val rubles = absolute / 100
    val cents = (absolute % 100).toString().padStart(2, '0')
    val grouped = rubles.toString()
        .reversed()
        .chunked(3)
        .joinToString(" ")
        .reversed()
    return buildString {
        if (negative) append('−')
        append(grouped)
        append(',')
        append(cents)
        append(" ₽")
    }
}

private fun formatCardNumber(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    if (digits.length < 8) return raw
    return digits.chunked(4).joinToString(" ")
}

@Composable
private fun CampusCardUnavailableCard(cardName: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "Карта недоступна",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "В вашем регионе карта «$cardName» не подключена. " +
                    "Данные о балансе питания и проходах могут быть недоступны.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MoskvenokLoadingCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(modifier = Modifier.size(34.dp))
            Spacer(modifier = Modifier.height(14.dp))
            Text("Загружаем карту «Москвёнок»…", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun MoskvenokProcessingCard(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenAuth: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(modifier = Modifier.size(32.dp))
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Сервер готовит документы. Если загрузка затянулась, обновите вход по QR.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            FilledTonalButton(
                onClick = onRefresh,
                enabled = !isRefreshing,
                shape = RoundedCornerShape(20.dp)
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Проверить снова")
            }
            Spacer(modifier = Modifier.height(6.dp))
            androidx.compose.material3.TextButton(onClick = onOpenAuth) {
                Text("Переподключить QR-сессию")
            }
        }
    }
}

@Composable
private fun MoskvenokEnableCard(
    isEnabling: Boolean,
    error: String?,
    onEnable: () -> Unit,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Text(
                text = "Карта ещё не подключена",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Подключим сервис «Москвёнок» в вашем профиле id.mos.ru. " +
                    "Остальные подключённые сервисы сохранятся — мы не заменяем список.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (error != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onEnable,
                enabled = !isEnabling,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                if (isEnabling) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isEnabling) "Подключаем…" else "Подключить карту")
            }
            Spacer(modifier = Modifier.height(8.dp))
            FilledTonalButton(
                onClick = onRetry,
                enabled = !isEnabling,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text("Обновить состояние")
            }
        }
    }
}

@Composable
private fun MoskvenokQrCard(
    docName: String,
    qr: android.graphics.Bitmap?,
    payload: String?,
    expired: Boolean,
    validTimeMs: Long,
    remainingMs: Long,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = docName.ifBlank { "Москвёнок" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                if (qr != null) {
                    Image(
                        bitmap = qr.asImageBitmap(),
                        contentDescription = "QR-код «Москвёнок»",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .alpha(if (expired) 0.35f else 1f)
                    )
                } else {
                    Text(
                        text = if (payload.isNullOrBlank()) {
                            "QR-код ещё не готов. Нажмите «Обновить QR»."
                        } else {
                            "Не удалось построить QR-код."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (validTimeMs > 0L) {
                Spacer(modifier = Modifier.height(14.dp))
                val progress = if (validTimeMs <= 0L) 0f else {
                    (remainingMs.toFloat() / validTimeMs.toFloat()).coerceIn(0f, 1f)
                }
                LinearProgressIndicator(
                    progress = progress,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (expired) "QR-код истёк" else "Действует ещё ${formatClock(remainingMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (expired) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            FilledTonalButton(
                onClick = onRefresh,
                enabled = !isRefreshing,
                shape = RoundedCornerShape(20.dp)
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Обновить QR")
            }
        }
    }
}

@Composable
private fun MoskvenokFieldsCard(fields: List<Pair<String, String>>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "Данные документа",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            fields.forEachIndexed { index, (label, value) ->
                if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = label.ifBlank { value },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (label.isNotBlank() && value.isNotBlank()) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoskvenokErrorCard(message: String, onRetry: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "Не удалось обновить QR",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            FilledTonalButton(onClick = onRetry, shape = RoundedCornerShape(20.dp)) {
                Text("Повторить")
            }
        }
    }
}

private fun formatClock(millis: Long): String {
    val total = (millis / 1000L).coerceAtLeast(0L)
    val hours = total / 3600L
    val minutes = (total % 3600L) / 60L
    val seconds = total % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
