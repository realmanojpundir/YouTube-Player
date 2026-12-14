/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.images.StandardArtwork
import java.io.ByteArrayOutputStream
import java.io.File

object AudioMetadataTagger {

    /**
     * Decodes raw image bytes (WEBP/PNG/JPEG) and re-encodes them to clean JPEG byte array.
     */
    fun convertToJpegBytes(rawBytes: ByteArray): ByteArray {
        return try {
            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            if (bitmap != null) {
                val baos = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, baos)
                val jpegBytes = baos.toByteArray()
                bitmap.recycle()
                if (jpegBytes.isNotEmpty()) jpegBytes else rawBytes
            } else {
                rawBytes
            }
        } catch (e: Exception) {
            PTLog.w("AudioMetadataTagger", "Error converting image to JPEG", e)
            rawBytes
        }
    }

    private fun isMp4Container(file: File): Boolean {
        return try {
            if (!file.exists() || file.length() < 12L) false
            else {
                file.inputStream().use { stream ->
                    val bytes = ByteArray(12)
                    val read = stream.read(bytes)
                    if (read < 12) false
                    else {
                        val ftyp = String(bytes, 4, 4, Charsets.US_ASCII)
                        ftyp == "ftyp" || ftyp == "styp"
                    }
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun isMp3Container(file: File): Boolean {
        return try {
            if (!file.exists() || file.length() < 3L) false
            else {
                file.inputStream().use { stream ->
                    val bytes = ByteArray(3)
                    val read = stream.read(bytes)
                    if (read < 3) false
                    else {
                        (bytes[0] == 'I'.toByte() && bytes[1] == 'D'.toByte() && bytes[2] == '3'.toByte()) ||
                                (bytes[0].toInt() and 0xFF == 0xFF && (bytes[1].toInt() and 0xE0) == 0xE0)
                    }
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Embeds metadata tags (Title, Artist, Album, and Cover Art APIC/covr tag) into audio files.
     * Writes companion JPG image files into both local parent folder and private app storage.
     * Returns local artwork file URI string (file://...).
     */
    suspend fun embedAudioMetadata(
        context: Context,
        audioFile: File,
        title: String,
        artist: String?,
        rawImageBytes: ByteArray?
    ): String = withContext(Dispatchers.IO) {
        if (!audioFile.exists() || audioFile.length() == 0L) {
            return@withContext ""
        }

        var artworkUriStr = ""
        var jpegBytes: ByteArray? = null

        if (rawImageBytes != null && rawImageBytes.isNotEmpty()) {
            jpegBytes = convertToJpegBytes(rawImageBytes)

            // 1. Write companion thumbnail image in parent directory if writable
            try {
                val companionFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.jpg")
                companionFile.writeBytes(jpegBytes)
                MediaScannerConnection.scanFile(
                    context.applicationContext,
                    arrayOf(companionFile.absolutePath),
                    arrayOf("image/jpeg"),
                    null
                )
                artworkUriStr = android.net.Uri.fromFile(companionFile).toString()
            } catch (e: Exception) {
                PTLog.w("AudioMetadataTagger", "Parent companion image write error: ${e.message}")
            }

            // 2. ALWAYS write companion thumbnail in app private storage (never fails with EPERM)
            try {
                val privateArtDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "Artwork").apply { if (!exists()) mkdirs() }
                val privateCompanion = File(privateArtDir, "${audioFile.nameWithoutExtension}.jpg")
                privateCompanion.writeBytes(jpegBytes)
                if (artworkUriStr.isBlank()) {
                    artworkUriStr = android.net.Uri.fromFile(privateCompanion).toString()
                }
            } catch (e: Exception) {
                PTLog.e("AudioMetadataTagger", "Failed to write private companion image", e)
            }
        }

        // 3. Embed ID3 (MP3) or MP4 (M4A) artwork and metadata tag if container matches
        val ext = audioFile.extension.lowercase()
        val canTag = (ext == "mp3" && isMp3Container(audioFile)) ||
                (ext == "m4a" && isMp4Container(audioFile)) ||
                (ext == "flac" || ext == "ogg")

        if (canTag) {
            try {
                val audioTagFile = AudioFileIO.read(audioFile)
                val tag = audioTagFile.tagOrCreateAndSetDefault

                if (title.isNotBlank()) {
                    tag.setField(FieldKey.TITLE, title)
                    tag.setField(FieldKey.ALBUM, title)
                }
                if (!artist.isNullOrBlank()) {
                    tag.setField(FieldKey.ARTIST, artist)
                    tag.setField(FieldKey.ALBUM_ARTIST, artist)
                }

                if (jpegBytes != null && jpegBytes.isNotEmpty()) {
                    val artwork = StandardArtwork().apply {
                        setBinaryData(jpegBytes)
                        setMimeType("image/jpeg")
                        // CRITICAL: pictureType = 3 (Cover Front) is REQUIRED for Android MediaMetadataRetriever
                        // and external music players (Samsung Music, Poweramp, VLC) to parse embedded picture!
                        pictureType = 3
                        description = "Cover"
                    }
                    tag.deleteArtworkField()
                    tag.setField(artwork)
                }

                audioTagFile.commit()
                PTLog.d("AudioMetadataTagger", "Successfully embedded ID3/MP4 artwork into ${audioFile.name}")
            } catch (e: Exception) {
                PTLog.w("AudioMetadataTagger", "Jaudiotagger skipped for ${audioFile.name}: ${e.message}")
            }
        }

        // Scan audio file into Android MediaStore
        try {
            MediaScannerConnection.scanFile(
                context.applicationContext,
                arrayOf(audioFile.absolutePath),
                null
            ) { path, uri ->
                PTLog.d("AudioMetadataTagger", "Scanned audio file into MediaStore: $path -> $uri")
            }
        } catch (e: Exception) {
            PTLog.w("AudioMetadataTagger", "Failed MediaScanner scan", e)
        }

        return@withContext artworkUriStr
    }
}
