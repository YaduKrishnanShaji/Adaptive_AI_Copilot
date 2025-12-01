package com.example.adaptivecopilot.ui.monitoring

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker.FaceLandmarkerOptions
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult

/**
 * Helper class for MediaPipe Face Landmarker integration.
 * Handles initialization and detection of facial landmarks from camera frames.
 */
class FaceLandmarkerHelper(
    context: Context
) {
    private var faceLandmarker: FaceLandmarker? = null
    private val tag = "FaceLandmarkerHelper"

    init {
        try {
            initializeFaceLandmarker(context)
        } catch (e: Exception) {
            Log.e(tag, "Failed to initialize Face Landmarker", e)
        }
    }

    private fun initializeFaceLandmarker(context: Context) {
        try {
            // Check if model file exists in assets
            val modelPath = "face_landmarker.task"
            val assetManager = context.assets
            
            // Try to open the asset to verify it exists
            try {
                assetManager.open(modelPath).use {
                    Log.d(tag, "Model file found in assets: $modelPath")
                }
            } catch (e: java.io.FileNotFoundException) {
                Log.e(tag, "Model file NOT FOUND in assets: $modelPath")
                Log.e(tag, "Please download face_landmarker.task from:")
                Log.e(tag, "https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task")
                Log.e(tag, "And place it in: app/src/main/assets/face_landmarker.task")
                Log.e(tag, "Face detection will be disabled until the model is added.")
                return // Exit early - don't try to initialize without the model
            }

            // Create base options (delegate defaults to CPU if not specified)
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(modelPath)
                // Note: Delegate defaults to CPU, can add .setDelegate() later if needed
                .build()

            // Configure face landmarker options
            // Using IMAGE mode for simpler synchronous processing (we throttle frames anyway)
            val options = FaceLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setOutputFaceBlendshapes(false)
                .setOutputFacialTransformationMatrixes(false)
                .setRunningMode(RunningMode.IMAGE)
                .setNumFaces(1) // Only detect one face
                .setMinFaceDetectionConfidence(0.5f)
                .setMinFacePresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .build()

            faceLandmarker = FaceLandmarker.createFromOptions(context, options)
            Log.d(tag, "Face Landmarker initialized successfully")
        } catch (e: Exception) {
            Log.e(tag, "Error initializing Face Landmarker", e)
            Log.e(tag, "Face detection will be disabled. Please ensure face_landmarker.task is in assets/")
            // Don't throw - allow app to continue without face detection
            faceLandmarker = null
        }
    }

    /**
     * Detects facial landmarks in the given bitmap image.
     * @param bitmap The bitmap image to analyze
     * @param rotationDegrees Rotation of the image (0, 90, 180, 270)
     * @return FaceLandmarkerResult if face detected, null otherwise
     */
    fun detect(bitmap: Bitmap, rotationDegrees: Int = 0): FaceLandmarkerResult? {
        val landmarker = faceLandmarker ?: run {
            Log.w(tag, "Face Landmarker not initialized")
            return null
        }

        return try {
            // Convert bitmap to MPImage
            val mpImage = BitmapImageBuilder(bitmap).build()
            
            // Detect landmarks
            val result = landmarker.detect(mpImage)
            result
        } catch (e: Exception) {
            Log.e(tag, "Error detecting face landmarks", e)
            null
        }
    }

    /**
     * Detects facial landmarks from an ImageProxy (CameraX frame).
     * @param imageProxy The ImageProxy from CameraX
     * @param timestampMs Timestamp for the frame (not used in IMAGE mode, kept for API consistency)
     * @return FaceLandmarkerResult if face detected, null otherwise
     */
    fun detectFromImageProxy(imageProxy: ImageProxy, timestampMs: Long): FaceLandmarkerResult? {
        val landmarker = faceLandmarker ?: run {
            Log.w(tag, "Face Landmarker not initialized")
            return null
        }

        return try {
            // Convert ImageProxy to Bitmap
            val bitmap = imageProxy.toBitmap()
            val mpImage = BitmapImageBuilder(bitmap).build()
            
            // For IMAGE mode, use detect() synchronously
            val result = landmarker.detect(mpImage)
            bitmap.recycle()
            result
        } catch (e: Exception) {
            Log.e(tag, "Error detecting face landmarks from ImageProxy", e)
            null
        }
    }

    /**
     * Releases resources. Call this when done with the helper.
     */
    fun close() {
        faceLandmarker?.close()
        faceLandmarker = null
        Log.d(tag, "Face Landmarker closed")
    }
}

/**
 * Extension function to convert ImageProxy to Bitmap.
 */
@OptIn(ExperimentalGetImage::class)
private fun ImageProxy.toBitmap(): Bitmap {
    val yBuffer = image!!.planes[0].buffer
    val uBuffer = image!!.planes[1].buffer
    val vBuffer = image!!.planes[2].buffer

    val ySize = yBuffer.remaining()
    val uSize = uBuffer.remaining()
    val vSize = vBuffer.remaining()

    val nv21 = ByteArray(ySize + uSize + vSize)
    yBuffer.get(nv21, 0, ySize)
    vBuffer.get(nv21, ySize, vSize)
    uBuffer.get(nv21, ySize + vSize, uSize)

    val yuvImage = android.graphics.YuvImage(
        nv21,
        android.graphics.ImageFormat.NV21,
        width,
        height,
        null
    )
    val out = java.io.ByteArrayOutputStream()
    yuvImage.compressToJpeg(
        android.graphics.Rect(0, 0, width, height),
        100,
        out
    )
    val imageBytes = out.toByteArray()
    val bitmap = android.graphics.BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)

    // Rotate if needed
    val rotationDegrees = imageInfo.rotationDegrees
    return if (rotationDegrees != 0) {
        val matrix = android.graphics.Matrix().apply {
            postRotate(rotationDegrees.toFloat())
        }
        val rotated = android.graphics.Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true
        )
        bitmap.recycle()
        rotated
    } else {
        bitmap
    }
}

