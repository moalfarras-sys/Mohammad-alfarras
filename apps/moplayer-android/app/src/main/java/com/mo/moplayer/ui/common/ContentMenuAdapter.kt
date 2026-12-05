package com.mo.moplayer.ui.common

import android.graphics.PorterDuff
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.recyclerview.widget.RecyclerView
import com.mo.moplayer.databinding.ItemContextMenuBinding
import com.mo.moplayer.ui.common.design.ClassicAppearance
import com.mo.moplayer.util.FocusStyleHelper

data class ContentMenuItem(
    val id: String,
    val title: String,
    @DrawableRes val icon: Int,
    val action: () -> Unit
)

class ContentMenuAdapter(
    private val items: List<ContentMenuItem>,
    private val accentColor: Int,
    private val appearance: ClassicAppearance,
    private val onItemClick: (ContentMenuItem) -> Unit
) : RecyclerView.Adapter<ContentMenuAdapter.MenuItemViewHolder>() {

    private var selectedPosition = 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MenuItemViewHolder {
        val binding = ItemContextMenuBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MenuItemViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MenuItemViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class MenuItemViewHolder(
        private val binding: ItemContextMenuBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        init {
            binding.root.setOnClickListener {
                val position = bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onItemClick(items[position])
                }
            }

            binding.root.setOnFocusChangeListener { view, hasFocus ->
                if (hasFocus) {
                    selectedPosition = bindingAdapterPosition
                    view.animate()
                        .scaleX(1.03f)
                        .scaleY(1.03f)
                        .setDuration(150)
                        .start()
                } else {
                    view.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(150)
                        .start()
                }
            }
        }

        fun bind(item: ContentMenuItem) {
            val ctx = binding.root.context
            val padL = binding.root.paddingLeft
            val padT = binding.root.paddingTop
            val padR = binding.root.paddingRight
            val padB = binding.root.paddingBottom
            binding.root.background = FocusStyleHelper.createLivingControl(ctx, accentColor, appearance)
            binding.root.setPadding(padL, padT, padR, padB)

            binding.tvMenuTitle.text = item.title
            binding.ivMenuIcon.setImageResource(item.icon)
            binding.ivMenuIcon.setColorFilter(accentColor, PorterDuff.Mode.SRC_IN)
            binding.menuIconCircle.background = FocusStyleHelper.createBadgePill(
                accentColor = accentColor,
                fillAlpha = 28,
                strokeAlpha = 72,
                cornerRadiusDp = 22f,
                density = ctx.resources.displayMetrics.density
            )

            if (bindingAdapterPosition == 0) {
                binding.root.post {
                    binding.root.requestFocus()
                }
            }
        }
    }
}
