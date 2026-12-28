package com.edureminder.quicktube.core.data

import android.content.Context
import android.media.MediaScannerConnection
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import java.io.File

internal actual val platformDataModule: org.koin.core.module.Module = module {
    single<VaultFileCipher> {
        object : VaultFileCipher {
            private val maxEncryptBytes = 24L * 1024L * 1024L

            override fun isEncryptedFile(file: File): Boolean = runCatching {
                if (!file.isFile || file.length() < 36L) return false
                file.inputStream().use { input ->
                    val header = ByteArray(8)
                    val read = input.read(header)
                    read == 8 && com.edureminder.quicktube.core.common.VaultCrypto.isEncryptedHeader(header)
                }
            }.getOrDefault(false)

            override fun encryptInto(source: File, destination: File): Boolean = runCatching {
                if (!source.isFile || source.length() !in 1..maxEncryptBytes) return false
                com.edureminder.quicktube.core.common.VaultCrypto.encryptFile(
                    source = source,
                    destination = destination,
                    key = VaultKeyStore.getOrCreateMasterKey(),
                )
                destination.isFile && destination.length() > source.length()
            }.getOrDefault(false)

            override fun decryptInto(source: File, destination: File): Boolean = runCatching {
                if (!source.isFile || !isEncryptedFile(source)) return false
                com.edureminder.quicktube.core.common.VaultCrypto.decryptFile(
                    source = source,
                    destination = destination,
                    key = VaultKeyStore.getOrCreateMasterKey(),
                )
                destination.isFile
            }.getOrDefault(false)
        }
    }
    single<LibraryRepository> {
        val context = androidContext()
        LibraryRepositoryImpl(
            get(), get(),
            partsDir = File(context.noBackupFilesDir, "parts"),
            vaultRoot = File(context.filesDir, "vault"),
            scanFiles = { paths -> MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null) },
            downloadDir = { get<SettingsRepository>().current().downloadDir },
            shouldEncryptVault = { get<SettingsRepository>().current().vaultEncryptFiles },
            vaultCipher = get<VaultFileCipher>(),
        )
    }
    single<BrowserRepository> {
        val prefs = androidContext().getSharedPreferences("sites", Context.MODE_PRIVATE)
        BrowserRepositoryImpl(get(), get(), get(), object : OneTimeFlags {
            override fun isSet(name: String) = prefs.getBoolean(name, false)
            override fun set(name: String) = prefs.edit().putBoolean(name, true).apply()
        })
    }
    single<GalleryRepository> { MediaStoreGalleryRepository(androidContext()) }
    single<YouTubeCookieStore> {
        val context = androidContext()
        object : YouTubeCookieStore {
            private val ua by lazy {
                runCatching {
                    android.webkit.WebSettings.getDefaultUserAgent(context)
                        .replace("; wv)", ")")
                        .replace(Regex("""Version/\d+(\.\d+)* """), "")
                }.getOrElse {
                    com.edureminder.quicktube.core.extractor.YouTubeInnerTubeClient.DEFAULT_WEB_UA
                }
            }

            override fun youtubeCookies(): String? = runCatching {
                android.webkit.CookieManager.getInstance().getCookie("https://www.youtube.com")
            }.getOrNull()

            override fun preferredUserAgent(): String = ua

            override fun clearAuthCookies() {
                runCatching {
                    val cm = android.webkit.CookieManager.getInstance()
                    val names = listOf(
                        "SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID",
                        "SID", "HSID", "SSID", "APISID", "__Secure-3PSID",
                        "__Secure-1PSID", "LOGIN_INFO",
                    )
                    val origins = listOf(
                        "https://www.youtube.com" to ".youtube.com",
                        "https://m.youtube.com" to ".youtube.com",
                        "https://accounts.google.com" to ".google.com",
                    )
                    for ((url, domain) in origins) {
                        for (name in names) {
                            cm.setCookie(
                                url,
                                "$name=; Domain=$domain; Path=/; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Secure",
                            )
                            cm.setCookie(
                                url,
                                "$name=; Path=/; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Secure",
                            )
                        }
                    }
                    cm.flush()
                }
            }
        }
    }
}
