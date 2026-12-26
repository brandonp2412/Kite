package chat.schildi.revenge.compose.destination.conversation.event.reaction

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import chat.schildi.theme.KiteBrandColors
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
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

    /** Writes a contact sheet for visual review to build/reports/reaction-glyphs.png. */
    @Test fun rendersContactSheet() {
        val surfaces = listOf(
            KiteBrandColors.darkBackground, KiteBrandColors.darkOutgoingBubble,
            KiteBrandColors.lightIncomingBubble, KiteBrandColors.lightOutgoingBubble,
        )
        ImageComposeScene(1560, 1440, Density(3f)) {
            Column {
                surfaces.forEach { surface ->
                    Column(Modifier.fillMaxWidth().background(surface).padding(10.dp)) {
                        listOf(52.dp, 22.dp, 16.dp).forEach { size ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                reactions.forEach { KiteReactionGlyph(it, size) }
                            }
                        }
                    }
                }
            }
        }.use { scene ->
            val png = requireNotNull(scene.render().encodeToData(EncodedImageFormat.PNG))
            File("build/reports").apply { mkdirs() }.resolve("reaction-glyphs.png").writeBytes(png.bytes)
        }
    }
}
