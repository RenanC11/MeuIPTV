package com.exemplo.meuiptv

data class Channel(
    val name: String,
    val url: String,
    val group: String,
    val logo: String?,
    val userAgent: String?,
    val referer: String?,
)

/** Lê listas M3U / M3U8 no formato IPTV (#EXTINF com tvg-logo, group-title etc.). */
object M3uParser {
    private val attrRegex = Regex("""([\w-]+)\s*=\s*"([^"]*)"""")

    fun parse(text: String): List<Channel> {
        val out = mutableListOf<Channel>()
        var name: String? = null
        var group = ""
        var extGrp: String? = null
        var logo: String? = null
        var ua: String? = null
        var ref: String? = null

        fun reset() {
            name = null; group = ""; extGrp = null; logo = null; ua = null; ref = null
        }

        text.lineSequence().forEach { raw ->
            val line = raw.trim().removePrefix("﻿")
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val comma = nameComma(line)
                    val head = if (comma >= 0) line.substring(0, comma) else line
                    name = if (comma >= 0) line.substring(comma + 1).trim() else ""
                    val attrs = attrRegex.findAll(head)
                        .associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                    group = attrs["group-title"].orEmpty()
                    logo = attrs["tvg-logo"]?.takeIf { it.isNotBlank() }
                    ua = attrs["user-agent"] ?: attrs["http-user-agent"]
                    ref = attrs["http-referrer"] ?: attrs["http-referer"] ?: attrs["referer"]
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) ->
                    extGrp = line.substringAfter(':').trim()
                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substringAfter(':')
                    val key = opt.substringBefore('=').trim().lowercase()
                    val value = opt.substringAfter('=', "").trim()
                    when (key) {
                        "http-user-agent" -> ua = value
                        "http-referrer", "http-referer" -> ref = value
                    }
                }
                line.startsWith("#") -> Unit
                else -> {
                    val finalName = name?.takeIf { it.isNotBlank() } ?: line.substringAfterLast('/')
                    val finalGroup = group.ifBlank { extGrp.orEmpty() }.ifBlank { "Sem grupo" }
                    out += Channel(finalName, line, finalGroup, logo, ua, ref)
                    reset()
                }
            }
        }
        return out
    }

    /** Vírgula que separa atributos do nome (ignora vírgulas dentro de aspas). */
    private fun nameComma(line: String): Int {
        var inQuotes = false
        for (i in line.indices) {
            when (line[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) return i
            }
        }
        return -1
    }
}
