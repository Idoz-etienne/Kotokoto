package app.kotokoto.core

import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Ce qu'on a trouvé dans un fichier choisi par la personne. */
sealed interface RecipeFileContent {
    data class Recipes(val recipes: List<Recipe>) : RecipeFileContent

    /** Écrit par une version de l'app plus récente que celle-ci. */
    data object TooRecent : RecipeFileContent
    data object Unreadable : RecipeFileContent
}

/**
 * Le fichier d'export, le même pour une recette ou pour tout le carnet.
 *
 * Ses noms de champs sont écrits ici, à part de [Recipe] : l'app peut changer sans rendre les anciens fichiers
 * illisibles. Un changement incompatible demande un nouveau [format], et l'ancien reste lu.
 */
@Serializable
data class RecipeFile(
    val app: String = APP,
    val format: Int = FORMAT,
    val exportedAt: String,
    val recipes: List<Entry>,
) {
    /** [category] garde le nom fixe de la catégorie, pas son texte à l'écran. */
    @Serializable
    data class Entry(
        val id: String,
        val title: String,
        val from: String = "",
        val category: String? = null,
        val servings: Int? = null,
        /** Ajouté avec la 0.13.1. Une version plus ancienne l'ignore et garde [servings]. */
        val servingsMax: Int? = null,
        val prepMinutes: Int? = null,
        val cookMinutes: Int? = null,
        val ingredients: List<Line> = emptyList(),
        val steps: List<String> = emptyList(),
        val note: String = "",
        val createdAt: Long = 0,
        val updatedAt: Long = 0,
    )

    @Serializable
    data class Line(val name: String = "", val quantity: String = "", val unit: String = "")

    companion object {
        const val APP = "kotokoto"
        const val FORMAT = 1
        const val MIME_TYPE = "application/json"

        @OptIn(ExperimentalSerializationApi::class)
        private val json = Json {
            encodeDefaults = true
            explicitNulls = false
            prettyPrint = true
            prettyPrintIndent = "  "
            // Un champ ajouté plus tard, sans changer le format, ne gêne pas la lecture.
            ignoreUnknownKeys = true
        }

        fun write(recipes: List<Recipe>, now: Instant): String = json.encodeToString(
            RecipeFile(exportedAt = now.truncatedTo(ChronoUnit.SECONDS).toString(), recipes = recipes.map(::entry)),
        )

        /** Tout ou rien : un fichier abîmé, même en partie, est [RecipeFileContent.Unreadable]. */
        fun read(text: String): RecipeFileContent = try {
            val file = json.parseToJsonElement(text.removePrefix("\uFEFF")).jsonObject
            val format = file["format"]?.jsonPrimitive?.intOrNull
            when {
                file["app"]?.jsonPrimitive?.contentOrNull != APP || format == null || format < 1 -> RecipeFileContent.Unreadable
                format > FORMAT -> RecipeFileContent.TooRecent
                else -> {
                    val recipes = json.decodeFromJsonElement<RecipeFile>(file).recipes.map(::recipe)
                    if (recipes.all { it.hasTitle }) RecipeFileContent.Recipes(recipes) else RecipeFileContent.Unreadable
                }
            }
        } catch (_: IllegalArgumentException) {
            // Les erreurs de lecture JSON en font partie.
            RecipeFileContent.Unreadable
        }

        /** Le fichier de tout le carnet porte la date du jour. */
        fun name(date: LocalDate): String = "$APP-$date.json"

        /** Le fichier d'une recette porte son titre, sans accent ni signe qu'un téléphone refuserait. */
        fun name(recipe: Recipe): String {
            val plain = Normalizer.normalize(recipe.title.lowercase().replace("œ", "oe").replace("æ", "ae"), Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .take(40)
                .trim('-')
            return "$APP-${plain.ifEmpty { "recette" }}.json"
        }

        private fun recipe(entry: Entry) = Recipe(
            id = entry.id,
            notebookId = "",
            title = entry.title,
            from = entry.from,
            // Une catégorie inconnue de cette version vaut « sans catégorie » : la recette passe quand même.
            category = Category.entries.firstOrNull { it.name == entry.category },
            servings = entry.servings,
            servingsMax = entry.servingsMax,
            prepMinutes = entry.prepMinutes,
            cookMinutes = entry.cookMinutes,
            ingredients = entry.ingredients.map { Ingredient("", it.name, it.quantity, it.unit) },
            steps = entry.steps.map { Step("", it) },
            note = entry.note,
            createdAt = entry.createdAt,
            updatedAt = entry.updatedAt,
        )

        private fun entry(recipe: Recipe) = Entry(
            id = recipe.id,
            title = recipe.title,
            from = recipe.from,
            category = recipe.category?.name,
            servings = recipe.servings,
            servingsMax = recipe.servingsMax,
            prepMinutes = recipe.prepMinutes,
            cookMinutes = recipe.cookMinutes,
            ingredients = recipe.ingredients.map { Line(it.name, it.quantity, it.unit) },
            steps = recipe.steps.map { it.text },
            note = recipe.note,
            createdAt = recipe.createdAt,
            updatedAt = recipe.updatedAt,
        )
    }
}
