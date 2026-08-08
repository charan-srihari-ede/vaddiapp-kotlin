package com.example.util

import com.example.model.Loan
import com.example.model.Payment
import java.util.Date

object LoanCalculator {

    /**
     * Dynamically calculates the real-time target liability value up to the current date.
     *
     * Formula Matrix:
     * Total Amount Payable = Principal Amount + Accrued Interest (Till Today) - Total Amount Already Paid
     *
     * Zero-Balance Enforcer:
     * If status == "Closed" or "CLOSED" or if total payments received equal/exceed the total accrued liability,
     * strictly hardcode the "Total Amount Payable" display value to 0.0.
     */
    fun calculateTotalAmountPayable(loan: Loan, payments: List<Payment>, today: Date = Date()): Double {
        if (loan.status.equals("CLOSED", ignoreCase = true) || loan.status.equals("Closed", ignoreCase = true)) {
            return 0.0
        }

        val accruedInterest = Calculations.calculateAccruedInterest(loan, payments, today.time)
        val totalPaid = payments.filter { it.loanId == loan.loanId }.sumOf { it.amount }
        val netPayable = loan.principal + accruedInterest - totalPaid

        if (netPayable <= 0.01) {
            return 0.0
        }

        return netPayable
    }
}
