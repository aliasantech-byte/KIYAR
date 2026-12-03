package ir.aliasan.kiyar

data class UserInfo(
    val id: Long,
    val email: String,
    val playerName: String?,
    val playerCode: String?,
    val profileCompleted: Boolean,
    val emailVerified: Boolean
)