package com.example.sicita.ui

import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.sicita.R
import com.example.sicita.data.models.SensorData
import com.example.sicita.databinding.ActivityDeviceDetailBinding
import com.example.sicita.utils.ToastManager
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.listener.OnChartValueSelectedListener
import com.github.mikephil.charting.renderer.XAxisRenderer
import com.github.mikephil.charting.utils.MPPointF
import com.github.mikephil.charting.utils.Transformer
import com.github.mikephil.charting.utils.Utils
import com.github.mikephil.charting.utils.ViewPortHandler
import com.google.android.material.color.MaterialColors
import com.google.android.material.datepicker.MaterialDatePicker
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.collections.ArrayList
import kotlin.math.abs

class DeviceDetailActivity : AppCompatActivity() {

    private val sharedViewModel: SharedViewModel by lazy {
        val factory = ViewModelFactory(application)
        ViewModelProvider(this, factory).get(SharedViewModel::class.java)
    }

    private lateinit var binding: ActivityDeviceDetailBinding
    private var deviceId: String? = null
    private var isInitialLoad = true

    private var timeRange: String = "all"
    private var sortOrder: String = "ASC"
    private var selectedStartDate: String? = null
    private var selectedEndDate: String? = null

    private var currentHistoryData: List<SensorData> = emptyList()
    private var masterHistoryData: List<SensorData> = emptyList()

    private data class ChartInfo(
        val chart: LineChart,
        val highlightLayout: View,
        val valueView: TextView,
        val timestampView: TextView,
        val dataType: String,
        val unit: String,
        val color: Int
    )
    private lateinit var chartInfos: List<ChartInfo>

    private var currentlyHighlightedTimestamp: String? = null
    private var currentlyHighlightedValue: Float? = null

    companion object {
        const val EXTRA_DEVICE_ID = "DEVICE_ID"
        const val EXTRA_DEVICE_NAME = "DEVICE_NAME"
        private const val TAG = "DeviceDetailActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDeviceDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()

        deviceId = intent.getStringExtra(EXTRA_DEVICE_ID)
        val deviceNameStr = intent.getStringExtra(EXTRA_DEVICE_NAME)
        supportActionBar?.title = "Detail (${deviceNameStr ?: "N/A"})"

        if (deviceId == null) {
            ToastManager.show(this, "Device ID tidak ditemukan.", android.widget.Toast.LENGTH_LONG)
            finish()
            return
        }

        sharedViewModel.setSelectedDeviceForHistory(deviceId!!)
        loadFiltersFromViewModel()
        Log.d(TAG, "onCreate: Filters loaded for device $deviceId -> timeRange: $timeRange, sortOrder: $sortOrder")

        initializeChartInfos()
        setupListeners()
        observeViewModel()
        updateUiFromViewModelState()

        loadDataForDevice(deviceId!!, isInitialLoad = true)
    }

    // ▼▼▼ FUNGSI BARU UNTUK MENAMPILKAN MENU DI TOOLBAR ▼▼▼
    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.device_detail_menu, menu)
        return true
    }

    // ▼▼▼ FUNGSI BARU UNTUK MENG-HANDLE KLIK PADA ITEM MENU ▼▼▼
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_reset_view -> {
                resetAllViews()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    // ▼▼▼ FUNGSI BARU UNTUK LOGIKA RESET ▼▼▼
    private fun resetAllViews() {
        // 1. Reset filter waktu ke "Semua"
        timeRange = "all"
        sharedViewModel.historyTimeRange = "all"
        selectedStartDate = null
        sharedViewModel.historySelectedStartDate = null
        selectedEndDate = null
        sharedViewModel.historySelectedEndDate = null
        updateUiFromViewModelState()

        // 2. Hapus state zoom dan highlight yang tersimpan di ViewModel
        deviceId?.let { sharedViewModel.clearChartState(it) }

        // 3. Reset zoom pada semua grafik
        chartInfos.forEach { it.chart.fitScreen() }

        // 4. Hapus highlight/marker pada semua grafik
        clearAllChartHighlights()

        // 5. Terapkan filter yang sudah direset dan gambar ulang grafik
        applyFilterAndRedrawCharts()

        // 6. Beri notifikasi ke pengguna
        ToastManager.show(this, "Tampilan telah direset.")
    }

    private fun loadFiltersFromViewModel() {
        this.timeRange = sharedViewModel.historyTimeRange
        this.sortOrder = sharedViewModel.historySortOrder
        this.selectedStartDate = sharedViewModel.historySelectedStartDate
        this.selectedEndDate = sharedViewModel.historySelectedEndDate
    }

    private fun loadDataForDevice(deviceId: String, isInitialLoad: Boolean = false) {
        lifecycleScope.launch {
            if (isInitialLoad) {
                showEmptyContent(isLoading = true)
            }

            val history = sharedViewModel.fetchHistoryForDevice(deviceId, !isInitialLoad)

            if (binding.swipeRefreshLayoutDetail.isRefreshing) {
                binding.swipeRefreshLayoutDetail.isRefreshing = false
            }

            if (history.isNullOrEmpty()) {
                showEmptyContent(isLoading = false)
            } else {
                masterHistoryData = history
                applyFilterAndRedrawCharts()
                updateSummaryCards(history.maxByOrNull { it.timestamp })
                binding.nestedScrollViewDetail.visibility = View.VISIBLE
            }
        }
    }

    private fun observeViewModel() {
        sharedViewModel.historyRefreshSuccess.observe(this) { isSuccess ->
            if (isSuccess == true) {
                if (binding.swipeRefreshLayoutDetail.isRefreshing) {
                    binding.swipeRefreshLayoutDetail.isRefreshing = false
                }
                ToastManager.show(this, "Detail berhasil diperbarui.")
                sharedViewModel.onHistoryRefreshSuccessShown()
            }
        }

        sharedViewModel.historyRefreshFailure.observe(this) { isFailure ->
            if (isFailure == true) {
                if (binding.swipeRefreshLayoutDetail.isRefreshing) {
                    binding.swipeRefreshLayoutDetail.isRefreshing = false
                }
                ToastManager.show(this, "Gagal memuat ulang. Menampilkan data offline.", android.widget.Toast.LENGTH_LONG)
                sharedViewModel.onHistoryRefreshFailureShown()
            }
        }

        sharedViewModel.isHistoryOffline.observe(this) { isOffline ->
            if (isOffline && !isInitialLoad) {
                if (binding.swipeRefreshLayoutDetail.isRefreshing) {
                    binding.swipeRefreshLayoutDetail.isRefreshing = false
                }
                ToastManager.show(this, "Mode offline. Menampilkan data yang tersimpan.")
            }
        }

        sharedViewModel.isLoading.observe(this) { isLoading ->
            if (!isLoading && binding.swipeRefreshLayoutDetail.isRefreshing) {
                binding.swipeRefreshLayoutDetail.isRefreshing = false
            }
        }
    }

    private fun showEmptyContent(isLoading: Boolean) {
        binding.nestedScrollViewDetail.visibility = View.VISIBLE
        binding.tvStatusDetail.visibility = View.GONE

        updateSummaryCards(null)
        masterHistoryData = emptyList()
        applyFilterAndRedrawCharts()

        if (!isLoading) {
            binding.tvStatusDetail.text = "Tidak ada data riwayat untuk perangkat ini."
            binding.tvStatusDetail.visibility = View.VISIBLE
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    override fun onPause() {
        super.onPause()
        deviceId?.let {
            val matrix = binding.chartWaterLevel.viewPortHandler.matrixTouch
            sharedViewModel.saveChartState(it, matrix, currentlyHighlightedTimestamp, currentlyHighlightedValue)
            Log.d(TAG, "onPause: State saved for device $it -> Highlight: $currentlyHighlightedTimestamp")
        }
    }

    private fun setupListeners() {
        binding.swipeRefreshLayoutDetail.setOnRefreshListener {
            isInitialLoad = false
            deviceId?.let {
                loadDataForDevice(it)
            }
        }

        val presetClickListener = View.OnClickListener { clickedView ->
            val newTimeRange = when (clickedView.id) {
                R.id.btnPreset7d -> "7d"
                R.id.btnPreset30d -> "30d"
                R.id.btnPreset90d -> "90d"
                else -> "all"
            }
            this.timeRange = newTimeRange
            sharedViewModel.historyTimeRange = newTimeRange
            this.selectedStartDate = null
            sharedViewModel.historySelectedStartDate = null
            this.selectedEndDate = null
            sharedViewModel.historySelectedEndDate = null

            Log.d(TAG, "Preset clicked: Clearing state for $deviceId")
            deviceId?.let { sharedViewModel.clearChartState(it) }

            updateUiFromViewModelState()
            applyFilterAndRedrawCharts()
        }
        binding.btnPreset7d.setOnClickListener(presetClickListener)
        binding.btnPreset30d.setOnClickListener(presetClickListener)
        binding.btnPreset90d.setOnClickListener(presetClickListener)
        binding.btnPresetAll.setOnClickListener(presetClickListener)

        binding.btnDateRange.setOnClickListener { showDateRangePicker() }

        binding.btnSort.setOnClickListener {
            deviceId?.let {
                val matrix = binding.chartWaterLevel.viewPortHandler.matrixTouch
                sharedViewModel.saveChartState(it, matrix, currentlyHighlightedTimestamp, currentlyHighlightedValue)
            }

            val newSortOrder = if (this.sortOrder == "ASC") "DESC" else "ASC"
            this.sortOrder = newSortOrder
            sharedViewModel.historySortOrder = newSortOrder
            Log.d(TAG, "Sort clicked: sort order is now $newSortOrder. State has been preserved.")

            updateUiFromViewModelState()
            sortExistingDataAndUpdateCharts()
        }

        chartInfos.forEach { info ->
            setupChartTouchListener(info.chart)
            val buttonId = "btnResetZoom${info.dataType.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }}"
            val resId = resources.getIdentifier(buttonId, "id", packageName)
            findViewById<ImageButton>(resId)?.setOnClickListener {
                Log.d(TAG, "Reset zoom clicked: Clearing state for $deviceId")
                info.chart.fitScreen()
                deviceId?.let { sharedViewModel.clearChartState(it) }
            }
        }
    }

    private fun applyFilterAndRedrawCharts() {
        if (masterHistoryData.isEmpty()){
            currentHistoryData = emptyList()
            sortExistingDataAndUpdateCharts()
            return
        }
        val filteredList = sharedViewModel.filterLocalDataByTimeRange(masterHistoryData, this.timeRange, this.selectedStartDate, this.selectedEndDate)
        currentHistoryData = filteredList
        sortExistingDataAndUpdateCharts()
    }

    private fun updateUiFromViewModelState() {
        when (this.timeRange) {
            "7d" -> updatePresetButtonStyles(R.id.btnPreset7d)
            "30d" -> updatePresetButtonStyles(R.id.btnPreset30d)
            "90d" -> updatePresetButtonStyles(R.id.btnPreset90d)
            "all" -> updatePresetButtonStyles(R.id.btnPresetAll)
            else -> updatePresetButtonStyles(-1)
        }
        if (this.selectedStartDate != null && this.selectedEndDate != null) {
            highlightDateButton(true)
            val sdfDisplay = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID"))
            sdfDisplay.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            val sdfApi = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val startDate = sdfApi.parse(this.selectedStartDate!!)
            val endDate = sdfApi.parse(this.selectedEndDate!!)
            binding.btnDateRange.text = if (startDate == endDate) {
                sdfDisplay.format(startDate)
            } else {
                "${sdfDisplay.format(startDate)} - ${sdfDisplay.format(endDate)}"
            }
        } else {
            highlightDateButton(false)
            binding.btnDateRange.text = "Pilih Tanggal"
        }
        binding.btnSort.setIconResource(if (this.sortOrder == "ASC") R.drawable.ic_sort_asc else R.drawable.ic_sort_desc)
        updateSortButtonHighlight()
    }

    private fun showDateRangePicker() {
        val picker = MaterialDatePicker.Builder.dateRangePicker().setTitleText("Pilih Rentang Tanggal").build()

        picker.addOnPositiveButtonClickListener { selection ->
            val sdfApi = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply{
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            }
            val startDate = sdfApi.format(Date(selection.first))
            val endDate = sdfApi.format(Date(selection.second))

            this.timeRange = ""
            sharedViewModel.historyTimeRange = ""
            this.selectedStartDate = startDate
            sharedViewModel.historySelectedStartDate = startDate
            this.selectedEndDate = endDate
            sharedViewModel.historySelectedEndDate = endDate

            Log.d(TAG, "Date range picked: Clearing state for $deviceId")
            deviceId?.let { sharedViewModel.clearChartState(it) }
            updateUiFromViewModelState()
            applyFilterAndRedrawCharts()
        }

        picker.addOnNegativeButtonClickListener {
            // Aksi untuk tombol batal
        }

        picker.show(supportFragmentManager, picker.toString())
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbarDetail)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
    }

    private fun highlightDateButton(isHighlighted: Boolean) {
        if (isHighlighted) {
            val colorPrimary = MaterialColors.getColor(this, R.attr.buttonPrimaryColor, Color.BLUE)
            binding.btnDateRange.backgroundTintList = ColorStateList.valueOf(colorPrimary)
            val colorOnPrimary = MaterialColors.getColor(this, R.attr.filterButtonTextColorChecked, Color.WHITE)
            binding.btnDateRange.setTextColor(colorOnPrimary)
            binding.btnDateRange.iconTint = ColorStateList.valueOf(colorOnPrimary)
        } else {
            val colorUnchecked = MaterialColors.getColor(this, R.attr.filterButtonBackgroundColorUnchecked, Color.GRAY)
            binding.btnDateRange.backgroundTintList = ColorStateList.valueOf(colorUnchecked)
            val textColorUnchecked = MaterialColors.getColor(this, R.attr.filterButtonTextColorUnchecked, Color.DKGRAY)
            binding.btnDateRange.setTextColor(textColorUnchecked)
            binding.btnDateRange.iconTint = ColorStateList.valueOf(textColorUnchecked)
        }
    }

    private fun initializeChartInfos() {
        chartInfos = listOf(
            ChartInfo(binding.chartWaterLevel, binding.layoutHighlightWaterLevel, binding.tvHighlightValueWaterLevel, binding.tvHighlightTimestampWaterLevel, "waterLevel", "cm", ContextCompat.getColor(this, R.color.purple_200)),
            ChartInfo(binding.chartTemp, binding.layoutHighlightTemp, binding.tvHighlightValueTemp, binding.tvHighlightTimestampTemp, "temp", "°C", Color.GREEN),
            ChartInfo(binding.chartRain, binding.layoutHighlightRain, binding.tvHighlightValueRain, binding.tvHighlightTimestampRain, "rain", "", Color.CYAN),
            ChartInfo(binding.chartTds, binding.layoutHighlightTds, binding.tvHighlightValueTds, binding.tvHighlightTimestampTds, "tds", "ppm", Color.YELLOW),
            ChartInfo(binding.chartTurbidity, binding.layoutHighlightTurbidity, binding.tvHighlightValueTurbidity, binding.tvHighlightTimestampTurbidity, "turbidity", "NTU", Color.MAGENTA)
        )
    }

    private fun updateSortButtonHighlight() {
        val colorPrimary = MaterialColors.getColor(this, R.attr.buttonPrimaryColor, Color.BLUE)
        val colorOnPrimary = MaterialColors.getColor(this, R.attr.filterButtonTextColorChecked, Color.WHITE)
        binding.btnSort.backgroundTintList = ColorStateList.valueOf(colorPrimary)
        binding.btnSort.iconTint = ColorStateList.valueOf(colorOnPrimary)
    }

    private fun updatePresetButtonStyles(checkedId: Int) {
        val buttons = listOf(binding.btnPreset7d, binding.btnPreset30d, binding.btnPreset90d, binding.btnPresetAll)
        val colorPrimary = MaterialColors.getColor(this, R.attr.buttonPrimaryColor, Color.BLUE)
        val colorTextActive = MaterialColors.getColor(this, R.attr.filterButtonTextColorChecked, Color.WHITE)
        val colorTextInactive = MaterialColors.getColor(this, R.attr.filterButtonTextColorUnchecked, Color.GRAY)

        for (button in buttons) {
            if (button.id == checkedId) {
                button.backgroundTintList = ColorStateList.valueOf(colorPrimary)
                button.setTextColor(colorTextActive)
            } else {
                button.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
                button.setTextColor(colorTextInactive)
            }
        }
    }

    private fun sortExistingDataAndUpdateCharts() {
        val state = deviceId?.let { sharedViewModel.getChartState(it) }

        if (state == null) {
            Log.d(TAG, "sortExistingDataAndUpdateCharts: No saved state found. Resetting view.")
            chartInfos.forEach { it.chart.fitScreen() }
            clearAllChartHighlights()
        } else {
            Log.d(TAG, "sortExistingDataAndUpdateCharts: Saved state found. Preserving view.")
        }

        val sortedData = if (sortOrder == "ASC") {
            currentHistoryData.sortedBy { it.timestamp }
        } else {
            currentHistoryData.sortedByDescending { it.timestamp }
        }
        currentHistoryData = sortedData
        val textColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, Color.WHITE)

        if (currentHistoryData.isEmpty()) {
            chartInfos.forEach {
                it.chart.clear()
                it.chart.invalidate()
            }
            currentlyHighlightedTimestamp = null
            currentlyHighlightedValue = null
            return
        }

        chartInfos.forEach { info ->
            setupSingleChart(info, textColor)
        }

        restoreChartState(state)
    }

    private fun setupSingleChart(info: ChartInfo, textColor: Int) {
        val entries = ArrayList<Entry>()
        currentHistoryData.forEachIndexed { index, sensorData ->
            val value: Float? = when (info.dataType) {
                "waterLevel" -> sensorData.water_level_cm
                "temp" -> sensorData.temperature_c
                "rain" -> sensorData.rainfall_value_raw?.toFloat()
                "tds" -> sensorData.tds_ppm
                "turbidity" -> sensorData.turbidity_ntu
                else -> null
            }
            if (value != null && !value.isNaN()) {
                entries.add(Entry(index.toFloat(), value, sensorData.timestamp))
            }
        }

        if (entries.isEmpty()) {
            info.chart.data = null
            info.chart.setNoDataText("Tidak ada data untuk ditampilkan")
            info.chart.invalidate()
            return
        }

        val dataSet = LineDataSet(entries, "").apply {
            color = info.color
            setDrawCircles(false)
            setDrawValues(false)
            lineWidth = 2.5f
            mode = LineDataSet.Mode.CUBIC_BEZIER
            setDrawHighlightIndicators(true)
            highLightColor = MaterialColors.getColor(this@DeviceDetailActivity, com.google.android.material.R.attr.colorPrimary, Color.BLUE)
            setDrawFilled(true)
            fillDrawable = ContextCompat.getDrawable(this@DeviceDetailActivity, R.drawable.chart_gradient)
        }

        info.chart.apply {
            data = LineData(dataSet)
            description.isEnabled = false
            legend.isEnabled = false
            axisLeft.gridColor = MaterialColors.getColor(this@DeviceDetailActivity, com.google.android.material.R.attr.dividerColor, Color.GRAY)
            axisLeft.textColor = textColor
            axisLeft.setDrawGridLines(true)
            axisLeft.setDrawAxisLine(false)
            axisRight.isEnabled = false
            xAxis.apply {
                this.textColor = textColor
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                valueFormatter = object: ValueFormatter() { override fun getFormattedValue(value: Float): String = "" }
                setDrawAxisLine(false)
                labelCount = 3
                isGranularityEnabled = true
                granularity = 1f
            }
            setXAxisRenderer(CustomXAxisRenderer(viewPortHandler, xAxis, getTransformer(axisLeft.axisDependency)))
            setOnChartValueSelectedListener(createSyncedChartListener())
            invalidate()
        }
    }

    private fun createSyncedChartListener(): OnChartValueSelectedListener {
        return object : OnChartValueSelectedListener {
            override fun onValueSelected(e: Entry, h: Highlight) {
                val selectedTimestamp = e.data as? String ?: return
                val selectedValue = e.y

                currentlyHighlightedTimestamp = selectedTimestamp
                currentlyHighlightedValue = selectedValue
                Log.d(TAG, "onValueSelected: New highlight set to $selectedTimestamp")

                chartInfos.forEach { info ->
                    var entryForChart: Entry? = null
                    val dataSet = info.chart.data?.getDataSetByIndex(0)
                    if (dataSet != null) {
                        for (i in 0 until dataSet.entryCount) {
                            val entry = dataSet.getEntryForIndex(i)
                            if (entry != null && entry.data as? String == selectedTimestamp) {
                                entryForChart = entry
                                break
                            }
                        }
                    }
                    if (entryForChart != null) {
                        info.chart.highlightValue(entryForChart.x, 0, false)
                        updateHighlightView(info, entryForChart.y, selectedTimestamp)
                    } else {
                        info.chart.highlightValue(null)
                        info.highlightLayout.visibility = View.INVISIBLE
                    }
                }
            }

            override fun onNothingSelected() {
                currentlyHighlightedTimestamp = null
                currentlyHighlightedValue = null
                clearAllChartHighlights()
                Log.d(TAG, "onNothingSelected: Highlight cleared.")
            }
        }
    }

    private fun restoreChartState(state: DeviceChartState?) {
        if (state == null) {
            Log.d(TAG, "restoreChartState: State is null, skipping restore.")
            return
        }
        Log.d(TAG, "restoreChartState: Attempting to restore state. Highlight: ${state.highlightedTimestamp}")

        val newMatrix = Matrix(state.zoomMatrix)
        chartInfos.forEach { info ->
            info.chart.viewPortHandler.refresh(newMatrix, info.chart, true)
        }

        val timestampToHighlight = state.highlightedTimestamp ?: return
        val valueToHighlight = state.highlightedValue ?: return

        var targetEntry: Entry? = null
        val chartToSearch = chartInfos.firstOrNull()?.chart
        val dataSet = chartToSearch?.data?.getDataSetByIndex(0)

        if (dataSet != null) {
            var closestEntry: Entry? = null
            var minDiff = Float.MAX_VALUE

            for (i in 0 until dataSet.entryCount) {
                val entry = dataSet.getEntryForIndex(i)
                if (entry.data as? String == timestampToHighlight) {
                    val diff = abs(entry.y - valueToHighlight)
                    if (diff < minDiff) {
                        minDiff = diff
                        closestEntry = entry
                    }
                }
            }
            if (minDiff < 0.01f) {
                targetEntry = closestEntry
            }
        }

        if (targetEntry != null) {
            Log.d(TAG, "restoreChartState: Target entry found! Highlighting value ${targetEntry.y}")
            currentlyHighlightedTimestamp = timestampToHighlight
            currentlyHighlightedValue = valueToHighlight
            chartInfos.forEach { info ->
                if (info.chart.data != null) {
                    info.chart.highlightValue(targetEntry.x, 0, false)
                    updateHighlightView(info, targetEntry.y, timestampToHighlight)
                }
            }
        } else {
            Log.d(TAG, "restoreChartState: Target entry NOT found for timestamp $timestampToHighlight")
            clearAllChartHighlights()
        }
    }

    private fun updateHighlightView(info: ChartInfo, value: Float, timestampRaw: String?) {
        if (timestampRaw == null) {
            info.highlightLayout.visibility = View.INVISIBLE
            return
        }
        val timestampMs = try {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
                .apply { timeZone = TimeZone.getTimeZone("UTC") }
                .parse(timestampRaw)?.time ?: 0L
        } catch (e: Exception) { 0L }

        val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))
        dateFormat.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        val valueText = if (info.dataType == "rain") {
            when (value.toInt()) {
                in 0..500 -> "Tidak Hujan"; in 501..1000 -> "Hujan Ringan"; else -> "Hujan Lebat"
            }
        } else { String.format(Locale.US, "%.1f %s", value, info.unit).trim() }

        info.valueView.text = valueText
        info.timestampView.text = dateFormat.format(Date(timestampMs))
        info.highlightLayout.visibility = View.VISIBLE
    }

    private fun updateSummaryCards(data: SensorData?) {
        binding.tvCurrentWaterLevel.text = data?.water_level_cm?.let { "%.1f cm".format(it) } ?: "-- cm"
        binding.tvCurrentTemperature.text = data?.temperature_c?.let { "%.1f °C".format(it) } ?: "-- °C"
        binding.tvCurrentTds.text = data?.tds_ppm?.let { "%.1f ppm".format(it) } ?: "-- ppm"
        binding.tvCurrentTurbidity.text = data?.turbidity_ntu?.let { "%.1f NTU".format(it) } ?: "-- NTU"
        binding.tvCurrentRainfall.text = when (data?.rainfall_value_raw) {
            null -> "---"; in 0..500 -> "Tidak Hujan"; in 501..1000 -> "Hujan Ringan"; else -> "Hujan Lebat"
        }
        val updateTimeString = getLastUpdateTimeString(data?.timestamp)
        binding.tvSummaryLastUpdate.text = if (updateTimeString != null) "Update: $updateTimeString" else ""
    }

    private fun setupChartTouchListener(chart: LineChart) {
        chart.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> binding.nestedScrollViewDetail.requestDisallowInterceptTouchEvent(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> binding.nestedScrollViewDetail.requestDisallowInterceptTouchEvent(false)
            }
            false
        }
    }

    private fun clearAllChartHighlights() {
        chartInfos.forEach { info ->
            info.chart.highlightValue(null)
            info.highlightLayout.visibility = View.INVISIBLE
        }
    }

    private fun getLastUpdateTimeString(timestamp: String?): String? {
        if (timestamp.isNullOrEmpty()) return null
        return try {
            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val outFormat = SimpleDateFormat("dd-MM-yyyy, HH:mm", Locale("id")).apply {
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            }
            outFormat.format(isoFormat.parse(timestamp)!!)
        } catch (e: Exception) {
            null
        }
    }

    class CustomXAxisRenderer(viewPortHandler: ViewPortHandler, xAxis: XAxis, trans: Transformer) : XAxisRenderer(viewPortHandler, xAxis, trans) {
        override fun drawLabel(c: Canvas, formattedLabel: String, x: Float, y: Float, anchor: MPPointF, angleDegrees: Float) {
            val lines = formattedLabel.split("\n")
            if (lines.size > 1) {
                val lineHeight = mAxisLabelPaint.fontMetrics.descent - mAxisLabelPaint.fontMetrics.ascent
                Utils.drawXAxisValue(c, lines[0], x, y, mAxisLabelPaint, anchor, angleDegrees)
                Utils.drawXAxisValue(c, lines[1], x, y + lineHeight, mAxisLabelPaint, anchor, angleDegrees)
            } else {
                super.drawLabel(c, formattedLabel, x, y, anchor, angleDegrees)
            }
        }
    }
}