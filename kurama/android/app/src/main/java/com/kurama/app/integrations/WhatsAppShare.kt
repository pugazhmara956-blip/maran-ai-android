package com.kurama.app.integrations

import android.content.Intent

/**
 * Builds a WhatsApp share intent with an approved draft.
 * The user taps send inside WhatsApp. KURAMA never sends on its own.
 * Not wired into a screen yet.
 */
object WhatsAppShare {
    private const val WHATSAPP_PACKAGE = "com.whatsapp"

    fun composerIntent(approvedDraft: String): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage(WHATSAPP_PACKAGE)
            putExtra(Intent.EXTRA_TEXT, approvedDraft)
        }
}
