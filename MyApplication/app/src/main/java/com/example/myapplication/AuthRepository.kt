package com.example.myapplication

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

object AuthRepository {
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    fun isValidUmEmail(email: String): Boolean {
        val clean = email.trim().lowercase()
        return clean.endsWith("@siswa.um.edu.my") && clean.length > "@siswa.um.edu.my".length
    }

    fun registerUser(
        fullName: String,
        matricNo: String,
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanEmail = email.trim()

        if (fullName.isBlank() || matricNo.isBlank() || cleanEmail.isEmpty() || password.isEmpty()) {
            onError("Please fill in all fields.")
            return
        }

        if (!isValidUmEmail(cleanEmail)) {
            onError("Only @siswa.um.edu.my emails are allowed.")
            return
        }

        if (password.length < 6) {
            onError("Password must be at least 6 characters.")
            return
        }

        auth.createUserWithEmailAndPassword(cleanEmail, password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid ?: return@addOnSuccessListener
                // Also save the name on the Firebase account, so the Profile tab shows it
                result.user?.updateProfile(userProfileChangeRequest { displayName = fullName.trim() })
                val userProfile = hashMapOf(
                    "uid" to uid,
                    "fullName" to fullName.trim(),
                    "matricNo" to matricNo.trim().uppercase(),
                    "email" to cleanEmail,
                    "createdAt" to FieldValue.serverTimestamp()
                )

                db.collection("users")
                    .document(uid)
                    .set(userProfile)
                    .addOnSuccessListener { onSuccess() }
                    .addOnFailureListener { e ->
                        onError(e.localizedMessage ?: "Account created, but failed to save profile.")
                    }
            }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Sign up failed.")
            }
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

    fun isUserLoggedIn(): Boolean {
        return auth.currentUser != null
    }

    fun logoutUser() {
        auth.signOut()
    }
}