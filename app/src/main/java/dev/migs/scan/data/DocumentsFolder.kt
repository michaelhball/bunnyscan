package dev.migs.scan.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.RequiresApi
import java.io.File
import java.io.FileNotFoundException

/**
 * Keeps scan PDFs in Documents/[folderName] on the phone's shared storage, through MediaStore. bunnyscan owns the
 * files it creates there, so it can overwrite, rename and delete them without a storage permission.
 *
 * MediaStore only offers this on Android 10 and newer; on older versions [save] writes nothing and returns null.
 * A failure never stops a scan from being saved: it is logged and [save] returns null.
 */
class DocumentsFolder(private val context: Context, private val folderName: String) : PublicCopies {

    /** The folder as a file manager shows it, such as "Documents/bunnyscan". */
    val displayPath: String get() = "${Environment.DIRECTORY_DOCUMENTS}/$folderName"

    override fun save(existing: String?, name: String, pdf: File): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val fileName = fileNameFor(name)
            // A copy the person deleted in a file manager can no longer be written, so a new one replaces it.
            val updated = existing?.let(Uri::parse)?.takeIf { overwrite(it, pdf) }
            if (updated != null) {
                rename(updated, fileName)
                updated.toString()
            } else {
                create(fileName, pdf)?.toString()
            }
        } catch (e: Exception) {
            Log.w(Tag, "Could not save the copy of \"$name\" in $displayPath", e)
            null
        }
    }

    override fun delete(locator: String) {
        try {
            context.contentResolver.delete(Uri.parse(locator), null, null)
        } catch (e: Exception) {
            Log.w(Tag, "Could not delete $locator", e)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun create(fileName: String, pdf: File): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, PdfMimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$displayPath/")
            // Other apps skip a pending file, so none of them sees it half written.
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
        if (uri == null) {
            Log.w(Tag, "MediaStore refused to create $fileName in $displayPath")
            return null
        }
        try {
            check(overwrite(uri, pdf)) { "Could not write $uri" }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }

    /** Replaces the contents of [uri] with [pdf]. Returns false when [uri] no longer exists. */
    private fun overwrite(uri: Uri, pdf: File): Boolean = try {
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: return false
        out.use { stream -> pdf.inputStream().use { it.copyTo(stream) } }
        true
    } catch (e: FileNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }

    /** Gives [uri] the name [fileName], or "name (2).pdf" and so on when another file has that name. */
    private fun rename(uri: Uri, fileName: String) {
        if (currentName(uri) == fileName) return
        for (candidate in candidateNames(fileName)) {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, candidate) }
            val renamed = try {
                context.contentResolver.update(uri, values, null, null) > 0
            } catch (e: Exception) {
                false
            }
            if (renamed && currentName(uri) == candidate) return
        }
        Log.w(Tag, "Could not rename $uri to $fileName")
    }

    private fun currentName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }

    companion object {
        private const val Tag = "DocumentsFolder"
        private const val PdfMimeType = "application/pdf"
        private const val MaxBaseLength = 120
        private const val Forbidden = "/\\:*?\"<>|"

        /** A file name for a scan called [name]: characters that file systems reject become "-". */
        internal fun fileNameFor(name: String): String {
            val cleaned = name
                .map { c -> if (c in Forbidden || c.isISOControl()) '-' else c }
                .joinToString("")
                .trim()
                .trimStart('.')
                .take(MaxBaseLength)
                .trim()
            return cleaned.ifEmpty { "Scan" } + ".pdf"
        }

        /** [fileName] itself, then "name (2).pdf" up to "name (20).pdf". */
        internal fun candidateNames(fileName: String): List<String> {
            val base = fileName.removeSuffix(".pdf")
            return listOf(fileName) + (2..20).map { "$base ($it).pdf" }
        }
    }
}
