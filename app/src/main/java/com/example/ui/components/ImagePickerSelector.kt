package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.rememberAsyncImagePainter
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.GreenCredit
import com.example.ui.theme.PrimaryGreenLight
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite
import java.io.File

/**
 * Image source selector providing:
 * 1. 📷 Take Photo directly with device camera
 * 2. 🖼️ Choose from Gallery
 * 3. Immediate Photo Preview with Retake and Confirm buttons
 */
@Composable
fun ImageSourceOptionDialog(
    onDismiss: () -> Unit,
    onImageSelected: (Uri) -> Unit
) {
    val context = LocalContext.current
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    var previewUri by remember { mutableStateOf<Uri?>(null) }

    // Launcher for Gallery
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            previewUri = it
        }
    }

    // Launcher for Camera
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            tempCameraUri?.let {
                previewUri = it
            }
        }
    }

    fun safeLaunchCamera() {
        try {
            val uri = createPersistentImageUri(context)
            if (uri != null) {
                tempCameraUri = uri
                cameraLauncher.launch(uri)
            } else {
                AppNotificationHub.showNotification("क्यामेराका लागि फाइल तयार गर्न सकिएन (Failed to create camera file)", GlobalNotificationType.ERROR)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            AppNotificationHub.showNotification("Could not open camera: ${e.localizedMessage ?: "Error"}", GlobalNotificationType.ERROR)
        }
    }

    // Permission Launcher for Camera
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            safeLaunchCamera()
        } else {
            AppNotificationHub.showNotification("Camera permission denied (क्यामेरा अनुमति अस्वीकृत)", GlobalNotificationType.ERROR)
        }
    }

    fun launchCamera() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            safeLaunchCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // If an image has been captured/selected, show the Preview dialog with Retake & Confirm options
    if (previewUri != null) {
        AlertDialog(
            onDismissRequest = { previewUri = null },
            containerColor = DarkSurface,
            title = {
                Column {
                    Text(
                        text = "Image Preview (फोटो पूर्वावलोकन)",
                        color = TextWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Confirm or retake the photo before saving",
                        color = TextGray,
                        fontSize = 11.sp
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.5.dp, PrimaryGreenLight, RoundedCornerShape(12.dp))
                            .background(DarkBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = rememberAsyncImagePainter(model = previewUri),
                            contentDescription = "Selected Photo Preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                previewUri = null
                                launchCamera()
                            },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = PrimaryGreenLight)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Retake", fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                previewUri?.let { onImageSelected(it) }
                                previewUri = null
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Confirm", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { previewUri = null }) {
                    Text("Cancel", color = TextGray)
                }
            }
        )
        return
    }

    // Source selection modal: Camera or Gallery
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = {
            Column {
                Text(
                    text = "Upload Image (फोटो चयन गर्नुहोस्)",
                    color = TextWhite,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Choose direct camera capture or device gallery",
                    color = TextGray,
                    fontSize = 11.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Option 1: Direct Camera
                Button(
                    onClick = { launchCamera() },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF132B13),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = GreenCredit, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("📷 Take Photo (क्यामेराबाट खिच्नुहोस्)", color = TextWhite, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Open camera & capture new image", color = TextGray, fontSize = 10.sp)
                        }
                    }
                }

                // Option 2: Gallery
                Button(
                    onClick = {
                        try {
                            galleryLauncher.launch("image/*")
                        } catch (e: Exception) {
                            AppNotificationHub.showNotification("Could not open gallery: ${e.localizedMessage ?: "Error"}", GlobalNotificationType.ERROR)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF132B13),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = GreenCredit, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("🖼️ Choose from Gallery (ग्यालरीबाट छान्नुहोस्)", color = TextWhite, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Select existing JPG, PNG or WEBP photo", color = TextGray, fontSize = 10.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextGray)
            }
        }
    )
}

private fun createPersistentImageUri(context: Context): Uri? {
    return try {
        val dir = File(context.cacheDir, "coop_camera_captures").apply { if (!exists()) mkdirs() }
        val tempFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        if (!tempFile.exists()) {
            tempFile.createNewFile()
        }
        val authority = "${context.packageName}.fileprovider"
        FileProvider.getUriForFile(context, authority, tempFile)
    } catch (e: Exception) {
        e.printStackTrace()
        try {
            val fallbackDir = File(context.filesDir, "coop_camera_captures").apply { if (!exists()) mkdirs() }
            val fallbackFile = File(fallbackDir, "capture_${System.currentTimeMillis()}.jpg")
            if (!fallbackFile.exists()) {
                fallbackFile.createNewFile()
            }
            val authority = "${context.packageName}.fileprovider"
            FileProvider.getUriForFile(context, authority, fallbackFile)
        } catch (e2: Exception) {
            e2.printStackTrace()
            null
        }
    }
}
