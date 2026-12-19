package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.ui.theme.ToastCharcoalBg
import com.example.ui.theme.ToastTextWhite
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class GlobalNotificationType {
  LOADING,
  SUCCESS,
  ERROR,
  WARNING,
  INFO
}

object NotificationMessages {
  const val SAVE = "Successfully Saved!"
  const val UPDATE = "Successfully Updated!"
  const val DELETE = "Successfully Deleted!"
  const val SUBMIT = "Successfully Submitted!"
  const val RECEIPT = "Receipt Updated Successfully!"
  const val LOADING = "Saving data..."
  const val CLOUD_SYNC = "Please wait..."
  const val NETWORK_ERROR = "Network connection unavailable."
  const val GENERAL_ERROR = "Something went wrong. Please try again."
  const val VALIDATION_ERROR = "Please fill in all required fields."
  const val LOGIN_SUCCESS = "Login Successful!"
  const val LOGOUT_SUCCESS = "Logged Out Successfully!"
}

data class GlobalNotificationState(
  val id: Long,
  val message: String,
  val type: GlobalNotificationType
)

class GlobalNotificationController(
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
  var autoDismissDurationMs: Long = 2600L
) {
  private val _currentNotification = MutableStateFlow<GlobalNotificationState?>(null)
  val currentNotification: StateFlow<GlobalNotificationState?> = _currentNotification.asStateFlow()

  private val _activeDialogHostCount = MutableStateFlow(0)
  val activeDialogHostCount: StateFlow<Int> = _activeDialogHostCount.asStateFlow()

  private var nextId = 1L
  private var autoDismissJob: Job? = null

  fun showNotification(
    message: String,
    type: GlobalNotificationType = GlobalNotificationType.INFO
  ) {
    val cleanMessage = message.trim()
    if (cleanMessage.isEmpty()) return

    autoDismissJob?.cancel()
    autoDismissJob = null

    val current = _currentNotification.value
    val id = if (current != null) current.id else nextId++

    _currentNotification.value = GlobalNotificationState(
      id = id,
      message = cleanMessage,
      type = type
    )

    if (type != GlobalNotificationType.LOADING) {
      val targetId = id
      val expectedMessage = cleanMessage
      autoDismissJob = scope.launch {
        delay(autoDismissDurationMs)
        val latest = _currentNotification.value
        if (latest != null && latest.id == targetId && latest.message == expectedMessage) {
          _currentNotification.value = null
        }
      }
    }
  }

  fun dismiss() {
    autoDismissJob?.cancel()
    autoDismissJob = null
    _currentNotification.value = null
  }

  fun registerDialogHost() {
    _activeDialogHostCount.value = _activeDialogHostCount.value + 1
  }

  fun unregisterDialogHost() {
    _activeDialogHostCount.value = (_activeDialogHostCount.value - 1).coerceAtLeast(0)
  }
}

object AppNotificationHub {
  val controller: GlobalNotificationController = GlobalNotificationController()

  fun showNotification(
    message: String,
    type: GlobalNotificationType = GlobalNotificationType.INFO
  ) {
    controller.showNotification(message, type)
  }

  fun dismiss() {
    controller.dismiss()
  }
}

/**
 * Root-level floating notification overlay rendered in MainActivity without moving or resizing
 * screen layouts. Automatically yields to DialogNotificationPopupHost when an AlertDialog host
 * is currently active so notifications are never obscured behind Dialog windows or duplicated.
 */
@Composable
fun GlobalNotificationHost(
  controller: GlobalNotificationController,
  bottomOffset: Dp,
  modifier: Modifier = Modifier
) {
  val notification by controller.currentNotification.collectAsState()
  val dialogHostCount by controller.activeDialogHostCount.collectAsState()
  val visibleNotification = if (dialogHostCount == 0) notification else null

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.BottomCenter
  ) {
    GlobalNotificationBanner(
      notification = visibleNotification,
      bottomOffset = bottomOffset
    )
  }
}

/**
 * Mount inside AlertDialog windows that stay open during async operations or validation errors
 * so notifications appear cleanly in a floating Popup above the Dialog window.
 */
@Composable
fun DialogNotificationPopupHost(
  controller: GlobalNotificationController = AppNotificationHub.controller,
  bottomOffset: Dp = 24.dp
) {
  val notification by controller.currentNotification.collectAsState()

  DisposableEffect(controller) {
    controller.registerDialogHost()
    onDispose {
      controller.unregisterDialogHost()
    }
  }

  if (notification != null) {
    Popup(
      alignment = Alignment.BottomCenter,
      properties = PopupProperties(
        focusable = false,
        clippingEnabled = false
      )
    ) {
      GlobalNotificationBanner(
        notification = notification,
        bottomOffset = bottomOffset
      )
    }
  }
}

@Composable
fun GlobalNotificationBanner(
  notification: GlobalNotificationState?,
  bottomOffset: Dp,
  modifier: Modifier = Modifier
) {
  var lastRendered by remember { mutableStateOf(notification) }
  if (notification != null) {
    lastRendered = notification
  }

  AnimatedVisibility(
    visible = notification != null,
    enter = fadeIn(animationSpec = tween(durationMillis = 180)) +
      slideInVertically(animationSpec = tween(durationMillis = 200)) { fullHeight -> fullHeight / 2 },
    exit = fadeOut(animationSpec = tween(durationMillis = 180)) +
      slideOutVertically(animationSpec = tween(durationMillis = 180)) { fullHeight -> fullHeight / 2 },
    modifier = modifier
      .navigationBarsPadding()
      .padding(bottom = bottomOffset)
  ) {
    val active = notification ?: lastRendered
    if (active != null) {
      val shape = RoundedCornerShape(10.dp)
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 560.dp)
          .padding(horizontal = 16.dp)
          .shadow(elevation = 6.dp, shape = shape, clip = false)
          .clip(shape)
          .background(ToastCharcoalBg.copy(alpha = 0.95f))
          .testTag("global_notification_banner")
      ) {
        Text(
          text = active.message,
          color = ToastTextWhite,
          fontWeight = FontWeight.Medium,
          fontSize = 16.sp,
          lineHeight = 21.sp,
          textAlign = TextAlign.Start,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag("global_notification_text")
        )
      }
    }
  }
}
