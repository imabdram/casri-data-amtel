package com.amtel.autorecharge.data.local.model

import androidx.room.ColumnInfo

/** Counts per friendly transaction filter, used for the filter segment badges. */
data class TransactionStatusCounts(
    @ColumnInfo(name = "allCount") val all: Int = 0,
    @ColumnInfo(name = "confirmedCount") val confirmed: Int = 0,
    @ColumnInfo(name = "pendingCount") val pending: Int = 0,
    @ColumnInfo(name = "failedCount") val failed: Int = 0
)
