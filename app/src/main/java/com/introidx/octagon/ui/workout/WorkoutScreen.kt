package com.introidx.octagon.ui.workout

import androidx.compose.foundation.Image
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.introidx.octagon.R
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.tooling.preview.Preview
import com.introidx.octagon.data.WorkoutSession
import com.introidx.octagon.ui.theme.OctagonTheme

private enum class ExerciseChoice(val label: String, val routeValue: String) {
    Pushup(label = "Pushup", routeValue = "Pushup"),
    Squat(label = "Squat", routeValue = "Squat")
}

@Immutable
private data class WorkoutSummaryUi(
    val sessionsCount: Int,
    val totalMinutes: Int,
    val totalCalories: Int,
    val muscleGroupsText: String,
)

@Composable
private fun WorkoutScreenContent(
    summary: WorkoutSummaryUi,
    onOpenTodayWorkout: () -> Unit,
    onStartActivity: (selectedExercise: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selected by remember { mutableStateOf(ExerciseChoice.Pushup) }

    Surface(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top logo
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .padding(top = 30.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Image(
                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_octagon_logo),
                    contentDescription = "Octagon",
                    modifier = Modifier.size(60.dp)
                )
            }

            // Calendar section intentionally left empty per requirements
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
            )

            WorkoutSummaryCard(
                sessionsCount = summary.sessionsCount,
                totalMinutes = summary.totalMinutes,
                muscleGroupsText = summary.muscleGroupsText,
                totalCalories = summary.totalCalories,
                onClick = onOpenTodayWorkout
            )

            // Bottom: selection + start
            ExerciseRadioGroup(
                selected = selected,
                onSelectedChange = { selected = it }
            )

            StartActivityButton(onClick = { onStartActivity(selected.routeValue) })
        }
    }
}

@Composable
fun WorkoutScreen(
    viewModel: WorkoutViewModel,
    onStartActivity: (selectedExercise: String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenTodayWorkout: () -> Unit = {}
) {
    val todaySessions by viewModel.todaySessions.collectAsState()

    val summary = remember(todaySessions) {
        WorkoutSummaryUi(
            sessionsCount = todaySessions.size,
            totalMinutes = todaySessions.sumOf { it.timeMinutes },
            totalCalories = todaySessions.sumOf { it.caloriesBurn },
            muscleGroupsText = todaySessions
                .map { it.muscleGroup.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(", "),
        )
    }

    LaunchedEffect(Unit) {
        viewModel.seedDemoIfEmpty()
    }

    WorkoutScreenContent(
        summary = summary,
        onOpenTodayWorkout = onOpenTodayWorkout,
        onStartActivity = onStartActivity,
        modifier = modifier,
    )
}

@Composable
private fun WorkoutSummaryCard(
    sessionsCount: Int,
    totalMinutes: Int,
    muscleGroupsText: String,
    totalCalories: Int,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 2.dp, shape = RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE5D4))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "Today's Workout",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Icon(
                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_right_arrow),
                    contentDescription = "Open",
                    modifier = Modifier.size(18.dp)
                )
            }

            if (sessionsCount == 0) {
                Text("No workouts yet. Tap to view.")
            } else {
                Text("Time : ${totalMinutes} mins")
                Text("Muscle grp : ${muscleGroupsText.ifBlank { "-" }}")
                Text("Calorie burnt : ${totalCalories} Kcal")
                Text("Tap to view details")
            }
        }
    }
}

@Composable
private fun ExerciseRadioGroup(
    selected: ExerciseChoice,
    onSelectedChange: (ExerciseChoice) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Choose exercise",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )

            ExerciseChoice.entries.forEach { choice ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selected == choice,
                        onClick = { onSelectedChange(choice) }
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text(text = choice.label)
                }
            }
        }
    }
}

@Composable
private fun StartActivityButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFFFE5D4))
    ) {
        Text(text = "Start Activity", color = MaterialTheme.colorScheme.primary)
    }
}

@Preview(showBackground = true)
@Composable
private fun WorkoutScreenPreview() {
    val demoSessions = listOf(
        WorkoutSession(
            username = "demo_user",
            exerciseType = "Push Ups",
            muscleGroup = "Chest",
            timeMinutes = 10,
            reps = 30,
            caloriesBurn = 120,
            dateEpochMillis = System.currentTimeMillis(),
        ),
        WorkoutSession(
            username = "demo_user",
            exerciseType = "Squat",
            muscleGroup = "Legs",
            timeMinutes = 12,
            reps = 20,
            caloriesBurn = 140,
            dateEpochMillis = System.currentTimeMillis(),
        ),
    )

    val summary = WorkoutSummaryUi(
        sessionsCount = demoSessions.size,
        totalMinutes = demoSessions.sumOf { it.timeMinutes },
        totalCalories = demoSessions.sumOf { it.caloriesBurn },
        muscleGroupsText = demoSessions.map { it.muscleGroup }.distinct().joinToString(", "),
    )

    OctagonTheme {
        WorkoutScreenContent(
            summary = summary,
            onOpenTodayWorkout = {},
            onStartActivity = {},
        )
    }
}
