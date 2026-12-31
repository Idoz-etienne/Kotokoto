package app.kotokoto.core

import java.text.Normalizer

private val ACCENTS = Regex("\\p{Mn}+")
private val SEPARATORS = Regex("[^a-z0-9]+")

/** Les mots d'un texte, sans accents, majuscules ni ponctuation : « Œufs à l'ail » donne oeufs, a, l, ail. */
internal fun words(text: String): List<String> =
    Normalizer.normalize(text.lowercase().replace("œ", "oe").replace("æ", "ae"), Normalizer.Form.NFD)
        .replace(ACCENTS, "")
        .split(SEPARATORS)
        .filter { it.isNotEmpty() }

/** Un pluriel et son singulier donnent le même mot. */
internal fun singular(word: String): String = if (word.length > 3) word.trimEnd('s', 'x') else word
