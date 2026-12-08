package com.yupay.app.core.utils

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

sealed interface MoneyError {
    data object Empty : MoneyError
    data object InvalidFormat : MoneyError
    data object Negative : MoneyError
    data object TooManyDecimals : MoneyError
    data object ExceedsMaximum : MoneyError
}

sealed interface MoneyValidationResult {
    data class Valid(val amount: BigDecimal) : MoneyValidationResult
    data class Invalid(val error: MoneyError) : MoneyValidationResult
}

/**
 * Exact PEN (S/) monetary parsing, validation, summation, and formatting utilities.
 *
 * Rules aligned with PostgreSQL NUMERIC(12,2) + pg_catalog.scale() <= 2:
 * - Uses [BigDecimal] exclusively (no Float or Double conversions).
 * - Minimum valid amount: 0.00.
 * - Maximum valid amount: 9,999,999,999.99.
 * - Maximum 2 decimal places; inputs with >2 decimal places are rejected even when
 *   trailing digits are zeros (e.g., "10.990", "10.9900", "10.900", "10.000").
 * - No silent rounding; uses [RoundingMode.UNNECESSARY].
 */
object MoneyUtils {
    const val CURRENCY_SYMBOL: String = "S/"
    const val MONETARY_SCALE: Int = 2

    val MIN_AMOUNT: BigDecimal = BigDecimal("0.00")
    val MAX_AMOUNT: BigDecimal = BigDecimal("9999999999.99")

    private val STRICT_INPUT_REGEX = Regex("""^\d{1,10}(\.\d{1,2})?$""")
    private val GENERIC_NUMERIC_REGEX = Regex("""^[+-]?\d+(\.\d+)?$""")

    fun parse(rawInput: String): MoneyValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return MoneyValidationResult.Invalid(MoneyError.Empty)
        }

        if (trimmed.startsWith("-")) {
            return if (GENERIC_NUMERIC_REGEX.matches(trimmed)) {
                MoneyValidationResult.Invalid(MoneyError.Negative)
            } else {
                MoneyValidationResult.Invalid(MoneyError.InvalidFormat)
            }
        }

        if (trimmed.startsWith("+")) {
            return MoneyValidationResult.Invalid(MoneyError.InvalidFormat)
        }

        val dotIndex = trimmed.indexOf('.')
        if (dotIndex >= 0) {
            val fractionalPart = trimmed.substring(dotIndex + 1)
            if (fractionalPart.isEmpty() || !fractionalPart.all { it.isDigit() }) {
                return MoneyValidationResult.Invalid(MoneyError.InvalidFormat)
            }
            val integerPart = trimmed.substring(0, dotIndex)
            if (integerPart.isEmpty() || !integerPart.all { it.isDigit() }) {
                return MoneyValidationResult.Invalid(MoneyError.InvalidFormat)
            }
            if (fractionalPart.length > MONETARY_SCALE) {
                return MoneyValidationResult.Invalid(MoneyError.TooManyDecimals)
            }
        } else if (!trimmed.all { it.isDigit() }) {
            return MoneyValidationResult.Invalid(MoneyError.InvalidFormat)
        }

        val parsed = try {
            BigDecimal(trimmed)
        } catch (_: NumberFormatException) {
            return MoneyValidationResult.Invalid(MoneyError.InvalidFormat)
        }

        if (parsed.compareTo(MAX_AMOUNT) > 0) {
            return MoneyValidationResult.Invalid(MoneyError.ExceedsMaximum)
        }

        if (!STRICT_INPUT_REGEX.matches(trimmed)) {
            return MoneyValidationResult.Invalid(MoneyError.InvalidFormat)
        }

        return validate(parsed)
    }

    fun validate(amount: BigDecimal): MoneyValidationResult {
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            return MoneyValidationResult.Invalid(MoneyError.Negative)
        }
        if (amount.scale() > MONETARY_SCALE) {
            return MoneyValidationResult.Invalid(MoneyError.TooManyDecimals)
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            return MoneyValidationResult.Invalid(MoneyError.ExceedsMaximum)
        }
        val normalized = try {
            amount.setScale(MONETARY_SCALE, RoundingMode.UNNECESSARY)
        } catch (_: ArithmeticException) {
            return MoneyValidationResult.Invalid(MoneyError.TooManyDecimals)
        }
        return MoneyValidationResult.Valid(normalized)
    }

    fun sum(amounts: Iterable<BigDecimal>): MoneyValidationResult {
        var total = MIN_AMOUNT
        for (amount in amounts) {
            when (val validated = validate(amount)) {
                is MoneyValidationResult.Invalid -> return validated
                is MoneyValidationResult.Valid -> {
                    total = total.add(validated.amount)
                    if (total.compareTo(MAX_AMOUNT) > 0) {
                        return MoneyValidationResult.Invalid(MoneyError.ExceedsMaximum)
                    }
                }
            }
        }
        return MoneyValidationResult.Valid(total.setScale(MONETARY_SCALE, RoundingMode.UNNECESSARY))
    }

    fun formatPen(amount: BigDecimal): String {
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            decimalSeparator = '.'
            groupingSeparator = ','
        }
        val formatter = DecimalFormat("#,##0.00", symbols).apply {
            roundingMode = RoundingMode.UNNECESSARY
        }
        val normalized = amount.setScale(MONETARY_SCALE, RoundingMode.UNNECESSARY)
        return "$CURRENCY_SYMBOL ${formatter.format(normalized)}"
    }
}
