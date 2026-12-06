package com.mo.moplayer.ui.epg

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.mo.moplayer.R
import com.mo.moplayer.data.local.entity.CategoryEntity
import com.mo.moplayer.ui.common.design.ClassicAppearance
import com.mo.moplayer.util.FocusStyleHelper

/** Horizontal category filter chips above the guide grid. */
class GuideCategoryAdapter(
    private val onSelect: (String?) -> Unit
) : RecyclerView.Adapter<GuideCategoryAdapter.VH>() {

    data class Chip(val id: String?, val label: String)

    private val items = ArrayList<Chip>()
    private var selectedId: String? = null
    private var themeColor: Int = 0
    private var appearance: ClassicAppearance = ClassicAppearance.LIVING

    fun updateThemeColor(color: Int, appearance: ClassicAppearance = this.appearance) {
        if (themeColor == color && this.appearance == appearance) return
        themeColor = color
        this.appearance = appearance
        notifyDataSetChanged()
    }

    fun submit(categories: List<CategoryEntity>, allLabel: String, selectedId: String?) {
        items.clear()
        items.add(Chip(null, allLabel))
        categories.forEach { items.add(Chip(it.categoryId, it.name)) }
        this.selectedId = selectedId
        notifyDataSetChanged()
    }

    fun setSelected(id: String?) {
        if (id == selectedId) return
        selectedId = id
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_guide_category, parent, false) as TextView
        return VH(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val chip = items[position]
        val isSelected = chip.id == selectedId
        holder.chip.text = chip.label
        holder.chip.isSelected = isSelected
        if (themeColor != 0) {
            val padL = holder.chip.paddingLeft
            val padT = holder.chip.paddingTop
            val padR = holder.chip.paddingRight
            val padB = holder.chip.paddingBottom
            holder.chip.background = FocusStyleHelper.createChipBackground(holder.chip.context, themeColor, appearance)
            holder.chip.setPadding(padL, padT, padR, padB)
            holder.chip.setTextColor(
                if (isSelected) FocusStyleHelper.readableForegroundColor(themeColor)
                else ContextCompat.getColor(holder.chip.context, R.color.liquid_text_primary)
            )
        }
        holder.chip.setOnClickListener { onSelect(chip.id) }
    }

    class VH(val chip: TextView) : RecyclerView.ViewHolder(chip)
}
