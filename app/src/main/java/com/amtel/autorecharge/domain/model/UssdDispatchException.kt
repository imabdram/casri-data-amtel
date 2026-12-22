package com.amtel.autorecharge.domain.model

/**
 * Why a USSD dispatch did not succeed.
 *
 * [NotSent] means the request definitely did not complete, so retrying cannot recharge twice.
 * [Uncertain] means USSD was issued but its outcome is unknown (a call interrupted it, it
 * timed out, or it returned a prompt); the user must check the Amtel balance before retrying.
 */
sealed class UssdDispatchException(message: String) : Exception(message) {
    class NotSent(message: String) : UssdDispatchException(message)
    class Uncertain(message: String) : UssdDispatchException(message)
}
