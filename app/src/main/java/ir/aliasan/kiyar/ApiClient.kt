package ir.aliasan.kiyar

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONException
import java.net.HttpURLConnection
import java.net.URL
import java.io.IOException

data class ApiResult(
    val success: Boolean,
    val message: String
)

data class CreditsResult(
    val success: Boolean,
    val message: String,
    val credits: Int = 0
)

data class CreateSessionResult(
    val success: Boolean,
    val message: String,
    val sessionId: Long? = null,
    val credits: Int = 0
)

data class SessionItem(
    val id: Long,
    val city: String,
    val venueName: String,
    val sessionDate: String,
    val startTime: String,
    val capacity: Int,
    val description: String,
    val playersCount: Int,
    val status: String,
    val isCreator: Boolean,
    val isJoined: Boolean
)

data class SessionsResult(
    val success: Boolean,
    val message: String,
    val sessions: List<SessionItem> = emptyList()
)

data class JoinSessionResult(
    val success: Boolean,
    val message: String,
    val sessionId: Long? = null,
    val playersCount: Int = 0,
    val capacity: Int = 0,
    val status: String = "",
    val alreadyJoined: Boolean = false
)

data class LeaveSessionResult(
    val success: Boolean,
    val message: String,
    val sessionId: Long? = null,
    val playersCount: Int = 0,
    val capacity: Int = 0,
    val status: String = ""
)

data class SessionMember(
    val userId: Long,
    val playerName: String,
    val joinedAt: String,
    val isCreator: Boolean
)

data class SessionMembersResult(
    val success: Boolean,
    val message: String,
    val members: List<SessionMember> = emptyList()
)


data class SendSessionInvitationResult(
    val success: Boolean,
    val message: String,
    val invitationId: Long? = null,
    val sessionId: Long? = null,
    val inviteeUserId: Long? = null,
    val status: String = ""
)

data class ReceivedSessionInvitation(
    val id: Long,
    val inviterName: String,
    val venueName: String,
    val city: String,
    val sessionDate: String,
    val startTime: String,
    val capacity: Int,
    val playersCount: Int,
    val status: String
)

data class SessionInvitationsResult(
    val success: Boolean,
    val message: String,
    val invitations: List<ReceivedSessionInvitation> = emptyList()
)

data class RemoveSessionPlayerResult(
    val success: Boolean,
    val message: String,
    val sessionId: Long? = null,
    val playerUserId: Long? = null,
    val playersCount: Int = 0,
    val capacity: Int = 0,
    val status: String = ""
)

object ApiClient {

    private const val BASE_URL =
        "https://aliasan.ir/api/auth/"

    private suspend fun post(
        endpoint: String,
        body: JSONObject,
        token: String? = null
    ): JSONObject = withContext(Dispatchers.IO) {

        var connection: HttpURLConnection? = null

        try {
            connection = URL(BASE_URL + endpoint)
                .openConnection() as HttpURLConnection

            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.doOutput = true

            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=UTF-8"
            )

            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            if (!token.isNullOrBlank()) {
                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $token"
                )
            }

            connection.outputStream.bufferedWriter(
                Charsets.UTF_8
            ).use { writer ->
                writer.write(body.toString())
            }

            val statusCode = connection.responseCode

            val stream = if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val responseText = stream
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()

            if (responseText.isBlank()) {
                throw IOException(
                    "پاسخ سرور خالی است. HTTP: $statusCode"
                )
            }

            try {
                JSONObject(responseText)
            } catch (e: JSONException) {
                val preview = responseText
                    .take(500)
                    .replace("\n", " ")
                    .replace("\r", " ")

                throw IOException(
                    "JSON نامعتبر | HTTP: $statusCode | پاسخ: $preview",
                    e
                )
            }

        } finally {
            connection?.disconnect()
        }
    }

    private suspend fun get(
        endpoint: String,
        token: String
    ): JSONObject = withContext(Dispatchers.IO) {

        var connection: HttpURLConnection? = null

        try {
            connection = URL(BASE_URL + endpoint)
                .openConnection() as HttpURLConnection

            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )

            val statusCode = connection.responseCode

            val stream = if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val responseText = stream
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()

            if (responseText.isBlank()) {
                throw IOException(
                    "پاسخ سرور خالی است. HTTP: $statusCode"
                )
            }

            try {
                JSONObject(responseText)
            } catch (e: JSONException) {
                throw IOException(
                    "JSON نامعتبر | HTTP: $statusCode | پاسخ: ${
                        responseText.take(500)
                    }",
                    e
                )
            }

        } finally {
            connection?.disconnect()
        }
    }

    suspend fun getCurrentUser(
        token: String
    ): UserInfo? {
        return try {
            val response = get("me.php", token)

            if (!response.optBoolean("success", false)) {
                return null
            }

            val data = response.optJSONObject("data")
                ?: return null

            val user = data.optJSONObject("user")
                ?: return null

            val id = user.optLong("id", 0L)
            val email = user.optString("email")

            if (id <= 0 || email.isBlank()) {
                return null
            }

            UserInfo(
                id = id,
                email = email,
                playerName = user.optString("player_name")
                    .takeIf {
                        it.isNotBlank() && it != "null"
                    },
                playerCode = user.optString("player_code")
                    .takeIf {
                        it.isNotBlank() && it != "null"
                    },
                profileCompleted = user.optBoolean(
                    "profile_completed",
                    false
                ),
                emailVerified = user.optBoolean(
                    "email_verified",
                    false
                )
            )

        } catch (e: Exception) {
            null
        }
    }

    suspend fun getCredits(
        token: String
    ): CreditsResult {
        return try {
            val response = get("credits.php", token)

            val success = response.optBoolean(
                "success",
                false
            )

            val data = response.optJSONObject("data")

            CreditsResult(
                success = success,
                message = response.optString(
                    "message",
                    "پاسخ نامعتبر از سرور"
                ),
                credits = if (success) {
                    data?.optInt("credits", 0) ?: 0
                } else {
                    0
                }
            )

        } catch (e: Exception) {
            CreditsResult(
                success = false,
                message = "خطای فنی: ${e.javaClass.simpleName} - ${
                    e.message ?: "بدون جزئیات"
                }"
            )
        }
    }

    suspend fun createSession(
        token: String,
        city: String,
        venueName: String,
        sessionDate: String,
        startTime: String,
        capacity: Int,
        description: String = ""
    ): CreateSessionResult {

        return try {

            val body = JSONObject().apply {
                put("city", city.trim())
                put("venue_name", venueName.trim())
                put("session_date", sessionDate)
                put("start_time", startTime)
                put("capacity", capacity)
                put("description", description.trim())
            }

            val response = post(
                endpoint = "create-session.php",
                body = body,
                token = token
            )

            val success = response.optBoolean(
                "success",
                false
            )

            val data = response.optJSONObject("data")

            CreateSessionResult(
                success = success,
                message = response.optString(
                    "message",
                    "پاسخ نامعتبر از سرور"
                ),
                sessionId = data?.optLong(
                    "session_id",
                    0L
                )?.takeIf { it > 0 },
                credits = data?.optInt("credits", 0) ?: 0
            )

        } catch (e: Exception) {

            CreateSessionResult(
                success = false,
                message = "خطای فنی: ${e.javaClass.simpleName} - ${
                    e.message ?: "بدون جزئیات"
                }"
            )
        }
    }

    suspend fun getSessions(
        token: String
    ): SessionsResult {
        return try {
            val response = get("list-sessions.php", token)

            val success = response.optBoolean(
                "success",
                false
            )

            val message = response.optString(
                "message",
                "پاسخ نامعتبر از سرور"
            )

            if (!success) {
                return SessionsResult(
                    success = false,
                    message = message
                )
            }

            val data = response.optJSONObject("data")
            val array = data?.optJSONArray("sessions")

            val sessions = mutableListOf<SessionItem>()

            if (array != null) {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue

                    sessions.add(
                        SessionItem(
                            id = item.optLong("id"),
                            city = item.optString("city"),
                            venueName = item.optString("venue_name"),
                            sessionDate = item.optString("session_date"),
                            startTime = item.optString("start_time"),
                            capacity = item.optInt("capacity"),
                            description = item.optString("description"),
                            playersCount = item.optInt("players_count"),
                            status = item.optString("status"),
                            isCreator = item.optInt("is_creator") == 1,
                            isJoined = item.optInt("is_joined") == 1
                        )
                    )
                }
            }

            SessionsResult(
                success = true,
                message = message,
                sessions = sessions
            )

        } catch (e: Exception) {
            SessionsResult(
                success = false,
                message = "خطای فنی: ${e.javaClass.simpleName} - ${
                    e.message ?: "ارتباط با سرور برقرار نشد."
                }"
            )
        }
    }

    suspend fun getSessionMembers(
        token: String,
        sessionId: Long
    ): SessionMembersResult {
        return try {
            if (sessionId <= 0L) {
                return SessionMembersResult(
                    success = false,
                    message = "شناسه سانس معتبر نیست."
                )
            }

            val response = get(
                "get-session-members.php?session_id=$sessionId",
                token
            )

            val success = response.optBoolean("success", false)
            val data = response.optJSONObject("data")
            val array = data?.optJSONArray("members")
            val members = mutableListOf<SessionMember>()

            if (success && array != null) {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val userId = item.optLong("user_id", 0L)
                    if (userId <= 0L) continue

                    members.add(
                        SessionMember(
                            userId = userId,
                            playerName = item.optString(
                                "player_name",
                                "بازیکن کی‌یار"
                            ).takeIf { it.isNotBlank() && it != "null" }
                                ?: "بازیکن کی‌یار",
                            joinedAt = item.optString("joined_at", ""),
                            isCreator = item.optBoolean(
                                "is_creator",
                                item.optInt("is_creator", 0) == 1
                            )
                        )
                    )
                }
            }

            SessionMembersResult(
                success = success,
                message = response.optString(
                    "message",
                    "پاسخ نامعتبر از سرور"
                ),
                members = members
            )
        } catch (e: Exception) {
            SessionMembersResult(
                success = false,
                message = "خطای فنی در دریافت اعضای سانس: ${e.message ?: "ارتباط با سرور برقرار نشد."}"
            )
        }
    }

    suspend fun removeSessionPlayer(
        token: String,
        sessionId: Long,
        playerUserId: Long
    ): RemoveSessionPlayerResult {
        return try {
            if (sessionId <= 0L || playerUserId <= 0L) {
                return RemoveSessionPlayerResult(
                    success = false,
                    message = "شناسه سانس یا بازیکن معتبر نیست."
                )
            }

            val body = JSONObject().apply {
                put("session_id", sessionId)
                put("player_user_id", playerUserId)
            }

            val response = post(
                endpoint = "remove-session-player.php",
                body = body,
                token = token
            )
            val data = response.optJSONObject("data")

            RemoveSessionPlayerResult(
                success = response.optBoolean("success", false),
                message = response.optString("message", "پاسخ نامعتبر از سرور"),
                sessionId = data?.optLong("session_id", 0L)?.takeIf { it > 0L },
                playerUserId = data?.optLong("player_user_id", 0L)?.takeIf { it > 0L },
                playersCount = data?.optInt("players_count", 0) ?: 0,
                capacity = data?.optInt("capacity", 0) ?: 0,
                status = data?.optString("status", "").orEmpty()
            )
        } catch (e: Exception) {
            RemoveSessionPlayerResult(
                success = false,
                message = "خطای فنی: ${e.javaClass.simpleName} - ${e.message ?: "ارتباط با سرور برقرار نشد."}"
            )
        }
    }

    suspend fun leaveSession(
        token: String,
        sessionId: Long
    ): LeaveSessionResult {
        return try {
            if (sessionId <= 0L) {
                return LeaveSessionResult(
                    success = false,
                    message = "شناسه سانس معتبر نیست."
                )
            }

            val body = JSONObject().apply {
                put("session_id", sessionId)
            }

            val response = post(
                endpoint = "leave-session.php",
                body = body,
                token = token
            )

            val data = response.optJSONObject("data")

            LeaveSessionResult(
                success = response.optBoolean("success", false),
                message = response.optString(
                    "message",
                    "پاسخ نامعتبر از سرور"
                ),
                sessionId = data?.optLong("session_id", 0L)
                    ?.takeIf { it > 0L },
                playersCount = data?.optInt("players_count", 0) ?: 0,
                capacity = data?.optInt("capacity", 0) ?: 0,
                status = data?.optString("status", "").orEmpty()
            )
        } catch (e: Exception) {
            LeaveSessionResult(
                success = false,
                message = "خطای فنی: ${e.javaClass.simpleName} - ${e.message ?: "ارتباط با سرور برقرار نشد."}"
            )
        }
    }

    suspend fun joinSession(
        token: String,
        sessionId: Long
    ): JoinSessionResult {
        return try {
            if (sessionId <= 0L) {
                return JoinSessionResult(
                    success = false,
                    message = "شناسه سانس معتبر نیست."
                )
            }

            val body = JSONObject().apply {
                put("session_id", sessionId)
            }

            val response = post(
                endpoint = "join-session.php",
                body = body,
                token = token
            )

            val data = response.optJSONObject("data")

            JoinSessionResult(
                success = response.optBoolean("success", false),
                message = response.optString(
                    "message",
                    "پاسخ نامعتبر از سرور"
                ),
                sessionId = data?.optLong("session_id", 0L)
                    ?.takeIf { it > 0L },
                playersCount = data?.optInt("players_count", 0) ?: 0,
                capacity = data?.optInt("capacity", 0) ?: 0,
                status = data?.optString("status", "").orEmpty(),
                alreadyJoined = data?.optBoolean(
                    "already_joined",
                    false
                ) ?: false
            )

        } catch (e: Exception) {
            JoinSessionResult(
                success = false,
                message = "خطای فنی: ${e.javaClass.simpleName} - ${e.message ?: "ارتباط با سرور برقرار نشد."}"
            )
        }
    }

    suspend fun getSessionInvitations(token: String): SessionInvitationsResult {
        return try {
            val response = get("get-session-invitations.php", token)
            val success = response.optBoolean("success", false)
            val data = response.optJSONObject("data")
            val array = data?.optJSONArray("invitations")
            val invitations = mutableListOf<ReceivedSessionInvitation>()

            if (success && array != null) {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val invitationId = item.optLong(
                        "invitation_id",
                        item.optLong("id", 0L)
                    )
                    if (invitationId <= 0L) continue
                    invitations.add(
                        ReceivedSessionInvitation(
                            id = invitationId,
                            inviterName = item.optString("inviter_name", "بازیکن کی‌یار")
                                .takeIf { it.isNotBlank() && it != "null" } ?: "بازیکن کی‌یار",
                            venueName = item.optString("venue_name", "سالن فوتسال")
                                .takeIf { it.isNotBlank() && it != "null" } ?: "سالن فوتسال",
                            city = item.optString("city", ""),
                            sessionDate = item.optString("session_date", ""),
                            startTime = item.optString("start_time", ""),
                            capacity = item.optInt("capacity", 0),
                            playersCount = item.optInt("players_count", 0),
                            status = item.optString("status", "pending")
                        )
                    )
                }
            }
            SessionInvitationsResult(
                success = success,
                message = response.optString("message", "پاسخ نامعتبر از سرور"),
                invitations = invitations
            )
        } catch (e: Exception) {
            SessionInvitationsResult(
                success = false,
                message = "دریافت دعوت‌ها ناموفق بود: ${e.message ?: "ارتباط با سرور برقرار نشد."}"
            )
        }
    }

    suspend fun respondToSessionInvitation(
        token: String,
        invitationId: Long,
        accept: Boolean
    ): ApiResult {
        return try {
            if (invitationId <= 0L) {
                return ApiResult(false, "شناسه دعوت معتبر نیست.")
            }
            val body = JSONObject().apply {
                put("invitation_id", invitationId)
            }
            val endpoint = if (accept) {
                "accept-session-invitation.php"
            } else {
                "reject-session-invitation.php"
            }
            val response = post(endpoint, body, token)
            ApiResult(
                success = response.optBoolean("success", false),
                message = response.optString("message", "پاسخ نامعتبر از سرور")
            )
        } catch (e: Exception) {
            ApiResult(false, "ثبت پاسخ دعوت ناموفق بود: ${e.message ?: "ارتباط با سرور برقرار نشد."}")
        }
    }

    suspend fun sendSessionInvitation(
        token: String,
        sessionId: Long,
        playerCode: String
    ): SendSessionInvitationResult {
        return try {
            if (sessionId <= 0L) {
                return SendSessionInvitationResult(
                    success = false,
                    message = "شناسه سانس معتبر نیست."
                )
            }

            val normalizedCode = playerCode.trim().uppercase()
            if (!normalizedCode.matches(Regex("^KIYAR-[A-F0-9]{10}$"))) {
                return SendSessionInvitationResult(
                    success = false,
                    message = "شناسه بازیکن معتبر نیست."
                )
            }

            val body = JSONObject().apply {
                put("session_id", sessionId)
                put("player_code", normalizedCode)
            }

            val response = post(
                endpoint = "send-session-invitation.php",
                body = body,
                token = token
            )
            val data = response.optJSONObject("data")

            SendSessionInvitationResult(
                success = response.optBoolean("success", false),
                message = response.optString(
                    "message",
                    "پاسخ نامعتبر از سرور"
                ),
                invitationId = data?.optLong("invitation_id", 0L)
                    ?.takeIf { it > 0L },
                sessionId = data?.optLong("session_id", 0L)
                    ?.takeIf { it > 0L },
                inviteeUserId = data?.optLong("invitee_user_id", 0L)
                    ?.takeIf { it > 0L },
                status = data?.optString("status", "").orEmpty()
            )
        } catch (e: Exception) {
            SendSessionInvitationResult(
                success = false,
                message = "خطای فنی: ${e.javaClass.simpleName} - ${e.message ?: "ارتباط با سرور برقرار نشد."}"
            )
        }
    }

    suspend fun sendCode(
        email: String,
        referralCode: String? = null
    ): ApiResult {
        return try {
            val body = JSONObject().apply {
                put("email", email.trim())

                if (!referralCode.isNullOrBlank()) {
                    put(
                        "referral_code",
                        referralCode.trim().uppercase()
                    )
                }
            }

            val response = post("send-code.php", body)

            ApiResult(
                success = response.optBoolean("success", false),
                message = response.optString(
                    "message",
                    "پاسخ نامعتبر از سرور"
                )
            )

        } catch (e: Exception) {
            ApiResult(
                false,
                "ارتباط با سرور برقرار نشد."
            )
        }
    }

    suspend fun verifyCode(
        email: String,
        code: String
    ): VerifyCodeResult {
        return try {
            val body = JSONObject().apply {
                put("email", email)
                put("code", code)
            }

            val response = post("verify-code.php", body)
            val data = response.optJSONObject("data")

            VerifyCodeResult(
                success = response.optBoolean("success", false),
                message = response.optString(
                    "message",
                    "پاسخ نامعتبر از سرور"
                ),
                token = data?.optString("token")
                    ?.takeIf { it.isNotBlank() },
                userId = data?.optLong("user_id")
                    ?.takeIf { it > 0 },
                email = data?.optString("email"),
                playerName = data?.optString("player_name"),
                profileCompleted = data?.optBoolean(
                    "profile_completed",
                    false
                ) ?: false
            )

        } catch (e: Exception) {
            VerifyCodeResult(
                success = false,
                message = "ارتباط با سرور برقرار نشد."
            )
        }
    }

    suspend fun completeProfile(
        playerName: String,
        token: String
    ): ApiResult {
        return try {
            val body = JSONObject().apply {
                put("player_name", playerName)
            }

            val response = post(
                endpoint = "complete-profile.php",
                body = body,
                token = token
            )

            ApiResult(
                success = response.optBoolean("success", false),
                message = response.optString(
                    "message",
                    "پاسخ نامعتبر از سرور"
                )
            )

        } catch (e: Exception) {
            ApiResult(
                false,
                "ارتباط با سرور برقرار نشد."
            )
        }
    }
}
