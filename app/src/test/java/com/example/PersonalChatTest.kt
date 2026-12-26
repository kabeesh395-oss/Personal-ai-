package com.example

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.AgentId
import com.example.data.OFFLINE_BUILD_MESSAGE
import com.example.data.chatFailureMessage
import com.example.ui.screens.ChatScreen
import com.example.ui.theme.KabeeshTheme
import com.example.viewmodel.ChatStreamState
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp")
class PersonalChatTest {
    @get:Rule val compose = createComposeRule()
    private val state = mutableStateOf<ChatStreamState>(ChatStreamState.Idle)
    private val sent = mutableListOf<String>()
    private var settings = false
    private fun open(configured: Boolean = true, online: Boolean = true) {
        compose.setContent {
            KabeeshTheme {
                ChatScreen(
                    selectedAgent = AgentId.MANAGER, messages = emptyList(),
                    streamState = state.value, pendingPrompt = null,
                    onConsumePendingPrompt = {}, onSelectAgent = {},
                    onSendMessage = { text, _ -> sent.add(text) },
                    onClearHistory = {}, onClearError = { state.value = ChatStreamState.Idle },
                    onAddTaskFromReply = { _, _, _ -> },
                    configured = configured, allowsOnline = online,
                    onOpenSettings = { settings = true },
                )
            }
        }
    }

    @Test fun offlineEditionExplainsMissingServiceBeforeSend() {
        open(configured = false)
        compose.onNodeWithText(OFFLINE_BUILD_MESSAGE).assertIsDisplayed()
        compose.onNodeWithTag("chat_input_field").performTextInput("Hello")
        compose.onNodeWithTag("chat_send_button").assertIsNotEnabled()
        compose.runOnIdle { assertTrue(sent.isEmpty()) }
    }

    @Test fun privateModeOffersSettingsWithoutSending() {
        open(online = false)
        compose.onNodeWithText("Settings").performClick()
        compose.runOnIdle {
            assertTrue(settings)
            assertTrue(sent.isEmpty())
        }
    }

    @Test fun editAfterFailureRestoresPromptWithoutResending() {
        open()
        val question = "What is 18 + 24?"
        compose.onNodeWithTag("chat_input_field").performTextInput(question)
        compose.onNodeWithTag("chat_send_button").performClick()
        compose.runOnIdle { state.value = ChatStreamState.Error("Couldn’t connect.") }
        compose.onNodeWithText("Edit question").performClick()
        compose.onNodeWithTag("chat_input_field").assertTextContains(question)
        compose.runOnIdle { assertEquals(listOf(question), sent) }
    }

    @Test fun failedCloudQuestionRestoresOriginalPromptEvenWithoutHistory() {
        open()
        compose.runOnIdle { state.value = ChatStreamState.Error("Cloud write failed.", "Original unsaved question") }
        compose.onNodeWithText("Edit question").performClick()
        compose.onNodeWithTag("chat_input_field").assertTextContains("Original unsaved question")
        compose.runOnIdle { assertTrue(sent.isEmpty()) }
    }

    @Test fun unsavedCloudReplyRemainsVisibleAndBlocksAnotherSendUntilDismissed() {
        open()
        compose.runOnIdle { state.value = ChatStreamState.UnsavedReply(AgentId.MANAGER, "Unsaved synthetic answer") }
        compose.onNodeWithText("Unsaved synthetic answer").assertIsDisplayed()
        compose.onNodeWithTag("chat_input_field").performTextInput("Next question")
        compose.onNodeWithTag("chat_send_button").assertIsNotEnabled()
        compose.onNodeWithText("Dismiss").performClick()
        compose.onNodeWithTag("chat_send_button").assertIsEnabled()
        compose.runOnIdle { assertTrue(sent.isEmpty()) }
    }

    @Test fun diagnosticMessagesDistinguishAttestationFromOfflineAndNeverEchoTokens() {
        val failure = RuntimeException("wrapped", Exception("Firebase App Check token is invalid 403 privateValue"))
        val message = chatFailureMessage(failure)
        assertTrue(message.contains("verify"))
        assertFalse(message.contains("privateValue"))
        assertTrue(chatFailureMessage(java.net.UnknownHostException()).contains("internet"))
        assertTrue(chatFailureMessage(Exception("429")).contains("usage limit"))
        assertEquals(OFFLINE_BUILD_MESSAGE, chatFailureMessage(Exception("Default FirebaseApp is not initialized")))
    }
}
