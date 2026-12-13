package com.amtel.autorecharge.domain.parser

import com.amtel.autorecharge.domain.model.ParsedSms
import javax.inject.Singleton

@Singleton
class SmsParserRegistry(
    private val parsers: List<SmsParser>
) {

    /** Parse by matching parser.senderIds against the SMS sender (legacy/default path). */
    fun parse(sender: String, body: String): ParsedSms? {
        return parsers.firstOrNull { it.canParse(sender) }?.parse(sender, body)
    }

    /**
     * Parse using a specific provider's parser. Used when the trusted-sender gate
     * already mapped the sender to a provider via Settings-configured IDs.
     */
    fun parseByProvider(provider: String, sender: String, body: String): ParsedSms? {
        return parsers.firstOrNull { it.provider == provider }?.parse(sender, body)
    }
}
