package com.nxv.fundmate.feature.budget

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.BudgetBar
import com.nxv.fundmate.core.designsystem.BudgetGauge
import com.nxv.fundmate.core.designsystem.CategoryAvatar
import com.nxv.fundmate.core.designsystem.EmptyState
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.GaugeOverColor
import com.nxv.fundmate.core.designsystem.GroupedCard
import com.nxv.fundmate.core.designsystem.HeroCardCorner
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.RoundIconButton
import com.nxv.fundmate.core.designsystem.TABULAR_NUMBERS
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.fundMateTopBarColors
import com.nxv.fundmate.core.designsystem.ringPercent
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetLevel
import com.nxv.fundmate.core.model.BudgetOverview
import com.nxv.fundmate.core.model.BudgetPeriodKind
import com.nxv.fundmate.core.model.BudgetSpan
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.MonthBudgets
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.feature.ledger.categoryLabel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val ScreenPadding = 20.dp
private val HeroShape = RoundedCornerShape(HeroCardCorner)
private val PillShape = RoundedCornerShape(16.dp)
private val ContentMaxWidth = 640.dp
private const val PILL_ALPHA = 0.16f
private const val LABEL_ALPHA = 0.92f
internal val RangeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d/M")

@Composable
fun BudgetRoute(
    onBack: () -> Unit,
    onOpenDetail: (categoryId: String, span: BudgetSpan, walletId: String?) -> Unit = { _, _, _ -> },
    viewModel: BudgetViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lastRemoved by viewModel.lastRemoved.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var notificationsAllowed by remember { mutableStateOf(notificationsAllowed(context)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsAllowed = it
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val removedLabel = lastRemoved?.let { removed ->
        removed.category?.let { categoryLabel(it) } ?: stringResource(R.string.budget_all)
    }
    LaunchedEffect(lastRemoved) {
        if (lastRemoved == null) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = resources.getString(R.string.budget_removed, removedLabel.orEmpty()),
            actionLabel = resources.getString(R.string.ledger_undo),
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.onUndoRemove() else viewModel.onRemovedShown()
    }
    BudgetScreen(
        uiState = uiState,
        showNotificationPrompt = !notificationsAllowed && uiState.alertsEnabled && uiState.overview?.isEmpty == false,
        snackbarHostState = snackbarHostState,
        actions = BudgetActions(
            onBack = onBack,
            onPreviousMonth = viewModel::onPreviousMonth,
            onNextMonth = viewModel::onNextMonth,
            onCreate = viewModel::onCreate,
            onEdit = viewModel::onEdit,
            onRemove = viewModel::onRemove,
            onOpen = { onOpenDetail(it, uiState.span, uiState.walletId) },
            onWalletChange = viewModel::onWalletChange,
            onKindChange = viewModel::onKindChange,
            onStartDayChange = viewModel::onStartDayChange,
            onAlertsChange = viewModel::onAlertsChange,
            onAllowNotifications = {
                // The prompt only shows from Android 13, where the permission exists.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        ),
        editorActions = BudgetEditorActions(
            onSelect = viewModel::onSelect,
            onAmountChange = viewModel::onAmountChange,
            onUseSuggestion = viewModel::onUseSuggestion,
            onFromNextMonthChange = viewModel::onFromNextMonthChange,
            onRolloverChange = viewModel::onRolloverChange,
            onSave = viewModel::onSave,
            onRemove = viewModel::onRemove,
            onDismiss = viewModel::onDismiss
        )
    )
}

/**
 * What the screen can ask for. [onEdit], [onRemove] and [onOpen] (the detail screen) take a category id or
 * [Budget.ALL_EXPENSES_ID].
 */
data class BudgetActions(
    val onBack: () -> Unit = {},
    val onPreviousMonth: () -> Unit = {},
    val onNextMonth: () -> Unit = {},
    val onCreate: () -> Unit = {},
    val onEdit: (String) -> Unit = {},
    val onRemove: (String) -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onStartDayChange: (Int) -> Unit = {},
    val onAlertsChange: (Boolean) -> Unit = {},
    val onAllowNotifications: () -> Unit = {},
    val onWalletChange: (String?) -> Unit = {},
    val onKindChange: (BudgetPeriodKind) -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    uiState: BudgetUiState,
    modifier: Modifier = Modifier,
    showNotificationPrompt: Boolean = false,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    actions: BudgetActions = BudgetActions(),
    editorActions: BudgetEditorActions = BudgetEditorActions()
) {
    var actionsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var showStartDay by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = fundMateTopBarColors(),
                title = { Text(stringResource(R.string.budget_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.add_back))
                    }
                },
                actions = {
                    IconButton(onClick = {
                        showStartDay = true
                    }, modifier = Modifier.testTag(BudgetTestTags.SETTINGS)) {
                        Icon(Icons.Outlined.CalendarMonth, stringResource(R.string.budget_settings))
                    }
                }
            )
        }
    ) { padding ->
        BudgetContent(
            uiState = uiState,
            actions = actions,
            showNotificationPrompt = showNotificationPrompt,
            onLongClick = { actionsFor = it },
            modifier = Modifier.padding(padding)
        )
    }

    val target = actionsFor
    if (target != null) {
        BudgetRowActionsSheet(
            onEdit = {
                actionsFor = null
                actions.onEdit(target)
            },
            onDelete = {
                actionsFor = null
                actions.onRemove(target)
            },
            onDismiss = { actionsFor = null }
        )
    }
    uiState.editor?.let { BudgetEditorSheet(it, uiState.span, editorActions) }
    if (showStartDay) {
        BudgetSettingsDialog(
            startDay = uiState.startDay,
            alertsEnabled = uiState.alertsEnabled,
            onConfirm = { day, alerts ->
                showStartDay = false
                if (day != uiState.startDay) actions.onStartDayChange(day)
                if (alerts != uiState.alertsEnabled) actions.onAlertsChange(alerts)
            },
            onDismiss = { showStartDay = false }
        )
    }
}

@Composable
private fun BudgetContent(
    uiState: BudgetUiState,
    actions: BudgetActions,
    showNotificationPrompt: Boolean,
    onLongClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val overview = uiState.overview
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "kinds") { PeriodKindPicker(uiState.span.kind, actions.onKindChange) }
        item(key = "month") { MonthSwitcher(uiState, actions.onPreviousMonth, actions.onNextMonth) }
        if (uiState.wallets.isNotEmpty()) {
            item(key = "wallets") { WalletPicker(uiState.wallets, uiState.walletId, actions.onWalletChange) }
        }
        if (overview != null) {
            item(key = "hero") { BudgetHero(overview, uiState.span.kind, Modifier.widthIn(max = ContentMaxWidth)) }
        }
        item(key = "action") {
            if (uiState.canEdit) {
                Button(onClick = actions.onCreate, modifier = Modifier.testTag(BudgetTestTags.CREATE)) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.budget_create), Modifier.padding(start = 8.dp))
                }
            } else {
                Text(
                    stringResource(R.string.budget_past),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        if (showNotificationPrompt) {
            item(key = "notifications") {
                NotificationPrompt(actions.onAllowNotifications, Modifier.widthIn(max = ContentMaxWidth))
            }
        }
        if (overview != null && overview.isEmpty) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Outlined.PieChart,
                    title = stringResource(R.string.budget_empty_title, thisPeriodInSentence(uiState.span.kind)),
                    message = stringResource(R.string.budget_empty_message),
                    modifier = Modifier.testTag(BudgetTestTags.EMPTY)
                )
            }
        } else if (overview != null) {
            item(key = "rows") {
                BudgetRows(
                    overview = overview,
                    unit = periodUnit(uiState.span.kind),
                    onClick = actions.onOpen,
                    onLongClick = { if (uiState.canEdit) onLongClick(it) },
                    modifier = Modifier.widthIn(max = ContentMaxWidth)
                )
            }
        }
    }
}

/** "‹ Tháng 12/2026 ›" (or the week, quarter, year), with "Đặt trước" under a period that has not started. */
@Composable
private fun MonthSwitcher(uiState: BudgetUiState, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        RoundIconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.ledger_previous))
        }
        Column(Modifier.widthIn(min = 150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                periodTitle(uiState.span),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            val period = uiState.overview?.period
            if (uiState.span.kind == BudgetPeriodKind.MONTH && uiState.startDay != 1 && period != null) {
                Text(
                    stringResource(
                        R.string.budget_period_range,
                        period.start.format(RangeFormatter),
                        period.end.format(RangeFormatter)
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (period != null && period.start > uiState.today) {
                Text(
                    stringResource(R.string.budget_planned),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        RoundIconButton(onClick = onNext, enabled = uiState.canGoNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.ledger_next))
        }
    }
}

/** Gradient card: the gauge with "Số tiền bạn có thể chi", then total, spent and days left. */
@Composable
private fun BudgetHero(overview: BudgetOverview, kind: BudgetPeriodKind, modifier: Modifier = Modifier) {
    val colors = FundMateTheme.colors
    val gradient = Brush.linearGradient(listOf(colors.heroGradientStart, colors.heroGradientEnd))
    val over = overview.level == BudgetLevel.OVER
    CompositionLocalProvider(LocalContentColor provides colors.onHero) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(HeroShape)
                .background(gradient)
                .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 16.dp)
                .testTag(BudgetTestTags.HERO),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BudgetGauge(
                progress = overview.progress,
                over = over,
                description = stringResource(R.string.budget_gauge_cd, ringPercent(overview.progress))
            ) {
                if (over) {
                    Text(
                        stringResource(R.string.budget_over_total),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.clip(PillShape).background(GaugeOverColor).padding(horizontal = 10.dp)
                    )
                } else {
                    Text(
                        stringResource(R.string.budget_can_spend),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                MoneyText(
                    overview.canSpend,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.onHero
                )
                val dailySafe = overview.pace.dailySafe
                if (dailySafe != null && overview.todayFraction != null) {
                    Text(
                        stringResource(R.string.budget_daily_safe, VndFormatter.format(dailySafe)),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TABULAR_NUMBERS)
                    )
                }
            }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroStat(VndFormatter.short(overview.total), stringResource(R.string.budget_total))
                HeroStat(VndFormatter.short(overview.spent), stringResource(R.string.budget_spent_total))
                HeroStat(
                    pluralStringResource(R.plurals.budget_days, overview.daysLeft, overview.daysLeft),
                    stringResource(R.string.budget_days_label, periodUnit(kind))
                )
            }
        }
    }
}

@Composable
private fun RowScope.HeroStat(value: String, label: String) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(PillShape)
            .background(LocalContentColor.current.copy(alpha = PILL_ALPHA))
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = TABULAR_NUMBERS
            ),
            maxLines = 1
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalContentColor.current.copy(alpha = LABEL_ALPHA),
            maxLines = 2,
            textAlign = TextAlign.Center
        )
    }
}

/** The overall limit first (when set), then each category limit, the largest share spent first. */
@Composable
private fun BudgetRows(
    overview: BudgetOverview,
    unit: String,
    onClick: (String) -> Unit,
    onLongClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lines = buildList {
        overview.overall?.let {
            val id = Budget.ALL_EXPENSES_ID
            add(BudgetLine(id, null, it.limit, it.spent, it.progress, it.level, overview.carried[id] ?: 0L))
        }
        overview.rows.forEach {
            val id = it.budget.category.id
            add(
                BudgetLine(
                    id,
                    it.budget.category,
                    it.budget.amount,
                    it.spent,
                    it.progress,
                    it.level,
                    overview.carried[id] ?: 0L
                )
            )
        }
    }
    GroupedCard(modifier.fillMaxWidth()) {
        lines.forEachIndexed { index, line ->
            if (index > 0) {
                HorizontalDivider(Modifier.padding(start = 68.dp), color = MaterialTheme.colorScheme.surfaceVariant)
            }
            BudgetLineRow(
                line = line,
                unit = unit,
                todayFraction = overview.todayFraction,
                showTodayLabel = index == 0,
                onClick = { onClick(line.id) },
                onLongClick = { onLongClick(line.id) }
            )
        }
    }
}

/** One row of the list; [category] null is "Tất cả khoản chi". */
private data class BudgetLine(
    val id: String,
    val category: Category?,
    val limit: Long,
    val spent: Long,
    val progress: Float,
    val level: BudgetLevel,
    /** Part of [limit] carried over from the month before. */
    val carried: Long = 0
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BudgetLineRow(
    line: BudgetLine,
    unit: String,
    todayFraction: Float?,
    showTodayLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val label = line.category?.let { categoryLabel(it) } ?: stringResource(R.string.budget_all)
    val over = line.level == BudgetLevel.OVER
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClickLabel = stringResource(R.string.budget_action_open),
                onLongClickLabel = stringResource(R.string.ledger_more),
                onLongClick = onLongClick,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(BudgetTestTags.row(line.id)),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BudgetIcon(line.category, size = 40.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val numbers = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR_NUMBERS)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1)
                Text(
                    VndFormatter.format(line.limit),
                    style = numbers.copy(fontWeight = FontWeight.SemiBold)
                )
            }
            if (line.carried > 0) {
                Text(
                    stringResource(R.string.budget_carried, VndFormatter.format(line.carried), unit),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TABULAR_NUMBERS),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val small = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TABULAR_NUMBERS)
                Text(
                    stringResource(R.string.budget_spent, VndFormatter.format(line.spent)),
                    style = small,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (over) {
                    Text(
                        stringResource(R.string.budget_over_short, VndFormatter.format(line.spent - line.limit)),
                        style = small.copy(fontWeight = FontWeight.SemiBold),
                        color = FundMateTheme.colors.expense
                    )
                } else {
                    Text(
                        stringResource(R.string.budget_remaining, VndFormatter.format(line.limit - line.spent)),
                        style = small,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            BudgetBar(
                progress = line.progress,
                level = line.level,
                todayFraction = todayFraction,
                showTodayLabel = showTodayLabel,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

/** Long press on a row: "Sửa" or "Xoá". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetRowActionsSheet(onEdit: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 8.dp).testTag(BudgetTestTags.ACTIONS)) {
            listOf(
                Triple(Icons.Outlined.Edit, R.string.budget_action_edit, onEdit),
                Triple(Icons.Outlined.Delete, R.string.budget_action_delete, onDelete)
            ).forEach { (icon, label, action) ->
                TextButton(
                    onClick = action,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                ) {
                    Icon(icon, contentDescription = null)
                    Text(
                        stringResource(label),
                        modifier = Modifier.weight(1f).padding(start = 16.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

object BudgetTestTags {
    const val HERO = "budget_hero"
    const val CREATE = "budget_create"
    const val EMPTY = "budget_empty"
    const val ACTIONS = "budget_actions"
    const val EDITOR = "budget_editor"
    const val SAVE = "budget_save"
    const val SETTINGS = "budget_settings"
    const val WALLETS = "budget_wallets"
    const val ROLLOVER = "budget_rollover"
    const val KINDS = "budget_kinds"
    fun kind(kind: BudgetPeriodKind) = "budget_kind_${kind.name}"
    fun wallet(id: String?) = "budget_wallet_${id ?: "all"}"
    const val START_DAY = "budget_start_day"
    const val ALERTS = "budget_alerts"
    const val NOTIFICATION_PROMPT = "budget_notification_prompt"
    fun startDay(day: Int) = "budget_start_day_$day"
    fun row(categoryId: String) = "budget_row_$categoryId"
    fun choice(id: String) = "budget_choice_$id"
}

@Preview(showBackground = true)
@Composable
private fun BudgetScreenPreview() {
    val month = YearMonth.of(2026, 12)
    val today = LocalDate.of(2026, 12, 20)
    val budgets = MonthBudgets(null, listOf(Budget(Category.FOOD, 5_000_000), Budget(Category.GROUP_FUND, 1_000_000)))
    val summary = MonthSummary.from(
        listOf(
            Transaction("a", TransactionType.EXPENSE, 3_100_000, Category.FOOD, "", today, 1),
            Transaction("b", TransactionType.EXPENSE, 1_200_000, Category.GROUP_FUND, "", today, 2)
        )
    )
    FundMateTheme(dynamicColor = false) {
        BudgetScreen(BudgetUiState(month, today, BudgetOverview.of(budgets, summary, month, today), canGoNext = true))
    }
}
