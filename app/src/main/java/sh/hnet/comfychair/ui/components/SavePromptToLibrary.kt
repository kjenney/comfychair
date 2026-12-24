package sh.hnet.comfychair.ui.components

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import sh.hnet.comfychair.R
import sh.hnet.comfychair.model.PromptPreset
import sh.hnet.comfychair.storage.PromptPresetStorage

/**
 * Saving a prompt to the library from outside a generation screen — the Civitai tab's detail
 * dialog, a result's metadata — as [PromptPresetDialog] with the screen-type selector: the prompt
 * goes in pre-filled, the user picks whose library it joins, names and tags it, and it saves
 * there. Returns the callback that opens the dialog with a prompt; the dialog composes while one
 * is open, on top of whatever asked for the save.
 */
@Composable
fun rememberSavePromptToLibrary(): (String) -> Unit {
    val context = LocalContext.current
    val storage = remember { PromptPresetStorage(context) }
    var promptToSave by remember { mutableStateOf<String?>(null) }
    val current = promptToSave
    if (current != null) {
        PromptPresetDialog(
            editingPreset = null,
            currentPrompt = current,
            existingTags = emptySet(),
            isNameTaken = { _, _ -> false }, // Not used in screen type selector mode
            onDismiss = { promptToSave = null },
            onSave = { _, _, _ -> }, // Not used in screen type selector mode
            showScreenTypeSelector = true,
            storage = storage,
            onSaveWithScreenType = { name, prompt, tags, screenType ->
                storage.addPreset(PromptPreset.create(screenType, name, prompt, tags))
                promptToSave = null
                Toast.makeText(context, R.string.msg_prompt_preset_saved, Toast.LENGTH_SHORT).show()
            },
        )
    }
    return { promptToSave = it }
}