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

package com.hmx.ide.actions.sidebar

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.hmx.ide.R
import com.hmx.ide.fragments.sidebar.SidebarNotificationsFragment
import kotlin.reflect.KClass

/** Sidebar action which shows messages produced by the IDE. */
class NotificationsSidebarAction(context: Context, override val order: Int) :
  AbstractSidebarAction() {

  companion object {
    const val ID = "ide.editor.sidebar.notifications"
  }

  override val id: String = ID
  override val fragmentClass: KClass<out Fragment> = SidebarNotificationsFragment::class

  init {
    label = context.getString(R.string.hmx_sidebar_notifications)
    icon = ContextCompat.getDrawable(context, R.drawable.ic_bell)
  }
}
