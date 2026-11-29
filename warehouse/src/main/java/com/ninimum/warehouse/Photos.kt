package com.ninimum.warehouse

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uz.ninimum.shared.warehouse.WarehouseError
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

/**
 * Write-off photo, like the MAUI StockMovePage: camera when there is one (else the gallery), largest side 1024 px,
 * JPEG quality 80, upright, no location data; over 2 MB is refused (PHOTO_INVALID). Returns base64, or null if closed.
 */
object Photos {
    suspend fun take(context: Context): String? {
        if (!ActivityBridge.request(context, Manifest.permission.CAMERA)) throw WarehouseError("CAMERA")
        val uri = if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            val folder = File(context.cacheDir, "photos").apply { mkdirs() }
            val file = File(folder, "photo_${System.currentTimeMillis()}.jpg")
            val target = FileProvider.getUriForFile(context, "${context.packageName}.photos", file)
            if (!ActivityBridge.takePhoto(target) || file.length() == 0L) {
                file.delete()
                return null
            }
            Uri.fromFile(file)
        } else {
            ActivityBridge.pickPhoto() ?: return null
        }
        val jpeg = withContext(Dispatchers.IO) { prepare(context, uri) }
        if (jpeg == null || jpeg.isEmpty() || jpeg.size > 2 * 1024 * 1024) throw WarehouseError("PHOTO_INVALID")
        return Base64.encodeToString(jpeg, Base64.NO_WRAP)
    }

    private fun prepare(context: Context, uri: Uri): ByteArray? {
        val original = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (uri.scheme == "file") uri.path?.let { File(it).delete() }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(original, 0, original.size, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1024) sample *= 2
        var bitmap = BitmapFactory.decodeByteArray(original, 0, original.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        val longest = max(bitmap.width, bitmap.height)
        if (longest > 1024) {
            val scale = 1024f / longest
            bitmap = Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
        }
        val orientation = runCatching {
            ExifInterface(original.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees != 0f) bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
    }
}
