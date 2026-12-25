package com.roastspend.app.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roastspend.app.data.local.UserPrefs
import com.roastspend.app.data.local.entity.TransactionEntity
import com.roastspend.app.data.repository.RoomTransactionStore
import com.roastspend.app.domain.dedup.TransactionRecord
import com.roastspend.app.domain.habit.DetectedHabit
import com.roastspend.app.domain.habit.HabitDetector
import com.roastspend.app.domain.parser.TransactionSource
import com.roastspend.app.domain.parser.TransactionStatus
import com.roastspend.app.ui.theme.categoryEmoji
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import java.text.NumberFormat

data class CategorySpend(
    val category: String,
    val totalPaise: Long
)

data class DailyBar(
    val dayLabel: String,
    val totalPaise: Long,
    val date: LocalDate
)

data class CategoryChange(
    val category: String,
    val currentPaise: Long,
    val previousPaise: Long
)

data class TimeBucketSpend(
    val bucket: String,
    val displayLabel: String,
    val timeRange: String,
    val totalPaise: Long,
    val count: Int
)

data class InsightsSummary(
    val total30DaysPaise: Long,
    val dailyBars: List<DailyBar>,
    val topCategories: List<CategorySpend>,
    val timeBuckets: List<TimeBucketSpend>,
    val peakSpendingBucket: TimeBucketSpend?,
    val categoryChanges: List<CategoryChange>,
    val todayTotalPaise: Long,
    val last7DaysPaise: Long,
    val previous7DaysPaise: Long,
    val previous30DaysPaise: Long,
    val habits: List<DetectedHabit>,
    val recommendation: String,
    val extraSuggestions: List<String>
)

object InsightsCalculator {

    fun compute(
        transactions: List<TransactionEntity>,
        dailyLimitPaise: Long = 50_000L,
        zoneId: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zoneId)
    ): InsightsSummary {
        val currentStart = today.minusDays(29)
        val previousStart = today.minusDays(59)
        val eligible = transactions.filter { tx ->
            !tx.deleted &&
                tx.transactionStatus == "NORMAL" &&
                tx.transactionType == "DEBIT" &&
                tx.amountPaise > 0L &&
                !Instant.ofEpochMilli(tx.spentAtMs).atZone(zoneId).toLocalDate().isAfter(today)
        }
        fun localDate(tx: TransactionEntity) = Instant.ofEpochMilli(tx.spentAtMs).atZone(zoneId).toLocalDate()
        val active = eligible.filter { localDate(it) >= currentStart }
        val previous = eligible.filter {
            val d = localDate(it)
            !d.isBefore(previousStart) && d.isBefore(currentStart)
        }
        val total30DaysPaise = active.sumOf { it.amountPaise }
        val previous30DaysPaise = previous.sumOf { it.amountPaise }

        val byDate = active.groupBy(::localDate)
        val dailyBars = (6 downTo 0).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            val label = "${date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).take(3)} ${date.dayOfMonth}"
            val total = byDate[date]?.sumOf { it.amountPaise } ?: 0L
            DailyBar(label, total, date)
        }

        val topCategories = active
            .groupBy { it.category }
            .map { (cat, rows) -> CategorySpend(cat, rows.sumOf { it.amountPaise }) }
            .sortedByDescending { it.totalPaise }
            .take(3)

        val habitHistory = active.filter { localDate(it) >= today.minusDays(13) }
        val records = habitHistory.map { e ->
            TransactionRecord(
                clientTxId = e.clientTxId,
                userId = e.userId,
                amountPaise = e.amountPaise,
                merchantRaw = e.merchantRaw,
                label = e.label,
                category = e.category,
                source = runCatching { TransactionSource.valueOf(e.source) }.getOrDefault(TransactionSource.NOTIFICATION),
                transactionStatus = runCatching { TransactionStatus.valueOf(e.transactionStatus) }.getOrDefault(TransactionStatus.NORMAL),
                utr = e.utr,
                spentAtMs = e.spentAtMs,
                updatedAtMs = e.updatedAtMs,
                syncedAtMs = e.syncedAtMs,
                deleted = e.deleted
            )
        }

        val habits = records
            .groupBy {
                Triple(
                    RoomTransactionStore.classifyTimeBucket(it.spentAtMs),
                    HabitDetector.normalizeLabel(it.label),
                    it.category
                )
            }
            .values
            .mapNotNull { group ->
                val latest = group.maxByOrNull { it.spentAtMs } ?: return@mapNotNull null
                HabitDetector.detectForTransaction(
                    latest = latest,
                    history = records,
                    timeBucketOf = RoomTransactionStore::classifyTimeBucket
                )
            }
            .sortedByDescending { it.avgAmountPaise * it.frequencyPerWeek }

        val recommendation = topCategories.firstOrNull()?.let { top ->
            val sharePct = if (total30DaysPaise > 0L) (top.totalPaise * 100L / total30DaysPaise).toInt() else 0
            val possibleCut = top.totalPaise / 10L
            "${top.category.replace("_", " ")} is your largest category at ${formatRupees(top.totalPaise)} ($sharePct% of 30-day spending). A 10% reduction would save ${formatRupees(possibleCut)} over this period."
        } ?: "No eligible spending in the last 30 days. New debit transactions will appear here."

        val extraSuggestions = buildList {
            val overLimitDays = dailyBars.count { it.totalPaise > dailyLimitPaise }
            if (overLimitDays > 0) {
                add("You exceeded your ₹${dailyLimitPaise / 100L} daily limit on $overLimitDays of the last 7 days.")
            }
            val lateNightRows = active.filter { it.timeBucket == "LATE_NIGHT" }
            if (lateNightRows.isNotEmpty()) {
                add("${formatRupees(lateNightRows.sumOf { it.amountPaise })} across ${lateNightRows.size} transactions were recorded from 9 PM to 5 AM. This describes timing only.")
            }
            if (topCategories.size >= 2) {
                val second = topCategories[1]
                add("${second.category.replace("_", " ")} is your #2 spend at ₹${second.totalPaise / 100L}. Setting a weekly cap helps.")
            }
        }

        val bucketMeta = listOf(
            Triple("MORNING", "Morning", "5 AM – 12 PM"),
            Triple("AFTERNOON", "Afternoon", "12 PM – 5 PM"),
            Triple("EVENING", "Evening", "5 PM – 9 PM"),
            Triple("LATE_NIGHT", "Late Night", "9 PM – 5 AM")
        )
        val timeBuckets = bucketMeta.map { (key, label, range) ->
            val rows = active.filter { it.timeBucket == key }
            TimeBucketSpend(
                bucket = key,
                displayLabel = label,
                timeRange = range,
                totalPaise = rows.sumOf { it.amountPaise },
                count = rows.size
            )
        }
        val peakSpendingBucket = timeBuckets.filter { it.totalPaise > 0L }.maxByOrNull { it.totalPaise }
        val allCategories = (active.map { it.category } + previous.map { it.category }).distinct()
        val categoryChanges = allCategories.map { category ->
            CategoryChange(
                category = category,
                currentPaise = active.filter { it.category == category }.sumOf { it.amountPaise },
                previousPaise = previous.filter { it.category == category }.sumOf { it.amountPaise }
            )
        }.sortedByDescending { it.currentPaise - it.previousPaise }

        return InsightsSummary(
            total30DaysPaise = total30DaysPaise,
            dailyBars = dailyBars,
            topCategories = topCategories,
            timeBuckets = timeBuckets,
            peakSpendingBucket = peakSpendingBucket,
            categoryChanges = categoryChanges,
            todayTotalPaise = byDate[today]?.sumOf { it.amountPaise } ?: 0L,
            last7DaysPaise = dailyBars.sumOf { it.totalPaise },
            previous7DaysPaise = (7L..13L).sumOf { daysAgo ->
                byDate[today.minusDays(daysAgo)]?.sumOf { it.amountPaise } ?: 0L
            },
            previous30DaysPaise = previous30DaysPaise,
            habits = habits,
            recommendation = recommendation,
            extraSuggestions = extraSuggestions
        )
    }
}

fun formatRupees(paise: Long): String = NumberFormat.getCurrencyInstance(Locale("en", "IN")).format(paise / 100.0)

object InsightsAssistant {
    val QUICK_QUESTIONS = listOf(
        "Where am I spending the most?",
        "Where can I reduce spending?",
        "Which day do I spend the most?",
        "What time do I spend the most?",
        "Which category increased?",
        "Am I on track for my budget?",
        "What is my biggest habit?"
    )

    fun answer(question: String, summary: InsightsSummary, prefs: UserPrefs): String {
        val q = question.trim().lowercase()
        return when {
            q.contains("category") && (q.contains("increased") || q.contains("increase") || q.contains("compared")) -> {
                if (summary.previous30DaysPaise == 0L) "There is not enough spending in the previous 30-day period to compare categories."
                else summary.categoryChanges.filter { it.currentPaise > it.previousPaise }
                    .maxByOrNull { it.currentPaise - it.previousPaise }
                    ?.let { "${it.category.replace("_", " ")} increased by ${formatRupees(it.currentPaise - it.previousPaise)}: ${formatRupees(it.previousPaise)} in the previous 30 days and ${formatRupees(it.currentPaise)} in the current 30 days." }
                    ?: "No category increased compared with the previous 30-day period."
            }
            q.contains("day") || q.contains("weekday") -> {
                val peak = summary.dailyBars.filter { it.totalPaise > 0L }.maxByOrNull { it.totalPaise }
                peak?.let { "Your highest-spending day in the last 7 days was ${it.dayLabel}: ${formatRupees(it.totalPaise)} in eligible debit transactions." }
                    ?: "There is no eligible spending in the last 7 days to compare."
            }
            q.contains("time") || q.contains("night") || q.contains("evening") -> {
                val peak = summary.peakSpendingBucket
                if (peak == null) {
                    "There is no eligible spending in the last 30 days to compare by time of day."
                } else {
                    "Most spending was recorded in ${peak.displayLabel} (${peak.timeRange}): ${formatRupees(peak.totalPaise)} across ${peak.count} transactions. This is a time pattern, not an explanation of why you spent."
                }
            }
            q.contains("where") && (q.contains("most") || q.contains("spending")) -> {
                val top = summary.topCategories.firstOrNull()
                top?.let { "${it.category.replace("_", " ")} is highest at ${formatRupees(it.totalPaise)} of ${formatRupees(summary.total30DaysPaise)} in the last 30 days (${it.totalPaise * 100L / summary.total30DaysPaise}%); based on ${summary.dailyBars.sumOf { bar -> if (bar.totalPaise > 0L) 1 else 0 }} days with recent data and eligible debits." }
                    ?: "There is not enough eligible spending in the last 30 days to identify a top category."
            }
            q.contains("reduce") || q.contains("cut down") -> {
                if (summary.total30DaysPaise == 0L) "There is no eligible spending in the last 30 days to base a reduction suggestion on."
                else summary.recommendation
            }
            q.contains("habit") || q.contains("repeat") || q.contains("often") -> {
                val topHabit = summary.habits.firstOrNull()
                if (topHabit == null) {
                    "No recurring 14-day habit detected yet (needs ≥3 distinct days at a similar merchant/category)."
                } else {
                    val monthlyProj = ((topHabit.avgAmountPaise * topHabit.frequencyPerWeek * 4f) / 100f).toLong()
                    "Your strongest recurring pattern is ${topHabit.label} (${topHabit.timeBucket}): average ${formatRupees(topHabit.avgAmountPaise)} per visit, ${topHabit.distinctDaysCount} distinct days in 14 days. The approximate monthly projection is ${formatRupees(monthlyProj * 100L)}."
                }
            }
            q.contains("budget") || q.contains("track") || q.contains("balance") || q.contains("limit") -> {
                val monthlyLimit = prefs.monthlyLimitPaise.coerceAtLeast(1L)
                val pct = ((summary.total30DaysPaise * 100L) / monthlyLimit).toInt()
                val balNote = prefs.approxBalancePaise?.let { " Approx. balance is ~₹${it / 100L} (est.)." } ?: ""
                "You've spent ${formatRupees(summary.total30DaysPaise)} out of your ${formatRupees(monthlyLimit)} monthly budget ($pct%).$balNote"
            }
            else -> {
                "I don't understand that question yet. Ask about top spending, reducing a category, highest-spending day or time, category changes, habits, or budget."
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsightsScreen(
    recentTransactions: List<TransactionEntity>,
    prefs: UserPrefs
) {
    val summary = InsightsCalculator.compute(recentTransactions, prefs.dailyLimitPaise)
    val maxCatPaise = summary.topCategories.maxOfOrNull { it.totalPaise }?.coerceAtLeast(1L) ?: 1L
    val maxBarPaise = maxOf(
        summary.dailyBars.maxOfOrNull { it.totalPaise } ?: 0L,
        prefs.dailyLimitPaise
    ).coerceAtLeast(1L)
    val monthlyLimit = prefs.monthlyLimitPaise.coerceAtLeast(1L)
    val monthlyPct = ((summary.total30DaysPaise * 100f) / monthlyLimit).toInt().coerceIn(0, 100)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Spending Insights", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Text(
                    "30-day breakdown, daily trend, and where to cut down",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            val todayTotal = summary.dailyBars.lastOrNull()?.totalPaise ?: 0L
            val weekTotal = summary.dailyBars.sumOf { it.totalPaise }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Today", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${todayTotal / 100L}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Last 7 Days", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${weekTotal / 100L}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("30-Day Spend", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "₹${summary.total30DaysPaise / 100L} / ₹${monthlyLimit / 100L}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { monthlyPct / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Text(
                        "$monthlyPct% of your monthly budget used",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            val todayTotal = summary.dailyBars.lastOrNull()?.totalPaise ?: 0L
            val weekTotal = summary.dailyBars.sumOf { it.totalPaise }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Today", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${todayTotal / 100L}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Last 7 Days", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${weekTotal / 100L}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Last 7 Days", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Daily limit: ₹${prefs.dailyLimitPaise / 100L}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        summary.dailyBars.forEach { bar ->
                            val ratio = (bar.totalPaise.toFloat() / maxBarPaise.toFloat()).coerceIn(0f, 1f)
                            val overLimit = bar.totalPaise > prefs.dailyLimitPaise
                            val barColor = if (overLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (bar.totalPaise > 0) "₹${bar.totalPaise / 100L}" else "",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(18.dp)
                                        .height((ratio * 82f).dp.coerceAtLeast(4.dp))
                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                        .background(barColor)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = bar.dayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            var questionInput by remember { mutableStateOf("") }
            var selectedQuestion by remember { mutableStateOf(InsightsAssistant.QUICK_QUESTIONS.first()) }
            val answerText = remember(selectedQuestion, summary, prefs) {
                InsightsAssistant.answer(selectedQuestion, summary, prefs)
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Ask Insights",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        InsightsAssistant.QUICK_QUESTIONS.forEach { q ->
                            FilterChip(
                                selected = selectedQuestion == q,
                                onClick = { selectedQuestion = q },
                                label = { Text(q, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = questionInput,
                            onValueChange = { questionInput = it },
                            placeholder = { Text("Ask about cravings, budget, habits...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (questionInput.isNotBlank()) {
                                    selectedQuestion = questionInput.trim()
                                    questionInput = ""
                                }
                            },
                            enabled = questionInput.isNotBlank()
                        ) {
                            Text("Ask")
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Text(
                            text = answerText,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Craving & Time-of-Day Heatmap", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val peak = summary.peakSpendingBucket
                    if (peak == null) {
                        Text(
                            "No time-of-day data yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val maxBucketPaise = summary.timeBuckets.maxOfOrNull { it.totalPaise }?.coerceAtLeast(1L) ?: 1L
                        summary.timeBuckets.forEach { b ->
                            val isPeak = b.bucket == peak.bucket
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isPeak) "${b.displayLabel} (${b.timeRange}) • Peak" else "${b.displayLabel} (${b.timeRange})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isPeak) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "₹${b.totalPaise / 100L} (${b.count})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (b.totalPaise.toFloat() / maxBucketPaise.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = if (isPeak) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Where to Cut Down",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(summary.recommendation, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    summary.extraSuggestions.forEach { tip ->
                        Text("• $tip", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            Text("Top Categories", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (summary.topCategories.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Text(
                        "No category data yet. Log a spend on Home to see your breakdown.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(summary.topCategories) { cat ->
                val sharePct = if (summary.total30DaysPaise > 0L) {
                    ((cat.totalPaise * 100L) / summary.total30DaysPaise).toInt()
                } else 0
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${categoryEmoji(cat.category)} ${cat.category.replace("_", " ")} ($sharePct%)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text("₹${cat.totalPaise / 100L}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { (cat.totalPaise.toFloat() / maxCatPaise.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }
        }

        item {
            Text("Recurring Habits (14 Days)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (summary.habits.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Text(
                        "No recurring habits detected yet (needs ≥3 distinct days in 14 days).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(summary.habits) { habit ->
                val monthlyProj = ((habit.avgAmountPaise * habit.frequencyPerWeek * 4f) / 100f).toLong()
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${categoryEmoji(habit.category)} ${habit.label}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${habit.timeBucket} • ~₹${habit.avgAmountPaise / 100L} avg • ~₹$monthlyProj/mo",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "${habit.distinctDaysCount} days / 2w",
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
