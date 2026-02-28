package com.introidx.octagon.ui.activity

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.introidx.octagon.R
import com.introidx.octagon.data.WorkoutSession
import com.introidx.octagon.pose.PoseLandmarkerHelper
import com.introidx.octagon.ui.workout.WorkoutViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    selectedExercise: String,
    workoutViewModel: WorkoutViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val vm: LiveActivityViewModel = viewModel()
    val ui by vm.uiState.collectAsState()

    var hasCameraPermission by remember { mutableStateOf(hasCameraPermission(context)) }

    LaunchedEffect(selectedExercise) {
        vm.start(selectedExercise)
    }

    val permissionLauncher = rememberCameraPermissionLauncher(
        onResult = { granted -> hasCameraPermission = granted }
    )

    Surface(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text(text = "") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_back),
                            contentDescription = "Back",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Camera (70%)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.7f)
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                ) {
                    if (!hasCameraPermission) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Camera permission is required to track your form.",
                                textAlign = TextAlign.Center
                            )
                            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                                Text("Grant camera")
                            }
                            Button(onClick = onBack, colors = ButtonDefaults.outlinedButtonColors()) {
                                Text("Back")
                            }
                        }
                    } else {
                        LiveCameraPreview(
                            modifier = Modifier.fillMaxSize(),
                            isFrontCamera = true,
                            runningMode = RunningMode.LIVE_STREAM,
                            onPoseResult = { bundle ->
                                val res = bundle.results.firstOrNull() ?: return@LiveCameraPreview
                                vm.onPoseResult(res, bundle.inputImageWidth, bundle.inputImageHeight)
                            }
                        )

                        // Skeleton overlay
                        PoseOverlay(
                            landmarks = ui.poseLandmarks,
                            inputImageWidth = ui.poseInputWidth,
                            inputImageHeight = ui.poseInputHeight,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Small top-right hint box like the mock.
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .size(58.dp)
                                .background(Color(0xFFD6E7E2), RoundedCornerShape(6.dp))
                        )
                    }
                }

                // Stats (30%)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.3f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = ui.exerciseName.ifBlank { "Exercise" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 130.dp, height = 110.dp)
                                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ui.reps.toString(),
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Timer : ${ui.timerText} mins")
                            Text("Heart Rate : ${ui.heartRate}")
                            Text("Calories : ${ui.calories} Kcal")
                            Text("Form score : ${ui.formScore}")
                        }
                    }

                    Button(
                        onClick = {
                            // Persist session to Room.
                            val session: WorkoutSession = vm.buildWorkoutSession()
                            workoutViewModel.addSession(session)

                            vm.completeExercise()
                            onBack()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFD9F2E6))
                    ) {
                        Text(text = "Complete Exercise")
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCameraPreview(
    modifier: Modifier,
    isFrontCamera: Boolean,
    runningMode: RunningMode,
    onPoseResult: (PoseLandmarkerHelper.ResultBundle) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Stable helper instance
    val landmarker = remember {
        PoseLandmarkerHelper(
            context = context,
            runningMode = runningMode,
            poseLandmarkerListener = object : PoseLandmarkerHelper.PoseLandmarkerListener {
                override fun onError(error: String) {
                    // Swallow for now; can be surfaced in UI later.
                }

                override fun onResults(resultBundle: PoseLandmarkerHelper.ResultBundle) {
                    onPoseResult(resultBundle)
                }
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose { landmarker.clear() }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener(
                {
                    val cameraProvider = cameraProviderFuture.get()

                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                    val selector = if (isFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }

                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    analysis.setAnalyzer(
                        ContextCompat.getMainExecutor(ctx)
                    ) { imageProxy ->
                        landmarker.detectLiveStream(imageProxy, isFrontCamera)
                    }

                    try {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                    } catch (_: Exception) {
                        // Ignore
                    }
                },
                ContextCompat.getMainExecutor(ctx)
            )
            previewView
        },
        update = { /* no-op */ }
    )
}

private fun hasCameraPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED
}

@Composable
private fun rememberCameraPermissionLauncher(onResult: (Boolean) -> Unit)
        : androidx.activity.result.ActivityResultLauncher<String> {
    val launcher =
        androidx.activity.compose.rememberLauncherForActivityResult(
            contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
            onResult = onResult
        )
    return launcher
}
