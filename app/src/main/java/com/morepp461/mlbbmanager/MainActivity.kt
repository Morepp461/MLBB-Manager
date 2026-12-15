package com.morepp461.mlbbmanager

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Canvas = Color(0xFF101116)
private val Panel = Color(0xFF1A1C24)
private val PanelRaised = Color(0xFF222530)
private val Accent = Color(0xFFE34B4B)
private val Muted = Color(0xFF9A9EAA)
private val White = Color(0xFFF4F5F7)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        careerStore = CareerStore(this)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Canvas) {
                    ManagerApp(careerStore)
                }
            }
        }
    }

    private lateinit var careerStore: CareerStore

    override fun onDestroy() {
        if (::careerStore.isInitialized) careerStore.close()
        super.onDestroy()
    }
}

@Composable
private fun ManagerApp(store: CareerStore) {
    var career by remember { mutableStateOf<Career?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var selectedPage by remember { mutableStateOf("Dashboard") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(store) {
        runCatching { withContext(Dispatchers.IO) { store.loadCareer() } }
            .onSuccess {
                career = it
                showCreate = it == null
            }
            .onFailure {
                AppLogger.error("Failed to load local career metadata", it)
                errorMessage = "Local career data could not be loaded. Your existing data was not overwritten."
            }
    }

    Row(Modifier.fillMaxSize().background(Canvas)) {
        Column(
            Modifier.width(190.dp).fillMaxHeight().background(Panel).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("MLBB", color = Accent, fontSize = 15.sp, fontWeight = FontWeight.Black)
            Text("MANAGER", color = White, fontSize = 23.sp, fontWeight = FontWeight.Black)
            Text("ESPORTS MANAGEMENT", color = Muted, fontSize = 9.sp, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(12.dp))
            Divider(color = PanelRaised)
            listOf("Dashboard", "Inbox", "Squad", "Academy", "Tactics", "Training", "Transfers", "Scouting", "Staff", "Competitions", "Finances", "Organization", "World", "History").forEach { page ->
                TextButton(
                    onClick = { selectedPage = page },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = if (selectedPage == page) White else Muted)
                ) {
                    Text(if (selectedPage == page) "▌  $page" else "   $page", modifier = Modifier.fillMaxWidth(), fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("BUILD 0.1.0 • OFFLINE", color = Muted, fontSize = 9.sp)
        }

        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(selectedPage.uppercase(), color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Your organization. Your decisions. Your legacy.", color = Muted, fontSize = 12.sp)
                }
                Text("● LOCAL SAVE", color = Color(0xFF79C99A), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(18.dp))
            errorMessage?.let { message ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF3A2226))) {
                    Text(message, color = White, modifier = Modifier.padding(12.dp), fontSize = 12.sp)
                }
                Spacer(Modifier.height(10.dp))
            }
            if (selectedPage == "Dashboard") {
                if (career == null) {
                    EmptyCareerCard(onCreate = { showCreate = true })
                } else {
                    Dashboard(career = career!!, onNewCareer = { showCreate = true })
                }
            } else {
                PlaceholderPage(selectedPage)
            }
        }
    }

    if (showCreate) {
        CreateCareerDialog(
            onDismiss = { showCreate = false },
            onCreate = { manager, organization, difficulty ->
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            store.createCareer(manager, organization, difficulty)
                        }
                    }.onSuccess {
                        career = it
                        errorMessage = null
                        selectedPage = "Dashboard"
                        showCreate = false
                    }.onFailure {
                        AppLogger.error("Failed to create local career metadata", it)
                        errorMessage = "Career could not be saved. Check available device storage and try again."
                    }
                }
            }
        )
    }
}

@Composable
private fun EmptyCareerCard(onCreate: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("NO ACTIVE CAREER", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("Build your esports legacy.", color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("Start a new career as a General Manager. Your world and saves stay on this device.", color = Muted, fontSize = 13.sp)
            Button(onClick = onCreate, colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                Text("CREATE NEW CAREER", color = White)
            }
        }
    }
}

@Composable
private fun Dashboard(career: Career, onNewCareer: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
        StatCard("CAREER", career.managerName, career.difficulty, Modifier.weight(1.2f))
        StatCard("ORGANIZATION", career.organizationName, "New career • Season 1", Modifier.weight(1.2f))
        StatCard("NEXT MATCH", "No fixture yet", "Competition setup is coming next", Modifier.weight(1f))
    }
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
        Card(Modifier.weight(1.5f).height(210.dp), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MANAGER BRIEFING", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Welcome to the front office.", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Your first task is to establish the organization, staff structure, roster and competition environment. The career foundation is saved locally.", color = Muted, fontSize = 13.sp)
                Text("DATABASE: NOT CONFIGURED", color = Color(0xFFE7B96B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Card(Modifier.weight(1f).height(210.dp), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("QUICK ACTIONS", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = onNewCareer) { Text("Create another career", color = White) }
                Text("Save data is stored locally. Export and restore will be added with the save manager.", color = Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    Card(modifier.height(112.dp), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(value, color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun PlaceholderPage(page: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("$page module", color = White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("This module is reserved in the navigation architecture. Its domain workflow will be implemented in the corresponding development phase.", color = Muted, fontSize = 13.sp)
            Text("No simulated data is shown as real data.", color = Color(0xFFE7B96B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CreateCareerDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String) -> Unit
) {
    var manager by remember { mutableStateOf("") }
    var organization by remember { mutableStateOf("") }
    var difficulty by remember { mutableStateOf("Medium") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelRaised,
        title = { Text("Create career", color = White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = manager, onValueChange = { manager = it }, label = { Text("GM name") }, singleLine = true)
                OutlinedTextField(value = organization, onValueChange = { organization = it }, label = { Text("Organization") }, singleLine = true)
                Text("Difficulty", color = White, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Noob", "Medium", "Proplayer", "God").forEach { option ->
                        Button(
                            onClick = { difficulty = option },
                            colors = ButtonDefaults.buttonColors(containerColor = if (difficulty == option) Accent else Panel)
                        ) { Text(option, fontSize = 10.sp) }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = manager.isNotBlank() && organization.isNotBlank(),
                onClick = { onCreate(manager.trim(), organization.trim(), difficulty) },
                colors = ButtonDefaults.buttonColors(containerColor = Accent)
            ) { Text("CREATE") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", color = Muted) } }
    )
}
