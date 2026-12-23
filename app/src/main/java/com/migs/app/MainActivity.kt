package com.migs.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val vault = AccountVault(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var username by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }
                var message by remember { mutableStateOf("Your private messenger starts here.") }
                var loggedIn by remember { mutableStateOf(false) }
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Migs", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text(if (loggedIn) "Welcome to Migs" else if (vault.hasAccount()) "Sign in on this device" else "Create your local account")
                        Spacer(Modifier.height(24.dp))
                        if (!loggedIn) {
                            OutlinedTextField(username, { username = it }, label = { Text("Login") }, singleLine = true)
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                password, { password = it }, label = { Text("Password") },
                                singleLine = true, visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = {
                                try {
                                    if (vault.hasAccount()) {
                                        loggedIn = vault.authenticate(username, password.toCharArray())
                                        message = if (loggedIn) "Signed in. Account vault unlocked." else "Login or password is incorrect."
                                    } else {
                                        vault.create(username, password.toCharArray())
                                        loggedIn = true
                                        message = "Account created in encrypted local storage."
                                    }
                                    password = ""
                                } catch (e: Exception) {
                                    message = e.message ?: "Could not access the account vault."
                                }
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (vault.hasAccount()) "Sign in" else "Create account")
                            }
                        } else {
                            Text("Your local account is unlocked.")
                            OutlinedButton(onClick = { loggedIn = false; message = "Signed out on this screen." }) { Text("Sign out") }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(message, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(20.dp))
                        Text("Early prototype · Messages and calls are not connected yet.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
