package ir.aliasan.kiyar

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object TokenManager {

    private const val PREFS_NAME = "kiyar_secure_prefs"
    private const val TOKEN_KEY = "auth_token"
    private const val KEY_ALIAS = "kiyar_token_key"

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun getKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply {
            load(null)
        }

        val existingKey = keyStore.getKey(KEY_ALIAS, null)

        if (existingKey is SecretKey) {
            return existingKey
        }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )

        val keySpec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or
                KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_NONE
            )
            .setRandomizedEncryptionRequired(true)
            .build()

        keyGenerator.init(keySpec)

        return keyGenerator.generateKey()
    }

    fun saveToken(context: Context, token: String) {
        require(token.isNotBlank()) {
            "Token cannot be empty"
        }

        val cipher = Cipher.getInstance(TRANSFORMATION)

        cipher.init(
            Cipher.ENCRYPT_MODE,
            getKey()
        )

        val encrypted = cipher.doFinal(
            token.toByteArray(Charsets.UTF_8)
        )

        val iv = cipher.iv

        val combined = ByteBuffer.allocate(
            iv.size + encrypted.size
        )
            .put(iv)
            .put(encrypted)
            .array()

        val encoded = Base64.encodeToString(
            combined,
            Base64.NO_WRAP
        )

        context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )
            .edit()
            .putString(TOKEN_KEY, encoded)
            .apply()
    }

    fun getToken(context: Context): String? {
        return try {
            val encoded = context.getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
            )
                .getString(TOKEN_KEY, null)
                ?: return null

            val combined = Base64.decode(
                encoded,
                Base64.NO_WRAP
            )

            val buffer = ByteBuffer.wrap(combined)

            val iv = ByteArray(12)
            buffer.get(iv)

            val encrypted = ByteArray(buffer.remaining())
            buffer.get(encrypted)

            val cipher = Cipher.getInstance(TRANSFORMATION)

            cipher.init(
                Cipher.DECRYPT_MODE,
                getKey(),
                GCMParameterSpec(128, iv)
            )

            String(
                cipher.doFinal(encrypted),
                Charsets.UTF_8
            )

        } catch (e: Exception) {
            clearToken(context)
            null
        }
    }

    fun hasSavedToken(context: Context): Boolean {
        val saved = context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).getString(TOKEN_KEY, null)

        return !saved.isNullOrBlank()
    }

    fun clearToken(context: Context) {
        context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )
            .edit()
            .remove(TOKEN_KEY)
            .apply()
    }
}
