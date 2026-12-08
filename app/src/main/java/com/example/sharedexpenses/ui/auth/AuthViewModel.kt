package com.example.sharedexpenses.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sharedexpenses.data.repository.AuthResult
import com.example.sharedexpenses.data.repository.UserRepository
import com.example.sharedexpenses.domain.Validation
import com.example.sharedexpenses.domain.validateProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AuthError { WRONG_LOGIN, INVALID_FIELDS, EMAIL_TAKEN, NO_CONNECTION }

/** Log in and register with Firebase Authentication (F01 + F04). */
class AuthViewModel(private val userRepository: UserRepository) : ViewModel() {
    private val _error = MutableStateFlow<AuthError?>(null)
    val error: StateFlow<AuthError?> = _error.asStateFlow()

    fun logIn(email: String, password: String, onSuccess: () -> Unit) {
        // The screen shows the field errors inline; don't even try with an invalid form.
        if (!Validation.isValidEmail(email) || password.isEmpty()) return
        viewModelScope.launch {
            handle(userRepository.logIn(email, password), onSuccess)
        }
    }

    fun register(name: String, email: String, phone: String, password: String, onSuccess: () -> Unit) {
        if (validateProfile(name, email, phone, password).any) {
            _error.value = AuthError.INVALID_FIELDS
            return
        }
        viewModelScope.launch {
            handle(userRepository.register(name, email, phone, password), onSuccess)
        }
    }

    private fun handle(result: AuthResult, onSuccess: () -> Unit) {
        _error.value = when (result) {
            AuthResult.OK -> null
            AuthResult.WRONG_LOGIN -> AuthError.WRONG_LOGIN
            AuthResult.EMAIL_TAKEN -> AuthError.EMAIL_TAKEN
            AuthResult.INVALID_FIELDS -> AuthError.INVALID_FIELDS
            AuthResult.NO_CONNECTION -> AuthError.NO_CONNECTION
        }
        if (result == AuthResult.OK) onSuccess()
    }

    fun clearError() {
        _error.value = null
    }
}
