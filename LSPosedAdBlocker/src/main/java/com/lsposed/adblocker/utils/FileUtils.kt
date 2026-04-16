package com.lsposed.adblocker.utils

import java.io.File
import java.io.FileWriter
import java.io.IOException

/**
 * Utility functions for file operations
 */
object FileUtils {

    /**
     * Write text content to a file
     */
    fun writeTextToFile(file: File, content: String) {
        try {
            FileWriter(file).use { writer ->
                writer.write(content)
                writer.flush()
            }
        } catch (e: IOException) {
            throw RuntimeException("Failed to write to file: ${file.absolutePath}", e)
        }
    }

    /**
     * Read text content from a file
     */
    fun readTextFromFile(file: File): String {
        return try {
            file.readText()
        } catch (e: IOException) {
            throw RuntimeException("Failed to read from file: ${file.absolutePath}", e)
        }
    }

    /**
     * Create a directory if it doesn't exist
     */
    fun createDirectoryIfNotExists(directory: File): Boolean {
        return if (!directory.exists()) {
            directory.mkdirs()
        } else {
            directory.isDirectory
        }
    }

    /**
     * Get file size in human readable format
     */
    fun getFormattedFileSize(size: Long): String {
        if (size < 1024) return "$size B"
        val z = (63 - java.lang.Long.numberOfLeadingZeros(size)) / 10
        return String.format("%.1f %sB", size.toDouble() / (1L shl z * 10), " KMGTPE"[z])
    }
}
