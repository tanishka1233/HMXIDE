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

package com.hmx.ide.notifications

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.CopyOnWriteArrayList

/** Kind of an [IDENotification]. */
enum class IDENotificationType {
  INFO,
  SUCCESS,
  WARNING,
  ERROR,
}

/** A single notification shown in the IDE notification panel. */
data class IDENotification(
  val id: Long,
  val message: String,
  val type: IDENotificationType,
  val timestamp: Long,
)

/**
 * In-memory notification store for the IDE.
 *
 * The store is fed by the flashbar helpers ([com.hmx.ide.utils.flashMessage] and
 * friends) so the notification panel always shows real messages produced by the application
 * instead of placeholder content. Notifications are persisted so that they survive process
 * restarts.
 */
object IDENotifications {

  private const val PREFS_NAME = "hmx_ide_notifications"
  private const val KEY_ENTRIES = "entries"
  private const val MAX_ENTRIES = 100

  private val entries = ArrayList<IDENotification>()
  private val observers = CopyOnWriteArrayList<(List<IDENotification>) -> Unit>()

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

  /** Record a new notification. */
  @JvmStatic
  fun add(message: String?, type: IDENotificationType = IDENotificationType.INFO) {
    val text = message?.trim()
    if (text.isNullOrEmpty()) {
      return
    }

    val entry = IDENotification(
      id = System.nanoTime(),
      message = text,
      type = type,
      timestamp = System.currentTimeMillis()
    )

    val snapshot: List<IDENotification>
    synchronized(entries) {
      entries.add(0, entry)
      while (entries.size > MAX_ENTRIES) {
        entries.removeAt(entries.lastIndex)
      }
      snapshot = ArrayList(entries)
    }

    save()
    dispatch(snapshot)
  }

  /** All notifications, newest first. */
  @JvmStatic
  fun all(): List<IDENotification> {
    synchronized(entries) {
      return ArrayList(entries)
    }
  }

  /** Remove all notifications. */
  @JvmStatic
  fun clear() {
    synchronized(entries) {
      entries.clear()
    }
    save()
    dispatch(emptyList())
  }

  /** Add an observer which is called whenever the notification list changes. */
  @JvmStatic
  fun addObserver(observer: (List<IDENotification>) -> Unit) {
    observers.addIfAbsent(observer)
  }

  /** Remove a previously added observer. */
  @JvmStatic
  fun removeObserver(observer: (List<IDENotification>) -> Unit) {
    observers.remove(observer)
  }

  private fun dispatch(list: List<IDENotification>) {
    observers.forEach { observer ->
      try {
        observer(list)
      } catch (_: Throwable) {
        // an observer must never break the producer
      }
    }
  }

  private fun load() {
    val context = appContext ?: return
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getString(KEY_ENTRIES, null) ?: return

    try {
      val array = JSONArray(raw)
      synchronized(entries) {
        entries.clear()
        for (index in 0 until array.length()) {
          val obj = array.optJSONObject(index) ?: continue
          val message = obj.optString("message")
          if (message.isEmpty()) {
            continue
          }
          val type = runCatching {
            IDENotificationType.valueOf(obj.optString("type", IDENotificationType.INFO.name))
          }.getOrDefault(IDENotificationType.INFO)
          entries.add(
            IDENotification(
              id = obj.optLong("id", index.toLong()),
              message = message,
              type = type,
              timestamp = obj.optLong("timestamp", 0L)
            )
          )
        }
      }
    } catch (_: Throwable) {
      // Corrupt cache: start fresh instead of crashing the IDE.
      synchronized(entries) { entries.clear() }
    }
  }

  private fun save() {
    val context = appContext ?: return
    try {
      val array = JSONArray()
      synchronized(entries) {
        entries.forEach { entry ->
          array.put(
            JSONObject().apply {
              put("id", entry.id)
              put("message", entry.message)
              put("type", entry.type.name)
              put("timestamp", entry.timestamp)
            }
          )
        }
      }
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_ENTRIES, array.toString())
        .apply()
    } catch (_: Throwable) {
      // Persistence is best effort.
    }
  }
}
