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
import androidx.core.widget.doAfterTextChanged
import com.hmx.ide.R
import com.hmx.ide.adapters.SidebarListAdapter
import com.hmx.ide.adapters.SidebarListItem
import com.hmx.ide.databinding.FragmentSidebarPluginsBinding
import com.hmx.ide.fragments.FragmentWithBinding

/**
 * Sidebar panel listing the capabilities which are compiled into this build.
 *
 * HMX IDE (like AndroidIDE) does not load external plugins, so this panel reports the built-in
 * language and tooling capabilities instead of pretending to install third party code. All entries
 * are backed by real modules of the application.
 */
class SidebarPluginsFragment :
  FragmentWithBinding<FragmentSidebarPluginsBinding>(FragmentSidebarPluginsBinding::inflate) {

  private val adapter = SidebarListAdapter()

  private data class Capability(val title: Int, val description: Int, val icon: Int)

  private val capabilities = listOf(
    Capability(
      R.string.hmx_plugin_java, R.string.hmx_plugin_java_desc, R.drawable.ic_search_file),
    Capability(
      R.string.hmx_plugin_kotlin, R.string.hmx_plugin_kotlin_desc, R.drawable.ic_search_file),
    Capability(
      R.string.hmx_plugin_xml, R.string.hmx_plugin_xml_desc, R.drawable.ic_folder),
    Capability(
      R.string.hmx_plugin_treesitter, R.string.hmx_plugin_treesitter_desc, R.drawable.ic_search),
    Capability(
      R.string.hmx_plugin_gradle, R.string.hmx_plugin_gradle_desc, R.drawable.ic_folder),
    Capability(
      R.string.hmx_plugin_git, R.string.hmx_plugin_git_desc, R.drawable.ic_folder),
    Capability(
      R.string.hmx_plugin_editor, R.string.hmx_plugin_editor_desc, R.drawable.ic_settings),
    Capability(
      R.string.hmx_plugin_templates, R.string.hmx_plugin_templates_desc, R.drawable.ic_add)
  )

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)

    binding.list.adapter = adapter
    binding.list.itemAnimator?.changeDuration = 0

    binding.query.doAfterTextChanged { render(it?.toString().orEmpty()) }
    render("")
  }

  override fun onDestroyView() {
    binding.list.adapter = null
    super.onDestroyView()
  }

  private fun render(query: String) {
    val filter = query.trim()
    val visible = if (filter.isEmpty()) {
      capabilities
    } else {
      capabilities.filter { capability ->
        getString(capability.title).contains(filter, ignoreCase = true) ||
          getString(capability.description).contains(filter, ignoreCase = true)
      }
    }

    adapter.submitList(visible.map { capability ->
      SidebarListItem(
        id = getString(capability.title),
        title = getString(capability.title),
        subtitle = getString(capability.description),
        icon = capability.icon
      )
    })

    val empty = visible.isEmpty()
    binding.empty.isVisible = empty
    binding.list.isVisible = !empty
  }
}
