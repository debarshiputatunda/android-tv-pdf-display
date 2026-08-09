package com.debarshiputatunda.tvpdfdisplay.data.catalog

import android.content.res.AssetManager
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfSource
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfVariant
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import kotlinx.coroutines.flow.first
import org.json.JSONArray

fun interface AssetSource {
    fun open(path: String): InputStream
}

class AndroidAssetSource(
    private val assets: AssetManager,
) : AssetSource {
    override fun open(path: String): InputStream = assets.open(path, AssetManager.ACCESS_STREAMING)
}

class BundledPdfSeeder(
    private val assets: AssetSource,
    private val destination: File,
    private val catalog: CatalogRepository,
    private val metadataReader: PdfMetadataReader,
    private val manifestPath: String = "bundled_pdfs.json",
) {
    suspend fun seed() {
        check(destination.exists() || destination.mkdirs()) {
            "Unable to create bundled PDF directory: ${destination.path}"
        }
        destination.listFiles { file -> file.extension == "tmp" }
            ?.forEach(File::delete)

        val existingPlaylist = catalog.observePlaylist().first()
        val existing = existingPlaylist.associateBy { it.document.id }
        val catalogWasEmpty = existingPlaylist.isEmpty()
        var nextAppendOrder = (existingPlaylist.maxOfOrNull { it.order } ?: -1) + 1
        readManifest().sortedBy(BundledEntry::order).forEach { entry ->
            val target = File(destination, "${entry.id}.pdf")
            val temporary = File(destination, "${entry.id}.tmp")
            val sha256 = copyAssetAtomically(entry.asset, temporary, target)
            val metadata = metadataReader.read(target)
            check(!metadata.encrypted && metadata.pageCount > 0) {
                "Bundled PDF is not displayable: ${entry.asset}"
            }
            val previous = existing[entry.id]
            val order = previous?.order ?: if (catalogWasEmpty) {
                entry.order
            } else {
                nextAppendOrder++
            }
            val selected = previous?.selected ?: if (catalogWasEmpty) {
                entry.selectedByDefault
            } else {
                false
            }
            catalog.upsertDocument(
                record = PdfDocumentRecord(
                    id = entry.id,
                    title = entry.title,
                    source = PdfSource.BUNDLED,
                    path = target.absolutePath,
                    sha256 = sha256,
                    pageCount = metadata.pageCount,
                    available = true,
                    familyId = entry.familyId,
                    variant = entry.variant,
                ),
                order = order,
                selected = selected,
            )
        }
        catalog.reconcileBundledFamilies()
    }

    private fun readManifest(): List<BundledEntry> {
        val json = assets.open(manifestPath).bufferedReader().use { it.readText() }
        val array = JSONArray(json)
        return List(array.length()) { index ->
            val item = array.getJSONObject(index)
            val familyId = item.optString("familyId").takeIf(String::isNotBlank)
            val variantName = item.optString("variant").takeIf(String::isNotBlank)
            check((familyId == null) == (variantName == null)) {
                "Bundled familyId and variant must be provided together"
            }
            BundledEntry(
                id = item.getString("id"),
                familyId = familyId,
                title = item.getString("title"),
                asset = item.getString("asset"),
                order = item.getInt("order"),
                selectedByDefault = item.getBoolean("selectedByDefault"),
                variant = variantName?.let { PdfVariant.valueOf(it.uppercase()) },
            )
        }
    }

    private fun copyAssetAtomically(assetPath: String, temporary: File, target: File): String {
        temporary.delete()
        val digest = MessageDigest.getInstance("SHA-256")
        assets.open(assetPath).use { input ->
            FileOutputStream(temporary).use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = input.read(buffer)
                    if (count == -1) break
                    output.write(buffer, 0, count)
                    digest.update(buffer, 0, count)
                }
                output.fd.sync()
            }
        }
        check(temporary.renameTo(target)) {
            temporary.delete()
            "Unable to install bundled PDF: $assetPath"
        }
        return digest.digest().toHexString()
    }

    private data class BundledEntry(
        val id: String,
        val familyId: String?,
        val title: String,
        val asset: String,
        val order: Int,
        val selectedByDefault: Boolean,
        val variant: PdfVariant?,
    )
}

internal fun ByteArray.toHexString(): String = joinToString(separator = "") { byte ->
    "%02x".format(byte.toInt() and 0xff)
}
