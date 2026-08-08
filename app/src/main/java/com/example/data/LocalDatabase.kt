package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import com.example.model.Borrower
import com.example.model.Loan
import com.example.model.Payment
import kotlinx.coroutines.flow.Flow

@Dao
interface BorrowerDao {
    @Query("SELECT * FROM borrowers ORDER BY createdDate DESC")
    fun getAllBorrowers(): Flow<List<Borrower>>

    @Query("SELECT * FROM borrowers WHERE borrowerId = :id")
    suspend fun getBorrowerById(id: String): Borrower?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBorrower(borrower: Borrower)

    @Query("DELETE FROM borrowers WHERE borrowerId = :id")
    suspend fun deleteBorrowerById(id: String)
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans ORDER BY loanDate DESC")
    fun getAllLoans(): Flow<List<Loan>>

    @Query("SELECT * FROM loans WHERE borrowerId = :borrowerId ORDER BY loanDate DESC")
    fun getLoansByBorrower(borrowerId: String): Flow<List<Loan>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoan(loan: Loan)

    @Query("UPDATE loans SET status = :status WHERE loanId = :loanId")
    suspend fun updateStatus(loanId: String, status: String)

    @Query("UPDATE loans SET status = :status, notes = :notes WHERE loanId = :loanId")
    suspend fun updateStatusAndNotes(loanId: String, status: String, notes: String)

    @Query("DELETE FROM loans WHERE loanId = :id")
    suspend fun deleteLoanById(id: String)
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY paymentDate DESC")
    fun getAllPayments(): Flow<List<Payment>>

    @Query("SELECT * FROM payments WHERE loanId = :loanId ORDER BY paymentDate DESC")
    fun getPaymentsForLoan(loanId: String): Flow<List<Payment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: Payment)

    @Query("DELETE FROM payments WHERE paymentId = :id")
    suspend fun deletePaymentById(id: String)
}

@Database(entities = [Borrower::class, Loan::class, Payment::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun borrowerDao(): BorrowerDao
    abstract fun loanDao(): LoanDao
    abstract fun paymentDao(): PaymentDao
}
