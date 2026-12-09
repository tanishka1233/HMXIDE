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

package com.hmx.ide.actions.filetree

import android.content.Context
import androidx.core.content.ContextCompat
import com.hmx.ide.actions.ActionData
import com.hmx.ide.actions.requireFile
import com.hmx.ide.favorites.IDEFavorites
import com.hmx.ide.resources.R
import com.hmx.ide.utils.flashError
import com.hmx.ide.utils.flashSuccess
import java.io.File

/**
 * Adds or removes the selected file from the favorites shown in the editor sidebar.
 */
class ToggleFavoriteAction(private val context: Context, override val order: Int) :
  BaseFileTreeAction(context, iconRes = R.drawable.ic_star) {

  override val id: String = "ide.editor.fileTree.toggleFavorite"

  override fun prepare(data: ActionData) {
    super.prepare(data)

    val file = data[File::class.java]
    if (file == null || !file.isFile) {
      visible = false
      enabled = false
      return
    }

    IDEFavorites.init(context)
    val favorite = IDEFavorites.contains(file)
    label = context.getString(
      if (favorite) R.string.hmx_remove_from_favorites else R.string.hmx_add_to_favorites
    )
    icon = ContextCompat.getDrawable(
      context,
      if (favorite) R.drawable.ic_star else R.drawable.ic_star_border
    )
  }

  override suspend fun execAction(data: ActionData) {
    val file = data.requireFile()
    IDEFavorites.init(context)

    val added = IDEFavorites.toggle(file)
    if (added) {
      flashSuccess(R.string.hmx_favorite_added)
    } else {
      flashSuccess(R.string.hmx_favorite_removed)
    }
  }
}
