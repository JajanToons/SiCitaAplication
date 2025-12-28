package com.example.sicita.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.sicita.R
import com.example.sicita.data.models.User
import com.google.android.material.button.MaterialButton
import java.util.Locale

class UserManagementAdapter(
    private val currentUserId: Int,
    private val onApproveClicked: (User) -> Unit,
    private val onDeleteClicked: (User) -> Unit,
    private val onEditClicked: (User) -> Unit
) : ListAdapter<User, RecyclerView.ViewHolder>(UserDiffCallback()) {

    private var isCurrentlyLoading: Boolean = false

    companion object {
        private const val VIEW_TYPE_PENDING = 1
        private const val VIEW_TYPE_ACTIVE_USER = 2
        private const val VIEW_TYPE_ADMIN = 3
    }

    fun setLoadingState(isLoading: Boolean) {
        isCurrentlyLoading = isLoading
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        val user = getItem(position)
        return when {
            !user.is_active -> VIEW_TYPE_PENDING
            user.role.equals("admin", ignoreCase = true) -> VIEW_TYPE_ADMIN
            else -> VIEW_TYPE_ACTIVE_USER
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_PENDING -> {
                val view = inflater.inflate(R.layout.item_manage_user_pending, parent, false)
                PendingUserViewHolder(view)
            }
            VIEW_TYPE_ADMIN -> {
                val view = inflater.inflate(R.layout.item_manage_user_admin, parent, false)
                AdminViewHolder(view)
            }
            else -> {
                val view = inflater.inflate(R.layout.item_manage_user_active, parent, false)
                ActiveUserViewHolder(view)
            }
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val user = getItem(position)
        when (holder) {
            is PendingUserViewHolder -> holder.bind(user, onApproveClicked, onDeleteClicked, isCurrentlyLoading)
            is AdminViewHolder -> holder.bind(user, currentUserId)
            is ActiveUserViewHolder -> holder.bind(user, currentUserId, onEditClicked, onDeleteClicked, isCurrentlyLoading)
        }
    }

    class PendingUserViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvUserId: TextView = view.findViewById(R.id.tvUserId)
        private val tvUsername: TextView = view.findViewById(R.id.tvUsername)
        private val tvEmail: TextView = view.findViewById(R.id.tvUserEmail)
        private val tvRole: TextView = view.findViewById(R.id.tvUserRole)
        private val btnApprove: MaterialButton = view.findViewById(R.id.btnApprove)
        private val btnDelete: MaterialButton = view.findViewById(R.id.btnDelete)

        fun bind(user: User, onApprove: (User) -> Unit, onDelete: (User) -> Unit, isLoading: Boolean) {
            tvUserId.text = user.id.toString()
            tvUsername.text = user.username
            tvEmail.text = user.email
            tvRole.text = user.role.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

            btnApprove.isEnabled = !isLoading
            btnDelete.isEnabled = !isLoading
            btnApprove.alpha = if (isLoading) 0.5f else 1.0f
            btnDelete.alpha = if (isLoading) 0.5f else 1.0f

            btnApprove.setOnClickListener { onApprove(user) }
            btnDelete.setOnClickListener { onDelete(user) }
        }
    }

    class ActiveUserViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvUserId: TextView = view.findViewById(R.id.tvUserId)
        private val tvUsername: TextView = view.findViewById(R.id.tvUsername)
        private val tvEmail: TextView = view.findViewById(R.id.tvUserEmail)
        private val btnEdit: ImageButton = view.findViewById(R.id.btnEdit)
        private val btnDelete: ImageButton = view.findViewById(R.id.btnDelete)

        fun bind(user: User, currentUserId: Int, onEdit: (User) -> Unit, onDelete: (User) -> Unit, isLoading: Boolean) {
            tvUserId.text = user.id.toString()
            tvUsername.text = user.username
            tvEmail.text = user.email

            val isCurrentUser = user.id == currentUserId
            val canInteract = !isCurrentUser && !isLoading

            btnEdit.isEnabled = canInteract
            btnDelete.isEnabled = canInteract
            btnEdit.alpha = if (canInteract) 1.0f else 0.4f
            btnDelete.alpha = if (canInteract) 1.0f else 0.4f

            if (canInteract) {
                btnEdit.setOnClickListener { onEdit(user) }
                btnDelete.setOnClickListener { onDelete(user) }
            } else {
                btnEdit.setOnClickListener(null)
                btnDelete.setOnClickListener(null)
            }
        }
    }

    class AdminViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvUserId: TextView = view.findViewById(R.id.tvUserId)
        private val tvUsername: TextView = view.findViewById(R.id.tvUsername)
        private val tvEmail: TextView = view.findViewById(R.id.tvUserEmail)

        fun bind(user: User, currentUserId: Int) {
            tvUserId.text = user.id.toString()
            tvUsername.text = if (user.id == currentUserId) "${user.username} (Anda)" else user.username
            tvEmail.text = user.email
        }
    }
}

class UserDiffCallback : DiffUtil.ItemCallback<User>() {
    override fun areItemsTheSame(oldItem: User, newItem: User): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: User, newItem: User): Boolean {
        return oldItem == newItem
    }
}