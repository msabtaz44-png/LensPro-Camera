package com.lenspro.camera.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MediaRepository(private val context: Context) {

    companion object {
        const val ALBUM_NAME = "LensPro"
        val RELATIVE_DIR = "${Environment.DIRECTORY_DCIM}/$ALBUM_NAME"
    }

    private fun newTimestamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())

    suspend fun saveBitmapJpeg(
        bitmap: Bitmap,
        quality: Int,
        filterName: String? = null,
        iso: Int? = null,
        exposureTimeNs: Long? = null,
        aperture: Float? = null,
        focalLengthMm: Float? = null,
        orientationDeg: Int = 0,
        mirrorHorizontal: Boolean = false,
        prefix: String = "IMG"
    ): Uri? = withContext(Dispatchers.IO) {
        val fileName = "${prefix}_${newTimestamp()}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_DIR)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                    ALBUM_NAME
                ).apply { mkdirs() }
                put(MediaStore.MediaColumns.DATA, File(dir, fileName).absolutePath)
            }
        }

        val uri = context.contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values
        ) ?: return@withContext null

        val transformed = applyTransformIfNeeded(bitmap, orientationDeg, mirrorHorizontal)

        try {
            // Write temp file first so ExifInterface can cleanly write full metadata
            val tempFile = File.createTempFile("lenspro_exif_", ".jpg", context.cacheDir)
            FileOutputStream(tempFile).use { out ->
                transformed.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(75, 100), out)
                out.flush()
            }

            runCatching {
                val exif = ExifInterface(tempFile.absolutePath)
                exif.setAttribute(ExifInterface.TAG_MAKE, Build.MANUFACTURER)
                exif.setAttribute(ExifInterface.TAG_MODEL, Build.MODEL)
                exif.setAttribute(ExifInterface.TAG_SOFTWARE, "LensPro Camera 1.0")
                val dateFmt = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(Date())
                exif.setAttribute(ExifInterface.TAG_DATETIME, dateFmt)
                exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, dateFmt)
                exif.setAttribute(ExifInterface.TAG_IMAGE_WIDTH, transformed.width.toString())
                exif.setAttribute(ExifInterface.TAG_IMAGE_LENGTH, transformed.height.toString())
                exif.setAttribute(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL.toString()
                )
                if (!filterName.isNullOrBlank()) {
                    exif.setAttribute(ExifInterface.TAG_USER_COMMENT, "Filter:$filterName")
                }
                iso?.let {
                    exif.setAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, it.toString())
                }
                exposureTimeNs?.let { ns ->
                    val sec = ns / 1_000_000_000.0
                    exif.setAttribute(ExifInterface.TAG_EXPOSURE_TIME, sec.toString())
                }
                aperture?.takeIf { it > 0f }?.let {
                    exif.setAttribute(ExifInterface.TAG_F_NUMBER, it.toString())
                }
                focalLengthMm?.takeIf { it > 0f }?.let {
                    val numerator = (it * 100).toInt()
                    exif.setAttribute(ExifInterface.TAG_FOCAL_LENGTH, "$numerator/100")
                }
                exif.saveAttributes()
            }

            context.contentResolver.openOutputStream(uri)?.use { out ->
                tempFile.inputStream().use { input -> input.copyTo(out) }
                out.flush()
            }
            tempFile.delete()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publish = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                context.contentResolver.update(uri, publish, null, null)
            }
            uri
        } catch (e: Exception) {
            runCatching { context.contentResolver.delete(uri, null, null) }
            null
        } finally {
            if (transformed !== bitmap && !transformed.isRecycled) {
                transformed.recycle()
            }
        }
    }

    /** Copies raw EXIF metadata from original JPEG bytes before writing filtered pixels. */
    fun readExifSummaryFromBytes(jpegBytes: ByteArray): Map<String, String> {
        val result = mutableMapOf<String, String>()
        runCatching {
            val exif = ExifInterface(ByteArrayInputStream(jpegBytes))
            exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { result["iso"] = it }
            exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.let { result["exp"] = it }
            exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { result["fnum"] = it }
            exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.let { result["fl"] = it }
            exif.getAttribute(ExifInterface.TAG_ORIENTATION)?.let { result["ori"] = it }
        }
        return result
    }

    suspend fun loadBitmapFromUri(uri: Uri, maxDimension: Int = 0): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, boundsOpts)
                }

                var sampleSize = 1
                if (maxDimension > 0) {
                    val largest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
                    while (largest / sampleSize > maxDimension) {
                        sampleSize *= 2
                    }
                }

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: return@runCatching null

                val orientation = context.contentResolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL

                val rot = when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
                applyTransformIfNeeded(decoded, rot, false)
            }.getOrNull()
        }

    suspend fun loadGalleryMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()

        // Load images
        queryCollection(
            collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            isVideo = false,
            out = items
        )
        // Load videos
        queryCollection(
            collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            isVideo = true,
            out = items
        )

        items.sortByDescending { it.dateAddedSec }
        items
    }

    private fun queryCollection(collection: Uri, isVideo: Boolean, out: MutableList<MediaItem>) {
        val projection = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT
        )
        if (isVideo) {
            projection.add(MediaStore.Video.VideoColumns.DURATION)
        }

        val selection: String
        val selectionArgs: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
            selectionArgs = arrayOf("%$ALBUM_NAME%")
        } else {
            selection = "${MediaStore.MediaColumns.DATA} LIKE ?"
            selectionArgs = arrayOf("%/$ALBUM_NAME/%")
        }

        runCatching {
            context.contentResolver.query(
                collection,
                projection.toTypedArray(),
                selection,
                selectionArgs,
                "${MediaStore.MediaColumns.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
                val durCol = if (isVideo) cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION) else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    out.add(
                        MediaItem(
                            id = id,
                            uri = contentUri,
                            displayName = cursor.getString(nameCol) ?: "",
                            mimeType = cursor.getString(mimeCol) ?: if (isVideo) "video/mp4" else "image/jpeg",
                            isVideo = isVideo,
                            dateAddedSec = cursor.getLong(dateCol),
                            sizeBytes = cursor.getLong(sizeCol),
                            width = cursor.getInt(wCol),
                            height = cursor.getInt(hCol),
                            durationMs = if (durCol >= 0) cursor.getLong(durCol) else 0L
                        )
                    )
                }
            }
        }
    }

    suspend fun readExifDetails(item: MediaItem): ExifDetails = withContext(Dispatchers.IO) {
        val sizeMb = item.sizeBytes / (1024f * 1024f)
        val sizeLabel = if (sizeMb >= 1f) String.format(Locale.US, "%.2f MB", sizeMb)
        else String.format(Locale.US, "%.0f KB", item.sizeBytes / 1024f)

        var width = item.width
        var height = item.height
        var dateStr = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US)
            .format(Date(item.dateAddedSec * 1000L))
        var model = Build.MODEL
        var iso = "—"
        var shutter = "—"
        var aperture = "—"
        var focal = "—"
        var flash = "—"
        var filterApplied = "أصلي"

        if (!item.isVideo) {
            runCatching {
                context.contentResolver.openInputStream(item.uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    val ew = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
                    val eh = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
                    if (ew > 0 && eh > 0) {
                        width = ew
                        height = eh
                    }
                    exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)?.let { dateStr = it }
                    val make = exif.getAttribute(ExifInterface.TAG_MAKE) ?: ""
                    val m = exif.getAttribute(ExifInterface.TAG_MODEL) ?: Build.MODEL
                    model = "$make $m".trim()
                    exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { iso = "ISO $it" }
                    exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.toDoubleOrNull()?.let { sec ->
                        shutter = if (sec < 1.0 && sec > 0.0) "1/${(1.0 / sec).toInt()} ث"
                        else String.format(Locale.US, "%.1f ث", sec)
                    }
                    exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.toDoubleOrNull()?.let {
                        aperture = String.format(Locale.US, "f/%.1f", it)
                    }
                    exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0).takeIf { it > 0 }?.let {
                        focal = String.format(Locale.US, "%.1f mm", it)
                    }
                    val flashVal = exif.getAttributeInt(ExifInterface.TAG_FLASH, -1)
                    flash = when {
                        flashVal == -1 -> "—"
                        (flashVal and 1) == 1 -> "تم التشغيل"
                        else -> "مغلق"
                    }
                    exif.getAttribute(ExifInterface.TAG_USER_COMMENT)?.let { comment ->
                        if (comment.startsWith("Filter:")) {
                            filterApplied = comment.removePrefix("Filter:")
                        }
                    }
                }
            }
        }

        val mp = if (width > 0 && height > 0) {
            String.format(Locale.US, "%.1f MP", (width.toLong() * height.toLong()) / 1_000_000f)
        } else "—"

        ExifDetails(
            resolution = if (width > 0 && height > 0) "$width × $height" else "—",
            megapixels = mp,
            fileSize = sizeLabel,
            dateTaken = dateStr,
            deviceModel = model,
            iso = iso,
            shutterSpeed = shutter,
            aperture = aperture,
            focalLength = focal,
            flash = flash,
            colorSpace = if (item.isVideo) "Rec.709 Video" else "sRGB / JPEG",
            filterApplied = filterApplied
        )
    }

    suspend fun deleteMedia(item: MediaItem): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.delete(item.uri, null, null) > 0
        }.getOrDefault(false)
    }

    fun shareMedia(item: MediaItem) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType
            putExtra(Intent.EXTRA_STREAM, item.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "مشاركة الوسائط").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun applyTransformIfNeeded(bitmap: Bitmap, rotationDeg: Int, mirrorHorizontal: Boolean): Bitmap {
        if (rotationDeg == 0 && !mirrorHorizontal) return bitmap
        val matrix = Matrix().apply {
            if (rotationDeg != 0) postRotate(rotationDeg.toFloat())
            if (mirrorHorizontal) postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
