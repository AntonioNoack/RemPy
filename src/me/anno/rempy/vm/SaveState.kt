package me.anno.rempy.vm

import me.anno.rempy.animation.Image

data class SaveState(
    val index: Int,
    val variables: Map<String, Any>,
    val background: Image?,
    val shownImages: List<Image>,
    val currentText: String?,
    val currentMenu: MenuState?
)
