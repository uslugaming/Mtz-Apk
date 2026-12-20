package com.example.data.mtz

import android.util.Xml
import com.example.domain.model.ConversionOptions
import com.example.domain.model.MtzMetadata
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.StringWriter
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

object MtzXmlHelper {

    private val UTF8_BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
    private val UTF16_LE_BOM = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
    private val UTF16_BE_BOM = byteArrayOf(0xFE.toByte(), 0xFF.toByte())

    fun hasBom(bytes: ByteArray): Boolean {
        return startsWith(bytes, UTF8_BOM) || startsWith(bytes, UTF16_LE_BOM) || startsWith(bytes, UTF16_BE_BOM)
    }

    private fun startsWith(data: ByteArray, prefix: ByteArray): Boolean {
        if (data.size < prefix.size) return false
        for (i in prefix.indices) {
            if (data[i] != prefix[i]) return false
        }
        return true
    }

    fun decodeCleanText(bytes: ByteArray): String {
        val decoded = when {
            startsWith(bytes, UTF8_BOM) -> String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
            startsWith(bytes, UTF16_LE_BOM) -> String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
            startsWith(bytes, UTF16_BE_BOM) -> String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
            else -> {
                val utf8 = String(bytes, StandardCharsets.UTF_8)
                if (utf8.contains('\uFFFD')) {
                    String(bytes, Charset.forName("ISO-8859-1"))
                } else {
                    utf8
                }
            }
        }
        return decoded
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .trimStart('\uFEFF', '\u200B')
    }

    fun sanitizeXml(rawBytes: ByteArray, ensureThemeValuesRoot: Boolean = false): Pair<ByteArray, List<String>> {
        val fixes = mutableListOf<String>()
        if (hasBom(rawBytes)) {
            fixes.add("BOM karakteri temizlendi")
        }
        var text = decodeCleanText(rawBytes)

        // Normalize stray unescaped ampersands (avoiding valid XML entities)
        val ampersandRegex = Regex("&(?!amp;|lt;|gt;|quot;|apos;|#\\d+;|#x[0-9a-fA-F]+;)")
        if (ampersandRegex.containsMatchIn(text)) {
            text = ampersandRegex.replace(text, "&amp;")
            fixes.add("Kaçışsız '&' karakterleri düzeltildi")
        }

        // Remove illegal XML 1.0 control characters
        val illegalCtrl = Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]")
        if (illegalCtrl.containsMatchIn(text)) {
            text = illegalCtrl.replace(text, "")
            fixes.add("Geçersiz kontrol karakterleri silindi")
        }

        val trimmed = text.trim()
        if (!trimmed.startsWith("<?xml")) {
            text = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n$trimmed"
            fixes.add("UTF-8 XML başlığı eklendi")
        } else {
            val normalizedDecl = text.replaceFirst(
                Regex("<\\?xml[^>]*\\?>"),
                "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
            )
            if (normalizedDecl != text) {
                text = normalizedDecl
                fixes.add("XML encoding UTF-8 olarak eşitlendi")
            }
        }

        // Strip legacy deprecated comment blocks or ensure root tag exists for theme_values.xml
        if (ensureThemeValuesRoot && !text.contains("MIUI_Theme_Values", ignoreCase = true)) {
            text = buildMinimalThemeValuesXml()
            fixes.add("Eksik MIUI_Theme_Values kök etiketi eklendi")
        }

        return text.toByteArray(StandardCharsets.UTF_8) to fixes
    }

    fun hasXmlFormattingIssues(rawBytes: ByteArray): Boolean {
        if (hasBom(rawBytes)) return true
        val text = decodeCleanText(rawBytes)
        if (!text.trimStart().startsWith("<?xml")) return true
        if (Regex("&(?!amp;|lt;|gt;|quot;|apos;|#\\d+;|#x[0-9a-fA-F]+;)").containsMatchIn(text)) return true
        if (Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]").containsMatchIn(text)) return true
        return false
    }

    fun parseDescriptionXml(rawBytes: ByteArray?, fallbackName: String): MtzMetadata {
        if (rawBytes == null || rawBytes.isEmpty()) {
            return defaultMetadata(fallbackName, "")
        }

        val cleanText = sanitizeXml(rawBytes).first.toString(StandardCharsets.UTF_8)
        var title = ""
        var author = ""
        var designer = ""
        var version = ""
        var uiVersion = ""
        var miuiAdapterVersion = ""
        var description = ""
        var screen = ""
        var platform = ""

        try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(ByteArrayInputStream(cleanText.toByteArray(StandardCharsets.UTF_8)), "UTF-8")

            var eventType = parser.eventType
            var currentTag = ""
            var currentLocale: String? = null

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name.lowercase()
                        currentLocale = parser.getAttributeValue(null, "locale")
                    }
                    XmlPullParser.TEXT -> {
                        val value = parser.text?.trim().orEmpty()
                        if (value.isNotEmpty()) {
                            when (currentTag) {
                                "title" -> if (title.isEmpty() || currentLocale?.startsWith("tr") == true) {
                                    title = value
                                }
                                "author" -> if (author.isEmpty()) author = value
                                "designer" -> if (designer.isEmpty()) designer = value
                                "version" -> if (version.isEmpty()) version = value
                                "uiversion" -> if (uiVersion.isEmpty()) uiVersion = value
                                "miuiadapterversion" -> if (miuiAdapterVersion.isEmpty()) miuiAdapterVersion = value
                                "description" -> if (description.isEmpty() || currentLocale?.startsWith("tr") == true) {
                                    description = value
                                }
                                "screen" -> if (screen.isEmpty()) screen = value
                                "platform" -> if (platform.isEmpty()) platform = value
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        currentTag = ""
                        currentLocale = null
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Exception) {
            // Fallback regex extraction if source XML is severely malformed
            title = extractTagFallback(cleanText, "title")
            author = extractTagFallback(cleanText, "author")
            designer = extractTagFallback(cleanText, "designer")
            version = extractTagFallback(cleanText, "version")
            uiVersion = extractTagFallback(cleanText, "uiVersion")
            miuiAdapterVersion = extractTagFallback(cleanText, "miuiAdapterVersion")
            description = extractTagFallback(cleanText, "description")
            screen = extractTagFallback(cleanText, "screen")
            platform = extractTagFallback(cleanText, "platform")
        }

        return MtzMetadata(
            title = title.ifBlank { fallbackName },
            author = author.ifBlank { "Bilinmiyor" },
            designer = designer.ifBlank { author.ifBlank { "Bilinmiyor" } },
            version = version.ifBlank { "1.0" },
            uiVersion = uiVersion,
            miuiAdapterVersion = miuiAdapterVersion,
            description = description,
            screen = screen,
            platform = platform,
            rawXml = cleanText
        )
    }

    private fun extractTagFallback(xml: String, tag: String): String {
        val regex = Regex("<$tag[^>]*>([^<]+)</$tag>", RegexOption.IGNORE_CASE)
        return regex.find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    private fun defaultMetadata(fallbackName: String, rawXml: String): MtzMetadata {
        return MtzMetadata(
            title = fallbackName,
            author = "MTZ Studio",
            designer = "MTZ Studio",
            version = "1.0",
            uiVersion = "",
            miuiAdapterVersion = "",
            description = "",
            screen = "",
            platform = "",
            rawXml = rawXml
        )
    }

    fun buildNormalizedDescriptionXml(
        original: MtzMetadata,
        options: ConversionOptions
    ): String {
        val writer = StringWriter()
        val serializer = Xml.newSerializer()
        serializer.setOutput(writer)
        serializer.startDocument("utf-8", true)
        serializer.setFeature("http://xmlpull.org/v1/doc/features.html#indent-output", true)

        val finalTitle = options.customTitle.trim().ifBlank { original.title.ifBlank { "Özel Tema" } }
        val finalAuthor = options.customAuthor.trim().ifBlank { original.author.ifBlank { "MTZ Studio" } }
        val finalDesigner = options.customDesigner.trim().ifBlank { original.designer.ifBlank { finalAuthor } }
        val finalVersion = options.customVersion.trim().ifBlank { original.version.ifBlank { "1.0" } }
        val finalDescription = original.description.trim().ifBlank {
            "MTZ Studio tarafından ${options.targetProfile.label} için optimize edildi."
        }
        val profile = options.targetProfile

        serializer.startTag(null, "theme")

        writeSimpleTag(serializer, "version", finalVersion)
        writeSimpleTag(serializer, "uiVersion", profile.uiVersion.toString())
        writeSimpleTag(serializer, "miuiAdapterVersion", profile.miuiAdapterVersion)
        writeSimpleTag(serializer, "platform", profile.platformCode.toString())
        writeSimpleTag(serializer, "screen", original.screen.ifBlank { "FHD+" })

        writeSimpleTag(serializer, "title", finalTitle)
        serializer.startTag(null, "titles")
        serializer.startTag(null, "title")
        serializer.attribute(null, "locale", "tr_TR")
        serializer.text(finalTitle)
        serializer.endTag(null, "title")
        serializer.startTag(null, "title")
        serializer.attribute(null, "locale", "en_US")
        serializer.text(finalTitle)
        serializer.endTag(null, "title")
        serializer.endTag(null, "titles")

        writeSimpleTag(serializer, "author", finalAuthor)
        serializer.startTag(null, "authors")
        serializer.startTag(null, "author")
        serializer.attribute(null, "locale", "tr_TR")
        serializer.text(finalAuthor)
        serializer.endTag(null, "author")
        serializer.endTag(null, "authors")

        writeSimpleTag(serializer, "designer", finalDesigner)
        serializer.startTag(null, "designers")
        serializer.startTag(null, "designer")
        serializer.attribute(null, "locale", "tr_TR")
        serializer.text(finalDesigner)
        serializer.endTag(null, "designer")
        serializer.endTag(null, "designers")

        writeSimpleTag(serializer, "description", finalDescription)
        serializer.startTag(null, "descriptions")
        serializer.startTag(null, "description")
        serializer.attribute(null, "locale", "tr_TR")
        serializer.text(finalDescription)
        serializer.endTag(null, "description")
        serializer.endTag(null, "descriptions")

        serializer.endTag(null, "theme")
        serializer.endDocument()
        return writer.toString()
    }

    private fun writeSimpleTag(serializer: org.xmlpull.v1.XmlSerializer, name: String, value: String) {
        serializer.startTag(null, name)
        serializer.text(value)
        serializer.endTag(null, name)
    }

    fun buildMinimalThemeValuesXml(): String {
        return """<?xml version="1.0" encoding="utf-8"?>
<MIUI_Theme_Values>
    <color name="mtz_studio_marker">#FFFF6B2B</color>
</MIUI_Theme_Values>
"""
    }
}
