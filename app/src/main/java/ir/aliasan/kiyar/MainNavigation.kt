package ir.aliasan.kiyar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val NavNavy = Color(0xFF101D35)
private val NavGreen = Color(0xFF25C878)
private val NavGray = Color(0xFFB8C2D1)

enum class KiyarTab(val title: String) {
    HOME("خانه"),
    SESSIONS("سانس‌ها"),
    CREATE("ایجاد سانس"),
    INVITE("دعوت دوستان"),
    PROFILE("پروفایل")
}

@Composable
fun MainNavigation(
    playerName: String,
    credits: Int,
    onTabSelected: (KiyarTab) -> Unit
) {
    var selectedTab by remember {
        mutableStateOf(KiyarTab.HOME)
    }

    Scaffold(
        containerColor = NavNavy,
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF172743),
                contentColor = Color.White
            ) {
                NavigationBarItem(
                    selected = selectedTab == KiyarTab.HOME,
                    onClick = {
                        selectedTab = KiyarTab.HOME
                        onTabSelected(KiyarTab.HOME)
                    },
                    icon = {
                        Icon(Icons.Default.Home, null)
                    },
                    label = { Text("خانه") },
                    colors = navColors()
                )

                NavigationBarItem(
                    selected = selectedTab == KiyarTab.SESSIONS,
                    onClick = {
                        selectedTab = KiyarTab.SESSIONS
                        onTabSelected(KiyarTab.SESSIONS)
                    },
                    icon = {
                        Icon(Icons.Default.Favorite, null)
                    },
                    label = { Text("سانس‌ها") },
                    colors = navColors()
                )

                NavigationBarItem(
                    selected = selectedTab == KiyarTab.CREATE,
                    onClick = {
                        selectedTab = KiyarTab.CREATE
                        onTabSelected(KiyarTab.CREATE)
                    },
                    icon = {
                        Icon(
                            Icons.Default.AddCircle,
                            null,
                            tint = NavGreen,
                            modifier = Modifier.size(30.dp)
                        )
                    },
                    label = {
                        Text(
                            "ایجاد",
                            color = NavGreen,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = navColors()
                )

                NavigationBarItem(
                    selected = selectedTab == KiyarTab.INVITE,
                    onClick = {
                        selectedTab = KiyarTab.INVITE
                        onTabSelected(KiyarTab.INVITE)
                    },
                    icon = {
                        Icon(Icons.Default.Person, null)
                    },
                    label = { Text("دعوت") },
                    colors = navColors()
                )

                NavigationBarItem(
                    selected = selectedTab == KiyarTab.PROFILE,
                    onClick = {
                        selectedTab = KiyarTab.PROFILE
                        onTabSelected(KiyarTab.PROFILE)
                    },
                    icon = {
                        Icon(Icons.Default.Person, null)
                    },
                    label = { Text("پروفایل") },
                    colors = navColors()
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(NavNavy)
                .padding(20.dp)
        ) {
            when (selectedTab) {
                KiyarTab.HOME -> {
                    Text(
                        "سلام ${playerName.ifBlank { "بازیکن" }}",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(20.dp))

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF1B2B48)
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                "اعتبار ایجاد سانس",
                                color = NavGray
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                credits.toString(),
                                color = NavGreen,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Spacer(Modifier.height(24.dp))

                    Text(
                        "به کی‌یار خوش آمدی!",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                KiyarTab.SESSIONS -> PlaceholderTab(
                    "سانس‌های من",
                    "اینجا سانس‌های فعال و آینده نمایش داده می‌شوند."
                )

                KiyarTab.CREATE -> PlaceholderTab(
                    "ایجاد سانس",
                    "در این بخش می‌توانی سانس فوتسال جدید ایجاد کنی."
                )

                KiyarTab.INVITE -> PlaceholderTab(
                    "دعوت دوستان",
                    "کد دعوت اختصاصی تو در این بخش نمایش داده می‌شود."
                )

                KiyarTab.PROFILE -> PlaceholderTab(
                    "پروفایل",
                    "اطلاعات حساب کاربری تو در این بخش قرار می‌گیرد."
                )
            }
        }
    }
}

@Composable
private fun PlaceholderTab(
    title: String,
    description: String
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            title,
            color = NavGreen,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(14.dp))

        Text(
            description,
            color = NavGray,
            fontSize = 15.sp
        )
    }
}

@Composable
private fun navColors() =
    NavigationBarItemDefaults.colors(
        selectedIconColor = NavGreen,
        selectedTextColor = NavGreen,
        unselectedIconColor = NavGray,
        unselectedTextColor = NavGray,
        indicatorColor = Color(0xFF263B5D)
    )
