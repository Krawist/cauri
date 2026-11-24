package com.cauri.core.parsing

/**
 * The key of an account number as a message masks it: its first three and last two digits (« 912…83 »). The banks
 * and the operators mask it each their own way (« 912XXXXXXX83 » in a UBA SMS, « 912--483 » in an Orange Money
 * one), but each keeps these digits. `null` when [masked] does not start with three digits and end with two.
 */
internal fun accountKey(masked: String): String? {
    val start = masked.take(KEPT_START).takeIf { it.length == KEPT_START && it.all(Char::isDigit) }
    val end = masked.takeLastWhile(Char::isDigit).takeLast(KEPT_END).takeIf { it.length == KEPT_END }
    return if (start != null && end != null && masked.length > KEPT_START + KEPT_END) "$start…$end" else null
}

/** The key ([accountKey]) of the first masked account number written in [text]; `null` when it names none. */
internal fun accountKeyIn(text: String): String? = MASKED.find(text)?.value?.let(::accountKey)

private const val KEPT_START = 3
private const val KEPT_END = 2

// Three digits, the hidden ones (« X » or « - »), then two or three digits.
private val MASKED = Regex("\\d{3}[X\\-]+\\d{2,3}\\b", RegexOption.IGNORE_CASE)
