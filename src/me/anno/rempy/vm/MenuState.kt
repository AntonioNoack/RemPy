package me.anno.rempy.vm

import me.anno.rempy.script.Command

data class MenuState(
    val choices: List<Command.MenuChoice>,
    val selected: Int
)
