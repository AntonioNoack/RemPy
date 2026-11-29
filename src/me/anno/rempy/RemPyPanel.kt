package me.anno.rempy

import me.anno.Time
import me.anno.fonts.Font
import me.anno.gpu.drawing.DrawTextures.drawTexture
import me.anno.gpu.drawing.GFXx2D.getSizeX
import me.anno.gpu.drawing.GFXx2D.getSizeY
import me.anno.gpu.texture.Clamping
import me.anno.gpu.texture.Filtering
import me.anno.gpu.texture.TextureCache
import me.anno.gpu.texture.TextureLib
import me.anno.input.Key
import me.anno.io.files.FileReference
import me.anno.io.files.InvalidRef
import me.anno.rempy.animation.Image
import me.anno.rempy.script.Command
import me.anno.rempy.vm.RemPyRuntime
import me.anno.ui.Panel
import me.anno.ui.Style
import me.anno.ui.base.components.AxisAlignment
import me.anno.ui.canvas.Canvas
import me.anno.utils.Color
import me.anno.utils.Color.withAlpha
import me.anno.utils.types.Strings.camelCaseToTitle
import org.apache.logging.log4j.LogManager
import kotlin.math.abs

class RemPyPanel(
    val runtime: RemPyRuntime,
    val imageMap: Map<String, FileReference>,
    style: Style
) : Panel(style) {

    companion object {
        private val LOGGER = LogManager.getLogger(RemPyPanel::class)
    }

    var deltaTime = 1f
    val frameRate = 30f

    val font = Font("Times New Roman", 20f)
    val menuFont = font.withRelativeLineSpacing(2f)

    val history = History()
    var hoveredOption = -1
    var lastMessage = ""
    var textProgress = 0f

    fun drawImage(image: Image, size: Float) {
        val source = image.source
            .replace(",", "")
            .replace(' ', '_')
        val file = imageMap[source] ?: InvalidRef

        val texture = TextureCache[file].waitFor() ?: TextureLib.whiteTexture
        val sizeY = height * size
        val sizeX = texture.width * sizeY / texture.height
        val alpha = image.transition.alpha
        texture.bind(0, Filtering.LINEAR, Clamping.CLAMP)
        val f = 0.5f
        drawTexture(
            x + (-sizeX * 0.5f + (image.position.x) * width).toInt(),
            y + (-sizeY * (0.5f + f) + (image.position.y + f) * height).toInt(),
            sizeX.toInt(), sizeY.toInt(),
            texture, Color.white.withAlpha(alpha)
        )

        if (file == InvalidRef) {
            LOGGER.warn("Missing ${image.source}")
        }
    }

    override fun onMouseClicked(x: Float, y: Float, button: Key, long: Boolean) {
        when (button) {
            Key.BUTTON_LEFT -> wantsForward = true
            Key.BUTTON_RIGHT -> tryGoBackward()
            else -> super.onMouseClicked(x, y, button, long)
        }
    }

    override fun onDoubleClick(x: Float, y: Float, button: Key) {
        onMouseClicked(x, y, button, false)
    }

    override fun onKeyTyped(x: Float, y: Float, key: Key) {
        when (key) {
            Key.KEY_ARROW_RIGHT,
            Key.KEY_SPACE -> wantsForward = true

            Key.KEY_ARROW_LEFT,
            Key.KEY_BACKSPACE -> tryGoBackward()
            else -> super.onKeyTyped(x, y, key)
        }
    }

    fun tryGoBackward() {
        if (!history.isEmpty()) {
            val newState = history.undo()
            runtime.loadState(newState)
        }
    }

    var wantsForward = false
    fun progressForward() {
        val forward = !history.isEmpty() && wantsForward &&
                (runtime.menu == null || hoveredOption != -1)

        deltaTime += Time.deltaTime.toFloat()
        if (deltaTime > 1f / frameRate || forward) {
            runtime.menuIndex = hoveredOption
            runtime.update(forward)

            if (history.isEmpty() || forward) {
                history.push(runtime.saveState())
            }

            deltaTime = 0f
        }

        wantsForward = false
        hoveredOption = -1
    }

    fun drawImages(canvas: Canvas) {
        canvas.custom {
            val background = runtime.background
            if (background != null) {
                drawImage(background, 1f)
            }

            for ((_, image) in runtime.images) {
                drawImage(image, 0.7f)
            }
        }
    }

    fun drawMenuText(canvas: Canvas, alpha: Int, text: String): Int {
        return canvas.drawText(
            x + width.shr(1), y + height.shr(1), 2,
            menuFont, text,
            Color.white.withAlpha(alpha),
            background.color.withAlpha(0),
            -1, -1, // no automatic line breaks
            AxisAlignment.CENTER,
            AxisAlignment.CENTER
        )
    }

    fun drawMenu(canvas: Canvas, menu: Command.Menu) {
        val text = menu.choices.joinToString("\n") { choice -> choice.text }
        val size = drawMenuText(canvas, 0, text)

        canvas.drawRect(x, y, width, height, Color.black.withAlpha(180))

        val lineHeight = menuFont.lineSpacingI
        val padding = 4
        val windowStack = windowStack
        val hoverX = abs(windowStack.mouseXi - (x + width.shr(1))) <= getSizeX(size)
        for (i in menu.choices.indices) {
            val y0 = y + (height - getSizeY(size)).shr(1) + lineHeight * i - 4
            val h = lineHeight - 4
            val isHovered = hoverX && windowStack.mouseYi - y0 in 0 until h
            if (isHovered) hoveredOption = i
            val color = if (isHovered) Color.black else background.color.withAlpha(200)
            val radius = 6f
            canvas.drawRoundedRect(
                x + (width - getSizeX(size)).shr(1) - padding, y0,
                getSizeX(size) + 2 * padding, h,
                radius, radius, radius, radius,
                1f, color, color,
                color.withAlpha(0), 1f
            )
        }

        drawMenuText(canvas, 255, text)
    }

    fun drawStoryText(canvas: Canvas, alpha: Int, text: String): Int {
        return canvas.drawText(
            x + width / 10, y + height, 2,
            font, text,
            Color.white.withAlpha(alpha),
            background.color.withAlpha(0),
            width * 8 / 10, height,
            AxisAlignment.MIN,
            AxisAlignment.MAX
        )
    }

    fun drawText(canvas: Canvas, text: Command.Say) {
        // todo speaking-text-animation

        val size = drawStoryText(canvas, 0, text.text)
        val sp = font.lineSpacingI

        canvas.drawRect(
            x, y + height - (getSizeY(size) + sp),
            width, (getSizeY(size) + sp),
            background.color.withAlpha(200)
        )

        // draw who says it
        if (text.speaker != null) {
            // todo hard-coded color for speakers
            val color = text.speaker.hashCode() or 0x606060
            canvas.drawText(
                x + width / 20, y + height - getSizeY(size), 2,
                font, text.speaker.camelCaseToTitle(), color.withAlpha(255),
                background.color.withAlpha(0),
                -1, -1,
                AxisAlignment.MIN, AxisAlignment.MAX
            )
        }

        // todo first layout, then substring, so overflow on the right side is immediately accounted for
        var text = text.text
        if (text != lastMessage) {
            lastMessage = text
            textProgress = 0f
            text = ""
        } else {
            textProgress += Time.deltaTime.toFloat()
            val length = (textProgress * 120f).toInt()
            if (length < text.length) text = text.substring(0, length)
        }

        canvas.drawText(
            x + width / 10, y + height - getSizeY(size), 2,
            font, text, Color.white,
            background.color.withAlpha(0),
            width * 8 / 10, height,
            AxisAlignment.MIN, AxisAlignment.MIN
        )
    }

    override fun draw(canvas: Canvas) {
        progressForward()
        drawImages(canvas)

        val menu = runtime.menu
        if (menu != null) drawMenu(canvas, menu)

        // todo blur the background, when someone is speaking?
        // todo or just some dark overlay, that doesn't effect the speaker?

        val text = runtime.text
        if (menu == null && text != null) {
            drawText(canvas, text)
        }
    }
}