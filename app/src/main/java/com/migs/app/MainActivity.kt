package com.migs.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private enum class MigsTab(val label: String, val mark: String) {
    CHATS("Чаты", "✉"), CALLS("Звонки", "☎"), PROFILE("Профиль", "●")
}

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val api = MigsApi()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val scope = rememberCoroutineScope()
                var username by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }
                var isRegister by remember { mutableStateOf(true) }
                var token by remember { mutableStateOf<String?>(null) }
                var currentUsername by remember { mutableStateOf("") }
                var currentUserId by remember { mutableStateOf<String?>(null) }
                var authBusy by remember { mutableStateOf(false) }
                var authMessage by remember { mutableStateOf("Создай аккаунт Migs или войди в существующий.") }
                var selectedTab by remember { mutableStateOf(MigsTab.CHATS) }
                var chats by remember { mutableStateOf(emptyList<MigsApi.RemoteConversation>()) }
                var messages by remember { mutableStateOf(emptyList<MigsApi.RemoteMessage>()) }
                var selectedChat by remember { mutableStateOf<MigsApi.RemoteConversation?>(null) }
                var showNewChat by remember { mutableStateOf(false) }
                var newChatName by remember { mutableStateOf("") }
                var chatError by remember { mutableStateOf("") }
                var busy by remember { mutableStateOf(false) }

                suspend fun refreshChats() {
                    val session = token ?: return
                    chats = api.listConversations(session)
                }
                suspend fun openChat(chat: MigsApi.RemoteConversation) {
                    selectedChat = chat
                    chatError = ""
                    try { messages = api.getMessages(token!!, chat.id) }
                    catch (e: Exception) { chatError = e.message ?: "Не удалось загрузить сообщения." }
                }

                Surface(Modifier.fillMaxSize()) {
                    if (token == null) {
                        AuthScreen(
                            username = username, onUsernameChange = { username = it },
                            password = password, onPasswordChange = { password = it },
                            isRegister = isRegister, onModeChange = { isRegister = it },
                            busy = authBusy, message = authMessage,
                            onSubmit = {
                                scope.launch {
                                    authBusy = true
                                    authMessage = "Подключаемся к Migs..."
                                    try {
                                        val session = if (isRegister) api.register(username.trim(), password)
                                            else api.login(username.trim(), password)
                                        token = session.accessToken
                                        currentUsername = session.username
                                        currentUserId = session.userId
                                        password = ""
                                        selectedTab = MigsTab.CHATS
                                        chats = api.listConversations(session.accessToken)
                                        authMessage = ""
                                    } catch (e: Exception) {
                                        authMessage = e.message ?: "Не удалось подключиться к серверу."
                                    } finally { authBusy = false }
                                }
                            }
                        )
                    } else {
                        val activeChat = selectedChat
                        Scaffold(
                            topBar = {
                                TopAppBar(
                                    title = {
                                        Column {
                                            Text(activeChat?.peerUsername ?: "Migs")
                                            Text(
                                                if (activeChat != null) "Сетевой диалог" else selectedTab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    navigationIcon = {
                                        if (activeChat != null) TextButton(onClick = {
                                            selectedChat = null; messages = emptyList(); chatError = ""
                                        }) { Text("Назад") }
                                    },
                                    actions = {
                                        if (activeChat == null && selectedTab == MigsTab.CHATS) {
                                            TextButton(onClick = {
                                                scope.launch {
                                                    busy = true
                                                    try { refreshChats(); chatError = "" }
                                                    catch (e: Exception) { chatError = e.message ?: "Ошибка обновления." }
                                                    finally { busy = false }
                                                }
                                            }) { Text("Обновить") }
                                            TextButton(onClick = { showNewChat = true }) { Text("＋ Чат") }
                                        } else if (activeChat != null) {
                                            TextButton(onClick = { scope.launch { openChat(activeChat) } }) { Text("↻") }
                                        }
                                    }
                                )
                            },
                            bottomBar = {
                                if (activeChat == null) NavigationBar {
                                    MigsTab.entries.forEach { tab ->
                                        NavigationBarItem(
                                            selected = selectedTab == tab,
                                            onClick = { selectedTab = tab },
                                            icon = { Text(tab.mark) }, label = { Text(tab.label) }
                                        )
                                    }
                                }
                            }
                        ) { padding ->
                            when {
                                activeChat != null -> RemoteConversationScreen(
                                    modifier = Modifier.padding(padding), messages = messages,
                                    myUserId = currentUserId, busy = busy, error = chatError,
                                    onSend = { body ->
                                        scope.launch {
                                            busy = true
                                            try {
                                                api.sendMessage(token!!, activeChat.id, body)
                                                messages = api.getMessages(token!!, activeChat.id)
                                                refreshChats()
                                                chatError = ""
                                            } catch (e: Exception) {
                                                chatError = e.message ?: "Не удалось отправить сообщение."
                                            } finally { busy = false }
                                        }
                                    }
                                )
                                selectedTab == MigsTab.CHATS -> RemoteChatList(
                                    modifier = Modifier.padding(padding), chats = chats,
                                    error = chatError, busy = busy,
                                    onOpen = { chat -> scope.launch { openChat(chat) } },
                                    onCreate = { showNewChat = true }
                                )
                                selectedTab == MigsTab.CALLS -> EmptySection(
                                    Modifier.padding(padding), "Звонки",
                                    "Голосовые и видеозвонки пока не подключены."
                                )
                                else -> ProfileScreen(
                                    Modifier.padding(padding), currentUsername,
                                    onSignOut = {
                                        token = null; currentUsername = ""; currentUserId = null; chats = emptyList()
                                        messages = emptyList(); selectedChat = null
                                        password = ""; username = ""; isRegister = false
                                    }
                                )
                            }
                        }

                        if (showNewChat) {
                            AlertDialog(
                                onDismissRequest = { showNewChat = false; newChatName = ""; chatError = "" },
                                title = { Text("Новый диалог") },
                                text = {
                                    Column {
                                        OutlinedTextField(
                                            value = newChatName, onValueChange = { newChatName = it },
                                            label = { Text("Логин собеседника") }, singleLine = true
                                        )
                                        if (chatError.isNotBlank()) Text(chatError, color = MaterialTheme.colorScheme.error)
                                    }
                                },
                                confirmButton = {
                                    TextButton(enabled = !busy, onClick = {
                                        scope.launch {
                                            busy = true
                                            try {
                                                val id = api.createDirectConversation(token!!, newChatName.trim())
                                                val refreshed = api.listConversations(token!!)
                                                chats = refreshed
                                                val chat = refreshed.first { it.id == id }
                                                selectedChat = chat
                                                messages = api.getMessages(token!!, id)
                                                showNewChat = false; newChatName = ""; chatError = ""
                                            } catch (e: Exception) {
                                                chatError = e.message ?: "Не удалось создать диалог."
                                            } finally { busy = false }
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
    isRegister: Boolean, onModeChange: (Boolean) -> Unit,
    busy: Boolean, message: String, onSubmit: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Migs", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text(if (isRegister) "Создание аккаунта" else "Вход в аккаунт")
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(username, onUsernameChange, label = { Text("Логин (3–24 символа)") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(password, onPasswordChange, label = { Text("Пароль (от 8 символов)") },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        Button(onClick = onSubmit, enabled = !busy && username.isNotBlank() && password.length >= 8,
            modifier = Modifier.fillMaxWidth()) {
            Text(if (busy) "Подключение..." else if (isRegister) "Зарегистрироваться" else "Войти")
        }
        TextButton(onClick = { onModeChange(!isRegister) }, enabled = !busy) {
            Text(if (isRegister) "Уже есть аккаунт? Войти" else "Нет аккаунта? Регистрация")
        }
        Spacer(Modifier.height(12.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(16.dp))
        Text("Аккаунт Migs работает через сервер и доступен с разных устройств.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RemoteChatList(
    modifier: Modifier, chats: List<MigsApi.RemoteConversation>, error: String,
    busy: Boolean, onOpen: (MigsApi.RemoteConversation) -> Unit, onCreate: () -> Unit
) {
    Column(modifier.fillMaxSize()) {
        if (error.isNotBlank()) Text(error, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error)
        if (chats.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (busy) "Загрузка..." else "Пока нет диалогов", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text("Создай диалог по логину другого пользователя Migs.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onCreate) { Text("Новый диалог") }
            }
        } else {
            LazyColumn {
                items(chats, key = { it.id }) { chat ->
                    ListItem(
                        headlineContent = { Text(chat.peerUsername) },
                        supportingContent = { Text(chat.lastMessage.ifBlank { "Начните общение" }, maxLines = 1) },
                        leadingContent = {
                            Surface(shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.secondaryContainer) {
                                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                    Text(chat.peerUsername.take(1).uppercase(), style = MaterialTheme.typography.titleLarge)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider()
                    TextButton(onClick = { onOpen(chat) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть") }
                }
            }
        }
    }
}

@Composable
private fun RemoteConversationScreen(
    modifier: Modifier, messages: List<MigsApi.RemoteMessage>, myUserId: String?,
    busy: Boolean, error: String, onSend: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(12.dp)) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(messages, key = { it.id }) { message ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = if (myUserId != null && message.senderId == myUserId)
                        Arrangement.End else Arrangement.Start) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(Modifier.widthIn(max = 300.dp).padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(message.text)
                            Text(message.createdAt.replace("T", " ").take(16),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = draft, onValueChange = { draft = it },
                modifier = Modifier.weight(1f), placeholder = { Text("Сообщение") }, maxLines = 4)
            Spacer(Modifier.width(8.dp))
            Button(enabled = draft.isNotBlank() && !busy, onClick = {
                val text = draft.trim()
                draft = ""
                onSend(text)
            }) { Text("➤") }
        }
    }
}

@Composable
private fun EmptySection(modifier: Modifier = Modifier, title: String, description: String) {
    Column(modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(description, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProfileScreen(modifier: Modifier = Modifier, username: String, onSignOut: () -> Unit) {
    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Профиль", style = MaterialTheme.typography.headlineMedium)
        Text("Логин: $username", style = MaterialTheme.typography.bodyLarge)
        Text("Аккаунт и переписки хранятся на сервере Migs. Сессия действует до семи дней; после выхода потребуется войти снова.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = onSignOut) { Text("Выйти") }
    }
}
