package app.kotokoto.core

/**
 * Enregistrement automatique d'une recette en cours de correction, avec retour en arrière.
 *
 * Tant que « Annuler » est proposé, les changements successifs forment un seul groupe :
 * annuler ramène la recette telle qu'elle était avant le premier d'entre eux.
 */
class AutoSave(initial: Recipe) {

    var saved: Recipe = initial
        private set

    private var undoPoint: Recipe? = null

    val canUndo: Boolean get() = undoPoint != null

    /**
     * Renvoie la recette à enregistrer, ou `null` si rien n'a changé.
     * Un titre effacé garde l'ancien : une recette du carnet a toujours un titre.
     */
    fun commit(draft: Recipe): Recipe? {
        val next = draft.cleaned().let { if (it.hasTitle) it else it.copy(title = saved.title) }
        if (next.sameContentAs(saved)) return null
        if (undoPoint == null) undoPoint = saved
        saved = next
        return next
    }

    /** Renvoie la recette à rétablir, ou `null` s'il n'y a rien à annuler. */
    fun undo(): Recipe? {
        val previous = undoPoint ?: return null
        undoPoint = null
        saved = previous
        return previous
    }

    /** « Annuler » n'est plus proposé : le prochain changement ouvrira un nouveau groupe. */
    fun closeUndo() {
        undoPoint = null
    }
}
