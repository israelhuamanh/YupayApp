package com.yupay.app.core.utils

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyUtilsTest {

    @Test
    fun `parse accepts valid integers and up to 2 decimals`() {
        val validCases = listOf(
            "0" to BigDecimal("0.00"),
            "0.00" to BigDecimal("0.00"),
            "10" to BigDecimal("10.00"),
            "10.5" to BigDecimal("10.50"),
            "10.50" to BigDecimal("10.50"),
            "10.99" to BigDecimal("10.99"),
            "  10.99  " to BigDecimal("10.99"),
            "9999999999.99" to BigDecimal("9999999999.99"),
        )

        validCases.forEach { (input, expected) ->
            val result = MoneyUtils.parse(input)
            assertTrue("Expected valid for '$input', got $result", result is MoneyValidationResult.Valid)
            assertEquals(expected, (result as MoneyValidationResult.Valid).amount)
        }
    }

    @Test
    fun `parse rejects more than two decimal places including trailing zeros`() {
        val tooManyDecimals = listOf("10.999", "10.990", "10.9900", "10.900", "10.000", "0.000")
        tooManyDecimals.forEach { input ->
            val result = MoneyUtils.parse(input)
            assertEquals(
                "Expected TooManyDecimals for '$input'",
                MoneyValidationResult.Invalid(MoneyError.TooManyDecimals),
                result,
            )
        }
    }

    @Test
    fun `parse rejects negative values`() {
        val negatives = listOf("-0.01", "-5.00", "-1")
        negatives.forEach { input ->
            assertEquals(
                "Expected Negative for '$input'",
                MoneyValidationResult.Invalid(MoneyError.Negative),
                MoneyUtils.parse(input),
            )
        }
    }

    @Test
    fun `parse rejects empty, special non-finite, and malformed strings`() {
        assertEquals(MoneyValidationResult.Invalid(MoneyError.Empty), MoneyUtils.parse(""))
        assertEquals(MoneyValidationResult.Invalid(MoneyError.Empty), MoneyUtils.parse("   "))

        val invalidFormats = listOf("NaN", "Infinity", "-Infinity", "abc", "10.", ".50", "+10.00", "10,50")
        invalidFormats.forEach { input ->
            assertEquals(
                "Expected InvalidFormat for '$input'",
                MoneyValidationResult.Invalid(MoneyError.InvalidFormat),
                MoneyUtils.parse(input),
            )
        }
    }

    @Test
    fun `parse rejects values exceeding NUMERIC(12,2) maximum`() {
        val overflowValues = listOf("10000000000", "10000000000.00", "99999999999.99")
        overflowValues.forEach { input ->
            assertEquals(
                "Expected ExceedsMaximum for '$input'",
                MoneyValidationResult.Invalid(MoneyError.ExceedsMaximum),
                MoneyUtils.parse(input),
            )
        }
    }

    @Test
    fun `validate rejects BigDecimal with scale greater than 2 even with trailing zeros`() {
        assertEquals(
            MoneyValidationResult.Invalid(MoneyError.TooManyDecimals),
            MoneyUtils.validate(BigDecimal("10.990")),
        )
        assertEquals(
            MoneyValidationResult.Invalid(MoneyError.TooManyDecimals),
            MoneyUtils.validate(BigDecimal("10.000")),
        )
    }

    @Test
    fun `sum calculates exact BigDecimal total and rejects overflow`() {
        val sumResult = MoneyUtils.sum(
            listOf(
                BigDecimal("0.10"),
                BigDecimal("0.20"),
                BigDecimal("12.35"),
            ),
        )
        assertEquals(MoneyValidationResult.Valid(BigDecimal("12.65")), sumResult)

        val overflowSum = MoneyUtils.sum(
            listOf(
                BigDecimal("6000000000.00"),
                BigDecimal("6000000000.00"),
            ),
        )
        assertEquals(MoneyValidationResult.Invalid(MoneyError.ExceedsMaximum), overflowSum)
    }

    @Test
    fun `formatPen formats amounts with PEN symbol and two decimals`() {
        assertEquals("S/ 0.00", MoneyUtils.formatPen(BigDecimal("0")))
        assertEquals("S/ 10.50", MoneyUtils.formatPen(BigDecimal("10.5")))
        assertEquals("S/ 1,250.99", MoneyUtils.formatPen(BigDecimal("1250.99")))
    }
}
