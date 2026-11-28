package com.enemyvision.ai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object VideoDatasetProcessor {
    private const val FRAME_INTERVAL_MS = 1_000L
    private const val MAX_FRAMES = 900

    fun createDataset(
        context: Context,
        videoUri: Uri,
        zipFile: File,
        onProgress: (Int) -> Unit
    ): Int {
        val retriever = MediaMetadataRetriever()
        val framesDir = File(context.cacheDir, "evai_frames_${System.currentTimeMillis()}")
        if (!framesDir.mkdirs()) throw IllegalStateException("Không tạo được thư mục tạm")

        var frameCount = 0
        try {
            retriever.setDataSource(context, videoUri)
            val durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull() ?: throw IllegalArgumentException("Không đọc được thời lượng video")

            if (durationMs <= 0L) throw IllegalArgumentException("Video không có thời lượng hợp lệ")
            val expected = minOf(((durationMs + FRAME_INTERVAL_MS - 1) / FRAME_INTERVAL_MS).toInt(), MAX_FRAMES)

            var timeMs = 0L
            while (timeMs < durationMs && frameCount < MAX_FRAMES) {
                val bitmap = retriever.getFrameAtTime(
                    timeMs * 1_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST
                )
                if (bitmap != null) {
                    val frameFile = File(framesDir, "frame_%06d.jpg".format(Locale.US, frameCount + 1))
                    FileOutputStream(frameFile).use { output ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
                    }
                    bitmap.recycle()
                    frameCount++
                }
                val progress = (((timeMs / FRAME_INTERVAL_MS) + 1) * 100 / expected.coerceAtLeast(1))
                    .coerceIn(0, 99).toInt()
                onProgress(progress)
                timeMs += FRAME_INTERVAL_MS
            }
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }

        if (frameCount == 0) {
            framesDir.deleteRecursively()
            throw IllegalStateException("Không trích xuất được khung hình nào từ video")
        }

        try {
            ZipOutputStream(FileOutputStream(zipFile)).use { zip ->
                framesDir.listFiles()?.sortedBy { it.name }?.forEach { file ->
                    zip.putNextEntry(ZipEntry("images/${file.name}"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }

                zip.putNextEntry(ZipEntry("labels.csv"))
                val csv = "filename,class,x_center,y_center,width,height\n"
                zip.write(csv.toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                zip.putNextEntry(ZipEntry("README.txt"))
                val readme = """
Enemy Vision AI - bộ khung dữ liệu video

- Ảnh nằm trong thư mục images/.
- Mỗi ảnh được lấy cách nhau khoảng 1 giây từ video nguồn.
- labels.csv là mẫu gán nhãn YOLO dạng CSV, tọa độ chuẩn hóa từ 0 đến 1.
- Mỗi nhân vật nhìn thấy được cần một hộp bao riêng, kể cả khi bị che khuất một phần.
- Không vẽ hộp cho nhân vật bị che khuất hoàn toàn.
- Gán nhãn nhất quán; không đoán địch/đồng đội nếu hình ảnh không đủ căn cứ.
- Chỉ sử dụng video bạn có quyền sử dụng và được phép dùng để tạo dữ liệu.

Giới hạn: tối đa $MAX_FRAMES khung hình cho mỗi video.
Số ảnh đã trích xuất: $frameCount
                """.trimIndent()
                zip.write(readme.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        } finally {
            framesDir.deleteRecursively()
        }

        onProgress(100)
        return frameCount
    }
}
