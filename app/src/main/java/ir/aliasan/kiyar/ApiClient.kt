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
    val isJoined: Boolean,
    val accessMode: String = "public_open",
    val memberInviteMode: String = "creator_only"
)

data class SessionDetails(
    val id: Long, val creatorUserId: Long, val creatorName: String, val creatorCode: String,
    val city: String, val venueName: String, val sessionDate: String, val startTime: String,
    val capacity: Int, val playersCount: Int, val availableSpots: Int, val description: String,
    val status: String, val accessMode: String, val memberInviteMode: String
)

data class SessionPermissions(
    val isCreator: Boolean = false, val isJoined: Boolean = false,
    val hasActiveInvitation: Boolean = false, val hasPendingJoinRequest: Boolean = false,
    val canJoinDirectly: Boolean = false, val canRequestJoin: Boolean = false,
    val canLeave: Boolean = false, val canEdit: Boolean = false, val canCancel: Boolean = false
)

data class SessionDetailsResult(
    val success: Boolean, val message: String, val session: SessionDetails? = null,
    val permissions: SessionPermissions = SessionPermissions(), val joinedAt: String? = null
)

data class JoinRequestItem(
    val requestId: Long, val sessionId: Long, val requesterUserId: Long = 0L,
    val playerName: String = "", val playerCode: String = "",
    val status: String = "pending", val createdAt: String = ""
)

data class JoinRequestsResult(
    val success: Boolean, val message: String, val requests: List<JoinRequestItem> = emptyList()
)

data class MyJoinRequestItem(
    val requestId: Long, val sessionId: Long, val status: String, val city: String,
    val venueName: String, val sessionDate: String, val startTime: String,
    val creatorName: String, val canCancel: Boolean
)

data class MyJoinRequestsResult(
    val success: Boolean, val message: String, val requests: List<MyJoinRequestItem> = emptyList()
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


data class SessionInviteLinkResult(
    val success: Boolean,
    val message: String,
    val sessionId: Long? = null,
    val inviteToken: String? = null,
    val active: Boolean = false,
    val hasLink: Boolean = false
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
        description: String = "",
        accessMode: String = "public_open",
        memberInviteMode: String = "creator_only"
    ): CreateSessionResult {

        return try {

            val body = JSONObject().apply {
                put("city", city.trim())
                put("venue_name", venueName.trim())
                put("session_date", sessionDate)
                put("start_time", startTime)
                put("capacity", capacity)
                put("description", description.trim())
                put("access_mode", accessMode)
                put("member_invite_mode", memberInviteMode)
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
                            isJoined = item.optInt("is_joined") == 1,
                            accessMode = item.optString("access_mode", "public_open"),
                            memberInviteMode = item.optString("member_invite_mode", "creator_only")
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

    suspend fun getSessionDetails(token: String, sessionId: Long): SessionDetailsResult {
        return try {
            if (sessionId <= 0L) return SessionDetailsResult(false, "شناسه سانس معتبر نیست.")
            val response = get("get-session-details.php?session_id=$sessionId", token)
            val success = response.optBoolean("success", false)
            val data = response.optJSONObject("data")
            val item = data?.optJSONObject("session")
            val p = data?.optJSONObject("permissions")
            val membership = data?.optJSONObject("membership")
            val session = if (success && item != null) SessionDetails(
                id = item.optLong("id"),
                creatorUserId = item.optLong("creator_user_id"),
                creatorName = item.optString("creator_name"),
                creatorCode = item.optString("creator_code"),
                city = item.optString("city"),
                venueName = item.optString("venue_name"),
                sessionDate = item.optString("session_date"),
                startTime = item.optString("start_time"),
                capacity = item.optInt("capacity"),
                playersCount = item.optInt("players_count"),
                availableSpots = item.optInt("available_spots"),
                description = item.optString("description"),
                status = item.optString("status"),
                accessMode = item.optString("access_mode", "public_open"),
                memberInviteMode = item.optString("member_invite_mode", "creator_only")
            ) else null
            val permissions = SessionPermissions(
                isCreator = p?.optBoolean("is_creator", false) ?: false,
                isJoined = p?.optBoolean("is_joined", false) ?: false,
                hasActiveInvitation = p?.optBoolean("has_active_invitation", false) ?: false,
                hasPendingJoinRequest = p?.optBoolean("has_pending_join_request", false) ?: false,
                canJoinDirectly = p?.optBoolean("can_join_directly", false) ?: false,
                canRequestJoin = p?.optBoolean("can_request_join", false) ?: false,
                canLeave = p?.optBoolean("can_leave", false) ?: false,
                canEdit = p?.optBoolean("can_edit", false) ?: false,
                canCancel = p?.optBoolean("can_cancel", false) ?: false
            )
            SessionDetailsResult(
                success = success && session != null,
                message = response.optString("message", "پاسخ نامعتبر از سرور"),
                session = session,
                permissions = permissions,
                joinedAt = membership?.optString("joined_at")?.takeIf { it.isNotBlank() && it != "null" }
            )
        } catch (e: Exception) {
            SessionDetailsResult(false, "دریافت جزئیات سانس ناموفق بود: " + (e.message ?: "خطای ارتباط"))
        }
    }

    suspend fun getSessionJoinRequests(token: String, sessionId: Long): JoinRequestsResult {
        return try {
            if (sessionId <= 0L) return JoinRequestsResult(false, "شناسه سانس معتبر نیست.")
            val response = get("get-session-join-requests.php?session_id=$sessionId", token)
            val success = response.optBoolean("success", false)
            val array = response.optJSONObject("data")?.optJSONArray("requests")
            val requests = mutableListOf<JoinRequestItem>()
            if (success && array != null) for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val id = item.optLong("request_id", item.optLong("id", 0L))
                if (id > 0L) requests.add(JoinRequestItem(
                    requestId = id,
                    sessionId = item.optLong("session_id", sessionId),
                    requesterUserId = item.optLong("requester_user_id", item.optLong("user_id", 0L)),
                    playerName = item.optString("player_name", ""),
                    playerCode = item.optString("player_code", ""),
                    status = item.optString("status", "pending"),
                    createdAt = item.optString("created_at", "")
                ))
            }
            JoinRequestsResult(success, response.optString("message", "پاسخ نامعتبر از سرور"), requests)
        } catch (e: Exception) {
            JoinRequestsResult(false, "دریافت درخواست‌ها ناموفق بود: " + (e.message ?: "خطای ارتباط"))
        }
    }

    suspend fun respondToSessionJoinRequest(token: String, requestId: Long, approve: Boolean): ApiResult {
        return try {
            if (requestId <= 0L) return ApiResult(false, "شناسه درخواست معتبر نیست.")
            val body = JSONObject().apply {
                put("request_id", requestId)
                put("action", if (approve) "approve" else "reject")
            }
            val response = post("respond-session-join-request.php", body, token)
            ApiResult(response.optBoolean("success", false), response.optString("message", "پاسخ نامعتبر از سرور"))
        } catch (e: Exception) {
            ApiResult(false, "ثبت پاسخ درخواست ناموفق بود: " + (e.message ?: "خطای ارتباط"))
        }
    }

    suspend fun cancelSessionJoinRequest(token: String, requestId: Long): ApiResult {
        return try {
            if (requestId <= 0L) return ApiResult(false, "شناسه درخواست معتبر نیست.")
            val body = JSONObject().apply { put("request_id", requestId) }
            val response = post("cancel-session-join-request.php", body, token)
            ApiResult(response.optBoolean("success", false), response.optString("message", "پاسخ نامعتبر از سرور"))
        } catch (e: Exception) {
            ApiResult(false, "لغو درخواست ناموفق بود: " + (e.message ?: "خطای ارتباط"))
        }
    }

    suspend fun getMySessionJoinRequests(token: String): MyJoinRequestsResult {
        return try {
            val response = get("get-my-session-join-requests.php", token)
            val success = response.optBoolean("success", false)
            val array = response.optJSONObject("data")?.optJSONArray("requests")
            val requests = mutableListOf<MyJoinRequestItem>()
            if (success && array != null) for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val id = item.optLong("request_id", 0L)
                if (id > 0L) requests.add(MyJoinRequestItem(
                    requestId = id,
                    sessionId = item.optLong("session_id", 0L),
                    status = item.optString("status", ""),
                    city = item.optString("city", ""),
                    venueName = item.optString("venue_name", ""),
                    sessionDate = item.optString("session_date", ""),
                    startTime = item.optString("start_time", ""),
                    creatorName = item.optString("creator_name", ""),
                    canCancel = item.optBoolean("can_cancel", false)
                ))
            }
            MyJoinRequestsResult(success, response.optString("message", "پاسخ نامعتبر از سرور"), requests)
        } catch (e: Exception) {
            MyJoinRequestsResult(false, "دریافت درخواست‌های من ناموفق بود: " + (e.message ?: "خطای ارتباط"))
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
                "get-session-players.php?session_id=$sessionId",
                token
            )

            val success = response.optBoolean("success", false)
            val data = response.optJSONObject("data")
            val array = data?.optJSONArray("players") ?: data?.optJSONArray("members")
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

    suspend fun updateSessionAccessSettings(
        token: String, sessionId: Long, accessMode: String, memberInviteMode: String
    ): ApiResult {
        return try {
            if (sessionId <= 0L) return ApiResult(false, "شناسه سانس معتبر نیست.")
            val accessModes = setOf("public_open", "public_approval", "private_approval", "private_invite_only")
            val inviteModes = setOf("creator_only", "member_approval", "member_auto_accept")
            if (accessMode !in accessModes || memberInviteMode !in inviteModes) {
                return ApiResult(false, "تنظیمات دسترسی معتبر نیست.")
            }
            val body = JSONObject().apply {
                put("session_id", sessionId)
                put("access_mode", accessMode)
                put("member_invite_mode", memberInviteMode)
            }
            val response = post("update-session-access-settings.php", body, token)
            ApiResult(response.optBoolean("success", false), response.optString("message", "پاسخ نامعتبر از سرور"))
        } catch (e: Exception) {
            ApiResult(false, "ذخیره تنظیمات دسترسی ناموفق بود: " + (e.message ?: "خطای ارتباط"))
        }
    }

    suspend fun updateSession(
        token: String, sessionId: Long, city: String, venueName: String, sessionDate: String,
        startTime: String, capacity: Int, description: String, accessMode: String, memberInviteMode: String
    ): ApiResult {
        return try {
            if (sessionId <= 0L) return ApiResult(false, "شناسه سانس معتبر نیست.")
            val body = JSONObject().apply {
                put("session_id", sessionId)
                put("city", city.trim())
                put("venue_name", venueName.trim())
                put("session_date", sessionDate)
                put("start_time", startTime)
                put("capacity", capacity)
                put("description", description.trim())
                put("access_mode", accessMode)
                put("member_invite_mode", memberInviteMode)
            }
            val response = post("update-session.php", body, token)
            ApiResult(response.optBoolean("success", false), response.optString("message", "پاسخ نامعتبر از سرور"))
        } catch (e: Exception) {
            ApiResult(false, "ویرایش سانس ناموفق بود: " + (e.message ?: "خطای ارتباط"))
        }
    }

    suspend fun cancelSession(token: String, sessionId: Long): ApiResult {
        return try {
            if (sessionId <= 0L) return ApiResult(false, "شناسه سانس معتبر نیست.")
            val body = JSONObject().apply { put("session_id", sessionId) }
            val response = post("cancel-session.php", body, token)
            ApiResult(response.optBoolean("success", false), response.optString("message", "پاسخ نامعتبر از سرور"))
        } catch (e: Exception) {
            ApiResult(false, "لغو سانس ناموفق بود: " + (e.message ?: "خطای ارتباط"))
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

    suspend fun createSessionInviteLink(token: String, sessionId: Long): SessionInviteLinkResult {
        return try {
            val response = post(
                "create-session-invite-link.php",
                JSONObject().put("session_id", sessionId),
                token
            )
            SessionInviteLinkResult(
                success = response.optBoolean("success", false),
                message = response.optString("message", "پاسخ نامعتبر از سرور"),
                sessionId = response.optLong("session_id", sessionId),
                inviteToken = response.optString("invite_token").takeIf { it.isNotBlank() && it != "null" },
                active = response.optBoolean("active", false)
            )
        } catch (e: Exception) {
            SessionInviteLinkResult(false, "خطای فنی: ${e.message ?: "ارتباط با سرور برقرار نشد."}")
        }
    }

    suspend fun getSessionInviteLinkStatus(token: String, sessionId: Long): SessionInviteLinkResult {
        return try {
            val response = get("get-session-invite-link-status.php?session_id=$sessionId", token)
            val data = response.optJSONObject("data")
            SessionInviteLinkResult(
                success = response.optBoolean("success", false),
                message = response.optString("message", "پاسخ نامعتبر از سرور"),
                sessionId = sessionId,
                active = data?.optBoolean("active", false) ?: false,
                hasLink = data?.optBoolean("has_link", false) ?: false
            )
        } catch (e: Exception) {
            SessionInviteLinkResult(false, "خطای فنی: ${e.message ?: "ارتباط با سرور برقرار نشد."}")
        }
    }

    suspend fun revokeSessionInviteLink(token: String, sessionId: Long): ApiResult {
        return try {
            val response = post(
                "revoke-session-invite-link.php",
                JSONObject().put("session_id", sessionId),
                token
            )
            ApiResult(
                response.optBoolean("success", false),
                response.optString("message", "پاسخ نامعتبر از سرور")
            )
        } catch (e: Exception) {
            ApiResult(false, "خطای فنی: ${e.message ?: "ارتباط با سرور برقرار نشد."}")
        }
    }



    suspend fun requestSessionJoinByLink(token: String, inviteToken: String): ApiResult {
        return try {
            if (!inviteToken.matches(Regex("^[a-fA-F0-9]{64}$"))) {
                return ApiResult(false, "لینک دعوت معتبر نیست.")
            }
            val response = post(
                "request-session-join-by-link.php",
                JSONObject().put("invite_token", inviteToken),
                token
            )
            ApiResult(
                response.optBoolean("success", false),
                response.optString("message", "پاسخ نامعتبر از سرور")
            )
        } catch (e: Exception) {
            ApiResult(false, "ارسال درخواست عضویت ناموفق بود: ${e.message ?: "خطای ارتباط"}")
        }
    }


}
