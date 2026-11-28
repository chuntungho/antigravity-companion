package dev.matasar.antigravity.action

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.components.service
import dev.matasar.antigravity.service.AntigravityCompanionService

/**
 * Editor action that inserts a reference to the current file (and selected line range, if any)
 * into the Antigravity CLI (`agy`) terminal prompt, without submitting it — letting the user
 * type their follow-up instruction immediately.
 *
 * Registered in `EditorPopupMenu` (right-click inside an editor) and available via Find Action /
 * Keymap. No default shortcut is bound (consistent with [StartSessionAction]).
 */
class AddSelectionToChatAction : AnAction(
    "Add Selection to Antigravity Chat",
    "Insert the current file or selected line range into the Antigravity CLI prompt",
    null,
) {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val project = e.project
        val editor = e.getData(CommonDataKeys.EDITOR)
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE)
        e.presentation.isEnabledAndVisible = project != null && editor != null && file != null
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val editor = e.getData(CommonDataKeys.EDITOR) ?: return
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE) ?: return

        val doc = editor.document
        val sel = editor.selectionModel
        val (startLine, endLine) = if (sel.hasSelection()) {
            val startOffset = sel.selectionStart
            val endOffset = sel.selectionEnd
            val start = doc.getLineNumber(startOffset) + 1
            val rawEnd = doc.getLineNumber(endOffset) + 1
            // When the user selects whole lines down to column 0 of the following line,
            // selectionEnd lands at the start of rawEnd; don't include that trailing empty line.
            val end = if (endOffset > startOffset && doc.getLineStartOffset(rawEnd - 1) == endOffset) {
                (rawEnd - 1).coerceAtLeast(start)
            } else {
                rawEnd
            }
            start to end
        } else {
            null to null
        }

        val mention = formatSelectionMention(
            filePath = file.path,
            projectBasePath = project.basePath,
            startLine = startLine,
            endLine = endLine,
        )
        project.service<AntigravityCompanionService>().sendTextToTerminal(mention)
    }

    companion object {
        // Kept in sync with the `id="..."` attribute on this action in plugin.xml.
        const val ACTION_ID: String = "dev.matasar.antigravity.AddSelectionToChatAction"

        /**
         * Formats an `@`-mention for the Antigravity CLI prompt, using a workspace-relative path
         * when [filePath] is inside [projectBasePath] and an absolute path otherwise, followed by
         * an optional `#L<start>` / `#L<start>-<end>` range and a trailing space so the user can
         * keep typing right away.
         */
        fun formatSelectionMention(
            filePath: String,
            projectBasePath: String?,
            startLine: Int?,
            endLine: Int?,
        ): String {
            val normalizedPath = filePath.replace('\\', '/')
            val displayPath = if (!projectBasePath.isNullOrBlank()) {
                val normalizedBase = projectBasePath.replace('\\', '/').trimEnd('/')
                val prefix = "$normalizedBase/"
                if (normalizedPath.startsWith(prefix)) {
                    normalizedPath.removePrefix(prefix)
                } else {
                    normalizedPath
                }
            } else {
                normalizedPath
            }

            val lineSuffix = when {
                startLine == null -> ""
                endLine == null || endLine <= startLine -> "#L$startLine"
                else -> "#L$startLine-$endLine"
            }
            return "@$displayPath$lineSuffix "
        }
    }
}
