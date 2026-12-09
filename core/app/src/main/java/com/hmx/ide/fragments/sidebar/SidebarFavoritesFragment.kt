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
import androidx.drawerlayout.widget.DrawerLayout
import com.hmx.ide.R
import com.hmx.ide.adapters.SidebarListAdapter
import com.hmx.ide.adapters.SidebarListItem
import com.hmx.ide.favorites.IDEFavorites
import com.hmx.ide.fragments.FragmentWithBinding
import com.hmx.ide.databinding.FragmentSidebarFavoritesBinding
import com.hmx.ide.interfaces.IEditorHandler
import com.hmx.ide.projects.IProjectManager
import com.hmx.ide.utils.flashSuccess
import java.io.File

/**
 * Sidebar panel listing the files the user marked as favorites.
 *
 * Tapping a favorite opens it in the editor. Long pressing removes it from the list.
 */
class SidebarFavoritesFragment :
  FragmentWithBinding<FragmentSidebarFavoritesBinding>(FragmentSidebarFavoritesBinding::inflate) {

  private val adapter = SidebarListAdapter()

  private val observer: (List<File>) -> Unit = { files ->
    if (isAdded) {
      requireActivity().runOnUiThread { render(files) }
    }
  }

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)
    IDEFavorites.init(requireContext())

    binding.list.adapter = adapter
    binding.list.itemAnimator?.changeDuration = 0

    IDEFavorites.addObserver(observer)
    render(IDEFavorites.all())
  }

  override fun onDestroyView() {
    IDEFavorites.removeObserver(observer)
    binding.list.adapter = null
    super.onDestroyView()
  }

  private fun render(files: List<File>) {
    val projectRoot = currentProjectDir()
    adapter.submitList(files.map { file ->
      SidebarListItem(
        id = file.absolutePath,
        title = file.name,
        subtitle = relativePath(file, projectRoot),
        icon = R.drawable.ic_star,
        onClick = { openFile(file) },
        onLongClick = {
          IDEFavorites.remove(file)
          flashSuccess(R.string.hmx_favorite_removed)
        }
      )
    })

    val empty = files.isEmpty()
    binding.emptyContainer.isVisible = empty
    binding.list.isVisible = !empty
  }

  private fun openFile(file: File) {
    val handler = activity as? IEditorHandler ?: return
    handler.openFileAndSelect(file, null)
    (requireActivity().findViewById<View>(R.id.editor_drawerLayout) as? DrawerLayout)
      ?.closeDrawer(androidx.core.view.GravityCompat.START)
  }

  private fun currentProjectDir(): File? {
    return runCatching { IProjectManager.getInstance().projectDir }.getOrNull()
  }

  private fun relativePath(file: File, root: File?): String {
    if (root == null) {
      return file.absolutePath
    }

    return runCatching { file.relativeTo(root).path }.getOrDefault(file.absolutePath)
  }
}
