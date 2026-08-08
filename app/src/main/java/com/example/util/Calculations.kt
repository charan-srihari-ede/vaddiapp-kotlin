package com.example.util

import com.example.model.Loan
import com.example.model.Payment
import java.util.concurrent.TimeUnit
import kotlin.math.pow

object Calculations {

    /**
     * Calculates the interest accrued for a given loan up to the current date,
     * accounting for partial principal payment interest reductions according to the formula:
     * Accrued Interest = Interest(Principal, from LoanDate to Today) - Sum(Interest(Payment_i, from PaymentDate_i to Today))
     */
    fun calculateAccruedInterest(loan: Loan, payments: List<Payment>, upToDate: Long = System.currentTimeMillis()): Double {
        if (loan.status.equals("CLOSED", ignoreCase = true) || loan.status.equals("Closed", ignoreCase = true)) {
            val loanPayments = payments.filter { it.loanId == loan.loanId }
            return loanPayments.filter { it.paymentType == "INTEREST" || it.paymentType == "LOAN_CLEARANCE" || it.paymentType == "FULL_PAYMENT" }.sumOf { it.amount }
        }

        val loanPayments = payments.filter { it.loanId == loan.loanId }
        val activeMillis = (upToDate - loan.loanDate).coerceAtLeast(0L)
        val days = TimeUnit.MILLISECONDS.toDays(activeMillis).toDouble().coerceAtLeast(0.0)

        val fullInterest = when (loan.interestType.uppercase()) {
            "MONTHLY" -> {
                calculateDateToDateInterest(loan.principal, loan.interestRate, loan.loanDate, upToDate).interest
            }
            "DAILY" -> {
                loan.principal * (loan.interestRate / 100.0) * days
            }
            "FIXED" -> {
                loan.interestRate
            }
            else -> 0.0
        }

        // Deduct interest for partial principal payments made over time
        val paidInterestReduction = loanPayments.sumOf { payment ->
            if (payment.paymentDate > upToDate) return@sumOf 0.0
            when (loan.interestType.uppercase()) {
                "MONTHLY" -> calculateDateToDateInterest(payment.amount, loan.interestRate, payment.paymentDate, upToDate).interest
                "DAILY" -> {
                    val pDays = TimeUnit.MILLISECONDS.toDays((upToDate - payment.paymentDate).coerceAtLeast(0L)).toDouble()
                    payment.amount * (loan.interestRate / 100.0) * pDays
                }
                else -> 0.0
            }
        }

        return (fullInterest - paidInterestReduction).coerceAtLeast(0.0)
    }

    /**
     * Calculates the remaining principal and pending interest for a loan based on its payments.
     */
    fun calculateLoanSummary(loan: Loan, payments: List<Payment>, upToDate: Long = System.currentTimeMillis()): LoanSummary {
        val loanPayments = payments.filter { it.loanId == loan.loanId }

        if (loan.status.equals("CLOSED", ignoreCase = true) || loan.status.equals("Closed", ignoreCase = true)) {
            val totalPaid = loanPayments.sumOf { it.amount }
            return LoanSummary(
                totalAccruedInterest = loanPayments.filter { it.paymentType == "INTEREST" }.sumOf { it.amount },
                interestPaid = loanPayments.filter { it.paymentType == "INTEREST" }.sumOf { it.amount },
                principalPaid = loan.principal,
                remainingPrincipal = 0.0,
                pendingInterest = 0.0,
                outstandingBalance = 0.0
            )
        }

        val totalAccruedInterest = calculateAccruedInterest(loan, payments, upToDate)
        val totalPaid = loanPayments.sumOf { it.amount }
        val netLiability = loan.principal + totalAccruedInterest - totalPaid

        // Zero-Balance Enforcer: Hardcode to 0.0 if paid off or cleared
        if (netLiability <= 0.01) {
            return LoanSummary(
                totalAccruedInterest = totalAccruedInterest,
                interestPaid = totalAccruedInterest,
                principalPaid = loan.principal,
                remainingPrincipal = 0.0,
                pendingInterest = 0.0,
                outstandingBalance = 0.0
            )
        }

        val interestPaid = loanPayments.filter { it.paymentType == "INTEREST" }.sumOf { it.amount }
        val principalPaid = loanPayments.filter { it.paymentType == "PARTIAL_PRINCIPAL" || it.paymentType == "LOAN_CLEARANCE" || it.paymentType == "FULL_PAYMENT" }.sumOf { it.amount }

        val remainingPrincipal = (loan.principal - principalPaid).coerceAtLeast(0.0)
        val pendingInterest = (totalAccruedInterest - interestPaid).coerceAtLeast(0.0)

        return LoanSummary(
            totalAccruedInterest = totalAccruedInterest,
            interestPaid = interestPaid,
            principalPaid = principalPaid,
            remainingPrincipal = remainingPrincipal,
            pendingInterest = pendingInterest,
            outstandingBalance = netLiability
        )
    }

    data class LoanSummary(
        val totalAccruedInterest: Double,
        val interestPaid: Double,
        val principalPaid: Double,
        val remainingPrincipal: Double,
        val pendingInterest: Double,
        val outstandingBalance: Double
    )

    // --- Calculator Screen Formulas ---

    data class DateToDateResult(
        val years: Int,
        val months: Int,
        val days: Int,
        val totalMonths: Double,
        val interest: Double,
        val totalAmount: Double,
        val durationString: String
    )

    fun calculateDateToDateInterest(principal: Double, monthlyRate: Double, startDateMs: Long, endDateMs: Long): DateToDateResult {
        val startLocalDate = java.time.Instant.ofEpochMilli(startDateMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val endLocalDate = java.time.Instant.ofEpochMilli(endDateMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate()

        val period = if (endLocalDate.isAfter(startLocalDate)) {
            java.time.Period.between(startLocalDate, endLocalDate)
        } else {
            java.time.Period.ZERO
        }

        val years = period.years
        val months = period.months
        val days = period.days

        val totalMonths = (years * 12.0) + months.toDouble() + (days.toDouble() / 30.4375)
        val interest = (principal * monthlyRate * totalMonths) / 100.0
        val totalAmount = principal + interest
        val durationString = "$years Years, $months Months, $days Days"

        return DateToDateResult(years, months, days, totalMonths, interest, totalAmount, durationString)
    }

    fun calculateSimpleInterest(principal: Double, rate: Double, days: Double): Double {
        return principal * (rate / 100.0) * days
    }

    fun calculateCompoundInterest(principal: Double, rate: Double, years: Double): CompoundResult {
        // Compound Interest formula: A = P * (1 + R/100)^t
        val amount = principal * (1 + rate / 100.0).pow(years)
        val interest = amount - principal
        return CompoundResult(interest, amount)
    }

    data class CompoundResult(val interest: Double, val totalAmount: Double)

    fun calculateEMI(principal: Double, annualRate: Double, months: Int): EmiResult {
        if (months <= 0) return EmiResult(0.0, 0.0, 0.0)
        val monthlyRate = (annualRate / 12.0) / 100.0
        // EMI formula = [P x R x (1+R)^N]/[(1+R)^N-1]
        val emi = if (monthlyRate == 0.0) {
            principal / months
        } else {
            (principal * monthlyRate * (1.0 + monthlyRate).pow(months.toDouble())) /
                    ((1.0 + monthlyRate).pow(months.toDouble()) - 1.0)
        }
        val totalPayable = emi * months
        val totalInterest = totalPayable - principal
        return EmiResult(emi, totalInterest, totalPayable)
    }

    data class EmiResult(val monthlyEmi: Double, val totalInterest: Double, val totalPayable: Double)
}
