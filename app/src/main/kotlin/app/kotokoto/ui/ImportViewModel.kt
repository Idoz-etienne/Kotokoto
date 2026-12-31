package app.kotokoto.ui

import android.database.SQLException
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kotokoto.core.ImportPlan
import app.kotokoto.core.Recipe
import app.kotokoto.core.RecipeFileContent
import app.kotokoto.data.RecipeImportReader
import app.kotokoto.data.RecipeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ImportState {
    data object Reading : ImportState
    data class Ready(val fileName: String, val plan: ImportPlan, val failed: Boolean = false) : ImportState
    data class Unreadable(val fileName: String, val tooRecent: Boolean) : ImportState
    data class Done(val count: Int) : ImportState
}

/** [appScope] : un ajout commencé va au bout, même si l'écran se ferme. */
class ImportViewModel(
    private val reader: RecipeImportReader,
    private val recipes: RecipeRepository,
    private val appScope: CoroutineScope,
    private val saved: SavedStateHandle,
    private val rename: (String, Int) -> String,
) : ViewModel() {

    private val _state = MutableStateFlow<ImportState>(ImportState.Reading)
    val state: StateFlow<ImportState> = _state.asStateFlow()

    private var source = emptyList<Recipe>()
    private var reading: Job? = null
    private var adding: Job? = null

    init {
        read(Uri.parse(saved.get<String>(FILE).orEmpty()))
    }

    fun choose(file: Uri) {
        saved[FILE] = file.toString()
        read(file)
    }

    private fun read(file: Uri) {
        reading?.cancel()
        _state.value = ImportState.Reading
        reading = viewModelScope.launch {
            val picked = reader.read(file)
            source = (picked.content as? RecipeFileContent.Recipes)?.recipes.orEmpty()
            _state.value = when (val content = picked.content) {
                is RecipeFileContent.Recipes -> ImportState.Ready(picked.name, recipes.planImport(content.recipes, rename))
                RecipeFileContent.TooRecent -> ImportState.Unreadable(picked.name, tooRecent = true)
                RecipeFileContent.Unreadable -> ImportState.Unreadable(picked.name, tooRecent = false)
            }
        }
    }

    /** Un double appui n'ajoute pas deux fois. */
    fun add() {
        if (adding?.isActive == true || _state.value !is ImportState.Ready) return
        adding = appScope.launch {
            try {
                _state.value = ImportState.Done(recipes.import(source, rename))
            } catch (_: SQLException) {
                _state.update { if (it is ImportState.Ready) it.copy(failed = true) else it }
            }
        }
    }

    companion object {
        const val FILE = "file"
    }
}
