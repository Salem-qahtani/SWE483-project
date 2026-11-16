package com.ksu.swe483.vitrine.ui.orders

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.OrderItem
import com.ksu.swe483.vitrine.databinding.ItemOrderLineBinding

/**
 * The product lines of one order (OrderDetailActivity).
 * A plain RecyclerView.Adapter (Lecture 5 p.8, 10): the lines of a placed order never change,
 * so the screen just creates a new adapter when the order is (re)loaded.
 */
class OrderLineAdapter(
    private val lines: List<OrderItem>
) : RecyclerView.Adapter<OrderLineAdapter.OrderLineViewHolder>() {

    class OrderLineViewHolder(val binding: ItemOrderLineBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderLineViewHolder {
        val binding = ItemOrderLineBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return OrderLineViewHolder(binding)
    }

    override fun onBindViewHolder(holder: OrderLineViewHolder, position: Int) {
        val line = lines[position]
        val context = holder.itemView.context

        // The name is saved with the order, so it still shows if the product was deleted later.
        holder.binding.tvProductName.text =
            line.productName?.takeIf { it.isNotBlank() } ?: context.getString(R.string.order_line_unnamed)
        holder.binding.tvLineDetail.text = context.getString(
            R.string.order_line_detail,
            line.quantity,
            context.getString(R.string.price_format, line.unitPrice)
        )
        holder.binding.tvLineSubtotal.text = context.getString(R.string.price_format, line.subtotal)
    }

    override fun getItemCount(): Int = lines.size
}
