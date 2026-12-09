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

package com.hmx.ide.search

import com.hmx.ide.models.Position
import com.hmx.ide.models.Range
import com.hmx.ide.models.SearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlin.math.min

/**
 * Searches the given directory tree for [query].
 *
 * The implementation is intentionally independent of the indexing service so that it also works
 * for plain folders which have never been synced with Gradle (Acode-style folder projects).
 *
 * @author HMX IDE
 */
object ProjectSearchEngine {

  private const val MAX_FILE_SIZE = 2L * 1024 * 1024
  private const val MAX_RESULTS = 2000
  private const val MAX_RESULTS_PER_FILE = 100
  private const val MAX_SNIPPET_LENGTH = 320

  /** Directories which are never searched. */
  private val IGNORED_DIRS = setOf(
    ".git", ".gradle", ".idea", ".androidide", ".cxx", "build", "out", "node_modules",
    ".externalNativeBuild", ".kotlin"
  )

  /** File extensions which are treated as binary and skipped. */
  private val BINARY_EXTENSIONS = setOf(
    "apk", "aab", "aar", "jar", "class", "dex", "so", "dylib", "dll", "exe", "bin", "zip",
    "gz", "tar", "rar", "7z", "png", "jpg", "jpeg", "gif", "webp", "bmp", "ico", "pdf", "mp3",
    "mp4", "mkv", "wav", "ogg", "ttf", "otf", "woff", "woff2", "keystore", "jks"
  )

  /**
   * Search for [query] in [root].
   *
   * @param caseSensitive Match the exact case when true.
   * @param wholeWord Only match whole words.
   * @param useRegex Treat [query] as a Java regular expression.
   * @return Matching results grouped by file, in traversal order.
   */
  suspend fun search(
    root: File,
    query: String,
    caseSensitive: Boolean = false,
    wholeWord: Boolean = false,
    useRegex: Boolean = false,
  ): Map<File, List<SearchResult>> = withContext(Dispatchers.IO) {
    if (query.isBlank() || !root.exists()) {
      return@withContext emptyMap()
    }

    val pattern = buildPattern(query, caseSensitive, wholeWord, useRegex)
      ?: return@withContext emptyMap()

    val results = LinkedHashMap<File, MutableList<SearchResult>>()
    var total = 0

    val files = ArrayList<File>(128)
    collectFiles(root, files)

    for (file in files) {
      if (total >= MAX_RESULTS) {
        break
      }

      coroutineContext.ensureActive()

      val matches = searchFile(file, pattern)
      if (matches.isNotEmpty()) {
        val limited = if (matches.size > MAX_RESULTS_PER_FILE) {
          matches.subList(0, MAX_RESULTS_PER_FILE)
        } else {
          matches
        }
        results[file] = limited
        total += limited.size
      }
    }

    val output = LinkedHashMap<File, List<SearchResult>>(results.size)
    results.forEach { (file, matches) -> output[file] = matches.toList() }
    output
  }

  private fun buildPattern(
    query: String,
    caseSensitive: Boolean,
    wholeWord: Boolean,
    useRegex: Boolean,
  ): Regex? {
    return try {
      val options = if (caseSensitive) {
        emptySet()
      } else {
        setOf(RegexOption.IGNORE_CASE)
      }

      var expression = if (useRegex) query else Regex.escape(query)
      if (wholeWord) {
        expression = "(?<![\\p{L}\\p{N}_])(?:$expression)(?![\\p{L}\\p{N}_])"
      }

      Regex(expression, options)
    } catch (_: Throwable) {
      null
    }
  }

  private fun collectFiles(dir: File, out: MutableList<File>) {
    val children = dir.listFiles() ?: return
    for (child in children) {
      if (child.isDirectory) {
        if (!IGNORED_DIRS.contains(child.name)) {
          collectFiles(child, out)
        }
        continue
      }

      if (child.length() in 1..MAX_FILE_SIZE && !isBinaryName(child.name)) {
        out.add(child)
      }
    }
  }

  private fun isBinaryName(name: String): Boolean {
    val extension = name.substringAfterLast('.', "").lowercase()
    return extension in BINARY_EXTENSIONS
  }

  private fun searchFile(file: File, pattern: Regex): List<SearchResult> {
    val text = try {
      String(file.readBytes(), Charsets.UTF_8)
    } catch (_: Throwable) {
      return emptyList()
    }

    if (text.indexOf('\u0000') >= 0) {
      return emptyList()
    }

    val results = ArrayList<SearchResult>()
    var lineStart = 0
    var lineIndex = 0

    while (lineStart <= text.length) {
      val lineEnd = text.indexOf('\n', lineStart).let {
        if (it == -1) text.length else it
      }
      val line = text.substring(lineStart, lineEnd)
      if (line.isNotEmpty()) {
        for (match in pattern.findAll(line)) {
          if (match.value.isEmpty()) {
            continue
          }

          val snippetStart = 0
          val snippetEnd = min(line.length, MAX_SNIPPET_LENGTH)
          val snippet = line.substring(snippetStart, snippetEnd).trim()

          results.add(
            SearchResult(
              Range(
                Position(lineIndex, match.range.first),
                Position(lineIndex, match.range.last + 1)
              ),
              file,
              snippet,
              match.value
            )
          )

          if (results.size >= MAX_RESULTS_PER_FILE) {
            return results
          }
        }
      }

      if (lineEnd == text.length) {
        break
      }
      lineStart = lineEnd + 1
      lineIndex++
    }

    return results
  }
}
