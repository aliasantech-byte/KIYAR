package ir.aliasan.kiyar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            KiyarApp()
        }
    }
}

private val Navy = Color(0xFF101D35)
private val Green = Color(0xFF25C878)
private val White = Color(0xFFFFFFFF)
private val Gray = Color(0xFFB8C2D1)

@Composable
fun KiyarApp() {
    var showLogin by remember { mutableStateOf(false) }

    MaterialTheme {
        if (showLogin) {
            LoginScreen(
                onBack = { showLogin = false }
            )
        } else {
            WelcomeScreen(
                onStart = { showLogin = true }
            )
        }
    }
}

@Composable
fun WelcomeScreen(onStart: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            Text(
                text = "KIYAR",
                color = Green,
                fontSize = 44.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "کی‌یار",
                color = White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "ورزش، رقابت، تجربه بهتر",
                color = Gray,
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(36.dp))

            Button(
                onClick = onStart,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Green,
                    contentColor = Navy
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(
                    text = "شروع کنیم",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun LoginScreen(onBack: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy)
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(35.dp))

            Text(
                text = "KIYAR",
                color = Green,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(modifier = Modifier.height(30.dp))

            Text(
                text = "ورود یا ثبت‌نام",
                color = White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "برای ادامه، ایمیل خود را وارد کنید",
                color = Gray,
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    error = ""
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                singleLine = true,
                label = { Text("آدرس ایمیل") },
                placeholder = { Text("example@gmail.com") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email
                ),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = White,
                    unfocusedTextColor = White,
                    focusedBorderColor = Green,
                    unfocusedBorderColor = Gray,
                    focusedLabelColor = Green,
                    unfocusedLabelColor = Gray,
                    cursorColor = Green
                )
            )

            if (error.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = error,
                    color = Color(0xFFFF7777),
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val cleanEmail = email.trim()

                    val validEmail =
                        android.util.Patterns.EMAIL_ADDRESS
                            .matcher(cleanEmail)
                            .matches()

                    when {
                        cleanEmail.isBlank() -> {
                            error = "لطفاً ایمیل خود را وارد کنید"
                        }

                        !validEmail -> {
                            error = "ساختار ایمیل صحیح نیست"
                        }

                        else -> {
                            scope.launch {
                                isLoading = true
                                error = ""

                                val result = ApiClient.sendCode(cleanEmail)

                                error = result.message
                                isLoading = false
                            }
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Green,
                    contentColor = Navy,
                    disabledContainerColor = Gray
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Navy,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "دریافت کد تأیید",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(
                onClick = onBack,
                enabled = !isLoading
            ) {
                Text(
                    text = "بازگشت",
                    color = Gray
                )
            }
        }
    }
}
