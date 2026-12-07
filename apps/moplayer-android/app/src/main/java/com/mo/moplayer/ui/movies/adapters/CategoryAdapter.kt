package com.mo.moplayer.ui.movies.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.mo.moplayer.R
import com.mo.moplayer.data.local.entity.CategoryEntity
import com.mo.moplayer.databinding.ItemCategoryBinding
import com.mo.moplayer.util.FocusStyleHelper

class CategoryAdapter(
    private val onCategoryClick: (CategoryEntity?) -> Unit,
    private val onCategoryFocused: (CategoryEntity?) -> Unit
) : ListAdapter<CategoryEntity, CategoryAdapter.CategoryViewHolder>(CategoryDiffCallback()) {

    private var selectedCategoryId: String = "all"
    private var counts: Map<String, Int> = emptyMap()

    /** Shows how many titles each category holds (Latin digits in every language). */
    fun setCounts(newCounts: Map<String, Int>) {
        if (counts == newCounts) return
        counts = newCounts
        notifyItemRangeChanged(0, itemCount)
    }
    private var themeColor: Int = 0xFF00E5FF.toInt()

    fun updateThemeColor(color: Int) {
        if (themeColor == color) return
        themeColor = color
        val selectedIndex = currentList.indexOfFirst { it.categoryId == selectedCategoryId }
        if (selectedIndex >= 0) notifyItemChanged(selectedIndex)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val binding = ItemCategoryBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return CategoryViewHolder(binding)
    }

    override fun getItemViewType(position: Int): Int = VIEW_TYPE_MOVIE_SERIES_CATEGORY

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        val category = getItem(position)
        holder.bind(category)
    }

    fun setSelectedCategory(categoryId: String) {
        val oldId = selectedCategoryId
        selectedCategoryId = categoryId

        // Find and update old and new positions
        currentList.forEachIndexed { index, category ->
            if (category.categoryId == oldId || category.categoryId == categoryId) {
                notifyItemChanged(index)
            }
        }
    }

    inner class CategoryViewHolder(
        private val binding: ItemCategoryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(category: CategoryEntity) {
            binding.tvCategoryName.text = if (category.categoryId == "all") {
                binding.root.context.getString(R.string.all_categories)
            } else {
                category.name
            }

            val isSelected = category.categoryId == selectedCategoryId
            binding.root.isSelected = isSelected

            val count = counts[category.categoryId] ?: 0
            binding.tvCategoryCount.visibility = if (count > 0) View.VISIBLE else View.GONE
            if (count > 0) binding.tvCategoryCount.text = formatCount(count)

            // Update text color based on selection
            val textColor = if (isSelected) {
                themeColor
            } else {
                ContextCompat.getColor(binding.root.context, R.color.htc_text_primary)
            }
            binding.tvCategoryName.setTextColor(textColor)

            // Show dynamic selection indicator
            binding.selectionIndicator.background = FocusStyleHelper.createSelectionIndicator(themeColor)
            binding.selectionIndicator.visibility = if (isSelected) View.VISIBLE else View.INVISIBLE

            binding.root.setOnClickListener {
                val cat = if (category.categoryId == "all") null else category
                onCategoryClick(cat)
            }

            binding.root.setOnFocusChangeListener { v, hasFocus ->
                if (hasFocus) {
                    val cat = if (category.categoryId == "all") null else category
                    onCategoryFocused(cat)
                }
                animateFocus(v, hasFocus)
            }
        }

        private fun animateFocus(view: View, @Suppress("UNUSED_PARAMETER") hasFocus: Boolean) {
            // Full-width rail rows use their focus outline; horizontal movement clips
            // that outline against the RecyclerView in both physical directions.
            view.animate().cancel()
            view.animate()
                .translationX(0f)
                .setDuration(150)
                .start()
        }
    }

    class CategoryDiffCallback : DiffUtil.ItemCallback<CategoryEntity>() {
        override fun areItemsTheSame(oldItem: CategoryEntity, newItem: CategoryEntity): Boolean {
            return oldItem.categoryId == newItem.categoryId
        }

        override fun areContentsTheSame(oldItem: CategoryEntity, newItem: CategoryEntity): Boolean {
            return oldItem == newItem
        }
    }

    companion object {
        private const val VIEW_TYPE_MOVIE_SERIES_CATEGORY = 101

        fun formatCount(count: Int): String =
            java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(count)
    }
}
