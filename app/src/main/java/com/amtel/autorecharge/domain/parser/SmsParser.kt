package com.amtel.autorecharge.domain.parser

import com.amtel.autorecharge.domain.model.ParsedSms

interface SmsParser {
    val provider: String
    val senderIds: List<String>
    fun canParse(sender: String): Boolean
    fun parse(sender: String, body: String): ParsedSms?
}
