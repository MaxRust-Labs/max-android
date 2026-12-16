package dev.maxgram.app.core.stealth

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File

object ExifStripper {
    private val SENSITIVE_TAGS = listOf(
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_GPS_PROCESSING_METHOD,
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_SOFTWARE,
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_CAMERA_OWNER_NAME,
        ExifInterface.TAG_BODY_SERIAL_NUMBER,
        ExifInterface.TAG_LENS_MAKE,
        ExifInterface.TAG_LENS_MODEL,
        ExifInterface.TAG_LENS_SERIAL_NUMBER,
        ExifInterface.TAG_IMAGE_UNIQUE_ID,
        ExifInterface.TAG_USER_COMMENT,
    )

    fun strip(context: Context, inputBytes: ByteArray, filename: String): ByteArray {
        val isJpeg = filename.endsWith(".jpg", ignoreCase = true) ||
            filename.endsWith(".jpeg", ignoreCase = true) ||
            (inputBytes.size >= 2 && inputBytes[0] == 0xFF.toByte() && inputBytes[1] == 0xD8.toByte())

        if (isJpeg) {
            val tmpFile = File.createTempFile("exif_strip_", ".jpg", context.cacheDir)
            try {
                tmpFile.writeBytes(inputBytes)
                val exif = ExifInterface(tmpFile.absolutePath)
                var changed = false
                for (tag in SENSITIVE_TAGS) {
                    if (exif.getAttribute(tag) != null) {
                        exif.setAttribute(tag, null)
                        changed = true
                    }
                }
                if (changed) {
                    exif.saveAttributes()
                }
                return tmpFile.readBytes()
            } catch (_: Exception) {
                // Fall through to bitmap re-encode
            } finally {
                tmpFile.delete()
            }
        }

        val bitmap = BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size) ?: return inputBytes
        val out = ByteArrayOutputStream()
        val format = if (filename.endsWith(".png", ignoreCase = true)) {
            Bitmap.CompressFormat.PNG
        } else {
            Bitmap.CompressFormat.JPEG
        }
        bitmap.compress(format, 94, out)
        bitmap.recycle()
        return out.toByteArray()
    }
}
