package com.hiago.forja.data

import java.nio.CharBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Conserta textos em português que chegaram "embaralhados": UTF-8 lido como GBK
 * (ex.: "Pêndulo" virando "P锚ndulo"). Se o texto não tiver esse problema, volta igual.
 */
object TextRepair {
    private val gbk: Charset? = runCatching { Charset.forName("GBK") }.getOrNull()

    private fun looksBroken(s: String) = s.any { it.code in 0x2E80..0x9FFF || it.code in 0xF900..0xFAFF }

    fun fix(s: String): String {
        val cs = gbk ?: return s
        if (!looksBroken(s)) return s
        return runCatching {
            val bytes = cs.newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .encode(CharBuffer.wrap(s))
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(bytes).toString()
        }.getOrDefault(s)
    }

}
