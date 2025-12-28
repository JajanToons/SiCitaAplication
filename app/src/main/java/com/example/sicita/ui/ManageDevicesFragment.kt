package com.example.sicita.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.sicita.R
import com.example.sicita.data.models.Device
import com.example.sicita.data.network.ApiClient
import com.example.sicita.databinding.FragmentManageDevicesBinding
import com.example.sicita.utils.ToastManager
import kotlinx.coroutines.launch

class ManageDevicesFragment : Fragment() {

    private var _binding: FragmentManageDevicesBinding? = null
    private val binding get() = _binding!!

    private lateinit var deviceAdapter: DeviceManagementAdapter
    private val sharedViewModel: SharedViewModel by activityViewModels()
    private var fullDeviceList: List<Device> = emptyList()

    private val deviceActivityLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            binding.swipeRefreshLayoutManageDevices.isRefreshing = true
            getToken()?.let { sharedViewModel.fetchInitialData(it, forceRefresh = true) }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentManageDevicesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupListeners()
        observeViewModel()

        getToken()?.let { sharedViewModel.fetchInitialData(it, forceRefresh = true) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun observeViewModel() {
        sharedViewModel.devices.observe(viewLifecycleOwner) { devices ->
            if (devices != null) {
                this.fullDeviceList = devices
                filterAndDisplay()
                binding.tvDeviceCount.text = "Total ${devices.size} perangkat terdaftar."
            }
        }

        sharedViewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.btnAddDevice.isEnabled = !isLoading

            if (!isLoading) {
                if (binding.swipeRefreshLayoutManageDevices.isRefreshing) {
                    binding.swipeRefreshLayoutManageDevices.isRefreshing = false
                }
            }
        }

        sharedViewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                ToastManager.show(requireContext(), it, android.widget.Toast.LENGTH_LONG)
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

        sharedViewModel.pullToRefreshSuccess.observe(viewLifecycleOwner) { isSuccess ->
            if (isSuccess == true) {
                ToastManager.show(requireContext(), "Kelola Alat berhasil diperbarui.")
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

    private fun setupRecyclerView() {
        deviceAdapter = DeviceManagementAdapter(
            devices = mutableListOf(),
            onEditClicked = { device ->
                val intent = Intent(requireContext(), AddDeviceActivity::class.java).apply {
                    val existingIds = sharedViewModel.devices.value
                        ?.map { it.device_id }
                        ?.filter { it != device.device_id }
                        ?: listOf()
                    putExtra("DEVICE_TO_EDIT", device)
                    putStringArrayListExtra("EXISTING_DEVICE_IDS", ArrayList(existingIds))
                }
                deviceActivityLauncher.launch(intent)
            },
            onDeleteClicked = { device ->
                showDeleteConfirmationDialog(device)
            }
        )
        binding.rvManageDevices.layoutManager = LinearLayoutManager(requireContext())
        binding.rvManageDevices.adapter = deviceAdapter
    }

    private fun setupListeners() {
        binding.btnAddDevice.setOnClickListener {
            val intent = Intent(requireContext(), AddDeviceActivity::class.java).apply {
                val existingIds = sharedViewModel.devices.value?.map { it.device_id } ?: listOf()
                putStringArrayListExtra("EXISTING_DEVICE_IDS", ArrayList(existingIds))
            }
            deviceActivityLauncher.launch(intent)
        }

        binding.swipeRefreshLayoutManageDevices.setOnRefreshListener {
            getToken()?.let { token ->
                sharedViewModel.fetchInitialData(token, forceRefresh = true, isPullToRefresh = true)
            } ?: run {
                ToastManager.show(requireContext(), "Sesi tidak valid.")
                binding.swipeRefreshLayoutManageDevices.isRefreshing = false
            }
        }
    }

    private fun filterAndDisplay() {
        val query = sharedViewModel.searchQuery.value
        val listToShow = if (query.isNullOrBlank()) {
            fullDeviceList
        } else {
            val queryLower = query.lowercase()
            fullDeviceList.filter { device ->
                (device.device_id.lowercase().contains(queryLower)) ||
                        (device.name?.lowercase()?.contains(queryLower) ?: false) ||
                        (device.location?.lowercase()?.contains(queryLower) ?: false)
            }
        }
        deviceAdapter.updateDevices(listToShow)
    }

    private fun showDeleteConfirmationDialog(device: Device) {
        AlertDialog.Builder(requireContext(), R.style.App_Theme_AlertDialog)
            .setTitle("Hapus Perangkat")
            .setMessage("Apakah Anda yakin ingin menghapus perangkat '${device.name ?: device.device_id}'?")
            .setIcon(R.drawable.ic_delete)
            .setPositiveButton("Hapus") { _, _ ->
                deleteDevice(device)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun deleteDevice(device: Device) {
        if (!isNetworkAvailable(requireContext())) {
            ToastManager.show(requireContext(), "Gagal menghapus. Tidak ada koneksi internet.")
            return
        }

        lifecycleScope.launch {
            sharedViewModel.setLoading(true)
            try {
                val token = getToken()
                if (token == null) {
                    ToastManager.show(requireContext(), "Sesi tidak valid.")
                    sharedViewModel.setLoading(false)
                    return@launch
                }
                val response = ApiClient.apiService.deleteDevice("Bearer $token", device.device_id)
                if (response.isSuccessful) {
                    ToastManager.show(requireContext(), "Perangkat berhasil dihapus.")
                    getToken()?.let { refreshedToken ->
                        sharedViewModel.fetchInitialData(refreshedToken, forceRefresh = true)
                    } ?: run {
                        ToastManager.show(requireContext(), "Sesi berakhir, gagal memuat ulang.")
                        sharedViewModel.setLoading(false)
                    }
                } else {
                    val errorMsg = response.errorBody()?.string() ?: "Gagal menghapus perangkat."
                    ToastManager.show(requireContext(), "Error: $errorMsg", android.widget.Toast.LENGTH_LONG)
                    sharedViewModel.setLoading(false)
                }
            } catch (e: Exception) {
                ToastManager.show(requireContext(), "Gagal menghapus perangkat: ${e.message}")
                sharedViewModel.setLoading(false)
            }
        }
    }

    private fun getToken(): String? {
        return activity?.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)?.getString("jwt_token", null)
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}