package chat.schildi.revenge.compose.destination.conversation.event.reaction

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val KiteReactionHeart = Color(0xFFEC4868)
private val KiteReactionYellow = Color(0xFFFFC83D)
private val KiteReactionAmber = Color(0xFFF2A33A)
private val KiteReactionDetail = Color(0xFF4E3110)
private val KiteReactionTear = Color(0xFF4FB3F6)
private val KiteReactionTongue = Color(0xFFF0596B)

private const val FEATURE_STROKE = 1.45f
private const val BROW_STROKE = 1.25f

enum class KiteReactionFace {
    LAUGH,
    ROFL,
    SURPRISE,
    SAD,
    SOB,
}

fun kiteReactionFace(reaction: String): KiteReactionFace? = when (reaction) {
    "😂" -> KiteReactionFace.LAUGH
    "🤣" -> KiteReactionFace.ROFL
    "😮", "😲" -> KiteReactionFace.SURPRISE
    "😢" -> KiteReactionFace.SAD
    "😭" -> KiteReactionFace.SOB
    else -> null
}

fun isKiteDesignedReaction(reaction: String): Boolean = kiteReactionVector(reaction) != null

private fun kiteReactionVector(reaction: String): ImageVector? = when {
    reaction == "❤️" || reaction == "❤" -> HeartGlyph
    reaction.startsWith("👍") -> ThumbUpGlyph
    reaction.startsWith("👎") -> ThumbDownGlyph
    else -> when (kiteReactionFace(reaction)) {
        KiteReactionFace.LAUGH -> LaughGlyph
        KiteReactionFace.ROFL -> RoflGlyph
        KiteReactionFace.SURPRISE -> SurpriseGlyph
        KiteReactionFace.SAD -> SadGlyph
        KiteReactionFace.SOB -> SobGlyph
        null -> null
    }
}

/**
 * Kite's compact reaction glyphs: flat, rounded shapes on the 24-unit Material icon grid.
 *
 * The vectors are built once and shared, so callers only pay for drawing them. Callers continue
 * to own all Matrix reaction state/toggling.
 */
@Composable
fun KiteReactionGlyph(
    reaction: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val vector = kiteReactionVector(reaction) ?: return
    Image(
        imageVector = vector,
        contentDescription = null,
        modifier = modifier.size(size),
    )
}

private val HeartGlyph by lazy {
    glyph("Heart") {
        fill(
            "M12 21.2C11.6 21.2 11.2 21.05 10.9 20.8C5.2 16.2 1.8 13 1.8 8.7C1.8 5.5 4.2 3.1 7.3 3.1" +
                "C9.2 3.1 10.9 4 12 5.5C13.1 4 14.8 3.1 16.7 3.1C19.8 3.1 22.2 5.5 22.2 8.7" +
                "C22.2 13 18.8 16.2 13.1 20.8C12.8 21.05 12.4 21.2 12 21.2Z",
            KiteReactionHeart,
        )
    }
}

private val ThumbUpGlyph by lazy { glyph("ThumbUp") { thumb() } }

private val ThumbDownGlyph by lazy {
    glyph("ThumbDown") {
        group(scaleY = -1f, pivotY = 11.6f) { thumb() }
    }
}

private val LaughGlyph by lazy { glyph("Laugh") { laughingFace() } }

private val RoflGlyph by lazy {
    glyph("Rofl") {
        group(rotate = -18f, pivotX = 12f, pivotY = 12f) { laughingFace() }
    }
}

private val SurpriseGlyph by lazy {
    glyph("Surprise") {
        head()
        stroke("M6.7 6.8C7.4 6 8.4 5.7 9.4 5.9M17.3 6.8C16.6 6 15.6 5.7 14.6 5.9", BROW_STROKE)
        fill(oval(8.3f, 10.3f, 1.3f, 1.6f) + oval(15.7f, 10.3f, 1.3f, 1.6f))
        fill(oval(12f, 16.5f, 2.4f, 2.8f))
    }
}

private val SadGlyph by lazy {
    glyph("Sad") {
        head()
        stroke("M6 8.2C7.2 8 8.2 7.4 8.9 6.5M18 8.2C16.8 8 15.8 7.4 15.1 6.5", BROW_STROKE)
        fill(oval(8.3f, 11.2f, 1.3f, 1.6f) + oval(15.7f, 11.2f, 1.3f, 1.6f))
        stroke("M9.5 17.6C10.5 16.1 13.5 16.1 14.5 17.6")
        fill(
            "M17.8 14C18 13.7 18.3 13.7 18.5 14C19.4 15.2 20 16.1 20 17.1C20 18.2 19.2 19 18.15 19" +
                "S16.3 18.2 16.3 17.1C16.3 16.1 16.9 15.2 17.8 14Z",
            KiteReactionTear,
        )
    }
}

private val SobGlyph by lazy {
    glyph("Sob") {
        head()
        fill(
            "M6.1 10.6H8.9V19.6C8.9 20.4 8.1 20.9 7.4 20.5C6.6 20 6.1 19.1 6.1 18.2Z" +
                "M17.9 10.6H15.1V19.6C15.1 20.4 15.9 20.9 16.6 20.5C17.4 20 17.9 19.1 17.9 18.2Z",
            KiteReactionTear,
        )
        stroke("M5.8 7.1C6.9 7 7.9 6.5 8.6 5.7M18.2 7.1C17.1 7 16.1 6.5 15.4 5.7", BROW_STROKE)
        stroke("M5.6 9.8C6.4 11.3 8.8 11.3 9.6 9.8M14.4 9.8C15.2 11.3 17.6 11.3 18.4 9.8")
        fill(
            "M12 14.3C13.4 14.3 14.3 15.5 14.3 16.8C14.3 17.6 13.8 18 13.1 18H10.9" +
                "C10.2 18 9.7 17.6 9.7 16.8C9.7 15.5 10.6 14.3 12 14.3Z",
        )
    }
}

private fun glyph(name: String, content: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = "KiteReaction.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(content).build()

private fun ImageVector.Builder.head() = fill(oval(12f, 12f, 10.5f, 10.5f), KiteReactionYellow)

private fun ImageVector.Builder.laughingFace() {
    head()
    stroke("M5.9 9.7C6.5 7.5 9.3 7.5 9.9 9.7M14.1 9.7C14.7 7.5 17.5 7.5 18.1 9.7")
    fill(
        "M6.9 12.6H17.1C17.7 12.6 18.1 13.1 18 13.7C17.5 16.8 15 19 12 19" +
            "C9 19 6.5 16.8 6 13.7C5.9 13.1 6.3 12.6 6.9 12.6Z",
    )
    fill(
        "M12 15.6C13.8 15.6 15.3 16.3 16.1 17.4C15 18.4 13.6 19 12 19" +
            "C10.4 19 9 18.4 7.9 17.4C8.7 16.3 10.2 15.6 12 15.6Z",
        KiteReactionTongue,
    )
    fill(
        "M5.2 11.1C5.5 11 5.8 11.3 5.7 11.6C5.4 13.6 4.6 15.9 2.6 15.9" +
            "C1.1 15.9 0.1 14.7 0.3 13.4C0.6 11.6 3.1 11.6 5.2 11.1Z" +
            "M18.8 11.1C18.5 11 18.2 11.3 18.3 11.6C18.6 13.6 19.4 15.9 21.4 15.9" +
            "C22.9 15.9 23.9 14.7 23.7 13.4C23.4 11.6 20.9 11.6 18.8 11.1Z",
        KiteReactionTear,
    )
}

private fun ImageVector.Builder.thumb() {
    fill(
        "M13.1 2.3L7.3 8.1C6.7 8.7 6.4 9.4 6.4 10.2V18.4C6.4 19.9 7.6 21 9 21H17.6" +
            "C18.7 21 19.7 20.4 20.1 19.3L22.8 12.6C23.7 10.4 22.1 8 19.7 8H15.4" +
            "C15 8 14.7 7.6 14.8 7.2L15.5 4.1C15.7 3.3 15.5 2.7 15.1 2.3C14.6 1.8 13.7 1.7 13.1 2.3Z",
        KiteReactionYellow,
    )
    fill(
        "M3 9.2H3.4C4.4 9.2 5.2 10 5.2 11V19.2C5.2 20.2 4.4 21 3.4 21H3" +
            "C2 21 1.2 20.2 1.2 19.2V11C1.2 10 2 9.2 3 9.2Z",
        KiteReactionAmber,
    )
}

private fun oval(centerX: Float, centerY: Float, radiusX: Float, radiusY: Float) =
    "M${centerX - radiusX} ${centerY}a$radiusX $radiusY 0 1 0 ${radiusX * 2} 0" +
        "a$radiusX $radiusY 0 1 0 ${-radiusX * 2} 0Z"

private fun ImageVector.Builder.fill(pathData: String, color: Color = KiteReactionDetail) {
    addPath(pathData = addPathNodes(pathData), fill = SolidColor(color))
}

private fun ImageVector.Builder.stroke(pathData: String, width: Float = FEATURE_STROKE) {
    addPath(
        pathData = addPathNodes(pathData),
        stroke = SolidColor(KiteReactionDetail),
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )
}
