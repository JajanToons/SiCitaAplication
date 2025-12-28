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
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.example.sicita.R
import com.example.sicita.adapter.UserManagementAdapter
import com.example.sicita.data.models.User
import com.example.sicita.utils.ToastManager

class ManageAccountsFragment : Fragment() {

    private val viewModel: UserManagementViewModel by viewModels()
    private val sharedViewModel: SharedViewModel by activityViewModels()

    private lateinit var adminAdapter: UserManagementAdapter
    private lateinit var activeUserAdapter: UserManagementAdapter
    private lateinit var pendingUserAdapter: UserManagementAdapter
    private lateinit var swipeRefreshLayout: SwipeRefreshLayout
    private lateinit var loadingOverlay: View
    private lateinit var tvAdminCount: TextView
    private lateinit var tvActiveUserCount: TextView
    private lateinit var tvPendingCount: TextView
    private lateinit var tvSearchStatus: TextView
    private lateinit var btnAddUser: Button

    private var fullAdminList: List<User> = emptyList()
    private var fullActiveUserList: List<User> = emptyList()
    private var fullPendingList: List<User> = emptyList()

    companion object {
        private const val ADD_USER_REQUEST_CODE = 101
        private const val EDIT_USER_REQUEST_CODE = 102
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_manage_accounts, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initializeViews(view)
        setupRecyclerViews(view)
        setupListeners()
        observeViewModel()
        viewModel.loadUsers()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == Activity.RESULT_OK && (requestCode == ADD_USER_REQUEST_CODE || requestCode == EDIT_USER_REQUEST_CODE)) {
            viewModel.loadUsers(isRefresh = false)
        }
    }

    private fun initializeViews(view: View) {
        swipeRefreshLayout = view.findViewById(R.id.swipeRefreshLayout)
        loadingOverlay = view.findViewById(R.id.loadingOverlay)
        tvAdminCount = view.findViewById(R.id.tvAdminCount)
        tvActiveUserCount = view.findViewById(R.id.tvActiveUserCount)
        tvPendingCount = view.findViewById(R.id.tvPendingCount)
        tvSearchStatus = view.findViewById(R.id.tvSearchStatus)
        btnAddUser = view.findViewById(R.id.btnAddUser)
    }

    private fun setupListeners() {
        // [PERBAIKAN] Menghapus pengecekan koneksi di sini.
        // Logika dipindahkan sepenuhnya ke ViewModel agar konsisten.
        swipeRefreshLayout.setOnRefreshListener {
            viewModel.loadUsers(isRefresh = true)
        }

        btnAddUser.setOnClickListener {
            val intent = Intent(requireContext(), AddUserActivity::class.java)
            startActivityForResult(intent, ADD_USER_REQUEST_CODE)
        }
    }

    private fun setupRecyclerViews(view: View) {
        val onApproveClicked: (User) -> Unit = { user ->
            showConfirmationDialog("Setujui Pengguna", "Apakah Anda yakin ingin menyetujui ${user.username}?") {
                viewModel.approveUser(user)
            }
        }
        val onDeleteClicked: (User) -> Unit = { user ->
            showConfirmationDialog("Hapus Pengguna", "Apakah Anda yakin ingin menghapus ${user.username}?") {
                viewModel.deleteUser(user)
            }
        }
        val onEditClicked: (User) -> Unit = { user ->
            val intent = Intent(requireContext(), EditUserActivity::class.java).apply {
                putExtra(EditUserActivity.EXTRA_USER, user)
            }
            startActivityForResult(intent, EDIT_USER_REQUEST_CODE)
        }

        val currentUserId = getCurrentUserId()

        adminAdapter = UserManagementAdapter(currentUserId, onApproveClicked, onDeleteClicked, onEditClicked)
        activeUserAdapter = UserManagementAdapter(currentUserId, onApproveClicked, onDeleteClicked, onEditClicked)
        pendingUserAdapter = UserManagementAdapter(currentUserId, onApproveClicked, onDeleteClicked, onEditClicked)

        view.findViewById<RecyclerView>(R.id.rvAdminUsers).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = adminAdapter
        }
        view.findViewById<RecyclerView>(R.id.rvActiveUsers).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = activeUserAdapter
        }
        view.findViewById<RecyclerView>(R.id.rvPendingUsers).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = pendingUserAdapter
        }
    }

    private fun observeViewModel() {
        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            btnAddUser.isEnabled = !isLoading
            adminAdapter.setLoadingState(isLoading)
            activeUserAdapter.setLoadingState(isLoading)
            pendingUserAdapter.setLoadingState(isLoading)
            if (!isLoading) {
                swipeRefreshLayout.isRefreshing = false
            }
        }

        viewModel.pullToRefreshSuccess.observe(viewLifecycleOwner) { isSuccess ->
            if (isSuccess == true) {
                ToastManager.show(requireContext(), "Kelola Akun berhasil diperbarui.")
                viewModel.onPullToRefreshSuccessShown()
            }
        }

        viewModel.pullToRefreshFailure.observe(viewLifecycleOwner) { isFailure ->
            if (isFailure == true) {
                ToastManager.show(requireContext(), "Gagal memuat ulang. Menampilkan data offline.", android.widget.Toast.LENGTH_LONG)
                viewModel.onPullToRefreshFailureShown()
            }
        }

        viewModel.adminUsers.observe(viewLifecycleOwner) { users ->
            fullAdminList = users
            filterAndDisplay()
            tvAdminCount.text = "Daftar Admin (Total: ${users.size})"
        }

        viewModel.activeUsers.observe(viewLifecycleOwner) { users ->
            fullActiveUserList = users
            filterAndDisplay()
            tvActiveUserCount.text = "Daftar Pengguna Aktif (Total: ${users.size})"
        }

        viewModel.pendingUsers.observe(viewLifecycleOwner) { users ->
            fullPendingList = users
            filterAndDisplay()
            tvPendingCount.text = "Akun Pending (Total: ${users.size})"
        }

        viewModel.toastMessage.observe(viewLifecycleOwner) { message ->
            message?.let {
                ToastManager.show(requireContext(), it)
                viewModel.onToastMessageShown()
            }
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                ToastManager.show(requireContext(), it, android.widget.Toast.LENGTH_LONG)
            }
        }

        sharedViewModel.searchQuery.observe(viewLifecycleOwner) { query ->
            tvSearchStatus.visibility = if (query.isNullOrBlank()) View.GONE else View.VISIBLE
            tvSearchStatus.text = "Hasil pencarian untuk: \"$query\""
            filterAndDisplay()
        }
    }

    private fun filterAndDisplay() {
        val query = sharedViewModel.searchQuery.value?.lowercase() ?: ""

        val filterPredicate: (User) -> Boolean = { user ->
            query.isBlank() || user.username.lowercase().contains(query) || user.email.lowercase().contains(query)
        }

        adminAdapter.submitList(fullAdminList.filter(filterPredicate))
        activeUserAdapter.submitList(fullActiveUserList.filter(filterPredicate))
        pendingUserAdapter.submitList(fullPendingList.filter(filterPredicate))
    }

    private fun getCurrentUserId(): Int {
        val sharedPref = requireActivity().getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        return sharedPref.getInt("user_id", -1)
    }

    private fun showConfirmationDialog(title: String, message: String, onConfirm: () -> Unit) {
        AlertDialog.Builder(requireContext(), R.style.App_Theme_AlertDialog)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Ya") { _, _ -> onConfirm() }
            .setNegativeButton("Batal", null)
            .show()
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