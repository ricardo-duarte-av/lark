package pt.aguiarvieira.lark.data.store

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import okhttp3.HttpUrl
import pt.aguiarvieira.lark.data.api.CredentialStore
import pt.aguiarvieira.lark.data.api.Credentials
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Keeps the logins of instances, encrypted with a key that never leaves the
 * device's keystore. The file is excluded from backups, see backup_rules.xml.
 */
class EncryptedCredentialStore(context: Context) : CredentialStore {
    private val preferences = context.getSharedPreferences("credentials", Context.MODE_PRIVATE)
    private val cache = ConcurrentHashMap<String, Credentials>()

    override fun get(instance: HttpUrl): Credentials? {
        val name = instance.toString()
        cache[name]?.let { return it }
        val stored = preferences.getString(name, null) ?: return null
        val credentials = try {
            decrypt(stored)
        } catch (_: GeneralSecurityException) {
            // the key is gone, e.g. after restoring the app; ask again
            null
        }
        if (credentials != null) cache[name] = credentials
        return credentials
    }

    override fun set(instance: HttpUrl, credentials: Credentials?) {
        val name = instance.toString()
        if (credentials == null) {
            cache -= name
            preferences.edit { remove(name) }
        } else {
            cache[name] = credentials
            preferences.edit { putString(name, encrypt(credentials)) }
        }
    }

    private fun encrypt(credentials: Credentials): String {
        val cipher = Cipher.getInstance(Transformation).apply { init(Cipher.ENCRYPT_MODE, key()) }
        // usernames can't contain a colon in basic auth
        val data = cipher.doFinal("${credentials.username}:${credentials.password}".encodeToByteArray())
        return Base64.encodeToString(cipher.iv + data, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): Credentials {
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(Transformation)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TagBits, bytes, 0, IvBytes))
        val text = cipher.doFinal(bytes, IvBytes, bytes.size - IvBytes).decodeToString()
        return Credentials(text.substringBefore(':'), text.substringAfter(':'))
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(Provider).apply { load(null) }
        (keyStore.getKey(KeyAlias, null) as? SecretKey)?.let { return it }

        val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        val spec = KeyGenParameterSpec.Builder(KeyAlias, purposes)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, Provider).run {
            init(spec)
            generateKey()
        }
    }

    private companion object {
        const val Provider = "AndroidKeyStore"
        const val KeyAlias = "credentials"
        const val Transformation = "AES/GCM/NoPadding"
        const val TagBits = 128
        const val IvBytes = 12
    }
}
