package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.screens.PracticeProgress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PracticeProgressTest {
    @Test fun reopenPreservesMasteryAndReviewUntilCleared() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        fun reopen() = PracticeProgress(context, null)
        val initial = reopen()
        repeat(12) { initial.save("solved_$it") }
        repeat(3) { initial.save("search_$it") }
        initial.save("review_5")
        val next = reopen()
        repeat(12) { assertTrue(next.has("solved_$it")) }
        repeat(3) { assertTrue(next.has("search_$it")) }
        assertTrue(next.has("review_5"))
        next.save("review_5", false)
        assertFalse(reopen().has("review_5"))
        assertTrue(reopen().has("solved_5"))
    }

    @Test fun accountCacheDoesNotLeakIntoLocalPractice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("practice_v1_account_example", Context.MODE_PRIVATE)
            .edit().putBoolean("review_4", true).apply()
        assertFalse(PracticeProgress(context, null).has("review_4"))
    }
}
