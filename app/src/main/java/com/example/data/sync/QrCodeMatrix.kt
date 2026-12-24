package com.example.data.sync

/**
 * Compact pure-Kotlin ISO/IEC 18004 QR Code (Byte mode, ECC Level L, Versions 1..10) matrix encoder
 * for rendering scannable pairing links directly on Jetpack Compose Canvas with zero external SDKs.
 */
object QrCodeMatrix {

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val numBlocks: Int,
        val alignmentCenters: IntArray,
    )

    // ECC Level L specs (supports up to 271 UTF-8 bytes in Version 10)
    private val SPECS = listOf(
        VersionSpec(1, 21, 19, 7, 1, intArrayOf()),
        VersionSpec(2, 25, 34, 10, 1, intArrayOf(6, 18)),
        VersionSpec(3, 29, 55, 15, 1, intArrayOf(6, 22)),
        VersionSpec(4, 33, 80, 20, 1, intArrayOf(6, 26)),
        VersionSpec(5, 37, 108, 26, 1, intArrayOf(6, 30)),
        VersionSpec(6, 41, 136, 18, 2, intArrayOf(6, 34)),
        VersionSpec(7, 45, 156, 20, 2, intArrayOf(6, 22, 38)),
        VersionSpec(8, 49, 194, 24, 2, intArrayOf(6, 24, 42)),
        VersionSpec(9, 53, 232, 30, 2, intArrayOf(6, 26, 46)),
        VersionSpec(10, 57, 274, 18, 4, intArrayOf(6, 28, 50)),
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    fun encode(text: String): Array<BooleanArray> {
        val rawBytes = text.toByteArray(Charsets.UTF_8)
        val spec = SPECS.firstOrNull { spec ->
            val countBits = if (spec.version < 10) 8 else 16
            val maxBytes = (spec.dataCodewords * 8 - 4 - countBits) / 8
            rawBytes.size <= maxBytes
        } ?: SPECS.last()

        val countBits = if (spec.version < 10) 8 else 16
        val maxBytes = (spec.dataCodewords * 8 - 4 - countBits) / 8
        val payload = if (rawBytes.size <= maxBytes) rawBytes else rawBytes.copyOf(maxBytes)

        val bits = ArrayList<Boolean>(spec.dataCodewords * 8)
        // Mode indicator: Byte mode (0100)
        appendBits(bits, 0b0100, 4)
        appendBits(bits, payload.size, countBits)
        for (b in payload) {
            appendBits(bits, b.toInt() and 0xFF, 8)
        }

        val totalDataBits = spec.dataCodewords * 8
        val terminator = minOf(4, totalDataBits - bits.size)
        repeat(terminator) { bits.add(false) }
        while (bits.size % 8 != 0) bits.add(false)

        val dataBytes = ByteArray(spec.dataCodewords)
        var byteIdx = 0
        for (i in 0 until bits.size step 8) {
            var v = 0
            for (b in 0 until 8) {
                v = (v shl 1) or if (bits[i + b]) 1 else 0
            }
            dataBytes[byteIdx++] = v.toByte()
        }
        var padToggle = true
        while (byteIdx < spec.dataCodewords) {
            dataBytes[byteIdx++] = if (padToggle) 0xEC.toByte() else 0x11.toByte()
            padToggle = !padToggle
        }

        val allCodewords = interleaveWithEcc(dataBytes, spec)
        val size = spec.size
        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        placeFinder(modules, isFunction, 0, 0)
        placeFinder(modules, isFunction, size - 7, 0)
        placeFinder(modules, isFunction, 0, size - 7)
        placeTiming(modules, isFunction)
        placeAlignments(modules, isFunction, spec.alignmentCenters)
        reserveFormatAndVersion(modules, isFunction, spec.version)

        // Place data bits (mask 0: (r + c) % 2 == 0)
        val maskId = 0
        var bitIndex = 0
        val totalBits = allCodewords.size * 8
        var col = size - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col-- // Skip vertical timing column
            for (step in 0 until size) {
                val row = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val c = col - dx
                    if (!isFunction[row][c]) {
                        val bit = if (bitIndex < totalBits) {
                            ((allCodewords[bitIndex ushr 3].toInt() ushr (7 - (bitIndex and 7))) and 1) != 0
                        } else {
                            false
                        }
                        bitIndex++
                        val masked = if ((row + c) % 2 == 0) !bit else bit
                        modules[row][c] = masked
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        writeFormatInfo(modules, maskId)
        if (spec.version >= 7) {
            writeVersionInfo(modules, spec.version)
        }
        return modules
    }

    private fun appendBits(out: MutableList<Boolean>, value: Int, bitCount: Int) {
        for (i in bitCount - 1 downTo 0) {
            out.add(((value ushr i) and 1) != 0)
        }
    }

    private fun interleaveWithEcc(data: ByteArray, spec: VersionSpec): ByteArray {
        val numBlocks = spec.numBlocks
        val shortBlockLen = data.size / numBlocks
        val numLongBlocks = data.size % numBlocks
        val dataBlocks = ArrayList<ByteArray>(numBlocks)
        val ecBlocks = ArrayList<ByteArray>(numBlocks)
        val gen = rsGenerator(spec.ecCodewordsPerBlock)

        var offset = 0
        for (i in 0 until numBlocks) {
            val len = shortBlockLen + if (i >= numBlocks - numLongBlocks) 1 else 0
            val block = data.copyOfRange(offset, offset + len)
            offset += len
            dataBlocks.add(block)
            ecBlocks.add(rsRemainder(block, gen))
        }

        val maxDataLen = dataBlocks.maxOf { it.size }
        val result = ByteArray(data.size + numBlocks * spec.ecCodewordsPerBlock)
        var pos = 0
        for (i in 0 until maxDataLen) {
            for (b in dataBlocks) {
                if (i < b.size) result[pos++] = b[i]
            }
        }
        for (i in 0 until spec.ecCodewordsPerBlock) {
            for (ec in ecBlocks) {
                result[pos++] = ec[i]
            }
        }
        return result
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsGenerator(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun rsRemainder(data: ByteArray, generator: IntArray): ByteArray {
        val ecLen = generator.size - 1
        val rem = IntArray(ecLen)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecLen - 1)
            rem[ecLen - 1] = 0
            for (j in 0 until ecLen) {
                rem[j] = rem[j] xor gfMul(generator[j + 1], factor)
            }
        }
        return ByteArray(ecLen) { rem[it].toByte() }
    }

    private fun placeFinder(m: Array<BooleanArray>, f: Array<BooleanArray>, top: Int, left: Int) {
        val size = m.size
        for (dy in -1..7) {
            for (dx in -1..7) {
                val r = top + dy
                val c = left + dx
                if (r in 0 until size && c in 0 until size) {
                    val dark = dy in 0..6 && dx in 0..6 &&
                        (dy == 0 || dy == 6 || dx == 0 || dx == 6 || (dy in 2..4 && dx in 2..4))
                    m[r][c] = dark
                    f[r][c] = true
                }
            }
        }
    }

    private fun placeTiming(m: Array<BooleanArray>, f: Array<BooleanArray>) {
        val size = m.size
        for (i in 8 until size - 8) {
            val dark = (i % 2 == 0)
            m[6][i] = dark
            f[6][i] = true
            m[i][6] = dark
            f[i][6] = true
        }
    }

    private fun placeAlignments(m: Array<BooleanArray>, f: Array<BooleanArray>, centers: IntArray) {
        if (centers.isEmpty()) return
        for (cy in centers) {
            for (cx in centers) {
                if (f[cy][cx]) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dark = maxOf(kotlin.math.abs(dy), kotlin.math.abs(dx)) != 1
                        m[cy + dy][cx + dx] = dark
                        f[cy + dy][cx + dx] = true
                    }
                }
            }
        }
    }

    private fun reserveFormatAndVersion(m: Array<BooleanArray>, f: Array<BooleanArray>, version: Int) {
        val size = m.size
        for (i in 0..8) {
            if (i != 6) {
                f[8][i] = true
                f[i][8] = true
            }
        }
        for (i in size - 8 until size) {
            f[8][i] = true
            f[i][8] = true
        }
        // Dark module
        m[size - 8][8] = true
        f[size - 8][8] = true

        if (version >= 7) {
            for (i in 0 until 6) {
                for (j in 0 until 3) {
                    f[i][size - 11 + j] = true
                    f[size - 11 + j][i] = true
                }
            }
        }
    }

    private fun writeFormatInfo(m: Array<BooleanArray>, maskId: Int) {
        // ECC Level L = 01, format bits = (01 << 3) | maskId
        val data = (0b01 shl 3) or (maskId and 7)
        var rem = data
        repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
        val bits = ((data shl 10) or rem) xor 0x5412

        val size = m.size
        for (i in 0..5) m[8][i] = ((bits ushr (14 - i)) and 1) != 0
        m[8][7] = ((bits ushr 8) and 1) != 0
        m[8][8] = ((bits ushr 7) and 1) != 0
        m[7][8] = ((bits ushr 6) and 1) != 0
        for (i in 9..14) m[14 - i][8] = ((bits ushr (14 - i)) and 1) != 0

        for (i in 0..7) m[size - 1 - i][8] = ((bits ushr (14 - i)) and 1) != 0
        for (i in 8..14) m[8][size - 15 + i] = ((bits ushr (14 - i)) and 1) != 0
    }

    private fun writeVersionInfo(m: Array<BooleanArray>, version: Int) {
        var rem = version
        repeat(12) { rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25) }
        val bits = (version shl 12) or rem
        val size = m.size
        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) != 0
            val a = size - 11 + (i % 3)
            val b = i / 3
            m[a][b] = dark
            m[b][a] = dark
        }
    }
}
