package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "borrowers")
data class Borrower(
    @PrimaryKey val borrowerId: String = "",
    val name: String = "",
    val mobile: String = "",
    val alternateMobile: String = "",
    val address: String = "",
    val referenceName: String = "",
    val referenceMobile: String = "",
    val notes: String = "",
    val createdDate: Long = System.currentTimeMillis()
)

@Entity(tableName = "loans")
data class Loan(
    @PrimaryKey val loanId: String = "",
    val borrowerId: String = "",
    val principal: Double = 0.0,
    val interestRate: Double = 0.0,
    val interestType: String = "MONTHLY", // MONTHLY, DAILY, FIXED
    val loanDate: Long = System.currentTimeMillis(),
    val dueDate: Long = System.currentTimeMillis(),
    val status: String = "ACTIVE", // ACTIVE, CLOSED, OVERDUE, Insolvent_IP
    val notes: String = ""
)

@Entity(tableName = "payments")
data class Payment(
    @PrimaryKey val paymentId: String = "",
    val loanId: String = "",
    val amount: Double = 0.0,
    val paymentType: String = "INTEREST", // INTEREST, PARTIAL_PRINCIPAL, FULL_PAYMENT, LOAN_CLEARANCE
    val paymentDate: Long = System.currentTimeMillis(),
    val remarks: String = ""
)

data class RecentActivity(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val type: String = "LOAN" // LOAN, PAYMENT, CLEARANCE, BORROWER
)
