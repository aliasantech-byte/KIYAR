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
private val Red = Color(0xFFFF7777)

@Composable
fun KiyarApp() {
    var screen by remember { mutableStateOf("checking") }
    var userEmail by remember { mutableStateOf("") }
    var playerName by remember { mutableStateOf("") }
    var diagnosticMessage by remember { mutableStateOf("در حال شروع بررسی...") }

    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(Unit) {
        try {
            val exists = TokenManager.hasSavedToken(context)

            if (!exists) {
                diagnosticMessage = "نتیجه: هیچ توکنی در حافظه برنامه وجود ندارد."
                screen = "diagnostic"
                return@LaunchedEffect
            }

            diagnosticMessage = "توکن ذخیره شده است. در حال خواندن توکن..."

            val token = TokenManager.getToken(context)

            if (token.isNullOrBlank()) {
                diagnosticMessage = "توکن ذخیره شده است، اما رمزگشایی آن ناموفق بود."
                screen = "diagnostic"
                return@LaunchedEffect
            }

            diagnosticMessage = "توکن خوانده شد. در حال بررسی با سرور..."

            val user = ApiClient.getCurrentUser(token)

            if (user == null) {
                diagnosticMessage = "توکن خوانده شد، اما پاسخ معتبر از سرور دریافت نشد. احتمال مشکل اینترنت یا اعتبار توکن وجود دارد."
                screen = "diagnostic"
                return@LaunchedEffect
            }

            if (!user.emailVerified) {
                TokenManager.clearToken(context)
                diagnosticMessage = "ایمیل حساب تأیید نشده است."
                screen = "diagnostic"
                return@LaunchedEffect
            }

            userEmail = user.email
            playerName = user.playerName.orEmpty()

            diagnosticMessage = "ورود خودکار موفق بود."

            screen = if (
                user.profileCompleted &&
                playerName.isNotBlank()
            ) {
                "home"
            } else {
                "profile"
            }

        } catch (e: Exception) {
            diagnosticMessage = "خطا هنگام بررسی: ${e.javaClass.simpleName}"
            screen = "diagnostic"
        }
    }

    MaterialTheme {
        when (screen) {
            "checking" -> LoadingScreen()

            "diagnostic" -> DiagnosticScreen(
                message = diagnosticMessage,
                onContinue = {
                    screen = "welcome"
                }
            )

            "welcome" -> WelcomeScreen(
                onStart = {
                    screen = "login"
                }
            )

            "login" -> LoginScreen(
                onBack = {
                    screen = "welcome"
                },
                onCodeSent = { email ->
                    userEmail = email
                    screen = "verify"
                }
            )

            "verify" -> VerifyScreen(
                email = userEmail,
                onBack = {
                    screen = "login"
                },
                onVerified = {
                    screen = "profile"
                }
            )

            "profile" -> ProfileScreen(
                email = userEmail,
                onProfileCompleted = { name ->
                    playerName = name
                    screen = "home"
                }
            )

            "home" -> HomeScreen(playerName)
        }
    }
}

@Composable
fun DiagnosticScreen(
    message: String,
    onContinue: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "بررسی ورود کی‌یار",
                color = Green,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                message,
                color = White,
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = onContinue,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Green,
                    contentColor = Navy
                )
            ) {
                Text("ادامه")
            }
        }
    }
}

@Composable
fun LoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Green)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "در حال بررسی حساب کاربری...",
                color = White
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
            modifier = Modifier.padding(24.dp)
        ) {
            Text(
                "KIYAR",
                color = Green,
                fontSize = 44.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                "کی‌یار",
                color = White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                "ورزش، رقابت، تجربه بهتر",
                color = Gray
            )

            Spacer(modifier = Modifier.height(36.dp))

            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Green,
                    contentColor = Navy
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("شروع کنیم")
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
                    cleanEmail.isBlank() -> {
                        message = "لطفاً ایمیل خود را وارد کنید"
                        messageIsError = true
                    }

                    !validEmail -> {
                        message = "ساختار ایمیل صحیح نیست"
                        messageIsError = true
                    }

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

        Text(email, color = Green)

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
                                    TokenManager.saveToken(context, token)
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

        TextButton(
            onClick = onBack,
            enabled = !isLoading
        ) {
            Text("بازگشت", color = Gray)
        }
    }
}

@Composable
fun HomeScreen(playerName: String) {
    AuthBackground {
        Text(
            "KIYAR",
            color = Green,
            fontSize = 40.sp,
            fontWeight = FontWeight.ExtraBold
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            "خوش آمدی $playerName",
            color = White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            "به کی‌یار خوش آمدی!",
            color = Gray
        )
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
            color = if (isError) Red else Green,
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
