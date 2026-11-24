package com.cauri.feature.insights.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cauri.core.data.model.BudgetProgress
import com.cauri.core.data.model.BudgetsOverview
import com.cauri.core.data.model.Category
import com.cauri.core.design.R as DesignR
import com.cauri.core.design.component.pressScale
import com.cauri.core.design.format.formatFcfa
import io.github.krawist.design.glass.GlassSurface
import com.cauri.core.design.theme.CauriSpacing
import com.cauri.core.design.theme.CauriTheme
import com.cauri.feature.insights.R
import java.time.format.DateTimeFormatter
import kotlin.math.abs

// Above the floating bottom bar of the app.
private val BottomSpace = 120.dp
private val ButtonSize = 44.dp
private val SummaryRadius = 28.dp
private val CardRadius = 22.dp
private val ShareHeight = 12.dp
private val ChipRadius = 10.dp

/**
 * « Budgets »: what the budgets have left this month and a day, the share each one spent, then one card per budget
 * (opening its sheet), and what no budget covers; « + » creates one.
 */
@Composable
internal fun BudgetsScreen(viewModel: BudgetsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = CauriTheme.palette
    val overview = state.overview
    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(
            start = CauriSpacing.xl,
            top = CauriSpacing.xxl,
            end = CauriSpacing.xl,
            bottom = BottomSpace,
        ),
        verticalArrangement = Arrangement.spacedBy(CauriSpacing.m + 2.dp),
    ) {
        item { Header(state = state, onNew = viewModel::onNew) }
        if (overview != null) {
            if (overview.budgets.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.budgets_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )
                }
            } else {
                item { Summary(overview = overview) }
                items(items = overview.budgets, key = { it.budget.id }) { progress ->
                    BudgetCard(
                        progress = progress,
                        categories = state.categories,
                        onClick = { viewModel.onEdit(progress.budget) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            if (overview.outside > 0) {
                item {
                    Text(
                        text = stringResource(R.string.budgets_outside, formatFcfa(overview.outside)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        modifier = Modifier.padding(horizontal = CauriSpacing.xs),
                    )
                }
            }
        }
    }
    state.draft?.let { draft -> BudgetSheet(draft = draft, state = state, actions = viewModel) }
}

// « Budgets », the month and its days left, and « + ».
@Composable
private fun Header(state: BudgetsUiState, onNew: () -> Unit) {
    val palette = CauriTheme.palette
    val locale = LocalConfiguration.current.locales[0]
    val month = state.month.format(DateTimeFormatter.ofPattern("LLLL", locale))
        .replaceFirstChar { it.titlecase(locale) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = stringResource(R.string.budgets_title),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.ink,
            )
            state.overview?.let { overview ->
                Text(
                    text = pluralStringResource(
                        R.plurals.budgets_days_left,
                        overview.daysLeft,
                        month,
                        overview.daysLeft,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
        }
        Box(
            modifier = Modifier
                .size(ButtonSize)
                .pressScale()
                .background(palette.accent, CircleShape)
                .clickable(role = Role.Button, onClick = onNew),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(DesignR.drawable.ic_nav_add),
                contentDescription = stringResource(R.string.budgets_new),
                tint = palette.onAccent,
            )
        }
    }
}

// « Reste à dépenser », what is left, out of what is budgeted and a day, and the share each budget spent.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(overview: BudgetsOverview) {
    val palette = CauriTheme.palette
    GlassSurface(shape = RoundedCornerShape(SummaryRadius), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(CauriSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(CauriSpacing.m),
        ) {
            // Gone over all together: how far, never a negative amount left.
            val over = overview.remaining < 0
            Text(
                text = stringResource(if (over) R.string.budgets_over_total else R.string.budgets_left_to_spend),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.muted,
            )
            Text(
                text = buildAnnotatedString {
                    append(formatFcfa(abs(overview.remaining)))
                    withStyle(SpanStyle(fontSize = 22.sp, color = palette.muted)) { append(" F") }
                },
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = if (over) palette.coralText else palette.ink,
            )
            Text(
                text = stringResource(
                    R.string.budgets_of_budgeted,
                    formatFcfa(overview.budgeted),
                    formatFcfa(overview.perDay),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
            Shares(overview = overview)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(CauriSpacing.m),
                verticalArrangement = Arrangement.spacedBy(CauriSpacing.xs),
            ) {
                overview.budgets.forEach { progress ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(CauriSpacing.xs + 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BudgetDot(color = progress.budget.color, size = 8.dp)
                        Text(
                            text = progress.budget.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                        )
                    }
                }
            }
        }
    }
}

// One bar: what each budget spent, up to what it may spend, out of all that is budgeted.
@Composable
private fun Shares(overview: BudgetsOverview) {
    val palette = CauriTheme.palette
    val shares = overview.budgets.map { it to minOf(it.spent, it.available) }.filter { it.second > 0 }
    val rest = overview.budgeted - shares.sumOf { it.second }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ShareHeight)
            .clip(RoundedCornerShape(ShareHeight / 2))
            .background(palette.track),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        shares.forEach { (progress, share) ->
            Box(Modifier.weight(share.toFloat()).fillMaxHeight().background(colorOf(progress.budget.color)))
        }
        if (rest > 0) Spacer(Modifier.weight(rest.toFloat()))
    }
}

// A budget: its mark and name, what is left or how far over, its bar, its categories and « 60 000 / 90 000 F ».
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetCard(
    progress: BudgetProgress,
    categories: List<Category>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = CauriTheme.palette
    val budget = progress.budget
    val names = categories.filter { it.id in budget.categoryIds }.map { it.name }
    GlassSurface(
        shape = RoundedCornerShape(CardRadius),
        modifier = modifier.fillMaxWidth().pressScale().clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(CauriSpacing.l),
            verticalArrangement = Arrangement.spacedBy(CauriSpacing.m - 2.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(CauriSpacing.m - 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BudgetDot(color = budget.color)
                Text(
                    text = budget.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.ink,
                    modifier = Modifier.weight(1f),
                )
                LeftOrOver(progress = progress)
            }
            BudgetBar(spent = progress.spent, available = progress.available, color = budget.color)
            Row(verticalAlignment = Alignment.CenterVertically) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(CauriSpacing.xs + 2.dp),
                    verticalArrangement = Arrangement.spacedBy(CauriSpacing.xs + 2.dp),
                ) {
                    names.forEach { name ->
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = palette.muted,
                            modifier = Modifier
                                .background(palette.chip, RoundedCornerShape(ChipRadius))
                                .padding(horizontal = CauriSpacing.m - 2.dp, vertical = CauriSpacing.xs),
                        )
                    }
                }
                Text(
                    text = stringResource(
                        R.string.budgets_spent_of,
                        formatFcfa(progress.spent),
                        formatFcfa(progress.available),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    modifier = Modifier.padding(start = CauriSpacing.s),
                )
            }
        }
    }
}

/** « Reste 30 000 F », or « Dépassé de 3 500 F » in coral. */
@Composable
internal fun LeftOrOver(progress: BudgetProgress) {
    val palette = CauriTheme.palette
    val over = progress.spent > progress.available
    Text(
        text = if (over) {
            stringResource(R.string.budgets_over, formatFcfa(progress.spent - progress.available))
        } else {
            stringResource(R.string.budgets_left, formatFcfa(progress.available - progress.spent))
        },
        style = MaterialTheme.typography.bodySmall.copy(
            fontWeight = if (over) FontWeight.Bold else FontWeight.SemiBold,
        ),
        color = if (over) palette.coralText else palette.ink,
        maxLines = 1,
    )
}
