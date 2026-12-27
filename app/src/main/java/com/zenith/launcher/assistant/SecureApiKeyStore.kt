package com.zenith.launcher.assistant

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM storage for user-configured AI API keys
 * and Conversation Assistant preferences (zero external dependencies, zero plaintext keys).
 */
class SecureAssistantStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(loadSettings())
    val settingsFlow: StateFlow<AssistantSettings> = _settings.asStateFlow()

    val currentSettings: AssistantSettings
        get() = _settings.value

    fun updateSettings(transform: (AssistantSettings) -> AssistantSettings) {
        val next = transform(_settings.value)
        persistSettings(next)
        _settings.value = next
    }

    fun saveApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            clearApiKey()
            return
        }
        val encrypted = encryptValue(trimmed)
        prefs.edit()
            .putString(KEY_API_SECRET_ENC, encrypted)
            .apply()
        _settings.value = _settings.value.copy(hasApiKeyConfigured = encrypted != null)
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_API_SECRET_ENC).apply()
        _settings.value = _settings.value.copy(hasApiKeyConfigured = false)
    }

    fun getDecryptedApiKey(): String? {
        val blob = prefs.getString(KEY_API_SECRET_ENC, null) ?: return null
        return decryptValue(blob)
    }

    private fun loadSettings(): AssistantSettings {
        val allowedRaw = prefs.getStringSet(KEY_ALLOWED_PACKAGES, null)
        val toneName = prefs.getString(KEY_DEFAULT_TONE, ReplyTone.MATCH_CHAT.name)
        val tone = runCatching { ReplyTone.valueOf(toneName.orEmpty()) }.getOrDefault(ReplyTone.MATCH_CHAT)
        val styleName = prefs.getString(KEY_US_ENGLISH_STYLE, UsEnglishStyle.EVERYDAY_CASUAL.name)
        val style = runCatching { UsEnglishStyle.valueOf(styleName.orEmpty()) }
            .getOrDefault(UsEnglishStyle.EVERYDAY_CASUAL)
        return AssistantSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            autoDetectGrammar = prefs.getBoolean(KEY_AUTO_GRAMMAR, true),
            contextAlignedPolish = prefs.getBoolean(KEY_CONTEXT_POLISH, true),
            floatingBubbleEnabled = prefs.getBoolean(KEY_FLOATING_BUBBLE, true),
            defaultTone = tone,
            usEnglishStyle = style,
            showIdiomTip = prefs.getBoolean(KEY_SHOW_IDIOM_TIP, true),
            contextDepth = prefs.getInt(KEY_CONTEXT_DEPTH, 5).coerceIn(3, 10),
            allowedPackages = allowedRaw?.toSet() ?: AssistantSettings.DEFAULT_MESSAGING_PACKAGES,
            customEndpoint = prefs.getString(KEY_CUSTOM_ENDPOINT, "").orEmpty(),
            modelName = prefs.getString(KEY_MODEL_NAME, "gemini-2.5-flash").orEmpty().ifBlank { "gemini-2.5-flash" },
            hasApiKeyConfigured = !prefs.getString(KEY_API_SECRET_ENC, null).isNullOrBlank(),
        )
    }

    private fun persistSettings(s: AssistantSettings) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, s.enabled)
            .putBoolean(KEY_AUTO_GRAMMAR, s.autoDetectGrammar)
            .putBoolean(KEY_CONTEXT_POLISH, s.contextAlignedPolish)
            .putBoolean(KEY_FLOATING_BUBBLE, s.floatingBubbleEnabled)
            .putString(KEY_DEFAULT_TONE, s.defaultTone.name)
            .putString(KEY_US_ENGLISH_STYLE, s.usEnglishStyle.name)
            .putBoolean(KEY_SHOW_IDIOM_TIP, s.showIdiomTip)
            .putInt(KEY_CONTEXT_DEPTH, s.contextDepth.coerceIn(3, 10))
            .putStringSet(KEY_ALLOWED_PACKAGES, s.allowedPackages)
            .putString(KEY_CUSTOM_ENDPOINT, s.customEndpoint.trim())
            .putString(KEY_MODEL_NAME, s.modelName.trim())
            .apply()
    }

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey) ?: run {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            generator.init(spec)
            generator.generateKey()
        }
    }.getOrNull()

    private fun encryptValue(plaintext: String): String? = runCatching {
        val key = getOrCreateKey() ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        "$ivB64:$ctB64"
    }.getOrNull()

    private fun decryptValue(encoded: String): String? = runCatching {
        val parts = encoded.split(":", limit = 2)
        if (parts.size != 2) return null
        val key = getOrCreateKey() ?: return null
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }.getOrNull()

    companion object {
        private const val PREFS_NAME = "zenith_conversation_assistant"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "zenith_assistant_api_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        private const val KEY_ENABLED = "enabled"
        private const val KEY_AUTO_GRAMMAR = "auto_grammar"
        private const val KEY_CONTEXT_POLISH = "context_polish"
        private const val KEY_FLOATING_BUBBLE = "floating_bubble"
        private const val KEY_DEFAULT_TONE = "default_tone"
        private const val KEY_US_ENGLISH_STYLE = "us_english_style"
        private const val KEY_SHOW_IDIOM_TIP = "show_idiom_tip"
        private const val KEY_CONTEXT_DEPTH = "context_depth"
        private const val KEY_ALLOWED_PACKAGES = "allowed_packages"
        private const val KEY_CUSTOM_ENDPOINT = "custom_endpoint"
        private const val KEY_MODEL_NAME = "model_name"
        private const val KEY_API_SECRET_ENC = "api_secret_enc"
    }
}
