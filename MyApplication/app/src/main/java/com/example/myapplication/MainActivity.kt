package com.example.myapplication

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Firebase App Check (debug provider for emulator testing), needed by the Gemini AI assistant
        FirebaseApp.initializeApp(this)
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                // Stay logged in: skip the login screen if Firebase already has a signed-in user
                var isLoggedIn by remember { mutableStateOf(AuthRepository.isUserLoggedIn()) }

                if (isLoggedIn) {
                    MainAppContainer(
                        onSignOut = {
                            ClassAlertScheduler.cancelAll(this@MainActivity)   // no alerts after signing out
                            AuthRepository.logoutUser()
                            isLoggedIn = false
                        }
                    )
                } else {
                    // Login, sign up and forgot password
                    AuthNavigationFlow(onLoginSuccess = { isLoggedIn = true })
                }
            }
        }
    }
}

@Composable
fun MainAppContainer(onSignOut: () -> Unit = {}) {
    // App starts on Home. One bottom bar for the whole app (see AppBottomBar.kt)
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    // One class list shared by Home (next class) and Schedule (timetable)
    val classList = remember { mutableStateListOf(*getInitialClasses().toTypedArray()) }
    val context = LocalContext.current
    // Book background alerts before each class; re-booked whenever the timetable changes
    LaunchedEffect(classList.toList()) {
        ClassAlertScheduler.schedule(context, classList)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.White,
        bottomBar = {
            AppBottomBar(selected = selectedTab, onSelect = { selectedTab = it })
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                // Home: dashboard (conditions at UM, next class, alerts)
                AppTab.HOME -> HomeTab(
                    classList = classList,
                    onOpenSchedule = { selectedTab = AppTab.SCHEDULE },
                    onOpenMap = { selectedTab = AppTab.MAP }
                )
                // Schedule: timetable module (add, view and delete classes)
                AppTab.SCHEDULE -> TimetableFeatureContainer(classList)
                // AI Assistant: Gemini chat (AIAssistantScreen.kt)
                AppTab.AI_ASSISTANT -> AIAssistantScreen()
                // Map module: map + report hazard flow, with live Firestore reports
                AppTab.MAP -> AppNavigation()
                // Profile: name, password reset, notification settings, sign out
                AppTab.PROFILE -> ProfileScreen(onSignOut = onSignOut)
            }
        }
    }
}

// Placeholder for tabs whose module isn't built yet
@Composable
fun ComingSoon(name: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("$name is coming soon", color = Color.Gray)
    }
}

@Composable
fun TimetableFeatureContainer(
    classList: SnapshotStateList<ClassItem> = remember { mutableStateListOf(*getInitialClasses().toTypedArray()) }
) {
    var showAddScreen by remember { mutableStateOf(false) }

    if (showAddScreen) {
        AddClassScreen(
            onBackToTimetable = { showAddScreen = false },
            onSaveClass = { newClass ->
                classList.add(newClass)
                showAddScreen = false
            }
        )
    } else {
        TimetableScreen(
            classes = classList,
            onBackClick = { },
            onAddNewClassClick = { showAddScreen = true },
            onDeleteClass = { classId ->
                classList.removeIf { it.id == classId }
            }
        )
    }
}
