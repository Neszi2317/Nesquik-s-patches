// SPDX-License-Identifier: MPL-2.0
package fr.nesquik.patches.sbrowser

import java.io.*
import java.net.IDN
import java.net.InetAddress
import java.net.URI
import java.util.Locale
import java.nio.charset.CharacterCodingException
import fr.nesquik.sbrowser.blocker.IndexBuilder

private val subreddit = Regex("/r/[a-z0-9_]{1,64}")

// GURL serializes IPv6 using the first longest zero run and lowercase hexadecimal.
private fun ipv6Host(literal: String): String {
    require('%' !in literal) { "Zone IPv6 non prise en charge" }
    val raw = InetAddress.getByName(literal).address // bracketed numeric literal only
    val bytes = if (raw.size == 4) ByteArray(10) + byteArrayOf(-1, -1) + raw else raw
    val groups = bytes.asList().chunked(2).map { ((it[0].toInt() and 255) shl 8) or (it[1].toInt() and 255) }
    var bestStart = 0
    var bestLength = 1
    var run = 0
    groups.forEachIndexed { i, value ->
        run = if (value == 0) run + 1 else 0
        if (run > bestLength) { bestStart = i - run + 1; bestLength = run }
    }
    fun List<Int>.hex() = joinToString(":") { it.toString(16) }
    if (bestLength == 1) return "[${groups.hex()}]"
    return "[${groups.take(bestStart).hex()}::${groups.drop(bestStart + bestLength).hex()}]"
}

internal object DomainRules {
    private const val LIMIT = 32L * 1024 * 1024
    private val scheme = Regex("^https?://", RegexOption.IGNORE_CASE)

    private fun add(token: String, builder: IndexBuilder) {
        var value = token.replaceFirst(scheme, "")
        if (value.startsWith("/r/", true)) value = "reddit.com$value"
        val slash = value.indexOf('/')
        val prefix = if (slash < 0) value else value.substring(0, slash)
        var host = prefix.lowercase(Locale.ROOT).removePrefix("www.").removePrefix("*.").removeSuffix(".")
        require(host.isNotEmpty() && '@' !in host)
        if (host.any { it.code > 127 }) host = IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).lowercase(Locale.ROOT)
        val parsed = URI("http://$host/").parseServerAuthority()
        require(parsed.rawAuthority == host && parsed.host == host && parsed.port == -1)
        if (host.startsWith("[")) host = ipv6Host(host)
        var path = if (slash < 0) "" else value.substring(slash).removeSuffix("/")
        if (host.endsWith(".reddit.com") && subreddit.matches(path.lowercase(Locale.ROOT))) host = "reddit.com"
        if (path.any { it.code > 127 }) path = URI("http://local$path").toASCIIString().removePrefix("http://local")
        builder.add(host,path)
    }

    fun compile(manual: List<String>, file: File?, exact: Boolean, output: File): Int {
        val builder = IndexBuilder(exact)
        fun parse(reader: Reader, source: String) {
            val word = StringBuilder()
            var line = 1
            var comment = false
            var first = true
            var cr = false
            fun flush() {
                if (word.isEmpty()) return
                try {
                    add(word.toString(),builder)
                } catch (e: Exception) {
                    val reason = e.message?.takeIf { it.startsWith("Maximum ") || it.startsWith("Trop de ") || it.startsWith("Index supérieur") }
                    throw IllegalArgumentException("$source ligne $line — " + (reason ?: "domaine, port ou chemin invalide"))
                }
                word.setLength(0)
            }
            val buffer = CharArray(16384)
            while (true) {
                val n = reader.read(buffer)
                if (n < 0) break
                for (i in 0 until n) {
                    val c = buffer[i]
                    if (first) {
                        first = false
                        if (c == '\uFEFF') continue
                    }
                    if (c == '\n' || c == '\r') {
                        flush()
                        if (c != '\n' || !cr) line++
                        comment = false
                    } else if (!comment) {
                        when {
                            c.isWhitespace() -> flush()
                            c == '#' && word.isEmpty() -> comment = true
                            else -> {
                                require(c.code >= 33 && c.code != 127 && c !in "\"'\\`") { "$source ligne $line — caractère invalide" }
                                require(word.length < 65536) { "$source ligne $line — règle supérieure à 65 536 caractères" }
                                word.append(c)
                            }
                        }
                    }
                    cr = c == '\r'
                }
            }
            flush()
        }

        manual.forEachIndexed { i, s -> parse(s.reader(), "Saisie ${i+1}") }
        if (file != null) {
            require(file.isFile && file.canRead()) { "TXT absent ou illisible" }
            require(file.length() <= LIMIT) { "TXT supérieur à 32 Mio" }
            val input = object : FilterInputStream(file.inputStream()) {
                var bytes = 0L
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    val n = super.read(b,off,len)
                    if (n > 0) bytes += n
                    require(bytes <= LIMIT) { "TXT supérieur à 32 Mio" }
                    return n
                }
            }
            try {
                InputStreamReader(input, Charsets.UTF_8.newDecoder()).use { parse(it, "TXT") }
            } catch (_: CharacterCodingException) {
                throw IllegalArgumentException("TXT invalide — encodage UTF-8 requis")
            }
        }
        return builder.write(output)
    }
}
