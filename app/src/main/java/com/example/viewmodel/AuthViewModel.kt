package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.VaddiRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    data class Authenticated(val uid: String, val email: String) : AuthState()
    data class Error(val message: String) : AuthState()
}

class AuthViewModel(
    application: Application,
    private val repository: VaddiRepository
) : AndroidViewModel(application) {

    private val firebaseAuth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState

    private val _isGuestMode = MutableStateFlow(true)
    val isGuestMode: StateFlow<Boolean> = _isGuestMode

    init {
        // Auto-login check
        val currentUser = firebaseAuth.currentUser
        if (currentUser != null) {
            _isGuestMode.value = false
            repository.setGuestMode(false)
            _authState.value = AuthState.Authenticated(currentUser.uid, currentUser.email ?: "")
        } else {
            _isGuestMode.value = true
            repository.setGuestMode(true)
        }
    }

    fun login(email: String, password: String, rememberMe: Boolean) {
        if (email.isBlank() || password.isBlank()) {
            _authState.value = AuthState.Error("Email and Password cannot be empty.")
            return
        }

        _authState.value = AuthState.Loading
        viewModelScope.launch {
            try {
                val result = firebaseAuth.signInWithEmailAndPassword(email, password).await()
                val user = result.user
                if (user != null) {
                    _isGuestMode.value = false
                    repository.setGuestMode(false)
                    _authState.value = AuthState.Authenticated(user.uid, user.email ?: "")
                } else {
                    _authState.value = AuthState.Error("Failed to log in.")
                }
            } catch (e: Exception) {
                _authState.value = AuthState.Error(e.localizedMessage ?: "Login failed. Check your credentials.")
            }
        }
    }

    fun signUp(email: String, password: String, name: String) {
        if (email.isBlank() || password.isBlank() || name.isBlank()) {
            _authState.value = AuthState.Error("All fields are required.")
            return
        }

        _authState.value = AuthState.Loading
        viewModelScope.launch {
            try {
                val result = firebaseAuth.createUserWithEmailAndPassword(email, password).await()
                val user = result.user
                if (user != null) {
                    user.sendEmailVerification()
                    _isGuestMode.value = false
                    repository.setGuestMode(false)
                    _authState.value = AuthState.Authenticated(user.uid, user.email ?: "")
                } else {
                    _authState.value = AuthState.Error("Account creation failed.")
                }
            } catch (e: Exception) {
                _authState.value = AuthState.Error(e.localizedMessage ?: "Sign-up failed.")
            }
        }
    }

    fun resetPassword(email: String, onSuccess: () -> Unit) {
        if (email.isBlank()) {
            _authState.value = AuthState.Error("Please enter your email.")
            return
        }
        viewModelScope.launch {
            try {
                firebaseAuth.sendPasswordResetEmail(email).await()
                onSuccess()
            } catch (e: Exception) {
                _authState.value = AuthState.Error(e.localizedMessage ?: "Failed to send reset email.")
            }
        }
    }

    fun logout() {
        firebaseAuth.signOut()
        _isGuestMode.value = true
        repository.setGuestMode(true)
        _authState.value = AuthState.Idle
    }

    fun enterGuestMode() {
        _isGuestMode.value = true
        repository.setGuestMode(true)
        _authState.value = AuthState.Authenticated("guest", "guest@vaddiapp.local")
    }

    // Extension method to await Task completion
    private suspend fun <T> com.google.android.gms.tasks.Task<T>.await(): T {
        if (isComplete) {
            val e = exception
            return if (e == null) {
                if (isCanceled) {
                    throw kotlinx.coroutines.CancellationException("Task $this was cancelled.")
                }
                result
            } else {
                throw e
            }
        }

        return suspendCancellableCoroutine { cont ->
            addOnCompleteListener { task ->
                val e = task.exception
                if (e == null) {
                    if (task.isCanceled) {
                        cont.cancel()
                    } else {
                        cont.resume(task.result)
                    }
                } else {
                    cont.resumeWithException(e)
                }
            }
        }
    }
}
