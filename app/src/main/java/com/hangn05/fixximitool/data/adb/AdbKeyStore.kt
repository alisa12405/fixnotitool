package com.hangn05.fixximitool.data.adb

import android.content.Context
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.ByteArrayInputStream
import java.io.File
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date

/**
 * Persists the RSA-2048 private key and self-signed X.509 certificate used by Embedded Wireless ADB.
 * Stored inside context.filesDir/adb_keys (excluded from cloud backup & device transfer).
 */
class AdbKeyStore(private val context: Context) {

    private val keyDir: File by lazy {
        File(context.filesDir, "adb_keys").apply { mkdirs() }
    }
    private val privateKeyFile: File get() = File(keyDir, "adb_private.pk8")
    private val certificateFile: File get() = File(keyDir, "adb_cert.der")

    @Synchronized
    fun hasStoredKeys(): Boolean =
        privateKeyFile.exists() && privateKeyFile.length() > 0 &&
            certificateFile.exists() && certificateFile.length() > 0

    @Synchronized
    fun getOrCreateKeyPair(): Pair<PrivateKey, Certificate> {
        if (hasStoredKeys()) {
            val loaded = runCatching { loadExisting() }.getOrNull()
            if (loaded != null) return loaded
        }
        return generateAndSave()
    }

    @Synchronized
    fun clearKeys() {
        if (privateKeyFile.exists()) privateKeyFile.delete()
        if (certificateFile.exists()) certificateFile.delete()
    }

    private fun loadExisting(): Pair<PrivateKey, Certificate> {
        val pkBytes = privateKeyFile.readBytes()
        val certBytes = certificateFile.readBytes()
        val keyFactory = KeyFactory.getInstance("RSA")
        val privateKey = keyFactory.generatePrivate(PKCS8EncodedKeySpec(pkBytes))
        val certFactory = CertificateFactory.getInstance("X.509")
        val certificate = certFactory.generateCertificate(ByteArrayInputStream(certBytes))
        return privateKey to certificate
    }

    private fun generateAndSave(): Pair<PrivateKey, Certificate> {
        val keyGen = KeyPairGenerator.getInstance("RSA")
        keyGen.initialize(2048, SecureRandom())
        val keyPair = keyGen.generateKeyPair()

        val now = System.currentTimeMillis()
        val notBefore = Date(now - 24L * 60 * 60 * 1000)
        val notAfter = Date(now + 20L * 365 * 24 * 60 * 60 * 1000)
        val subject = X500Name("CN=FixXimiTool, O=FixXimiTool, C=VN")
        val serial = BigInteger(64, SecureRandom())

        val certBuilder = JcaX509v3CertificateBuilder(
            subject,
            serial,
            notBefore,
            notAfter,
            subject,
            keyPair.public
        )
        val signer = JcaContentSignerBuilder("SHA256withRSA")
            .setProvider(BouncyCastleProvider())
            .build(keyPair.private)

        val certHolder = certBuilder.build(signer)
        val certificate = JcaX509CertificateConverter()
            .setProvider(BouncyCastleProvider())
            .getCertificate(certHolder)

        privateKeyFile.writeBytes(keyPair.private.encoded)
        certificateFile.writeBytes(certificate.encoded)

        return keyPair.private to certificate
    }
}
