package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast

object CopyHelper {
    fun copyText(context: Context, label: String, text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, clean))
        Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
    }
}
