package com.example.mypomodoroclock.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.util.UUID

/**
 * Đại diện cho 1 file ảnh hoặc video tìm thấy trong Folder.
 */
data class FolderMediaItem(
    val docId: String,
    val uri: Uri
)

/**
 * Quản lý việc lưu, đọc (ảnh & khung hình video) và xóa kho hình nền.
 */
class WallpaperHelper(private val context: Context) {

    // Thư mục riêng trong bộ nhớ app chứa cả ảnh và video nền
    private val wallpaperDir = File(context.filesDir, "wallpapers").apply {
        if (!exists()) mkdirs()
    }

    fun isVideoFile(fileName: String): Boolean {
        val lower = fileName.lowercase()
        return lower.endsWith(".mp4") ||
            lower.endsWith(".mov") ||
            lower.endsWith(".webm") ||
            lower.endsWith(".mkv")
    }

    fun getMediaFile(fileName: String): File = File(wallpaperDir, fileName)

    /**
     * Copy danh sách ảnh/video người dùng chọn vào bộ nhớ app, trả về danh sách tên file mới.
     */
    fun saveMediaFromUris(uris: List<Uri>): List<String> {
        return uris.mapNotNull { saveMediaFromUri(it) }
    }

    /**
     * Copy 1 ảnh hoặc video từ Uri vào bộ nhớ app, giữ đúng đuôi .mp4 cho video.
     */
    fun saveMediaFromUri(uri: Uri): String? {
        val mime = context.contentResolver.getType(uri) ?: ""
        val isVideo = mime.startsWith("video/") || isVideoFile(uri.toString())
        val fileName = if (isVideo) "vid_${UUID.randomUUID()}.mp4" else "bg_${UUID.randomUUID()}.jpg"
        val destFile = File(wallpaperDir, fileName)

        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (destFile.exists() && destFile.length() > 0) {
                fileName
            } else {
                destFile.delete()
                null
            }
        } catch (_: Exception) {
            destFile.delete()
            null
        }
    }

    /**
     * Đọc ảnh (hoặc khung hình đầu tiên của video) với kích thước tối ưu tránh tràn RAM.
     */
    fun loadBitmap(fileName: String, maxSize: Int = 1080): ImageBitmap? {
        val file = File(wallpaperDir, fileName)
        if (!file.exists()) return null

        if (isVideoFile(fileName)) {
            return loadVideoFrame(file, maxSize)
        }

        return try {
            // Bước 1: Chỉ đọc kích thước ảnh trước (chưa nạp pixel vào RAM)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)

            // Bước 2: Tính hệ số thu nhỏ (lũy thừa của 2) nếu ảnh gốc quá lớn
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxSize || bounds.outHeight / sampleSize > maxSize) {
                sampleSize *= 2
            }

            // Bước 3: Nạp ảnh thật với kích thước đã tối ưu và xoay lại đúng chiều EXIF
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
            applyExifOrientation(file.absolutePath, rawBitmap).asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Trích xuất khung hình đầu của video để làm thumbnail hoặc nền mờ phía sau.
     */
    private fun loadVideoFrame(file: File, maxSize: Int): ImageBitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val frame = retriever.getFrameAtTime(0L) ?: return null
            if (frame.width > maxSize || frame.height > maxSize) {
                val ratio = maxSize.toFloat() / maxOf(frame.width, frame.height)
                val w = (frame.width * ratio).toInt().coerceAtLeast(1)
                val h = (frame.height * ratio).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(frame, w, h, true)
                if (scaled != frame) frame.recycle()
                scaled.asImageBitmap()
            } else {
                frame.asImageBitmap()
            }
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Đọc thông tin hướng chụp (EXIF) để xoay ảnh đứng thẳng, tránh bị nghiêng/lệch chiều.
     */
    private fun applyExifOrientation(path: String, bitmap: Bitmap): Bitmap {
        val orientation = try {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }

        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated != bitmap) {
            bitmap.recycle()
        }
        return rotated
    }

    /**
     * Quét toàn bộ file ảnh và video nằm trực tiếp trong thư mục người dùng vừa chọn.
     */
    fun extractMediaItemsFromFolder(treeUri: Uri): List<FolderMediaItem> {
        val items = mutableListOf<FolderMediaItem>()
        try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )

            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)

                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idCol)
                    val mimeType = cursor.getString(mimeCol) ?: ""
                    if (mimeType.startsWith("image/") || mimeType.startsWith("video/")) {
                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        items.add(FolderMediaItem(docId = docId, uri = fileUri))
                    }
                }
            }
        } catch (_: Exception) {
            // Bỏ qua nếu thư mục không đọc được hoặc bị giới hạn quyền
        }
        return items
    }

    /**
     * Xóa vĩnh viễn 1 file ảnh hoặc video khỏi bộ nhớ app.
     */
    fun deleteImage(fileName: String) {
        val file = File(wallpaperDir, fileName)
        if (file.exists()) {
            file.delete()
        }
    }

    /**
     * Xóa toàn bộ kho ảnh/video đã lưu trong bộ nhớ app.
     */
    fun clearAllImages() {
        wallpaperDir.listFiles()?.forEach { it.delete() }
    }
}
