package com.amtel.autorecharge.domain.csv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvParserTest {

    private fun rows(text: String): List<CsvParser.Row> {
        val result = CsvParser.parse(text)
        assertTrue("Expected a successful parse, got $result", result is CsvParser.ParseResult.Success)
        return (result as CsvParser.ParseResult.Success).rows
    }

    private fun failure(text: String): CsvParser.ParseResult.Failure {
        val result = CsvParser.parse(text)
        assertTrue("Expected a parse failure, got $result", result is CsvParser.ParseResult.Failure)
        return result as CsvParser.ParseResult.Failure
    }

    @Test
    fun parsesHeaderAndRowsWithLineNumbers() {
        val parsed = rows("name,plan\nAmina,BULAAL\nYusuf,TANAAD_ZONE_1")

        assertEquals(3, parsed.size)
        assertEquals(listOf("name", "plan"), parsed[0].values)
        assertEquals(1, parsed[0].lineNumber)
        assertEquals(listOf("Amina", "BULAAL"), parsed[1].values)
        assertEquals(2, parsed[1].lineNumber)
        assertEquals(listOf("Yusuf", "TANAAD_ZONE_1"), parsed[2].values)
        assertEquals(3, parsed[2].lineNumber)
    }

    @Test
    fun keepsCommasInsideQuotedValues() {
        val parsed = rows("name,note\n\"Amina, Yusuf\",hello")

        assertEquals(listOf("Amina, Yusuf", "hello"), parsed[1].values)
    }

    @Test
    fun unescapesDoubledQuotes() {
        val parsed = rows("name\n\"A \"\"quoted\"\" name\"")

        assertEquals(listOf("A \"quoted\" name"), parsed[1].values)
    }

    @Test
    fun supportsQuotedMultilineValues() {
        val parsed = rows("name,note\n\"Amina\",\"first\nsecond\"")

        assertEquals(listOf("Amina", "first\nsecond"), parsed[1].values)
        assertEquals(2, parsed[1].lineNumber)
    }

    @Test
    fun handlesCrlfLineEndings() {
        val parsed = rows("name,plan\r\nAmina,BULAAL\r\n")

        assertEquals(2, parsed.size)
        assertEquals(listOf("Amina", "BULAAL"), parsed[1].values)
    }

    @Test
    fun stripsUtf8Bom() {
        val parsed = rows("\uFEFFname,plan\nAmina,BULAAL")

        assertEquals("name", parsed[0].values[0])
    }

    @Test
    fun ignoresBlankLines() {
        val parsed = rows("name\n\nAmina\n\n")

        assertEquals(2, parsed.size)
        assertEquals(listOf("Amina"), parsed[1].values)
    }

    @Test
    fun emptyInputHasNoRows() {
        assertTrue(rows("").isEmpty())
        assertTrue(rows("   \n  ").isEmpty())
    }

    @Test
    fun preservesTrailingEmptyField() {
        val parsed = rows("name,second\nAmina,")

        assertEquals(listOf("Amina", ""), parsed[1].values)
    }

    @Test
    fun unterminatedQuoteFails() {
        val error = failure("name\n\"Amina")

        assertEquals(2, error.line)
    }

    @Test
    fun textAfterClosingQuoteFails() {
        failure("name\n\"Amina\"Yusuf")
    }

    @Test
    fun quoteInsideUnquotedFieldFails() {
        failure("name\nAmi\"na")
    }
}
