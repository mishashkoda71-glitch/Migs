package com.migs.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MigsTab(val label: String, val mark: String) {
    CHATS("Чаты", "✉"), CALLS("Звонки", "☎"), PROFILE("Профиль", "●")
}

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val vault = AccountVault(this)
        val chatStore = ChatStore(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var username by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }
                var authMessage by remember { mutableStateOf("Личный мессенджер начинается здесь.") }
                var loggedIn by remember { mutableStateOf(false) }
                var selectedTab by remember { mutableStateOf(MigsTab.CHATS) }
                var chats by remember { mutableStateOf(chatStore.load()) }
                var selectedChatId by remember { mutableStateOf<String?>(null) }
                var showNewChat by remember { mutableStateOf(false) }
                var newChatName by remember { mutableStateOf("") }
                var chatError by remember { mutableStateOf("") }

                Surface(Modifier.fillMaxSize()) {
                    if (!loggedIn) {
                        AuthScreen(
                            username, { username = it }, password, { password = it },
                            vault.hasAccount(), authMessage,
                            onSubmit = {
                                try {
                                    if (vault.hasAccount()) {
                                        loggedIn = vault.authenticate(username, password.toCharArray())
                                        authMessage = if (loggedIn) "Вход выполнен." else "Неверный логин или пароль."
                                    } else {
                                        vault.create(username, password.toCharArray())
                                        loggedIn = true
                                        authMessage = "Аккаунт создан на этом устройстве."
                                    }
                                    password = ""
                                } catch (e: Exception) {
                                    password = ""
                                    authMessage = e.message ?: "Не удалось открыть хранилище аккаунта."
                                }
                            }
                        )
                    } else {
                        val activeChat = chats.firstOrNull { it.id == selectedChatId }
                        Scaffold(
                            topBar = {
                                TopAppBar(
                                    title = {
                                        Column {
                                            Text(activeChat?.title ?: "Migs")
                                            Text(
                                                if (activeChat != null) "Локальная переписка" else selectedTab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    navigationIcon = {
                                        if (activeChat != null) {
                                            TextButton(onClick = { selectedChatId = null }) { Text("Назад") }
                                        }
                                    },
                                    actions = {
                                        if (selectedTab == MigsTab.CHATS && activeChat == null) {
                                            TextButton(onClick = { showNewChat = true }) { Text("＋ Чат") }
                                        }
                                    }
                                )
                            },
                            bottomBar = {
                                if (activeChat == null) {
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
                            }
                        ) { padding ->
                            if (activeChat != null) {
                                ChatConversation(
                                    modifier = Modifier.padding(padding),
                                    chat = activeChat,
                                    onSend = { text ->
                                        try {
                                            chats = chatStore.send(activeChat.id, text)
                                            chatError = ""
                                        } catch (e: Exception) {
                                            chatError = e.message ?: "Ошибка сохранения."
                                        }
                                    },
                                    error = chatError
                                )
                            } else {
                                when (selectedTab) {
                                    MigsTab.CHATS -> ChatList(
                                        modifier = Modifier.padding(padding),
                                        chats = chats,
                                        onOpen = { selectedChatId = it.id },
                                        onCreate = { showNewChat = true }
                                    )
                                    MigsTab.CALLS -> EmptySection(
                                        Modifier.padding(padding), "Звонки",
                                        "Голосовые и видеозвонки пока не подключены."
                                    )
                                    MigsTab.PROFILE -> ProfileScreen(
                                        Modifier.padding(padding), username,
                                        onSignOut = { loggedIn = false; selectedTab = MigsTab.CHATS }
                                    )
                                }
                            }
                        }

                        if (showNewChat) {
                            AlertDialog(
                                onDismissRequest = { showNewChat = false; newChatName = ""; chatError = "" },
                                title = { Text("Новый чат") },
                                text = {
                                    Column {
                                        OutlinedTextField(
                                            value = newChatName,
                                            onValueChange = { newChatName = it },
                                            label = { Text("Имя собеседника") },
                                            singleLine = true
                                        )
                                        if (chatError.isNotBlank()) {
                                            Text(chatError, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = {
                                        try {
                                            chats = chatStore.createChat(newChatName)
                                            selectedChatId = chats.first().id
                                            showNewChat = false
                                            newChatName = ""
                                            chatError = ""
                                        } catch (e: Exception) {
                                            chatError = e.message ?: "Не удалось создать чат."
                                        }
                                    }) { Text("Создать") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showNewChat = false; newChatName = ""; chatError = "" }) {
                                        Text("Отмена")
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthScreen(
    username: String, onUsernameChange: (String) -> Unit,
    password: String, onPasswordChange: (String) -> Unit,
    hasAccount: Boolean, message: String, onSubmit: () -> Unit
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
        OutlinedTextField(username, onUsernameChange, label = { Text("Логин") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            password, onPasswordChange, label = { Text("Пароль") }, singleLine = true,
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
        Text("Прототип · переписки пока хранятся только на этом устройстве.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ChatList(modifier: Modifier, chats: List<LocalChat>, onOpen: (LocalChat) -> Unit, onCreate: () -> Unit) {
    if (chats.isEmpty()) {
        Column(
            modifier.fillMaxSize().padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Пока нет чатов", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text("Создай первый чат. Пока сообщения сохраняются локально на этом устройстве.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onCreate) { Text("Создать чат") }
        }
    } else {
        LazyColumn(modifier.fillMaxSize()) {
            items(chats, key = { it.id }) { chat ->
                ListItem(
                    headlineContent = { Text(chat.title) },
                    supportingContent = { Text(chat.messages.lastOrNull()?.text ?: "Нет сообщений") },
                    leadingContent = { Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            Text(chat.title.take(1).uppercase(), style = MaterialTheme.typography.titleLarge)
                        }
                    } },
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider()
                TextButton(onClick = { onOpen(chat) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть чат") }
            }
        }
    }
}

@Composable
private fun ChatConversation(modifier: Modifier, chat: LocalChat, onSend: (String) -> Unit, error: String) {
    var draft by remember(chat.id) { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(12.dp)) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), reverseLayout = false) {
            items(chat.messages, key = { it.id }) { message ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = if (message.mine) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (message.mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(Modifier.widthIn(max = 300.dp).padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(message.text, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.createdAt)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft, onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Сообщение") },
                maxLines = 4
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onSend(draft); draft = "" }, enabled = draft.isNotBlank()) { Text("➤") }
        }
    }
}

@Composable
private fun EmptySection(modifier: Modifier = Modifier, title: String, description: String) {
    Column(modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProfileScreen(modifier: Modifier = Modifier, username: String, onSignOut: () -> Unit) {
    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Профиль", style = MaterialTheme.typography.headlineMedium)
        Text("Логин: $username", style = MaterialTheme.typography.bodyLarge)
        Text(
            "Аккаунт и локальные переписки хранятся на этом устройстве. Для синхронизации между пользователями потребуется сервер.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(onClick = onSignOut) { Text("Выйти") }
    }
}
