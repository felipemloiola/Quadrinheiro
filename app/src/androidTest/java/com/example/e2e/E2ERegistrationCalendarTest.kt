package com.example.e2e

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.model.AppSettings
import com.example.ui.components.AppleMiniCalendarPicker
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class E2ERegistrationCalendarTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun daySelectionAndMonthNavigationAcrossYearBoundary() {
        val date = mutableStateOf("2024-01-10")
        compose.setContent {
            LiquidGlassTestShell(
                appSettings = AppSettings(reduceMotion = true, reduceTransparency = true),
                provideMenuHost = false,
                captureContent = false
            ) {
                AppleMiniCalendarPicker(selectedDateStr = date.value, onSelectDate = { date.value = it })
            }
        }

        compose.onNodeWithContentDescription("10 de Janeiro de 2024").assertIsSelected()
        compose.onNodeWithContentDescription("Mês anterior").performClick()
        compose.onNodeWithText("Dezembro 2023").assertIsDisplayed()
        compose.onNodeWithContentDescription("31 de Dezembro de 2023").assertIsNotSelected().performClick()
        compose.runOnIdle { assertEquals("2023-12-31", date.value) }
        compose.onNodeWithContentDescription("31 de Dezembro de 2023").assertIsSelected()
        ScreenshotCapture.capture(compose, "registro-calendario-selecao", settleMs = 300)
        compose.onNodeWithContentDescription("Próximo mês").performClick()
        compose.onNodeWithText("Janeiro 2024").assertIsDisplayed()
    }
}
