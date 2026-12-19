package com.nxv.fundmate.feature.savings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.AmountField
import com.nxv.fundmate.core.designsystem.CardCorner
import com.nxv.fundmate.core.designsystem.ConfettiBurst
import com.nxv.fundmate.core.designsystem.EmptyState
import com.nxv.fundmate.core.designsystem.FabCorner
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.GroupedCard
import com.nxv.fundmate.core.designsystem.HeroCardCorner
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.RingProgress
import com.nxv.fundmate.core.designsystem.SectionHeader
import com.nxv.fundmate.core.designsystem.TopLevelTitle
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.avatarColor
import com.nxv.fundmate.core.designsystem.fundMateTopBarColors
import com.nxv.fundmate.core.designsystem.rememberCountUp
import com.nxv.fundmate.core.designsystem.rememberDrawProgress
import com.nxv.fundmate.core.model.SavingsGoal

@Composable
fun SavingsRoute(viewModel: SavingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SavingsScreen(uiState, viewModel)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavingsScreen(uiState: SavingsUiState, viewModel: SavingsViewModel) {
    Scaffold(
        topBar = {
            TopAppBar(title = {
                TopLevelTitle(stringResource(R.string.savings_title))
            }, colors = fundMateTopBarColors())
        },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::onCreateClick, shape = RoundedCornerShape(FabCorner)) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.savings_add))
            }
        }
    ) { padding ->
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
        } else {
            GoalList(uiState.goals, viewModel::onSelect, viewModel::onCreateClick, Modifier.padding(padding))
        }
    }
    if (uiState.creating) CreateGoalDialog(uiState, viewModel)
    uiState.selected?.let { GoalDialog(it, uiState, viewModel) }
}

@Composable
internal fun GoalList(
    goals: List<SavingsGoal>,
    onSelect: (SavingsGoal) -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (goals.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.Savings,
                    title = stringResource(R.string.savings_empty_title),
                    message = stringResource(R.string.savings_empty_message)
                )
            }
        } else {
            item { TotalsCard(SavingsTotals.of(goals)) }
            item { SectionHeader(stringResource(R.string.savings_your_goals)) }
            items(goals, key = { it.id }) { goal -> GoalCard(goal, onSelect, Modifier.animateItem()) }
        }
        item { AddGoalCard(onCreate) }
    }
}

@Composable
private fun TotalsCard(totals: SavingsTotals) {
    val onHero = FundMateTheme.colors.onHero
    val draw = rememberDrawProgress()
    val gradient = Brush.linearGradient(
        listOf(FundMateTheme.colors.heroGradientStart, FundMateTheme.colors.heroGradientEnd)
    )
    CompositionLocalProvider(LocalContentColor provides onHero) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(HeroCardCorner)).background(gradient).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.savings_saved_total), style = MaterialTheme.typography.labelLarge)
            MoneyText(rememberCountUp(totals.saved), style = MaterialTheme.typography.displaySmall, color = onHero)
            LinearProgressIndicator(
                progress = { totals.fraction * draw },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = onHero,
                trackColor = onHero.copy(alpha = TRACK_ALPHA),
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
            Text(
                stringResource(
                    R.string.savings_total_line,
                    totals.percent,
                    VndFormatter.format(totals.target),
                    totals.goalCount
                ),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun GoalCard(goal: SavingsGoal, onSelect: (SavingsGoal) -> Unit, modifier: Modifier = Modifier) {
    val colors = FundMateTheme.colors
    var wasReached by remember(goal.id) { mutableStateOf(goal.isReached) }
    var burst by remember(goal.id) { mutableStateOf(false) }
    LaunchedEffect(goal.isReached) {
        // Only a goal that reaches 100% while the screen is open celebrates; one that was already done does not.
        if (goal.isReached && !wasReached) burst = true
        wasReached = goal.isReached
    }
    val ringColor = if (goal.isReached) colors.income else avatarColor(goal.id)
    GroupedCard(
        modifier
            .clickable(onClickLabel = stringResource(R.string.savings_open)) { onSelect(goal) }
            .testTag(SavingsTestTags.goal(goal.id))
    ) {
        Box {
            Row(
                Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RingProgress(fraction = goal.percent / PERCENT_SCALE, label = goal.name, color = ringColor)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        Text(
                            goal.name,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (goal.isReached) DoneBadge()
                    }
                    Text(
                        stringResource(
                            R.string.savings_of,
                            VndFormatter.format(goal.saved),
                            VndFormatter.format(goal.target)
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        if (goal.isReached) {
                            stringResource(R.string.savings_reached)
                        } else {
                            stringResource(R.string.savings_remaining, VndFormatter.format(goal.left))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (burst) ConfettiBurst(seed = goal.id.hashCode(), modifier = Modifier.matchParentSize())
        }
    }
}

@Composable
private fun DoneBadge() {
    val income = FundMateTheme.colors.income
    Text(
        stringResource(R.string.savings_done),
        modifier = Modifier.clip(CircleShape).background(income.copy(alpha = BADGE_ALPHA))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun AddGoalCard(onCreate: () -> Unit) {
    val dash = MaterialTheme.colorScheme.outlineVariant
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onCreate)
            .drawBehind {
                drawRoundRect(
                    color = dash,
                    cornerRadius = CornerRadius(CardCorner.toPx()),
                    style = Stroke(width = DashStroke.toPx(), pathEffect = PathEffect.dashPathEffect(DashPattern))
                )
            }
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            stringResource(R.string.savings_add_card),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            stringResource(R.string.savings_add_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private const val TRACK_ALPHA = 0.25f
private const val BADGE_ALPHA = 0.18f
private const val PERCENT_SCALE = 100f
private val DashStroke = 2.dp
private val DashPattern = floatArrayOf(24f, 16f)

@Composable
private fun CreateGoalDialog(state: SavingsUiState, viewModel: SavingsViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::onDismiss,
        title = { Text(stringResource(R.string.savings_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.newName,
                    onValueChange = viewModel::onNameChange,
                    label = { Text(stringResource(R.string.savings_name)) },
                    isError = state.nameError,
                    supportingText = if (state.nameError) {
                        { Text(stringResource(R.string.savings_name_error)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AmountField(
                    digits = state.newTargetText,
                    onDigitsChange = viewModel::onTargetChange,
                    label = stringResource(R.string.savings_target),
                    errorText = if (state.targetError) stringResource(R.string.add_amount_error) else null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = viewModel::onCreate) { Text(stringResource(R.string.add_save)) } },
        dismissButton = { TextButton(onClick = viewModel::onDismiss) { Text(stringResource(R.string.add_cancel)) } }
    )
}

@Composable
private fun GoalDialog(goal: SavingsGoal, state: SavingsUiState, viewModel: SavingsViewModel) {
    if (state.confirmDelete) {
        AlertDialog(
            onDismissRequest = viewModel::onDismiss,
            title = { Text(stringResource(R.string.savings_delete_title)) },
            text = { Text(stringResource(R.string.savings_delete_text)) },
            confirmButton = {
                TextButton(onClick = viewModel::onDeleteConfirm) { Text(stringResource(R.string.group_delete)) }
            },
            dismissButton = { TextButton(onClick = viewModel::onDismiss) { Text(stringResource(R.string.add_cancel)) } }
        )
        return
    }
    AlertDialog(
        onDismissRequest = viewModel::onDismiss,
        title = { Text(goal.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(
                        R.string.savings_of,
                        VndFormatter.format(goal.saved),
                        VndFormatter.format(goal.target)
                    )
                )
                AmountField(
                    digits = state.amountText,
                    onDigitsChange = viewModel::onAmountChange,
                    label = stringResource(R.string.savings_amount),
                    errorText = if (state.showAmountError) stringResource(R.string.savings_amount_error) else null,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = viewModel::onWithdraw) { Text(stringResource(R.string.savings_withdraw)) }
                    TextButton(onClick = viewModel::onDeleteRequest) { Text(stringResource(R.string.savings_delete)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::onDeposit) { Text(stringResource(R.string.savings_deposit)) }
        },
        dismissButton = { TextButton(onClick = viewModel::onDismiss) { Text(stringResource(R.string.add_cancel)) } }
    )
}

object SavingsTestTags {
    fun goal(id: String) = "savings_goal_$id"
}
