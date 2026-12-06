package lv.annajansone.drossdarijums.data

import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

enum class TransactionStatus {
    PROTECTED,
    SHIPPED,
    COMPLETED,
}

enum class DemoUser(val displayName: String) {
    ANNA("Anna"),
    JANIS("Jānis"),
}

data class Transaction(
    val id: String = "DD-${UUID.randomUUID().toString().take(6).uppercase()}",
    val item: String,
    val buyer: DemoUser,
    val seller: DemoUser,
    val itemAmount: BigDecimal,
    val commissionFee: BigDecimal,
    val buyerTotal: BigDecimal,
    val sellerReceives: BigDecimal,
    val createdAt: LocalDate = LocalDate.now(),
    val status: TransactionStatus = TransactionStatus.PROTECTED,
)

