package com.example.e2e

import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.model.AppSettings
import com.example.ui.theme.LocalIOS27Theme
import com.example.ui.theme.QuadrinheiroTheme
import com.example.updates.AppUpdateDialog
import com.example.updates.UpdateDialogAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class E2EUpdateDialogContrastTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun titleAndActionsKeepContrastAcrossThemeChanges() {
        val colorScheme = mutableStateOf("light")
        val opaque = mutableStateOf(false)
        val showing = mutableStateOf(true)
        var confirmed = 0
        var dismissed = 0
        compose.setContent {
            QuadrinheiroTheme(AppSettings(colorScheme = colorScheme.value, reduceTransparency = opaque.value)) {
                if (showing.value) {
                    AppUpdateDialog(
                        onDismissRequest = { showing.value = false },
                        containerColor = LocalIOS27Theme.current.bgPrimary,
                        title = { Text("Atualização disponível") },
                        text = { Text("Uma nova versão está disponível para baixar no aplicativo.") },
                        confirmButton = { UpdateDialogAction({ confirmed++ }) { Text("Atualizar") } },
                        dismissButton = {
                            UpdateDialogAction({
                                dismissed++
                                showing.value = false
                            }) { Text("Depois") }
                        }
                    )
                }
            }
        }
        assertDialogContrast("direct_light", dark = false)
        compose.runOnIdle { colorScheme.value = "dark" }
        assertDialogContrast("retained_dark", dark = true)
        compose.runOnIdle { colorScheme.value = "light" }
        assertDialogContrast("retained_light", dark = false)
        compose.runOnIdle { opaque.value = true }
        assertDialogContrast("opaque_light", dark = false)
        compose.onNodeWithText("Atualizar").performClick()
        compose.onNodeWithText("Depois").performClick()
        compose.onNodeWithText("Atualização disponível").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, confirmed)
            assertEquals(1, dismissed)
        }
    }

    private fun assertDialogContrast(scene: String, dark: Boolean) {
        ScreenshotCapture.capture(compose, "plan007_update_$scene")
        val labels = mapOf(
            "Atualização disponível" to dark,
            "Uma nova versão está disponível para baixar no aplicativo." to dark,
            "Atualizar" to !dark,
            "Depois" to dark
        )
        for ((label, lightInk) in labels) {
            // Capture the Text itself. The merged button adds a full-width pill and its optical edge.
            val map = compose.onNodeWithText(label, useUnmergedTree = true)
                .assertIsDisplayed().captureToImage().toPixelMap()
            val luminance = FloatArray(map.width * map.height) { index ->
                map[index % map.width, index / map.width].luminance()
            }
            luminance.sort()
            // The fill occupies most of the text box. Sample solid ink in the expected tail.
            val fill = luminance[luminance.lastIndex / 2]
            val inkRank = if (lightInk) luminance.lastIndex * 19 / 20 else luminance.lastIndex / 20
            val ink = luminance[inkRank]
            val ratio = if (lightInk) (ink + 0.05f) / (fill + 0.05f) else (fill + 0.05f) / (ink + 0.05f)
            assertTrue("$scene: contrast for '$label' was $ratio:1 (ink=$ink, fill=$fill)", ratio >= 4.5f)
        }
    }
}
