package com.mo.moplayer.ui.settings.adapters

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.mo.moplayer.R
import com.mo.moplayer.ui.common.design.ClassicAppearance
import com.mo.moplayer.ui.settings.SourceStatusItem
import com.mo.moplayer.util.FocusStyleHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SourceStatusAdapter(
    private val onSwitchSource: (SourceStatusItem) -> Unit,
    private val onRemoveSource: (SourceStatusItem) -> Unit
) : RecyclerView.Adapter<SourceStatusAdapter.SourceViewHolder>() {

    private val items = mutableListOf<SourceStatusItem>()
    private var accentColor: Int? = null
    private var appearance: ClassicAppearance = ClassicAppearance.LIVING

    fun updateTheme(color: Int, appearance: ClassicAppearance) {
        if (accentColor == color && this.appearance == appearance) return
        accentColor = color
        this.appearance = appearance
        notifyDataSetChanged()
    }

    fun submitList(nextItems: List<SourceStatusItem>) {
        items.clear()
        items.addAll(nextItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SourceViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_source_status, parent, false)
        return SourceViewHolder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: SourceViewHolder, position: Int) {
        holder.bind(items[position])
    }

    inner class SourceViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val title: TextView = itemView.findViewById(R.id.tvSourceName)
        private val type: TextView = itemView.findViewById(R.id.tvSourceType)
        private val endpoint: TextView = itemView.findViewById(R.id.tvSourceEndpoint)
        private val status: TextView = itemView.findViewById(R.id.tvSourceStatus)
        private val counts: TextView = itemView.findViewById(R.id.tvSourceCounts)
        private val lastRefresh: TextView = itemView.findViewById(R.id.tvSourceLastRefresh)
        private val expiry: TextView = itemView.findViewById(R.id.tvSourceExpiry)
        private val switchButton: Button = itemView.findViewById(R.id.btnSourceSwitch)
        private val removeButton: Button = itemView.findViewById(R.id.btnSourceRemove)

        fun bind(item: SourceStatusItem) {
            val context = itemView.context
            val resolvedAccent = accentColor ?: ContextCompat.getColor(context, R.color.living_focus)
            val density = context.resources.displayMetrics.density

            val itemPad = intArrayOf(itemView.paddingLeft, itemView.paddingTop, itemView.paddingRight, itemView.paddingBottom)
            itemView.background = FocusStyleHelper.createLivingControl(context, resolvedAccent, appearance)
            itemView.setPadding(itemPad[0], itemPad[1], itemPad[2], itemPad[3])

            type.background = FocusStyleHelper.createBadgePill(
                accentColor = resolvedAccent,
                fillAlpha = 46,
                strokeAlpha = 140,
                cornerRadiusDp = 8f,
                density = density
            )
            type.setTextColor(resolvedAccent)

            title.text = item.name.ifBlank { context.getString(R.string.source_unnamed) }
            type.text = item.type.uppercase(Locale.US)
            endpoint.text = item.endpoint
            status.text = buildStatusText(item)
            status.setTextColor(statusColor(item))
            counts.text = context.getString(
                R.string.source_counts_format,
                item.channels,
                item.movies,
                item.series,
                item.categories
            )
            lastRefresh.text = buildLastRefreshText(item)
            expiry.text = buildExpiryText(item)
            expiry.visibility = if (expiry.text.isNullOrBlank()) View.GONE else View.VISIBLE

            switchButton.text = if (item.isActive) {
                context.getString(R.string.source_active)
            } else {
                context.getString(R.string.source_switch)
            }
            switchButton.isEnabled = !item.isActive
            switchButton.alpha = if (item.isActive) 0.72f else 1f
            val switchPad = intArrayOf(switchButton.paddingLeft, switchButton.paddingTop, switchButton.paddingRight, switchButton.paddingBottom)
            if (item.isActive) {
                switchButton.background = FocusStyleHelper.createLivingControl(context, resolvedAccent, appearance)
                switchButton.setTextColor(ContextCompat.getColor(context, R.color.htc_text_secondary))
            } else {
                switchButton.background = FocusStyleHelper.createPrimaryPill(context, resolvedAccent)
                switchButton.setTextColor(FocusStyleHelper.readableForegroundColor(resolvedAccent))
            }
            switchButton.backgroundTintList = null
            switchButton.setPadding(switchPad[0], switchPad[1], switchPad[2], switchPad[3])

            val removePad = intArrayOf(removeButton.paddingLeft, removeButton.paddingTop, removeButton.paddingRight, removeButton.paddingBottom)
            removeButton.background = FocusStyleHelper.createLivingControl(context, resolvedAccent, appearance)
            removeButton.backgroundTintList = null
            removeButton.setPadding(removePad[0], removePad[1], removePad[2], removePad[3])

            itemView.isSelected = item.isActive
            itemView.setOnClickListener {
                if (!item.isActive) onSwitchSource(item)
            }
            switchButton.setOnClickListener {
                if (!item.isActive) onSwitchSource(item)
            }
            removeButton.setOnClickListener {
                onRemoveSource(item)
            }
        }

        private fun buildStatusText(item: SourceStatusItem): String {
            val context = itemView.context
            val state = item.syncState ?: return context.getString(R.string.source_status_idle)
            val statusLabel = when (state.lastStatus.uppercase(Locale.US)) {
                "SUCCESS" -> context.getString(R.string.source_status_success)
                "RUNNING" -> context.getString(R.string.source_status_running)
                "ERROR" -> context.getString(R.string.source_status_error)
                else -> context.getString(R.string.source_status_idle)
            }
            // A successful import stores an English sentence for logs; show localized counts instead.
            if (state.lastStatus.equals("SUCCESS", ignoreCase = true) &&
                (state.totalChannels + state.totalMovies + state.totalSeries) > 0
            ) {
                return context.getString(
                    R.string.source_import_summary,
                    statusLabel, state.totalChannels, state.totalMovies, state.totalSeries
                )
            }
            return if (state.lastError.isNullOrBlank()) {
                statusLabel
            } else {
                "$statusLabel - ${state.lastError.take(80)}"
            }
        }

        private fun statusColor(item: SourceStatusItem): Int {
            val context = itemView.context
            val status = item.syncState?.lastStatus?.uppercase(Locale.US)
            return when (status) {
                "SUCCESS" -> ContextCompat.getColor(context, R.color.htc_accent_green)
                "RUNNING" -> ContextCompat.getColor(context, R.color.moplayer_orange)
                "ERROR" -> ContextCompat.getColor(context, R.color.htc_error)
                else -> ContextCompat.getColor(context, R.color.htc_text_secondary)
            }
        }

        private fun buildLastRefreshText(item: SourceStatusItem): String {
            val context = itemView.context
            val lastSyncAt = item.syncState?.lastSyncAt ?: return context.getString(R.string.source_never_refreshed)
            val relative = DateUtils.getRelativeTimeSpanString(
                lastSyncAt,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS,
                DateUtils.FORMAT_ABBREV_RELATIVE
            )
            return context.getString(R.string.source_last_refresh_format, relative)
        }

        private fun buildExpiryText(item: SourceStatusItem): String {
            val context = itemView.context
            val expiryText = item.expirationDate?.takeIf { it.isNotBlank() }?.let {
                context.getString(R.string.source_expiry_format, formatProviderDate(it))
            }
            val connectionText = when {
                item.activeConnections != null && item.maxConnections != null ->
                    context.getString(R.string.source_connections_format, item.activeConnections, item.maxConnections)
                item.maxConnections != null ->
                    context.getString(R.string.source_max_connections_format, item.maxConnections)
                else -> null
            }
            return listOfNotNull(expiryText, connectionText).joinToString("  -  ")
        }

        private fun formatProviderDate(raw: String): String {
            val trimmed = raw.trim()
            val epoch = trimmed.toLongOrNull()
            if (epoch != null && epoch > 1_000_000_000L) {
                val millis = if (epoch < 10_000_000_000L) epoch * 1000L else epoch
                return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
            }
            return trimmed
        }
    }
}
