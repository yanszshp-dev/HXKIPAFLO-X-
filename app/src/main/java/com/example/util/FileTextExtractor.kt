package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.Inflater
import java.util.zip.ZipInputStream

data class ExtractedFileResult(
    val fileName: String,
    val extractedText: String
)

object FileTextExtractor {

    fun getFileName(context: Context, uri: Uri): String {
        var name = "lampiran"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                name = cursor.getString(idx) ?: "lampiran"
            }
        }
        return name.lowercase()
    }

    suspend fun extractDocumentText(context: Context, uri: Uri): ExtractedFileResult =
        withContext(Dispatchers.IO) {
            val fileName = getFileName(context, uri)
            val ext = fileName.substringAfterLast('.', "")
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    when (ext) {
                        "txt", "md", "csv", "json", "log" -> stream.bufferedReader().readText()
                        "docx" -> extractDocx(stream)
                        "pdf" -> extractPdfText(stream)
                        else -> stream.bufferedReader().readText()
                    }
                }.orEmpty()
            }.getOrElse { err ->
                "gagal membaca file $fileName: ${err.localizedMessage ?: "error"}"
            }
            val trimmed = text.trim().take(12_000)
            ExtractedFileResult(
                fileName = fileName,
                extractedText = if (trimmed.isBlank()) {
                    "file $fileName tidak berisi teks terbaca."
                } else {
                    trimmed
                }
            )
        }

    private fun extractDocx(inputStream: InputStream): String {
        val sb = StringBuilder()
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    val xmlBytes = zip.readBytes()
                    val parser = XmlPullParserFactory.newInstance().newPullParser()
                    parser.setInput(xmlBytes.inputStream(), "UTF-8")
                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        if (event == XmlPullParser.START_TAG && parser.name == "t") {
                            sb.append(parser.nextText())
                        } else if (event == XmlPullParser.END_TAG && parser.name == "p") {
                            sb.append('\n')
                        }
                        event = parser.next()
                    }
                    break
                }
                entry = zip.nextEntry
            }
        }
        return sb.toString()
    }

    private fun extractPdfText(inputStream: InputStream): String {
        val bytes = inputStream.readBytes()
        val raw = String(bytes, Charsets.ISO_8859_1)
        val extracted = StringBuilder()

        // 1. Scan uncompressed text operators directly
        extractPdfOperators(raw, extracted)

        // 2. Scan FlateDecode streams
        val streamRegex = Regex("stream\\r?\\n(.*?)\\r?\\nendstream", RegexOption.DOT_MATCHES_ALL)
        for (match in streamRegex.findAll(raw)) {
            val chunk = match.groupValues[1].toByteArray(Charsets.ISO_8859_1)
            val inflated = tryInflate(chunk)
            if (inflated != null) {
                extractPdfOperators(inflated, extracted)
            }
        }

        val result = extracted.toString().replace(Regex("\\s+"), " ").trim()
        return if (result.isNotBlank()) result else {
            "dokumen pdf terdeteksi (${bytes.size / 1024} kb), tidak ada teks polos terbaca (kemungkinan scan gambar)."
        }
    }

    private fun tryInflate(data: ByteArray): String? {
        return runCatching {
            val inflater = Inflater()
            inflater.setInput(data)
            val buffer = ByteArray(4096)
            val out = ByteArrayOutputStream()
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0) break
                out.write(buffer, 0, count)
            }
            inflater.end()
            out.toString(Charsets.UTF_8.name())
        }.getOrNull()
    }

    private fun extractPdfOperators(content: String, out: StringBuilder) {
        val tjRegex = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)\\s*Tj")
        for (m in tjRegex.findAll(content)) {
            out.append(unescapePdfString(m.groupValues[1])).append(' ')
        }
        val tjArrayRegex = Regex("\\[(.*?)\\]\\s*TJ", RegexOption.DOT_MATCHES_ALL)
        val innerLiteral = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)")
        for (arr in tjArrayRegex.findAll(content)) {
            for (lit in innerLiteral.findAll(arr.groupValues[1])) {
                out.append(unescapePdfString(lit.groupValues[1]))
            }
            out.append(' ')
        }
    }

    private fun unescapePdfString(s: String): String {
        return s.replace("\\n", "\n")
            .replace("\\r", "")
            .replace("\\t", " ")
            .replace("\\(", "(")
            .replace("\\)", ")")
            .replace("\\\\", "\\")
    }

    suspend fun encodeImageToBase64(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bitmap = BitmapFactory.decodeStream(stream) ?: return@use null
                    encodeBitmapToBase64(bitmap)
                }
            }.getOrNull()
        }

    fun encodeBitmapToBase64(bitmap: Bitmap): String {
        val maxDim = 1024
        val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
        val scaled = if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else bitmap
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
