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
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.lifecycleScope
import com.hmx.ide.R
import com.hmx.ide.adapters.SearchListAdapter
import com.hmx.ide.databinding.FragmentSidebarSearchBinding
import com.hmx.ide.fragments.FragmentWithBinding
import com.hmx.ide.interfaces.IEditorHandler
import com.hmx.ide.projects.IProjectManager
import com.hmx.ide.search.ProjectSearchEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Search-in-files panel shown in the editor sidebar.
 *
 * Mirrors the Acode search panel: a query field, case/whole-word/regex toggles, a result
 * summary and a grouped result list. The actual search runs on [ProjectSearchEngine] and is
 * debounced and cancellable.
 */
class SidebarSearchFragment :
  FragmentWithBinding<FragmentSidebarSearchBinding>(FragmentSidebarSearchBinding::inflate) {

  private var searchJob: Job? = null
  private var adapter: SearchListAdapter? = null

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)

    adapter = SearchListAdapter(emptyMap(),
      { file -> openFile(file, null) },
      { match -> openFile(match.file, match) })
    binding.results.adapter = adapter

    binding.query.doAfterTextChanged { scheduleSearch() }
    binding.caseSensitive.setOnCheckedChangeListener { _, _ -> scheduleSearch() }
    binding.wholeWord.setOnCheckedChangeListener { _, _ -> scheduleSearch() }
    binding.regex.setOnCheckedChangeListener { _, _ -> scheduleSearch() }

    updateEmptyState()
  }

  override fun onDestroyView() {
    searchJob?.cancel()
    searchJob = null
    adapter = null
    super.onDestroyView()
  }

  private fun scheduleSearch() {
    searchJob?.cancel()

    val query = binding.query.text?.toString().orEmpty()
    if (query.isBlank()) {
      adapter?.let { binding.results.adapter = it }
      binding.summary.text = ""
      updateEmptyState()
      return
    }

    searchJob = viewLifecycleOwner.lifecycleScope.launch {
      delay(250)
      search(query)
    }
  }

  private suspend fun search(query: String) {
    val root = currentProjectDir()
    if (root == null || !root.isDirectory) {
      adapter?.let { binding.results.adapter = it }
      binding.summary.text = ""
      binding.empty.text = getString(R.string.hmx_search_empty)
      updateEmptyState()
      return
    }

    binding.empty.isVisible = false
    binding.summary.text = getString(R.string.hmx_searching)

    val results = try {
      ProjectSearchEngine.search(
        root = root,
        query = query,
        caseSensitive = binding.caseSensitive.isChecked,
        wholeWord = binding.wholeWord.isChecked,
        useRegex = binding.regex.isChecked
      )
    } catch (cancel: kotlinx.coroutines.CancellationException) {
      throw cancel
    } catch (_: Throwable) {
      binding.summary.text = getString(R.string.hmx_search_failed)
      binding.empty.text = getString(R.string.hmx_search_failed)
      updateEmptyState()
      return
    }

    val matches = results.values.sumOf { it.size }
    binding.summary.text = getString(R.string.hmx_search_results, matches, results.size)

    val newAdapter = SearchListAdapter(results,
      { file -> openFile(file, null) },
      { match -> openFile(match.file, match) })
    adapter = newAdapter
    binding.results.adapter = newAdapter

    binding.empty.text = getString(R.string.hmx_search_no_results)
    updateEmptyState()
  }

  private fun updateEmptyState() {
    val count = binding.results.adapter?.itemCount ?: 0
    binding.empty.isVisible = count == 0
  }

  private fun currentProjectDir(): File? {
    return runCatching { IProjectManager.getInstance().projectDir }.getOrNull()
  }

  private fun openFile(file: File, match: com.hmx.ide.models.SearchResult?) {
    val handler = activity as? IEditorHandler ?: return
    handler.openFileAndSelect(file, match)
    (requireActivity().findViewById<View>(R.id.editor_drawerLayout) as? DrawerLayout)
      ?.closeDrawer(androidx.core.view.GravityCompat.START)
  }
}
