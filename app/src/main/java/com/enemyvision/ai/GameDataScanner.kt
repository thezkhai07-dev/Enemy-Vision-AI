package com.enemyvision.ai

import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.util.Locale

object GameDataScanner {
    data class Result(
        val scanned: Int,
        val images: Int,
        val archives: Int,
        val models: Int,
        val other: Int,
        val inaccessible: Int,
        val csv: String
    )

    private const val MAX_FILES = 8000
    private const val MAX_DEPTH = 12

    fun scan(treeUri: Uri, resolver: android.content.ContentResolver): Result {
        val root = DocumentFile.fromTreeUri(
            resolver.contextOrNull(), treeUri
        )
        return scanRoot(root)
    }

    // Kept separate so SAF traversal is bounded and failures in one folder do not stop the scan.
    private fun scanRoot(root: DocumentFile?): Result {
        require(root != null && root.isDirectory) { "Thư mục không hợp lệ hoặc không được cấp quyền đọc" }
        val rows = StringBuilder("relative_path,category,extension,size_bytes\n")
        var scanned = 0
        var images = 0
        var archives = 0
        var models = 0
        var other = 0
        var inaccessible = 0
        val queue = ArrayDeque<Pair<DocumentFile, String>>()
        queue.add(root to "")
        while (queue.isNotEmpty() && scanned < MAX_FILES) {
            val (dir, prefix) = queue.removeFirst()
            val children = try { dir.listFiles() } catch (_: Exception) {
                inaccessible++
                continue
            }
            for (child in children) {
                if (scanned >= MAX_FILES) break
                val name = child.name ?: "unnamed"
                val relative = if (prefix.isEmpty()) name else "$prefix/$name"
                if (child.isDirectory) {
                    if (queue.size < MAX_FILES && prefix.count { it == '/' } < MAX_DEPTH) {
                        queue.add(child to relative)
                    }
                    continue
                }
                scanned++
                val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                val category = when (ext) {
                    "png", "jpg", "jpeg", "webp", "bmp", "gif", "avif" -> { images++; "image" }
                    "zip", "obb", "pak", "7z", "rar", "dat" -> { archives++; "archive_or_game_data" }
                    "tflite", "onnx", "pt", "pth", "weights", "bin" -> { models++; "model_or_binary" }
                    else -> { other++; "other" }
                }
                val safePath = relative.replace("\"", "\"\"")
                rows.append("\"").append(safePath).append("\",")
                    .append(category).append(",")
                    .append(ext).append(",")
                    .append(child.length().coerceAtLeast(0L)).append('\n')
            }
        }
        return Result(scanned, images, archives, models, other, inaccessible, rows.toString())
    }
}
