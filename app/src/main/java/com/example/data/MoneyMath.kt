package com.example.data

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * High-precision decimal arithmetic core for financial calculations (loan amortization,
 * KKDF/BSMV tax breakdowns, stock split/cost-basis replay, and currency conversions).
 *
 * Uses [MathContext.DECIMAL128] (34 significant digits) with [RoundingMode.HALF_UP]
 * to eliminate cumulative binary floating-point drift across 360-month schedules and
 * fractional share histories.
 */
object MoneyMath {

    val MC: MathContext = MathContext.DECIMAL128
    val ZERO: BigDecimal = BigDecimal.ZERO
    val ONE: BigDecimal = BigDecimal.ONE
    val HUNDRED: BigDecimal = BigDecimal("100")
    val THIRTY: BigDecimal = BigDecimal("30")
    val SHARE_EPSILON_BD: BigDecimal = BigDecimal("0.00000001")
    val AMOUNT_EPSILON_BD: BigDecimal = BigDecimal("0.000001")
    val HALF_CENT: BigDecimal = BigDecimal("0.005")

    fun bd(value: Double): BigDecimal {
        if (!value.isFinite()) return ZERO
        return BigDecimal.valueOf(value)
    }

    fun bd(value: Int): BigDecimal = BigDecimal.valueOf(value.toLong())

    fun bd(value: Long): BigDecimal = BigDecimal.valueOf(value)

    fun bd(value: String): BigDecimal = BigDecimal(value)

    fun nonNegative(value: Double): BigDecimal = bd(value).max(ZERO)

    fun add(a: BigDecimal, b: BigDecimal): BigDecimal = a.add(b, MC)

    fun sub(a: BigDecimal, b: BigDecimal): BigDecimal = a.subtract(b, MC)

    fun mul(a: BigDecimal, b: BigDecimal): BigDecimal = a.multiply(b, MC)

    fun div(numerator: BigDecimal, denominator: BigDecimal): BigDecimal {
        if (denominator.compareTo(ZERO) == 0) return ZERO
        return numerator.divide(denominator, MC)
    }

    fun safeDiv(
        numerator: BigDecimal,
        denominator: BigDecimal,
        epsilon: BigDecimal = AMOUNT_EPSILON_BD,
    ): BigDecimal {
        if (denominator.abs() <= epsilon) return ZERO
        return numerator.divide(denominator, MC)
    }

    fun percent(numerator: BigDecimal, denominator: BigDecimal): BigDecimal {
        if (denominator.abs() <= AMOUNT_EPSILON_BD) return ZERO
        return mul(div(numerator, denominator), HUNDRED)
    }

    fun roundScale(value: BigDecimal, scale: Int): BigDecimal =
        value.setScale(scale, RoundingMode.HALF_UP)

    fun round2(value: BigDecimal): BigDecimal = roundScale(value, 2)

    fun round2Double(value: BigDecimal): Double = round2(value).toDouble()

    fun round2Double(value: Double): Double = round2(bd(value)).toDouble()

    fun round4Double(value: BigDecimal): Double = roundScale(value, 4).toDouble()

    /**
     * Exact integer exponentiation using [MathContext.DECIMAL128].
     */
    fun powInt(base: BigDecimal, exponent: Int): BigDecimal {
        if (exponent == 0) return ONE
        if (exponent < 0) {
            return div(ONE, base.pow(-exponent, MC))
        }
        return base.pow(exponent, MC)
    }

    /**
     * Standard fixed-rate annuity payment: P * (r * (1 + r)^n) / ((1 + r)^n - 1).
     */
    fun annuityPayment(principal: BigDecimal, periodicRate: BigDecimal, periods: Int): BigDecimal {
        if (principal <= ZERO || periods <= 0) return ZERO
        if (periodicRate <= BigDecimal("0.0000000001")) {
            return div(principal, bd(periods))
        }
        val factor = powInt(add(ONE, periodicRate), periods)
        val denominator = sub(factor, ONE)
        if (denominator <= ZERO) return mul(principal, periodicRate)
        return div(mul(principal, mul(periodicRate, factor)), denominator)
    }

    /**
     * Present value (principal) given periodic payment, effective periodic rate, and term count:
     * PMT * ((1 + r)^n - 1) / (r * (1 + r)^n).
     */
    fun presentValueFromAnnuity(payment: BigDecimal, periodicRate: BigDecimal, periods: Int): BigDecimal {
        if (payment <= ZERO || periods <= 0) return ZERO
        if (periodicRate <= BigDecimal("0.0000000001")) {
            return mul(payment, bd(periods))
        }
        val factor = powInt(add(ONE, periodicRate), periods)
        val numerator = mul(payment, sub(factor, ONE))
        val denominator = mul(periodicRate, factor)
        return safeDiv(numerator, denominator)
    }

    fun clamp(value: BigDecimal, minVal: BigDecimal, maxVal: BigDecimal): BigDecimal =
        value.max(minVal).min(maxVal)
}
