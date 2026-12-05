package com.gitpusher.app

import androidx.compose.runtime.Composable

enum class RepoAction { RENAME, VISIBILITY, ABOUT, DELETE }

/** What a card icon asked for, captured at the tap: the card reloads while a dialog may still be open. */
class RepoRequest(val action: RepoAction, val fullName: String, val isPrivate: Boolean)

/** Hosted outside the card, so a reload does not close the dialog. */
@Composable
fun RepoActionDialogs(vm: MainViewModel, request: RepoRequest?, onClose: () -> Unit) {
    when (request?.action) {
        RepoAction.RENAME -> RenameRepoDialog(vm, request.fullName, onClose)
        RepoAction.VISIBILITY -> VisibilityDialog(vm, request.fullName, !request.isPrivate, onClose)
        RepoAction.ABOUT -> AboutDialog(vm, onClose)
        RepoAction.DELETE -> DeleteRepoDialog(vm, request.fullName, onClose)
        null -> Unit
    }
}
