package com.ksu.swe483.vitrine.ui.favorites

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Favorite
import com.ksu.swe483.vitrine.data.model.Product
import com.ksu.swe483.vitrine.databinding.ItemFavoriteBinding
import com.ksu.swe483.vitrine.util.loadImage

/**
 * Rows of the Favorites tab. ListAdapter + DiffUtil (Lecture 5 p.11) because rows are
 * removed and added back (UNDO), and DiffUtil animates exactly those rows.
 *
 * @param onItemClick   row tapped -> open the product details
 * @param onRemoveClick heart tapped -> remove from favorites
 */
class FavoriteAdapter(
    private val onItemClick: (Product) -> Unit,
    private val onRemoveClick: (Favorite) -> Unit
) : ListAdapter<Favorite, FavoriteAdapter.FavoriteViewHolder>(FavoriteDiffCallback) {

    class FavoriteViewHolder(val binding: ItemFavoriteBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FavoriteViewHolder {
        val binding = ItemFavoriteBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return FavoriteViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FavoriteViewHolder, position: Int) {
        val favorite = getItem(position)
        // The ViewModel only keeps rows that have a product, so this is never null in practice.
        val product = favorite.product ?: return
        val context = holder.itemView.context

        holder.binding.ivProduct.loadImage(product.imageUrl)
        holder.binding.tvName.text = product.name
        holder.binding.tvPrice.text = context.getString(R.string.price_format, product.price)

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
        holder.binding.btnRemove.setOnClickListener { onRemoveClick(favorite) }
    }
}

/** Tells DiffUtil how to compare two favorites (used by FavoriteAdapter). */
private object FavoriteDiffCallback : DiffUtil.ItemCallback<Favorite>() {
    override fun areItemsTheSame(oldItem: Favorite, newItem: Favorite) = oldItem.id == newItem.id
    override fun areContentsTheSame(oldItem: Favorite, newItem: Favorite) = oldItem == newItem
}
