package app.kotokoto.core

/** La même liste, avec l'élément [from] placé en [to]. Une position hors de la liste ne change rien. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from == to || from !in indices || to !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}
