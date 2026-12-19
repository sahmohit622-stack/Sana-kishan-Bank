package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.CoopViewModel
import com.example.ui.Screen
import com.example.ui.components.SanaKishanLogo
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(viewModel: CoopViewModel) {
  val scale = remember { Animatable(0.6f) }
  val alpha = remember { Animatable(0f) }

  LaunchedEffect(true) {
    alpha.animateTo(1f, animationSpec = tween(600))
    scale.animateTo(
      targetValue = 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
    )
    delay(900)
    viewModel.resolveInitialRouteOnStartup()
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(Color(0xFF071A07), DarkBackground, Color(0xFF051205))
        )
      ),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .padding(24.dp)
        .scale(scale.value)
    ) {
      Box(contentAlignment = Alignment.Center) {
        Surface(
          modifier = Modifier.size(130.dp),
          shape = CircleShape,
          color = PrimaryGreen.copy(alpha = 0.25f)
        ) {}
        SanaKishanLogo(size = 110.dp, elevation = 12.dp)
      }

      Spacer(modifier = Modifier.height(28.dp))

      Text(
        text = "Sana Kishan",
        color = PrimaryGreenLight,
        fontSize = 28.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.sp
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "साना किसान कृषि सहकारी संस्था लि.",
        color = TextWhite,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "Pheta-01, Bara, Nepal",
        color = TextGray,
        fontSize = 13.sp
      )

      Spacer(modifier = Modifier.height(40.dp))

      CircularProgressIndicator(
        color = PrimaryGreenLight,
        strokeWidth = 3.dp,
        modifier = Modifier.size(36.dp)
      )
    }
  }
}
