package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class OfflineStartupTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun publicBuildCanOpenStudyWithoutFirebaseConfiguration() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assumeTrue(
            "This smoke test requires a build without google-services.json",
            context.resources.getIdentifier("google_app_id", "string", context.packageName) == 0,
        )

        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onAllNodes(hasTestTag("local_bottom_study") or hasTestTag("local_sidebar_study"))
                .onFirst().assertIsDisplayed().performClick()
            compose.onNodeWithTag("study_platform_screen").assertIsDisplayed()
        }
    }
}
