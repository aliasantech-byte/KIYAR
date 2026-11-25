package ir.aliasan.kiyar

data class VerifyCodeResult(
    val success: Boolean,
    val message: String,
    val token: String? = null,
    val userId: Long? = null,
    val email: String? = null,
    val playerName: String? = null,
    val profileCompleted: Boolean = false
)
