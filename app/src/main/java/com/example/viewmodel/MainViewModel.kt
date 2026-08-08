package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.VaddiRepository
import com.example.model.Borrower
import com.example.model.Loan
import com.example.model.Payment
import com.example.model.RecentActivity
import com.example.util.Calculations
import com.example.util.LocalNotifier
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

data class DashboardSummary(
    val totalBorrowers: Int = 0,
    val activeLoans: Int = 0,
    val outstandingAmount: Double = 0.0,
    val totalPrincipal: Double = 0.0,
    val totalInterestEarned: Double = 0.0,
    val totalCollections: Double = 0.0,
    val clearedLoans: Int = 0
)

data class CollectionSummary(
    val today: Double = 0.0,
    val weekly: Double = 0.0,
    val monthly: Double = 0.0,
    val yearly: Double = 0.0
)

data class DailyReport(
    val date: String = "",
    val loansAddedCount: Int = 0,
    val collectionsReceived: Double = 0.0,
    val interestCollected: Double = 0.0,
    val principalCollected: Double = 0.0
)

data class MonthlyReport(
    val monthYear: String = "",
    val totalCollections: Double = 0.0,
    val activeLoansCount: Int = 0,
    val clearedLoansCount: Int = 0,
    val outstandingBalance: Double = 0.0
)

data class YearlyReport(
    val yearStr: String = "",
    val totalLoansIssued: Int = 0,
    val totalPrincipalIssued: Double = 0.0,
    val totalInterestCollected: Double = 0.0,
    val totalPrincipalCollected: Double = 0.0,
    val totalCollections: Double = 0.0,
    val activeLoansCount: Int = 0,
    val clearedLoansCount: Int = 0,
    val activeBalances: Double = 0.0
)

data class CustomRangeReport(
    val fromDateMs: Long = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30),
    val toDateMs: Long = System.currentTimeMillis(),
    val totalLoansCreated: Int = 0,
    val totalPrincipalCreated: Double = 0.0,
    val totalPaymentsReceived: Double = 0.0,
    val totalInterestEarned: Double = 0.0,
    val totalPrincipalCollected: Double = 0.0,
    val clearedLoansCount: Int = 0
)

data class IpWriteOffReport(
    val totalInsolventLoans: Int = 0,
    val totalInsolventPrincipal: Double = 0.0,
    val totalInsolventAccruedInterest: Double = 0.0,
    val totalInsolventOutstanding: Double = 0.0,
    val insolventLoansDetail: List<InsolventLoanDetail> = emptyList()
)

data class InsolventLoanDetail(
    val loanId: String = "",
    val borrowerName: String = "",
    val principal: Double = 0.0,
    val accruedInterest: Double = 0.0,
    val outstandingBalance: Double = 0.0,
    val justificationRemark: String = ""
)

class MainViewModel(
    application: Application,
    private val repository: VaddiRepository
) : AndroidViewModel(application) {

    // --- Core Data Flows ---
    private val networkObserver = com.example.util.NetworkObserver(application)
    val isOnline: StateFlow<Boolean> = networkObserver.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), networkObserver.isCurrentlyConnected())

    fun isCurrentlyOnline(): Boolean = networkObserver.isCurrentlyConnected()

    private fun checkNetworkAndExecute(block: suspend () -> Unit) {
        if (!networkObserver.isCurrentlyConnected()) {
            showToast("Internet connection required to perform this action.")
            return
        }
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                showToast("Operation failed: ${e.localizedMessage}")
            }
        }
    }

    val borrowers = repository.getBorrowers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val loans = repository.getLoans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payments = repository.getPayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentActivities = repository.getRecentActivities()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _toastEvent = MutableSharedFlow<String>()
    val toastEvent = _toastEvent.asSharedFlow()

    fun showToast(message: String) {
        viewModelScope.launch {
            _toastEvent.emit(message)
        }
    }

    // --- Search & Filters State ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _statusFilter = MutableStateFlow("ALL") // ALL, ACTIVE, CLOSED, OVERDUE, HIGH_VALUE
    val statusFilter: StateFlow<String> = _statusFilter

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateStatusFilter(filter: String) {
        _statusFilter.value = filter
    }

    // --- Screen Settings State ---
    private val _isDarkMode = MutableStateFlow(false)
    val isDarkMode: StateFlow<Boolean> = _isDarkMode

    private val _currencyFormat = MutableStateFlow("INR") // INR (₹ Lakh/Crore) or USD ($ Millions)
    val currencyFormat: StateFlow<String> = _currencyFormat

    fun toggleDarkMode() {
        _isDarkMode.value = !_isDarkMode.value
    }

    fun updateCurrencyFormat(format: String) {
        _currencyFormat.value = format
    }

    // --- Dashboard Summary ---
    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        borrowers, loans, payments
    ) { bList, lList, pList ->
        val totalB = bList.size
        val activeL = lList.filter { (it.status.equals("ACTIVE", ignoreCase = true) || it.status.equals("OVERDUE", ignoreCase = true)) && !it.status.equals("INSOLVENT_IP", ignoreCase = true) }
        val clearedL = lList.filter { it.status.equals("CLOSED", ignoreCase = true) || it.status.equals("Closed", ignoreCase = true) }.size

        var totalPrincipal = 0.0
        var outstandingAmount = 0.0
        var totalInterestEarned = 0.0

        for (loan in lList) {
            if (loan.status.equals("INSOLVENT_IP", ignoreCase = true)) continue
            val lPayments = pList.filter { it.loanId == loan.loanId }
            val summary = Calculations.calculateLoanSummary(loan, lPayments)

            totalPrincipal += loan.principal
            if (!loan.status.equals("CLOSED", ignoreCase = true) && !loan.status.equals("Closed", ignoreCase = true)) {
                outstandingAmount += summary.outstandingBalance
            }
            totalInterestEarned += summary.totalAccruedInterest
        }

        val totalCol = pList.filter { p ->
            val loan = lList.find { it.loanId == p.loanId }
            loan?.status != null && !loan.status.equals("INSOLVENT_IP", ignoreCase = true)
        }.sumOf { it.amount }

        DashboardSummary(
            totalBorrowers = totalB,
            activeLoans = activeL.size,
            outstandingAmount = outstandingAmount,
            totalPrincipal = totalPrincipal,
            totalInterestEarned = totalInterestEarned,
            totalCollections = totalCol,
            clearedLoans = clearedL
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

    // --- Collections Summary (Today, Weekly, Monthly, Yearly) ---
    val collectionSummary: StateFlow<CollectionSummary> = combine(payments, loans) { pList, lList ->
        val now = System.currentTimeMillis()
        val oneDay = TimeUnit.DAYS.toMillis(1)
        val oneWeek = TimeUnit.DAYS.toMillis(7)
        val oneMonth = TimeUnit.DAYS.toMillis(30)
        val oneYear = TimeUnit.DAYS.toMillis(365)

        val nonInsolventPayments = pList.filter { p ->
            val loan = lList.find { it.loanId == p.loanId }
            loan?.status != null && !loan.status.equals("INSOLVENT_IP", ignoreCase = true)
        }

        val todayVal = nonInsolventPayments.filter { now - it.paymentDate <= oneDay }.sumOf { it.amount }
        val weekVal = nonInsolventPayments.filter { now - it.paymentDate <= oneWeek }.sumOf { it.amount }
        val monthVal = nonInsolventPayments.filter { now - it.paymentDate <= oneMonth }.sumOf { it.amount }
        val yearVal = nonInsolventPayments.filter { now - it.paymentDate <= oneYear }.sumOf { it.amount }

        CollectionSummary(todayVal, weekVal, monthVal, yearVal)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CollectionSummary())

    // --- Filtered Loans for UI lists ---
    val filteredLoans: StateFlow<List<Loan>> = combine(
        loans, borrowers, searchQuery, statusFilter
    ) { lList, bList, query, filter ->
        lList.filter { loan ->
            val borrower = bList.find { it.borrowerId == loan.borrowerId }
            val borrowerName = borrower?.name ?: ""
            val borrowerMobile = borrower?.mobile ?: ""

            val matchesSearch = borrowerName.contains(query, ignoreCase = true) ||
                    borrowerMobile.contains(query) ||
                    loan.loanId.contains(query, ignoreCase = true)

            val matchesFilter = when (filter) {
                "ACTIVE" -> loan.status == "ACTIVE"
                "CLOSED" -> loan.status == "CLOSED"
                "OVERDUE" -> loan.status == "OVERDUE" || (loan.status == "ACTIVE" && loan.dueDate < System.currentTimeMillis())
                "HIGH_VALUE" -> loan.principal >= 50000.0
                else -> true
            }

            matchesSearch && matchesFilter
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Filtered Borrowers for UI lists ---
    val filteredBorrowers: StateFlow<List<Borrower>> = combine(
        borrowers, searchQuery
    ) { bList, query ->
        if (query.isBlank()) {
            bList
        } else {
            bList.filter {
                it.name.contains(query, ignoreCase = true) ||
                        it.mobile.contains(query) ||
                        it.notes.contains(query, ignoreCase = true)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Reports Generator Flows ---
    val dailyReport: StateFlow<DailyReport> = combine(loans, payments) { lList, pList ->
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val dateStr = dateFormat.format(Date())

        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val loansToday = lList.filter { it.loanDate >= startOfDay && !it.status.equals("INSOLVENT_IP", ignoreCase = true) }.size
        val collectionsToday = pList.filter { p ->
            p.paymentDate >= startOfDay && lList.find { it.loanId == p.loanId }?.status?.equals("INSOLVENT_IP", ignoreCase = true) == false
        }
        val totalCol = collectionsToday.sumOf { it.amount }
        val interestCol = collectionsToday.filter { it.paymentType == "INTEREST" }.sumOf { it.amount }
        val principalCol = collectionsToday.filter { it.paymentType == "PARTIAL_PRINCIPAL" || it.paymentType == "LOAN_CLEARANCE" }.sumOf { it.amount }

        DailyReport(dateStr, loansToday, totalCol, interestCol, principalCol)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DailyReport())

    private fun getClearedDate(loan: Loan, payments: List<Payment>): Long {
        val loanPayments = payments.filter { it.loanId == loan.loanId }
        val clearancePayment = loanPayments.find { it.paymentType == "LOAN_CLEARANCE" || it.paymentType == "FULL_PAYMENT" }
        if (clearancePayment != null) {
            return clearancePayment.paymentDate
        }
        val maxPaymentDate = loanPayments.maxOfOrNull { it.paymentDate }
        if (maxPaymentDate != null) {
            return maxPaymentDate
        }
        return if (loan.dueDate > 0) loan.dueDate else loan.loanDate
    }

    val monthlyReport: StateFlow<MonthlyReport> = combine(loans, payments) { lList, pList ->
        val dateFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        val monthStr = dateFormat.format(Date())

        val startOfMonth = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val collectionsThisMonth = pList.filter { p ->
            p.paymentDate >= startOfMonth && lList.find { it.loanId == p.loanId }?.status?.equals("INSOLVENT_IP", ignoreCase = true) == false
        }.sumOf { it.amount }
        val activeLoans = lList.filter { (it.status.equals("ACTIVE", ignoreCase = true) || it.status.equals("OVERDUE", ignoreCase = true)) && !it.status.equals("INSOLVENT_IP", ignoreCase = true) }
        val clearedLoansThisMonth = lList.filter { (it.status.equals("CLOSED", ignoreCase = true) || it.status.equals("Closed", ignoreCase = true)) && getClearedDate(it, pList) >= startOfMonth }.size

        var outstanding = 0.0
        for (loan in lList) {
            if (loan.status.equals("INSOLVENT_IP", ignoreCase = true)) continue
            val lPayments = pList.filter { it.loanId == loan.loanId }
            val summary = Calculations.calculateLoanSummary(loan, lPayments)
            outstanding += summary.outstandingBalance
        }

        MonthlyReport(monthStr, collectionsThisMonth, activeLoans.size, clearedLoansThisMonth, outstanding)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonthlyReport())

    val yearlyReport: StateFlow<YearlyReport> = combine(loans, payments) { lList, pList ->
        val dateFormat = SimpleDateFormat("yyyy", Locale.getDefault())
        val yearStr = dateFormat.format(Date())

        val startOfYear = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val endOfYear = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_YEAR, Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_YEAR))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        val loansThisYear = lList.filter { it.loanDate >= startOfYear && !it.status.equals("INSOLVENT_IP", ignoreCase = true) }
        val paymentsThisYear = pList.filter { p ->
            p.paymentDate >= startOfYear && lList.find { it.loanId == p.loanId }?.status?.equals("INSOLVENT_IP", ignoreCase = true) == false
        }

        val totalLoansIssued = loansThisYear.size
        val totalPrincipalIssued = loansThisYear.sumOf { it.principal }
        val totalInterestCollected = paymentsThisYear.filter { it.paymentType == "INTEREST" }.sumOf { it.amount }
        val totalPrincipalCollected = paymentsThisYear.filter { it.paymentType == "PARTIAL_PRINCIPAL" || it.paymentType == "LOAN_CLEARANCE" || it.paymentType == "FULL_PAYMENT" }.sumOf { it.amount }
        val totalCollections = paymentsThisYear.sumOf { it.amount }

        val activeLoans = lList.filter { (it.status.equals("ACTIVE", ignoreCase = true) || it.status.equals("OVERDUE", ignoreCase = true)) && !it.status.equals("INSOLVENT_IP", ignoreCase = true) }
        val clearedLoansThisYear = lList.filter { loan ->
            (loan.status.equals("CLOSED", ignoreCase = true) || loan.status.equals("Closed", ignoreCase = true)) &&
                    getClearedDate(loan, pList) in startOfYear..endOfYear
        }.size

        var activeBalances = 0.0
        for (loan in activeLoans) {
            val lPayments = pList.filter { it.loanId == loan.loanId }
            val summary = Calculations.calculateLoanSummary(loan, lPayments)
            activeBalances += summary.outstandingBalance
        }

        YearlyReport(
            yearStr = yearStr,
            totalLoansIssued = totalLoansIssued,
            totalPrincipalIssued = totalPrincipalIssued,
            totalInterestCollected = totalInterestCollected,
            totalPrincipalCollected = totalPrincipalCollected,
            totalCollections = totalCollections,
            activeLoansCount = activeLoans.size,
            clearedLoansCount = clearedLoansThisYear,
            activeBalances = activeBalances
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), YearlyReport())

    private val _customFromDate = MutableStateFlow(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30))
    val customFromDate: StateFlow<Long> = _customFromDate

    private val _customToDate = MutableStateFlow(System.currentTimeMillis())
    val customToDate: StateFlow<Long> = _customToDate

    fun setCustomRange(fromMs: Long, toMs: Long) {
        _customFromDate.value = fromMs
        _customToDate.value = toMs
    }

    val customRangeReport: StateFlow<CustomRangeReport> = combine(
        loans, payments, _customFromDate, _customToDate
    ) { lList, pList, fromMs, toMs ->
        val endOfToDay = Calendar.getInstance().apply {
            timeInMillis = toMs
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        val loansInRange = lList.filter { it.loanDate in fromMs..endOfToDay && !it.status.equals("INSOLVENT_IP", ignoreCase = true) }
        val paymentsInRange = pList.filter { p ->
            p.paymentDate in fromMs..endOfToDay && lList.find { it.loanId == p.loanId }?.status?.equals("INSOLVENT_IP", ignoreCase = true) == false
        }

        val totalLoansCreated = loansInRange.size
        val totalPrincipalCreated = loansInRange.sumOf { it.principal }
        val totalPaymentsReceived = paymentsInRange.sumOf { it.amount }
        val totalInterestEarned = paymentsInRange.filter { it.paymentType == "INTEREST" }.sumOf { it.amount }
        val totalPrincipalCollected = paymentsInRange.filter { it.paymentType == "PARTIAL_PRINCIPAL" || it.paymentType == "LOAN_CLEARANCE" || it.paymentType == "FULL_PAYMENT" }.sumOf { it.amount }
        val clearedLoansCount = lList.filter { loan ->
            (loan.status.equals("CLOSED", ignoreCase = true) || loan.status.equals("Closed", ignoreCase = true)) &&
                    getClearedDate(loan, pList) in fromMs..endOfToDay
        }.size

        CustomRangeReport(
            fromDateMs = fromMs,
            toDateMs = toMs,
            totalLoansCreated = totalLoansCreated,
            totalPrincipalCreated = totalPrincipalCreated,
            totalPaymentsReceived = totalPaymentsReceived,
            totalInterestEarned = totalInterestEarned,
            totalPrincipalCollected = totalPrincipalCollected,
            clearedLoansCount = clearedLoansCount
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CustomRangeReport())

    val ipWriteOffReport: StateFlow<IpWriteOffReport> = combine(
        loans, borrowers, payments
    ) { lList, bList, pList ->
        val insolventLoans = lList.filter { it.status.equals("INSOLVENT_IP", ignoreCase = true) }

        val details = insolventLoans.map { loan ->
            val borrower = bList.find { it.borrowerId == loan.borrowerId }
            val borrowerName = borrower?.name ?: "Unknown"

            val lPayments = pList.filter { it.loanId == loan.loanId }
            val accruedInterest = Calculations.calculateAccruedInterest(loan, lPayments)
            val totalPaid = lPayments.sumOf { it.amount }
            val outstandingBalance = (loan.principal + accruedInterest - totalPaid).coerceAtLeast(0.0)

            InsolventLoanDetail(
                loanId = loan.loanId,
                borrowerName = borrowerName,
                principal = loan.principal,
                accruedInterest = accruedInterest,
                outstandingBalance = outstandingBalance,
                justificationRemark = loan.notes
            )
        }

        IpWriteOffReport(
            totalInsolventLoans = details.size,
            totalInsolventPrincipal = details.sumOf { it.principal },
            totalInsolventAccruedInterest = details.sumOf { it.accruedInterest },
            totalInsolventOutstanding = details.sumOf { it.outstandingBalance },
            insolventLoansDetail = details
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), IpWriteOffReport())

    init {
        // Automatically check if notifications are needed on ViewModel initialization
        viewModelScope.launch {
            borrowers.collect { bList ->
                loans.collect { lList ->
                    if (bList.isNotEmpty() && lList.isNotEmpty()) {
                        LocalNotifier.checkAndNotifyOverdueLoans(getApplication(), lList, bList)
                    }
                }
            }
        }
    }

    // --- Action Methods (CRUD) ---

    fun insertBorrower(borrower: Borrower) {
        checkNetworkAndExecute {
            repository.addBorrower(borrower)
            showToast("Record successfully updated in safe remote cache.")
        }
    }

    fun removeBorrower(borrowerId: String, name: String) {
        checkNetworkAndExecute {
            repository.deleteBorrower(borrowerId, name)
            showToast("Record successfully updated in safe remote cache.")
        }
    }

    fun insertLoan(loan: Loan) {
        checkNetworkAndExecute {
            repository.addLoan(loan)
            showToast("Record successfully updated in safe remote cache.")
        }
    }

    fun removeLoan(loanId: String) {
        checkNetworkAndExecute {
            repository.deleteLoan(loanId)
            showToast("Record successfully updated in safe remote cache.")
        }
    }

    fun insertPayment(payment: Payment) {
        checkNetworkAndExecute {
            repository.addPayment(payment)
            // Check if this is a loan clearance payment, or re-evaluate loan status
            if (payment.paymentType == "LOAN_CLEARANCE" || payment.paymentType == "FULL_PAYMENT") {
                repository.updateLoanStatus(payment.loanId, "CLOSED")
            } else {
                reevaluateLoanStatus(payment.loanId)
            }
            showToast("Record successfully updated in safe remote cache.")
        }
    }

    fun removePayment(paymentId: String) {
        checkNetworkAndExecute {
            val paymentToDelete = payments.value.find { it.paymentId == paymentId }
            val loanId = paymentToDelete?.loanId

            repository.deletePayment(paymentId)

            if (loanId != null) {
                reevaluateLoanStatus(loanId, deletedPaymentId = paymentId)
            }
            showToast("Record successfully updated in safe remote cache.")
        }
    }

    private suspend fun reevaluateLoanStatus(loanId: String, deletedPaymentId: String? = null) {
        val currentLoans = loans.value
        val loan = currentLoans.find { it.loanId == loanId } ?: return

        // Query remaining valid payments for this specific loanId
        val remainingPayments = payments.value.filter {
            it.loanId == loanId && (deletedPaymentId == null || it.paymentId != deletedPaymentId)
        }

        // Evaluate loan summary using an ACTIVE status copy to determine true outstanding liability
        val activeLoan = loan.copy(status = "ACTIVE")
        val summary = Calculations.calculateLoanSummary(activeLoan, remainingPayments)

        val isClosedOrCleared = loan.status.equals("CLOSED", ignoreCase = true) || loan.status.equals("Closed", ignoreCase = true)

        if (isClosedOrCleared) {
            // Dynamic Loan Status Restoration:
            // If a loan was previously marked as "Closed" (or "Cleared") and a payment associated with it is deleted,
            // causing the remaining paid amount to fall below the total required payoff balance,
            // automatically revert the loan status back to "Active" (or "OVERDUE" if past due date).
            if (summary.outstandingBalance > 0.01) {
                val restoredStatus = if (loan.dueDate > 0 && System.currentTimeMillis() > loan.dueDate) "OVERDUE" else "ACTIVE"
                repository.updateLoanStatus(loanId, restoredStatus)
            }
        } else {
            // If loan was ACTIVE or OVERDUE, check if remaining balance is now fully cleared
            if (summary.outstandingBalance <= 0.01) {
                repository.updateLoanStatus(loanId, "CLOSED")
            } else {
                val currentStatusIsActive = loan.status.equals("ACTIVE", ignoreCase = true)
                val isPastDue = loan.dueDate > 0 && System.currentTimeMillis() > loan.dueDate
                if (currentStatusIsActive && isPastDue) {
                    repository.updateLoanStatus(loanId, "OVERDUE")
                }
            }
        }
    }

    fun closeLoanDirectly(loanId: String) {
        checkNetworkAndExecute {
            repository.updateLoanStatus(loanId, "CLOSED")
            showToast("Record successfully updated in safe remote cache.")
        }
    }

    fun settleLoanDeficit(loanId: String, deficit: Double) {
        checkNetworkAndExecute {
            val payment = Payment(
                paymentId = "",
                loanId = loanId,
                amount = deficit,
                paymentType = "LOAN_CLEARANCE",
                paymentDate = System.currentTimeMillis(),
                remarks = "Auto-settled deficit on closure"
            )
            repository.addPayment(payment)
            repository.updateLoanStatus(loanId, "CLOSED")
            showToast("Record successfully updated in safe remote cache.")
        }
    }

    fun markLoanInsolvent(loanId: String, borrowerId: String) {
        checkNetworkAndExecute {
            repository.updateLoanStatus(loanId, "INSOLVENT_IP")
            repository.markBorrowerImpaired(borrowerId)
            showToast("Record successfully updated in safe remote cache.")
        }
    }

    fun declareLoanInsolventWithRemark(loanId: String, borrowerId: String, remark: String) {
        checkNetworkAndExecute {
            repository.updateLoanInsolvent(loanId, "Insolvent_IP", remark)
            repository.markBorrowerImpaired(borrowerId)
            showToast("Record successfully updated in safe remote cache.")
        }
    }

    // --- Seed Demo Data (for robust and gorgeous Guest Mode evaluation!) ---
    fun seedDemoData() {
        viewModelScope.launch {
            if (borrowers.value.isNotEmpty()) return@launch // Already seeded

            // Borrowers
            val b1 = Borrower(
                borrowerId = "B1",
                name = "Ramesh Kumar",
                mobile = "9876543210",
                alternateMobile = "9876543211",
                address = "12-4, Gachibowli, Hyderabad",
                referenceName = "Suresh Reddy",
                referenceMobile = "9848022338",
                notes = "Vegetable wholesaler, pays weekly."
            )
            val b2 = Borrower(
                borrowerId = "B2",
                name = "Saritha Devi",
                mobile = "8123456789",
                alternateMobile = "",
                address = "Flat 402, High-tech Residency, Vijayawada",
                referenceName = "Venkata Rao",
                referenceMobile = "9440123456",
                notes = "Sari boutique owner, reliable."
            )
            val b3 = Borrower(
                borrowerId = "B3",
                name = "Anil Verma",
                mobile = "7012345678",
                alternateMobile = "7012345679",
                address = "Pragati Nagar, Visakhapatnam",
                referenceName = "Mahesh Babu",
                referenceMobile = "9000123456",
                notes = "Electrical contractor, slightly delayed payments."
            )

            repository.addBorrower(b1)
            repository.addBorrower(b2)
            repository.addBorrower(b3)

            // Loans
            val now = System.currentTimeMillis()
            val thirtyDaysAgo = now - TimeUnit.DAYS.toMillis(30)
            val sixtyDaysAgo = now - TimeUnit.DAYS.toMillis(60)

            val l1 = Loan(
                loanId = "L1",
                borrowerId = "B1",
                principal = 50000.0,
                interestRate = 2.0, // 2% per month
                interestType = "MONTHLY",
                loanDate = thirtyDaysAgo,
                dueDate = now + TimeUnit.DAYS.toMillis(30),
                status = "ACTIVE"
            )
            val l2 = Loan(
                loanId = "L2",
                borrowerId = "B2",
                principal = 100000.0,
                interestRate = 3.0, // 3% per month
                interestType = "MONTHLY",
                loanDate = sixtyDaysAgo,
                dueDate = now - TimeUnit.DAYS.toMillis(5), // Overdue!
                status = "ACTIVE"
            )
            val l3 = Loan(
                loanId = "L3",
                borrowerId = "B3",
                principal = 20000.0,
                interestRate = 1.5, // 1.5% daily rate or fixed interest
                interestType = "FIXED",
                loanDate = thirtyDaysAgo,
                dueDate = now - TimeUnit.DAYS.toMillis(1), // Overdue
                status = "ACTIVE"
            )

            repository.addLoan(l1)
            repository.addLoan(l2)
            repository.addLoan(l3)

            // Payments
            val p1 = Payment(
                paymentId = "P1",
                loanId = "L1",
                amount = 1000.0,
                paymentType = "INTEREST",
                paymentDate = now - TimeUnit.DAYS.toMillis(5),
                remarks = "First month interest paid"
            )
            val p2 = Payment(
                paymentId = "P2",
                loanId = "L2",
                amount = 3000.0,
                paymentType = "INTEREST",
                paymentDate = now - TimeUnit.DAYS.toMillis(30),
                remarks = "First month interest"
            )
            val p3 = Payment(
                paymentId = "P3",
                loanId = "L2",
                amount = 20000.0,
                paymentType = "PARTIAL_PRINCIPAL",
                paymentDate = now - TimeUnit.DAYS.toMillis(15),
                remarks = "Partial principal returned"
            )

            repository.addPayment(p1)
            repository.addPayment(p2)
            repository.addPayment(p3)

            LocalNotifier.sendNotification(
                getApplication(),
                "Demo Data Seeded",
                "Successfully pre-loaded demo borrowers, active loans, and payment activities!",
                999
            )
        }
    }
}