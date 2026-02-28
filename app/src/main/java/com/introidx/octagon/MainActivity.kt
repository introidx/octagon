package com.introidx.octagon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.introidx.octagon.data.AppDatabase
import com.introidx.octagon.data.WorkoutRepository
import com.introidx.octagon.ui.activity.ActivityScreen
import com.introidx.octagon.ui.theme.OctagonTheme
import com.introidx.octagon.ui.workout.TodayWorkoutListScreen
import com.introidx.octagon.ui.workout.WorkoutScreen
import com.introidx.octagon.ui.workout.WorkoutViewModel

class MainActivity : ComponentActivity() {
    private val database by lazy { AppDatabase.getInstance(applicationContext) }
    private val repository by lazy { WorkoutRepository(database.workoutDao()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OctagonTheme {
                val vm: WorkoutViewModel = viewModel(
                    factory = WorkoutViewModel.provideFactory(repository)
                )
                OctagonNavHost(viewModel = vm)
            }
        }
    }
}

private object Routes {
    const val WORKOUT = "workout"
    const val ACTIVITY = "activity"
    const val ACTIVITY_WITH_ARG = "activity/{exercise}"
    const val TODAY_WORKOUTS = "today_workouts"
}

@Composable
private fun OctagonNavHost(viewModel: WorkoutViewModel) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.WORKOUT) {
        composable(Routes.WORKOUT) {
            WorkoutScreen(
                viewModel = viewModel,
                onStartActivity = { selectedExercise ->
                    navController.navigate("${Routes.ACTIVITY}/$selectedExercise")
                },
                onOpenTodayWorkout = {
                    navController.navigate(Routes.TODAY_WORKOUTS)
                }
            )
        }

        composable(
            route = Routes.ACTIVITY_WITH_ARG,
            arguments = listOf(navArgument("exercise") { type = NavType.StringType })
        ) { backStackEntry ->
            val exercise = backStackEntry.arguments?.getString("exercise").orEmpty()
            ActivityScreen(
                selectedExercise = exercise,
                workoutViewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.TODAY_WORKOUTS) {
            TodayWorkoutListScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
