package com.lsposed.adblocker.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.Switch
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.lsposed.adblocker.R
import com.lsposed.adblocker.data.AppInfo

/**
 * RecyclerView adapter for displaying installed apps with ad blocking toggle
 */
class AppListAdapter(
    private val onToggleBlocking: (AppInfo) -> Unit
) : ListAdapter<AppInfo, AppListAdapter.AppViewHolder>(AppDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_app_list, parent, false)
        return AppViewHolder(view, onToggleBlocking)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class AppViewHolder(
        itemView: View,
        private val onToggleBlocking: (AppInfo) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {

        private val iconView: ImageView = itemView.findViewById(R.id.app_icon)
        private val nameView: TextView = itemView.findViewById(R.id.app_name)
        private val packageView: TextView = itemView.findViewById(R.id.app_package)
        private val versionView: TextView = itemView.findViewById(R.id.app_version)
        private val categoryView: TextView = itemView.findViewById(R.id.app_category)
        private val priorityBadge: View = itemView.findViewById(R.id.priority_badge)
        private val switchView: Switch = itemView.findViewById(R.id.block_switch)

        fun bind(appInfo: AppInfo) {
            // Basic app info
            iconView.setImageDrawable(appInfo.icon)
            nameView.text = appInfo.label
            packageView.text = appInfo.packageName
            versionView.text = "v${appInfo.versionName}"
            categoryView.text = appInfo.getCategory()

            // Priority badge
            priorityBadge.visibility = if (appInfo.isHighPriority()) {
                View.VISIBLE
            } else {
                View.GONE
            }

            // Switch state
            switchView.isChecked = appInfo.isBlocked
            switchView.setOnCheckedChangeListener { _, isChecked ->
                onToggleBlocking(appInfo.copy(isBlocked = isChecked))
            }

            // Click listener for the whole item
            itemView.setOnClickListener {
                switchView.isChecked = !switchView.isChecked
            }

            // Long click listener for details
            itemView.setOnLongClickListener {
                showAppDetails(appInfo)
                true
            }
        }

        private fun showAppDetails(appInfo: AppInfo) {
            val context = itemView.context
            val message = context.getString(
                R.string.app_details_format,
                appInfo.label,
                appInfo.packageName,
                appInfo.versionName,
                appInfo.getCategory(),
                if (appInfo.hasAds()) "Yes" else "No",
                if (appInfo.isHighPriority()) "Yes" else "No"
            )

            androidx.appcompat.app.AlertDialog.Builder(context)
                .setTitle(R.string.app_details)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .setNeutralButton(R.string.whitelist) { _, _ ->
                    // TODO: Implement whitelist functionality
                }
                .show()
        }
    }

    private class AppDiffCallback : DiffUtil.ItemCallback<AppInfo>() {
        override fun areItemsTheSame(oldItem: AppInfo, newItem: AppInfo): Boolean {
            return oldItem.packageName == newItem.packageName
        }

        override fun areContentsTheSame(oldItem: AppInfo, newItem: AppInfo): Boolean {
            return oldItem == newItem
        }
    }
}
