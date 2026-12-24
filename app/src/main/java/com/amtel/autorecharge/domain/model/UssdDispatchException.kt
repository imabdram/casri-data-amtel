package com.amtel.autorecharge.domain.model

/**
 * Why a USSD dispatch did not succeed.
 *
 * [NotSent] means the request definitely did not complete, so retrying cannot recharge twice.
 * [Uncertain] means USSD was issued but its outcome is unknown (it timed out, failed with an
 * unclear code, or returned a prompt); the user must check the Amtel balance before retrying.
 * [CallInterrupted] means a phone call blocked or interrupted the USSD attempt, so the queue
 * should pause until the call ends and retry instead of failing immediately.
 */
sealed class UssdDispatchException(message: String) : Exception(message) {
    class NotSent(message: String) : UssdDispatchException(message)
    class Uncertain(message: String) : UssdDispatchException(message)
    class CallInterrupted(
        message: String,
        val maybeSent: Boolean = false
    ) : UssdDispatchException(message)
}
