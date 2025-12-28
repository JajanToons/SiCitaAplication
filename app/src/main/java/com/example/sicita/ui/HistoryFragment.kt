package com.example.sicita.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.sicita.R
import com.example.sicita.data.models.Device
import com.example.sicita.data.models.SensorData
import com.example.sicita.databinding.FragmentHistoryBinding
import com.example.sicita.utils.ToastManager
import com.google.android.material.color.MaterialColors
import com.google.android.material.datepicker.MaterialDatePicker
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!

    private val sharedViewModel: SharedViewModel by activityViewModels()

    private var deviceList: List<Device> = emptyList()
    private var masterHistoryData: List<SensorData> = emptyList()
    private var selectedDeviceId: String? = null

    private lateinit var historyAdapter: HistoryAdapter
    private var visibleColumns = booleanArrayOf(true, true, true, true, true)
    private val columnNames = arrayOf("Ketinggian Air", "Suhu", "Kekeruhan", "TDS", "Hujan")

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupListeners()
        observeViewModel()
        updateFilterUiState()

        sharedViewModel.loadInitialDataIfNeeded()
    }

    private fun observeViewModel() {
        sharedViewModel.devices.observe(viewLifecycleOwner) { devices ->
            if (devices.isNullOrEmpty()) return@observe

            this.deviceList = devices
            val deviceNames = devices.map { it.name ?: it.device_id }
            val adapter = ArrayAdapter(requireContext(), R.layout.dropdown_list_item, deviceNames)
            binding.spinnerDevices.setAdapter(adapter)

            val currentSelectedDevice = devices.find { it.device_id == sharedViewModel.selectedHistoryDeviceId }

            if (currentSelectedDevice != null) {
                selectedDeviceId = currentSelectedDevice.device_id
                binding.spinnerDevices.setText(currentSelectedDevice.name ?: currentSelectedDevice.device_id, false)
                binding.tvHistoryDescription.text = "Riwayat data untuk: ${currentSelectedDevice.name ?: currentSelectedDevice.device_id}"
                loadHistoryForDevice(currentSelectedDevice.device_id)
            } else if (selectedDeviceId == null && devices.isNotEmpty()) {
                val firstDevice = devices.first()
                selectedDeviceId = firstDevice.device_id
                sharedViewModel.setSelectedDeviceForHistory(firstDevice.device_id)
                binding.spinnerDevices.setText(firstDevice.name ?: firstDevice.device_id, false)
                binding.tvHistoryDescription.text = "Riwayat data untuk: ${firstDevice.name ?: firstDevice.device_id}"
                loadHistoryForDevice(firstDevice.device_id)
            }
        }

        sharedViewModel.searchQuery.observe(viewLifecycleOwner) { query ->
            binding.tvSearchStatus.visibility = if (query.isNullOrEmpty()) View.GONE else View.VISIBLE
            binding.tvSearchStatus.text = if (query.isNullOrEmpty()) "" else "Hasil pencarian untuk: \"$query\""
            updateDisplayFromData()
        }

        sharedViewModel.historyRefreshSuccess.observe(viewLifecycleOwner) { isSuccess ->
            if (isSuccess == true) {
                ToastManager.show(requireContext(), "Riwayat berhasil diperbarui")
                sharedViewModel.onHistoryRefreshSuccessShown()
            }
        }

        sharedViewModel.historyRefreshFailure.observe(viewLifecycleOwner) { isFailure ->
            if (isFailure == true) {
                ToastManager.show(requireContext(), "Gagal memuat ulang. Menampilkan data offline.", android.widget.Toast.LENGTH_LONG)
                sharedViewModel.onHistoryRefreshFailureShown()
            }
        }
    }

    private fun loadHistoryForDevice(deviceId: String, isPullToRefresh: Boolean = false) {
        lifecycleScope.launch {
            if (isPullToRefresh) {
                binding.swipeRefreshLayoutHistory.isRefreshing = true
            } else {
                showLoadingState(true)
            }

            val historyData = sharedViewModel.fetchHistoryForDevice(deviceId, isPullToRefresh)
            masterHistoryData = historyData ?: emptyList()
            updateDisplayFromData()

            if (isPullToRefresh) {
                binding.swipeRefreshLayoutHistory.isRefreshing = false
            } else {
                showLoadingState(false)
            }
        }
    }

    private fun setupRecyclerView() {
        historyAdapter = HistoryAdapter(emptyList())
        binding.rvHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHistory.adapter = historyAdapter
        historyAdapter.setVisibleColumns(visibleColumns)
    }

    private fun setupListeners() {
        binding.swipeRefreshLayoutHistory.setOnRefreshListener {
            selectedDeviceId?.let {
                loadHistoryForDevice(it, isPullToRefresh = true)
            } ?: run {
                binding.swipeRefreshLayoutHistory.isRefreshing = false
                ToastManager.show(requireContext(), "Pilih perangkat terlebih dahulu.")
            }
        }

        binding.spinnerDevices.setOnItemClickListener { parent, _, position, _ ->
            val selectedDeviceName = parent.getItemAtPosition(position).toString()
            val selectedDevice = deviceList.find { (it.name ?: it.device_id) == selectedDeviceName }

            selectedDevice?.let {
                if (it.device_id != selectedDeviceId) {
                    selectedDeviceId = it.device_id
                    sharedViewModel.setSelectedDeviceForHistory(it.device_id)
                    binding.tvHistoryDescription.text = "Riwayat data untuk: ${it.name ?: it.device_id}"
                    updateFilterUiState()
                    loadHistoryForDevice(it.device_id)
                }
            }
        }

        val presetClickListener = View.OnClickListener { clickedView ->
            val newPreset = when (clickedView.id) {
                R.id.btnPreset7d -> "7d"
                R.id.btnPreset30d -> "30d"
                R.id.btnPreset90d -> "90d"
                else -> "all"
            }
            sharedViewModel.tableTimeRange = newPreset
            sharedViewModel.tableSelectedStartDate = null
            sharedViewModel.tableSelectedEndDate = null
            updateFilterUiState()
            updateDisplayFromData()
        }
        binding.btnPreset7d.setOnClickListener(presetClickListener)
        binding.btnPreset30d.setOnClickListener(presetClickListener)
        binding.btnPreset90d.setOnClickListener(presetClickListener)
        binding.btnPresetAll.setOnClickListener(presetClickListener)

        binding.btnDateFilter.setOnClickListener { showDateRangePicker() }
        binding.btnViewColumns.setOnClickListener { showColumnSelectionDialog() }

        binding.btnSort.setOnClickListener {
            val currentSort = sharedViewModel.tableSortOrder
            sharedViewModel.tableSortOrder = if (currentSort == "ASC") "DESC" else "ASC"
            updateFilterUiState()
            updateDisplayFromData()
        }
        binding.btnExportCsv.setOnClickListener { showCsvColumnSelectionDialog() }
    }

    private fun updateDisplayFromData() {
        if (view == null) return

        val query = sharedViewModel.searchQuery.value
        val listToFilter = if (query.isNullOrBlank()) {
            masterHistoryData
        } else {
            val keywords = query.lowercase(Locale.getDefault()).split(' ').filter { it.isNotBlank() }
            masterHistoryData.filter { data ->
                val searchableRowString = buildString {
                    append(data.timestamp)
                    append(" ${data.water_level_cm ?: ""}")
                    append(" ${data.temperature_c ?: ""}")
                    append(" ${data.turbidity_ntu ?: ""}")
                    append(" ${data.tds_ppm ?: ""}")
                    append(" ${data.rainfall_value_raw ?: ""}")
                }.lowercase(Locale.getDefault())
                keywords.all { keyword -> searchableRowString.contains(keyword) }
            }
        }

        val timeFilteredList = sharedViewModel.filterLocalDataByTimeRange(
            listToFilter,
            sharedViewModel.tableTimeRange,
            sharedViewModel.tableSelectedStartDate,
            sharedViewModel.tableSelectedEndDate
        )

        val sortedList = if (sharedViewModel.tableSortOrder == "ASC") {
            timeFilteredList.sortedBy { it.timestamp }
        } else { // DESC
            timeFilteredList.sortedByDescending { it.timestamp }
        }

        historyAdapter.updateData(sortedList)

        if (sortedList.isEmpty()) {
            binding.rvHistory.visibility = View.GONE
            binding.tvNoData.text = if (query.isNullOrBlank()) "Tidak ada data untuk ditampilkan" else "Data tidak ditemukan"
            binding.tvNoData.visibility = View.VISIBLE
        } else {
            binding.rvHistory.visibility = View.VISIBLE
            binding.tvNoData.visibility = View.GONE
        }
    }

    private fun showLoadingState(isLoading: Boolean) {
        if (isLoading) {
            historyAdapter.updateData(emptyList())
            binding.rvHistory.visibility = View.GONE
            binding.tvNoData.text = "Sedang memuat data..."
            binding.tvNoData.visibility = View.VISIBLE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun showDateRangePicker() {
        val picker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Pilih Rentang Tanggal")
            .build()
        picker.addOnPositiveButtonClickListener { selection ->
            val sdfApi = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            }
            sharedViewModel.tableSelectedStartDate = sdfApi.format(Date(selection.first))
            sharedViewModel.tableSelectedEndDate = sdfApi.format(Date(selection.second))
            sharedViewModel.tableTimeRange = ""
            updateFilterUiState()
            updateDisplayFromData()
        }
        picker.addOnNegativeButtonClickListener {
            // Aksi untuk tombol batal
        }
        picker.show(parentFragmentManager, "DATE_RANGE_PICKER")
    }

    private fun updateFilterUiState() {
        if (_binding == null) return

        val isUsingDateRange = !sharedViewModel.tableSelectedStartDate.isNullOrEmpty()
        val currentPreset = sharedViewModel.tableTimeRange

        val checkedId = when {
            isUsingDateRange -> -1
            else -> when (currentPreset) {
                "7d" -> R.id.btnPreset7d
                "30d" -> R.id.btnPreset30d
                "90d" -> R.id.btnPreset90d
                else -> R.id.btnPresetAll
            }
        }
        updatePresetButtonStyles(checkedId)

        if (isUsingDateRange) {
            highlightDateButton(true)
            val sdfDisplay = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID"))
            val sdfApi = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val start = sdfApi.parse(sharedViewModel.tableSelectedStartDate!!)
            val end = sdfApi.parse(sharedViewModel.tableSelectedEndDate!!)
            binding.btnDateFilter.text = if (start == end) sdfDisplay.format(start) else "${sdfDisplay.format(start)} - ${sdfDisplay.format(end)}"
        } else {
            highlightDateButton(false)
            binding.btnDateFilter.text = "Pilih Tanggal"
        }

        binding.btnSort.setIconResource(if (sharedViewModel.tableSortOrder == "ASC") R.drawable.ic_sort_asc else R.drawable.ic_sort_desc)
        updateSortButtonHighlight()
    }

    private fun updatePresetButtonStyles(checkedId: Int) {
        val buttons = listOf(binding.btnPreset7d, binding.btnPreset30d, binding.btnPreset90d, binding.btnPresetAll)
        context?.let {
            val colorPrimary = MaterialColors.getColor(it, R.attr.buttonPrimaryColor, Color.BLUE)
            val colorTextActive = MaterialColors.getColor(it, R.attr.filterButtonTextColorChecked, Color.WHITE)
            val colorTextInactive = MaterialColors.getColor(it, R.attr.filterButtonTextColorUnchecked, Color.GRAY)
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
    }

    private fun highlightDateButton(isHighlighted: Boolean) {
        context?.let {
            if (isHighlighted) {
                val colorPrimary = MaterialColors.getColor(it, R.attr.buttonPrimaryColor, Color.BLUE)
                binding.btnDateFilter.backgroundTintList = ColorStateList.valueOf(colorPrimary)
                val colorOnPrimary = MaterialColors.getColor(it, R.attr.filterButtonTextColorChecked, Color.WHITE)
                binding.btnDateFilter.setTextColor(colorOnPrimary)
                binding.btnDateFilter.iconTint = ColorStateList.valueOf(colorOnPrimary)
            } else {
                val colorUnchecked = MaterialColors.getColor(it, R.attr.filterButtonBackgroundColorUnchecked, Color.GRAY)
                binding.btnDateFilter.backgroundTintList = ColorStateList.valueOf(colorUnchecked)
                val textColorUnchecked = MaterialColors.getColor(it, R.attr.filterButtonTextColorUnchecked, Color.DKGRAY)
                binding.btnDateFilter.setTextColor(textColorUnchecked)
                binding.btnDateFilter.iconTint = ColorStateList.valueOf(textColorUnchecked)
            }
        }
    }

    private fun updateSortButtonHighlight() {
        context?.let {
            val colorPrimary = MaterialColors.getColor(it, R.attr.buttonPrimaryColor, Color.BLUE)
            val colorOnPrimary = MaterialColors.getColor(it, R.attr.filterButtonTextColorChecked, Color.WHITE)
            binding.btnSort.backgroundTintList = ColorStateList.valueOf(colorPrimary)
            binding.btnSort.iconTint = ColorStateList.valueOf(colorOnPrimary)
        }
    }

    private fun showColumnSelectionDialog() {
        AlertDialog.Builder(requireContext(), R.style.App_Theme_AlertDialog)
            .setTitle("Tampilkan Kolom")
            .setMultiChoiceItems(columnNames, visibleColumns) { _, which, isChecked ->
                visibleColumns[which] = isChecked
            }
            .setPositiveButton("Terapkan") { dialog, _ ->
                updateHeaderVisibility()
                historyAdapter.setVisibleColumns(visibleColumns)
                dialog.dismiss()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun updateHeaderVisibility() {
        val headerViews = listOf(binding.headerWaterLevel, binding.headerTemperature, binding.headerTurbidity, binding.headerTds, binding.headerRainfall)
        visibleColumns.forEachIndexed { index, isVisible ->
            headerViews[index].visibility = if (isVisible) View.VISIBLE else View.GONE
        }
    }

    private fun showCsvColumnSelectionDialog() {
        val selectedColumns = booleanArrayOf(true, true, true, true, true)
        AlertDialog.Builder(requireContext(), R.style.App_Theme_AlertDialog)
            .setTitle("Langkah 1: Pilih Kolom Data")
            .setMultiChoiceItems(columnNames, selectedColumns) { _, which, isChecked ->
                selectedColumns[which] = isChecked
            }
            .setPositiveButton("Lanjut") { _, _ ->
                if (selectedColumns.none { it }) {
                    ToastManager.show(requireContext(), "Pilih setidaknya satu kolom.")
                } else {
                    showCsvTimeRangeDialog(selectedColumns)
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showCsvTimeRangeDialog(selectedColumns: BooleanArray) {
        val options = arrayOf("7 Hari Terakhir", "30 Hari Terakhir", "90 Hari Terakhir", "Semua Riwayat", "Pilih Rentang Tanggal...")
        AlertDialog.Builder(requireContext(), R.style.App_Theme_AlertDialog)
            .setTitle("Langkah 2: Pilih Rentang Waktu")
            .setItems(options) { _, which ->
                lifecycleScope.launch {
                    if (selectedDeviceId == null) {
                        ToastManager.show(requireContext(), "Pilih perangkat dahulu.")
                        return@launch
                    }
                    var dataToExport: List<SensorData>
                    when (which) {
                        0 -> dataToExport = sharedViewModel.getHistoryForExport(selectedDeviceId!!, "7d", null, null)
                        1 -> dataToExport = sharedViewModel.getHistoryForExport(selectedDeviceId!!, "30d", null, null)
                        2 -> dataToExport = sharedViewModel.getHistoryForExport(selectedDeviceId!!, "90d", null, null)
                        3 -> dataToExport = sharedViewModel.getHistoryForExport(selectedDeviceId!!, "all", null, null)
                        4 -> {
                            showDatePickerForCsvExport(selectedColumns)
                            return@launch
                        }
                        else -> { dataToExport = emptyList() }
                    }
                    if (dataToExport.isNotEmpty()) {
                        exportHistoryToCsv(dataToExport, selectedColumns)
                    } else {
                        ToastManager.show(requireContext(), "Tidak ada data untuk diekspor.")
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showDatePickerForCsvExport(selectedColumns: BooleanArray) {
        val picker = MaterialDatePicker.Builder.dateRangePicker().setTitleText("Pilih Rentang Tanggal Export").build()
        picker.addOnPositiveButtonClickListener { selection ->
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Jakarta") }
            lifecycleScope.launch {
                val deviceId = selectedDeviceId ?: return@launch
                val dataToExport = sharedViewModel.getHistoryForExport(
                    deviceId = deviceId,
                    timeRange = null,
                    startDate = sdf.format(Date(selection.first)),
                    endDate = sdf.format(Date(selection.second))
                )
                if (dataToExport.isNotEmpty()) {
                    exportHistoryToCsv(dataToExport, selectedColumns)
                } else {
                    ToastManager.show(requireContext(), "Tidak ada data untuk diekspor.")
                }
            }
        }
        picker.addOnNegativeButtonClickListener {
            // Aksi untuk tombol batal
        }
        picker.show(parentFragmentManager, "DATE_PICKER_EXPORT")
    }

    private fun exportHistoryToCsv(data: List<SensorData>, selectedColumns: BooleanArray) {
        try {
            val allHeaders = listOf("Water Level (cm)", "Temperature (°C)", "Turbidity (NTU)", "TDS (ppm)", "Rainfall (Raw)")
            val activeHeaders = mutableListOf("Timestamp")
            selectedColumns.forEachIndexed { index, isSelected ->
                if (isSelected) activeHeaders.add(allHeaders[index])
            }
            val csvHeader = activeHeaders.joinToString(",") + "\n"
            val fileName = "Riwayat_${selectedDeviceId}_${System.currentTimeMillis()}.csv"
            val csvDir = requireContext().getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            val file = File(csvDir, fileName)

            FileWriter(file).use { writer ->
                writer.append(csvHeader)
                data.forEach { d ->
                    val allValues = listOf(
                        d.water_level_cm?.toString() ?: "", d.temperature_c?.toString() ?: "",
                        d.turbidity_ntu?.toString() ?: "", d.tds_ppm?.toString() ?: "",
                        d.rainfall_value_raw?.toString() ?: ""
                    )
                    val rowValues = mutableListOf(d.timestamp)
                    selectedColumns.forEachIndexed { index, isSelected ->
                        if (isSelected) rowValues.add(allValues[index])
                    }
                    writer.append(rowValues.joinToString(",") + "\n")
                }
            }
            val uri = FileProvider.getUriForFile(requireContext(), "${requireContext().packageName}.provider", file)
            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(android.content.Intent.createChooser(intent, "Bagikan/Download CSV"))
        } catch (e: Exception) {
            Log.e("HistoryFragment", "Error exporting to CSV", e)
            ToastManager.show(requireContext(), "Gagal export CSV: ${e.message}")
        }
    }
}