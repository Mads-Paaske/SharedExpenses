package com.example.sharedexpenses.ui.auth

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sharedexpenses.R
import com.example.sharedexpenses.SeedData
import com.example.sharedexpenses.ui.AppViewModelProvider
import com.example.sharedexpenses.domain.Validation
import com.example.sharedexpenses.domain.validateProfile
import com.example.sharedexpenses.ui.components.AppScreen
import com.example.sharedexpenses.ui.components.FormField
import com.example.sharedexpenses.ui.components.PrimaryButton
import com.example.sharedexpenses.ui.components.SecondaryButton
import com.example.sharedexpenses.ui.theme.SharedExpensesTheme

/** Lo-fi 01. */
@Composable
fun WelcomeScreen(onCreateAccount: () -> Unit, onLogIn: () -> Unit) {
    AppScreen(
        title = stringResource(R.string.welcome_title),
        bottomButton = { PrimaryButton(stringResource(R.string.log_in), onLogIn) },
    ) {
        Text(stringResource(R.string.welcome_headline), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.welcome_body))
        SecondaryButton(stringResource(R.string.create_account), onCreateAccount)
        Text(stringResource(R.string.demo_mock_note), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Lo-fi 02. Form values use rememberSaveable so they survive rotation (Lecture 8).
 * Inline validation (S-02): after the first tap on "Log in" each field shows its own error.
 */
@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onCreateAccount: () -> Unit,
    onLoggedIn: () -> Unit,
    authViewModel: AuthViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    // Pre-filled with the demo account so the app is quick to demo (NF06).
    var email by rememberSaveable { mutableStateOf(SeedData.alex.email) }
    var password by rememberSaveable { mutableStateOf(SeedData.DEMO_PASSWORD) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    val error by authViewModel.error.collectAsStateWithLifecycle()
    val wrongLogin = error == AuthError.WRONG_LOGIN

    AppScreen(
        title = stringResource(R.string.log_in),
        onBack = onBack,
        bottomButton = {
            PrimaryButton(stringResource(R.string.log_in), onClick = {
                showErrors = true
                authViewModel.logIn(email, password, onLoggedIn)
            })
        },
    ) {
        FormField(
            email, { email = it; authViewModel.clearError() }, stringResource(R.string.field_email),
            error = when {
                showErrors && !Validation.isValidEmail(email) -> stringResource(R.string.error_email)
                wrongLogin -> ""
                else -> null
            },
            keyboardType = KeyboardType.Email,
        )
        FormField(
            password, { password = it; authViewModel.clearError() }, stringResource(R.string.field_password),
            error = when {
                showErrors && password.isEmpty() -> stringResource(R.string.error_password_empty)
                wrongLogin -> stringResource(R.string.error_wrong_login)
                else -> null
            },
            isPassword = true,
        )
        SecondaryButton(stringResource(R.string.create_account), onCreateAccount)
        Text(stringResource(R.string.demo_auth_note), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Lo-fi 03 (F01: name and contact details) with inline validation (S-03). */
@Composable
fun RegisterScreen(
    onBack: () -> Unit,
    onRegistered: () -> Unit,
    authViewModel: AuthViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    val error by authViewModel.error.collectAsStateWithLifecycle()
    val fieldErrors = validateProfile(name, email, phone, password)

    AppScreen(
        title = stringResource(R.string.create_profile),
        onBack = onBack,
        bottomButton = {
            PrimaryButton(
                stringResource(R.string.create_profile),
                onClick = {
                    showErrors = true
                    if (!fieldErrors.any) authViewModel.register(name, email, phone, password, onRegistered)
                },
            )
        },
    ) {
        FormField(
            name, { name = it }, stringResource(R.string.field_name),
            error = if (showErrors && fieldErrors.name) stringResource(R.string.error_name) else null,
        )
        FormField(
            email, { email = it; authViewModel.clearError() }, stringResource(R.string.field_email),
            error = when {
                showErrors && fieldErrors.email -> stringResource(R.string.error_email)
                error == AuthError.EMAIL_TAKEN -> stringResource(R.string.error_email_taken)
                else -> null
            },
            keyboardType = KeyboardType.Email,
        )
        FormField(
            phone, { phone = it }, stringResource(R.string.field_phone),
            error = if (showErrors && fieldErrors.phone) stringResource(R.string.error_phone) else null,
            keyboardType = KeyboardType.Phone,
        )
        FormField(
            password, { password = it }, stringResource(R.string.field_password),
            error = if (showErrors && fieldErrors.password) {
                stringResource(R.string.error_password_short, Validation.MIN_PASSWORD_LENGTH)
            } else null,
            isPassword = true,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun WelcomePreview() {
    SharedExpensesTheme { WelcomeScreen({}, {}) }
}
