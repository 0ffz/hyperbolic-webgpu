package me.dvyy.engine.ui.theme

import io.ygdrasil.webgpu.Color

/**
 * The Tailwind CSS v4 default palette, as sRGB hex converted from Tailwind's oklch definitions.
 *
 * Usage: `Tailwind.blue.s500`.
 */
object Tailwind {
    val black = hexColor("#000000")
    val white = hexColor("#ffffff")

    val red = Palette("#fef2f2", "#ffe2e2", "#ffc9c9", "#ffa2a2", "#ff6467", "#fb2c36", "#e7000b", "#c10007", "#9f0712", "#82181a", "#460809")
    val orange = Palette("#fff7ed", "#ffedd4", "#ffd6a7", "#ffb86a", "#ff8904", "#ff6900", "#f54900", "#ca3500", "#9f2d00", "#7e2a0c", "#441306")
    val amber = Palette("#fffbeb", "#fef3c6", "#fee685", "#ffd230", "#ffb900", "#fe9a00", "#e17100", "#bb4d00", "#973c00", "#7b3306", "#461901")
    val yellow = Palette("#fefce8", "#fef9c2", "#fff085", "#ffdf20", "#fdc700", "#f0b100", "#d08700", "#a65f00", "#894b00", "#733e0a", "#432004")
    val lime = Palette("#f7fee7", "#ecfcca", "#d8f999", "#bbf451", "#9ae600", "#7ccf00", "#5ea500", "#497d00", "#3c6300", "#35530e", "#192e03")
    val green = Palette("#f0fdf4", "#dcfce7", "#b9f8cf", "#7bf1a8", "#05df72", "#00c950", "#00a63e", "#008236", "#016630", "#0d542b", "#032e15")
    val emerald = Palette("#ecfdf5", "#d0fae5", "#a4f4cf", "#5ee9b5", "#00d492", "#00bc7d", "#009966", "#007a55", "#006045", "#004f3b", "#002c22")
    val teal = Palette("#f0fdfa", "#cbfbf1", "#96f7e4", "#46ecd5", "#00d5be", "#00bba7", "#009689", "#00786f", "#005f5a", "#0b4f4a", "#022f2e")
    val cyan = Palette("#ecfeff", "#cefafe", "#a2f4fd", "#53eafd", "#00d3f2", "#00b8db", "#0092b8", "#007595", "#005f78", "#104e64", "#053345")
    val sky = Palette("#f0f9ff", "#dff2fe", "#b8e6fe", "#74d4ff", "#00bcff", "#00a6f4", "#0084d1", "#0069a8", "#00598a", "#024a70", "#052f4a")
    val blue = Palette("#eff6ff", "#dbeafe", "#bedbff", "#8ec5ff", "#51a2ff", "#2b7fff", "#155dfc", "#1447e6", "#193cb8", "#1c398e", "#162456")
    val indigo = Palette("#eef2ff", "#e0e7ff", "#c6d2ff", "#a3b3ff", "#7c86ff", "#615fff", "#4f39f6", "#432dd7", "#372aac", "#312c85", "#1e1a4d")
    val violet = Palette("#f5f3ff", "#ede9fe", "#ddd6ff", "#c4b4ff", "#a684ff", "#8e51ff", "#7f22fe", "#7008e7", "#5d0ec0", "#4d179a", "#2f0d68")
    val purple = Palette("#faf5ff", "#f3e8ff", "#e9d4ff", "#dab2ff", "#c27aff", "#ad46ff", "#9810fa", "#8200db", "#6e11b0", "#59168b", "#3c0366")
    val fuchsia = Palette("#fdf4ff", "#fae8ff", "#f6cfff", "#f4a8ff", "#ed6aff", "#e12afb", "#c800de", "#a800b7", "#8a0194", "#721378", "#4b004f")
    val pink = Palette("#fdf2f8", "#fce7f3", "#fccee8", "#fda5d5", "#fb64b6", "#f6339a", "#e60076", "#c6005c", "#a3004c", "#861043", "#510424")
    val rose = Palette("#fff1f2", "#ffe4e6", "#ffccd3", "#ffa1ad", "#ff637e", "#ff2056", "#ec003f", "#c70036", "#a50036", "#8b0836", "#4d0218")
    val slate = Palette("#f8fafc", "#f1f5f9", "#e2e8f0", "#cad5e2", "#90a1b9", "#62748e", "#45556c", "#314158", "#1d293d", "#0f172b", "#020618")
    val gray = Palette("#f9fafb", "#f3f4f6", "#e5e7eb", "#d1d5dc", "#99a1af", "#6a7282", "#4a5565", "#364153", "#1e2939", "#101828", "#030712")
    val zinc = Palette("#fafafa", "#f4f4f5", "#e4e4e7", "#d4d4d8", "#9f9fa9", "#71717b", "#52525c", "#3f3f46", "#27272a", "#18181b", "#09090b")
    val neutral = Palette("#fafafa", "#f5f5f5", "#e5e5e5", "#d4d4d4", "#a1a1a1", "#737373", "#525252", "#404040", "#262626", "#171717", "#0a0a0a")
    val stone = Palette("#fafaf9", "#f5f5f4", "#e7e5e4", "#d6d3d1", "#a6a09b", "#79716b", "#57534d", "#44403b", "#292524", "#1c1917", "#0c0a09")
    val mauve = Palette("#fafafa", "#f3f1f3", "#e7e4e7", "#d7d0d7", "#a89ea9", "#79697b", "#594c5b", "#463947", "#2a212c", "#1d161e", "#0c090c")
    val olive = Palette("#fbfbf9", "#f4f4f0", "#e8e8e3", "#d8d8d0", "#abab9c", "#7c7c67", "#5b5b4b", "#474739", "#2b2b22", "#1d1d16", "#0c0c09")
    val mist = Palette("#f9fbfb", "#f1f3f3", "#e3e7e8", "#d0d6d8", "#9ca8ab", "#67787c", "#4b585b", "#394447", "#22292b", "#161b1d", "#090b0c")
    val taupe = Palette("#fbfaf9", "#f3f1f1", "#e8e4e3", "#d8d2d0", "#aba09c", "#7c6d67", "#5b4f4b", "#473c39", "#2b2422", "#1d1816", "#0c0a09")

    class Palette(
        s50: String, s100: String, s200: String, s300: String, s400: String, s500: String,
        s600: String, s700: String, s800: String, s900: String, s950: String,
    ) {
        val s50: Color = hexColor(s50)
        val s100: Color = hexColor(s100)
        val s200: Color = hexColor(s200)
        val s300: Color = hexColor(s300)
        val s400: Color = hexColor(s400)
        val s500: Color = hexColor(s500)
        val s600: Color = hexColor(s600)
        val s700: Color = hexColor(s700)
        val s800: Color = hexColor(s800)
        val s900: Color = hexColor(s900)
        val s950: Color = hexColor(s950)

        fun tone(tone: Int) = when(tone) {
            0 -> s50
            1 -> s100
            2 -> s200
            3 -> s300
            4 -> s400
            5 -> s500
            6 -> s600
            7 -> s700
            8 -> s800
            9 -> s900
            10 -> s950
            else -> s500
        }
    }
}
