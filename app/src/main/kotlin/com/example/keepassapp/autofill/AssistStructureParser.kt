package com.example.keepassapp.autofill

import android.app.assist.AssistStructure
import android.text.InputType
import android.view.View
import android.view.autofill.AutofillId

class AssistStructureParser(structure: AssistStructure) {

    var usernameId: AutofillId? = null
        private set
    var passwordId: AutofillId? = null
        private set
    var webDomain: String? = null
        private set

    init {
        for (i in 0 until structure.windowNodeCount) {
            parseNode(structure.getWindowNodeAt(i).rootViewNode)
        }
    }

    private fun parseNode(node: AssistStructure.ViewNode) {
        if (node.webDomain != null) webDomain = node.webDomain

        val hints = node.autofillHints
        if (!hints.isNullOrEmpty()) {
            when {
                hints.any { it == View.AUTOFILL_HINT_USERNAME || it == View.AUTOFILL_HINT_EMAIL_ADDRESS } ->
                    usernameId = node.autofillId

                hints.any { it == View.AUTOFILL_HINT_PASSWORD } ->
                    passwordId = node.autofillId
            }
        } else {
            val inputType = node.inputType
            when {
                isPasswordType(inputType) -> passwordId = node.autofillId
                isUsernameType(node) -> usernameId = node.autofillId
            }
        }

        for (i in 0 until node.childCount) {
            parseNode(node.getChildAt(i))
        }
    }

    fun hasLoginFields(): Boolean = usernameId != null || passwordId != null

    private fun isPasswordType(inputType: Int): Boolean =
        (inputType and InputType.TYPE_MASK_VARIATION) in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        )

    private fun isUsernameType(node: AssistStructure.ViewNode): Boolean {
        val hint = node.hint?.lowercase() ?: ""
        return hint.contains("user") || hint.contains("email") || hint.contains("login")
    }
}
