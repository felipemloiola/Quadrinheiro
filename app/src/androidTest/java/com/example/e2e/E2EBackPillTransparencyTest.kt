package com.example.e2e

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.model.AppSettings
import com.example.ui.screens.SettingsBackButton
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class E2EBackPillTransparencyTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun reducedTransparencyCoversOppositeBackgrounds() {
        val background = mutableStateOf(Color.Black)
        val scheme = mutableStateOf("light")
        compose.setContent {
            LiquidGlassTestShell(
                appSettings = AppSettings(
                    colorScheme = scheme.value,
                    reduceMotion = true,
                    reduceTransparency = true
                ),
                backdropColor = background.value,
                provideMenuHost = false,
                captureContent = false
            ) {
                SettingsBackButton(onBack = {}, modifier = Modifier.align(Alignment.Center), label = "Explorar")
            }
        }

        fun capsulePixel(): Int {
            val pixels = compose.onNodeWithTag("settings_back_button").captureToImage().toPixelMap()
            return pixels[pixels.width / 2, pixels.height / 5].toArgb()
        }

        assertEquals(Color(0xFFF2F2F7).toArgb(), capsulePixel())
        compose.runOnIdle { background.value = Color.White }
        assertEquals(Color(0xFFF2F2F7).toArgb(), capsulePixel())
        compose.runOnIdle { scheme.value = "dark" }
        assertEquals(Color(0xFF1C1C22).toArgb(), capsulePixel())
        compose.runOnIdle { background.value = Color.Black }
        assertEquals(Color(0xFF1C1C22).toArgb(), capsulePixel())
    }
}
