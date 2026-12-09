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

package com.hmx.ide.fragments.sidebar

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import com.google.android.material.color.MaterialColors
import com.hmx.ide.R
import com.hmx.ide.adapters.SidebarListAdapter
import com.hmx.ide.adapters.SidebarListItem
import com.hmx.ide.databinding.FragmentSidebarNotificationsBinding
import com.hmx.ide.fragments.FragmentWithBinding
import com.hmx.ide.notifications.IDENotification
import com.hmx.ide.notifications.IDENotificationType
import com.hmx.ide.notifications.IDENotifications
import com.hmx.ide.utils.flashSuccess
import java.text.DateFormat
import java.util.Date

/**
 * Sidebar panel showing messages produced by the IDE.
 *
 * The data comes from [IDENotifications], which is fed by the flashbar helpers used across the
 * application, so the panel always reflects real IDE events instead of placeholder content.
 */
class SidebarNotificationsFragment :
  FragmentWithBinding<FragmentSidebarNotificationsBinding>(
    FragmentSidebarNotificationsBinding::inflate) {

  private val adapter = SidebarListAdapter()

  private val observer: (List<IDENotification>) -> Unit = { entries ->
    if (isAdded) {
      requireActivity().runOnUiThread { render(entries) }
    }
  }

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)

    binding.list.adapter = adapter
    binding.list.itemAnimator?.changeDuration = 0

    binding.clear.setOnClickListener {
      IDENotifications.clear()
      flashSuccess(R.string.hmx_notifications_cleared)
    }

    IDENotifications.addObserver(observer)
    render(IDENotifications.all())
  }

  override fun onDestroyView() {
    IDENotifications.removeObserver(observer)
    binding.list.adapter = null
    super.onDestroyView()
  }

  private fun render(entries: List<IDENotification>) {
    val dateFormat = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)

    adapter.submitList(entries.map { entry ->
      SidebarListItem(
        id = entry.id.toString(),
        title = entry.message,
        subtitle = dateFormat.format(Date(entry.timestamp)),
        icon = iconFor(entry.type),
        iconTint = tintFor(entry.type)
      )
    })

    val empty = entries.isEmpty()
    binding.emptyContainer.isVisible = empty
    binding.list.isVisible = !empty
    binding.clear.isVisible = !empty
  }

  private fun iconFor(type: IDENotificationType): Int {
    return when (type) {
      IDENotificationType.ERROR, IDENotificationType.WARNING -> R.drawable.ic_error
      IDENotificationType.SUCCESS -> R.drawable.ic_check_circle
      IDENotificationType.INFO -> R.drawable.ic_info
    }
  }

  private fun tintFor(type: IDENotificationType): Int {
    val attr = when (type) {
      IDENotificationType.ERROR, IDENotificationType.WARNING -> com.google.android.material.R.attr.colorError
      IDENotificationType.SUCCESS -> com.google.android.material.R.attr.colorPrimary
      IDENotificationType.INFO -> com.google.android.material.R.attr.colorOnSurfaceVariant
    }
    return MaterialColors.getColor(binding.root, attr)
  }
}
