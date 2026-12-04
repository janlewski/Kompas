package app.kompas.ui.trends

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kompas.AppContainer
import app.kompas.R
import app.kompas.domain.analytics.*
import app.kompas.domain.model.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.ceil

private data class TrendsData(
    val today: LocalDate,
    val mask: Int,
    val enabled: Boolean,
    val series: Map<TileKind, List<DayPoint>>,
)

@Composable
fun TrendsScreen(container: AppContainer) {
    var data by remember { mutableStateOf<TrendsData?>(null) }
    var period by remember { mutableIntStateOf(28) }
    LaunchedEffect(container) {
        val settings = container.settings.get()
        val today =
            container.clock
                .instant()
                .atZone(container.zones.zoneId())
                .toLocalDate()
        // 120 inclusive days, including today; the baseline independently excludes today.
        val start = today.minusDays(119)
        val checkins = container.checkIns.between(start, today).groupBy { it.localDate }
        val sleeps = container.sleep.between(start, today).associate { it.wakeDate to it.durationMinutes.toDouble() }
        val series =
            listOf(TileKind.STRESS, TileKind.PHYSICAL, TileKind.MENTAL).associateWith { kind ->
                val values =
                    checkins.mapValues { (_, entries) ->
                        entries.mapNotNull { entry ->
                            when (kind) {
                                TileKind.STRESS -> entry.stress
                                TileKind.PHYSICAL -> entry.physical
                                else -> entry.mental
                            }
                        }
                    }
                DayAggregator.series(values, start, today)
            } + (
                TileKind.SLEEP to
                    generateSequence(start) { it.plusDays(1).takeIf { d -> !d.isAfter(today) } }
                        .map { DayPoint(it, sleeps[it]) }
                        .toList()
            )
        data = TrendsData(today, settings.enabledTilesMask, settings.trendsEnabled, series)
    }
    val state = data
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state == null) {
            Text(stringResource(R.string.loading))
            return@Column
        }
        if (!state.enabled) {
            Text(stringResource(R.string.trends_off))
            return@Column
        }
        val options = listOf(14 to R.string.period_14, 28 to R.string.period_28, 84 to R.string.period_12w)
        if (LocalConfiguration.current.fontScale >= 1.5f) {
            Column {
                options.forEach { (days, label) ->
                    FilterChip(
                        selected = period == days,
                        onClick = { period = days },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { (days, label) ->
                    FilterChip(selected = period == days, onClick = {
                        period = days
                    }, label = { Text(stringResource(label)) }, modifier = Modifier.weight(1f))
                }
            }
        }
        val kinds =
            listOf(
                TileKind.SLEEP to TILE_SLEEP,
                TileKind.STRESS to TILE_STRESS,
                TileKind.PHYSICAL to TILE_PHYSICAL,
                TileKind.MENTAL to TILE_MENTAL,
            ).filter { state.mask and it.second != 0 }
                .map { it.first }
        kinds.forEach { kind -> TrendCard(kind, state.series.getValue(kind), state.today, period) }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.trends_week_title), style = MaterialTheme.typography.titleMedium)
                kinds.forEach { kind -> WeeklyRow(kind, state.series.getValue(kind), state.today) }
            }
        }
        if (TileKind.SLEEP in kinds) {
            kinds.filter { it != TileKind.SLEEP }.forEach { kind ->
                PatternCard(kind, state.series.getValue(TileKind.SLEEP), state.series.getValue(kind))
            }
        }
        Text(stringResource(R.string.not_medical_advice), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable private fun tileName(kind: TileKind): String =
    stringResource(
        when (kind) {
            TileKind.SLEEP -> R.string.tile_sleep
            TileKind.STRESS -> R.string.tile_stress
            TileKind.PHYSICAL -> R.string.tile_physical
            TileKind.MENTAL -> R.string.tile_mental
        },
    )

@Composable private fun valueText(
    kind: TileKind,
    value: Double,
): String =
    if (kind == TileKind.SLEEP) {
        val minutes = value.toInt()
        stringResource(R.string.trends_duration, minutes / 60, minutes % 60)
    } else {
        val number = String.format(LocalConfiguration.current.locales[0], "%.1f", value)
        val index = roundHalfTowardNeutral(value).coerceIn(1, 5) - 1
        val labels = if (kind == TileKind.STRESS) listOf(R.string.rating_stress_1, R.string.rating_stress_2, R.string.rating_stress_3, R.string.rating_stress_4, R.string.rating_stress_5) else listOf(R.string.rating_feel_1, R.string.rating_feel_2, R.string.rating_feel_3, R.string.rating_feel_4, R.string.rating_feel_5)
        stringResource(R.string.trends_rating_value, number, stringResource(labels[index]))
    }

@Composable internal fun TrendCard(
    kind: TileKind,
    all: List<DayPoint>,
    today: LocalDate,
    period: Int,
) {
    val points = all.takeLast(period)
    val baseline =
        Baseline.usualRange(
            all
                .filter {
                    it.date >= today.minusDays(28) && it.date < today
                }.mapNotNull { it.value },
        )
    val rolling = Baseline.rollingMedian(all).takeLast(period)
    val coverage = pluralStringResource(R.plurals.trends_coverage, points.size, points.count { it.value != null }, points.size)
    val name = tileName(kind)
    var expanded by remember(kind) { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val dates = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            Text(coverage, style = MaterialTheme.typography.bodySmall)
            val last = points.lastOrNull { it.value != null }
            val lastText = if (last == null) stringResource(R.string.trends_missing) else stringResource(R.string.trends_table_row, last.date.format(dates), valueText(kind, last.value!!))
            val summary = stringResource(R.string.trends_chart_summary, name, coverage, lastText)
            val primary = MaterialTheme.colorScheme.primary
            val outline = MaterialTheme.colorScheme.outline
            val grid = MaterialTheme.colorScheme.outlineVariant
            val maxValue =
                if (kind ==
                    TileKind.SLEEP
                ) {
                    maxOf(720.0, points.mapNotNull { it.value }.maxOrNull() ?: 0.0, baseline.high ?: 0.0)
                } else {
                    5.0
                }
            val minValue = if (kind == TileKind.SLEEP) 0.0 else 1.0
            val scale =
                if (kind ==
                    TileKind.SLEEP
                ) {
                    stringResource(R.string.trends_sleep_scale, valueText(kind, maxValue))
                } else {
                    val high =
                        stringResource(
                            if (kind ==
                                TileKind.STRESS
                            ) {
                                R.string.rating_stress_5
                            } else {
                                R.string.rating_feel_5
                            },
                        )
                    val middle =
                        stringResource(
                            if (kind ==
                                TileKind.STRESS
                            ) {
                                R.string.rating_stress_3
                            } else {
                                R.string.rating_feel_3
                            },
                        )
                    val low =
                        stringResource(
                            if (kind ==
                                TileKind.STRESS
                            ) {
                                R.string.rating_stress_1
                            } else {
                                R.string.rating_feel_1
                            },
                        )
                    stringResource(R.string.trends_scale, high, middle, low)
                }
            Text(scale, style = MaterialTheme.typography.bodySmall)
            Canvas(Modifier.fillMaxWidth().height(150.dp).semantics { contentDescription = summary }) {
                val inset = 6.dp.toPx()
                val width = size.width - 2 * inset
                val height = size.height - 16.dp.toPx()

                fun x(i: Int) = inset + width * i / (points.size - 1).coerceAtLeast(1)

                fun y(v: Double) = height * (1f - ((v - minValue) / (maxValue - minValue)).toFloat().coerceIn(0f, 1f))
                listOf(0f, .5f, 1f).forEach {
                    drawLine(
                        grid,
                        Offset(inset, height * it),
                        Offset(
                            size.width - inset,
                            height * it,
                        ),
                        1.dp.toPx(),
                    )
                }
                if (baseline.low != null && baseline.high != null) {
                    val top = y(baseline.high)
                    val bottom = y(baseline.low)
                    drawRect(
                        primary.copy(alpha = .14f),
                        Offset(inset, top),
                        androidx.compose.ui.geometry.Size(
                            width,
                            (
                                bottom -
                                    top
                            ).coerceAtLeast(0f),
                        ),
                    )
                }
                rolling.forEachIndexed { i, point ->
                    if (i > 0 && point.value != null && rolling[i - 1].value != null) {
                        drawLine(
                            primary.copy(alpha = .7f),
                            Offset(x(i - 1), y(rolling[i - 1].value!!)),
                            Offset(x(i), y(point.value)),
                            2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx())),
                        )
                    }
                }
                points.forEachIndexed { i, point ->
                    val v = point.value
                    if (v == null) {
                        drawCircle(outline, 2.dp.toPx(), Offset(x(i), size.height - 3.dp.toPx()))
                    } else {
                        if (i > 0 &&
                            points[i - 1].value != null
                        ) {
                            drawLine(
                                primary,
                                Offset(x(i - 1), y(points[i - 1].value!!)),
                                Offset(x(i), y(v)),
                                2.dp.toPx(),
                            )
                        }
                        drawCircle(primary, 3.6.dp.toPx(), Offset(x(i), y(v)))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(points.first().date.format(dates), style = MaterialTheme.typography.bodySmall)
                Text(points.last().date.format(dates), style = MaterialTheme.typography.bodySmall)
            }
            if (baseline.low == null ||
                baseline.high == null
            ) {
                Text(
                    stringResource(
                        R.string.trends_baseline_need,
                        baseline.observed,
                        7 - baseline.observed,
                    ),
                )
            } else {
                Text(
                    stringResource(
                        R.string.trends_band,
                        valueText(kind, baseline.low),
                        valueText(kind, baseline.high),
                    ),
                )
            }
            Text(stringResource(R.string.trends_legend), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = {
                expanded = !expanded
            }) { Text(stringResource(if (expanded) R.string.trends_hide_table else R.string.show_table)) }
            if (expanded) {
                points.forEach { point ->
                    Text(
                        stringResource(
                            R.string.trends_table_row,
                            point.date.format(dates),
                            point.value?.let { valueText(kind, it) } ?: stringResource(R.string.trends_missing),
                        ),
                    )
                }
            }
        }
    }
}

@Composable private fun WeeklyRow(
    kind: TileKind,
    all: List<DayPoint>,
    today: LocalDate,
) {
    val (current, previous) = weekValues(all, today)
    val result = WeeklySummary.summarize(kind, current, previous)
    val phrase =
        when (result.relation) {
            WeekRelation.NOT_ENOUGH ->
                stringResource(
                    R.string.trends_compare_counts,
                    current.size,
                    previous.size,
                    (
                        4 -
                            current.size
                    ).coerceAtLeast(0),
                    (4 - previous.size).coerceAtLeast(0),
                )
            WeekRelation.SIMILAR -> stringResource(R.string.compare_similar)
            WeekRelation.BETTER -> stringResource(R.string.compare_better)
            WeekRelation.WORSE -> stringResource(R.string.compare_lower)
            WeekRelation.HIGHER, WeekRelation.LOWER ->
                if (kind == TileKind.SLEEP) {
                    val delta = abs(result.sleepDeltaMinutes ?: 0)
                    stringResource(
                        if (result.relation ==
                            WeekRelation.HIGHER
                        ) {
                            R.string.sleep_more
                        } else {
                            R.string.sleep_less
                        },
                        delta / 60,
                        delta % 60,
                    )
                } else {
                    stringResource(
                        if (result.relation ==
                            WeekRelation.HIGHER
                        ) {
                            R.string.compare_higher
                        } else {
                            R.string.compare_lower
                        },
                    )
                }
        }
    Text(stringResource(R.string.trends_named_value, tileName(kind), phrase))
    Text(stringResource(R.string.trends_week_observed, current.size), style = MaterialTheme.typography.bodySmall)
    if (result.median != null) {
        Text(stringResource(R.string.trends_week_median, valueText(kind, result.median)), style = MaterialTheme.typography.bodySmall)
        if (kind == TileKind.SLEEP && result.minimum != null && result.maximum != null) {
            Text(stringResource(R.string.trends_week_minmax, valueText(kind, result.minimum), valueText(kind, result.maximum)), style = MaterialTheme.typography.bodySmall)
        } else if (kind != TileKind.SLEEP) {
            (1..5).forEach { level ->
                Text(stringResource(R.string.trends_week_count, valueText(kind, level.toDouble()), result.counts[level] ?: 0), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (result.relation !=
        WeekRelation.NOT_ENOUGH
    ) {
        Text(
            stringResource(R.string.trends_week_basis, current.size, previous.size),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable private fun PatternCard(
    kind: TileKind,
    sleep: List<DayPoint>,
    outcome: List<DayPoint>,
) {
    val sleepMap = sleep.associate { it.date to it.value }
    val pairs = outcome.filter { it.value != null && sleepMap[it.date] != null }
    val sleepValues = pairs.map { sleepMap.getValue(it.date)!! }
    val outcomes = pairs.map { it.value!! }
    val result = SleepSpearman.evaluate(sleepValues, outcomes, pairs.map { it.date })
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.possible_pattern), style = MaterialTheme.typography.titleMedium)
            Text(tileName(kind))
            when (result) {
                is SpearmanResult.Pattern -> {
                    Text(
                        stringResource(
                            if (result.shown.positive) R.string.pattern_higher else R.string.pattern_lower,
                            tileName(kind),
                        ),
                    )
                    Text(stringResource(R.string.pattern_coverage, result.shown.pairs, result.shown.spanDays / 7))
                }
                SpearmanResult.NoClearPattern -> {
                    Text(stringResource(R.string.no_clear_pattern))
                    val span = if (pairs.isEmpty()) 0 else java.time.temporal.ChronoUnit.DAYS.between(pairs.first().date, pairs.last().date)
                    Text(stringResource(R.string.pattern_coverage, pairs.size, span / 7))
                }
                is SpearmanResult.Insufficient ->
                    Text(
                        when (result.gate) {
                            SpearmanGate.TOO_FEW ->
                                stringResource(
                                    R.string.trends_pair_need,
                                    result.pairs,
                                    30 - result.pairs,
                                )
                            SpearmanGate.SPAN ->
                                stringResource(
                                    R.string.trends_span_need,
                                    result.spanDays,
                                    42 - result.spanDays,
                                )
                            SpearmanGate.SLEEP_IQR -> {
                                val sorted = sleepValues.sorted()
                                val iqr =
                                    Quantiles.type7(sorted, .75) - Quantiles.type7(sorted, .25)
                                stringResource(
                                    R.string.trends_iqr_need,
                                    iqr,
                                    30.0 - iqr,
                                )
                            }
                            SpearmanGate.FEW_LEVELS ->
                                stringResource(
                                    R.string.trends_levels_need,
                                    outcomes.distinct().size,
                                    3 - outcomes.distinct().size,
                                )
                            SpearmanGate.DOMINANT_LEVEL -> {
                                val top =
                                    outcomes
                                        .groupingBy { it }
                                        .eachCount()
                                        .values
                                        .max()
                                val more =
                                    ceil(
                                        (top - .8 * outcomes.size) / .8,
                                    ).toInt()
                                ; stringResource(R.string.trends_dominance_need, top, outcomes.size, more)
                            }
                        },
                    )
            }
        }
    }
}

internal fun weekValues(
    all: List<DayPoint>,
    today: LocalDate,
): Pair<List<Double>, List<Double>> {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return all.filter { it.date >= monday && it.date <= today }.mapNotNull { it.value } to
        all.filter { it.date >= monday.minusWeeks(1) && it.date < monday }.mapNotNull { it.value }
}
