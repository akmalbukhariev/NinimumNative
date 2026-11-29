package com.ninimum.warehouse

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred

/**
 * Lets code outside the screen ask the open screen for things only a screen can do, and wait for the answer:
 * Android permissions, the camera and the photo gallery (MAUI: Permissions.RequestAsync, MediaPicker).
 */
object ActivityBridge {
    private var permissions: ActivityResultLauncher<Array<String>>? = null
    private var camera: ActivityResultLauncher<Uri>? = null
    private var gallery: ActivityResultLauncher<PickVisualMediaRequest>? = null

    private var permissionAnswer: CompletableDeferred<Map<String, Boolean>>? = null
    private var cameraAnswer: CompletableDeferred<Boolean>? = null
    private var galleryAnswer: CompletableDeferred<Uri?>? = null

    /** Called by MainActivity.onCreate (again after a language change). */
    fun attach(activity: ComponentActivity) {
        permissions = activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            permissionAnswer?.complete(it)
        }
        camera = activity.registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
            cameraAnswer?.complete(saved)
        }
        gallery = activity.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            galleryAnswer?.complete(uri)
        }
    }

    fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Asks for the permissions that are still missing. Returns true when at least one of them is granted. */
    suspend fun request(context: Context, vararg wanted: String): Boolean {
        if (wanted.any { granted(context, it) }) return true
        val launcher = permissions ?: return false
        val answer = CompletableDeferred<Map<String, Boolean>>()
        permissionAnswer = answer
        launcher.launch(arrayOf(*wanted))
        return answer.await().values.any { it }
    }

    suspend fun requestLocation(context: Context) =
        request(context, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    /** Opens the camera; the photo is written to [target]. Returns true when the courier took a photo. */
    suspend fun takePhoto(target: Uri): Boolean {
        val launcher = camera ?: return false
        val answer = CompletableDeferred<Boolean>()
        cameraAnswer = answer
        launcher.launch(target)
        return answer.await()
    }

    /** Opens the photo picker; null when the courier closed it. */
    suspend fun pickPhoto(): Uri? {
        val launcher = gallery ?: return null
        val answer = CompletableDeferred<Uri?>()
        galleryAnswer = answer
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        return answer.await()
    }
}
