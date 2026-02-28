package com.introidx.octagon.ui.workout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.introidx.octagon.R
import com.introidx.octagon.data.WorkoutSession
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.tooling.preview.Preview
import com.introidx.octagon.ui.theme.OctagonTheme

private val ExercisesDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayWorkoutListScreen(
    viewModel: WorkoutViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sessions by viewModel.sessions.collectAsState()
    TodayWorkoutListContent(
        sessions = sessions,
        onBack = onBack,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodayWorkoutListContent(
    sessions: List<WorkoutSession>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }

    var visibleMonth by remember { mutableStateOf(YearMonth.from(selectedDate)) }

    val sessionsByDay = remember(sessions) {
        val zone: ZoneId = ZoneId.systemDefault()
        sessions.groupBy { session ->
            Instant.ofEpochMilli(session.dateEpochMillis).atZone(zone).toLocalDate()
        }
    }

    val daysWithWorkouts = remember(sessionsByDay, visibleMonth) {
        sessionsByDay.keys.filter { d ->
            d.year == visibleMonth.year && d.month == visibleMonth.month
        }.toSet()
    }

    val filteredSessions = remember(sessionsByDay, selectedDate) {
        sessionsByDay[selectedDate].orEmpty()
    }

    val summary = remember(filteredSessions) {
        ExercisesSummary(
            totalSessions = filteredSessions.size,
            totalMinutes = filteredSessions.sumOf { it.timeMinutes },
            totalCalories = filteredSessions.sumOf { it.caloriesBurn }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            selectedDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(text = "Exercises") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_back),
                            contentDescription = "Back",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            MonthCalendar(
                month = visibleMonth,
                selectedDate = selectedDate,
                daysWithWorkouts = daysWithWorkouts,
                onPrevMonth = {
                    visibleMonth = visibleMonth.minusMonths(1)
                },
                onNextMonth = {
                    visibleMonth = visibleMonth.plusMonths(1)
                },
                onDateSelected = { day ->
                    selectedDate = day
                }
            )

            ExercisesSummaryCard(summary = summary)

            if (filteredSessions.isEmpty()) {
                EmptyExercisesCard(selectedDate = selectedDate)
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(filteredSessions) { index, session ->
                        SessionRowCard(
                            session = session,
                            isAlternate = (index % 2 == 1)
                        )
                    }
                }
            }
        }
    }
}

private data class ExercisesSummary(
    val totalSessions: Int,
    val totalMinutes: Int,
    val totalCalories: Int
)

@Composable
private fun ExercisesSummaryCard(summary: ExercisesSummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE5D4))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SummaryStat(label = "Sessions", value = summary.totalSessions.toString())
            DividerDot()
            SummaryStat(label = "Time", value = "${summary.totalMinutes} min")
            DividerDot()
            SummaryStat(label = "Calories", value = "${summary.totalCalories} kcal")
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DividerDot() {
    Box(
        modifier = Modifier
            .size(6.dp)
            .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
    )
}

@Composable
private fun EmptyExercisesCard(selectedDate: LocalDate) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "No exercises",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Nothing logged for ${selectedDate.format(ExercisesDateFormatter)}.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Tip: Complete an exercise activity to see it here.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SessionRowCard(session: WorkoutSession, isAlternate: Boolean) {
    // Use two subtle tinted backgrounds so BOTH item types differ from the screen background.
    val evenColor = Color(0xFFFFFBF8)
    val oddColor = Color(0xFFFFF0E6)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = if (isAlternate) oddColor else evenColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.exerciseType,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = session.muscleGroup,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "${session.timeMinutes} min",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricChip(label = "Calories", value = "${session.caloriesBurn} kcal")
                MetricChip(label = "Reps", value = "${session.reps}")
            }
        }
    }
}

@Composable
private fun MetricChip(label: String, value: String) {
    Card(
        shape = RoundedCornerShape(999.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun MonthCalendar(
    month: YearMonth,
    selectedDate: LocalDate,
    daysWithWorkouts: Set<LocalDate>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val monthTitle = remember(month) {
        month.atDay(1).format(DateTimeFormatter.ofPattern("MMMM yyyy"))
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onPrevMonth) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_left_arrow_cal),
                        contentDescription = "Previous month",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onNextMonth) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_right_arrow_cal),
                        contentDescription = "Next month",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Weekday header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEach { label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val firstDay = month.atDay(1)
            // Convert to Sunday=0..Saturday=6
            val firstOffset = (firstDay.dayOfWeek.value % 7)
            val totalCells = firstOffset + month.lengthOfMonth()
            val rows = ((totalCells + 6) / 7).coerceAtLeast(5) // keep a stable height

            Column(
                modifier = Modifier.padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (row in 0 until rows) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNumber = cellIndex - firstOffset + 1

                            val dateOrNull = if (dayNumber in 1..month.lengthOfMonth()) {
                                month.atDay(dayNumber)
                            } else null

                            CalendarDayCell(
                                date = dateOrNull,
                                isSelected = dateOrNull == selectedDate,
                                hasWorkout = dateOrNull != null && daysWithWorkouts.contains(dateOrNull),
                                onClick = {
                                    if (dateOrNull != null) onDateSelected(dateOrNull)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate?,
    isSelected: Boolean,
    hasWorkout: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dayText = date?.dayOfMonth?.toString().orEmpty()

    val filledColor = Color(0xFFFFE5D4)
    val selectedBorder = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    val normalBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

    val cellModifier = modifier
        .padding(3.dp)
        .aspectRatio(1f)
        .run { if (date != null) clickable(onClick = onClick) else this }

    Box(
        modifier = cellModifier,
        contentAlignment = Alignment.Center
    ) {
        if (date == null) {
            return@Box
        }

        Card(
            shape = RoundedCornerShape(999.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (hasWorkout) filledColor else Color.Transparent
            ),
            border = if (isSelected) selectedBorder else normalBorder,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = dayText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TodayWorkoutListScreenPreview() {
    val now = System.currentTimeMillis()
    val demo = listOf(
        WorkoutSession(
            username = "demo_user",
            exerciseType = "Push Ups",
            muscleGroup = "Chest",
            timeMinutes = 10,
            reps = 30,
            caloriesBurn = 120,
            dateEpochMillis = now,
        ),
        WorkoutSession(
            username = "demo_user",
            exerciseType = "Squat",
            muscleGroup = "Legs",
            timeMinutes = 12,
            reps = 20,
            caloriesBurn = 140,
            dateEpochMillis = now,
        ),
    )

    OctagonTheme {
        TodayWorkoutListContent(
            sessions = demo,
            onBack = {},
        )
    }
}
