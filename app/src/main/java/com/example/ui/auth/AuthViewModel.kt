package com.example.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.UserEntity
import com.example.data.model.UserRole
import com.example.data.repository.AuthRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoginMode: Boolean = true,
    val fullName: String = "",
    val email: String = "",
    val password: String = "",
    val phoneNumber: String = "",
    val selectedRole: UserRole = UserRole.FARMER,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val resetEmail: String = "",
    val resetCodeIssued: String? = null,
    val resetCodeInput: String = "",
    val resetNewPassword: String = "",
    val resetError: String? = null,
    val resetSuccess: String? = null
)

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    /** Used by the public site: "Sign In" opens the login tab and "Get Started" the registration tab. */
    fun setLoginMode(login: Boolean) {
        _uiState.value = _uiState.value.copy(isLoginMode = login, errorMessage = null)
    }

    fun toggleMode() {
        _uiState.value = _uiState.value.copy(
            isLoginMode = !_uiState.value.isLoginMode,
            errorMessage = null
        )
    }

    fun onFullNameChange(name: String) {
        _uiState.value = _uiState.value.copy(fullName = name, errorMessage = null)
    }

    fun onEmailChange(email: String) {
        _uiState.value = _uiState.value.copy(email = email, errorMessage = null)
    }

    fun onPasswordChange(password: String) {
        _uiState.value = _uiState.value.copy(password = password, errorMessage = null)
    }

    fun onPhoneChange(phone: String) {
        _uiState.value = _uiState.value.copy(phoneNumber = phone, errorMessage = null)
    }

    fun onRoleSelect(role: UserRole) {
        _uiState.value = _uiState.value.copy(selectedRole = role)
    }

    fun onResetEmailChange(email: String) {
        _uiState.value = _uiState.value.copy(resetEmail = email, resetError = null)
    }

    fun onResetCodeInputChange(code: String) {
        _uiState.value = _uiState.value.copy(resetCodeInput = code, resetError = null)
    }

    fun onResetNewPasswordChange(pass: String) {
        _uiState.value = _uiState.value.copy(resetNewPassword = pass, resetError = null)
    }

    fun clearResetState() {
        _uiState.value = _uiState.value.copy(
            resetEmail = _uiState.value.email,
            resetCodeIssued = null,
            resetCodeInput = "",
            resetNewPassword = "",
            resetError = null,
            resetSuccess = null
        )
    }

    fun requestResetCode() {
        val email = _uiState.value.resetEmail
        viewModelScope.launch {
            authRepository.requestPasswordReset(email).fold(
                onSuccess = { code ->
                    _uiState.value = _uiState.value.copy(
                        resetCodeIssued = code,
                        resetError = null,
                        resetSuccess = null
                    )
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(resetError = e.message)
                }
            )
        }
    }

    fun confirmPasswordReset(onDone: () -> Unit) {
        val state = _uiState.value
        viewModelScope.launch {
            authRepository.resetPassword(state.resetEmail, state.resetCodeInput, state.resetNewPassword).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        resetSuccess = "Password reset! You can now sign in.",
                        resetError = null,
                        email = state.resetEmail,
                        password = ""
                    )
                    onDone()
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(resetError = e.message)
                }
            )
        }
    }

    fun submit(onSuccess: (UserEntity) -> Unit) {
        val state = _uiState.value
        _uiState.value = state.copy(isLoading = true, errorMessage = null)

        viewModelScope.launch {
            if (state.isLoginMode) {
                val result = authRepository.login(state.email, state.password)
                result.fold(
                    onSuccess = { user ->
                        _uiState.value = _uiState.value.copy(isLoading = false)
                        onSuccess(user)
                    },
                    onFailure = { error ->
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Login failed. Please check credentials."
                        )
                    }
                )
            } else {
                val result = authRepository.register(
                    fullName = state.fullName,
                    email = state.email,
                    password = state.password,
                    role = state.selectedRole,
                    phoneNumber = state.phoneNumber
                )
                result.fold(
                    onSuccess = { user ->
                        _uiState.value = _uiState.value.copy(isLoading = false)
                        onSuccess(user)
                    },
                    onFailure = { error ->
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Registration failed."
                        )
                    }
                )
            }
        }
    }

    fun quickDemoLogin(role: UserRole, onSuccess: (UserEntity) -> Unit) {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            val user = authRepository.quickDemoLogin(role)
            _uiState.value = _uiState.value.copy(isLoading = false)
            onSuccess(user)
        }
    }

    fun onGoogleSignIn(firebaseUser: FirebaseUser, onSuccess: (UserEntity) -> Unit) {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            val user = authRepository.signInWithGoogleUser(
                firebaseUid = firebaseUser.uid,
                email = firebaseUser.email ?: "",
                displayName = firebaseUser.displayName ?: ""
            )
            _uiState.value = _uiState.value.copy(isLoading = false)
            onSuccess(user)
        }
    }

    fun setErrorMessage(message: String) {
        _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = message)
    }
}
