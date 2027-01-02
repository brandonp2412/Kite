package chat.schildi.revenge.compose.destination.conversation.event.reaction

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KiteReactionGlyphTest {
    private val reactions = listOf("❤️", "👍", "👎", "😂", "🤣", "😮", "😢", "😭")

    @Test fun everyDesignedReactionDrawsItsOwnGlyph() {
        val renders = reactions.map { reaction ->
            assertTrue(isKiteDesignedReaction(reaction), reaction)
            ImageComposeScene(48, 48, Density(2f)) { KiteReactionGlyph(reaction, 24.dp) }.use { scene ->
                val pixels = scene.render().toComposeImageBitmap().toPixelMap().buffer.toList()
                assertTrue(pixels.any { it != 0 }, "$reaction drew nothing")
                pixels
            }
        }
        assertEquals(reactions.size, renders.toSet().size)
        assertFalse(isKiteDesignedReaction("🚀"))
    }
}
