package com.amtel.autorecharge.domain.model

enum class TransactionStatus {
    QUEUED,
    SENDING,
    SENT,
    CONFIRMED,
    FAILED,
    /** USSD was issued but the outcome is unknown (call, timeout or interrupted session). */
    UNCERTAIN,
    INVALID_AMOUNT,
    MANUAL_REVIEW,
    DISMISSED,
    /** Payment was applied to customer debt; no recharge was sent. */
    DEBT_APPLIED
}
