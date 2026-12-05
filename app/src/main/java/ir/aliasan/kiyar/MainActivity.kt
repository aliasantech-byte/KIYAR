package ir.aliasan.kiyar

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var inviteTokenState by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        inviteTokenState = intent?.data?.getQueryParameter("token")
        setContent {
            KiyarApp(
                pendingInviteToken = inviteTokenState,
                onInviteTokenConsumed = { inviteTokenState = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        inviteTokenState = intent.data?.getQueryParameter("token")
    }
}

private val Navy = Color(0xFF101D35)
private val Green = Color(0xFF25C878)
private val White = Color(0xFFFFFFFF)
private val Gray = Color(0xFFB8C2D1)
private val Red = Color(0xFFFF7777)
private val Warning = Color(0xFFFFB74D)
private val NavBackground = Color(0xFF172743)
private val CardBackground = Color(0xFF1B2B48)

private fun hasInternet(context: Context): Boolean {
    return try {
        val manager = context.getSystemService(
            Context.CONNECTIVITY_SERVICE
        ) as ConnectivityManager

        val network = manager.activeNetwork ?: return false
        val capabilities =
            manager.getNetworkCapabilities(network) ?: return false

        capabilities.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_INTERNET
        ) && capabilities.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_VALIDATED
        )
    } catch (e: Exception) {
        false
    }
}

@Composable
fun rememberInternetConnection(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current

    var isOnline by remember {
        mutableStateOf(hasInternet(context))
    }

    DisposableEffect(context) {
        val manager = context.getSystemService(
            Context.CONNECTIVITY_SERVICE
        ) as ConnectivityManager

        val request = NetworkRequest.Builder()
            .addCapability(
                NetworkCapabilities.NET_CAPABILITY_INTERNET
            )
            .build()

        val callback = object : ConnectivityManager.NetworkCallback() {

            override fun onAvailable(network: Network) {
                isOnline = hasInternet(context)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities
            ) {
                isOnline =
                    capabilities.hasCapability(
                        NetworkCapabilities.NET_CAPABILITY_INTERNET
                    ) &&
                    capabilities.hasCapability(
                        NetworkCapabilities.NET_CAPABILITY_VALIDATED
                    )
            }

            override fun onLost(network: Network) {
                isOnline = hasInternet(context)
            }
        }

        try {
            manager.registerNetworkCallback(request, callback)
        } catch (e: Exception) {
            isOnline = hasInternet(context)
        }

        onDispose {
            try {
                manager.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }

    return isOnline
}

@Composable
fun KiyarApp(pendingInviteToken: String? = null, onInviteTokenConsumed: () -> Unit = {}) {
    var screen by remember { mutableStateOf("checking") }
    var userEmail by remember { mutableStateOf("") }
    var playerName by remember { mutableStateOf("") }
    var playerCode by remember { mutableStateOf<String?>(null) }

    var diagnosticMessage by remember {
        mutableStateOf("در حال شروع بررسی...")
    }

    var savedToken by remember { mutableStateOf<String?>(null) }
    var serverMessage by remember { mutableStateOf("") }
    var retryKey by remember { mutableIntStateOf(0) }
    var inviteResultMessage by remember { mutableStateOf("") }
    var showInviteResult by remember { mutableStateOf(false) }
    var processingInvite by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val isOnline = rememberInternetConnection()

    LaunchedEffect(Unit) {
        try {
            if (!TokenManager.hasSavedToken(context)) {
                screen = "welcome"
                return@LaunchedEffect
            }

            val token = TokenManager.getToken(context)

            if (token.isNullOrBlank()) {
                diagnosticMessage =
                    "خواندن اطلاعات ورود ذخیره‌شده ناموفق بود."
                screen = "diagnostic"
                return@LaunchedEffect
            }

            savedToken = token
            screen = "home"

        } catch (e: Exception) {
            diagnosticMessage = "خطا در خواندن اطلاعات ورود."
            screen = "diagnostic"
        }
    }

    LaunchedEffect(isOnline, savedToken, retryKey) {
        val token = savedToken ?: return@LaunchedEffect

        if (!isOnline) {
            serverMessage = "اینترنت شما قطع است."
            return@LaunchedEffect
        }

        serverMessage = "در حال بررسی حساب کاربری..."

        val user = ApiClient.getCurrentUser(token)

        if (user == null) {
            serverMessage =
                "اتصال برقرار است، اما سرور پاسخ معتبر نداد. دوباره تلاش کنید."
            return@LaunchedEffect
        }

        if (!user.emailVerified) {
            TokenManager.clearToken(context)
            savedToken = null
            userEmail = ""
            playerName = ""
            playerCode = null
            screen = "welcome"
            serverMessage = ""
            return@LaunchedEffect
        }

        userEmail = user.email
        playerName = user.playerName.orEmpty()
        playerCode = user.playerCode
        serverMessage = ""

        screen = if (
            user.profileCompleted &&
            playerName.isNotBlank()
        ) {
            "home"
        } else {
            "profile"
        }
    }

    LaunchedEffect(pendingInviteToken, savedToken, isOnline, screen) {
        val inviteToken = pendingInviteToken ?: return@LaunchedEffect
        val authToken = savedToken ?: return@LaunchedEffect
        if (!isOnline || screen != "home" || processingInvite) return@LaunchedEffect
        if (!inviteToken.matches(Regex("^[a-fA-F0-9]{64}$"))) {
            inviteResultMessage = "لینک دعوت معتبر نیست."
            showInviteResult = true
            onInviteTokenConsumed()
            return@LaunchedEffect
        }
        processingInvite = true
        try {
            val result = ApiClient.requestSessionJoinByLink(authToken, inviteToken)
            inviteResultMessage = result.message
            showInviteResult = true
            onInviteTokenConsumed()
        } finally {
            processingInvite = false
        }
    }

    MaterialTheme {
        Box(modifier = Modifier.fillMaxSize()) {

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
                        savedToken = TokenManager.getToken(context)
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

                "home" -> MainHomeScreen(
                    playerName = playerName,
                    playerCode = playerCode,
                    token = savedToken,
                    isOnline = isOnline,
                    onPlayerNameUpdated = { updatedName ->
                        playerName = updatedName
                    },
                    onLogout = {
                        TokenManager.clearToken(context)
                        savedToken = null
                        userEmail = ""
                        playerName = ""
                        playerCode = null
                        screen = "welcome"
                    }
                )
            }

            if (!isOnline) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    color = Warning
                ) {
                    Text(
                        text = "اینترنت شما قطع است",
                        color = Navy,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(12.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (showInviteResult) {
                AlertDialog(
                    onDismissRequest = { showInviteResult = false },
                    title = { Text("دعوت سانس کی‌یار") },
                    text = { Text(inviteResultMessage) },
                    confirmButton = {
                        TextButton(onClick = { showInviteResult = false }) {
                            Text("متوجه شدم", color = Green)
                        }
                    },
                    containerColor = CardBackground,
                    titleContentColor = White,
                    textContentColor = White
                )
            }

            if (isOnline && serverMessage.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = 8.dp, start = 8.dp, end = 8.dp),
                    color = Navy,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = serverMessage,
                            color = White
                        )

                        Button(
                            onClick = {
                                retryKey++
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Green,
                                contentColor = Navy
                            )
                        ) {
                            Text("تلاش دوباره")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainHomeScreen(
    playerName: String,
    playerCode: String?,
    token: String?,
    isOnline: Boolean,
    onLogout: () -> Unit,
    onPlayerNameUpdated: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var credits by remember { mutableIntStateOf(0) }
    var isLoadingCredits by remember { mutableStateOf(false) }
    var creditsMessage by remember { mutableStateOf("") }
    var isRefreshing by remember { mutableStateOf(false) }

    var selectedTab by remember {
        mutableStateOf(KiyarTab.HOME)
    }

    var showCreatedSessions by remember {
        mutableStateOf(false)
    }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var editedPlayerName by remember(playerName) { mutableStateOf(playerName) }
    var isSavingPlayerName by remember { mutableStateOf(false) }
    var editNameMessage by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()
    val pullRefreshState = rememberPullToRefreshState()

    LaunchedEffect(token, isOnline) {
        if (token.isNullOrBlank()) {
            creditsMessage = "اطلاعات ورود در دسترس نیست."
            return@LaunchedEffect
        }

        if (!isOnline) {
            creditsMessage = "برای دریافت اعتبار، اینترنت را وصل کنید."
            return@LaunchedEffect
        }

        isLoadingCredits = true
        creditsMessage = ""

        try {
            val result = ApiClient.getCredits(token)

            if (result.success) {
                credits = result.credits
                creditsMessage = ""
            } else {
                creditsMessage = result.message
            }
        } catch (e: Exception) {
            creditsMessage = "دریافت اعتبار با مشکل مواجه شد."
        } finally {
            isLoadingCredits = false
        }
    }

    fun refreshContent() {
        scope.launch {
            if (isRefreshing) return@launch

            isRefreshing = true

            try {
                if (token.isNullOrBlank()) {
                    creditsMessage = "اطلاعات ورود در دسترس نیست."
                    return@launch
                }

                if (!isOnline) {
                    creditsMessage = "برای تازه‌سازی، اینترنت را وصل کنید."
                    return@launch
                }

                val result = ApiClient.getCredits(token)

                if (result.success) {
                    credits = result.credits
                    creditsMessage = ""
                } else {
                    creditsMessage = result.message
                }
            } catch (e: Exception) {
                creditsMessage = "تازه‌سازی اطلاعات انجام نشد."
            } finally {
                isRefreshing = false
            }
        }
    }

    Scaffold(
        containerColor = Navy,
        bottomBar = {
            NavigationBar(
                containerColor = NavBackground,
                contentColor = White,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == KiyarTab.HOME,
                    onClick = {
                        selectedTab = KiyarTab.HOME
                    },
                    icon = {
                        Icon(
                            Icons.Filled.Home,
                            contentDescription = "خانه"
                        )
                    },
                    label = { Text("خانه") },
                    colors = bottomNavColors()
                )

                NavigationBarItem(
                    selected = selectedTab == KiyarTab.SESSIONS,
                    onClick = {
                        selectedTab = KiyarTab.SESSIONS
                    },
                    icon = {
                        Icon(
                            Icons.Filled.DateRange,
                            contentDescription = "سانس‌ها"
                        )
                    },
                    label = { Text("سانس‌ها") },
                    colors = bottomNavColors()
                )

                NavigationBarItem(
                    selected = selectedTab == KiyarTab.CREATE,
                    onClick = {
                        selectedTab = KiyarTab.CREATE
                    },
                    icon = {
                        Surface(
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            color = Green,
                            shadowElevation = 5.dp
                        ) {
                            Box(
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = "ایجاد سانس",
                                    tint = Navy,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    },
                    label = {
                        Text(
                            "ایجاد",
                            color = Green,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Navy,
                        selectedTextColor = Green,
                        unselectedIconColor = Navy,
                        unselectedTextColor = Green,
                        indicatorColor = Color.Transparent
                    )
                )

                NavigationBarItem(
                    selected = selectedTab == KiyarTab.INVITE,
                    onClick = {
                        selectedTab = KiyarTab.INVITE
                    },
                    icon = {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = "دعوت دوستان"
                        )
                    },
                    label = { Text("دعوت") },
                    colors = bottomNavColors()
                )

                NavigationBarItem(
                    selected = selectedTab == KiyarTab.PROFILE,
                    onClick = {
                        selectedTab = KiyarTab.PROFILE
                    },
                    icon = {
                        Icon(
                            Icons.Filled.Person,
                            contentDescription = "پروفایل"
                        )
                    },
                    label = { Text("پروفایل") },
                    colors = bottomNavColors()
                )
            }
        }
    ) { padding ->

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                refreshContent()
            },
            state = pullRefreshState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Navy),
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullRefreshState,
                    isRefreshing = isRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                    color = Green,
                    containerColor = Color(0xFF263B5D)
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                when (selectedTab) {
                    KiyarTab.HOME -> {
                        Text(
                            "KIYAR",
                            color = Green,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold
                        )

                        Spacer(Modifier.height(16.dp))

                        Text(
                            if (playerName.isNotBlank()) {
                                "خوش آمدی $playerName"
                            } else {
                                "خوش آمدی"
                            },
                            color = White,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(22.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = CardBackground
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    "اعتبار ایجاد سانس",
                                    color = White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(Modifier.height(14.dp))

                                if (isLoadingCredits) {
                                    CircularProgressIndicator(
                                        color = Green,
                                        modifier = Modifier.size(32.dp)
                                    )
                                } else {
                                    Text(
                                        persianDigits(credits.toString()),
                                        color = Green,
                                        fontSize = 42.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )

                                    Text(
                                        "اعتبار باقی‌مانده",
                                        color = Gray,
                                        fontSize = 13.sp
                                    )
                                }

                                if (creditsMessage.isNotBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        creditsMessage,
                                        color = Red,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                Spacer(Modifier.height(14.dp))

                                OutlinedButton(
                                    onClick = {
                                        refreshContent()
                                    },
                                    enabled = !isLoadingCredits &&
                                        !isRefreshing &&
                                        isOnline
                                ) {
                                    Text(
                                        "به‌روزرسانی اعتبار",
                                        color = Green
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        Text(
                            "به کی‌یار خوش آمدی!",
                            color = White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            "برای پیدا کردن هم‌تیمی و ساخت سانس فوتسال آماده‌ای؟",
                            color = Gray,
                            fontSize = 14.sp
                        )
                    }

                    KiyarTab.SESSIONS -> SessionsScreen(
                        token = token,
                        isOnline = isOnline
                    )

                    KiyarTab.CREATE -> CreateSessionScreen(
                        token = token,
                        isOnline = isOnline,
                        credits = credits,
                        onCreditsUpdated = { newCredits ->
                            credits = newCredits
                        }
                    )

                    KiyarTab.INVITE -> SessionInvitationScreen(
                        token = token,
                        isOnline = isOnline
                    )

                    KiyarTab.PROFILE -> {
                        if (showCreatedSessions) {
                            ManageCreatedSessionsScreen(
                                token = token,
                                isOnline = isOnline,
                                onBack = { showCreatedSessions = false }
                            )
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    "پروفایل",
                                    color = Green,
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "سلام $playerName",
                                    color = White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedButton(
                                    onClick = {
                                        editedPlayerName = playerName
                                        editNameMessage = ""
                                        showEditNameDialog = true
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Green)
                                ) {
                                    Text("ویرایش نام بازیکن")
                                }
                                if (!playerCode.isNullOrBlank()) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = CardBackground),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                "شناسه اختصاصی بازیکن",
                                                color = White,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                playerCode,
                                                color = Green,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                "برای دعوت شدن به سانس‌ها، این شناسه را به سازنده سانس بده.",
                                                color = Gray,
                                                fontSize = 12.sp
                                            )
                                            Button(
                                                onClick = {
                                                    val clipboard = context.getSystemService(
                                                        Context.CLIPBOARD_SERVICE
                                                    ) as ClipboardManager
                                                    clipboard.setPrimaryClip(
                                                        ClipData.newPlainText("شناسه بازیکن", playerCode)
                                                    )
                                                    Toast.makeText(
                                                        context,
                                                        "شناسه بازیکن کپی شد",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = Green,
                                                    contentColor = Navy
                                                )
                                            ) {
                                                Text("کپی شناسه")
                                            }
                                        }
                                    }
                                }
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = CardBackground),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("مدیریت سانس‌ها", color = White, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "سانس‌هایی را که ساخته‌ای مدیریت کن و اعضای آن‌ها را ببین یا حذف کن.",
                                            color = Gray,
                                            fontSize = 13.sp
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        Button(
                                            onClick = { showCreatedSessions = true },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Green,
                                                contentColor = Navy
                                            )
                                        ) {
                                            Text("سانس‌های ساخته‌شده و مدیریت")
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { showLogoutDialog = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !showLogoutDialog,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = Red
                                    )
                                ) {
                                    Text("خروج از حساب کاربری")
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(30.dp))

                Text(
                    "برای تازه‌سازی، صفحه را به سمت پایین بکش.",
                    color = Gray,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isSavingPlayerName) showEditNameDialog = false
            },
            title = { Text("ویرایش نام بازیکن") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("نام جدید بین ۲ تا ۳۰ کاراکتر باشد.", color = Gray, fontSize = 12.sp)
                    OutlinedTextField(
                        value = editedPlayerName,
                        onValueChange = {
                            if (it.length <= 30) {
                                editedPlayerName = it
                                editNameMessage = ""
                            }
                        },
                        enabled = !isSavingPlayerName,
                        singleLine = true,
                        label = { Text("نام بازیکن") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = authFieldColors()
                    )
                    if (editNameMessage.isNotBlank()) {
                        Text(
                            editNameMessage,
                            color = Red,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSavingPlayerName,
                    onClick = {
                        val cleanName = editedPlayerName.trim()
                        when {
                            cleanName.length !in 2..30 -> {
                                editNameMessage = "نام باید بین ۲ تا ۳۰ کاراکتر باشد."
                            }
                            cleanName == playerName -> {
                                showEditNameDialog = false
                            }
                            token.isNullOrBlank() -> {
                                editNameMessage = "نشست ورود معتبر نیست؛ دوباره وارد شوید."
                            }
                            !isOnline -> {
                                editNameMessage = "برای ذخیره نام، اینترنت را وصل کنید."
                            }
                            else -> {
                                scope.launch {
                                    isSavingPlayerName = true
                                    editNameMessage = ""
                                    try {
                                        val result = ApiClient.completeProfile(
                                            playerName = cleanName,
                                            token = token
                                        )
                                        if (result.success) {
                                            onPlayerNameUpdated(cleanName)
                                            showEditNameDialog = false
                                        } else {
                                            editNameMessage = result.message
                                        }
                                    } catch (e: Exception) {
                                        editNameMessage = "ذخیره نام با خطا مواجه شد."
                                    } finally {
                                        isSavingPlayerName = false
                                    }
                                }
                            }
                        }
                    }
                ) {
                    if (isSavingPlayerName) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Green,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("ذخیره", color = Green)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSavingPlayerName,
                    onClick = { showEditNameDialog = false }
                ) {
                    Text("انصراف", color = Gray)
                }
            },
            containerColor = CardBackground,
            titleContentColor = White,
            textContentColor = White
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("خروج از حساب کاربری") },
            text = { Text("آیا مطمئنی می‌خواهی از حساب کی‌یار خارج شوی؟") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    }
                ) {
                    Text("خروج", color = Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("انصراف", color = Green)
                }
            },
            containerColor = CardBackground,
            titleContentColor = White,
            textContentColor = Gray
        )
    }
}


@Composable
private fun SessionsScreen(
    token: String?,
    isOnline: Boolean
) {
    var sessions by remember {
        mutableStateOf<List<SessionItem>>(emptyList())
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    var message by remember {
        mutableStateOf("")
    }

    var loadError by remember {
        mutableStateOf(false)
    }

    var refreshKey by remember {
        mutableIntStateOf(0)
    }

    var joiningSessionId by remember {
        mutableStateOf<Long?>(null)
    }

    var joinMessage by remember {
        mutableStateOf("")
    }

    var leavingSessionId by remember {
        mutableStateOf<Long?>(null)
    }

    var expandedMembersSessionId by remember {
        mutableStateOf<Long?>(null)
    }

    var membersBySession by remember {
        mutableStateOf<Map<Long, List<SessionMember>>>(emptyMap())
    }

    var membersLoadingSessionId by remember {
        mutableStateOf<Long?>(null)
    }

    var membersError by remember {
        mutableStateOf("")
    }

    val scope = rememberCoroutineScope()

    LaunchedEffect(token, isOnline, refreshKey) {
        if (token.isNullOrBlank()) {
            message = "اطلاعات ورود در دسترس نیست."
            loadError = true
            return@LaunchedEffect
        }

        if (!isOnline) {
            message = "برای دریافت سانس‌ها، اینترنت را وصل کنید."
            loadError = true
            return@LaunchedEffect
        }

        isLoading = true
        message = ""
        loadError = false

        try {
            val result = ApiClient.getSessions(token)

            if (result.success) {
                sessions = result.sessions
                message = if (sessions.isEmpty()) {
                    "در حال حاضر سانس فعالی برای نمایش وجود ندارد."
                } else {
                    ""
                }
            } else {
                message = result.message
                loadError = true
            }
        } catch (e: Exception) {
            message = "دریافت فهرست سانس‌ها با مشکل مواجه شد."
            loadError = true
        } finally {
            isLoading = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "سانس‌های فوتسال",
                color = Green,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )

            OutlinedButton(
                onClick = {
                    refreshKey++
                },
                enabled = !isLoading && isOnline
            ) {
                Text(
                    text = "تازه‌سازی",
                    color = Green
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = "سانس‌های آینده را مشاهده کن و برای بازی هم‌تیمی پیدا کن.",
            color = Gray,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(18.dp))

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 45.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = Green)

                    Spacer(Modifier.height(12.dp))

                    Text(
                        "در حال دریافت سانس‌ها...",
                        color = Gray
                    )
                }
            }
        }

        if (!isLoading && message.isNotBlank()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = CardBackground
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = message,
                        color = if (loadError) Red else Gray,
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp
                    )

                    if (loadError) {
                        Spacer(Modifier.height(12.dp))

                        Button(
                            onClick = {
                                refreshKey++
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Green,
                                contentColor = Navy
                            )
                        ) {
                            Text("تلاش دوباره")
                        }
                    }
                }
            }
        }

        if (!isLoading && sessions.isNotEmpty()) {
            Text(
                text = "تعداد سانس‌ها: ${persianDigits(sessions.size.toString())}",
                color = Gray,
                fontSize = 12.sp
            )

            Spacer(Modifier.height(12.dp))

            sessions.forEach { session ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = CardBackground
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = session.venueName,
                                color = Green,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (session.status == "full") {
                                    Red.copy(alpha = 0.15f)
                                } else {
                                    Green.copy(alpha = 0.15f)
                                }
                            ) {
                                Text(
                                    text = if (session.status == "full") {
                                        "تکمیل ظرفیت"
                                    } else {
                                        "ظرفیت باز"
                                    },
                                    color = if (session.status == "full") {
                                        Red
                                    } else {
                                        Green
                                    },
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(
                                        horizontal = 10.dp,
                                        vertical = 6.dp
                                    )
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Text(
                            text = "شهر: ${session.city}",
                            color = White,
                            fontSize = 14.sp
                        )

                        Spacer(Modifier.height(7.dp))

                        Text(
                            text = "تاریخ: ${
                                gregorianDateToPersian(session.sessionDate)
                                    ?.let { persianDigits(it) }
                                    ?: session.sessionDate
                            }",
                            color = Gray,
                            fontSize = 13.sp
                        )

                        Spacer(Modifier.height(7.dp))

                        Text(
                            text = "ساعت شروع: ${session.startTime}",
                            color = Gray,
                            fontSize = 13.sp
                        )

                        Spacer(Modifier.height(7.dp))

                        Text(
                            text = "ظرفیت: ${
                                persianDigits(session.playersCount.toString())
                            } از ${
                                persianDigits(session.capacity.toString())
                            } نفر",
                            color = White,
                            fontSize = 13.sp
                        )

                        if (session.description.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))

                            HorizontalDivider(
                                color = Gray.copy(alpha = 0.25f)
                            )

                            Spacer(Modifier.height(10.dp))

                            Text(
                                text = session.description,
                                color = Gray,
                                fontSize = 13.sp
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = {
                                if (expandedMembersSessionId == session.id) {
                                    expandedMembersSessionId = null
                                    membersError = ""
                                } else {
                                    expandedMembersSessionId = session.id
                                    membersError = ""

                                    if (membersBySession[session.id] == null &&
                                        membersLoadingSessionId == null
                                    ) {
                                        val activeToken = token
                                        if (activeToken.isNullOrBlank()) {
                                            membersError = "اطلاعات ورود در دسترس نیست."
                                        } else if (!isOnline) {
                                            membersError = "برای مشاهده اعضا، اینترنت را وصل کن."
                                        } else {
                                            scope.launch {
                                                membersLoadingSessionId = session.id
                                                membersError = ""
                                                try {
                                                    val result = ApiClient.getSessionMembers(
                                                        token = activeToken,
                                                        sessionId = session.id
                                                    )
                                                    if (result.success) {
                                                        membersBySession =
                                                            membersBySession + (session.id to result.members)
                                                    } else {
                                                        membersError = result.message
                                                    }
                                                } catch (e: Exception) {
                                                    membersError = "دریافت اعضای سانس ناموفق بود."
                                                } finally {
                                                    membersLoadingSessionId = null
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Green
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                if (expandedMembersSessionId == session.id) {
                                    "بستن فهرست اعضا"
                                } else {
                                    "مشاهده اعضای سانس"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (expandedMembersSessionId == session.id) {
                            Spacer(Modifier.height(10.dp))

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Navy.copy(alpha = 0.65f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                ) {
                                    Text(
                                        "فهرست بازیکنان",
                                        color = Green,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )

                                    Spacer(Modifier.height(8.dp))

                                    Text(
                                        "جای خالی: ${persianDigits(
                                            (session.capacity - session.playersCount)
                                                .coerceAtLeast(0).toString()
                                        )} نفر",
                                        color = White,
                                        fontSize = 13.sp
                                    )

                                    Spacer(Modifier.height(10.dp))

                                    if (membersLoadingSessionId == session.id) {
                                        CircularProgressIndicator(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .align(Alignment.CenterHorizontally),
                                            color = Green,
                                            strokeWidth = 2.dp
                                        )
                                    } else if (membersError.isNotBlank()) {
                                        Text(
                                            membersError,
                                            color = Red,
                                            fontSize = 12.sp
                                        )
                                        TextButton(
                                            onClick = {
                                                val activeToken = token
                                                if (!activeToken.isNullOrBlank() && isOnline) {
                                                    scope.launch {
                                                        membersLoadingSessionId = session.id
                                                        membersError = ""
                                                        try {
                                                            val result = ApiClient.getSessionMembers(
                                                                activeToken,
                                                                session.id
                                                            )
                                                            if (result.success) {
                                                                membersBySession =
                                                                    membersBySession + (session.id to result.members)
                                                            } else {
                                                                membersError = result.message
                                                            }
                                                        } finally {
                                                            membersLoadingSessionId = null
                                                        }
                                                    }
                                                }
                                            }
                                        ) {
                                            Text("تلاش دوباره", color = Green)
                                        }
                                    } else {
                                        val sessionMembers =
                                            membersBySession[session.id].orEmpty()

                                        if (sessionMembers.isEmpty()) {
                                            Text(
                                                "هنوز عضوی برای این سانس ثبت نشده است.",
                                                color = Gray,
                                                fontSize = 12.sp
                                            )
                                        } else {
                                            sessionMembers.forEachIndexed { index, member ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        "${persianDigits((index + 1).toString())}.",
                                                        color = Gray,
                                                        fontSize = 12.sp
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        member.playerName,
                                                        color = White,
                                                        fontSize = 13.sp,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (member.isCreator) {
                                                        Surface(
                                                            color = Green.copy(alpha = 0.15f),
                                                            shape = RoundedCornerShape(20.dp)
                                                        ) {
                                                            Text(
                                                                "سازنده",
                                                                color = Green,
                                                                fontSize = 10.sp,
                                                                modifier = Modifier.padding(
                                                                    horizontal = 8.dp,
                                                                    vertical = 4.dp
                                                                )
                                                            )
                                                        }
                                                    }
                                                }
                                                if (index < sessionMembers.lastIndex) {
                                                    HorizontalDivider(
                                                        color = Gray.copy(alpha = 0.15f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (joinMessage.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = joinMessage,
                                color = if (joinMessage.startsWith("خطا") ||
                                    joinMessage.contains("نشد") ||
                                    joinMessage.contains("نیست")
                                ) Red else Green,
                                fontSize = 12.sp
                            )
                        }

                        if (!session.isCreator && session.isJoined) {
                            Column(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "عضو این سانس هستی",
                                    color = Green,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(Modifier.height(8.dp))

                                OutlinedButton(
                                    onClick = {
                                        val activeToken = token
                                        if (activeToken.isNullOrBlank()) {
                                            joinMessage = "اطلاعات ورود در دسترس نیست."
                                        } else if (!isOnline) {
                                            joinMessage = "برای خروج، اینترنت را وصل کن."
                                        } else if (leavingSessionId == null) {
                                            scope.launch {
                                                leavingSessionId = session.id
                                                joinMessage = ""
                                                try {
                                                    val result = ApiClient.leaveSession(
                                                        token = activeToken,
                                                        sessionId = session.id
                                                    )
                                                    joinMessage = result.message

                                                    if (result.success) {
                                                        sessions = sessions.map { item ->
                                                            if (item.id == session.id) {
                                                                item.copy(
                                                                    playersCount = result.playersCount,
                                                                    status = result.status.ifBlank {
                                                                        if (result.playersCount >= item.capacity) "full" else "open"
                                                                    },
                                                                    isJoined = false
                                                                )
                                                            } else {
                                                                item
                                                            }
                                                        }
                                                        membersBySession = membersBySession - session.id
                                                        expandedMembersSessionId = null
                                                        refreshKey++
                                                    }
                                                } catch (e: Exception) {
                                                    joinMessage = "خطا هنگام خروج از سانس؛ دوباره تلاش کن."
                                                } finally {
                                                    leavingSessionId = null
                                                }
                                            }
                                        }
                                    },
                                    enabled = isOnline &&
                                        !token.isNullOrBlank() &&
                                        leavingSessionId == null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = Red
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    if (leavingSessionId == session.id) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Red,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text(
                                            "خروج از سانس",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        } else if (!session.isCreator &&
                            session.status == "open"
                        ) {
                            Button(
                                onClick = {
                                    val activeToken = token
                                    if (activeToken.isNullOrBlank()) {
                                        joinMessage = "اطلاعات ورود در دسترس نیست."
                                    } else if (!isOnline) {
                                        joinMessage = "برای عضویت، اینترنت را وصل کن."
                                    } else if (joiningSessionId == null) {
                                        scope.launch {
                                            joiningSessionId = session.id
                                            joinMessage = ""

                                            try {
                                                val result = ApiClient.joinSession(
                                                    token = activeToken,
                                                    sessionId = session.id
                                                )

                                                joinMessage = result.message

                                                if (result.success) {
                                                    if (session.accessMode == "public_approval") {
                                                        joinMessage = result.message.ifBlank {
                                                            "درخواست عضویت ثبت شد و در انتظار تأیید سازنده است."
                                                        }
                                                        refreshKey++
                                                    } else {
                                                        sessions = sessions.map { item ->
                                                            if (item.id == session.id) {
                                                                item.copy(
                                                                    playersCount = result.playersCount,
                                                                    status = result.status.ifBlank {
                                                                        if (result.playersCount >= item.capacity) {
                                                                            "full"
                                                                        } else {
                                                                            "open"
                                                                        }
                                                                    },
                                                                    isJoined = true
                                                                )
                                                            } else {
                                                                item
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    refreshKey++
                                                }
                                            } catch (e: Exception) {
                                                joinMessage =
                                                    "خطا در عضویت؛ دوباره تلاش کن."
                                            } finally {
                                                joiningSessionId = null
                                            }
                                        }
                                    }
                                },
                                enabled = isOnline &&
                                    !token.isNullOrBlank() &&
                                    joiningSessionId == null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Green,
                                    contentColor = Navy,
                                    disabledContainerColor = Gray
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (joiningSessionId == session.id) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Navy,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        if (session.accessMode == "public_approval") {
                                            "درخواست عضویت"
                                        } else {
                                            "عضویت در سانس (رایگان)"
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            if (session.isCreator) {
                                Text(
                                    text = "ایجادکننده سانس",
                                    color = Green,
                                    fontSize = 11.sp
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            Text(
                                text = "شناسه: ${
                                    persianDigits(session.id.toString())
                                }",
                                color = Gray,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun CreateSessionScreen(
    token: String?,
    isOnline: Boolean,
    credits: Int,
    onCreditsUpdated: (Int) -> Unit
) {
    var city by remember { mutableStateOf("") }
    var venueName by remember { mutableStateOf("") }
    var sessionDate by remember { mutableStateOf("") }

    var startTime by remember { mutableStateOf("") }
    var capacity by remember { mutableStateOf(persianDigits("12")) }
    var description by remember { mutableStateOf("") }
    var accessMode by remember { mutableStateOf("public_open") }
    var memberInviteMode by remember { mutableStateOf("creator_only") }

    var isSubmitting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var messageIsError by remember { mutableStateOf(true) }
    var createdSessionId by remember { mutableStateOf<Long?>(null) }

    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            "ایجاد سانس فوتسال",
            color = Green,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "اطلاعات بازی خود را وارد کن و هم‌تیمی‌هایت را دعوت کن.",
            color = Gray,
            fontSize = 14.sp
        )

        Spacer(Modifier.height(18.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = CardBackground
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "اعتبار شما",
                        color = White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "هر سانس یک اعتبار مصرف می‌کند.",
                        color = Gray,
                        fontSize = 12.sp
                    )
                }

                Text(
                    persianDigits(credits.toString()),
                    color = Green,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        SessionTextField(
            value = city,
            onValueChange = {
                city = it
                message = ""
            },
            label = "شهر",
            placeholder = "مثلاً تهران"
        )

        Spacer(Modifier.height(12.dp))

        SessionTextField(
            value = venueName,
            onValueChange = {
                venueName = it
                message = ""
            },
            label = "نام سالن فوتسال",
            placeholder = "مثلاً سالن آزادی"
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "تاریخ برگزاری",
            color = White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 6.dp)
        )

        PersianDatePickerField(
            value = sessionDate,
            onValueChange = { selectedDate: String ->
                sessionDate = selectedDate
                message = ""
                createdSessionId = null
            }
        )

        Text(
            "تاریخ را از تقویم شمسی انتخاب کن.",
            color = Gray,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 5.dp)
        )

        Spacer(Modifier.height(12.dp))

        SessionTextField(
            value = startTime,
            onValueChange = { input ->
                val normalized = englishDigits(input)
                val filtered = normalized
                    .filter { it.isDigit() || it == ':' }
                    .take(5)

                startTime = persianDigits(filtered)
                message = ""
            },
            label = "ساعت شروع",
            placeholder = "مثلاً ۱۹:۴۵",
            keyboardType = KeyboardType.Ascii
        )

        Text(
            "هر ساعت معتبر در قالب ۲۴ ساعته قابل قبول است؛ مانند ۱۹:۴۵.",
            color = Gray,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 5.dp)
        )

        Spacer(Modifier.height(12.dp))

        SessionTextField(
            value = capacity,
            onValueChange = { input ->
                capacity = persianDigits(
                    englishDigits(input)
                        .filter { it.isDigit() }
                        .take(2)
                )
                message = ""
            },
            label = "ظرفیت کل بازیکنان",
            placeholder = "۱۲",
            keyboardType = KeyboardType.Number
        )

        Text(
            "ظرفیت مجاز بین ۲ تا ۳۰ نفر است.",
            color = Gray,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 5.dp)
        )

        Spacer(Modifier.height(12.dp))

        Text("نوع دسترسی سانس", color = White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                "public_open" to "عمومی؛ عضویت آزاد",
                "public_approval" to "عمومی؛ با تأیید سازنده",
                "private_approval" to "خصوصی؛ با لینک دعوت و تأیید سازنده",
                "private_invite_only" to "خصوصی؛ فقط با دعوت مستقیم سازنده"
            ).forEach { (value, label) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = accessMode == value,
                        onClick = {
                            accessMode = value
                            if (value == "private_invite_only") memberInviteMode = "creator_only"
                            message = ""
                        },
                        colors = RadioButtonDefaults.colors(selectedColor = Green, unselectedColor = Gray)
                    )
                    Text(label, color = White, fontSize = 13.sp)
                }
            }
        }

        if (accessMode != "private_invite_only") {
            Spacer(Modifier.height(12.dp))
            Text("چه کسانی اجازه دعوت بازیکن دارند؟", color = White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    "creator_only" to "فقط سازنده",
                    "member_approval" to "اعضا با تأیید سازنده",
                    "member_auto_accept" to "اعضا بدون نیاز به تأیید"
                ).forEach { (value, label) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = memberInviteMode == value,
                            onClick = { memberInviteMode = value; message = "" },
                            colors = RadioButtonDefaults.colors(selectedColor = Green, unselectedColor = Gray)
                        )
                        Text(label, color = White, fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        SessionTextField(
            value = description,
            onValueChange = {
                description = it.take(1000)
                message = ""
            },
            label = "توضیحات (اختیاری)",
            placeholder = "توضیحات مربوط به بازی...",
            singleLine = false,
            minLines = 3
        )

        Spacer(Modifier.height(20.dp))

        if (credits <= 0) {
            Text(
                "برای ایجاد سانس به اعتبار نیاز داری.",
                color = Warning,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
        }

        if (!isOnline) {
            Text(
                "برای ایجاد سانس، اتصال اینترنت لازم است.",
                color = Warning,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
        }

        if (message.isNotBlank()) {
            Text(
                text = message,
                color = if (messageIsError) Red else Green,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))
        }

        if (createdSessionId != null) {
            Text(
                "شناسه سانس: ${persianDigits(createdSessionId.toString())}",
                color = Green,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(10.dp))
        }

        Button(
            onClick = {
                val cleanCity = city.trim()
                val cleanVenue = venueName.trim()

                val gregorianDate = persianDateToGregorian(
                    sessionDate.trim()
                )

                val cleanTime = englishDigits(startTime.trim())

                val cleanCapacity = englishDigits(
                    capacity.trim()
                ).toIntOrNull()

                when {
                    token.isNullOrBlank() -> {
                        message = "اطلاعات ورود معتبر نیست."
                        messageIsError = true
                    }

                    !isOnline -> {
                        message = "ابتدا اتصال اینترنت را بررسی کن."
                        messageIsError = true
                    }

                    credits < 1 -> {
                        message = "اعتبار کافی برای ایجاد سانس نداری."
                        messageIsError = true
                    }

                    cleanCity.isBlank() -> {
                        message = "لطفاً شهر را وارد کن."
                        messageIsError = true
                    }

                    cleanVenue.isBlank() -> {
                        message = "لطفاً نام سالن را وارد کن."
                        messageIsError = true
                    }

                    gregorianDate == null ||
                        !gregorianDate.matches(
                            Regex("^\\d{4}-\\d{2}-\\d{2}$")
                        ) -> {
                        message = "لطفاً تاریخ برگزاری را از تقویم انتخاب کن."
                        messageIsError = true
                    }

                    !cleanTime.matches(
                        Regex("^(?:[01]\\d|2[0-3]):[0-5]\\d$")
                    ) -> {
                        message = "ساعت را به قالب ۲۴ ساعته مانند ۱۹:۴۵ وارد کن."
                        messageIsError = true
                    }

                    cleanCapacity == null ||
                        cleanCapacity !in 2..30 -> {
                        message = "ظرفیت باید بین ۲ تا ۳۰ نفر باشد."
                        messageIsError = true
                    }

                    else -> {
                        scope.launch {
                            isSubmitting = true
                            message = ""
                            createdSessionId = null

                            try {
                                val result = ApiClient.createSession(
                                    token = token,
                                    city = cleanCity,
                                    venueName = cleanVenue,
                                    sessionDate = gregorianDate,
                                    startTime = cleanTime,
                                    capacity = cleanCapacity,
                                    description = description.trim(),
                                    accessMode = accessMode,
                                    memberInviteMode = memberInviteMode
                                )

                                message = result.message
                                messageIsError = !result.success

                                if (result.success) {
                                    onCreditsUpdated(result.credits)
                                    createdSessionId = result.sessionId

                                    city = ""
                                    venueName = ""
                                    sessionDate = ""
                                    startTime = ""
                                    capacity = persianDigits("12")
                                    description = ""
                                    accessMode = "public_open"
                                    memberInviteMode = "creator_only"
                                } else {
                                    val latestCredits =
                                        ApiClient.getCredits(token)

                                    if (latestCredits.success) {
                                        onCreditsUpdated(
                                            latestCredits.credits
                                        )
                                    }
                                }
                            } catch (e: Exception) {
                                message =
                                    "ارتباط با سرور هنگام ایجاد سانس ناموفق بود."
                                messageIsError = true
                            } finally {
                                isSubmitting = false
                            }
                        }
                    }
                }
            },
            enabled = !isSubmitting &&
                isOnline &&
                !token.isNullOrBlank() &&
                credits > 0,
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
            if (isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Navy,
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    "ایجاد سانس",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            "ورود بازیکنان به سانس رایگان است.",
            color = Gray,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SessionTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = minLines,
        label = { Text(label) },
        placeholder = {
            if (placeholder.isNotBlank()) {
                Text(placeholder)
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType
        ),
        shape = RoundedCornerShape(14.dp),
        colors = authFieldColors()
    )
}

@Composable
private fun PlaceholderHomeTab(
    title: String,
    description: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(420.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            title,
            color = Green,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(14.dp))

        Text(
            description,
            color = Gray,
            fontSize = 15.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun bottomNavColors() =
    NavigationBarItemDefaults.colors(
        selectedIconColor = Green,
        selectedTextColor = Green,
        unselectedIconColor = Gray,
        unselectedTextColor = Gray,
        indicatorColor = Color(0xFF263B5D)
    )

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
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "بررسی ورود کی‌یار",
                color = Green,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(24.dp))
            Text(message, color = White, fontSize = 16.sp)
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
            Text("در حال بررسی حساب کاربری...", color = White)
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
            Text("ورزش، رقابت، تجربه بهتر", color = Gray)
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
    var referralCode by remember { mutableStateOf("") }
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

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            "ورود یا ثبت‌نام",
            color = White,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))
        Text("برای ادامه، ایمیل خود را وارد کنید", color = Gray)
        Spacer(modifier = Modifier.height(24.dp))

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

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = referralCode,
            onValueChange = { value ->
                referralCode = value
                    .uppercase()
                    .filter {
                        it in 'A'..'Z' ||
                        it in '0'..'9' ||
                        it == '-'
                    }
                    .take(20)

                message = ""
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading,
            singleLine = true,
            label = { Text("کد دعوت دوستان (اختیاری)") },
            placeholder = { Text("مثلاً KIYAR-A82K9") },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii
            ),
            shape = RoundedCornerShape(14.dp),
            colors = authFieldColors()
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            "اگر کد دعوت ندارید، این قسمت را خالی بگذارید.",
            color = Gray,
            fontSize = 12.sp
        )

        AuthMessage(message, messageIsError)

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                val cleanEmail = email.trim()
                val cleanReferralCode = referralCode.trim()

                val validEmail =
                    android.util.Patterns.EMAIL_ADDRESS
                        .matcher(cleanEmail)
                        .matches()

                val validReferralCode =
                    cleanReferralCode.isBlank() ||
                    cleanReferralCode.matches(
                        Regex("^[A-Z0-9-]{4,20}$")
                    )

                when {
                    cleanEmail.isBlank() -> {
                        message = "لطفاً ایمیل خود را وارد کنید"
                        messageIsError = true
                    }

                    !validEmail -> {
                        message = "ساختار ایمیل صحیح نیست"
                        messageIsError = true
                    }

                    !validReferralCode -> {
                        message = "ساختار کد دعوت صحیح نیست"
                        messageIsError = true
                    }

                    else -> {
                        scope.launch {
                            isLoading = true
                            message = ""

                            try {
                                val result = ApiClient.sendCode(
                                    cleanEmail,
                                    cleanReferralCode.ifBlank { null }
                                )

                                message = result.message
                                messageIsError = !result.success

                                if (result.success) {
                                    onCodeSent(cleanEmail)
                                }
                            } catch (e: Exception) {
                                message = "ارتباط با سرور برقرار نشد."
                                messageIsError = true
                            } finally {
                                isLoading = false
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
            onValueChange = { input ->
                val normalized = englishDigits(input)
                    .filter { it.isDigit() }
                    .take(6)

                code = persianDigits(normalized)
                message = ""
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
                val normalizedCode = englishDigits(code)
                    .filter { it.isDigit() }

                if (normalizedCode.length != 6) {
                    message = "کد باید شش رقم باشد"
                    messageIsError = true
                } else {
                    scope.launch {
                        isLoading = true
                        message = ""

                        try {
                            val result = ApiClient.verifyCode(
                                email,
                                normalizedCode
                            )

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
                                        message =
                                            "ذخیره امن اطلاعات ورود انجام نشد"
                                        messageIsError = true
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            message = "ارتباط با سرور برقرار نشد."
                            messageIsError = true
                        } finally {
                            isLoading = false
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
 

@Composable
private fun ManageCreatedSessionsScreen(
    token: String?,
    isOnline: Boolean,
    onBack: () -> Unit
) {
    var sessions by remember { mutableStateOf<List<SessionItem>>(emptyList()) }
    var membersBySession by remember {
        mutableStateOf<Map<Long, List<SessionMember>>>(emptyMap())
    }
    var joinRequestsBySession by remember {
        mutableStateOf<Map<Long, List<JoinRequestItem>>>(emptyMap())
    }
    var expandedRequestsSessionId by remember { mutableStateOf<Long?>(null) }
    var loadingRequestsSessionId by remember { mutableStateOf<Long?>(null) }
    var respondingJoinRequestId by remember { mutableStateOf<Long?>(null) }
    var expandedSessionId by remember { mutableStateOf<Long?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var loadingMembersId by remember { mutableStateOf<Long?>(null) }
    var removingPlayerId by remember { mutableStateOf<Long?>(null) }
    var message by remember { mutableStateOf("") }
    var refreshKey by remember { mutableIntStateOf(0) }
    var pendingRemoval by remember {
        mutableStateOf<Pair<Long, SessionMember>?>(null)
    }
    var editingSession by remember { mutableStateOf<SessionItem?>(null) }
    var editCity by remember { mutableStateOf("") }
    var editVenue by remember { mutableStateOf("") }
    var editDate by remember { mutableStateOf("") }
    var editTime by remember { mutableStateOf("") }
    var editCapacity by remember { mutableStateOf("") }
    var editDescription by remember { mutableStateOf("") }
    var editAccessMode by remember { mutableStateOf("public_open") }
    var editMemberInviteMode by remember { mutableStateOf("creator_only") }
    var isSavingSession by remember { mutableStateOf(false) }
    var editSessionMessage by remember { mutableStateOf("") }
    var inviteLinks by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var inviteLinkActive by remember { mutableStateOf<Map<Long, Boolean>>(emptyMap()) }
    var inviteLinkBusy by remember { mutableStateOf<Long?>(null) }
    var inviteLinkMessage by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(token, isOnline, refreshKey) {
        if (token.isNullOrBlank()) {
            message = "اطلاعات ورود در دسترس نیست."
            return@LaunchedEffect
        }
        if (!isOnline) {
            message = "برای مدیریت سانس‌ها، اینترنت را وصل کن."
            return@LaunchedEffect
        }
        isLoading = true
        message = ""
        try {
            val result = ApiClient.getSessions(token)
            if (result.success) {
                sessions = result.sessions.filter { it.isCreator }
                message = if (sessions.isEmpty()) {
                    "هنوز سانسی ایجاد نکرده‌ای."
                } else ""
            } else {
                message = result.message
            }
        } catch (e: Exception) {
            message = "دریافت سانس‌های ساخته‌شده ناموفق بود."
        } finally {
            isLoading = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("بازگشت", color = Green)
            }
            Text(
                "مدیریت سانس‌های من",
                color = Green,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )
        }

        OutlinedButton(
            onClick = { refreshKey++ },
            enabled = !isLoading && isOnline,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("به‌روزرسانی فهرست", color = Green)
        }

        if (isLoading) {
            CircularProgressIndicator(
                color = Green,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }

        if (message.isNotBlank()) {
            Text(
                message,
                color = if (message.contains("ناموفق") || message.contains("نیست")) Red else Gray,
                fontSize = 13.sp
            )
        }

        sessions.forEach { session ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardBackground),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(session.venueName, color = White, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${session.city}  •  ${gregorianDateToPersian(session.sessionDate) ?: session.sessionDate}  •  ${session.startTime}",
                        color = Gray,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "اعضا: ${persianDigits(session.playersCount.toString())} / ${persianDigits(session.capacity.toString())}",
                        color = Green,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            editingSession = session
                            editCity = session.city
                            editVenue = session.venueName
                            editDate = gregorianDateToPersian(session.sessionDate) ?: ""
                            editTime = session.startTime.take(5)
                            editCapacity = session.capacity.toString()
                            editDescription = session.description
                            editAccessMode = session.accessMode
                            editMemberInviteMode = session.memberInviteMode
                            editSessionMessage = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = isOnline && !isSavingSession
                    ) {
                        Text("ویرایش اطلاعات سانس", color = Green)
                    }
                    if (session.accessMode == "private_approval") {
                        Spacer(Modifier.height(6.dp))
                        Text("لینک دعوت اختصاصی", color = Green, fontWeight = FontWeight.Bold)
                        OutlinedButton(
                            onClick = {
                                val activeToken = token
                                if (activeToken.isNullOrBlank() || !isOnline) {
                                    inviteLinkMessage = inviteLinkMessage + (session.id to "برای ساخت لینک، ورود و اینترنت لازم است.")
                                } else {
                                    scope.launch {
                                        inviteLinkBusy = session.id
                                        inviteLinkMessage = inviteLinkMessage - session.id
                                        try {
                                            val result = ApiClient.createSessionInviteLink(activeToken, session.id)
                                            if (result.success && !result.inviteToken.isNullOrBlank()) {
                                                val shareUri = "kiyar://invite?token=\${result.inviteToken}"
                                                inviteLinks = inviteLinks + (session.id to shareUri)
                                                inviteLinkActive = inviteLinkActive + (session.id to true)
                                                inviteLinkMessage = inviteLinkMessage + (session.id to "لینک ساخته شد. برای ارسال، اشتراک‌گذاری را بزن.")
                                            } else {
                                                inviteLinkMessage = inviteLinkMessage + (session.id to result.message)
                                            }
                                        } finally {
                                            inviteLinkBusy = null
                                        }
                                    }
                                }
                            },
                            enabled = isOnline && inviteLinkBusy == null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (inviteLinkBusy == session.id) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Green)
                            else Text("ساخت لینک دعوت", color = Green)
                        }
                        if (inviteLinks[session.id] != null) {
                            OutlinedButton(
                                onClick = {
                                    val link = inviteLinks[session.id].orEmpty()
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "برای درخواست عضویت در سانس \${session.venueName} در کی‌یار، این لینک را باز کن:\\n$link")
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "اشتراک‌گذاری لینک دعوت"))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = inviteLinkActive[session.id] == true
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, tint = Green)
                                Spacer(Modifier.width(8.dp))
                                Text("اشتراک‌گذاری لینک", color = Green)
                            }
                            OutlinedButton(
                                onClick = {
                                    val link = inviteLinks[session.id].orEmpty()
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("KIYAR invite", link))
                                    Toast.makeText(context, "لینک کپی شد", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = inviteLinkActive[session.id] == true
                            ) { Text("کپی لینک", color = Green) }
                        }
                        OutlinedButton(
                            onClick = {
                                val activeToken = token
                                if (!activeToken.isNullOrBlank() && isOnline) scope.launch {
                                    inviteLinkBusy = session.id
                                    try {
                                        val result = ApiClient.getSessionInviteLinkStatus(activeToken, session.id)
                                        if (result.success) {
                                            inviteLinkActive = inviteLinkActive + (session.id to result.active)
                                            inviteLinkMessage = inviteLinkMessage + (session.id to if (result.active) "لینک فعال است." else "لینک فعالی برای این سانس وجود ندارد.")
                                        } else inviteLinkMessage = inviteLinkMessage + (session.id to result.message)
                                    } finally { inviteLinkBusy = null }
                                }
                            },
                            enabled = isOnline && inviteLinkBusy == null,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("بررسی وضعیت لینک", color = Green) }
                        if (inviteLinkActive[session.id] == true) {
                            OutlinedButton(
                                onClick = {
                                    val activeToken = token
                                    if (!activeToken.isNullOrBlank() && isOnline) scope.launch {
                                        inviteLinkBusy = session.id
                                        try {
                                            val result = ApiClient.revokeSessionInviteLink(activeToken, session.id)
                                            inviteLinkMessage = inviteLinkMessage + (session.id to result.message)
                                            if (result.success) {
                                                inviteLinkActive = inviteLinkActive + (session.id to false)
                                                inviteLinks = inviteLinks - session.id
                                            }
                                        } finally { inviteLinkBusy = null }
                                    }
                                },
                                enabled = isOnline && inviteLinkBusy == null,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("لغو لینک فعال", color = Red) }
                        }
                        inviteLinkMessage[session.id]?.let { Text(it, color = Gray, fontSize = 12.sp) }
                    }
                    OutlinedButton(
                        onClick = {
                            if (expandedSessionId == session.id) {
                                expandedSessionId = null
                            } else {
                                expandedSessionId = session.id
                                if (membersBySession[session.id] == null) {
                                    val activeToken = token
                                    if (activeToken.isNullOrBlank() || !isOnline) {
                                        message = "برای دریافت اعضا، اتصال اینترنت و ورود معتبر لازم است."
                                    } else {
                                        scope.launch {
                                            loadingMembersId = session.id
                                            message = ""
                                            try {
                                                val result = ApiClient.getSessionMembers(
                                                    activeToken,
                                                    session.id
                                                )
                                                if (result.success) {
                                                    membersBySession =
                                                        membersBySession + (session.id to result.members)
                                                } else {
                                                    message = result.message
                                                }
                                            } catch (e: Exception) {
                                                message = "دریافت اعضا ناموفق بود."
                                            } finally {
                                                loadingMembersId = null
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (expandedSessionId == session.id) "بستن اعضا" else "مشاهده و مدیریت اعضا",
                            color = Green
                        )
                    }

                    if (expandedSessionId == session.id) {
                        Spacer(Modifier.height(8.dp))
                        when {
                            loadingMembersId == session.id -> {
                                CircularProgressIndicator(
                                    color = Green,
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                )
                            }
                            membersBySession[session.id] == null -> {
                                Text(
                                    message.ifBlank { "فهرست اعضا هنوز دریافت نشده است." },
                                    color = Gray,
                                    fontSize = 12.sp
                                )
                                TextButton(
                                    onClick = {
                                        val activeToken = token
                                        if (!activeToken.isNullOrBlank() && isOnline) {
                                            scope.launch {
                                                loadingMembersId = session.id
                                                try {
                                                    val result = ApiClient.getSessionMembers(activeToken, session.id)
                                                    if (result.success) {
                                                        membersBySession =
                                                            membersBySession + (session.id to result.members)
                                                        message = ""
                                                    } else message = result.message
                                                } finally {
                                                    loadingMembersId = null
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Text("تلاش دوباره", color = Green)
                                }
                            }
                            membersBySession[session.id].orEmpty().isEmpty() -> {
                                Text("هنوز بازیکنی عضو این سانس نیست.", color = Gray, fontSize = 12.sp)
                            }
                            else -> {
                                membersBySession[session.id].orEmpty().forEach { member ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(member.playerName, color = White, fontSize = 13.sp)
                                            if (member.isCreator) {
                                                Text("سازنده سانس", color = Green, fontSize = 10.sp)
                                            }
                                        }
                                        if (!member.isCreator) {
                                            TextButton(
                                                onClick = {
                                                    pendingRemoval = session.id to member
                                                },
                                                enabled = removingPlayerId == null
                                            ) {
                                                Text("حذف", color = Red)
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = Gray.copy(alpha = 0.15f))
                                }
                            }
                        }
                    }

                    if (session.accessMode == "public_approval" ||
                        session.accessMode == "private_approval"
                    ) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                if (expandedRequestsSessionId == session.id) {
                                    expandedRequestsSessionId = null
                                } else {
                                    expandedRequestsSessionId = session.id
                                    val activeToken = token
                                    if (!activeToken.isNullOrBlank() && isOnline) {
                                        scope.launch {
                                            loadingRequestsSessionId = session.id
                                            message = ""
                                            try {
                                                val result = ApiClient.getSessionJoinRequests(
                                                    activeToken,
                                                    session.id
                                                )
                                                if (result.success) {
                                                    joinRequestsBySession =
                                                        joinRequestsBySession + (session.id to result.requests)
                                                } else {
                                                    message = result.message
                                                }
                                            } catch (e: Exception) {
                                                message = "دریافت درخواست‌های عضویت ناموفق بود."
                                            } finally {
                                                loadingRequestsSessionId = null
                                            }
                                        }
                                    } else {
                                        message = "برای دریافت درخواست‌ها، اینترنت و ورود معتبر لازم است."
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = isOnline && respondingJoinRequestId == null
                        ) {
                            Text(
                                if (expandedRequestsSessionId == session.id) {
                                    "بستن درخواست‌های عضویت"
                                } else {
                                    "بررسی درخواست‌های عضویت"
                                },
                                color = Green
                            )
                        }

                        if (expandedRequestsSessionId == session.id) {
                            Spacer(Modifier.height(6.dp))
                            when {
                                loadingRequestsSessionId == session.id -> {
                                    CircularProgressIndicator(
                                        color = Green,
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    )
                                }
                                joinRequestsBySession[session.id].orEmpty().isEmpty() -> {
                                    Text(
                                        "درخواست عضویت در انتظار بررسی وجود ندارد.",
                                        color = Gray,
                                        fontSize = 12.sp
                                    )
                                    TextButton(
                                        onClick = {
                                            val activeToken = token
                                            if (!activeToken.isNullOrBlank() && isOnline) {
                                                scope.launch {
                                                    loadingRequestsSessionId = session.id
                                                    try {
                                                        val result = ApiClient.getSessionJoinRequests(
                                                            activeToken,
                                                            session.id
                                                        )
                                                        if (result.success) {
                                                            joinRequestsBySession =
                                                                joinRequestsBySession + (session.id to result.requests)
                                                            message = ""
                                                        } else {
                                                            message = result.message
                                                        }
                                                    } finally {
                                                        loadingRequestsSessionId = null
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        Text("تازه‌سازی درخواست‌ها", color = Green)
                                    }
                                }
                                else -> {
                                    joinRequestsBySession[session.id].orEmpty().forEach { request ->
                                        Card(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = Navy.copy(alpha = 0.65f)
                                            ),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    request.playerName.ifBlank { "بازیکن کی‌یار" },
                                                    color = White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (request.playerCode.isNotBlank()) {
                                                    Text(
                                                        request.playerCode,
                                                        color = Gray,
                                                        fontSize = 11.sp
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Button(
                                                        onClick = {
                                                            val activeToken = token
                                                            if (!activeToken.isNullOrBlank() && isOnline) {
                                                                scope.launch {
                                                                    respondingJoinRequestId = request.requestId
                                                                    try {
                                                                        val result = ApiClient.respondToSessionJoinRequest(
                                                                            activeToken,
                                                                            request.requestId,
                                                                            true
                                                                        )
                                                                        message = result.message
                                                                        if (result.success) {
                                                                            joinRequestsBySession =
                                                                                joinRequestsBySession + (
                                                                                    session.id to joinRequestsBySession[session.id].orEmpty()
                                                                                        .filterNot { it.requestId == request.requestId }
                                                                                )
                                                                            refreshKey++
                                                                        }
                                                                    } catch (e: Exception) {
                                                                        message = "تأیید درخواست ناموفق بود."
                                                                    } finally {
                                                                        respondingJoinRequestId = null
                                                                    }
                                                                }
                                                            }
                                                        },
                                                        modifier = Modifier.weight(1f),
                                                        enabled = isOnline && respondingJoinRequestId == null,
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = Green,
                                                            contentColor = Navy
                                                        )
                                                    ) {
                                                        if (respondingJoinRequestId == request.requestId) {
                                                            CircularProgressIndicator(
                                                                modifier = Modifier.size(16.dp),
                                                                color = Navy,
                                                                strokeWidth = 2.dp
                                                            )
                                                        } else Text("تأیید عضویت")
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            val activeToken = token
                                                            if (!activeToken.isNullOrBlank() && isOnline) {
                                                                scope.launch {
                                                                    respondingJoinRequestId = request.requestId
                                                                    try {
                                                                        val result = ApiClient.respondToSessionJoinRequest(
                                                                            activeToken,
                                                                            request.requestId,
                                                                            false
                                                                        )
                                                                        message = result.message
                                                                        if (result.success) {
                                                                            joinRequestsBySession =
                                                                                joinRequestsBySession + (
                                                                                    session.id to joinRequestsBySession[session.id].orEmpty()
                                                                                        .filterNot { it.requestId == request.requestId }
                                                                                )
                                                                        }
                                                                    } catch (e: Exception) {
                                                                        message = "رد درخواست ناموفق بود."
                                                                    } finally {
                                                                        respondingJoinRequestId = null
                                                                    }
                                                                }
                                                            }
                                                        },
                                                        modifier = Modifier.weight(1f),
                                                        enabled = isOnline && respondingJoinRequestId == null,
                                                        colors = ButtonDefaults.outlinedButtonColors(
                                                            contentColor = Red
                                                        )
                                                    ) {
                                                        Text("رد درخواست")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val sessionToEdit = editingSession
    if (sessionToEdit != null) {
        AlertDialog(
            onDismissRequest = { if (!isSavingSession) editingSession = null },
            title = { Text("ویرایش سانس") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = editCity, onValueChange = { editCity = it }, label = { Text("شهر") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editVenue, onValueChange = { editVenue = it }, label = { Text("نام سالن") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editDate, onValueChange = { editDate = it }, label = { Text("تاریخ شمسی (مثلاً ۱۴۰۵/۰۹/۱۵)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editTime, onValueChange = { editTime = it.take(5) }, label = { Text("ساعت شروع (مثلاً ۱۹:۰۰)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editCapacity, onValueChange = { editCapacity = englishDigits(it).filter(Char::isDigit).take(2) }, label = { Text("ظرفیت کل") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editDescription, onValueChange = { editDescription = it.take(1000) }, label = { Text("توضیحات") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    Text("نوع دسترسی", color = Green, fontWeight = FontWeight.Bold)
                    listOf(
                        "public_open" to "عمومی؛ عضویت آزاد",
                        "public_approval" to "عمومی؛ با تأیید سازنده",
                        "private_approval" to "خصوصی؛ با لینک و تأیید سازنده",
                        "private_invite_only" to "خصوصی؛ فقط با دعوت سازنده"
                    ).forEach { (value, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = editAccessMode == value, onClick = {
                                editAccessMode = value
                                if (value == "private_invite_only") editMemberInviteMode = "creator_only"
                            }, enabled = !isSavingSession)
                            Text(label, color = White, fontSize = 12.sp)
                        }
                    }
                    Text("مجوز دعوت اعضا", color = Green, fontWeight = FontWeight.Bold)
                    listOf(
                        "creator_only" to "فقط سازنده",
                        "member_approval" to "اعضا دعوت کنند؛ با تأیید سازنده",
                        "member_auto_accept" to "اعضا دعوت کنند؛ پذیرش خودکار"
                    ).forEach { (value, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = editMemberInviteMode == value,
                                onClick = { editMemberInviteMode = value },
                                enabled = !isSavingSession && editAccessMode != "private_invite_only"
                            )
                            Text(label, color = if (editAccessMode == "private_invite_only") Gray else White, fontSize = 12.sp)
                        }
                    }
                    if (editSessionMessage.isNotBlank()) {
                        Text(editSessionMessage, color = Red, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSavingSession && isOnline,
                    onClick = {
                        val activeToken = token
                        val convertedDate = persianDateToGregorian(editDate.trim())
                        val cleanTime = englishDigits(editTime.trim())
                        val cleanCapacity = englishDigits(editCapacity.trim()).toIntOrNull()
                        when {
                            activeToken.isNullOrBlank() -> editSessionMessage = "ورود معتبر در دسترس نیست."
                            !isOnline -> editSessionMessage = "اتصال اینترنت برقرار نیست."
                            editCity.trim().isBlank() -> editSessionMessage = "شهر را وارد کن."
                            editVenue.trim().isBlank() -> editSessionMessage = "نام سالن را وارد کن."
                            convertedDate == null -> editSessionMessage = "تاریخ شمسی معتبر وارد کن."
                            !cleanTime.matches(Regex("^(?:[01]\\d|2[0-3]):[0-5]\\d$")) -> editSessionMessage = "ساعت را به شکل ۱۹:۰۰ وارد کن."
                            cleanCapacity == null || cleanCapacity !in 2..30 -> editSessionMessage = "ظرفیت باید بین ۲ تا ۳۰ نفر باشد."
                            cleanCapacity < sessionToEdit.playersCount -> editSessionMessage = "ظرفیت نمی‌تواند از تعداد اعضای فعلی کمتر باشد."
                            else -> scope.launch {
                                isSavingSession = true
                                editSessionMessage = ""
                                try {
                                    val result = ApiClient.updateSession(
                                        token = activeToken,
                                        sessionId = sessionToEdit.id,
                                        city = editCity.trim(),
                                        venueName = editVenue.trim(),
                                        sessionDate = convertedDate,
                                        startTime = cleanTime,
                                        capacity = cleanCapacity,
                                        description = editDescription.trim(),
                                        accessMode = editAccessMode,
                                        memberInviteMode = if (editAccessMode == "private_invite_only") "creator_only" else editMemberInviteMode
                                    )
                                    if (result.success) {
                                        editingSession = null
                                        refreshKey++
                                        membersBySession = membersBySession - sessionToEdit.id
                                        joinRequestsBySession = joinRequestsBySession - sessionToEdit.id
                                        message = "اطلاعات سانس با موفقیت ویرایش شد."
                                    } else {
                                        editSessionMessage = result.message
                                    }
                                } catch (e: Exception) {
                                    editSessionMessage = "ویرایش سانس ناموفق بود."
                                } finally {
                                    isSavingSession = false
                                }
                            }
                        }
                    }
                ) {
                    if (isSavingSession) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Green)
                    else Text("ذخیره تغییرات", color = Green)
                }
            },
            dismissButton = {
                TextButton(enabled = !isSavingSession, onClick = { editingSession = null }) {
                    Text("انصراف", color = Gray)
                }
            },
            containerColor = CardBackground,
            titleContentColor = White,
            textContentColor = White
        )
    }

    val removal = pendingRemoval
    if (removal != null) {
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text("حذف بازیکن") },
            text = { Text("آیا مطمئنی ${removal.second.playerName} از این سانس حذف شود؟") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRemoval = null
                        val activeToken = token
                        if (!activeToken.isNullOrBlank() && isOnline) {
                            scope.launch {
                                removingPlayerId = removal.second.userId
                                try {
                                    val result = ApiClient.removeSessionPlayer(
                                        activeToken,
                                        removal.first,
                                        removal.second.userId
                                    )
                                    if (result.success) {
                                        val updatedMembers = membersBySession[removal.first]
                                            .orEmpty()
                                            .filterNot { it.userId == removal.second.userId }
                                        membersBySession =
                                            membersBySession + (removal.first to updatedMembers)
                                        sessions = sessions.map { item ->
                                            if (item.id == removal.first) {
                                                item.copy(
                                                    playersCount = result.playersCount,
                                                    status = result.status
                                                )
                                            } else item
                                        }
                                        message = "بازیکن از سانس حذف شد."
                                    } else {
                                        message = result.message
                                    }
                                } catch (e: Exception) {
                                    message = "حذف بازیکن ناموفق بود."
                                } finally {
                                    removingPlayerId = null
                                }
                            }
                        } else {
                            message = "اتصال اینترنت یا ورود معتبر در دسترس نیست."
                        }
                    }
                ) {
                    Text("حذف بازیکن", color = Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}


@Composable
private fun SessionInvitationScreen(
    token: String?,
    isOnline: Boolean
) {
    var selectedMode by remember { mutableStateOf("received") }
    var sessions by remember { mutableStateOf<List<SessionItem>>(emptyList()) }
    var selectedSessionId by remember { mutableStateOf<Long?>(null) }
    var playerCodeInput by remember { mutableStateOf("") }
    var isLoadingSessions by remember { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var messageIsError by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }

    var invitations by remember {
        mutableStateOf<List<ReceivedSessionInvitation>>(emptyList())
    }
    var isLoadingInvitations by remember { mutableStateOf(false) }
    var respondingInvitationId by remember { mutableStateOf<Long?>(null) }
    var invitationMessage by remember { mutableStateOf("") }
    var invitationMessageIsError by remember { mutableStateOf(false) }
    var invitationRefreshKey by remember { mutableIntStateOf(0) }

    val scope = rememberCoroutineScope()

    LaunchedEffect(token, isOnline, refreshKey) {
        if (selectedMode != "send") return@LaunchedEffect
        if (token.isNullOrBlank()) {
            message = "اطلاعات ورود در دسترس نیست."
            messageIsError = true
            return@LaunchedEffect
        }
        if (!isOnline) {
            message = "برای دریافت سانس‌ها، اینترنت را وصل کن."
            messageIsError = true
            return@LaunchedEffect
        }
        isLoadingSessions = true
        message = ""
        try {
            val result = ApiClient.getSessions(token)
            if (result.success) {
                sessions = result.sessions.filter { it.isCreator }
                if (selectedSessionId?.let { id -> sessions.none { it.id == id } } == true) {
                    selectedSessionId = null
                }
                if (sessions.isEmpty()) {
                    message = "برای دعوت بازیکن، ابتدا باید یک سانس ایجاد کنی."
                    messageIsError = false
                }
            } else {
                message = result.message
                messageIsError = true
            }
        } catch (e: Exception) {
            message = "دریافت سانس‌ها ناموفق بود."
            messageIsError = true
        } finally {
            isLoadingSessions = false
        }
    }

    LaunchedEffect(token, isOnline, invitationRefreshKey, selectedMode) {
        if (selectedMode != "received") return@LaunchedEffect
        if (token.isNullOrBlank()) {
            invitationMessage = "اطلاعات ورود در دسترس نیست."
            invitationMessageIsError = true
            return@LaunchedEffect
        }
        if (!isOnline) {
            invitationMessage = "برای دریافت دعوت‌ها، اینترنت را وصل کن."
            invitationMessageIsError = true
            return@LaunchedEffect
        }
        isLoadingInvitations = true
        invitationMessage = ""
        try {
            val result = ApiClient.getSessionInvitations(token)
            if (result.success) {
                invitations = result.invitations
                if (invitations.isEmpty()) {
                    invitationMessage = "در حال حاضر دعوت جدیدی نداری."
                    invitationMessageIsError = false
                }
            } else {
                invitationMessage = result.message
                invitationMessageIsError = true
            }
        } catch (e: Exception) {
            invitationMessage = "دریافت دعوت‌ها ناموفق بود."
            invitationMessageIsError = true
        } finally {
            isLoadingInvitations = false
        }
    }

    val selectedSession = sessions.firstOrNull { it.id == selectedSessionId }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "دعوت‌ها",
            color = Green,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { selectedMode = "received" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedMode == "received") Green else CardBackground,
                    contentColor = if (selectedMode == "received") Navy else White
                )
            ) {
                Text("دعوت‌های دریافتی")
            }
            Button(
                onClick = { selectedMode = "send" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedMode == "send") Green else CardBackground,
                    contentColor = if (selectedMode == "send") Navy else White
                )
            ) {
                Text("دعوت بازیکن")
            }
        }

        if (selectedMode == "received") {
            OutlinedButton(
                onClick = { invitationRefreshKey++ },
                enabled = isOnline && !isLoadingInvitations && respondingInvitationId == null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("به‌روزرسانی دعوت‌ها", color = Green)
            }
            if (isLoadingInvitations) {
                CircularProgressIndicator(
                    color = Green,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
            invitations.forEach { invitation ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CardBackground)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "دعوت به بازی فوتسال",
                                color = Green,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                when (invitation.status) {
                                    "pending" -> "در انتظار پاسخ"
                                    "accepted" -> "پذیرفته‌شده"
                                    "rejected" -> "ردشده"
                                    "cancelled" -> "لغوشده"
                                    else -> invitation.status
                                },
                                color = if (invitation.status == "pending") Green else Gray,
                                fontSize = 11.sp
                            )
                        }
                        Text("دعوت‌کننده: ${invitation.inviterName}", color = White)
                        Text(invitation.venueName, color = White, fontWeight = FontWeight.Bold)
                        Text(
                            listOf(
                                invitation.city,
                                gregorianDateToPersian(invitation.sessionDate) ?: invitation.sessionDate,
                                invitation.startTime
                            ).filter { it.isNotBlank() }.joinToString(" • "),
                            color = Gray,
                            fontSize = 12.sp
                        )
                        if (invitation.capacity > 0) {
                            Text(
                                "ظرفیت: ${persianDigits(invitation.playersCount.toString())} از ${persianDigits(invitation.capacity.toString())}",
                                color = Gray,
                                fontSize = 12.sp
                            )
                        }
                        if (invitation.status == "pending") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val activeToken = token
                                        if (!activeToken.isNullOrBlank() && isOnline) {
                                            scope.launch {
                                                respondingInvitationId = invitation.id
                                                invitationMessage = ""
                                                try {
                                                    val result = ApiClient.respondToSessionInvitation(
                                                        activeToken,
                                                        invitation.id,
                                                        true
                                                    )
                                                    invitationMessage = result.message
                                                    invitationMessageIsError = !result.success
                                                    if (result.success) {
                                                        invitations = invitations.map {
                                                            if (it.id == invitation.id) it.copy(status = "accepted") else it
                                                        }
                                                    }
                                                } finally {
                                                    respondingInvitationId = null
                                                }
                                            }
                                        }
                                    },
                                    enabled = isOnline && respondingInvitationId == null,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Green,
                                        contentColor = Navy
                                    )
                                ) {
                                    if (respondingInvitationId == invitation.id) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Navy
                                        )
                                    } else Text("قبول دعوت")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val activeToken = token
                                        if (!activeToken.isNullOrBlank() && isOnline) {
                                            scope.launch {
                                                respondingInvitationId = invitation.id
                                                invitationMessage = ""
                                                try {
                                                    val result = ApiClient.respondToSessionInvitation(
                                                        activeToken,
                                                        invitation.id,
                                                        false
                                                    )
                                                    invitationMessage = result.message
                                                    invitationMessageIsError = !result.success
                                                    if (result.success) {
                                                        invitations = invitations.map {
                                                            if (it.id == invitation.id) it.copy(status = "rejected") else it
                                                        }
                                                    }
                                                } finally {
                                                    respondingInvitationId = null
                                                }
                                            }
                                        }
                                    },
                                    enabled = isOnline && respondingInvitationId == null,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Red)
                                ) {
                                    Text("رد دعوت")
                                }
                            }
                        }
                    }
                }
            }
            if (invitationMessage.isNotBlank()) {
                Text(
                    invitationMessage,
                    color = if (invitationMessageIsError) Red else Green,
                    fontSize = 13.sp
                )
            }
        } else {
            Text(
                "شناسه اختصاصی بازیکن را وارد کن تا برای او دعوت ارسال شود.",
                color = Gray,
                fontSize = 13.sp
            )
            OutlinedButton(
                onClick = { refreshKey++ },
                enabled = isOnline && !isLoadingSessions && !isSending,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("به‌روزرسانی سانس‌های من", color = Green)
            }
            if (isLoadingSessions) {
                CircularProgressIndicator(
                    color = Green,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
            if (sessions.isNotEmpty()) {
                Text("۱. سانس موردنظر را انتخاب کن", color = White, fontWeight = FontWeight.Bold)
                sessions.forEach { session ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedSessionId == session.id) Color(0xFF294B55) else CardBackground
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(session.venueName, color = White, fontWeight = FontWeight.Bold)
                                Text(
                                    "${session.city} • ${gregorianDateToPersian(session.sessionDate) ?: session.sessionDate} • ${session.startTime}",
                                    color = Gray,
                                    fontSize = 12.sp
                                )
                                Text(
                                    "ظرفیت: ${persianDigits(session.playersCount.toString())} از ${persianDigits(session.capacity.toString())}",
                                    color = Green,
                                    fontSize = 12.sp
                                )
                            }
                            RadioButton(
                                selected = selectedSessionId == session.id,
                                onClick = { selectedSessionId = session.id },
                                enabled = !isSending,
                                colors = RadioButtonDefaults.colors(selectedColor = Green, unselectedColor = Gray)
                            )
                        }
                    }
                }
                Text("۲. شناسه بازیکن", color = White, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = playerCodeInput,
                    onValueChange = {
                        playerCodeInput = it.uppercase().filter { ch ->
                            ch.isLetterOrDigit() || ch == '-'
                        }.take(16)
                        message = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSending,
                    singleLine = true,
                    label = { Text("مثلاً KIYAR-A82K9F12BC") },
                    placeholder = { Text("KIYAR-XXXXXXXXXX") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    shape = RoundedCornerShape(14.dp),
                    colors = authFieldColors()
                )
                Button(
                    onClick = {
                        val activeToken = token
                        val code = playerCodeInput.trim()
                        when {
                            activeToken.isNullOrBlank() -> {
                                message = "ورود معتبر در دسترس نیست."
                                messageIsError = true
                            }
                            !isOnline -> {
                                message = "اتصال اینترنت برقرار نیست."
                                messageIsError = true
                            }
                            selectedSessionId == null -> {
                                message = "ابتدا یک سانس را انتخاب کن."
                                messageIsError = true
                            }
                            !code.matches(Regex("^KIYAR-[A-F0-9]{10}$")) -> {
                                message = "شناسه باید با قالب KIYAR- و ۱۰ کاراکتر باشد."
                                messageIsError = true
                            }
                            selectedSession?.let { it.playersCount >= it.capacity } == true -> {
                                message = "ظرفیت این سانس تکمیل شده است."
                                messageIsError = true
                            }
                            else -> {
                                scope.launch {
                                    isSending = true
                                    message = ""
                                    try {
                                        val result = ApiClient.sendSessionInvitation(
                                            activeToken!!,
                                            selectedSessionId!!,
                                            code
                                        )
                                        message = result.message
                                        messageIsError = !result.success
                                        if (result.success) playerCodeInput = ""
                                    } catch (e: Exception) {
                                        message = "ارسال دعوت ناموفق بود."
                                        messageIsError = true
                                    } finally {
                                        isSending = false
                                    }
                                }
                            }
                        }
                    },
                    enabled = !isSending && isOnline && !isLoadingSessions && sessions.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Green,
                        contentColor = Navy,
                        disabledContainerColor = Gray
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isSending) {
                        CircularProgressIndicator(modifier = Modifier.size(21.dp), color = Navy)
                    } else Text("ارسال دعوت")
                }
            }
            if (message.isNotBlank()) {
                Text(message, color = if (messageIsError) Red else Green, fontSize = 13.sp)
            }
        }
    }
}
