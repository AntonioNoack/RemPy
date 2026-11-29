package me.anno.rempy

import me.anno.config.DefaultConfig.style
import me.anno.engine.Events.addEvent
import me.anno.engine.WindowRenderFlags.showFPS
import me.anno.io.files.Reference.getReference
import me.anno.rempy.script.ScriptParser
import me.anno.rempy.vm.RemPyRuntime
import me.anno.ui.debug.PureTestEngine.Companion.testPureUI
import org.apache.logging.log4j.LogManager

private val LOGGER = LogManager.getLogger("RemPy")

fun main() {

    val documents = getReference("/mnt/Windows/Users/Antonio/Documents")
    val project = documents.getChild("IdeaProjects/AKISAv7/assets/visualnovel")
    val sources = project.getChild("chapters/1")
    val images = project.getChild("images/rempy")

    val source = sources.listChildren()
        .sortedBy { it.nameWithoutExtension.toInt() }
        .joinToString("\n") { it.readTextSync() }

    val imageMap = images.listChildren()
        .associateBy { it.nameWithoutExtension }

    LOGGER.info("Source length: ${source.length}")

    val runtime = RemPyRuntime(ScriptParser(source).parse())
    LOGGER.info("Command Length: ${runtime.script.commands.size}")

    // todo load/save system
    // todo take screenshots for them

    // at the start, ask for the player's name -> no, game script must do that
    runtime.vars.set("name", "Antonio")

    addEvent(1000) { showFPS = false }
    testPureUI("RemPy", RemPyPanel(runtime, imageMap, style))
}
