package com.mo.moplayer.ui.weather

import android.app.AlertDialog
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.mo.moplayer.R
import com.mo.moplayer.data.location.IpLocationService
import com.mo.moplayer.data.weather.WeatherService
import com.mo.moplayer.util.BackgroundManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

object CitySearchDialogHelper {

    fun show(
        context: Context,
        scope: LifecycleCoroutineScope,
        locationService: IpLocationService,
        weatherService: WeatherService,
        backgroundManager: BackgroundManager? = null,
        onLocationUpdated: (IpLocationService.LocationData?) -> Unit = {}
    ) {
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_city_search, null)
        val etQuery = view.findViewById<EditText>(R.id.etCitySearchQuery)
        val btnSearch = view.findViewById<Button>(R.id.btnCitySearchSubmit)
        val tvStatus = view.findViewById<TextView>(R.id.tvCitySearchStatus)
        val rvResults = view.findViewById<RecyclerView>(R.id.rvCitySearchResults)
        val btnAutoIp = view.findViewById<Button>(R.id.btnCitySearchAutoIp)
        val btnCancel = view.findViewById<Button>(R.id.btnCitySearchCancel)

        var searchJob: Job? = null
        lateinit var dialog: AlertDialog

        val adapter = CityResultAdapter { city ->
            scope.launch {
                val saved = locationService.setManualCity(city)
                weatherService.fetchWeather(forceRefresh = true)
                backgroundManager?.refreshCityWallpaper(force = true)
                Toast.makeText(
                    context,
                    context.getString(R.string.city_search_selected_format, saved.getDisplayName()),
                    Toast.LENGTH_SHORT
                ).show()
                onLocationUpdated(saved)
                if (dialog.isShowing) dialog.dismiss()
            }
        }

        rvResults.layoutManager = LinearLayoutManager(context)
        rvResults.adapter = adapter

        fun performSearch() {
            val query = etQuery.text.toString().trim()
            if (query.length < 2) return
            searchJob?.cancel()
            searchJob = scope.launch {
                tvStatus.visibility = View.VISIBLE
                tvStatus.text = context.getString(R.string.city_search_searching)
                val appLang = com.mo.moplayer.util.DisplayScale.language(context)
                val lang = if (appLang == com.mo.moplayer.util.DisplayScale.LANGUAGE_ENGLISH ||
                    appLang == com.mo.moplayer.util.DisplayScale.LANGUAGE_ARABIC
                ) {
                    appLang
                } else {
                    Locale.getDefault().language.ifBlank { "en" }
                }
                val result = locationService.searchCities(query, lang)
                result.onSuccess { list ->
                    adapter.submitList(list)
                    if (list.isEmpty()) {
                        tvStatus.visibility = View.VISIBLE
                        tvStatus.text = context.getString(R.string.city_search_empty)
                    } else {
                        tvStatus.visibility = View.GONE
                        rvResults.post { rvResults.getChildAt(0)?.requestFocus() }
                    }
                }.onFailure {
                    adapter.submitList(emptyList())
                    tvStatus.visibility = View.VISIBLE
                    tvStatus.text = context.getString(R.string.city_search_error)
                }
            }
        }

        btnSearch.setOnClickListener { performSearch() }
        etQuery.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                performSearch()
                true
            } else false
        }

        btnAutoIp.setOnClickListener {
            scope.launch {
                tvStatus.visibility = View.VISIBLE
                tvStatus.text = context.getString(R.string.settings_detecting_location)
                val res = locationService.setAutoIpLocation()
                weatherService.fetchWeather(forceRefresh = true)
                backgroundManager?.refreshCityWallpaper(force = true)
                Toast.makeText(
                    context,
                    context.getString(R.string.city_search_auto_restored),
                    Toast.LENGTH_SHORT
                ).show()
                onLocationUpdated(res.getOrNull())
                if (dialog.isShowing) dialog.dismiss()
            }
        }

        btnCancel.setOnClickListener { dialog.dismiss() }

        dialog = AlertDialog.Builder(context, R.style.AlertDialogTheme)
            .setView(view)
            .create()

        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            val width = (context.resources.displayMetrics.widthPixels * 0.72f)
                .toInt()
                .coerceAtMost((560 * context.resources.displayMetrics.density).toInt())
            dialog.window?.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
            etQuery.requestFocus()
        }
        dialog.setOnDismissListener {
            searchJob?.cancel()
        }
        dialog.show()
    }

    private class CityResultAdapter(
        private val onClick: (IpLocationService.CitySearchResult) -> Unit
    ) : RecyclerView.Adapter<CityResultAdapter.Holder>() {

        private val items = mutableListOf<IpLocationService.CitySearchResult>()

        fun submitList(newItems: List<IpLocationService.CitySearchResult>) {
            items.clear()
            items.addAll(newItems)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_city_result, parent, false)
            return Holder(view)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            holder.bind(items[position], onClick)
        }

        override fun getItemCount(): Int = items.size

        class Holder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val tvName: TextView = itemView.findViewById(R.id.tvCityResultName)
            private val tvRegion: TextView = itemView.findViewById(R.id.tvCityResultRegion)
            private val tvCoords: TextView = itemView.findViewById(R.id.tvCityResultCoords)

            fun bind(
                item: IpLocationService.CitySearchResult,
                onClick: (IpLocationService.CitySearchResult) -> Unit
            ) {
                tvName.text = item.name
                val sub = listOf(item.admin1, item.country)
                    .filter { it.isNotBlank() && !it.equals(item.name, ignoreCase = true) }
                    .joinToString(", ")
                tvRegion.text = sub.ifBlank { item.country }
                tvCoords.text = String.format(Locale.ROOT, "%.2f, %.2f", item.latitude, item.longitude)
                itemView.setOnClickListener { onClick(item) }
            }
        }
    }
}
