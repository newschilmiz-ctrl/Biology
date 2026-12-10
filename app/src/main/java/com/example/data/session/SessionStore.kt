package com.example.data.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.SessionData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.sessionDataStore by preferencesDataStore(name = "younex_student_session")

class SessionStore(private val context: Context) {

    private object Keys {
        val TENANT_ID = stringPreferencesKey("enc_tenant_id")
        val STUDENT_ID = stringPreferencesKey("enc_student_id")
        val EMAIL = stringPreferencesKey("enc_email")
        val LAST_EMAIL = stringPreferencesKey("enc_last_email")
        val LANG = stringPreferencesKey("pref_lang")
        val DARK_THEME = booleanPreferencesKey("pref_dark_theme")
    }

    val sessionFlow: Flow<SessionData> = context.sessionDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            SessionData(
                tenantId = decrypt(prefs[Keys.TENANT_ID]),
                studentId = decrypt(prefs[Keys.STUDENT_ID]),
                email = decrypt(prefs[Keys.EMAIL]),
                lang = prefs[Keys.LANG]?.takeIf { it == "hi" || it == "en" } ?: "en",
                darkTheme = prefs[Keys.DARK_THEME] ?: false
            )
        }

    suspend fun getCurrentSession(): SessionData = sessionFlow.first()

    suspend fun getLastEmail(): String {
        val prefs = context.sessionDataStore.data
            .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
            .first()
        return decrypt(prefs[Keys.LAST_EMAIL]).ifBlank { decrypt(prefs[Keys.EMAIL]) }
    }

    suspend fun saveLoginSession(tenantId: String, studentId: String, email: String) {
        val encryptedEmail = encrypt(email)
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.TENANT_ID] = encrypt(tenantId)
            prefs[Keys.STUDENT_ID] = encrypt(studentId)
            prefs[Keys.EMAIL] = encryptedEmail
            if (email.isNotBlank()) {
                prefs[Keys.LAST_EMAIL] = encryptedEmail
            }
        }
    }

    suspend fun setLanguage(lang: String) {
        val normalized = if (lang == "hi") "hi" else "en"
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.LANG] = normalized
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = enabled
        }
    }

    suspend fun clearLoginSession() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(Keys.TENANT_ID)
            prefs.remove(Keys.STUDENT_ID)
            prefs.remove(Keys.EMAIL)
        }
    }

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey) ?: run {
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }
    }.getOrNull()

    private fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        return runCatching {
            val key = getOrCreateKey() ?: return plainText
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            "enc:" + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrElse { plainText }
    }

    private fun decrypt(cipherText: String?): String {
        if (cipherText.isNullOrEmpty()) return ""
        if (!cipherText.startsWith("enc:")) return cipherText
        return runCatching {
            val key = getOrCreateKey() ?: return ""
            val combined = Base64.decode(cipherText.removePrefix("enc:"), Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH) return ""
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val encrypted = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrElse { "" }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "younex_student_session_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
    }
}
