package it.italiatv.app

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object EpgParser {
    private val format = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
    }

    fun parse(xml: String): EpgGuide {
        val programmes = mutableMapOf<String, MutableList<EpgEvent>>()
        try {
            val parser = Xml.newPullParser()
            parser.setInput(xml.byteInputStream(), null)
            var channelId: String? = null
            var start: Long = 0
            var stop: Long = 0
            var title: String? = null
            var inTitle = false

            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                when (parser.eventType) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name.lowercase(Locale.US)) {
                            "programme" -> {
                                channelId = parser.getAttributeValue(null, "channel")
                                start = parseXmlTvTime(parser.getAttributeValue(null, "start"))
                                stop = parseXmlTvTime(parser.getAttributeValue(null, "stop"))
                                title = null
                            }
                            "title" -> inTitle = true
                        }
                    }
                    XmlPullParser.TEXT -> if (inTitle) {
                        title = parser.text?.trim()?.takeIf { it.isNotEmpty() } ?: title
                    }
                    XmlPullParser.END_TAG -> when (parser.name.lowercase(Locale.US)) {
                        "title" -> inTitle = false
                        "programme" -> {
                            val id = channelId
                            val eventTitle = title
                            if (!id.isNullOrBlank() && !eventTitle.isNullOrBlank()) {
                                programmes.getOrPut(id) { mutableListOf() }
                                    .add(EpgEvent(eventTitle, start, stop))
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            return EpgGuide(emptyMap())
        }
        return EpgGuide(programmes)
    }

    private fun parseXmlTvTime(value: String?): Long {
        if (value.isNullOrBlank()) return 0
        return try {
            val normalized = value.replace(Regex("""([+-]\d{2})(\d{2})$"""), " $1$2")
            format.get()?.parse(normalized)?.time ?: 0
        } catch (_: Exception) {
            0
        }
    }
}
