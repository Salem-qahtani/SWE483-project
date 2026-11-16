package com.ksu.swe483.vitrine.ui.orders

import android.content.Context
import android.content.res.ColorStateList
import androidx.core.content.ContextCompat
import com.google.android.material.chip.Chip
import com.ksu.swe483.vitrine.R

/**
 * Everything about showing an order's status (FR9), shared by the orders list and the details.
 *
 * Status lifecycle (set by the vitrine, customers can't change it):
 *     Pending -> Accepted -> Ready -> Completed
 */
object OrderStatus {

    /** The four steps, in order. These are the exact values the API sends. */
    val STEPS = listOf("Pending", "Accepted", "Ready", "Completed")

    /**
     * Position of the status in [STEPS]: 0 = Pending ... 3 = Completed.
     * -1 when the status is missing or unknown. Not case-sensitive ("pending" works too).
     */
    fun stepIndex(status: String?): Int {
        val clean = status?.trim() ?: return -1
        return STEPS.indexOfFirst { it.equals(clean, ignoreCase = true) }
    }

    /** The status text to show, e.g. "Pending". An unknown status is shown as the server sent it. */
    fun label(context: Context, status: String?): String {
        return when (stepIndex(status)) {
            0 -> context.getString(R.string.order_status_pending)
            1 -> context.getString(R.string.order_status_accepted)
            2 -> context.getString(R.string.order_status_ready)
            3 -> context.getString(R.string.order_status_completed)
            else -> status?.takeIf { it.isNotBlank() } ?: context.getString(R.string.order_status_unknown)
        }
    }

    /** One colour per status, so the user can see it at a glance. Unknown = grey. */
    fun colorRes(status: String?): Int {
        return when (stepIndex(status)) {
            0 -> R.color.status_pending
            1 -> R.color.status_accepted
            2 -> R.color.status_ready
            3 -> R.color.status_completed
            else -> R.color.status_inactive
        }
    }

    /** Shows the status as a coloured badge (same look as the vitrine "Open" badge). */
    fun bindChip(chip: Chip, status: String?) {
        chip.text = label(chip.context, status)
        chip.chipBackgroundColor = ColorStateList.valueOf(ContextCompat.getColor(chip.context, colorRes(status)))
    }
}
