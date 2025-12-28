package com.example.sicita.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.sicita.R
import com.example.sicita.data.local.AppDatabase
import com.example.sicita.data.local.FloodAlertEntity
import com.example.sicita.data.models.Device
import com.example.sicita.data.models.FloodAlertData
import com.example.sicita.data.models.SensorData
import com.example.sicita.data.network.SocketManager
import com.example.sicita.databinding.FragmentDashboardBinding
import com.example.sicita.utils.ToastManager
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.gson.Gson
import io.socket.client.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    private lateinit var deviceAdapter: DeviceAdapter
    private lateinit var socket: Socket

    private val sharedViewModel: SharedViewModel by lazy {
        val factory = ViewModelFactory(requireActivity().application)
        ViewModelProvider(requireActivity(), factory).get(SharedViewModel::class.java)
    }

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var deviceToOpenMap: Device? = null
    private var autoUpdateJob: Job? = null
    private var masterDeviceList = listOf<Device>()

    private val locationPermissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false)) {
            deviceToOpenMap?.let { getLastKnownLocationForMap(it) }
        } else {
            ToastManager.show(requireContext(), "Izin lokasi ditolak.")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupListeners()
        setupRealtimeSocket()
        observeViewModel()
        sharedViewModel.loadInitialDataIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        startAutoUpdate()
    }

    override fun onPause() {
        super.onPause()
        stopAutoUpdate()
    }

    private fun setupRecyclerView() {
        deviceAdapter = DeviceAdapter(
            mutableListOf(),
            onDetailClicked = { device ->
                val intent = Intent(requireContext(), DeviceDetailActivity::class.java).apply {
                    putExtra(DeviceDetailActivity.EXTRA_DEVICE_ID, device.device_id)
                    putExtra(DeviceDetailActivity.EXTRA_DEVICE_NAME, device.name)
                }
                startActivity(intent)
            },
            onLocationClicked = { device ->
                checkLocationPermissionsAndOpenMap(device)
            },
            onAlertHistoryClicked = { device ->
                val intent = Intent(requireContext(), AlertHistoryActivity::class.java).apply {
                    putExtra(AlertHistoryActivity.EXTRA_DEVICE_ID, device.device_id)
                    putExtra(AlertHistoryActivity.EXTRA_DEVICE_NAME, device.name ?: "Detail Perangkat")
                }
                startActivity(intent)
            }
        )

        // Logika untuk memilih LayoutManager berdasarkan ukuran layar
        val isTablet = resources.getBoolean(R.bool.isTablet)
        if (isTablet) {
            // Gunakan 2 kolom untuk tablet
            binding.rvDevices.layoutManager = GridLayoutManager(requireContext(), 2)
        } else {
            // Gunakan 1 kolom untuk ponsel
            binding.rvDevices.layoutManager = LinearLayoutManager(requireContext())
        }

        binding.rvDevices.adapter = deviceAdapter
        deviceAdapter.setLoading(true)
    }

    private fun setupListeners() {
        binding.swipeRefreshLayoutDashboard.setOnRefreshListener {
            val token = getToken()
            if (token != null) {
                sharedViewModel.fetchInitialData(token, forceRefresh = true, isPullToRefresh = true)
            } else {
                ToastManager.show(requireContext(), "Sesi tidak valid. Silakan login kembali.")
                binding.swipeRefreshLayoutDashboard.isRefreshing = false
            }
        }
    }

    private fun observeViewModel() {
        sharedViewModel.devices.observe(viewLifecycleOwner) { deviceList ->
            deviceAdapter.setLoading(false)
            if (deviceList != null) {
                masterDeviceList = deviceList
                filterAndDisplay()
            }
        }

        sharedViewModel.searchQuery.observe(viewLifecycleOwner) { query ->
            if (!query.isNullOrEmpty()) {
                binding.tvSearchStatus.visibility = View.VISIBLE
                binding.tvSearchStatus.text = "Hasil pencarian untuk: \"$query\""
            } else {
                binding.tvSearchStatus.visibility = View.GONE
            }
            filterAndDisplay()
        }

        sharedViewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            if (!isLoading && binding.swipeRefreshLayoutDashboard.isRefreshing) {
                binding.swipeRefreshLayoutDashboard.isRefreshing = false
            }
            if (isLoading && masterDeviceList.isEmpty()){
                deviceAdapter.setLoading(true)
            }
        }

        sharedViewModel.pullToRefreshSuccess.observe(viewLifecycleOwner) { isSuccess ->
            if (isSuccess == true) {
                ToastManager.show(requireContext(), "Data berhasil diperbarui.")
                sharedViewModel.onPullToRefreshSuccessShown()
            }
        }

        sharedViewModel.pullToRefreshFailure.observe(viewLifecycleOwner) { isFailure ->
            if (isFailure == true) {
                ToastManager.show(requireContext(), "Gagal memuat ulang. Menampilkan data offline.", android.widget.Toast.LENGTH_LONG)
                sharedViewModel.onPullToRefreshFailureShown()
            }
        }
    }

    private fun filterAndDisplay() {
        val sourceList = masterDeviceList
        val query = sharedViewModel.searchQuery.value
        val listToShow = if (query.isNullOrBlank()) {
            sourceList
        } else {
            val queryLower = query.trim().lowercase()
            sourceList.filter { device ->
                val deviceName = device.name?.trim()?.lowercase() ?: ""
                val locationName = device.location?.trim()?.lowercase() ?: ""
                deviceName.contains(queryLower) || locationName.contains(queryLower)
            }
        }
        deviceAdapter.updateDevices(listToShow)
    }

    private fun setupRealtimeSocket() {
        getToken()?.let { token ->
            if (::socket.isInitialized && socket.connected()) return
            socket = SocketManager.getSocket(token)
            socket.on("new_sensor_data") { args ->
                activity?.runOnUiThread {
                    try {
                        val data = Gson().fromJson(args[0].toString(), SensorData::class.java)
                        deviceAdapter.updateSensorData(data)
                    } catch (e: Exception) { Log.e("DashboardFragment", "Error parsing socket data", e) }
                }
            }
            socket.on("flood_alert") { args ->
                activity?.runOnUiThread {
                    try {
                        val alertData = Gson().fromJson(args[0].toString(), FloodAlertData::class.java)
                        if (alertData.deviceId != null && alertData.serverTimestamp != null && alertData.waterLevel_cm != null) {
                            deviceAdapter.incrementAlertCount(alertData.deviceId)
                            saveFloodAlertToLocalDb(alertData)
                        }
                    } catch (e: Exception) { Log.e("DashboardFragment", "Error parsing data peringatan banjir", e) }
                }
            }
            socket.connect()
        }
    }

    private fun saveFloodAlertToLocalDb(alertData: FloodAlertData) {
        if (alertData.deviceId == null || alertData.serverTimestamp == null || alertData.waterLevel_cm == null) return
        val newAlert = FloodAlertEntity(
            deviceId = alertData.deviceId,
            serverTimestamp = alertData.serverTimestamp,
            waterLevel_cm = alertData.waterLevel_cm
        )
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val db = AppDatabase.getDatabase(requireContext())
            db.floodAlertDao().insert(newAlert)
        }
    }

    private fun getToken(): String? {
        return activity?.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)?.getString("jwt_token", null)
    }

    private fun startAutoUpdate() {
        stopAutoUpdate()
        autoUpdateJob = viewLifecycleOwner.lifecycleScope.launch {
            while (isActive) {
                delay(10 * 60 * 1000L) // 10 menit
                getToken()?.let { token ->
                    if (isNetworkAvailable(requireContext())) {
                        sharedViewModel.fetchInitialData(token, forceRefresh = true)
                    }
                }
            }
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

    private fun stopAutoUpdate() {
        autoUpdateJob?.cancel()
        autoUpdateJob = null
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (::socket.isInitialized && socket.connected()) {
            socket.disconnect()
            socket.off("new_sensor_data")
            socket.off("flood_alert")
        }
        _binding = null
    }

    private fun checkLocationPermissionsAndOpenMap(device: Device) {
        this.deviceToOpenMap = device
        if (ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            getLastKnownLocationForMap(device)
        } else {
            locationPermissionRequest.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    private fun getLastKnownLocationForMap(device: Device) {
        if (ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) { return }
        fusedLocationClient.lastLocation.addOnSuccessListener {
            openMapWithDeviceLocation(device)
        }
    }

    private fun openMapWithDeviceLocation(device: Device) {
        val deviceLat = device.latitude
        val deviceLng = device.longitude
        if (deviceLat != null && deviceLng != null) {
            val gmmIntentUri = Uri.parse("geo:0,0?q=${deviceLat},${deviceLng}(${Uri.encode(device.name ?: "Lokasi Alat")})")
            val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
            if (mapIntent.resolveActivity(requireActivity().packageManager) != null) {
                startActivity(mapIntent)
            } else {
                ToastManager.show(requireContext(), "Tidak ada aplikasi peta yang terinstall.")
            }
        } else {
            ToastManager.show(requireContext(), "Koordinat lokasi alat tidak tersedia.")
        }
    }
}