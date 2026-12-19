package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.ui.components.AppNotificationHub
import com.example.ui.components.GlobalNotificationType
import com.example.ui.components.NotificationMessages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

object ImageSaveUtil {

  fun downloadAndSaveImage(context: Context, imageUriString: String?, titlePrefix: String = "Passbook") {
    if (imageUriString.isNullOrBlank()) {
      AppNotificationHub.showNotification("No image available to download.", GlobalNotificationType.WARNING)
      return
    }

    AppNotificationHub.showNotification(NotificationMessages.LOADING, GlobalNotificationType.LOADING)

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val bitmap = loadBitmap(context, imageUriString)
        if (bitmap == null) {
          withContext(Dispatchers.Main) {
            AppNotificationHub.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
          }
          return@launch
        }

        val filename = "${titlePrefix}_${System.currentTimeMillis()}.jpg"
        var savedSuccessfully = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/SanaKishan")
          }
          val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
          if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
              bitmap.compress(Bitmap.CompressFormat.JPEG, 95, outputStream)
              savedSuccessfully = true
            }
          }
        } else {
          val picturesDir = File(context.getExternalFilesDir(null), "Pictures")
          if (!picturesDir.exists()) picturesDir.mkdirs()
          val file = File(picturesDir, filename)
          FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            savedSuccessfully = true
          }
        }

        withContext(Dispatchers.Main) {
          if (savedSuccessfully) {
            AppNotificationHub.showNotification(NotificationMessages.SAVE, GlobalNotificationType.SUCCESS)
          } else {
            AppNotificationHub.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
          }
        }
      } catch (e: Exception) {
        withContext(Dispatchers.Main) {
          AppNotificationHub.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
        }
      }
    }
  }

  private fun loadBitmap(context: Context, uriString: String): Bitmap? {
    return try {
      if (uriString.startsWith("data:image") || (uriString.length > 500 && !uriString.startsWith("content://") && !uriString.startsWith("file://") && !uriString.startsWith("http"))) {
        val cleanBase64 = if (uriString.contains(",")) uriString.substringAfter(",") else uriString
        val bytes = android.util.Base64.decode(cleanBase64, android.util.Base64.DEFAULT)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
      }
      val uri = Uri.parse(uriString)
      if (uri.scheme == "http" || uri.scheme == "https") {
        val inputStream: InputStream = java.net.URL(uriString).openStream()
        BitmapFactory.decodeStream(inputStream)
      } else {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
        } else {
          @Suppress("DEPRECATION")
          MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
      }
    } catch (e: Exception) {
      null
    }
  }
}
