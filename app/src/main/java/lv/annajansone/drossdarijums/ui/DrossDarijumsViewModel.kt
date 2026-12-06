package lv.annajansone.drossdarijums.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import lv.annajansone.drossdarijums.data.DemoUser
import lv.annajansone.drossdarijums.data.Transaction
import lv.annajansone.drossdarijums.data.TransactionRepository
import lv.annajansone.drossdarijums.data.TransactionStatus
import lv.annajansone.drossdarijums.domain.CommissionCalculator
import lv.annajansone.drossdarijums.domain.TransactionInput
import lv.annajansone.drossdarijums.domain.TransactionQuote
import lv.annajansone.drossdarijums.domain.TransactionValidator

enum class UserRole { BUYER, SELLER }

enum class AppScreen {
    LIST,
    CREATE,
    REVIEW,
    PROCESSING,
    SUCCESS,
    ERROR,
    DETAIL,
    COMPLETION_SUCCESS,
}

data class AppUiState(
    val screen: AppScreen = AppScreen.LIST,
    val currentUser: DemoUser = DemoUser.ANNA,
    val item: String = "",
    val seller: String = DemoUser.JANIS.displayName,
    val amountText: String = "",
    val quote: TransactionQuote? = null,
    val validationError: String? = null,
    val statusMessage: String? = null,
    val transactions: List<Transaction> = emptyList(),
    val selectedTransactionId: String? = null,
    val showCompletionConfirmation: Boolean = false,
) {
    val currentRole: UserRole
        get() = if (currentUser == DemoUser.ANNA) UserRole.BUYER else UserRole.SELLER
}

class DrossDarijumsViewModel : ViewModel() {
    private val repository = TransactionRepository()
    var uiState by mutableStateOf(AppUiState())
        private set

    fun switchUser(user: DemoUser) {
        val buyerOnlyScreen = uiState.screen in setOf(
            AppScreen.CREATE,
            AppScreen.REVIEW,
            AppScreen.PROCESSING,
            AppScreen.SUCCESS,
            AppScreen.ERROR,
        )
        uiState = if (user == DemoUser.JANIS && buyerOnlyScreen) {
            AppUiState(currentUser = user, transactions = visibleTransactions(user))
        } else {
            uiState.copy(
                currentUser = user,
                showCompletionConfirmation = false,
                statusMessage = null,
                transactions = visibleTransactions(user),
            )
        }
    }

    fun startTransaction() {
        if (uiState.currentRole != UserRole.BUYER) {
            uiState = uiState.copy(statusMessage = "Darījumu var izveidot tikai pircējs.")
            return
        }
        uiState = AppUiState(
            screen = AppScreen.CREATE,
            currentUser = uiState.currentUser,
            transactions = visibleTransactions(uiState.currentUser),
        )
    }

    fun updateItem(value: String) {
        uiState = uiState.copy(item = value, validationError = null, quote = null)
    }

    fun updateAmount(value: String) {
        uiState = uiState.copy(amountText = value, validationError = null, quote = null)
    }

    fun review() {
        if (uiState.currentRole != UserRole.BUYER) return
        val result = TransactionValidator.validate(
            TransactionInput(uiState.item, uiState.seller, uiState.amountText),
        )
        uiState = if (result.isValid) {
            val quote = CommissionCalculator.calculate(requireNotNull(result.amount))
            uiState.copy(
                screen = AppScreen.REVIEW,
                amountText = quote.itemAmount.toPlainString(),
                quote = quote,
                validationError = null,
            )
        } else {
            uiState.copy(validationError = result.error)
        }
    }

    fun processPayment(simulateError: Boolean = false) {
        if (uiState.currentRole != UserRole.BUYER || uiState.quote == null) return
        uiState = uiState.copy(screen = if (simulateError) AppScreen.ERROR else AppScreen.PROCESSING)
    }

    fun returnToReview() {
        uiState = uiState.copy(screen = AppScreen.REVIEW)
    }

    fun completePayment() {
        if (uiState.currentRole != UserRole.BUYER) return
        val quote = uiState.quote ?: return
        repository.add(
            Transaction(
                item = uiState.item,
                buyer = DemoUser.ANNA,
                seller = DemoUser.JANIS,
                itemAmount = quote.itemAmount,
                commissionFee = quote.commissionFee,
                buyerTotal = quote.buyerTotal,
                sellerReceives = quote.sellerReceives,
            ),
        )
        uiState = uiState.copy(
            screen = AppScreen.SUCCESS,
            transactions = visibleTransactions(uiState.currentUser),
        )
    }

    fun backToList() {
        uiState = AppUiState(
            currentUser = uiState.currentUser,
            transactions = visibleTransactions(uiState.currentUser),
        )
    }

    fun openTransaction(id: String) {
        if (visibleTransactions(uiState.currentUser).none { it.id == id }) return
        uiState = uiState.copy(
            screen = AppScreen.DETAIL,
            selectedTransactionId = id,
            showCompletionConfirmation = false,
            statusMessage = null,
            transactions = visibleTransactions(uiState.currentUser),
        )
    }

    fun markSelectedAsShipped() {
        val transaction = selectedTransaction() ?: return
        if (uiState.currentUser != transaction.seller) {
            uiState = uiState.copy(statusMessage = "Tikai pārdevējs var atzīmēt preci kā nosūtītu.")
            return
        }
        if (transaction.status != TransactionStatus.PROTECTED) {
            uiState = uiState.copy(statusMessage = "Šo statusa pāreju vairs nevar veikt.")
            return
        }
        val shipped = repository.markShipped(transaction.id) ?: return
        uiState = uiState.copy(
            selectedTransactionId = shipped.id,
            statusMessage = "Prece atzīmēta kā nosūtīta.",
            transactions = visibleTransactions(uiState.currentUser),
        )
    }

    fun requestCompletion() {
        val transaction = selectedTransaction() ?: return
        when {
            uiState.currentUser != transaction.buyer -> {
                uiState = uiState.copy(statusMessage = "Tikai pircējs var apstiprināt preces saņemšanu.")
            }
            transaction.status != TransactionStatus.SHIPPED -> {
                uiState = uiState.copy(statusMessage = "Vispirms pārdevējam jāatzīmē prece kā nosūtīta.")
            }
            else -> uiState = uiState.copy(showCompletionConfirmation = true, statusMessage = null)
        }
    }

    fun dismissCompletion() {
        uiState = uiState.copy(showCompletionConfirmation = false)
    }

    fun completeSelectedTransaction() {
        val transaction = selectedTransaction() ?: return
        if (uiState.currentUser != transaction.buyer || transaction.status != TransactionStatus.SHIPPED) {
            dismissCompletion()
            return
        }
        val completed = repository.complete(transaction.id) ?: return
        uiState = uiState.copy(
            screen = AppScreen.COMPLETION_SUCCESS,
            selectedTransactionId = completed.id,
            showCompletionConfirmation = false,
            statusMessage = null,
            transactions = visibleTransactions(uiState.currentUser),
        )
    }

    fun selectedTransaction(): Transaction? {
        val transaction = uiState.selectedTransactionId?.let(repository::find) ?: return null
        return transaction.takeIf {
            it.buyer == uiState.currentUser || it.seller == uiState.currentUser
        }
    }

    private fun visibleTransactions(user: DemoUser): List<Transaction> = when (user) {
        DemoUser.ANNA -> repository.purchasesFor(user)
        DemoUser.JANIS -> repository.salesFor(user)
    }
}
