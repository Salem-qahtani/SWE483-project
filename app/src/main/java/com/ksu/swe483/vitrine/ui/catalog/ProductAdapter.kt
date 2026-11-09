package com.ksu.swe483.vitrine.ui.catalog

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Product
import com.ksu.swe483.vitrine.databinding.ItemProductBinding
import com.ksu.swe483.vitrine.util.loadImage

/**
 * Grid of product cards on the Catalog tab.
 *
 * It's a ListAdapter (Lecture 5 p.11) because the list changes every time the user picks
 * a category or searches: call adapter.submitList(newList) and DiffUtil updates only the
 * cards that changed. Also reused by the Favorites tab later.
 *
 * @param onItemClick called with the tapped product (opens the product details).
 */
class ProductAdapter(
    private val onItemClick: (Product) -> Unit
) : ListAdapter<Product, ProductAdapter.ProductViewHolder>(ProductDiffCallback) {

    class ProductViewHolder(val binding: ItemProductBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val binding = ItemProductBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ProductViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        val product = getItem(position)
        val context = holder.itemView.context

        holder.binding.ivProduct.loadImage(product.imageUrl)
        holder.binding.tvName.text = product.name
        holder.binding.tvCategory.text = product.category?.name
        holder.binding.tvPrice.text = context.getString(R.string.price_format, product.price)

        // Availability badge: green "Available" or grey "Out of stock" (+ faded image)
        holder.binding.tvAvailability.text = context.getString(
            if (product.isAvailable) R.string.product_available else R.string.product_unavailable
        )
        holder.binding.tvAvailability.setTextColor(
            ContextCompat.getColor(
                context,
                if (product.isAvailable) R.color.status_active else R.color.status_inactive
            )
        )
        holder.binding.ivProduct.alpha = if (product.isAvailable) 1f else 0.5f

        holder.itemView.setOnClickListener { onItemClick(product) }
    }
}

/** Tells DiffUtil how to compare two products (used by ProductAdapter). */
private object ProductDiffCallback : DiffUtil.ItemCallback<Product>() {
    // Same product (same id)?
    override fun areItemsTheSame(oldItem: Product, newItem: Product) = oldItem.id == newItem.id

    // Same content? (data classes compare all fields with ==)
    override fun areContentsTheSame(oldItem: Product, newItem: Product) = oldItem == newItem
}
