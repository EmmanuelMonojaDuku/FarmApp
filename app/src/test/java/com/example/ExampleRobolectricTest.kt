package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("ShambaHub", appName)
  }

  @Test
  fun `main activity launches and displays auth screen`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("public_sign_in").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("ShambaHub").assertIsDisplayed()
    composeTestRule.onNodeWithTag("auth_submit_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("forgot_password_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("demo_farmer_button").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `demo farmer login navigates to dashboard`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("public_sign_in").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("demo_farmer_button").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 8000) {
      runCatching {
        composeTestRule.onNodeWithTag("bottom_nav_bar").assertIsDisplayed()
        true
      }.getOrDefault(false)
    }
    composeTestRule.onNodeWithTag("nav_tab_finance").assertIsDisplayed()
  }

  @Test
  fun `demo worker does not see finance module by default`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("public_sign_in").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("demo_worker_button").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 8000) {
      runCatching {
        composeTestRule.onNodeWithTag("bottom_nav_bar").assertIsDisplayed()
        true
      }.getOrDefault(false)
    }
    // Role-based navigation: workers without finance permission never get the Finance entry point.
    composeTestRule.onNodeWithTag("nav_tab_finance").assertDoesNotExist()
  }

  @Test
  fun `demo admin shows admin console tab`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("public_sign_in").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("demo_admin_button").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 8000) {
      runCatching {
        composeTestRule.onNodeWithTag("nav_tab_admin").assertIsDisplayed()
        true
      }.getOrDefault(false)
    }
    composeTestRule.onNodeWithTag("nav_tab_admin").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Platform Admin Console").assertIsDisplayed()
  }

  @Test
  fun `demo farmer can open ShambaAI assistant and analytics forecast tabs`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("public_sign_in").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("demo_farmer_button").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 8000) {
      runCatching {
        composeTestRule.onNodeWithTag("nav_tab_assistant").assertIsDisplayed()
        true
      }.getOrDefault(false)
    }

    // Open ShambaAI Assistant tab
    composeTestRule.onNodeWithTag("nav_tab_assistant").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("ShambaAI Poultry Assistant").assertIsDisplayed()
    composeTestRule.onNodeWithTag("assistant_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("assistant_send_button").assertIsDisplayed()

    // Open Finance & Analytics Forecast tab
    composeTestRule.onNodeWithTag("nav_tab_finance").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Analytics, Sales & Finance").assertIsDisplayed()
    composeTestRule.onNodeWithTag("generate_ai_forecast_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("Income vs Expenses Trend").performScrollTo().assertIsDisplayed()

    // Open Settings from top bar
    composeTestRule.onNodeWithTag("nav_settings_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Farm & App Settings").assertIsDisplayed()
  }
}
