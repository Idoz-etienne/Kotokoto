package app.kotokoto.dictation

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** La clé Gemini de la personne. Elle ne quitte le téléphone que pour parler à Google. */
interface KeyVault {
    fun read(): String?
    fun write(key: String?)
}

/** La clé est chiffrée par le coffre du téléphone (Android Keystore), et la sauvegarde d'Android l'ignore. */
class AndroidKeyVault(context: Context) : KeyVault {

    private val preferences = context.getSharedPreferences("gemini_key", Context.MODE_PRIVATE)

    init {
        // La 0.3.0 de test gardait ici une clé Claude, devenue inutile.
        context.deleteSharedPreferences("trial_key")
    }

    override fun read(): String? {
        val stored = preferences.getString(VALUE, null) ?: return null
        return try {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, bytes, 0, IV_SIZE))
            cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE).decodeToString()
        } catch (_: GeneralSecurityException) {
            // Le coffre du téléphone a été réinitialisé : la clé est à saisir de nouveau.
            write(null)
            null
        }
    }

    override fun write(key: String?) {
        if (key == null) {
            preferences.edit { remove(VALUE) }
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, secret()) }
        val bytes = cipher.iv + cipher.doFinal(key.toByteArray())
        preferences.edit { putString(VALUE, Base64.encodeToString(bytes, Base64.NO_WRAP)) }
    }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
    }

    private companion object {
        const val STORE = "AndroidKeyStore"
        const val ALIAS = "gemini_key"
        const val VALUE = "value"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
    }
}
