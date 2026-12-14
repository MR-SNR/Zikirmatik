package com.mirac.zikirmatik.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirac.zikirmatik.data.ZikirItem
import com.mirac.zikirmatik.data.ZikirTextSanitizer

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ZikirScreen(
    viewModel: ZikirViewModel,
    onToggleSidebar: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val isSidebarRunning by viewModel.isSidebarRunning.collectAsState()
    val activeItem = state.activeItem
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val zikirInputFocusRequester = remember { FocusRequester() }

    var localTitle by remember(activeItem.id) { mutableStateOf(activeItem.title) }
    LaunchedEffect(activeItem.id, activeItem.title) {
        if (localTitle != activeItem.title) {
            localTitle = activeItem.title
        }
    }
    var showResetDialog by remember { mutableStateOf(false) }
    var showNewZikirDialog by remember { mutableStateOf(false) }
    var showZikirListSheet by remember { mutableStateOf(false) }
    var showCustomTargetDialog by remember { mutableStateOf(false) }
    var showSetCountDialog by remember { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<ZikirItem?>(null) }

    val scheme = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            },
        color = scheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Top Header Bar
            TopHeaderBar(
                totalCount = state.totalCount,
                vibrationEnabled = state.vibrationEnabled,
                darkMode = state.darkMode,
                savedCount = state.items.size,
                isSidebarRunning = isSidebarRunning,
                onToggleSidebar = {
                    focusManager.clearFocus()
                    onToggleSidebar()
                },
                onToggleVibration = {
                    val willEnable = !state.vibrationEnabled
                    viewModel.toggleVibration()
                    if (willEnable) {
                        HapticHelper.lightTap(context, true)
                    }
                },
                onToggleTheme = { viewModel.toggleDarkMode() },
                onOpenList = {
                    focusManager.clearFocus()
                    showZikirListSheet = true
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 2. Çekilen Zikir Yazma & Görüntüleme Kartı
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = scheme.surfaceVariant,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ÇEKİLEN ZİKİR",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = scheme.secondary
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (localTitle.isNotEmpty()) {
                                SmallPillButton(
                                    label = "Temizle",
                                    containerColor = scheme.surface.copy(alpha = 0.7f),
                                    contentColor = scheme.onSurfaceVariant,
                                    onClick = {
                                        localTitle = ""
                                        viewModel.updateActiveZikirTitle("")
                                        zikirInputFocusRequester.requestFocus()
                                    }
                                )
                            }
                            SmallPillButton(
                                label = "+ Yeni Zikir",
                                containerColor = scheme.primary,
                                contentColor = scheme.onPrimary,
                                onClick = {
                                    focusManager.clearFocus()
                                    showNewZikirDialog = true
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val inputFontSize = when {
                        localTitle.length > 110 -> 15.sp
                        localTitle.length > 50 -> 17.sp
                        else -> 20.sp
                    }

                    OutlinedTextField(
                        value = localTitle,
                        onValueChange = { updated ->
                            val safeText = ZikirTextSanitizer.sanitizeTitle(updated)
                            localTitle = safeText
                            viewModel.updateActiveZikirTitle(safeText)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(zikirInputFocusRequester)
                            .semantics { contentDescription = "Çekilen zikir metni" },
                        placeholder = {
                            Text(
                                text = "Çektiğiniz zikri buraya yazın...",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                                color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                                fontSize = 17.sp
                            )
                        },
                        textStyle = TextStyle(
                            fontSize = inputFontSize,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            color = scheme.onSurface
                        ),
                        minLines = 1,
                        maxLines = 5,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = scheme.surface,
                            unfocusedContainerColor = scheme.surface.copy(alpha = 0.85f),
                            focusedBorderColor = scheme.primary,
                            unfocusedBorderColor = scheme.onSurfaceVariant.copy(alpha = 0.25f)
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Kayıtlı Zikirler Hızlı Geçiş Çipleri
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.items.forEach { item ->
                            val isSelected = item.id == activeItem.id
                            val chipTitle = item.title.ifBlank { "İsimsiz Zikir" }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    focusManager.clearFocus()
                                    viewModel.selectZikir(item.id)
                                    HapticHelper.lightTap(context, state.vibrationEnabled)
                                },
                                label = {
                                    Text(
                                        text = "$chipTitle (${item.count})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = scheme.primary.copy(alpha = 0.22f),
                                    selectedLabelColor = scheme.primary
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3. Büyük Sayaç ve Hedef Halkası
            CounterRingDisplay(
                zikirTitle = localTitle.ifBlank { "Zikir Sayacı" },
                count = activeItem.count,
                target = activeItem.target,
                onEditCountClick = {
                    focusManager.clearFocus()
                    showSetCountDialog = true
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Hedef Seçim Çipleri
            TargetSelectorRow(
                currentTarget = activeItem.target,
                onSelectTarget = { newTarget ->
                    viewModel.setTarget(newTarget)
                    HapticHelper.lightTap(context, state.vibrationEnabled)
                },
                onCustomTargetClick = {
                    focusManager.clearFocus()
                    showCustomTargetDialog = true
                }
            )

            Spacer(modifier = Modifier.weight(1f, fill = false))
            Spacer(modifier = Modifier.height(14.dp))

            // 4. Azaltma (-1) ve Sıfırlama Kontrolleri
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        focusManager.clearFocus()
                        val decreased = viewModel.decrement(1)
                        if (decreased) {
                            HapticHelper.lightTap(context, state.vibrationEnabled)
                        }
                    },
                    enabled = activeItem.count > 0,
                    modifier = Modifier
                        .weight(1.35f)
                        .height(56.dp)
                        .semantics { contentDescription = "Zikir sayısını bir azalt" },
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        width = 1.5.dp,
                        color = if (activeItem.count > 0) scheme.secondary else scheme.onSurfaceVariant.copy(alpha = 0.25f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = scheme.surfaceVariant.copy(alpha = 0.55f),
                        contentColor = scheme.onSurface
                    )
                ) {
                    Text(
                        text = "−1  Azalt",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        focusManager.clearFocus()
                        if (activeItem.count > 0) {
                            showResetDialog = true
                        }
                    },
                    enabled = activeItem.count > 0,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .semantics { contentDescription = "Sayacı sıfırla" },
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (activeItem.count > 0) scheme.error.copy(alpha = 0.7f) else scheme.onSurfaceVariant.copy(alpha = 0.2f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = scheme.error
                    )
                ) {
                    Text(
                        text = "Sıfırla",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 5. Dev Ergonomik +1 ZİKİR ÇEK Ana Tuşu
            MainIncrementButton(
                onIncrement = {
                    focusManager.clearFocus()
                    val reachedTarget = viewModel.increment(1)
                    if (reachedTarget) {
                        HapticHelper.targetReached(context, state.vibrationEnabled)
                    } else {
                        HapticHelper.tick(context, state.vibrationEnabled)
                    }
                }
            )

            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    // Sıfırlama Onay Penceresi
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Sayacı Sıfırla", fontWeight = FontWeight.Bold) },
            text = {
                val label = localTitle.ifBlank { "Seçili zikir" }
                Text("\"$label\" için çekilen ${activeItem.count} adet zikri sıfırlamak istiyor musunuz?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetActiveCount()
                        HapticHelper.lightTap(context, state.vibrationEnabled)
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.error)
                ) {
                    Text("Sıfırla", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Vazgeç")
                }
            }
        )
    }

    // Yeni Zikir Ekleme Penceresi
    if (showNewZikirDialog) {
        NewZikirDialog(
            onDismiss = { showNewZikirDialog = false },
            onConfirm = { title, target ->
                viewModel.addNewZikir(title = title, target = target)
                HapticHelper.lightTap(context, state.vibrationEnabled)
                showNewZikirDialog = false
            }
        )
    }

    // Özel Hedef Belirleme Penceresi
    if (showCustomTargetDialog) {
        NumberInputDialog(
            title = "Özel Hedef Belirle",
            subtitle = "Hedef zikir sayısını girin (Hedefsiz için 0 yazabilirsiniz):",
            initialValue = if (activeItem.target > 0) activeItem.target.toString() else "",
            confirmLabel = "Kaydet",
            onDismiss = { showCustomTargetDialog = false },
            onConfirm = { number ->
                viewModel.setTarget(number)
                showCustomTargetDialog = false
            }
        )
    }

    // Sayacı Manuel Düzenleme Penceresi
    if (showSetCountDialog) {
        NumberInputDialog(
            title = "Zikir Sayısını Düzenle",
            subtitle = "Mevcut zikir sayısını doğrudan girin:",
            initialValue = activeItem.count.toString(),
            confirmLabel = "Güncelle",
            onDismiss = { showSetCountDialog = false },
            onConfirm = { number ->
                viewModel.setExactCount(number)
                showSetCountDialog = false
            }
        )
    }

    // Kayıtlı Zikirlerim Alt Paneli
    if (showZikirListSheet) {
        ModalBottomSheet(
            onDismissRequest = { showZikirListSheet = false },
            containerColor = scheme.surface
        ) {
            ZikirListBottomSheetContent(
                items = state.items,
                activeId = activeItem.id,
                onSelect = { item ->
                    viewModel.selectZikir(item.id)
                    HapticHelper.lightTap(context, state.vibrationEnabled)
                    showZikirListSheet = false
                },
                onDelete = { item ->
                    pendingDeleteItem = item
                },
                onAddNew = {
                    showZikirListSheet = false
                    showNewZikirDialog = true
                }
            )
        }
    }

    // Zikir Silme Onay Penceresi
    pendingDeleteItem?.let { itemToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            title = { Text("Zikri Sil", fontWeight = FontWeight.Bold) },
            text = {
                val label = itemToDelete.title.ifBlank { "İsimsiz Zikir" }
                Text("\"$label\" kaydını (Çekilen: ${itemToDelete.count}) silmek istiyor musunuz?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteZikir(itemToDelete.id)
                        HapticHelper.lightTap(context, state.vibrationEnabled)
                        pendingDeleteItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.error)
                ) {
                    Text("Sil", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text("Vazgeç")
                }
            }
        )
    }
}

@Composable
private fun TopHeaderBar(
    totalCount: Long,
    vibrationEnabled: Boolean,
    darkMode: Boolean,
    savedCount: Int,
    isSidebarRunning: Boolean,
    onToggleSidebar: () -> Unit,
    onToggleVibration: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenList: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Zikirmatik",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.onBackground,
                maxLines = 1,
                softWrap = false
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = scheme.surfaceVariant.copy(alpha = 0.7f)
            ) {
                Text(
                    text = "Toplam: $totalCount",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmallPillButton(
                label = if (isSidebarRunning) "Yan Sayaç: Açık ✕" else "Yan Sayaç",
                containerColor = if (isSidebarRunning) scheme.primary else scheme.secondary.copy(alpha = 0.24f),
                contentColor = if (isSidebarRunning) scheme.onPrimary else scheme.secondary,
                onClick = onToggleSidebar
            )
            SmallPillButton(
                label = if (vibrationEnabled) "Titreşim: Açık" else "Titreşim: Kapalı",
                containerColor = if (vibrationEnabled) scheme.primary.copy(alpha = 0.2f) else scheme.surfaceVariant,
                contentColor = if (vibrationEnabled) scheme.primary else scheme.onSurfaceVariant,
                onClick = onToggleVibration
            )
            SmallPillButton(
                label = if (darkMode) "Gündüz" else "Gece",
                containerColor = scheme.surfaceVariant,
                contentColor = scheme.onSurfaceVariant,
                onClick = onToggleTheme
            )
            SmallPillButton(
                label = "Zikirler ($savedCount)",
                containerColor = scheme.secondary.copy(alpha = 0.2f),
                contentColor = scheme.secondary,
                onClick = onOpenList
            )
        }
    }
}

@Composable
private fun SmallPillButton(
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun CounterRingDisplay(
    zikirTitle: String,
    count: Int,
    target: Int,
    onEditCountClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current

    val rawProgress = remember(count, target) {
        if (target <= 0) {
            1f
        } else {
            val mod = count % target
            when {
                count == 0 -> 0f
                mod == 0 -> 1f
                else -> mod.toFloat() / target.toFloat()
            }
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 220),
        label = "ringProgress"
    )

    val normalizedRingText = remember(zikirTitle) {
        CurvedRingTextHelper.normalizeRingText(zikirTitle)
    }

    val dialSizePx = with(density) { 268.dp.toPx() }
    val strokeWidthPx = with(density) { 13.dp.toPx() }
    val outerRingInnerRadiusPx = ((dialSizePx - strokeWidthPx) / 2f) - (strokeWidthPx / 2f)

    val preferredRingTextPx = with(density) { 13.5.dp.toPx() }
    val minSingleRingTextPx = with(density) { 10.5.dp.toPx() }
    val minDoubleRingTextPx = with(density) { 9.5.dp.toPx() }

    val measurePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val ringPlan = remember(normalizedRingText, outerRingInnerRadiusPx, preferredRingTextPx) {
        CurvedRingTextHelper.prepareRingTextPlan(
            rawText = normalizedRingText,
            outerRingInnerRadiusPx = outerRingInnerRadiusPx,
            preferredTextSizePx = preferredRingTextPx,
            minSingleRingTextSizePx = minSingleRingTextPx,
            minDoubleRingTextSizePx = minDoubleRingTextPx,
            measurePaint = measurePaint
        )
    }

    // Smooth circular flow offset only activates when plan is CircularTicker
    val needsTicker = ringPlan is RingTextPlan.CircularTicker
    var scrollOffsetPx by remember(normalizedRingText) { mutableFloatStateOf(0f) }
    val speedPxPerSec = with(density) { 38.dp.toPx() }
    LaunchedEffect(normalizedRingText, needsTicker) {
        scrollOffsetPx = 0f
        if (needsTicker) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dtSec = (frameNanos - lastNanos) / 1_000_000_000f
                        scrollOffsetPx += speedPxPerSec * dtSec.coerceIn(0f, 0.1f)
                        if (scrollOffsetPx > 1_000_000f) {
                            scrollOffsetPx = 0f
                        }
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }

    val nativePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val nativePath = remember { Path() }
    val nativeOval = remember { RectF() }

    val completedTours = if (target > 0) count / target else 0

    Box(
        modifier = Modifier.size(268.dp),
        contentAlignment = Alignment.Center
    ) {
        val trackColor = scheme.surfaceVariant
        val primaryColor = scheme.primary
        val goldColor = scheme.secondary
        val ringTextColor = scheme.onSurface.copy(alpha = 0.90f)
        val innerGuideColor = scheme.onSurfaceVariant.copy(alpha = 0.12f)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = strokeWidthPx
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            if (target > 0 && animatedProgress > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(primaryColor, goldColor, primaryColor)
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            } else if (target == 0 && count > 0) {
                drawArc(
                    color = primaryColor.copy(alpha = 0.55f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            val outerRingInnerRadius = (diameter / 2f) - (strokeWidth / 2f)

            // Subtle inner guide ring inside the Curved Zikir track
            drawCircle(
                color = innerGuideColor,
                radius = (outerRingInnerRadius - 24.dp.toPx()).coerceAtLeast(10f),
                style = Stroke(width = 1.dp.toPx())
            )

            // Precomputed curved circular text inside the counter ring (zero draw-phase allocations/state writes)
            drawPreparedRingTextPlan(
                plan = ringPlan,
                textColor = ringTextColor,
                scrollOffsetPx = scrollOffsetPx,
                paint = nativePaint,
                path = nativePath,
                oval = nativeOval
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 44.dp)
        ) {
            val countFontSize = when {
                count >= 100_000 -> 38.sp
                count >= 10_000 -> 46.sp
                else -> 58.sp
            }

            Text(
                text = count.toString(),
                fontSize = countFontSize,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { contentDescription = "Çekilen zikir sayısı: $count" }
            )

            val subtitleText = if (target > 0) {
                if (completedTours > 0) {
                    "Hedef: $target • $completedTours. Tur"
                } else {
                    "Hedef: $count / $target"
                }
            } else {
                "Hedefsiz Sayaç"
            }

            Text(
                text = subtitleText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Surface(
                shape = RoundedCornerShape(50),
                color = scheme.surfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onEditCountClick)
            ) {
                Text(
                    text = "Sayıyı Düzenle",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun TargetSelectorRow(
    currentTarget: Int,
    onSelectTarget: (Int) -> Unit,
    onCustomTargetClick: () -> Unit
) {
    val presets = listOf(33, 99, 100, 500, 0)
    val isCustom = currentTarget !in presets
    val scheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        presets.forEach { preset ->
            val selected = currentTarget == preset
            val label = if (preset == 0) "Hedefsiz" else "$preset"
            FilterChip(
                selected = selected,
                onClick = { onSelectTarget(preset) },
                label = {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = scheme.secondary.copy(alpha = 0.22f),
                    selectedLabelColor = scheme.secondary
                )
            )
        }

        FilterChip(
            selected = isCustom,
            onClick = onCustomTargetClick,
            label = {
                Text(
                    text = if (isCustom) "Özel ($currentTarget)" else "Özel Hedef",
                    fontSize = 12.sp,
                    fontWeight = if (isCustom) FontWeight.Bold else FontWeight.Normal
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = scheme.secondary.copy(alpha = 0.22f),
                selectedLabelColor = scheme.secondary
            )
        )
    }
}

@Composable
private fun MainIncrementButton(
    onIncrement: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "buttonScale"
    )

    Button(
        onClick = onIncrement,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .height(106.dp)
            .scale(scale)
            .semantics { contentDescription = "Zikir çek, sayıyı bir artır" },
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = scheme.primary,
            contentColor = scheme.onPrimary
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp
        ),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = scheme.onPrimary.copy(alpha = 0.16f),
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "+1",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = scheme.onPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = "ZİKİR ÇEK",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Artırmak için dokunun",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onPrimary.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun NewZikirDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, target: Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("33") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yeni Zikir Ekle", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = ZikirTextSanitizer.sanitizeTitle(it) },
                    label = { Text("Çekilecek Zikir") },
                    placeholder = { Text("Örn: Hasbünallahu ve ni'mel vekîl") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { input ->
                        targetText = input.filter { it.isDigit() }.take(6)
                    },
                    label = { Text("Hedef Sayı (Hedefsiz için 0)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = targetText.toIntOrNull() ?: 33
                    onConfirm(title, target)
                }
            ) {
                Text("Ekle ve Başla")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}

@Composable
private fun NumberInputDialog(
    title: String,
    subtitle: String,
    initialValue: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, fontSize = 14.sp)
                OutlinedTextField(
                    value = text,
                    onValueChange = { input ->
                        text = input.filter { it.isDigit() }.take(7)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = text.isNotBlank(),
                onClick = {
                    val parsed = text.toIntOrNull() ?: 0
                    onConfirm(parsed)
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}

@Composable
private fun ZikirListBottomSheetContent(
    items: List<ZikirItem>,
    activeId: String,
    onSelect: (ZikirItem) -> Unit,
    onDelete: (ZikirItem) -> Unit,
    onAddNew: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Kayıtlı Zikirlerim",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.onSurface
            )
            Button(
                onClick = onAddNew,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("+ Yeni Zikir")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items, key = { it.id }) { item ->
                val isSelected = item.id == activeId
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceVariant,
                    border = if (isSelected) BorderStroke(1.5.dp, scheme.primary) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelect(item) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title.ifBlank { "İsimsiz Zikir" },
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val targetInfo = if (item.target > 0) "Hedef: ${item.target}" else "Hedefsiz"
                            Text(
                                text = "Çekilen: ${item.count}  •  $targetInfo",
                                fontSize = 13.sp,
                                color = scheme.onSurfaceVariant
                            )
                        }

                        TextButton(onClick = { onDelete(item) }) {
                            Text("Sil", color = scheme.error, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
