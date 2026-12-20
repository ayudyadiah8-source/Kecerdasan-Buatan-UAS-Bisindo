package ayudya.era.bisindo_kb

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

class Classifier(context: Context) {

    val labels: List<String> = context.assets.open("labels.txt")
        .bufferedReader()
        .readLines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    private val interpreter: Interpreter

    init {
        val fd = context.assets.openFd("bisindo.tflite")
        val buffer = FileInputStream(fd.fileDescriptor).channel
            .map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
        interpreter = Interpreter(buffer, Interpreter.Options().setNumThreads(4))
    }

    fun predict(bitmap: Bitmap): Pair<String, Float> {
        val scaled = Bitmap.createScaledBitmap(bitmap, IMG, IMG, true)
        val pixels = IntArray(IMG * IMG)
        scaled.getPixels(pixels, 0, IMG, 0, 0, IMG, IMG)

        // Input float32 [1, 224, 224, 3], nilai piksel 0..255 (RGB)
        // Normalisasi MobileNetV2 sudah ada di dalam model
        val input = ByteBuffer.allocateDirect(4 * IMG * IMG * 3)
            .order(ByteOrder.nativeOrder())
        for (p in pixels) {
            input.putFloat(((p shr 16) and 0xFF).toFloat()) // R
            input.putFloat(((p shr 8) and 0xFF).toFloat())  // G
            input.putFloat((p and 0xFF).toFloat())          // B
        }
        input.rewind()

        // Output float32 [1, 26]
        val output = Array(1) { FloatArray(labels.size) }
        interpreter.run(input, output)

        val probs = output[0]
        var best = 0
        for (i in probs.indices) if (probs[i] > probs[best]) best = i
        return labels[best] to probs[best]
    }

    fun close() = interpreter.close()

    companion object {
        private const val IMG = 224
    }
}

