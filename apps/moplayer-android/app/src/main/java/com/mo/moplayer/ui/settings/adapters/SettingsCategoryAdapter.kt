package com.mo.moplayer.ui.settings.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.mo.moplayer.R
import com.mo.moplayer.ui.settings.SettingsActivity

class SettingsCategoryAdapter(
    private val onCategoryClick: (SettingsActivity.SettingsCategory) -> Unit
) : ListAdapter<SettingsActivity.SettingsCategory, SettingsCategoryAdapter.CategoryViewHolder>(CategoryDiffCallback()) {

    private var selectedId: String = "server"
    private var accentColor: Int? = null

    fun updateAccentColor(color: Int) {
        if (accentColor == color) return
        accentColor = color
        val idx = currentList.indexOfFirst { it.id == selectedId }
        if (idx >= 0) {
            notifyItemChanged(idx)
        } else {
            notifyDataSetChanged()
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_settings_category, parent, false)
        return CategoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    fun setSelectedCategory(id: String) {
        val oldId = selectedId
        selectedId = id

        currentList.forEachIndexed { index, category ->
            if (category.id == oldId || category.id == id) {
                notifyItemChanged(index)
            }
        }
    }

    inner class CategoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvName: TextView = itemView.findViewById(R.id.tvCategoryName)
        private val icon: android.widget.ImageView = itemView.findViewById(R.id.categoryIcon)
        private val indicator: View = itemView.findViewById(R.id.selectionIndicator)

        fun bind(category: SettingsActivity.SettingsCategory) {
            tvName.text = category.name

            val isSelected = category.id == selectedId
            itemView.isSelected = isSelected

            val resolvedAccent = accentColor ?: ContextCompat.getColor(itemView.context, R.color.living_focus)
            val textColor = if (isSelected) {
                resolvedAccent
            } else {
                ContextCompat.getColor(itemView.context, R.color.htc_text_primary)
            }
            tvName.setTextColor(textColor)
            icon.setImageResource(category.iconRes)
            icon.setColorFilter(textColor)

            indicator.setBackgroundColor(resolvedAccent)
            indicator.visibility = if (isSelected) View.VISIBLE else View.INVISIBLE

            itemView.setOnClickListener {
                onCategoryClick(category)
            }

            itemView.setOnFocusChangeListener { v, hasFocus ->
                animateFocus(v, hasFocus)
            }
        }

        private fun animateFocus(view: View, @Suppress("UNUSED_PARAMETER") hasFocus: Boolean) {
            // The rail fills its viewport: keep the complete focus stroke inside it.
            view.animate().cancel()
            view.elevation = 0f
            view.animate()
                .translationX(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(120)
                .start()
        }
    }

    class CategoryDiffCallback : DiffUtil.ItemCallback<SettingsActivity.SettingsCategory>() {
        override fun areItemsTheSame(
            oldItem: SettingsActivity.SettingsCategory,
            newItem: SettingsActivity.SettingsCategory
        ): Boolean = oldItem.id == newItem.id

        override fun areContentsTheSame(
            oldItem: SettingsActivity.SettingsCategory,
            newItem: SettingsActivity.SettingsCategory
        ): Boolean = oldItem == newItem
    }
}
