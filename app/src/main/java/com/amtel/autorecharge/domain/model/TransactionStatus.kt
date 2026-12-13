package com.amtel.autorecharge.domain.model

enum class TransactionStatus {
    QUEUED,
    SENDING,
    SENT,
    CONFIRMED,
    FAILED,
    INVALID_AMOUNT,
    DISMISSED
}
