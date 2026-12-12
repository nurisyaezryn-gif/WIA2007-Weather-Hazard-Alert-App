package com.example.myapplication

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview

private enum class AuthRoute {
    LOGIN,
    SIGN_UP,
    FORGOT_PASSWORD,
    RESET_SUCCESS
}

@Composable
fun AuthNavigationFlow(
    onLoginSuccess: () -> Unit = {}
) {
    var currentScreen by remember { mutableStateOf(AuthRoute.LOGIN) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var resetLinkSent by remember { mutableStateOf(false) }

    when (currentScreen) {
        AuthRoute.LOGIN -> {
            LoginScreen(
                errorMessage = errorMessage,
                isLoading = isLoading,
                onLoginClick = { email, password ->
                    errorMessage = null
                    isLoading = true
                    AuthRepository.loginUser(
                        email = email,
                        password = password,
                        onSuccess = {
                            isLoading = false
                            onLoginSuccess()
                        },
                        onError = { error ->
                            isLoading = false
                            errorMessage = error
                        }
                    )
                },
                onSignUpClick = {
                    errorMessage = null
                    currentScreen = AuthRoute.SIGN_UP
                },
                onForgotPasswordClick = {
                    errorMessage = null
                    resetLinkSent = false
                    currentScreen = AuthRoute.FORGOT_PASSWORD
                }
            )
        }

        AuthRoute.SIGN_UP -> {
            SignUpScreen(
                errorMessage = errorMessage,
                isLoading = isLoading,
                onSignUpClick = { fullName, matricNo, email, password ->
                    errorMessage = null
                    isLoading = true
                    AuthRepository.registerUser(
                        fullName = fullName,
                        matricNo = matricNo,
                        email = email,
                        password = password,
                        onSuccess = {
                            isLoading = false
                            onLoginSuccess()
                        },
                        onError = { error ->
                            isLoading = false
                            errorMessage = error
                        }
                    )
                },
                onBackToLoginClick = {
                    errorMessage = null
                    currentScreen = AuthRoute.LOGIN
                }
            )
        }

        AuthRoute.FORGOT_PASSWORD -> {
            ForgotPasswordScreen(
                errorMessage = errorMessage,
                isLoading = isLoading,
                linkSent = resetLinkSent,
                onBackToLogin = {
                    errorMessage = null
                    resetLinkSent = false
                    currentScreen = AuthRoute.LOGIN
                },
                onSendResetLink = { email ->
                    errorMessage = null
                    isLoading = true
                    AuthRepository.sendPasswordReset(
                        email = email,
                        onSuccess = {
                            isLoading = false
                            resetLinkSent = true
                        },
                        onError = { error ->
                            isLoading = false
                            errorMessage = error
                        }
                    )
                },
                onContinueToSuccess = {
                    errorMessage = null
                    resetLinkSent = false
                    currentScreen = AuthRoute.RESET_SUCCESS
                }
            )
        }

        AuthRoute.RESET_SUCCESS -> {
            PasswordResetSuccessScreen(
                onBackToLogin = {
                    errorMessage = null
                    currentScreen = AuthRoute.LOGIN
                }
            )
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun AuthNavigationFlowPreview() {
    AuthNavigationFlow()
}