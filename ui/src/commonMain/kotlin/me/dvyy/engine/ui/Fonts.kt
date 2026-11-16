package me.dvyy.engine.ui

import me.dvyy.engine.ui.text.MSDFAtlas

class Fonts(atlas: MSDFAtlas) {
    val icons = atlas.font("Lucide")
    val math = atlas.font("LibertinusMath-Regular").merge(icons)

    /** Text font with [icons] merged in, so icons can be inlined in any text: `"${Lucide.Trash} Delete"`. */
    val default = atlas.font("FiraSans-Regular").merge(icons)
}
