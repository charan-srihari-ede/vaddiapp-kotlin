package com.example.util

import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText

/**
 * Automated Text Watcher to dynamically mask and format raw digits to the Indian numbering layout
 * as the user types in classical Android EditText, while allowing clean numerical value retrieval.
 */
class IndianCurrencyInputWatcher(private val editText: EditText) : TextWatcher {
    private var current = ""

    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

    override fun afterTextChanged(s: Editable?) {
        val input = s.toString()
        if (input != current) {
            editText.removeTextChangedListener(this)

            val cleanString = input.replace(",", "").replace(" ", "")
            if (cleanString.isNotEmpty()) {
                val formatted = IndianCurrencyFormatter.formatString(cleanString)
                current = formatted
                editText.setText(formatted)
                editText.setSelection(formatted.length)
            } else {
                current = ""
                editText.setText("")
            }

            editText.addTextChangedListener(this)
        }
    }

    companion object {
        /**
         * Cleans formatted Indian currency string to raw numeric Double
         */
        fun getCleanValue(formatted: String): Double {
            return IndianCurrencyFormatter.cleanToDouble(formatted)
        }

        /**
         * Dynamic formatting helper for Compose text fields to act as a text watcher.
         */
        fun formatComposeInput(input: String): String {
            return IndianCurrencyFormatter.formatString(input)
        }
    }
}
