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
import com.mo.moplayer.ui.common.design.ClassicAppearance
import com.mo.moplayer.ui.settings.SettingsActivity
import com.mo.moplayer.util.FocusStyleHelper

class SettingsCategoryAdapter(
    private val onCategoryClick: (SettingsActivity.SettingsCategory) -> Unit,
    /** TV rails preview a panel while the remote rests on a category, like system settings. */
    private val onCategoryFocused: (SettingsActivity.SettingsCategory) -> Unit = {}
) : ListAdapter<SettingsActivity.SettingsCategory, SettingsCategoryAdapter.CategoryViewHolder>(CategoryDiffCallback()) {

    private var selectedId: String = "server"
    private var accentColor: Int? = null
    private var appearance: ClassicAppearance = ClassicAppearance.LIVING

    fun updateAccentColor(color: Int) {
        updateTheme(color, appearance)
    }

    fun updateTheme(color: Int, appearance: ClassicAppearance) {
        if (accentColor == color && this.appearance == appearance) return
        accentColor = color
        this.appearance = appearance
        notifyDataSetChanged()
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
            val savedLeft = itemView.paddingLeft
            val savedTop = itemView.paddingTop
            val savedRight = itemView.paddingRight
            val savedBottom = itemView.paddingBottom
            itemView.background = FocusStyleHelper.createLivingControl(itemView.context, resolvedAccent, appearance)
            itemView.setPadding(savedLeft, savedTop, savedRight, savedBottom)

            val labelColor = ContextCompat.getColor(
                itemView.context,
                if (isSelected) R.color.htc_text_primary else R.color.htc_text_secondary
            )
            val iconColor = if (isSelected) {
                resolvedAccent
            } else {
                ContextCompat.getColor(itemView.context, R.color.htc_text_secondary)
            }
            tvName.setTextColor(labelColor)
            icon.setImageResource(category.iconRes)
            icon.setColorFilter(iconColor)

            indicator.background = FocusStyleHelper.createSelectionIndicator(resolvedAccent)
            indicator.visibility = if (isSelected) View.VISIBLE else View.INVISIBLE

            itemView.setOnClickListener {
                onCategoryClick(category)
            }

            itemView.setOnFocusChangeListener { v, hasFocus ->
                animateFocus(v, hasFocus)
                if (hasFocus) onCategoryFocused(category)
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
