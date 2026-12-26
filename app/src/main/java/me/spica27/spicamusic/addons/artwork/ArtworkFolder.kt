package me.spica27.spicamusic.addons.artwork

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import java.io.OutputStream

private const val PREFS = "artwork_folder"
private const val KEY_TREE = "tree"
private const val KEY_DIR = "dir"
private const val KEY_LABEL = "label"
private const val ROOT_NAME = "SPICa Artwork"

/** One video of the save folder. [folder] is the artist, or "artist - album". */
internal class FolderVideo(
    val id: String,
    val folder: String,
    val isAlbum: Boolean,
    val bytes: Long,
    val modified: Long,
)

private class Child(
    val uri: Uri,
    val name: String,
)

/**
 * The user's save folder (system folder picker, no storage permission). Everything goes into
 * "SPICa Artwork" inside it, with a .nomedia file, so the gallery does not show it.
 */
internal object ArtworkFolder {
    /** Readable path of "SPICa Artwork", null = no folder chosen. */
    var label by mutableStateOf<String?>(null)
        private set

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context) {
        label = prefs(context).getString(KEY_LABEL, null)
    }

    /** Call off the main thread. */
    fun choose(
        context: Context,
        tree: Uri,
    ) {
        context.contentResolver.takePersistableUriPermission(
            tree,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        val treeId = DocumentsContract.getTreeDocumentId(tree)
        val picked = DocumentsContract.buildDocumentUriUsingTree(tree, treeId)
        val path = treeId.substringAfter(':').trim('/')
        // Picking "SPICa Artwork" itself does not nest a second one inside.
        val isRoot = path.substringAfterLast('/') == ROOT_NAME
        val dir = if (isRoot) picked else directory(context, tree, picked, ROOT_NAME)
        ensureNoMedia(context, tree, dir)
        val shown = if (isRoot) path else listOf(path, ROOT_NAME).filter { it.isNotEmpty() }.joinToString("/")
        prefs(context)
            .edit()
            .putString(KEY_TREE, tree.toString())
            .putString(KEY_DIR, dir.toString())
            .putString(KEY_LABEL, shown)
            .apply()
        label = shown
    }

    /** All videos in the folder, null = no folder chosen. Throws if it cannot be read. Off the main thread. */
    fun videos(context: Context): List<FolderVideo>? {
        val stored = prefs(context)
        val tree = Uri.parse(stored.getString(KEY_TREE, null) ?: return null)
        val root = Uri.parse(stored.getString(KEY_DIR, null) ?: return null)
        val result = mutableListOf<FolderVideo>()

        fun read(
            dir: Child,
            isAlbum: Boolean,
        ) {
            val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(dir.uri))
            val columns =
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                )
            context.contentResolver.query(uri, columns, null, null, null)?.use {
                while (it.moveToNext()) {
                    if (it.getString(1).orEmpty().endsWith(".mp4", ignoreCase = true)) {
                        result += FolderVideo(it.getString(0), dir.name, isAlbum, it.getLong(2), it.getLong(3))
                    }
                }
            }
        }
        // Artists sit directly in the folder, albums one level down in "Albums".
        children(context, tree, root).filter { it.name != ".nomedia" }.forEach { child ->
            if (child.name == "Albums") {
                children(context, tree, child.uri).forEach { read(it, true) }
            } else {
                // A stray file in the root has no children; skip it.
                runCatching { read(child, false) }
            }
        }
        return result
    }

    /** Address of a file found by [videos]. */
    fun uriOf(
        context: Context,
        id: String,
    ): Uri? = prefs(context).getString(KEY_TREE, null)?.let { DocumentsContract.buildDocumentUriUsingTree(Uri.parse(it), id) }

    /**
     * Writes a new video and returns its address. The older one is deleted only after the new
     * one is completely written. Throws if the folder is gone.
     */
    fun saveVideo(
        context: Context,
        path: List<String>,
        write: (OutputStream) -> Unit,
    ): Uri {
        val stored = prefs(context)
        val tree = Uri.parse(stored.getString(KEY_TREE, null) ?: throw IOException("No folder"))
        val root = Uri.parse(stored.getString(KEY_DIR, null) ?: throw IOException("No folder"))
        ensureNoMedia(context, tree, root)
        val dir = path.fold(root) { parent, name -> directory(context, tree, parent, safeName(name)) }
        val file =
            DocumentsContract.createDocument(
                context.contentResolver,
                dir,
                "video/mp4",
                "animated_${System.currentTimeMillis()}.mp4",
            ) ?: throw IOException("Cannot create file")
        try {
            context.contentResolver.openOutputStream(file, "wt")?.use(write) ?: throw IOException("Cannot write file")
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, file) }
            throw e
        }
        val id = DocumentsContract.getDocumentId(file)
        children(context, tree, dir)
            .filter { it.name.startsWith("animated") && DocumentsContract.getDocumentId(it.uri) != id }
            .forEach { runCatching { DocumentsContract.deleteDocument(context.contentResolver, it.uri) } }
        return file
    }

    /** Writes `<path>/<base>.<extension>`, replacing the older one. Throws if the folder is gone. */
    fun save(
        context: Context,
        path: List<String>,
        base: String,
        extension: String,
        mime: String,
        bytes: ByteArray,
    ) = save(context, path, base, extension, mime) { it.write(bytes) }

    /** As above, for large files. */
    fun save(
        context: Context,
        path: List<String>,
        base: String,
        extension: String,
        mime: String,
        write: (OutputStream) -> Unit,
    ) {
        val stored = prefs(context)
        val tree = Uri.parse(stored.getString(KEY_TREE, null) ?: throw IOException("No folder"))
        val root = Uri.parse(stored.getString(KEY_DIR, null) ?: throw IOException("No folder"))
        ensureNoMedia(context, tree, root)
        val dir = path.fold(root) { parent, name -> directory(context, tree, parent, safeName(name)) }
        children(context, tree, dir)
            .filter { it.name.substringBeforeLast('.') == base }
            .forEach { DocumentsContract.deleteDocument(context.contentResolver, it.uri) }
        val file =
            DocumentsContract.createDocument(context.contentResolver, dir, mime, "$base.$extension")
                ?: throw IOException("Cannot create file")
        context.contentResolver.openOutputStream(file, "wt")?.use(write)
            ?: throw IOException("Cannot write file")
    }

    internal fun safeName(name: String): String =
        name
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .trim('.')
            .take(80)
            .ifEmpty { "Unknown" }

    private fun ensureNoMedia(
        context: Context,
        tree: Uri,
        dir: Uri,
    ) {
        if (children(context, tree, dir).none { it.name == ".nomedia" }) {
            DocumentsContract.createDocument(context.contentResolver, dir, "application/octet-stream", ".nomedia")
                ?: throw IOException("Cannot create .nomedia")
        }
    }

    private fun directory(
        context: Context,
        tree: Uri,
        parent: Uri,
        name: String,
    ): Uri =
        children(context, tree, parent).firstOrNull { it.name.equals(name, ignoreCase = true) }?.uri
            ?: DocumentsContract.createDocument(context.contentResolver, parent, DocumentsContract.Document.MIME_TYPE_DIR, name)
            ?: throw IOException("Cannot create folder")

    private fun children(
        context: Context,
        tree: Uri,
        parent: Uri,
    ): List<Child> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(parent))
        val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val found = mutableListOf<Child>()
        val cursor = context.contentResolver.query(uri, columns, null, null, null) ?: throw IOException("Folder not readable")
        cursor.use {
            while (it.moveToNext()) {
                found += Child(DocumentsContract.buildDocumentUriUsingTree(tree, it.getString(0)), it.getString(1).orEmpty())
            }
        }
        return found
    }
}
