package com.openvuture.palvera.launcher.depth

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import org.tensorflow.lite.Interpreter

/** U²-Net on a fitted wallpaper: whole picture, then the subject's box when that helps. */
internal class SubjectModel(private val context: Context) {

    /** Null when the model does not take the 1 x 320 x 320 x 3 picture [modelInput] builds. */
    suspend fun segment(fitted: Bitmap): SubjectMask? =
        Interpreter(loadModel(), Interpreter.Options().setNumThreads(THREADS)).use { interpreter ->
            // Input must be NHWC (as onnx2tf produces); otherwise the picture reads as noise, so check it.
            val shape = interpreter.getInputTensor(0).shape()
            Log.i(TAG, "model input ${shape.contentToString()}")
            if (!shape.contentEquals(INPUT_SHAPE)) {
                Log.w(TAG, "model input is ${shape.contentToString()}, expected ${INPUT_SHAPE.contentToString()}")
                return null
            }
            val first = SubjectMask(MODEL_SIZE, run(interpreter, fitted))
            if (!first.hasSubject) return first
            val box = SubjectCrop.boxFor(first, fitted.width, fitted.height) ?: return first
            coroutineContext.ensureActive()
            val crop = Bitmap.createBitmap(fitted, box.left, box.top, box.width, box.height)
            val second = try {
                SubjectMask(MODEL_SIZE, run(interpreter, crop))
            } finally {
                if (crop !== fitted) crop.recycle()
            }
            coroutineContext.ensureActive()
            val combined = SubjectCrop.combine(first, second, box, fitted.width, fitted.height)
            // A crop can cut through the subject; then the first look is kept.
            if (combined.hasSubject) combined else first.also { Log.i(TAG, "second look found no subject in $box; first kept") }
        }

    /** The model's probabilities for [picture] squashed into its square, row by row. */
    private fun run(interpreter: Interpreter, picture: Bitmap): FloatArray {
        val small = Bitmap.createScaledBitmap(picture, MODEL_SIZE, MODEL_SIZE, true)
        val pixels = IntArray(MODEL_SIZE * MODEL_SIZE)
        small.getPixels(pixels, 0, MODEL_SIZE, 0, 0, MODEL_SIZE, MODEL_SIZE)
        if (small !== picture) small.recycle()

        val input = ByteBuffer.allocateDirect(pixels.size * CHANNELS * Float.SIZE_BYTES).order(ByteOrder.nativeOrder())
        input.asFloatBuffer().put(modelInput(pixels))
        val output = ByteBuffer.allocateDirect(pixels.size * Float.SIZE_BYTES).order(ByteOrder.nativeOrder())
        // Output 0 is the fused map; the model's six side outputs are only for training.
        interpreter.run(input, output)
        output.rewind()
        return FloatArray(pixels.size).also { output.asFloatBuffer().get(it) }
    }

    private fun loadModel(): ByteBuffer {
        val bytes = context.assets.open(MODEL_ASSET).use { it.readBytes() }
        return ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply {
            put(bytes)
            rewind()
        }
    }

    private companion object {
        const val TAG = "SubjectModel"
        const val MODEL_ASSET = "models/u2netp_fp16.tflite"

        /** The square the model sees, in pixels. */
        const val MODEL_SIZE = 320
        const val CHANNELS = 3
        const val THREADS = 4
        val INPUT_SHAPE = intArrayOf(1, MODEL_SIZE, MODEL_SIZE, CHANNELS)
    }
}
