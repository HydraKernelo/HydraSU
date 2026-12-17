package com.rifsxd.ksunext.ui.util

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.util.Properties
import java.util.zip.ZipInputStream

object ZipUtils {

    private const val MAX_SCAN_ENTRIES = 300
    private const val MAX_AUDIT_ENTRIES = 600
    private const val MAX_PROP_BYTES = 65536
    private const val ANYKERNEL_MARKER = "anykernel.sh"

    data class ModuleZipAudit(
        val uri: Uri,
        val displayName: String = "",
        val id: String = "",
        val name: String = "",
        val version: String = "",
        val author: String = "",
        val hasModuleProp: Boolean = false,
        val isMetamodule: Boolean = false,
        val hasWebRoot: Boolean = false,
        val hasHydraStealthConf: Boolean = false,
        val hasZygiskSo: Boolean = false,
        val hasSystemDir: Boolean = false,
        val hasCustomizeSh: Boolean = false,
    )

    /**
     * Detects whether the given zip is an AnyKernel3 package by looking for a
     * root-level "anykernel.sh" entry. Anything unreadable or non-zip is
     * treated as not-AnyKernel (i.e. a regular module).
     */
    fun isAnyKernel3Zip(context: Context, uri: Uri): Boolean {
        return try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                ZipInputStream(BufferedInputStream(inputStream)).use { zip ->
                    var found = false
                    var scanned = 0
                    while (!found && scanned < MAX_SCAN_ENTRIES) {
                        val entry = zip.nextEntry ?: break
                        if (!entry.isDirectory &&
                            entry.name.trimStart('.', '/').equals(ANYKERNEL_MARKER, ignoreCase = true)
                        ) {
                            found = true
                        }
                        scanned++
                    }
                    found
                }
            } ?: false
        } catch (ignored: Exception) {
            false
        }
    }

    /**
     * Inspects a module archive prior to flashing to surface metadata and safety checks.
     */
    fun inspectModuleZip(context: Context, uri: Uri): ModuleZipAudit {
        val fallbackName = uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.substringAfterLast(':')
            ?.ifBlank { "module.zip" }
            ?: "module.zip"

        var id = ""
        var name = ""
        var version = ""
        var author = ""
        var hasModuleProp = false
        var isMetamodule = false
        var hasWebRoot = false
        var hasHydraStealthConf = false
        var hasZygiskSo = false
        var hasSystemDir = false
        var hasCustomizeSh = false

        try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                ZipInputStream(BufferedInputStream(inputStream)).use { zip ->
                    var scanned = 0
                    while (scanned < MAX_AUDIT_ENTRIES) {
                        val entry = zip.nextEntry ?: break
                        scanned++
                        if (entry.isDirectory) continue
                        val clean = entry.name.trimStart('.', '/')
                        when {
                            clean.equals("module.prop", ignoreCase = true) -> {
                                hasModuleProp = true
                                val buf = ByteArrayOutputStream()
                                val tmp = ByteArray(4096)
                                var total = 0
                                while (total < MAX_PROP_BYTES) {
                                    val read = zip.read(tmp, 0, minOf(tmp.size, MAX_PROP_BYTES - total))
                                    if (read <= 0) break
                                    buf.write(tmp, 0, read)
                                    total += read
                                }
                                val propText = buf.toString(Charsets.UTF_8.name())
                                runCatching {
                                    val props = Properties()
                                    props.load(StringReader(propText))
                                    id = props.getProperty("id", "").trim()
                                    name = props.getProperty("name", "").trim()
                                    version = props.getProperty("version", "").trim()
                                    author = props.getProperty("author", "").trim()
                                    val metaVal = props.getProperty("metamodule", "").trim()
                                    isMetamodule = metaVal == "1" || metaVal.equals("true", ignoreCase = true)
                                }
                            }
                            clean.startsWith("webroot/", ignoreCase = true) -> hasWebRoot = true
                            clean.equals("hydra_stealth.conf", ignoreCase = true) -> hasHydraStealthConf = true
                            clean.startsWith("zygisk/", ignoreCase = true) && clean.endsWith(".so", ignoreCase = true) -> hasZygiskSo = true
                            clean.startsWith("system/", ignoreCase = true) -> hasSystemDir = true
                            clean.equals("customize.sh", ignoreCase = true) -> hasCustomizeSh = true
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Return best-effort audit on malformed or restricted streams
        }

        return ModuleZipAudit(
            uri = uri,
            displayName = fallbackName,
            id = id,
            name = name,
            version = version,
            author = author,
            hasModuleProp = hasModuleProp,
            isMetamodule = isMetamodule,
            hasWebRoot = hasWebRoot,
            hasHydraStealthConf = hasHydraStealthConf,
            hasZygiskSo = hasZygiskSo,
            hasSystemDir = hasSystemDir,
            hasCustomizeSh = hasCustomizeSh,
        )
    }
}
