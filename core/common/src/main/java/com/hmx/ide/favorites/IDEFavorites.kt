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

package com.hmx.ide.favorites

import android.content.Context
import org.json.JSONArray
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Persistent list of files which the user marked as favorites.
 *
 * Only absolute file paths are stored. Entries whose file no longer exists are dropped when the
 * list is read, so deleting or renaming a file never leaves a broken entry in the panel.
 */
object IDEFavorites {

  private const val PREFS_NAME = "hmx_ide_favorites"
  private const val KEY_PATHS = "paths"

  private val paths = ArrayList<String>()
  private val observers = CopyOnWriteArrayList<(List<File>) -> Unit>()

  private var appContext: Context? = null
  private var loaded = false

  /** Initialize the store. Safe to call multiple times. */
  @JvmStatic
  @Synchronized
  fun init(context: Context) {
    appContext = context.applicationContext
    if (!loaded) {
      loaded = true
      load()
    }
  }

  /** Whether [file] is already a favorite. */
  @JvmStatic
  fun contains(file: File): Boolean {
    val absolute = file.absolutePath
    synchronized(paths) {
      return paths.any { it == absolute }
    }
  }

  /**
   * Add [file] to the favorites.
   *
   * @return `true` if the file was added, `false` if it was already present.
   */
  @JvmStatic
  fun add(file: File): Boolean {
    if (!file.isFile) {
      return false
    }

    val absolute = file.absolutePath
    val added = synchronized(paths) {
      if (paths.any { it == absolute }) {
        false
      } else {
        paths.add(absolute)
        true
      }
    }

    if (added) {
      save()
      dispatch()
    }
    return added
  }

  /** Remove [file] from the favorites. */
  @JvmStatic
  fun remove(file: File): Boolean {
    val absolute = file.absolutePath
    val removed = synchronized(paths) {
      paths.removeAll { it == absolute }
    }

    if (removed) {
      save()
      dispatch()
    }
    return removed
  }

  /** Toggle the favorite state of [file] and return the new state. */
  @JvmStatic
  fun toggle(file: File): Boolean {
    return if (contains(file)) {
      remove(file)
      false
    } else {
      add(file)
      true
    }
  }

  /** All favorite files which still exist on disk, newest first. */
  @JvmStatic
  fun all(): List<File> {
    val snapshot = synchronized(paths) { ArrayList(paths) }
    val files = snapshot.map { File(it) }.filter { it.isFile }
    return files.reversed()
  }

  /** Add an observer which is called whenever the favorite list changes. */
  @JvmStatic
  fun addObserver(observer: (List<File>) -> Unit) {
    observers.addIfAbsent(observer)
  }

  /** Remove a previously added observer. */
  @JvmStatic
  fun removeObserver(observer: (List<File>) -> Unit) {
    observers.remove(observer)
  }

  private fun dispatch() {
    val files = all()
    observers.forEach { observer ->
      try {
        observer(files)
      } catch (_: Throwable) {
        // an observer must never break the producer
      }
    }
  }

  private fun load() {
    val context = appContext ?: return
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getString(KEY_PATHS, null) ?: return

    try {
      val array = JSONArray(raw)
      synchronized(paths) {
        paths.clear()
        for (index in 0 until array.length()) {
          val path = array.optString(index, "")
          if (path.isNotEmpty()) {
            paths.add(path)
          }
        }
      }
    } catch (_: Throwable) {
      synchronized(paths) { paths.clear() }
    }
  }

  private fun save() {
    val context = appContext ?: return
    try {
      val array = JSONArray()
      synchronized(paths) { paths.forEach { array.put(it) } }
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_PATHS, array.toString())
        .apply()
    } catch (_: Throwable) {
      // Persistence is best effort.
    }
  }
}
