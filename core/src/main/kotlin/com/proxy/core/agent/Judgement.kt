package com.proxy.core.agent

import com.proxy.core.DtmfKey

enum class LineKind { MENU, HOLD, HUMAN, PRIVATE_DETAILS, ENDING }

sealed interface KeyOption {
    data class Press(val key: DtmfKey) : KeyOption
    data object Wait : KeyOption
    data object NoneFit : KeyOption
}

/**
 * What Proxy asks a judge about the latest line. [keys] is empty when no key was offered.
 * [holdMessage] is what the line said last while on hold. It helps to tell an advert from a person.
 */
data class Question(
    val id: Int,
    val goal: Goal,
    val lines: List<String>,
    val keys: Set<DtmfKey>,
    val holdMessage: String? = null,
)

/**
 * Probabilities from 0 to 1. [keys] says which option fits the request, and [personKeys] which one leads to a person.
 * Both are empty when the question offered no key. [personCostsMoney] is about the option for a person.
 */
data class Verdict(
    val kinds: Map<LineKind, Double>,
    val keys: Map<KeyOption, Double> = emptyMap(),
    val personKeys: Map<KeyOption, Double> = emptyMap(),
    val personCostsMoney: Double = 0.0,
) {
    val kind: LineKind get() = kinds.maxBy { it.value }.key
    val bestKey: Map.Entry<KeyOption, Double>? get() = keys.maxByOrNull { it.value }
    val bestPersonKey: Map.Entry<KeyOption, Double>? get() = personKeys.maxByOrNull { it.value }

    fun chanceOf(kind: LineKind): Double = kinds[kind] ?: 0.0
}
