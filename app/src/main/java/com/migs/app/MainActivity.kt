package com.migs.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp

private enum class MigsTab(val label: String, val mark: String) {
    CHATS("Чаты", "✉"),
    CALLS("Звонки", "☎"),
    PROFILE("Профиль", "●")
}

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val vault = AccountVault(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var username by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }
                var message by remember { mutableStateOf("Личный мессенджер начинается здесь.") }
                var loggedIn by remember { mutableStateOf(false) }
                var selectedTab by remember { mutableStateOf(MigsTab.CHATS) }

                Surface(Modifier.fillMaxSize()) {
                    if (!loggedIn) {
                        AuthScreen(
                            username = username,
                            onUsernameChange = { username = it },
                            password = password,
                            onPasswordChange = { password = it },
                            hasAccount = vault.hasAccount(),
                            message = message,
                            onSubmit = {
                                try {
                                    if (vault.hasAccount()) {
                                        loggedIn = vault.authenticate(username, password.toCharArray())
                                        message = if (loggedIn) "Вход выполнен." else "Неверный логин или пароль."
                                    } else {
                                        vault.create(username, password.toCharArray())
                                        loggedIn = true
                                        message = "Аккаунт создан в зашифрованном хранилище устройства."
                                    }
                                    password = ""
                                } catch (e: Exception) {
                                    password = ""
                                    message = e.message ?: "Не удалось открыть хранилище аккаунта."
                                }
                            }
                        )
                    } else {
                        Scaffold(
                            topBar = {
                                TopAppBar(
                                    title = {
                                        Column {
                                            Text("Migs")
                                            Text(
                                                selectedTab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                )
                            },
                            bottomBar = {
                                NavigationBar {
                                    MigsTab.entries.forEach { tab ->
                                        NavigationBarItem(
                                            selected = selectedTab == tab,
                                            onClick = { selectedTab = tab },
                                            icon = { Text(tab.mark) },
                                            label = { Text(tab.label) }
                                        )
                                    }
                                }
                            }
                        ) { padding ->
                            when (selectedTab) {
                                MigsTab.CHATS -> EmptySection(
                                    modifier = Modifier.padding(padding),
                                    title = "Ваши чаты",
                                    description = "Здесь будут личные переписки и групповые чаты. Для доставки сообщений нужно подключить сервер."
                                )
                                MigsTab.CALLS -> EmptySection(
                                    modifier = Modifier.padding(padding),
                                    title = "Звонки",
                                    description = "Голосовые и видеозвонки пока не подключены."
                                )
                                MigsTab.PROFILE -> ProfileScreen(
                                    modifier = Modifier.padding(padding),
                                    username = username,
                                    onSignOut = { loggedIn = false; selectedTab = MigsTab.CHATS }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthScreen(
    username: String,
    onUsernameChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    hasAccount: Boolean,
    message: String,
    onSubmit: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Migs", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text(if (hasAccount) "Вход на этом устройстве" else "Создание локального аккаунта")
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = username,
            onValueChange = onUsernameChange,
            label = { Text("Логин") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = { Text("Пароль") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onSubmit, modifier = Modifier.fillMaxWidth(), enabled = username.isNotBlank() && password.isNotEmpty()) {
            Text(if (hasAccount) "Войти" else "Создать аккаунт")
        }
        Spacer(Modifier.height(16.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(20.dp))
        Text(
            "Ранний прототип · переписки и звонки ещё не подключены.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptySection(modifier: Modifier = Modifier, title: String, description: String) {
    Column(
        modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProfileScreen(modifier: Modifier = Modifier, username: String, onSignOut: () -> Unit) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Профиль", style = MaterialTheme.typography.headlineMedium)
        Text("Логин: $username", style = MaterialTheme.typography.bodyLarge)
        Text(
            "Данные аккаунта хранятся в зашифрованном файле приложения. Сейчас аккаунт существует только на этом устройстве.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(onClick = onSignOut) { Text("Выйти") }
    }
}
