package com.example.myapplication

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

@Composable
fun NotificationProfilePanel(
    sampleClasses: List<ClassItem> = getInitialClasses(),
    showDebugTools: Boolean = false,
    showHeader: Boolean = true,          // false when shown inside Profile > Notifications
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefsStore = remember { NotificationPrefsStore(context) }
    val dedupeStore = remember { AlertDedupeStore(context) }

    var prefs by remember { mutableStateOf(prefsStore.load()) }
    var notificationsEnabled by remember { mutableStateOf(true) }

    fun hasSystemPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    var systemPermissionGranted by remember { mutableStateOf(hasSystemPermission()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemPermissionGranted = hasSystemPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        systemPermissionGranted = granted
        if (granted) {
            notificationsEnabled = true
            Toast.makeText(context, "Notifications enabled", Toast.LENGTH_SHORT).show()
        } else {
            notificationsEnabled = false
            Toast.makeText(context, "Notification permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    fun handleMasterToggle(enable: Boolean) {
        if (!enable) {
            notificationsEnabled = false
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !systemPermissionGranted) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationsEnabled = true
        }
    }

    fun update(next: ProfileNotificationPrefs) {
        prefs = next
        prefsStore.save(next)
    }

    fun trigger(input: ClassAlertInput, label: String) {
        val sent = ClassAlertNotifier.dispatchIfAllowed(context, input)
        val toastText = if (sent) "$label: sent" else "$label: skipped (off / duplicate / no permission)"
        Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
    }

    val targetClass = sampleClasses.firstOrNull()
    val showCategoryToggles = notificationsEnabled && systemPermissionGranted

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFFAFAFA))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        if (showHeader) {
            // Big header matching TimetableScreen
            Text(
                text = "Profile",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF141414)
            )
            Text(
                text = "Manage your account and app settings.",
                fontSize = 14.sp,
                color = Color.Gray
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Small section title
            Text(
                text = "Settings",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF141414)
            )

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Notifications card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToggleRow(
                    label = "Notifications",
                    checked = showCategoryToggles,
                    onCheckedChange = ::handleMasterToggle
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !systemPermissionGranted) {
                    Text(
                        text = "Turn on to allow notification permission and customize alerts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }

                AnimatedVisibility(visible = showCategoryToggles) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        ToggleRow("Flood", prefs.floodEnabled) { update(prefs.copy(floodEnabled = it)) }
                        ToggleRow("Closures", prefs.closuresEnabled) { update(prefs.copy(closuresEnabled = it)) }
                        ToggleRow("Rain", prefs.rainEnabled) { update(prefs.copy(rainEnabled = it)) }

                        ToggleRow("Haze", prefs.hazeEnabled) { update(prefs.copy(hazeEnabled = it)) }
                        ToggleRow("Heat and UV", prefs.heatUvEnabled) { update(prefs.copy(heatUvEnabled = it)) }
                        ToggleRow("10-minute class reminder", prefs.tenMinReminderEnabled) {
                            update(prefs.copy(tenMinReminderEnabled = it))
                        }
                    }
                }
            }
        }

        if (showDebugTools && showCategoryToggles && targetClass != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    trigger(
                        ClassAlertInput(
                            classId = targetClass.id,
                            courseTitle = targetClass.courseNameAndCode,
                            day = targetClass.day,
                            startTime = "10:30",
                            venue = targetClass.venue,
                            activeHazardKeys = listOf("rain", "haze")
                        ),
                        "Combined alert"
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Test Combined Alert (Rain + Haze)")
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    trigger(
                        ClassAlertInput(
                            classId = targetClass.id,
                            courseTitle = targetClass.courseNameAndCode,
                            day = targetClass.day,
                            startTime = targetClass.startTime,
                            venue = targetClass.venue,
                            activeHazardKeys = listOf("flood", "closures")
                        ),
                        "Urgent alert"
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Test Urgent Alert (Flood + Closures)")
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    trigger(
                        ClassAlertInput(
                            classId = targetClass.id,
                            courseTitle = targetClass.courseNameAndCode,
                            day = targetClass.day,
                            startTime = targetClass.startTime,
                            venue = targetClass.venue,
                            activeHazardKeys = emptyList(),
                            isTenMinReminder = true
                        ),
                        "10-min reminder"
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Test 10-Min Reminder")
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Background tests: the real scheduled job, run 1 minute from now (you can close the app)
            Spacer(modifier = Modifier.height(16.dp))
            Text("Background (automatic) alerts", fontWeight = FontWeight.Bold, color = Color(0xFF141414))
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    ClassAlertScheduler.scheduleTest(context, targetClass, 1, listOf("rain"))
                    Toast.makeText(context, "Background rain alert booked for 1 minute from now", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Background Test: Rain Alert in 1 Min")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    ClassAlertScheduler.scheduleTest(context, targetClass, 1, emptyList())
                    Toast.makeText(context, "Real-weather check booked for 1 minute from now", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Background Test: Real Weather in 1 Min")
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = {
                    dedupeStore.clearClass(targetClass.id)
                    Toast.makeText(context, "Dedupe cleared for demo", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Reset Dedupe for Demo")
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFF141414))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}