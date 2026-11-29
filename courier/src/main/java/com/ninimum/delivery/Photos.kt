package com.ninimum.delivery

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

/**
 * Door and return photos, with the MAUI MediaPicker settings: largest side 1024 px, JPEG quality 80,
 * turned upright, no location data kept; anything over 10 MB is refused.
 */
object Photos {
    sealed class Result {
        class Ok(val jpeg: ByteArray) : Result()
        data object Cancelled : Result()
        data object NoPermission : Result()
        data object TooLarge : Result()
        data object Invalid : Result()
    }

    private const val MAX_SIDE = 1024
    private const val QUALITY = 80
    private const val MAX_BYTES = 10 * 1024 * 1024

    fun cameraAvailable(context: Context) = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

    /** The camera only (no gallery): used for the "Yetkazildi" photo. */
    suspend fun capture(context: Context): Result {
        if (!ActivityBridge.request(context, Manifest.permission.CAMERA)) return Result.NoPermission
        val folder = File(context.cacheDir, "photos").apply { mkdirs() }
        val file = File(folder, "photo_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.photos", file)
        val taken = try {
            ActivityBridge.takePhoto(uri)
        } catch (_: SecurityException) {
            return Result.NoPermission
        }
        if (!taken || !file.exists() || file.length() == 0L) {
            file.delete()
            return Result.Cancelled
        }
        return try {
            prepare(context, Uri.fromFile(file))
        } finally {
            file.delete()
        }
    }

    /** A photo from the gallery (returns may use one). */
    suspend fun pick(context: Context): Result {
        val uri = ActivityBridge.pickPhoto() ?: return Result.Cancelled
        return prepare(context, uri)
    }

    private suspend fun prepare(context: Context, uri: Uri): Result = withContext(Dispatchers.IO) {
        val original = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext Result.Invalid
        if (original.isEmpty()) return@withContext Result.Invalid
        val bitmap = decodeScaled(original) ?: return@withContext Result.Invalid
        val upright = rotate(bitmap, orientationOf(original))
        val out = ByteArrayOutputStream()
        upright.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
        val jpeg = out.toByteArray()
        when {
            jpeg.isEmpty() -> Result.Invalid
            jpeg.size > MAX_BYTES -> Result.TooLarge
            else -> Result.Ok(jpeg)
        }
    }

    /** Decodes at about the target size (memory-friendly), then scales exactly to 1024 on the longest side. */
    private fun decodeScaled(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        val longest = max(decoded.width, decoded.height)
        if (longest <= MAX_SIDE) return decoded
        val scale = MAX_SIDE.toFloat() / longest
        return Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt(), (decoded.height * scale).toInt(), true)
    }

    private fun orientationOf(bytes: ByteArray): Int = runCatching {
        ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun rotate(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
