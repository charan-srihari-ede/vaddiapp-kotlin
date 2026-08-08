package com.example.data

import android.content.Context
import android.util.Log
import com.example.model.Borrower
import com.example.model.Loan
import com.example.model.Payment
import com.example.model.RecentActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestoreSettings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class VaddiRepository(
    private val context: Context,
    private val appDatabase: AppDatabase
) {
    private val TAG = "VaddiRepository"
    private val _isGuestMode = kotlinx.coroutines.flow.MutableStateFlow(true)
    val isGuestModeFlow = _isGuestMode.asStateFlow()

    fun setGuestMode(guest: Boolean) {
        _isGuestMode.value = guest
        Log.d(TAG, "Guest mode changed to: $guest")
    }

    fun getGuestMode(): Boolean = _isGuestMode.value

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val currentUserIdFlow: Flow<String?> = _isGuestMode.flatMapLatest { guest ->
        if (guest) {
            flowOf("guest")
        } else {
            callbackFlow<String?> {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    trySend(auth.currentUser?.uid)
                }
                firebaseAuth.addAuthStateListener(listener)
                awaitClose { firebaseAuth.removeAuthStateListener(listener) }
            }
        }
    }

    private val isGuestMode: Boolean
        get() = _isGuestMode.value

    private val firestore: FirebaseFirestore by lazy {
        val db = FirebaseFirestore.getInstance()
        try {
            val settings = firestoreSettings {
                isPersistenceEnabled = true
            }
            db.firestoreSettings = settings
        } catch (e: Exception) {
            Log.w(TAG, "Error setting Firestore offline persistence", e)
        }
        db
    }

    private val firebaseAuth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance()
    }

    private val currentUserId: String?
        get() = if (isGuestMode) "guest" else firebaseAuth.currentUser?.uid

    // --- BORROWERS ---

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun getBorrowers(): Flow<List<Borrower>> {
        return currentUserIdFlow.flatMapLatest { userId ->
            if (userId == "guest" || userId == null) {
                appDatabase.borrowerDao().getAllBorrowers()
            } else {
                callbackFlow {
                    val listener = firestore.collection("borrowers")
                        .whereEqualTo("ownerId", userId)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                Log.e(TAG, "Error fetching borrowers from Firestore", error)
                                return@addSnapshotListener
                            }
                            if (snapshot != null) {
                                val borrowers = snapshot.toObjects(Borrower::class.java)
                                trySend(borrowers.sortedByDescending { it.createdDate })
                            }
                        }
                    awaitClose { listener.remove() }
                }
            }
        }
    }

    suspend fun addBorrower(borrower: Borrower) {
        val userId = currentUserId ?: return
        val item = borrower.copy(
            borrowerId = borrower.borrowerId.ifEmpty { firestore.collection("borrowers").document().id }
        )

        if (isGuestMode) {
            appDatabase.borrowerDao().insertBorrower(item)
            addRecentActivity(
                title = "Borrower Created",
                description = "Added borrower ${item.name}",
                type = "BORROWER"
            )
        } else {
            val map = hashMapOf(
                "borrowerId" to item.borrowerId,
                "name" to item.name,
                "mobile" to item.mobile,
                "alternateMobile" to item.alternateMobile,
                "address" to item.address,
                "referenceName" to item.referenceName,
                "referenceMobile" to item.referenceMobile,
                "notes" to item.notes,
                "createdDate" to item.createdDate,
                "ownerId" to userId
            )
            firestore.collection("borrowers").document(item.borrowerId).set(map).await()
            addRecentActivity(
                title = "Borrower Created",
                description = "Added borrower ${item.name}",
                type = "BORROWER"
            )
        }
    }

    suspend fun deleteBorrower(borrowerId: String, name: String) {
        if (isGuestMode) {
            appDatabase.borrowerDao().deleteBorrowerById(borrowerId)
            addRecentActivity(
                title = "Borrower Removed",
                description = "Removed borrower $name",
                type = "BORROWER"
            )
        } else {
            firestore.collection("borrowers").document(borrowerId).delete().await()
            addRecentActivity(
                title = "Borrower Removed",
                description = "Removed borrower $name",
                type = "BORROWER"
            )
        }
    }

    // --- LOANS ---

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun getLoans(): Flow<List<Loan>> {
        return currentUserIdFlow.flatMapLatest { userId ->
            if (userId == "guest" || userId == null) {
                appDatabase.loanDao().getAllLoans()
            } else {
                callbackFlow {
                    val listener = firestore.collection("loans")
                        .whereEqualTo("ownerId", userId)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                Log.e(TAG, "Error fetching loans from Firestore", error)
                                return@addSnapshotListener
                            }
                            if (snapshot != null) {
                                val loans = snapshot.toObjects(Loan::class.java)
                                trySend(loans.sortedByDescending { it.loanDate })
                            }
                        }
                    awaitClose { listener.remove() }
                }
            }
        }
    }

    suspend fun addLoan(loan: Loan) {
        val userId = currentUserId ?: return
        val item = loan.copy(
            loanId = loan.loanId.ifEmpty { firestore.collection("loans").document().id }
        )

        if (isGuestMode) {
            appDatabase.loanDao().insertLoan(item)
            addRecentActivity(
                title = "New Loan Created",
                description = "Principal: ₹${item.principal}",
                type = "LOAN"
            )
        } else {
            val map = hashMapOf(
                "loanId" to item.loanId,
                "borrowerId" to item.borrowerId,
                "principal" to item.principal,
                "interestRate" to item.interestRate,
                "interestType" to item.interestType,
                "loanDate" to item.loanDate,
                "dueDate" to item.dueDate,
                "status" to item.status,
                "notes" to item.notes,
                "ownerId" to userId
            )
            firestore.collection("loans").document(item.loanId).set(map).await()
            addRecentActivity(
                title = "New Loan Created",
                description = "Principal: ₹${item.principal}",
                type = "LOAN"
            )
        }
    }

    suspend fun updateLoanStatus(loanId: String, status: String) {
        val userId = currentUserId ?: return
        if (isGuestMode) {
            appDatabase.loanDao().updateStatus(loanId, status)
        } else {
            firestore.collection("loans").document(loanId).update("status", status).await()
        }
    }

    suspend fun updateLoanInsolvent(loanId: String, status: String, notes: String) {
        val userId = currentUserId ?: return
        if (isGuestMode) {
            appDatabase.loanDao().updateStatusAndNotes(loanId, status, notes)
        } else {
            val docRef = firestore.collection("loans").document(loanId)
            val updates = hashMapOf<String, Any>(
                "status" to status,
                "notes" to notes
            )
            docRef.update(updates).await()
        }
    }

    suspend fun markBorrowerImpaired(borrowerId: String) {
        if (isGuestMode) {
            val borrower = appDatabase.borrowerDao().getBorrowerById(borrowerId)
            if (borrower != null) {
                val updated = borrower.copy(notes = (borrower.notes + " [INSOLVENT_IP]").trim())
                appDatabase.borrowerDao().insertBorrower(updated)
            }
        } else {
            val docRef = firestore.collection("borrowers").document(borrowerId)
            try {
                val doc = docRef.get().await()
                if (doc.exists()) {
                    val notes = doc.getString("notes") ?: ""
                    docRef.update("notes", ("$notes [INSOLVENT_IP]").trim()).await()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error updating borrower notes in Firestore", e)
            }
        }
    }

    suspend fun deleteLoan(loanId: String) {
        if (isGuestMode) {
            appDatabase.loanDao().deleteLoanById(loanId)
            addRecentActivity(
                title = "Loan Deleted",
                description = "ID: $loanId",
                type = "LOAN"
            )
        } else {
            firestore.collection("loans").document(loanId).delete().await()
            addRecentActivity(
                title = "Loan Deleted",
                description = "ID: $loanId",
                type = "LOAN"
            )
        }
    }

    // --- PAYMENTS ---

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun getPayments(): Flow<List<Payment>> {
        return currentUserIdFlow.flatMapLatest { userId ->
            if (userId == "guest" || userId == null) {
                appDatabase.paymentDao().getAllPayments()
            } else {
                callbackFlow {
                    val listener = firestore.collection("payments")
                        .whereEqualTo("ownerId", userId)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                Log.e(TAG, "Error fetching payments from Firestore", error)
                                return@addSnapshotListener
                            }
                            if (snapshot != null) {
                                val payments = snapshot.toObjects(Payment::class.java)
                                trySend(payments.sortedByDescending { it.paymentDate })
                            }
                        }
                    awaitClose { listener.remove() }
                }
            }
        }
    }

    suspend fun addPayment(payment: Payment) {
        val userId = currentUserId ?: return
        val item = payment.copy(
            paymentId = payment.paymentId.ifEmpty { firestore.collection("payments").document().id }
        )

        if (isGuestMode) {
            appDatabase.paymentDao().insertPayment(item)
            addRecentActivity(
                title = when(item.paymentType) {
                    "INTEREST" -> "Interest Paid"
                    "PARTIAL_PRINCIPAL" -> "Partial Payment Made"
                    "LOAN_CLEARANCE" -> "Loan Cleared"
                    else -> "Payment Received"
                },
                description = "Amount: ₹${item.amount}",
                type = "PAYMENT"
            )
        } else {
            val map = hashMapOf(
                "paymentId" to item.paymentId,
                "loanId" to item.loanId,
                "amount" to item.amount,
                "paymentType" to item.paymentType,
                "paymentDate" to item.paymentDate,
                "remarks" to item.remarks,
                "ownerId" to userId
            )
            firestore.collection("payments").document(item.paymentId).set(map).await()
            addRecentActivity(
                title = when(item.paymentType) {
                    "INTEREST" -> "Interest Paid"
                    "PARTIAL_PRINCIPAL" -> "Partial Payment Made"
                    "LOAN_CLEARANCE" -> "Loan Cleared"
                    else -> "Payment Received"
                },
                description = "Amount: ₹${item.amount}",
                type = "PAYMENT"
            )
        }
    }

    suspend fun deletePayment(paymentId: String) {
        if (isGuestMode) {
            appDatabase.paymentDao().deletePaymentById(paymentId)
        } else {
            firestore.collection("payments").document(paymentId).delete().await()
        }
    }

    // --- RECENT ACTIVITIES ---

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun getRecentActivities(): Flow<List<RecentActivity>> {
        return currentUserIdFlow.flatMapLatest { userId ->
            if (userId == "guest" || userId == null) {
                appDatabase.paymentDao().getAllPayments().map { payments ->
                    payments.take(10).map { p ->
                        RecentActivity(
                            id = p.paymentId,
                            title = when(p.paymentType) {
                                "INTEREST" -> "Interest Paid"
                                "PARTIAL_PRINCIPAL" -> "Partial Payment Made"
                                "LOAN_CLEARANCE" -> "Loan Cleared"
                                else -> "Payment Made"
                            },
                            description = "Amount: ₹${p.amount}",
                            timestamp = p.paymentDate,
                            type = "PAYMENT"
                        )
                    }
                }
            } else {
                callbackFlow {
                    val listener = firestore.collection("activities")
                        .whereEqualTo("ownerId", userId)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                Log.e(TAG, "Error fetching activities from Firestore", error)
                                return@addSnapshotListener
                            }
                            if (snapshot != null) {
                                val activities = snapshot.toObjects(RecentActivity::class.java)
                                trySend(activities.sortedByDescending { it.timestamp })
                            }
                        }
                    awaitClose { listener.remove() }
                }
            }
        }
    }

    private suspend fun addRecentActivity(title: String, description: String, type: String) {
        val userId = currentUserId ?: return
        val id = firestore.collection("activities").document().id
        val activity = RecentActivity(
            id = id,
            title = title,
            description = description,
            timestamp = System.currentTimeMillis(),
            type = type
        )

        if (!isGuestMode) {
            val map = hashMapOf(
                "id" to activity.id,
                "title" to activity.title,
                "description" to activity.description,
                "timestamp" to activity.timestamp,
                "type" to activity.type,
                "ownerId" to userId
            )
            try {
                firestore.collection("activities").document(id).set(map).await()

                // Maintain a sliding window of only 10 activities via Firestore batch execution
                val snapshot = firestore.collection("activities")
                    .whereEqualTo("ownerId", userId)
                    .get()
                    .await()
                val documents = snapshot.documents
                if (documents.size > 10) {
                    val sortedDocs = documents.sortedByDescending { it.getLong("timestamp") ?: 0L }
                    val toDelete = sortedDocs.drop(10)
                    val batch = firestore.batch()
                    for (doc in toDelete) {
                        batch.delete(doc.reference)
                    }
                    batch.commit().await()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error adding Firestore recent activity", e)
            }
        }
    }
}
