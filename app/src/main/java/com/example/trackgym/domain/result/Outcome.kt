package com.example.trackgym.domain.result

/**
 * Expected success/failure for domain use cases. Do not use exceptions for normal control flow.
 */
sealed class Outcome<out T> {
    data class Success<T>(
        val value: T,
    ) : Outcome<T>()

    data class Failure(
        val reason: FailureReason,
    ) : Outcome<Nothing>()
}

sealed class FailureReason {
    data class Message(
        val text: String,
    ) : FailureReason()

    data object NotFound : FailureReason()

    data object Conflict : FailureReason()

    data object InvalidInput : FailureReason()
}
