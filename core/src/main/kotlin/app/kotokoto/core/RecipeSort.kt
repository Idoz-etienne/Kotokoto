package app.kotokoto.core

import java.text.Collator
import java.util.Locale

/** Ordre alphabétique français : les accents et les majuscules ne changent pas la place d'un titre. */
fun List<Recipe>.sortedByTitle(): List<Recipe> {
    val collator = Collator.getInstance(Locale.FRENCH).apply { strength = Collator.SECONDARY }
    return sortedWith(compareBy<Recipe, String>(collator) { it.title }.thenBy { it.createdAt }.thenBy { it.id })
}
