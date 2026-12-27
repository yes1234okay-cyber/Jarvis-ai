package app.jarvis
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypts the backend token with a key that never leaves Android Keystore. */
object Vault {
  private const val ALIAS = "jarvis-token"
  private const val MODE = "AES/GCM/NoPadding"
  private fun key(): SecretKey {
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    (store.getKey(ALIAS, null) as SecretKey?)?.let { return it }
    val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()
    return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run { init(spec); generateKey() }
  }
  fun seal(plain: String): String {
    val c = Cipher.getInstance(MODE).apply { init(Cipher.ENCRYPT_MODE, key()) }
    return Base64.encodeToString(c.iv + c.doFinal(plain.toByteArray()), Base64.NO_WRAP)
  }
  /** Returns "" if nothing is stored or it can't be decrypted, so the user re-enters it. */
  fun open(sealed: String?): String = try {
    val b = Base64.decode(sealed!!, Base64.NO_WRAP)
    val c = Cipher.getInstance(MODE).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12)) }
    String(c.doFinal(b, 12, b.size - 12))
  } catch (e: Exception) { "" }
}
