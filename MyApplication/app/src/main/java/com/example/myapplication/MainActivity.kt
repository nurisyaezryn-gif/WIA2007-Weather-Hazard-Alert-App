package com.example.myapplication

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                var isLoggedIn by remember {
                    mutableStateOf(AuthRepository.isUserLoggedIn())
                }

                if (isLoggedIn) {
                    MainAppContainer(
                        onLogoutClick = {
                            AuthRepository.logoutUser()
                            isLoggedIn = false
                        }
                    )
                } else {
                    AuthNavigationFlow(
                        onLoginSuccess = { isLoggedIn = true }
                    )
                }
            }
        }
    }
}

@Composable
fun MainAppContainer(
    onLogoutClick: () -> Unit = {}
) {
    // App starts on Home. One bottom bar for the whole app (Figma design, see AppBottomBar.kt)
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.White,
        bottomBar = {
            AppBottomBar(selected = selectedTab, onSelect = { selectedTab = it })
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                // Home: timetable module (add, view and delete classes)
                AppTab.HOME -> TimetableFeatureContainer()
                // AI Assistant: module not built yet
                AppTab.AI_ASSISTANT -> ComingSoon("AI Assistant")
                // Map module: map + report hazard flow, with live Firestore reports
                AppTab.MAP -> AppNavigation()
                // Profile: Log out button
                AppTab.PROFILE -> ProfileScreen(onLogoutClick = onLogoutClick)
            }
        }
    }
}

@Composable
fun ProfileScreen(onLogoutClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Profile is coming soon", color = Color.Gray)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onLogoutClick,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF111111),
                contentColor = Color.White
            ),
            modifier = Modifier.height(48.dp)
        ) {
            Text(
                text = "Log out",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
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
fun TimetableFeatureContainer() {
    val classList = remember { mutableStateListOf(*getInitialClasses().toTypedArray()) }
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
