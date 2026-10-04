package com.lcmm.sysbar.android.utils

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.snackbar.Snackbar
import com.lcmm.sysbar.android.R

class MessageUtils {
    companion object {
        private var currentSnackbar: Snackbar? = null

        fun show(view: View, context: Context, message: String, isError: Boolean = false, duration: Int = Snackbar.LENGTH_LONG) {
            // Dismiss any existing snackbar to allow the new one to show
            currentSnackbar?.dismiss()

            val snackbar = Snackbar.make(view, message, duration)
            currentSnackbar = snackbar

            // Set background color based on message type
            val colorResId = if (isError) R.color.error else R.color.success
            snackbar.setBackgroundTint(ContextCompat.getColor(context, colorResId))

            // Configure text appearance
            snackbar.view.findViewById<TextView>(com.google.android.material.R.id.snackbar_text)?.apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
            }

            // Adjust layout positioning for top/center alignment
            val snackbarView = snackbar.view
            (snackbarView.layoutParams as? FrameLayout.LayoutParams)?.apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                width = ViewGroup.LayoutParams.WRAP_CONTENT
                topMargin = 0
                snackbarView.layoutParams = this
            }

            snackbar.show()

        }
    }
}