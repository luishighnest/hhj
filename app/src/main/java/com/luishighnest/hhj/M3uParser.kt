package com.luishighnest.hhj

object M3uParser {
    fun parse(text: String): List<Channel> {
        val channels = mutableListOf<Channel>()
        var name: String? = null
        var licenseUrl: String? = null
        var kid: String? = null
        var key: String? = null
        val headers = mutableMapOf<String, String>()

        text.lines().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEach

            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                name = line.substringAfter(",", "").trim().ifEmpty { "Channel" }
                extractAttributes(line).forEach { (attribute, value) ->
                    when (attribute.lowercase()) {
                        "title" -> name = value
                        "tvg-name" -> if (name == "Channel") name = value
                        "license-url", "license-uri", "key-uri" -> licenseUrl = value
                        "kid", "keyid" -> kid = value
                        "key", "clearkey" -> key = extractClearKey(value).second
                        "user-agent" -> headers["User-Agent"] = value
                        "referer", "http-referrer" -> headers["Referer"] = value
                    }
                }
                return@forEach
            }

            if (line.startsWith("#KODIPROP:", ignoreCase = true)) {
                val property = line.substringAfter(":", "").trim()
                val propertyName = property.substringBefore("=").trim().lowercase()
                val propertyValue = property.substringAfter("=", "").trim().trim('"')
                when (propertyName) {
                    "inputstream.adaptive.license_type" -> if (propertyValue.equals("clearkey", true)) {
                        // ClearKey is applied below when the key data is present.
                    }
                    "inputstream.adaptive.license_key" -> {
                        val value = propertyValue
                        if (value.contains("|")) {
                            licenseUrl = value.substringBefore("|").takeIf { it.startsWith("http") }
                            val pair = value.substringAfter("|")
                            kid = pair.substringBefore(":").takeIf { it.isNotBlank() } ?: kid
                            key = pair.substringAfter(":", "").takeIf { it.isNotBlank() } ?: key
                        } else {
                            val pair = extractClearKey(value)
                            if (pair.first != null || pair.second != null) {
                                kid = pair.first ?: kid
                                key = pair.second ?: key
                            } else {
                                licenseUrl = value
                            }
                        }
                    }
                }
                return@forEach
            }

            if (line.startsWith("#EXTVLCOPT:", ignoreCase = true)) {
                val option = line.substringAfter(":", "").trim()
                val namePart = option.substringBefore("=").trim().lowercase()
                val value = option.substringAfter("=", "").trim().trim('"')
                when (namePart) {
                    "http-user-agent", "user-agent" -> headers["User-Agent"] = value
                    "http-referrer", "http-origin", "referer" -> headers["Referer"] = value
                    "license-url", "license-uri" -> licenseUrl = value
                }
                return@forEach
            }

            if (line.startsWith("#EXT-X-KEY:", ignoreCase = true)) {
                val attributes = extractAttributes(line.substringAfter(":", ""))
                val uri = attributes["uri"]
                val keyId = attributes["keyid"]
                if (uri != null) {
                    val pair = extractClearKey(uri)
                    if (pair.first != null && pair.second != null) {
                        kid = pair.first
                        key = pair.second
                    } else {
                        licenseUrl = uri
                    }
                }
                if (keyId != null) kid = keyId
                return@forEach
            }

            if (!line.startsWith("#")) {
                channels += Channel(
                    name = name ?: "Channel",
                    url = line,
                    licenseUrl = licenseUrl,
                    kid = normalizeHexOrBase64(kid),
                    key = normalizeHexOrBase64(key),
                    headers = headers.toMap()
                )
                name = null
                licenseUrl = null
                kid = null
                key = null
                headers.clear()
            }
        }
        return channels
    }

    private fun extractAttributes(text: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val regex = Regex("""([\w-]+)\s*=\s*"([^"]*)"|([\w-]+)\s*=\s*([^,\s]+)""")
        regex.findAll(text).forEach { match ->
            val name = (match.groups[1]?.value ?: match.groups[3]?.value)?.lowercase() ?: ""
            val value = match.groups[2]?.value ?: match.groups[4]?.value ?: ""
            if (name.isNotEmpty()) result[name] = value
        }
        return result
    }

    private fun extractClearKey(value: String): Pair<String?, String?> {
        val trimmed = value.trim().removePrefix("clearkey:")
        val pairSeparator = if (trimmed.contains(":")) ":" else if (trimmed.contains("|")) "|" else null
        if (pairSeparator == null) return null to null
        val first = trimmed.substringBefore(pairSeparator).trim().removePrefix("\"").removeSuffix("\"")
        val second = trimmed.substringAfter(pairSeparator).trim().removePrefix("\"").removeSuffix("\"")
        return first.takeIf { it.isNotBlank() } to second.takeIf { it.isNotBlank() }
    }

    private fun normalizeHexOrBase64(value: String?): String? {
        val trimmed = value?.trim()?.removePrefix("\"")?.removeSuffix("\"") ?: return null
        if (trimmed.startsWith("0x", ignoreCase = true)) return trimmed.substring(2)
        if (trimmed.matches(Regex("^[0-9A-Fa-f]{32}$"))) return trimmed
        return trimmed
    }
}
