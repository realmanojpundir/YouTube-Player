/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.utils

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import org.jaudiotagger.audio.AudioFileIO
import java.io.File

object LocalArtworkResolver {

    /**
     * Resolves local artwork file/URI for a given audio or video file.
     * Checks:
     * 1. Private app Artwork directory (getExternalFilesDir(DIRECTORY_MUSIC)/Artwork)
     * 2. Companion thumbnail image in parent directory (SongTitle.jpg, SongTitle.png, cover.jpg)
     * 3. MediaMetadataRetriever embeddedPicture (ID3 APIC / MP4 covr)
     * 4. jaudiotagger tag artwork fallback
     * 5. Remote thumbnail URL / cached local copy
     */
    fun getArtworkUriForFile(context: Context, file: File, fallbackRemoteUrl: String? = null): String {
        if (!file.exists() || file.length() == 0L) {
            return fallbackRemoteUrl ?: ""
        }

        val baseName = file.nameWithoutExtension

        // 1. Check app private Artwork directory
        try {
            val privateArtDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "Artwork")
            val privateCompanion = File(privateArtDir, "$baseName.jpg")
            if (privateCompanion.exists() && privateCompanion.length() > 0L) {
                return Uri.fromFile(privateCompanion).toString()
            }
        } catch (_: Exception) {}

        // 2. Check companion thumbnail files in parent directory
        try {
            val parent = file.parentFile
            if (parent != null && parent.exists()) {
                val companionJpg = File(parent, "$baseName.jpg")
                if (companionJpg.exists() && companionJpg.length() > 0L) {
                    return Uri.fromFile(companionJpg).toString()
                }
                val companionPng = File(parent, "$baseName.png")
                if (companionPng.exists() && companionPng.length() > 0L) {
                    return Uri.fromFile(companionPng).toString()
                }
                val coverJpg = File(parent, "cover.jpg")
                if (coverJpg.exists() && coverJpg.length() > 0L) {
                    return Uri.fromFile(coverJpg).toString()
                }
            }
        } catch (_: Exception) {}

        // 3. Check embedded picture via MediaMetadataRetriever
        try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(file.absolutePath)
            val embedded = retriever.embeddedPicture
            retriever.release()

            if (embedded != null && embedded.isNotEmpty()) {
                val privateArtDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "Artwork").apply { if (!exists()) mkdirs() }
                val privateCompanion = File(privateArtDir, "$baseName.jpg")
                val jpegBytes = AudioMetadataTagger.convertToJpegBytes(embedded)
                privateCompanion.writeBytes(jpegBytes)
                return Uri.fromFile(privateCompanion).toString()
            }
        } catch (e: Exception) {
            PTLog.w("LocalArtworkResolver", "MediaMetadataRetriever embedded picture failed for ${file.name}: ${e.message}")
        }

        // 4. Check jaudiotagger tag directly if MediaMetadataRetriever missed it
        try {
            val audio = AudioFileIO.read(file)
            val tag = audio?.tag
            val artwork = tag?.firstArtwork
            val binaryData = artwork?.binaryData
            if (binaryData != null && binaryData.isNotEmpty()) {
                val privateArtDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "Artwork").apply { if (!exists()) mkdirs() }
                val privateCompanion = File(privateArtDir, "$baseName.jpg")
                val jpegBytes = AudioMetadataTagger.convertToJpegBytes(binaryData)
                privateCompanion.writeBytes(jpegBytes)
                return Uri.fromFile(privateCompanion).toString()
            }
        } catch (_: Exception) {}

        // 5. Fallback to provided remote URL
        return fallbackRemoteUrl ?: ""
    }
}
