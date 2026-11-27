package com.guard.lockscreen.camera

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.guard.lockscreen.util.CaptureStorage
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class FrontCameraCapturer(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null

    fun captureFrontPhoto(
        reasonCode: String,
        onResult: (success: Boolean, outputFile: File?) -> Unit
    ) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider

                val selector = if (provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()

                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, imageCapture)

                val outFile = CaptureStorage.createNewCaptureFile(context, reasonCode)
                val outputOptions = ImageCapture.OutputFileOptions.Builder(outFile).build()

                // Short warm-up delay so front camera sensor adjusts exposure quickly, then release immediately
                mainHandler.postDelayed({
                    try {
                        imageCapture.takePicture(
                            outputOptions,
                            cameraExecutor,
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    CaptureStorage.publishToGallery(context, outFile, outFile.name)
                                    releaseCamera()
                                    mainHandler.post { onResult(true, outFile) }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    if (outFile.exists()) outFile.delete()
                                    releaseCamera()
                                    mainHandler.post { onResult(false, null) }
                                }
                            }
                        )
                    } catch (_: Exception) {
                        if (outFile.exists()) outFile.delete()
                        releaseCamera()
                        mainHandler.post { onResult(false, null) }
                    }
                }, 350L)

            } catch (_: Exception) {
                releaseCamera()
                mainHandler.post { onResult(false, null) }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun releaseCamera() {
        mainHandler.post {
            try {
                cameraProvider?.unbindAll()
            } catch (_: Exception) {
            }
            try {
                cameraExecutor.shutdown()
            } catch (_: Exception) {
            }
        }
    }
}
