package fr.nesquik.discord

import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

/** Relocate Metro's define function. Bettercord owns the separate global entry. */
internal object Metro {
    private data class Target(val defineId: Int, val stringTableSize: Long, val stringTableDigest: String,
                              val nameId: Int, val bodyDigest: String, val resource: String)
    private val targets = mapOf(
        147102 to Target(20954, 8358400, "78c1298e6bd5d47595c7b201e454852a5fa822bf43deff2ad170f3b77c508c8f",
            795, "82c6ebb77cae20666756b8eae69a37de28ad70df3c5c060c547fe1dac7e63dae", "define.bin"),
        143927 to Target(20564, 6451310, "720a1417315f80c6bbcc6f9c8a55c8c746ac9d51102488c1e38f72aa3415a412",
            780, "e14fa7c7a008450deb406f4ca5101f51bd5ddbd17c84a3de4b6ff8156760cea3", "define-357017.bin"),
    )
    private fun digest(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun install(file: File) {
        val temp = File.createTempFile("hide-users-", ".hbc", file.parentFile)
        try {
            file.copyTo(temp, overwrite = true)
            RandomAccessFile(temp, "rw").use { h ->
                fun get(offset: Long): Int { h.seek(offset); return Integer.reverseBytes(h.readInt()) }
                fun put(offset: Long, value: Int) { h.seek(offset); h.writeInt(Integer.reverseBytes(value)) }
                fun bytes(offset: Long, size: Int) = ByteArray(size).also { h.seek(offset); h.readFully(it) }

                require(get(8) == 98 && get(32).toLong() == h.length()) { "Unsupported Discord Hermes bundle" }
                val target = targets[get(40)] ?: error("Unsupported Discord Hermes function table")
                val prefix = Metro::class.java.getResourceAsStream("/nesquik/discord/${target.resource}")?.use { it.readBytes() }
                    ?: error("Local Hide Users runtime is missing")
                val table = 128L + 12L * get(40) + 4L * (get(44) + get(48))
                val size = 4L * get(52) + 8L * get(56) + get(60)
                require(size == target.stringTableSize && digest(bytes(table, size.toInt())) == target.stringTableDigest) { "Unsupported Discord string table" }
                val row = 128L + 12L * target.defineId
                require(bytes(row + 11, 1)[0].toInt() and 32 != 0)
                val header = ((get(row + 4) ushr 14 and 255).toLong() shl 24) or (get(row) and 0x1ffffff).toLong()
                require(get(header + 4) == 4 && get(header + 12) == 98 && get(header + 16) == target.nameId &&
                    get(header + 24) == 1 && get(header + 28) == 16 && get(header + 32) == 2 &&
                    bytes(header + 36, 1)[0].toInt() == 6) { "Metro define ABI changed" }
                val body = bytes(get(header).toLong(), 98)
                require(digest(body) == target.bodyDigest) { "Metro define changed" }
                val start = h.length() - 20
                h.seek(start); h.write(prefix); h.write(body)
                put(header, start.toInt()); put(header + 12, prefix.size + body.size)
                h.seek(header + 32); h.writeByte(4)
                put(32, (h.length() + 20).toInt())
            }
            val hash = MessageDigest.getInstance("SHA-1")
            temp.inputStream().buffered().use { input ->
                val buffer = ByteArray(65536)
                while (true) { val n = input.read(buffer); if (n < 0) break; hash.update(buffer, 0, n) }
            }
            temp.appendBytes(hash.digest())
            check(temp.renameTo(file)) { "Could not commit Discord bundle" }
        } finally { temp.delete() }
    }
}
