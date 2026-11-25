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
    var screen by remember { mutableStateOf("welcome") }
    var userEmail by remember { mutableStateOf("") }

    MaterialTheme {
        when (screen) {
            "welcome" -> WelcomeScreen(
                onStart = { screen = "login" }
            )

            "login" -> LoginScreen(
                onBack = { screen = "welcome" },
                onCodeSent = { email ->
                    userEmail = email
                    screen = "verify"
                }
            )

            "verify" -> VerifyScreen(
                email = userEmail,
                onBack = { screen = "login" },
                onVerified = {
                    screen = "success"
                }
            )

            "success" -> SuccessScreen()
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
                Text("شروع کنیم", fontSize = 17.sp)
            }
        }
    }
}

@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onCodeSent: (String) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var messageIsError by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    AuthBackground {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "KIYAR",
                color = Green,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(modifier = Modifier.height(30.dp))

            Text(
                "ورود یا ثبت‌نام",
                color = White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                "برای ادامه، ایمیل خود را وارد کنید",
                color = Gray
            )

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    message = ""
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                singleLine = true,
                label = { Text("آدرس ایمیل") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email
                ),
                shape = RoundedCornerShape(14.dp),
                colors = authFieldColors()
            )

            AuthMessage(message, messageIsError)

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val cleanEmail = email.trim()
                    val validEmail =
                        android.util.Patterns.EMAIL_ADDRESS
                            .matcher(cleanEmail)
                            .matches()

                    when {
                        cleanEmail.isBlank() ->
                            message = "لطفاً ایمیل خود را وارد کنید"

                        !validEmail ->
                            message = "ساختار ایمیل صحیح نیست"

                        else -> {
                            scope.launch {
                                isLoading = true
                                message = ""

                                val result =
                                    ApiClient.sendCode(cleanEmail)

                                isLoading = false
                                message = result.message
                                messageIsError = !result.success

                                if (result.success) {
                                    onCodeSent(cleanEmail)
                                }
                            }
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                colors = authButtonColors(),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Navy
                    )
                } else {
                    Text("دریافت کد تأیید")
                }
            }

            TextButton(onClick = onBack) {
                Text("بازگشت", color = Gray)
            }
        }
    }
}

@Composable
fun VerifyScreen(
    email: String,
    onBack: () -> Unit,
    onVerified: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var messageIsError by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    AuthBackground {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "تأیید ایمیل",
                color = White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                "کد شش‌رقمی ارسال‌شده به این ایمیل را وارد کنید:",
                color = Gray
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                email,
                color = Green,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(28.dp))

            OutlinedTextField(
                value = code,
                onValueChange = {
                    if (it.length <= 6 && it.all(Char::isDigit)) {
                        code = it
                        message = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                singleLine = true,
                label = { Text("کد تأیید") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                shape = RoundedCornerShape(14.dp),
                colors = authFieldColors()
            )

            AuthMessage(message, messageIsError)

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    if (code.length != 6) {
                        message = "کد باید شش رقم باشد"
                        messageIsError = true
                    } else {
                        scope.launch {
                            isLoading = true
                            message = ""

                            val result =
                                ApiClient.verifyCode(email, code)

                            isLoading = false
                            message = result.message
                            messageIsError = !result.success

                            if (result.success) {
                                val token = result.token

                                if (token.isNullOrBlank()) {
                                    message = "توکن ورود از سرور دریافت نشد"
                                    messageIsError = true
                                } else {
                                    try {
                                        TokenManager.saveToken(
                                            context,
                                            token
                                        )
                                        onVerified()
                                    } catch (e: Exception) {
                                        message = "ذخیره امن اطلاعات ورود انجام نشد"
                                        messageIsError = true
                                    }
                                }
                            }
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                colors = authButtonColors(),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Navy
                    )
                } else {
                    Text("تأیید و ادامه")
                }
            }

            TextButton(onClick = onBack) {
                Text("بازگشت", color = Gray)
            }
        }
    }
}

@Composable
fun SuccessScreen() {
    AuthBackground {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "KIYAR",
                color = Green,
                fontSize = 38.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                "ورود موفقیت‌آمیز بود",
                color = White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                "حساب شما با موفقیت تأیید شد.",
                color = Gray
            )
        }
    }
}

@Composable
fun AuthBackground(
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )
    }
}

@Composable
fun AuthMessage(
    message: String,
    isError: Boolean
) {
    if (message.isNotEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = message,
            color = if (isError) {
                Color(0xFFFF7777)
            } else {
                Green
            },
            fontSize = 13.sp
        )
    }
}

@Composable
fun authFieldColors() =
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = White,
        unfocusedTextColor = White,
        focusedBorderColor = Green,
        unfocusedBorderColor = Gray,
        focusedLabelColor = Green,
        unfocusedLabelColor = Gray,
        cursorColor = Green
    )

@Composable
fun authButtonColors() =
    ButtonDefaults.buttonColors(
        containerColor = Green,
        contentColor = Navy,
        disabledContainerColor = Gray
    )
