package com.focusforge.app.enforcement

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Encrypted persistent cache of detected adult root domains.
 *
 * When any adult domain (e.g. `cdn.badsite.com`) is detected by CleanBrowsing Adult Filter
 * or [AdultDomainClassifier], its registrable root (`badsite.com`) is stored encrypted on disk
 * using Android Keystore AES-256-GCM. Subsequent lookups for `badsite.com` or any of its
 * subdomains (`*.badsite.com`) are blocked locally in memory without an upstream round-trip.
 */
@Singleton
class EncryptedAdultDomainCache @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val blockedRoots: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val cacheFile: File by lazy { File(context.filesDir, CACHE_FILE_NAME) }
    private val writeLock = Any()

    init {
        loadFromDisk()
    }

    /**
     * Returns true if [rawDomain] or any parent domain suffix matches a cached blocked root domain.
     */
    fun isBlockedOrSubdomain(rawDomain: String): Boolean {
        if (blockedRoots.isEmpty()) return false
        val normalized = DomainNormalizer.normalize(rawDomain)
        if (normalized.isEmpty()) return false

        val suffixes = BlocklistLookup.generateCandidateSuffixes(normalized)
        for (candidate in suffixes) {
            if (blockedRoots.contains(candidate)) return true
        }
        return false
    }

    /**
     * Records [rawDomain]'s registrable root domain in memory and persists the encrypted cache.
     */
    fun recordBlockedDomain(rawDomain: String) {
        val root = AdultDomainClassifier.extractRegistrableRoot(rawDomain)
        if (root.isEmpty()) return
        if (blockedRoots.add(root)) {
            persistToDisk()
        }
    }

    fun size(): Int = blockedRoots.size

    private fun loadFromDisk() {
        synchronized(writeLock) {
            try {
                if (!cacheFile.exists()) return
                val rawBytes = cacheFile.readBytes()
                if (rawBytes.size <= GCM_IV_LENGTH_BYTES) return

                val iv = rawBytes.copyOfRange(0, GCM_IV_LENGTH_BYTES)
                val ciphertext = rawBytes.copyOfRange(GCM_IV_LENGTH_BYTES, rawBytes.size)
                val key = getOrCreateSecretKey() ?: return

                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                val plaintext = cipher.doFinal(ciphertext).toString(Charsets.UTF_8)

                plaintext.lineSequence()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { blockedRoots.add(it) }
                Log.i(TAG, "Loaded ${blockedRoots.size} encrypted adult root domains")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load encrypted adult cache: ${e.message}")
            }
        }
    }

    private fun persistToDisk() {
        synchronized(writeLock) {
            try {
                val key = getOrCreateSecretKey() ?: return
                val payload = blockedRoots.joinToString("\n").toByteArray(Charsets.UTF_8)

                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = cipher.iv
                val ciphertext = cipher.doFinal(payload)

                val out = ByteBuffer.allocate(iv.size + ciphertext.size)
                out.put(iv)
                out.put(ciphertext)

                val tmpFile = File(cacheFile.parentFile, "$CACHE_FILE_NAME.tmp")
                tmpFile.writeBytes(out.array())
                if (!tmpFile.renameTo(cacheFile)) {
                    cacheFile.writeBytes(out.array())
                    tmpFile.delete()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to persist encrypted adult cache: ${e.message}")
            }
        }
    }

    private fun getOrCreateSecretKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (e: Exception) {
            Log.w(TAG, "Keystore unavailable: ${e.message}")
            null
        }
    }

    companion object {
        private const val TAG = "EncryptedAdultCache"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "koorvaal_adult_dns_key"
        private const val CACHE_FILE_NAME = "adult_dns_cache.enc"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
    }
}
