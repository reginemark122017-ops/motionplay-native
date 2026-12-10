package com.motionplay.alpha

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy

/** Samples camera planes in upright, unmirrored coordinates. */
internal class CameraFrame(private val image: ImageProxy) {
    private val rotation = image.imageInfo.rotationDegrees
    private val crop = image.cropRect
    private val cropWidth = crop.width()
    private val cropHeight = crop.height()
    val width = if (rotation % 180 == 0) cropWidth else cropHeight
    val height = if (rotation % 180 == 0) cropHeight else cropWidth

    private class Plane(proxy: ImageProxy.PlaneProxy) {
        private val buffer = proxy.buffer
        private val start = buffer.position()
        private val rowStride = proxy.rowStride
        private val pixelStride = proxy.pixelStride

        operator fun get(x: Int, y: Int): Int =
            buffer.get(start + y * rowStride + x * pixelStride).toInt() and 255
    }

    private val luma = Plane(image.planes[0])

    fun gray(targetWidth: Int): Gray {
        val targetHeight = height * targetWidth / width
        val pixels = ByteArray(targetWidth * targetHeight)
        sample(targetWidth, targetHeight) { index, x, y ->
            pixels[index] = luma[x, y].toByte()
        }
        return Gray(targetWidth, targetHeight, pixels)
    }

    fun bitmap(targetWidth: Int, scratch: IntArray): Bitmap {
        val targetHeight = height * targetWidth / width
        val pixels = if (scratch.size >= targetWidth * targetHeight) scratch else IntArray(targetWidth * targetHeight)
        val u = Plane(image.planes[1])
        val v = Plane(image.planes[2])
        sample(targetWidth, targetHeight) { index, x, y ->
            val luminance = 298 * (luma[x, y] - 16).coerceAtLeast(0)
            val cb = u[x / 2, y / 2] - 128
            val cr = v[x / 2, y / 2] - 128
            val red = ((luminance + 409 * cr + 128) shr 8).coerceIn(0, 255)
            val green = ((luminance - 100 * cb - 208 * cr + 128) shr 8).coerceIn(0, 255)
            val blue = ((luminance + 516 * cb + 128) shr 8).coerceIn(0, 255)
            pixels[index] = (255 shl 24) or (red shl 16) or (green shl 8) or blue
        }
        return Bitmap.createBitmap(pixels, targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
    }

    private inline fun sample(
        targetWidth: Int,
        targetHeight: Int,
        consume: (index: Int, x: Int, y: Int) -> Unit
    ) {
        for (row in 0 until targetHeight) {
            val uprightY = (2 * row + 1) * height / (2 * targetHeight)
            for (column in 0 until targetWidth) {
                val uprightX = (2 * column + 1) * width / (2 * targetWidth)
                val index = row * targetWidth + column
                when (rotation) {
                    90 -> consume(index, crop.left + uprightY, crop.bottom - 1 - uprightX)
                    180 -> consume(index, crop.right - 1 - uprightX, crop.bottom - 1 - uprightY)
                    270 -> consume(index, crop.right - 1 - uprightY, crop.top + uprightX)
                    else -> consume(index, crop.left + uprightX, crop.top + uprightY)
                }
            }
        }
    }
}
