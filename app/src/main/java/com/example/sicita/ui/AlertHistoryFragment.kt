package com.example.sicita.ui

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.sicita.R
import com.example.sicita.data.models.Alert
import com.example.sicita.databinding.FragmentAlertHistoryBinding
import com.example.sicita.utils.ToastManager
import com.google.android.material.color.MaterialColors
import com.google.android.material.datepicker.MaterialDatePicker
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*

class AlertHistoryFragment : Fragment() {

    private var _binding: FragmentAlertHistoryBinding? = null
    private val binding get() = _binding!!
    private lateinit var alertAdapter: AlertHistoryAdapter
    private val sharedViewModel: SharedViewModel by lazy {
        val factory = ViewModelFactory(requireActivity().application)
        ViewModelProvider(requireActivity(), factory)[SharedViewModel::class.java]
    }

    private var deviceId: String? = null
    private var deviceName: String? = null

    private val sdfApi = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private val sdfPicker = SimpleDateFormat("yyyy-MM-dd", Locale.US)


    private var masterAlertList: List<Alert> = emptyList()
    private var isInitialLoad = true

    private var currentSortOrder = "DESC"
    private var currentTimeRange: String? = "all"
    private var currentStartDate: String? = null
    private var currentEndDate: String? = null

    private val alertTypes by lazy { arrayOf("Semua Tipe", "Banjir", "Kenaikan Cepat", "Kualitas Air") }
    private val alertLevels by lazy { arrayOf("Semua Level", "Warning", "Critical") }
    private val alertStatuses by lazy { arrayOf("Semua Status", "Aktif", "Selesai") }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            deviceId = it.getString(ARG_DEVICE_ID)
            deviceName = it.getString(ARG_DEVICE_NAME)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAlertHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupFilters()
        loadFilterState()
        observeViewModel()

        binding.swipeRefreshLayoutHistory.post {
            binding.swipeRefreshLayoutHistory.isRefreshing = true
            fetchDataFromServer()
        }
    }

    private fun fetchDataFromServer() {
        deviceId?.let {
            sharedViewModel.loadAlertHistory(
                deviceId = it,
                alertType = null,
                severity = null,
                status = null,
                timeRange = "all",
                startDate = null,
                endDate = null,
                sortOrder = null
            )
        }
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private fun setupRecyclerView() {
        alertAdapter = AlertHistoryAdapter()
        binding.rvAlertHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.rvAlertHistory.adapter = alertAdapter
    }

    private fun setupFilters() {
        binding.swipeRefreshLayoutHistory.setOnRefreshListener {
            isInitialLoad = false
            fetchDataFromServer()
        }

        val dropdownLayout = R.layout.simple_dropdown_item
        binding.spinnerAlertType.setAdapter(ArrayAdapter(requireContext(), dropdownLayout, alertTypes))
        binding.spinnerAlertLevel.setAdapter(ArrayAdapter(requireContext(), dropdownLayout, alertLevels))
        binding.spinnerAlertStatus.setAdapter(ArrayAdapter(requireContext(), dropdownLayout, alertStatuses))

        binding.spinnerAlertType.onItemClickListener = android.widget.AdapterView.OnItemClickListener { _, _, _, _ ->
            deviceId?.let { sharedViewModel.saveAlertTypeFilter(it, binding.spinnerAlertType.text.toString()) }
            applyFilters()
        }
        binding.spinnerAlertLevel.onItemClickListener = android.widget.AdapterView.OnItemClickListener { _, _, _, _ ->
            deviceId?.let { sharedViewModel.saveAlertLevelFilter(it, binding.spinnerAlertLevel.text.toString()) }
            applyFilters()
        }
        binding.spinnerAlertStatus.onItemClickListener = android.widget.AdapterView.OnItemClickListener { _, _, _, _ ->
            deviceId?.let { sharedViewModel.saveAlertStatusFilter(it, binding.spinnerAlertStatus.text.toString()) }
            applyFilters()
        }

        binding.btnPreset7d.setOnClickListener { selectTimeRange("7d") }
        binding.btnPreset30d.setOnClickListener { selectTimeRange("30d") }
        binding.btnPreset90d.setOnClickListener { selectTimeRange("90d") }
        binding.btnPresetAll.setOnClickListener { selectTimeRange("all") }

        binding.btnDateRange.setOnClickListener { showDateRangePicker() }

        binding.btnSort.setOnClickListener {
            currentSortOrder = if (currentSortOrder == "DESC") "ASC" else "DESC"
            deviceId?.let { sharedViewModel.saveAlertSortOrder(it, currentSortOrder) }
            updateSortButtonIcon()
            applyFilters()
        }
    }

    fun resetFilters() {
        binding.spinnerAlertType.setText(alertTypes[0], false)
        binding.spinnerAlertLevel.setText(alertLevels[0], false)
        binding.spinnerAlertStatus.setText(alertStatuses[0], false)

        deviceId?.let {
            sharedViewModel.saveAlertTypeFilter(it, alertTypes[0])
            sharedViewModel.saveAlertLevelFilter(it, alertLevels[0])
            sharedViewModel.saveAlertStatusFilter(it, alertStatuses[0])
        }

        selectTimeRange("all")

        ToastManager.show(requireContext(), "Filter telah direset.")
    }

    private fun loadFilterState() {
        deviceId?.let { devId ->
            currentSortOrder = sharedViewModel.getAlertSortOrder(devId)
            currentTimeRange = sharedViewModel.getAlertTimeRange(devId)
            currentStartDate = sharedViewModel.getAlertStartDate(devId)
            currentEndDate = sharedViewModel.getAlertEndDate(devId)

            binding.spinnerAlertType.setText(sharedViewModel.getAlertTypeFilter(devId), false)
            binding.spinnerAlertLevel.setText(sharedViewModel.getAlertLevelFilter(devId), false)
            binding.spinnerAlertStatus.setText(sharedViewModel.getAlertStatusFilter(devId), false)

            updateSortButtonIcon()
            updateDateFilterHighlights()
        }
    }

    private fun applyFilters() {
        val calendar = Calendar.getInstance()
        val now = calendar.timeInMillis

        val startDateMillis = when (currentTimeRange) {
            "7d" -> { calendar.add(Calendar.DAY_OF_YEAR, -7); calendar.timeInMillis }
            "30d" -> { calendar.add(Calendar.DAY_OF_YEAR, -30); calendar.timeInMillis }
            "90d" -> { calendar.add(Calendar.DAY_OF_YEAR, -90); calendar.timeInMillis }
            else -> currentStartDate?.let { sdfPicker.parse(it)?.time } ?: Long.MIN_VALUE
        }

        val endDateMillis = if (currentTimeRange != null && currentTimeRange != "all" && currentTimeRange != "custom") {
            now
        } else {
            currentEndDate?.let {
                val date = sdfPicker.parse(it)
                val cal = Calendar.getInstance().apply { time = date }
                cal.add(Calendar.DAY_OF_YEAR, 1)
                cal.timeInMillis
            } ?: Long.MAX_VALUE
        }

        val selectedType = binding.spinnerAlertType.text.toString()
        val selectedLevel = binding.spinnerAlertLevel.text.toString()
        val selectedStatus = binding.spinnerAlertStatus.text.toString()

        val filteredList = masterAlertList.filter { alert ->
            val typeToFilterApi = when (selectedType) {
                "Kenaikan Cepat" -> "rapid_rise"
                "Kualitas Air" -> "critical_water_quality"
                "Banjir" -> "flood"
                else -> null
            }

            val typeMatch = typeToFilterApi == null || alert.alertType == typeToFilterApi
            val levelMatch = (selectedLevel == "Semua Level") || alert.severity.equals(selectedLevel, ignoreCase = true)
            val statusMatch = when (selectedStatus) {
                "Semua Status" -> true
                "Aktif" -> alert.isActive
                "Selesai" -> !alert.isActive
                else -> true
            }
            val alertTimeMillis = try { sdfApi.parse(alert.triggeredAt)?.time ?: 0 } catch (e: Exception) { 0 }
            val dateMatch = alertTimeMillis in startDateMillis until endDateMillis

            typeMatch && levelMatch && statusMatch && dateMatch
        }

        val sortedList = if (currentSortOrder == "ASC") {
            filteredList.sortedBy { it.triggeredAt }
        } else {
            filteredList.sortedByDescending { it.triggeredAt }
        }

        binding.tvNoData.visibility = if (sortedList.isEmpty()) View.VISIBLE else View.GONE
        binding.rvAlertHistory.visibility = if (sortedList.isEmpty()) View.GONE else View.VISIBLE

        alertAdapter.submitList(sortedList) {
            if (sortedList.isNotEmpty()) {
                binding.rvAlertHistory.scrollToPosition(0)
            }
        }
    }

    private fun selectTimeRange(range: String) {
        currentTimeRange = range
        currentStartDate = null
        currentEndDate = null

        deviceId?.let {
            sharedViewModel.saveAlertTimeRange(it, range)
            sharedViewModel.saveAlertStartDate(it, null)
            sharedViewModel.saveAlertEndDate(it, null)
        }

        binding.btnDateRange.text = "Pilih Tanggal"
        updateDateFilterHighlights()
        applyFilters()
    }

    private fun showDateRangePicker() {
        val datePicker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Pilih Tanggal")
            .build()

        datePicker.addOnPositiveButtonClickListener { selection ->
            currentTimeRange = "custom"
            val startDate = Date(selection.first)
            val endDate = Date(selection.second)
            currentStartDate = sdfPicker.format(startDate)
            currentEndDate = sdfPicker.format(endDate)

            deviceId?.let {
                sharedViewModel.saveAlertTimeRange(it, "custom")
                sharedViewModel.saveAlertStartDate(it, currentStartDate)
                sharedViewModel.saveAlertEndDate(it, currentEndDate)
            }

            val sdfDisplay = SimpleDateFormat("d MMMM yyyy", Locale("id", "ID"))
            binding.btnDateRange.text = if (currentStartDate == currentEndDate) {
                sdfDisplay.format(startDate)
            } else {
                "${sdfDisplay.format(startDate)} - ${sdfDisplay.format(endDate)}"
            }

            updateDateFilterHighlights()
            applyFilters()
        }

        datePicker.addOnNegativeButtonClickListener {
            // Aksi untuk tombol "Batal"
        }

        datePicker.show(childFragmentManager, "DATE_PICKER")
    }

    private fun updateDateFilterHighlights() {
        val colorPrimary = MaterialColors.getColor(requireContext(), R.attr.buttonPrimaryColor, Color.BLUE)
        val colorTextActive = MaterialColors.getColor(requireContext(), R.attr.filterButtonTextColorChecked, Color.WHITE)
        val colorTextInactive = MaterialColors.getColor(requireContext(), R.attr.filterButtonTextColorUnchecked, Color.GRAY)
        val colorUncheckedBg = MaterialColors.getColor(requireContext(), R.attr.filterButtonBackgroundColorUnchecked, Color.WHITE)

        val presetButtons = mapOf(
            "7d" to binding.btnPreset7d, "30d" to binding.btnPreset30d,
            "90d" to binding.btnPreset90d, "all" to binding.btnPresetAll
        )

        for ((range, button) in presetButtons) {
            if (currentTimeRange == range) {
                button.backgroundTintList = ColorStateList.valueOf(colorPrimary)
                button.setTextColor(colorTextActive)
            } else {
                button.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
                button.setTextColor(colorTextInactive)
            }
        }

        val isDateRangeActive = currentTimeRange == "custom"
        if (isDateRangeActive) {
            binding.btnDateRange.backgroundTintList = ColorStateList.valueOf(colorPrimary)
            binding.btnDateRange.setTextColor(colorTextActive)
            binding.btnDateRange.iconTint = ColorStateList.valueOf(colorTextActive)

            if (currentStartDate != null && currentEndDate != null) {
                val sdfDisplay = SimpleDateFormat("d MMMM yyyy", Locale("id", "ID"))
                val startDate = sdfPicker.parse(currentStartDate!!)
                val endDate = sdfPicker.parse(currentEndDate!!)
                binding.btnDateRange.text = if (currentStartDate == currentEndDate) {
                    sdfDisplay.format(startDate)
                } else {
                    "${sdfDisplay.format(startDate)} - ${sdfDisplay.format(endDate)}"
                }
            }
        } else {
            binding.btnDateRange.backgroundTintList = ColorStateList.valueOf(colorUncheckedBg)
            binding.btnDateRange.setTextColor(colorTextInactive)
            binding.btnDateRange.iconTint = ColorStateList.valueOf(colorTextInactive)
            binding.btnDateRange.text = "Pilih Tanggal"
        }
    }

    private fun updateSortButtonIcon() {
        if (currentSortOrder == "DESC") {
            binding.btnSort.icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_sort_asc)
        } else {
            binding.btnSort.icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_sort_desc)
        }
        updateSortButtonHighlight()
    }

    private fun updateSortButtonHighlight() {
        val colorPrimary = MaterialColors.getColor(requireContext(), R.attr.buttonPrimaryColor, Color.BLUE)
        val colorOnPrimary = MaterialColors.getColor(requireContext(), R.attr.filterButtonTextColorChecked, Color.WHITE)

        binding.btnSort.backgroundTintList = ColorStateList.valueOf(colorPrimary)
        binding.btnSort.iconTint = ColorStateList.valueOf(colorOnPrimary)
    }

    private fun observeViewModel() {
        sharedViewModel.alertHistory.observe(viewLifecycleOwner) { alertsFromApi ->
            if (binding.swipeRefreshLayoutHistory.isRefreshing) {
                binding.swipeRefreshLayoutHistory.isRefreshing = false
                if (!isInitialLoad && isNetworkAvailable(requireContext())) {
                    ToastManager.show(requireContext(), "Alert berhasil diperbarui.")
                } else if (!isInitialLoad && !isNetworkAvailable(requireContext())) {
                    ToastManager.show(requireContext(), "Gagal memuat ulang. Menampilkan data offline.", android.widget.Toast.LENGTH_LONG)
                }
            }
            isInitialLoad = false

            masterAlertList = alertsFromApi ?: emptyList()
            applyFilters()
        }

        sharedViewModel.historyError.observe(viewLifecycleOwner) { errorMessage ->
            if (binding.swipeRefreshLayoutHistory.isRefreshing) {
                binding.swipeRefreshLayoutHistory.isRefreshing = false
            }
            errorMessage?.let {
                ToastManager.show(requireContext(), it, android.widget.Toast.LENGTH_LONG)
                binding.tvNoData.text = it
                binding.tvNoData.visibility = View.VISIBLE
                binding.rvAlertHistory.visibility = View.GONE
            }
        }
    }

    fun startCsvExportProcess() {
        showCsvTypeSelectionDialog()
    }

    private fun showCsvTypeSelectionDialog() {
        AlertDialog.Builder(requireContext(), R.style.App_Theme_AlertDialog)
            .setTitle("Ekspor CSV (Langkah 1/4): Pilih Tipe Alert")
            .setItems(alertTypes) { _, which ->
                val selectedType = alertTypes[which]
                showCsvLevelSelectionDialog(selectedType)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showCsvLevelSelectionDialog(selectedType: String) {
        AlertDialog.Builder(requireContext(), R.style.App_Theme_AlertDialog)
            .setTitle("Ekspor CSV (Langkah 2/4): Pilih Level Alert")
            .setItems(alertLevels) { _, which ->
                val selectedLevel = alertLevels[which]
                showCsvStatusSelectionDialog(selectedType, selectedLevel)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showCsvStatusSelectionDialog(selectedType: String, selectedLevel: String) {
        AlertDialog.Builder(requireContext(), R.style.App_Theme_AlertDialog)
            .setTitle("Ekspor CSV (Langkah 3/4): Pilih Status Alert")
            .setItems(alertStatuses) { _, which ->
                val selectedStatus = alertStatuses[which]
                showCsvTimeRangeDialog(selectedType, selectedLevel, selectedStatus)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showCsvTimeRangeDialog(type: String, level: String, status: String) {
        val options = arrayOf("7 Hari Terakhir", "30 Hari Terakhir", "90 Hari Terakhir", "Semua Riwayat", "Pilih Rentang Tanggal...")
        AlertDialog.Builder(requireContext(), R.style.App_Theme_AlertDialog)
            .setTitle("Ekspor CSV (Langkah 4/4): Pilih Rentang Waktu")
            .setItems(options) { _, which ->
                val calendar = Calendar.getInstance()
                val now = calendar.time
                var startDate: Date?
                var endDate: Date? = now

                when (which) {
                    0 -> { // 7 Days
                        calendar.add(Calendar.DAY_OF_YEAR, -7)
                        startDate = calendar.time
                        generateAndExportCsv(type, level, status, startDate, endDate)
                    }
                    1 -> { // 30 Days
                        calendar.add(Calendar.DAY_OF_YEAR, -30)
                        startDate = calendar.time
                        generateAndExportCsv(type, level, status, startDate, endDate)
                    }
                    2 -> { // 90 Days
                        calendar.add(Calendar.DAY_OF_YEAR, -90)
                        startDate = calendar.time
                        generateAndExportCsv(type, level, status, startDate, endDate)
                    }
                    3 -> { // All
                        startDate = null
                        endDate = null
                        generateAndExportCsv(type, level, status, startDate, endDate)
                    }
                    4 -> { // Custom Date Range
                        showDatePickerForCsvExport(type, level, status)
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showDatePickerForCsvExport(type: String, level: String, status: String) {
        val picker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Pilih Rentang Tanggal Ekspor")
            .build()

        picker.addOnPositiveButtonClickListener { selection ->
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            cal.timeInMillis = selection.second
            cal.add(Calendar.DAY_OF_YEAR, 1)

            val startDate = Date(selection.first)
            val endDate = cal.time
            generateAndExportCsv(type, level, status, startDate, endDate)
        }

        picker.addOnNegativeButtonClickListener {
            // Aksi untuk tombol "Batal"
        }

        picker.show(childFragmentManager, "DATE_PICKER_EXPORT")
    }

    private fun generateAndExportCsv(type: String, level: String, status: String, startDate: Date?, endDate: Date?) {
        val filteredList = masterAlertList.filter { alert ->
            val typeApi = when (type) {
                "Kenaikan Cepat" -> "rapid_rise"
                "Kualitas Air" -> "critical_water_quality"
                "Banjir" -> "flood"
                else -> null
            }
            val typeMatch = typeApi == null || alert.alertType == typeApi
            val levelMatch = (level == "Semua Level") || alert.severity.equals(level, ignoreCase = true)
            val statusMatch = when (status) {
                "Aktif" -> alert.isActive
                "Selesai" -> !alert.isActive
                else -> true
            }

            val alertTime = try { sdfApi.parse(alert.triggeredAt) } catch (e: Exception) { null }
            val dateMatch = alertTime != null &&
                    (startDate == null || alertTime.after(startDate)) &&
                    (endDate == null || alertTime.before(endDate))

            typeMatch && levelMatch && statusMatch && dateMatch
        }

        if (filteredList.isEmpty()) {
            ToastManager.show(requireContext(), "Tidak ada data untuk diekspor dengan filter ini.")
            return
        }

        try {
            val fileName = "RiwayatAlert_${deviceName}_${System.currentTimeMillis()}.csv"
            val file = File(requireContext().getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), fileName)

            FileWriter(file).use { writer ->
                writer.append("Waktu Mulai,Waktu Selesai,Tipe,Level,Status,Pesan\n")

                filteredList.forEach { alert ->
                    val triggerTime = formatTimestampForCsv(alert.triggeredAt)
                    val resolvedTime = formatTimestampForCsv(alert.resolvedAt)
                    val alertTypeFormatted = when (alert.alertType) {
                        "flood" -> "Banjir"
                        "rapid_rise" -> "Kenaikan Cepat"
                        "critical_water_quality" -> "Kualitas Air"
                        else -> alert.alertType
                    }
                    val statusText = if (alert.isActive) "Aktif" else "Selesai"
                    val message = "\"${alert.message.replace("\"", "\"\"")}\""

                    writer.append("$triggerTime,$resolvedTime,$alertTypeFormatted,${alert.severity},$statusText,$message\n")
                }
            }

            val uri = FileProvider.getUriForFile(requireContext(), "${requireContext().packageName}.provider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                setType("text/csv")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Bagikan/Simpan CSV"))

        } catch (e: Exception) {
            Log.e("AlertHistoryFragment", "Error exporting to CSV", e)
            ToastManager.show(requireContext(), "Gagal mengekspor CSV: ${e.message}")
        }
    }

    private fun formatTimestampForCsv(isoString: String?): String {
        if (isoString.isNullOrBlank()) return ""
        return try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault()).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val outputFormat = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale("id", "ID")).apply {
                timeZone = TimeZone.getDefault()
            }
            val date = inputFormat.parse(isoString)
            date?.let { outputFormat.format(it) } ?: ""
        } catch (e: Exception) {
            isoString
        }
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_DEVICE_ID = "device_id"
        private const val ARG_DEVICE_NAME = "device_name"

        @JvmStatic
        fun newInstance(deviceId: String, deviceName: String) =
            AlertHistoryFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_DEVICE_ID, deviceId)
                    putString(ARG_DEVICE_NAME, deviceName)
                }
            }
    }
}