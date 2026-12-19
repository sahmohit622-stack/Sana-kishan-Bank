package com.example.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.RedDebit
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite

@Composable
fun LogoutConfirmationDialog(
  onConfirmLogout: () -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = DarkSurface,
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.testTag("logout_confirmation_dialog"),
    icon = {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.Logout,
        contentDescription = "Confirm Logout",
        tint = RedDebit
      )
    },
    title = {
      Text(
        text = "Confirm Logout",
        color = TextWhite,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp
      )
    },
    text = {
      Text(
        text = "Are you sure you want to log out of your account?",
        color = TextGray,
        fontSize = 14.sp,
        lineHeight = 20.sp
      )
    },
    confirmButton = {
      Button(
        onClick = onConfirmLogout,
        colors = ButtonDefaults.buttonColors(
          containerColor = RedDebit,
          contentColor = Color.White
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.testTag("confirm_logout_button")
      ) {
        Text("Logout", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("cancel_logout_button")
      ) {
        Text("Cancel", color = TextGray, fontWeight = FontWeight.SemiBold)
      }
    }
  )
}
