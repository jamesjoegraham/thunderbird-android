package com.fsck.k9.ui.compose

/**
 * Produces a short, placeholder reply suggestion for a received message.
 *
 * This is a local heuristic prototype on purpose: it does not send anything anywhere and does not
 * call a language model. It classifies the received mail coarsely and picks a neutral opening that
 * the user can accept, ignore, or edit. Swapping this class for an LLM call later only changes the
 * `suggestFor` implementation.
 */
class ReplySuggestionEngine {
    fun suggestFor(senderAddress: String, senderName: String?, bodyText: String): String? {
        if (isAutomatedSender(senderAddress)) return null
        val body = bodyText.lowercase()
        return when {
            containsAny(body, MEETING_HINTS) ->
                "Thanks for reaching out. I'm happy to set up a time — let me know what works for you."
            containsAny(body, QUESTION_HINTS) ->
                "Thanks for your email. I'll take a look and reply shortly."
            containsAny(body, INVOICE_HINTS) -> "Thanks — I've received this and will review it."
            else -> "Thanks for your email. I'll get back to you soon."
        }
    }

    private fun isAutomatedSender(senderAddress: String): Boolean {
        val address = senderAddress.lowercase()
        return containsAny(address, AUTOMATED_SENDER_HINTS)
    }

    private fun containsAny(text: String, needles: List<String>): Boolean = needles.any { it in text }

    companion object {
        private val AUTOMATED_SENDER_HINTS = listOf(
            "noreply",
            "no-reply",
            "do-not-reply",
            "donotreply",
            "notifications@",
            "alerts@",
            "mailer-daemon",
            "newsletter",
        )

        private val MEETING_HINTS = listOf(
            "meeting",
            "schedule a call",
            "invite",
            "availability",
            "calendar",
            "interview",
        )

        private val QUESTION_HINTS = listOf("?", "can you", "could you", "would you", "let me know if")

        private val INVOICE_HINTS = listOf("invoice", "receipt", "statement", "payment")
    }
}
