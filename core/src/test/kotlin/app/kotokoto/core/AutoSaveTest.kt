package app.kotokoto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class AutoSaveTest {

    private val original = Recipe(id = "r", notebookId = "n", title = "Tartiflette", note = "a")

    @Test
    fun `rien a enregistrer si rien ne change`() {
        val auto = AutoSave(original)
        assertNull(auto.commit(original.copy(steps = listOf(Step("vide")))))
        assertFalse(auto.canUndo)
    }

    @Test
    fun `annuler ramene avant le premier changement du groupe`() {
        val auto = AutoSave(original)
        auto.commit(original.copy(note = "ab"))
        auto.commit(original.copy(note = "abc"))
        assertEquals(original, auto.undo())
        assertEquals(original, auto.saved)
        assertNull(auto.undo())
    }

    @Test
    fun `apres le delai le groupe suivant repart de la derniere version`() {
        val auto = AutoSave(original)
        auto.commit(original.copy(note = "ab"))
        auto.closeUndo()
        auto.commit(original.copy(note = "abc"))
        assertEquals("ab", auto.undo()?.note)
    }

    @Test
    fun `un titre efface garde l ancien et enregistre le reste`() {
        val saved = AutoSave(original).commit(original.copy(title = " ", note = "b"))
        assertEquals("Tartiflette", saved?.title)
        assertEquals("b", saved?.note)
    }

    @Test
    fun `deplacer un element garde tous les autres`() {
        assertEquals(listOf("b", "c", "a"), listOf("a", "b", "c").moved(0, 2))
        assertEquals(listOf("c", "a", "b"), listOf("a", "b", "c").moved(2, 0))
        assertEquals(listOf("a"), listOf("a").moved(0, 3))
    }
}
