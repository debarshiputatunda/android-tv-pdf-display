package com.debarshiputatunda.tvpdfdisplay.ui.orientation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RotatedDisplaySurfaceTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun swapped_rotated_child_remains_visible_and_clickable() {
        var clicked by mutableStateOf(false)
        compose.setContent {
            Box(Modifier.size(width = 400.dp, height = 200.dp)) {
                RotatedDisplaySurface(
                    degrees = 90f,
                    swapConstraints = true,
                    modifier = Modifier.fillMaxSize().testTag("rotated-root"),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .testTag("rotated-child")
                            .clickable { clicked = true },
                    )
                }
            }
        }

        compose.onNodeWithTag("rotated-child").assertIsDisplayed().performClick()

        assertTrue(clicked)
    }
}
