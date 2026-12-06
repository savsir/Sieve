package com.savsir.sieve.core.model

enum class DecisionKind {
    PRIORITIZED, BLOCKED, STACKED, THROTTLED, DIGESTED, PASSED
}

sealed interface Decision {
    val kind: DecisionKind
    val matchedRuleIds: List<Long>

    data class Prioritize(
        val level: Level,
        override val matchedRuleIds: List<Long>,
        val reasonRuleName: String,
        /** Preset id of that rule, to show its name in the app language. */
        val reasonPresetId: String? = null,
    ) : Decision {
        override val kind: DecisionKind get() = DecisionKind.PRIORITIZED
    }

    data class Block(override val matchedRuleIds: List<Long>) : Decision {
        override val kind: DecisionKind get() = DecisionKind.BLOCKED
    }

    data class Stack(override val matchedRuleIds: List<Long>) : Decision {
        override val kind: DecisionKind get() = DecisionKind.STACKED
    }

    data class Throttle(override val matchedRuleIds: List<Long>) : Decision {
        override val kind: DecisionKind get() = DecisionKind.THROTTLED
    }

    data class Digest(override val matchedRuleIds: List<Long>) : Decision {
        override val kind: DecisionKind get() = DecisionKind.DIGESTED
    }

    data class Pass(override val matchedRuleIds: List<Long>) : Decision {
        override val kind: DecisionKind get() = DecisionKind.PASSED
    }
}
