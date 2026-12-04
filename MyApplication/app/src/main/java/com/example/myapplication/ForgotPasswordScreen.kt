package com.example.myapplication

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------- Design Colours ----------
private val ScreenBg = Color(0xFFFAFAFA)
private val Purple = Color(0xFF6D4AE0)
private val Ink = Color(0xFF111111)
private val Grey = Color(0xFF6B6B6B)
private val FieldBorder = Color(0xFFE3E3E8)
private val InfoCardBg = Color(0xFFE9E5FB)
private val SuccessCircle = Color(0xFFDDF1E6)
private val SuccessTick = Color(0xFF2F5D45)
private val ErrorRed = Color(0xFFD32F2F)

// =====================================================
// Screen 2: Forgot password?
// =====================================================
@Composable
fun ForgotPasswordScreen(
    errorMessage: String? = null,
    isLoading: Boolean = false,
    linkSent: Boolean = false,
    onBackToLogin: () -> Unit = {},
    onSendResetLink: (String) -> Unit = {},
    onContinueToSuccess: () -> Unit = {},
    onContactIt: () -> Unit = {}
) {
    var email by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "← Back to login",
            color = Purple,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .align(Alignment.Start)
                .clickable { onBackToLogin() }
        )

        Spacer(Modifier.weight(1f))

        Text(
            text = "Universiti Malaya",
            color = Purple,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Forgot password?",
            color = Ink,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Enter your university email and we'll send you a link to reset your password.",
            color = Grey,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(26.dp))

        Text(
            text = "University email",
            color = Ink,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            placeholder = { Text("name@siswa.um.edu.my", color = Grey, fontSize = 12.sp) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Purple,
                unfocusedBorderColor = FieldBorder,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        )

        if (errorMessage != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = errorMessage,
                color = ErrorRed,
                fontSize = 11.sp
            )
        }

        Spacer(Modifier.height(20.dp))

        if (!linkSent) {
            BlackPillButton(
                text = if (isLoading) "Sending..." else "Send reset link",
                enabled = !isLoading,
                onClick = { onSendResetLink(email) }
            )
        } else {
            BlackPillButton(
                text = "I've received the email",
                enabled = true,
                onClick = { onContinueToSuccess() }
            )

            Spacer(Modifier.height(20.dp))

            // Appears ONLY after Firebase confirms reset link was sent
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(InfoCardBg)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Check your inbox",
                    color = Ink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "If an account exists for this email, you'll receive a reset link. " +
                            "Remember to check your spam folder.",
                    color = Grey,
                    fontSize = 9.sp,
                    lineHeight = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(Modifier.weight(1f))

        FooterBlock(
            question = "Can't access your university email?",
            note = "For your security, never share your reset link.",
            onContactIt = onContactIt
        )
    }
}

// =====================================================
// Screen 3: Password reset successful
// =====================================================
@Composable
fun PasswordResetSuccessScreen(
    onBackToLogin: () -> Unit = {},
    onContactIt: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))

        Text(
            text = "Universiti Malaya",
            color = Purple,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(30.dp))

        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(SuccessCircle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "Success",
                tint = SuccessTick,
                modifier = Modifier.size(32.dp)
            )
        }

        Spacer(Modifier.height(24.dp))

        Text(
            text = "Password reset\nsuccessful",
            color = Ink,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Your password has been updated.\nYou can now log in with your new password.",
            color = Grey,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(28.dp))

        BlackPillButton(text = "Back to login", onClick = onBackToLogin)

        Spacer(Modifier.height(14.dp))

        Text(
            text = "Use your new password the next time you log in.",
            color = Grey,
            fontSize = 9.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.weight(1f))

        FooterBlock(
            question = "Didn't make this change?",
            note = "Keep your password private to protect your account.",
            onContactIt = onContactIt
        )
    }
}

// =====================================================
// Shared Pieces
// =====================================================
@Composable
private fun BlackPillButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(24.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Ink,
            contentColor = Color.White
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        Text(text = text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FooterBlock(question: String, note: String, onContactIt: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(text = question, color = Grey, fontSize = 10.sp)
        Text(
            text = "Contact IT support",
            color = Purple,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.clickable { onContactIt() }
        )
        Spacer(Modifier.height(4.dp))
        Text(text = note, color = Grey, fontSize = 9.sp, textAlign = TextAlign.Center)
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 780)
@Composable
private fun ForgotPasswordPreview() = ForgotPasswordScreen()

@Preview(showBackground = true, widthDp = 390, heightDp = 780)
@Composable
private fun PasswordResetSuccessPreview() = PasswordResetSuccessScreen()