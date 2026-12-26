package com.example.data

internal const val OFFLINE_BUILD_MESSAGE =
    "This edition only saves on your device. Install the Google-enabled Personal AI update to use chat."

internal fun chatUnavailableReason(configured: Boolean, allowsOnline: Boolean): String? = when {
    !configured -> OFFLINE_BUILD_MESSAGE
    !allowsOnline -> "Online answers are off. Choose Auto or Fast in Settings to use chat."
    else -> null
}

internal fun chatFailureMessage(error: Throwable): String {
    val details = generateSequence(error) { it.cause }.take(6)
        .joinToString(" ") { "${it.javaClass.simpleName} ${it.message.orEmpty()}" }.lowercase()
    fun has(vararg keys: String) = keys.any { it in details }
    return when {
        has("workspace account changed") -> "Your account changed. Sign in again before sending a message."
        has("app check", "appcheck", "recaptcha", "attestation") ->
            "Google couldn’t verify this app. Check your connection and automatic date and time, then try again."
        has("default firebaseapp", "firebase is not configured") -> OFFLINE_BUILD_MESSAGE
        has("unknownhost", "network", "connectexception", "unresolvedaddress") ->
            "Couldn’t connect. Check your internet and try again."
        has("quota", "429", "resource_exhausted") -> "You’ve reached the AI usage limit. Please try again later."
        has("timeout", "timed out", "deadline") -> "The answer took too long. Try a shorter question."
        has("403", "permission_denied", "api key", "not enabled") ->
            "The AI service denied access. Your tasks and lessons are still available."
        else -> "Couldn’t get an answer this time. Please try again."
    }
}
