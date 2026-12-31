package com.nexvr.app.mr.camera

import android.content.Context
import android.graphics.SurfaceTexture
import android.util.Size
import android.view.Surface
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.nexvr.app.mr.hand.HandTrackingEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

data class CameraStatus(
    val isBound: Boolean = false,
    val resolutionLabel: String = "",
    val errorMessage: String? = null
)

class CameraPassthroughController(
    context: Context,
    private val handTrackingEngine: HandTrackingEngine,
    private val onCameraDimensions: (Int, Int) -> Unit,
    private val onTransformationInfo: (hasCameraTransform: Boolean, rotationDegrees: Int) -> Unit = { _, _ -> }
) {
    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private val _status = MutableStateFlow(CameraStatus())
    val status: StateFlow<CameraStatus> = _status.asStateFlow()

    private var cameraProvider: ProcessCameraProvider? = null
    private var boundCamera: androidx.camera.core.Camera? = null
    private var previewSurface: Surface? = null
    private var previewUseCase: Preview? = null
    private var imageAnalysisUseCase: ImageAnalysis? = null
    private var boundSurfaceTexture: SurfaceTexture? = null
    private var isBinding = false

    @Volatile
    var targetRotation: Int = Surface.ROTATION_90

    @Volatile
    var torchEnabled: Boolean = false
        private set

    fun setTorchEnabled(enabled: Boolean) {
        torchEnabled = enabled
        try {
            boundCamera?.cameraControl?.enableTorch(enabled)
        } catch (_: Throwable) {
        }
    }

    fun updateDisplayRotation(rotation: Int) {
        targetRotation = rotation
        previewUseCase?.targetRotation = rotation
        imageAnalysisUseCase?.targetRotation = rotation
    }

    fun startCamera(lifecycleOwner: LifecycleOwner, surfaceTexture: SurfaceTexture) {
        if ((_status.value.isBound || isBinding) && boundSurfaceTexture === surfaceTexture) {
            return
        }
        isBinding = true
        boundSurfaceTexture = surfaceTexture
        val providerFuture = ProcessCameraProvider.getInstance(appContext)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider
                bindUseCases(provider, lifecycleOwner, surfaceTexture)
            } catch (t: Throwable) {
                isBinding = false
                _status.value = CameraStatus(
                    isBound = false,
                    errorMessage = "Rear camera initialization failed: ${t.localizedMessage ?: "Unknown error"}"
                )
            }
        }, mainExecutor)
    }

    private fun bindUseCases(
        provider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        surfaceTexture: SurfaceTexture
    ) {
        val previewSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(
                ResolutionStrategy(
                    Size(1280, 720),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                )
            )
            .build()

        val preview = Preview.Builder()
            .setResolutionSelector(previewSelector)
            .setTargetRotation(targetRotation)
            .build()
            .also { previewUseCase = it }

        preview.setSurfaceProvider(mainExecutor) { request ->
            val res = request.resolution
            onCameraDimensions(res.width, res.height)
            handTrackingEngine.previewAspectRatio =
                res.width.toFloat() / res.height.toFloat().coerceAtLeast(1f)
            request.setTransformationInfoListener(mainExecutor) { info ->
                onTransformationInfo(info.hasCameraTransform(), info.rotationDegrees)
            }
            surfaceTexture.setDefaultBufferSize(res.width, res.height)
            previewSurface?.release()
            val surface = Surface(surfaceTexture)
            previewSurface = surface
            isBinding = false
            _status.value = CameraStatus(
                isBound = true,
                resolutionLabel = "${res.width}x${res.height} Rear Cam",
                errorMessage = null
            )
            request.provideSurface(surface, mainExecutor) {
                surface.release()
                if (previewSurface === surface) {
                    previewSurface = null
                }
            }
        }

        val analysisSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(
                AspectRatioStrategy(AspectRatio.RATIO_16_9, AspectRatioStrategy.FALLBACK_RULE_AUTO)
            )
            .setResolutionStrategy(
                ResolutionStrategy(
                    Size(640, 360),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                )
            )
            .build()

        val imageAnalysis = ImageAnalysis.Builder()
            .setResolutionSelector(analysisSelector)
            .setTargetRotation(targetRotation)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
            .also { imageAnalysisUseCase = it }

        imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
            handTrackingEngine.analyzeFrame(imageProxy)
        }

        try {
            provider.unbindAll()
            boundCamera = provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                imageAnalysis
            )
            boundCamera?.cameraControl?.enableTorch(torchEnabled)
        } catch (t: Throwable) {
            isBinding = false
            _status.value = CameraStatus(
                isBound = false,
                errorMessage = "Rear camera unavailable on this device: ${t.localizedMessage ?: "Bind failed"}"
            )
        }
    }

    fun stopCamera() {
        isBinding = false
        boundSurfaceTexture = null
        boundCamera = null
        try {
            cameraProvider?.unbindAll()
        } catch (_: Throwable) {
        }
        previewUseCase = null
        imageAnalysisUseCase = null
        previewSurface?.release()
        previewSurface = null
        _status.value = _status.value.copy(isBound = false)
    }

    fun shutdown() {
        stopCamera()
        analysisExecutor.shutdownNow()
    }
}
