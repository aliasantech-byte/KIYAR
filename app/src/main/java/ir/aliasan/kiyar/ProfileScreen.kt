package ir.aliasan.kiyar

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
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    email: String,
    onProfileCompleted: (String) -> Unit
) {
    var playerName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var messageIsError by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101D35))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Text(
                text = "KIYAR",
                color = Color(0xFF25C878),
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "تکمیل پروفایل",
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "برای شروع، نام بازیکن خود را انتخاب کنید",
                color = Color(0xFFB8C2D1),
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = email,
                color = Color(0xFF25C878),
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(28.dp))

            OutlinedTextField(
                value = playerName,
                onValueChange = {
                    if (it.length <= 30) {
                        playerName = it
                        message = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                singleLine = true,
                label = {
                    Text("نام بازیکن")
                },
                placeholder = {
                    Text("مثلاً علی")
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text
                ),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF25C878),
                    unfocusedBorderColor = Color(0xFFB8C2D1),
                    focusedLabelColor = Color(0xFF25C878),
                    unfocusedLabelColor = Color(0xFFB8C2D1),
                    cursorColor = Color(0xFF25C878)
                )
            )

            if (message.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = message,
                    color = if (messageIsError) {
                        Color(0xFFFF7777)
                    } else {
                        Color(0xFF25C878)
                    },
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val cleanName = playerName.trim()

                    if (cleanName.length !in 2..30) {
                        message = "نام بازیکن باید بین ۲ تا ۳۰ کاراکتر باشد"
                        messageIsError = true
                    } else {
                        scope.launch {
                            isLoading = true
                            message = ""

                            val token = TokenManager.getToken(context)

                            if (token.isNullOrBlank()) {
                                message = "نشست ورود معتبر نیست؛ دوباره وارد شوید"
                                messageIsError = true
                                isLoading = false
                                return@launch
                            }

                            val result = ApiClient.completeProfile(
                                playerName = cleanName,
                                token = token
                            )

                            isLoading = false
                            message = result.message
                            messageIsError = !result.success

                            if (result.success) {
                                onProfileCompleted(cleanName)
                            }
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF25C878),
                    contentColor = Color(0xFF101D35),
                    disabledContainerColor = Color(0xFFB8C2D1)
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color(0xFF101D35),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "ذخیره و ادامه",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
