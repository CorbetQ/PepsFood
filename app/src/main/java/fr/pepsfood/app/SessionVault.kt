package fr.pepsfood.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.room.*
import androidx.work.*
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

internal class SessionVault(context: Context) {
    private val preferences = context.getSharedPreferences("account-session", Context.MODE_PRIVATE)
    private val alias = "pepsfood.session.v1"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let {
            return it
        }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply {
                init(
                    KeyGenParameterSpec.Builder(
                            alias,
                            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                        )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .build()
                )
            }
            .generateKey()
    }

    fun write(id: String, a: String, r: String) {
        val cipher =
            Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val bytes =
            cipher.doFinal(
                JSONObject()
                    .put("id", id)
                    .put("access", a)
                    .put("refresh", r)
                    .toString()
                    .toByteArray()
            )
        check(
            preferences
                .edit()
                .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .putString("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
                .commit()
        )
    }

    fun read(): JSONObject? {
        val data = preferences.getString("data", null) ?: return null
        val iv = Base64.decode(preferences.getString("iv", ""), Base64.DEFAULT)
        val cipher =
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            }
        return JSONObject(
            String(cipher.doFinal(Base64.decode(data, Base64.DEFAULT)), Charsets.UTF_8)
        )
    }

    fun clear() {
        check(preferences.edit().clear().commit())
    }
}
