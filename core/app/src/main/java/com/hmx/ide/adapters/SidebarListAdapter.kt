/*
 *  This file is part of HMX IDE (based on AndroidIDE).
 *
 *  HMX IDE is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  HMX IDE is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with HMX IDE.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hmx.ide.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.hmx.ide.databinding.LayoutSidebarItemBinding

/**
 * A single row in one of the sidebar panels (search, favorites, notifications, plugins).
 *
 * The adapter is intentionally presentation only: all behaviour is provided by the callbacks so
 * that every panel can reuse the same row layout.
 */
data class SidebarListItem(
  val id: String,
  val title: String,
  val subtitle: String? = null,
  @DrawableRes val icon: Int? = null,
  @ColorInt val iconTint: Int? = null,
  val onClick: (() -> Unit)? = null,
  val onLongClick: (() -> Unit)? = null
)

/** Adapter used by the sidebar panels to render [SidebarListItem]s. */
class SidebarListAdapter : ListAdapter<SidebarListItem, SidebarListAdapter.VH>(DIFF) {

  companion object {
    private val DIFF = object : DiffUtil.ItemCallback<SidebarListItem>() {
      override fun areItemsTheSame(oldItem: SidebarListItem, newItem: SidebarListItem): Boolean {
        return oldItem.id == newItem.id
      }

      override fun areContentsTheSame(oldItem: SidebarListItem, newItem: SidebarListItem): Boolean {
        return oldItem == newItem
      }
    }
  }

  override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
    return VH(LayoutSidebarItemBinding.inflate(LayoutInflater.from(parent.context), parent, false))
  }

  override fun onBindViewHolder(holder: VH, position: Int) {
    val item = getItem(position)
    val binding = holder.binding

    binding.title.text = item.title
    binding.subtitle.text = item.subtitle.orEmpty()
    binding.subtitle.visibility = if (item.subtitle.isNullOrEmpty()) {
      android.view.View.GONE
    } else {
      android.view.View.VISIBLE
    }

    if (item.icon != null) {
      binding.icon.setImageResource(item.icon)
      binding.icon.visibility = android.view.View.VISIBLE
    } else {
      binding.icon.visibility = android.view.View.GONE
    }

    if (item.iconTint != null) {
      binding.icon.setColorFilter(item.iconTint)
    } else {
      binding.icon.clearColorFilter()
    }

    binding.root.setOnClickListener { item.onClick?.invoke() }
    binding.root.setOnLongClickListener {
      val handler = item.onLongClick ?: return@setOnLongClickListener false
      handler()
      true
    }
  }

  class VH(val binding: LayoutSidebarItemBinding) : RecyclerView.ViewHolder(binding.root)
}
