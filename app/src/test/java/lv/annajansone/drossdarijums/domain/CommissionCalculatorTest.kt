package lv.annajansone.drossdarijums.domain

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class CommissionCalculatorTest {
    @Test
    fun `deducts three percent commission from seller payout`() {
        val quote = CommissionCalculator.calculate(BigDecimal("100.00"))

        assertEquals(BigDecimal("100.00"), quote.itemAmount)
        assertEquals(BigDecimal("3.00"), quote.commissionFee)
        assertEquals(BigDecimal("100.00"), quote.buyerTotal)
        assertEquals(BigDecimal("97.00"), quote.sellerReceives)
    }

    @Test
    fun `rounds commission to cents using standard rounding`() {
        val quote = CommissionCalculator.calculate(BigDecimal("18.60"))

        assertEquals(BigDecimal("0.56"), quote.commissionFee)
        assertEquals(BigDecimal("18.60"), quote.buyerTotal)
        assertEquals(BigDecimal("18.04"), quote.sellerReceives)
    }
}
