package app.kotokoto

import android.app.Application
import androidx.room.Room
import app.kotokoto.data.KotokotoDatabase
import app.kotokoto.data.RecipeExport
import app.kotokoto.data.RecipeImportReader
import app.kotokoto.data.RecipeRepository
import app.kotokoto.data.Settings
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class KotokotoApp : Application() {

    private val database by lazy {
        Room.databaseBuilder(this, KotokotoDatabase::class.java, KotokotoDatabase.FILE_NAME).build()
    }

    val recipes by lazy { RecipeRepository(database.recipes(), Clock.systemUTC()) }

    val export by lazy { RecipeExport(this, recipes, Clock.systemDefaultZone()) }

    val importReader by lazy { RecipeImportReader(this) }

    val settings by lazy { Settings(this) }

    /** Pour les enregistrements qui doivent aboutir même si l'écran se ferme. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}
