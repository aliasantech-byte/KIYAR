package ir.aliasan.kiyar

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ApiResult(
    val success: Boolean,
    val message: String
)

object ApiClient {

    private const val BASE_URL =
        "https://aliasan.ir/api/auth/"

    suspend fun sendCode(email: String): ApiResult =
        withContext(Dispatchers.IO) {

            var connection: HttpURLConnection? = null

            try {
                val url = URL(BASE_URL + "send-code.php")
                connection = url.openConnection() as HttpURLConnection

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

                val json = JSONObject().apply {
                    put("email", email)
                }

                connection.outputStream.bufferedWriter(
                    Charsets.UTF_8
                ).use { writer ->
                    writer.write(json.toString())
                }

                val statusCode = connection.responseCode

                val responseStream =
                    if (statusCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }

                val responseText = responseStream
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()

                val response = JSONObject(responseText)

                ApiResult(
                    success = response.optBoolean("success", false),
                    message = response.optString(
                        "message",
                        "پاسخ نامعتبر از سرور"
                    )
                )

            } catch (e: Exception) {

                ApiResult(
                    success = false,
                    message = "ارتباط با سرور برقرار نشد. اتصال اینترنت را بررسی کنید."
                )

            } finally {
                connection?.disconnect()
            }
        }
}
