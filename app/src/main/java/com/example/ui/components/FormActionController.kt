package com.example.ui.components

import android.content.Context
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.SoftwareKeyboardController

@Stable
class FormActionController(
  private val focusManager: FocusManager,
  private val keyboardController: SoftwareKeyboardController?,
  private val view: View
) {
  /**
   * Immediately hides the software keyboard, clears focus from the currently active
   * input field, stops active text editing, and removes the blinking cursor while
   * preserving all entered text values.
   */
  fun dismissKeyboardAndClearFocus() {
    focusManager.clearFocus(force = true)
    keyboardController?.hide()
    view.clearFocus()
    try {
      val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
      imm?.hideSoftInputFromWindow(view.windowToken, 0)
    } catch (_: Exception) {
      // Safe fallback in headless/test environments
    }
  }
}

@Composable
fun rememberFormActionController(): FormActionController {
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val view = LocalView.current
  return remember(focusManager, keyboardController, view) {
    FormActionController(
      focusManager = focusManager,
      keyboardController = keyboardController,
      view = view
    )
  }
}
