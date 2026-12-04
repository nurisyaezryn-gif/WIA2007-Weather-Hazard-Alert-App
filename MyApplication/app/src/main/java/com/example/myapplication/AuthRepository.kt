package com.example.myapplication

import com.google.firebase.auth.FirebaseAuth

object AuthRepository {
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    fun isValidUmEmail(email: String): Boolean {
        val clean = email.trim().lowercase()
        return clean.endsWith("@siswa.um.edu.my") || clean.endsWith("@um.edu.my")
    }

    fun loginUser(
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanEmail = email.trim()

        if (cleanEmail.isEmpty() || password.isEmpty()) {
            onError("Please enter both your university email and password.")
            return
        }

        if (!isValidUmEmail(cleanEmail)) {
            onError("Please use a valid Universiti Malaya email (@siswa.um.edu.my).")
            return
        }

        auth.signInWithEmailAndPassword(cleanEmail, password)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Login failed. Please check your credentials.")
            }
    }

    fun sendPasswordReset(
        email: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanEmail = email.trim()

        if (!isValidUmEmail(cleanEmail)) {
            onError("Please enter a valid Universiti Malaya email (@siswa.um.edu.my).")
            return
        }

        auth.sendPasswordResetEmail(cleanEmail)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Could not send password reset email.")
            }
    }
}