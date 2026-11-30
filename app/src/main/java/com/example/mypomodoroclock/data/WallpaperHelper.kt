package com.example.mypomodoroclock.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.util.UUID

/**
 * Đại diện cho 1 ảnh tìm thấy trong Folder (gồm mã docId để tránh nạp trùng và Uri để đọc file).
 */
data class FolderImageItem(
    val docId: String,
    val uri: Uri
)

/**
 * Quản lý việc lưu, đọc (giảm dung lượng tránh tràn RAM) và xóa nhiều ảnh nền.
 */
class WallpaperHelper(private val context: Context) {

    // Thư mục riêng trong bộ nhớ app chứa các ảnh nền
    private val wallpaperDir = File(context.filesDir, "wallpapers").apply {
        if (!exists()) mkdirs()
    }

    /**
     * Copy danh sách ảnh người dùng vừa chọn vào bộ nhớ app, trả về danh sách tên file mới.
     */
    fun saveImagesFromUris(uris: List<Uri>): List<String> {
        return uris.mapNotNull { saveImageFromUri(it) }
    }

    /**
     * Copy 1 ảnh từ Uri vào bộ nhớ app, trả về tên file mới nếu thành công.
     */
    fun saveImageFromUri(uri: Uri): String? {
        val fileName = "bg_${UUID.randomUUID()}.jpg"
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
     * Đọc ảnh nền với kích thước vừa đủ (tối đa maxSize px) để hiển thị mượt trên Z Flip 5.
     */
    fun loadBitmap(fileName: String, maxSize: Int = 1080): ImageBitmap? {
        val file = File(wallpaperDir, fileName)
        if (!file.exists()) return null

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
     * Quét toàn bộ file ảnh nằm trực tiếp trong thư mục người dùng vừa chọn.
     */
    fun extractImageItemsFromFolder(treeUri: Uri): List<FolderImageItem> {
        val items = mutableListOf<FolderImageItem>()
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
                    if (mimeType.startsWith("image/")) {
                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        items.add(FolderImageItem(docId = docId, uri = fileUri))
                    }
                }
            }
        } catch (_: Exception) {
            // Bỏ qua nếu thư mục không đọc được hoặc bị giới hạn quyền
        }
        return items
    }

    /**
     * Xóa vĩnh viễn 1 file ảnh nền khỏi bộ nhớ app.
     */
    fun deleteImage(fileName: String) {
        val file = File(wallpaperDir, fileName)
        if (file.exists()) {
            file.delete()
        }
    }

    /**
     * Xóa toàn bộ ảnh nền đã lưu trong bộ nhớ app.
     */
    fun clearAllImages() {
        wallpaperDir.listFiles()?.forEach { it.delete() }
    }
}
