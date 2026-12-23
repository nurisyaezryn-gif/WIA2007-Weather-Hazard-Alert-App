package com.example.myapplication

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.userProfileChangeRequest

// Colours from the Figma "Profile" frame (same palette as the map screens)
private val ProfileBg = Color(0xFFFBFBFD)
private val ProfileInk = Color(0xFF070705)
private val ProfileGrey = Color(0xFF74797D)
private val ProfilePurple = Color(0xFF7050BB)
private val ProfileLavender = Color(0xFFE9E5FA)
private val IconTileBg = Color(0xFFF3F0FC)
private val CardBorder = Color(0xFFE6E6EA)

// Alert switches live in NotificationProfilePanel (saved by NotificationPrefsStore),
// so Profile and the notification engine use one set of settings.

@Composable
fun ProfileScreen(onSignOut: () -> Unit = {}) {
    val inPreview = LocalInspectionMode.current
    val user = if (inPreview) null else FirebaseAuth.getInstance().currentUser
    val email = user?.email ?: "name@siswa.um.edu.my"

    // Display name: the saved name, or the part of the email before "@"
    var name by remember {
        mutableStateOf(user?.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@").ifBlank { "Student" })
    }

    var showEditName by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var showSignOut by remember { mutableStateOf(false) }

    // ---------- Pop-ups ----------
    if (showEditName) {
        var draft by remember { mutableStateOf(name) }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEditName = false },
            title = { Text("Personal information") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 40) draft = it },
                        label = { Text("Name") },
                        singleLine = true
                    )
                    Text("Email: $email", fontSize = 12.sp, color = ProfileGrey)
                    Text("Campus: Universiti Malaya", fontSize = 12.sp, color = ProfileGrey)
                    error?.let { Text(it, fontSize = 12.sp, color = Color(0xFFB3261E)) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = draft.isNotBlank(),
                    onClick = {
                        val newName = draft.trim()
                        if (user == null) { name = newName; showEditName = false; return@TextButton }
                        // Saves the name in the Firebase account, so it stays after signing in again
                        user.updateProfile(userProfileChangeRequest { displayName = newName })
                            .addOnSuccessListener { name = newName; showEditName = false }
                            .addOnFailureListener { error = "Could not save. Check your connection." }
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditName = false }) { Text("Cancel") } }
        )
    }

    if (showPassword) {
        var message by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPassword = false },
            title = { Text("Password & security") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("We'll send a link to $email to set a new password.", fontSize = 14.sp)
                    message?.let { Text(it, fontSize = 12.sp, color = ProfilePurple) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    AuthRepository.sendPasswordReset(
                        email = email,
                        onSuccess = { message = "Link sent. Check your UM inbox." },
                        onError = { message = it }
                    )
                }) { Text("Send reset link") }
            },
            dismissButton = { TextButton(onClick = { showPassword = false }) { Text("Close") } }
        )
    }

    if (showSignOut) {
        AlertDialog(
            onDismissRequest = { showSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("You'll need your UM email and password to sign in again.") },
            confirmButton = {
                TextButton(onClick = { showSignOut = false; onSignOut() }) { Text("Sign out") }
            },
            dismissButton = { TextButton(onClick = { showSignOut = false }) { Text("Cancel") } }
        )
    }

    // ---------- Notifications sub-screen (Profile > Notifications) ----------
    if (showNotifications) {
        BackHandler { showNotifications = false }   // phone back button returns to Profile
        Column(Modifier.fillMaxSize().background(ProfileBg)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 20.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { showNotifications = false },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Profile", tint = ProfileInk)
                }
                Text("Notifications", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ProfileInk)
            }
            Text(
                "Choose which alerts you get before class.",
                Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
                fontSize = 13.sp, color = ProfileGrey
            )
            NotificationProfilePanel(showHeader = false, modifier = Modifier.weight(1f))
        }
        return
    }

    // ---------- Screen ----------
    Column(
        Modifier
            .fillMaxSize()
            .background(ProfileBg)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top line: location and DEMO tag
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.LocationOn, null, tint = ProfilePurple, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Universiti Malaya", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ProfilePurple)
                }
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(ProfileLavender)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("DEMO", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ProfilePurple)
                }
            }

            Text("Profile", fontSize = 39.sp, fontWeight = FontWeight.Bold, color = ProfileInk)

            // Name card
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(ProfileLavender)
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(name, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = ProfileInk)
                    Text("Universiti Malaya", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ProfilePurple)
                }
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable { showEditName = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit name", tint = ProfilePurple)
                }
            }

            Spacer(Modifier.height(4.dp))
            SectionTitle("Account")
            SettingsGroup {
                SettingsRow(Icons.Outlined.Person, "Personal information", "Name and campus") { showEditName = true }
                HorizontalDivider(color = CardBorder)
                SettingsRow(Icons.Outlined.Lock, "Password & security", "Manage your password") { showPassword = true }
            }

            Spacer(Modifier.height(4.dp))
            SectionTitle("Preferences")
            SettingsGroup {
                SettingsRow(Icons.Outlined.Notifications, "Notifications", "Choose your alerts") { showNotifications = true }
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { showSignOut = true },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = ProfileInk, contentColor = Color.White)
        ) {
            Text("Sign out", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(10.dp))
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ProfileInk)
}

// White rounded card with a thin border that holds one or more rows
@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(1.dp, CardBorder, RoundedCornerShape(20.dp))
    ) { content() }
}

@Composable
private fun SettingsRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(IconTileBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = ProfilePurple, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ProfileInk)
            Text(subtitle, fontSize = 13.sp, color = ProfileGrey)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = ProfileGrey)
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun ProfileScreenPreview() {
    MyApplicationTheme(darkTheme = false) { ProfileScreen() }
}
