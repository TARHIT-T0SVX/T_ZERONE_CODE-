package com.example.utils

import com.example.data.model.ProjectFile
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ZipUtils {

    fun createZipArchive(files: List<ProjectFile>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for (file in files) {
                if (file.isFolder) continue
                val entry = ZipEntry(file.path)
                zos.putNextEntry(entry)
                zos.write(file.content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    fun extractZipArchive(zipBytes: ByteArray): List<ProjectFile> {
        val result = mutableListOf<ProjectFile>()
        val bais = ByteArrayInputStream(zipBytes)
        ZipInputStream(bais).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                val entryName = entry.name
                if (!entry.isDirectory && !entryName.startsWith("__MACOSX") && !entryName.startsWith(".")) {
                    val baos = ByteArrayOutputStream()
                    val buffer = ByteArray(1024)
                    var count: Int
                    while (zis.read(buffer).also { count = it } != -1) {
                        baos.write(buffer, 0, count)
                    }
                    val content = baos.toString(Charsets.UTF_8.name())
                    val fileName = if (entryName.contains("/")) entryName.substringAfterLast("/") else entryName
                    result.add(
                        ProjectFile(
                            name = fileName,
                            path = entryName,
                            content = content,
                            isFolder = false
                        )
                    )
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return result
    }
}
