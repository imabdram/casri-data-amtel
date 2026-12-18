package com.amtel.autorecharge.data.sync

import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity

/**
 * Merges a pulled history event into an existing local row.
 *
 * Synced fields follow latest-edit-wins in the caller. Device-local fields are never part of a
 * sync payload, so they must be preserved instead of being reset by the remote read model:
 * - transaction `customerId`, `ussdCode`, and `rawSms`
 * - unknown-payment `rawSms`
 *
 * A newly pulled row has no local counterpart and keeps the sanitized remote defaults.
 */
internal object SyncRemoteMerge {

    fun transaction(local: TransactionEntity?, remote: TransactionEntity): TransactionEntity =
        if (local == null) {
            remote
        } else {
            remote.copy(
                id = local.id,
                customerId = local.customerId,
                ussdCode = local.ussdCode,
                rawSms = local.rawSms,
                // Once any remote device has written this row, startup recovery must not
                // treat it as local USSD work, even if a later event omits the origin.
                remoteApplied = local.remoteApplied || remote.remoteApplied
            )
        }

    fun unknownPayment(local: UnknownPaymentEntity?, remote: UnknownPaymentEntity): UnknownPaymentEntity =
        if (local == null) {
            remote
        } else {
            remote.copy(
                id = local.id,
                rawSms = local.rawSms
            )
        }
}
