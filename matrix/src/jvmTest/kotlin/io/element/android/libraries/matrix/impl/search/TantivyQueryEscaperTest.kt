package io.element.android.libraries.matrix.impl.search

import kotlin.test.Test
import kotlin.test.assertEquals

class TantivyQueryEscaperTest {
    @Test
    fun everyWordIsRequiredAndTheLastMatchesAsAPrefix() {
        assertEquals("+body:/hel.*/", "Hel".escapeForTantivy())
        assertEquals("+See +you +body:/tomor.*/", " See  you tomor ".escapeForTantivy())
        assertEquals("+body:/and.*/", "AND".escapeForTantivy())
    }

    @Test
    fun querySyntaxIsSearchedAsText() {
        assertEquals("+https\\://kite.app", "https://kite.app".escapeForTantivy())
        assertEquals("+don\\'t", "don't".escapeForTantivy())
        assertEquals("+\\/a.b/", "/a.b/".escapeForTantivy())
        assertEquals("+\\OR +body:/tea.*/", "OR tea".escapeForTantivy())
        assertEquals("+hi \\:\\)", "hi :)".escapeForTantivy())
    }
}
