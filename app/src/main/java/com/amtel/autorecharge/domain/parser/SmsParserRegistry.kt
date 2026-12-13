package com.amtel.autorecharge.domain.parser

import com.amtel.autorecharge.domain.model.ParsedSms

import javax.inject.Singleton

@Singleton
class SmsParserRegistry(
    private val parsers: List<SmsParser>
) {
    fun parse(sender: String, body: String): ParsedSms? {
        return parsers.firstOrNull { it.canParse(sender) }?.parse(sender, body)
    }
}
