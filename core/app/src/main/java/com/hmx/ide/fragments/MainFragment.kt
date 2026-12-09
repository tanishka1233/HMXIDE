package com.hmx.ide.fragments

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.viewModels
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.hmx.ide.activities.MainActivity
import com.hmx.ide.activities.PreferencesActivity
import com.hmx.ide.adapters.MainActionsListAdapter
import com.hmx.ide.app.BaseIDEActivity
import com.hmx.ide.common.databinding.LayoutDialogProgressBinding
import com.hmx.ide.databinding.FragmentMainBinding
import com.hmx.ide.models.MainScreenAction
import com.hmx.ide.preferences.internal.GeneralPreferences
import com.hmx.ide.preferences.databinding.LayoutDialogTextInputBinding
import com.hmx.ide.resources.R.string
import com.hmx.ide.tasks.runOnUiThread
import com.hmx.ide.utils.DialogUtils
import com.hmx.ide.utils.Environment
import com.hmx.ide.utils.flashError
import com.hmx.ide.utils.flashSuccess
import com.hmx.ide.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lib.ProgressMonitor
import org.slf4j.LoggerFactory
import java.io.File
import java.util.concurrent.CancellationException

class MainFragment : BaseFragment() {

  private val viewModel by viewModels<MainViewModel>(
    ownerProducer = { requireActivity() })
  private var binding: FragmentMainBinding? = null

  companion object {

    private val log = LoggerFactory.getLogger(MainFragment::class.java)
  }

  override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?,
    savedInstanceState: Bundle?
  ): View {
    binding = FragmentMainBinding.inflate(inflater, container, false)
    return binding!!.root
  }

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)

    val actions = MainScreenAction.all().also { actions ->
      val onClick = { action: MainScreenAction, _: View ->
        when (action.id) {
          MainScreenAction.ACTION_CREATE_PROJECT -> showCreateProject()
          MainScreenAction.ACTION_TEMPLATE_PROJECT -> showCreateFromTemplate()
          MainScreenAction.ACTION_OPEN_PROJECT -> showOpenProjectSheet()
          MainScreenAction.ACTION_CLONE_REPO -> cloneGitRepo()
          MainScreenAction.ACTION_PREFERENCES -> gotoPreferences()
        }
      }

      actions.forEach { action ->
        action.onClick = onClick
      }
    }

    binding!!.actions.adapter = MainActionsListAdapter(actions)
  }

  override fun onDestroyView() {
    super.onDestroyView()
    binding = null
  }

  private fun showOpenProjectSheet() {
    OpenProjectSheet().show(childFragmentManager, OpenProjectSheet.TAG)
  }

  private fun showCreateProject() {
    val input = LayoutDialogTextInputBinding.inflate(layoutInflater)
    input.name.setHint(string.hmx_project_name_hint)

    val dialog = DialogUtils.newMaterialDialogBuilder(requireContext())
      .setTitle(string.hmx_new_project)
      .setMessage(string.hmx_project_name_message)
      .setView(input.root)
      .setPositiveButton(android.R.string.ok, null)
      .setNegativeButton(android.R.string.cancel, null)
      .create()

    dialog.setOnShowListener {
      dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
        val name = input.name.editText?.text?.toString()?.trim().orEmpty()
        val error = validateProjectName(name)
        if (error != null) {
          input.name.error = getString(error)
          return@setOnClickListener
        }

        input.name.error = null
        dialog.dismiss()
        createProjectFolder(name)
      }
    }

    dialog.show()
  }

  /**
   * Opens the template picker. This is a separate, explicit action so that creating a plain
   * folder never generates Gradle or Android files behind the user's back.
   */
  private fun showCreateFromTemplate() {
    viewModel.setScreen(MainViewModel.SCREEN_TEMPLATE_LIST)
  }

  private fun validateProjectName(name: String): Int? {
    if (name.isBlank() || name == "." || name == "..") {
      return string.hmx_msg_invalid_name
    }

    if (name.any { it in "\\/:*?\"<>|" }) {
      return string.hmx_msg_invalid_name
    }

    if (File(Environment.PROJECTS_DIR, name).exists()) {
      return string.hmx_msg_project_exists
    }

    return null
  }

  private fun createProjectFolder(name: String) {
    val dir = File(Environment.PROJECTS_DIR, name)
    val created = try {
      dir.mkdirs() || dir.isDirectory
    } catch (err: Throwable) {
      log.error("Unable to create project folder {}", dir, err)
      false
    }

    if (!created) {
      flashError(string.hmx_msg_project_create_failed)
      return
    }

    GeneralPreferences.addRecentProject(dir.absolutePath)
    flashSuccess(string.hmx_msg_project_created)
    openProject(dir)
  }

  fun openProject(root: File) {
    (requireActivity() as MainActivity).openProject(root)
  }

  private fun cloneGitRepo() {
    val builder = DialogUtils.newMaterialDialogBuilder(requireContext())
    val binding = LayoutDialogTextInputBinding.inflate(layoutInflater)
    binding.name.setHint(string.git_clone_repo_url)

    builder.setView(binding.root)
    builder.setTitle(string.git_clone_repo)
    builder.setCancelable(true)
    builder.setPositiveButton(string.git_clone) { dialog, _ ->
      dialog.dismiss()
      val url = binding.name.editText?.text?.toString()
      doClone(url)
    }
    builder.setNegativeButton(android.R.string.cancel, null)
    builder.show()
  }

  private fun doClone(repo: String?) {
    if (repo.isNullOrBlank()) {
      log.warn("Unable to clone repo. Invalid repo URL : {}'", repo)
      return
    }

    var url = repo.trim()
    if (!url.endsWith(".git")) {
      url += ".git"
    }

    val builder = DialogUtils.newMaterialDialogBuilder(requireContext())
    val binding = LayoutDialogProgressBinding.inflate(layoutInflater)

    binding.message.visibility = View.VISIBLE

    builder.setTitle(string.git_clone_in_progress)
    builder.setMessage(url)
    builder.setView(binding.root)
    builder.setCancelable(false)

    val repoName = url.substringAfterLast('/').substringBeforeLast(".git")
    val targetDir = File(Environment.PROJECTS_DIR, repoName)

    val progress = GitCloneProgressMonitor(binding.progress, binding.message)
    val coroutineScope = (activity as? BaseIDEActivity?)?.activityScope ?: viewLifecycleScope

    var getDialog: Function0<AlertDialog?>? = null

    val cloneJob = coroutineScope.launch(Dispatchers.IO) {

      val git = try {
        Git.cloneRepository()
          .setURI(url)
          .setDirectory(targetDir)
          .setProgressMonitor(progress)
          .call()
      } catch (err: Throwable) {
        if (!progress.isCancelled) {
          err.printStackTrace()
          withContext(Dispatchers.Main) {
            getDialog?.invoke()?.also { if (it.isShowing) it.dismiss() }
            showCloneError(err)
          }
        }
        null
      }

      try {
        git?.close()
      } finally {
        val success = git != null
        withContext(Dispatchers.Main) {
          getDialog?.invoke()?.also { dialog ->
            if (dialog.isShowing) dialog.dismiss()
            if (success) flashSuccess(string.git_clone_success)
          }
        }
      }
    }

    builder.setPositiveButton(android.R.string.cancel) { iface, _ ->
      iface.dismiss()
      progress.cancel()
      cloneJob.cancel(CancellationException("Cancelled by user"))
    }

    val dialog = builder.show()
    getDialog = { dialog }
  }

  private fun showCloneError(error: Throwable?) {
    if (error == null) {
      flashError(string.git_clone_failed)
      return
    }

    val builder = DialogUtils.newMaterialDialogBuilder(requireContext())
    builder.setTitle(string.git_clone_failed)
    builder.setMessage(error.localizedMessage)
    builder.setPositiveButton(android.R.string.ok, null)
    builder.show()
  }

  private fun gotoPreferences() {
    startActivity(Intent(requireActivity(), PreferencesActivity::class.java))
  }

  // TODO(itsaky) : Improve this implementation
  class GitCloneProgressMonitor(val progress: LinearProgressIndicator,
    val message: TextView
  ) : ProgressMonitor {

    private var cancelled = false

    fun cancel() {
      cancelled = true
    }

    override fun start(totalTasks: Int) {
      runOnUiThread { progress.max = totalTasks }
    }

    override fun beginTask(title: String?, totalWork: Int) {
      runOnUiThread { message.text = title }
    }

    override fun update(completed: Int) {
      runOnUiThread { progress.progress = completed }
    }

    override fun showDuration(enabled: Boolean) {
      // no-op
    }

    override fun endTask() {}

    override fun isCancelled(): Boolean {
      return cancelled || Thread.currentThread().isInterrupted
    }
  }
}
