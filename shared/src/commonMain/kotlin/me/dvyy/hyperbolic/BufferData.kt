package me.dvyy.hyperbolic

import me.dvyy.engine.ui.UiQuad
import korlibs.io.async.runBlockingNoJs
import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector3F
import kotlinx.serialization.json.Json
import me.dvyy.engine.core.text.MSDFAtlas
import me.dvyy.engine.structs.Vec3fStruct
import me.dvyy.memorysegment.*
import me.dvyy.shared.generated.resources.Res
import kotlin.math.sqrt

object BufferData {
    private val json = Json { ignoreUnknownKeys = true }
    val atlas = runBlockingNoJs {
        val data = Res.readBytes("files/font-gidole-regular.json")
        println("Read bytes!")
        json.decodeFromString(MSDFAtlas.serializer(), data.decodeToString())
    }

    fun point(x: Float, y: Float): Vector3F {
        return Vector3F(x, y, sqrt(x * x + y * y + 1f))
    }

    fun Vec3fStruct.crossM(a: Vector3F, b: Vector3F) {
        x = a.y * b.z - a.z * b.y
        y = a.z * b.x - a.x * b.z
        z = -(a.x * b.y - a.y * b.x)
    }

    val text = "Test text".map { char -> atlas.glyphs.first { it.unicode == char.code } }
    val quadData = Ptr(memorySegmentOf(UiQuad.byteSize.toInt() * text.size), UiQuad.byteSize, ::UiQuad).also {
        var xOffset = 0f
        val fontSize = 50
        text.forEachIndexed { index, glyph ->
            it[index] {
                rect {
                    //TODO correctly skip adding triangles for whitespace but advance
                    val glyph = glyph.planeBounds ?: return@rect
                    x = xOffset * fontSize; y = 100f - glyph.top.toFloat() * fontSize; z = glyph.width.toFloat() * fontSize; w = glyph.height.toFloat() * fontSize;
                }
                color { x = 1f; y = 1f; z = 1f; w = 1f }
                atlasBounds {
                    val glyph = glyph.atlasBounds ?: return@atlasBounds
                    val width = atlas.atlas.width.toFloat()
                    val height = atlas.atlas.height.toFloat()
                    x = glyph.left.toFloat() / width
                    y = 1f - glyph.top.toFloat() / height
                    z = glyph.width.toFloat() / width
                    w = glyph.height.toFloat() / height
                }
            }
            xOffset += glyph.advance.toFloat()
        }
//        it[0] {
//        }
//        it[1] {
//            rect { x = 20f; y = 120f; z = 100f; w = 100f; }
//            color { x = 0f; y = 1f; w = 1f }
//        }
    }

    fun Vector3F.toPoincareDisk(): Vector2F {
        return Vector2F(x / (z + 1.0), y / (z + 1.0))
    }
    fun Vector3F.toUpperHalfPlane(): Vector2F {
        return Vector2F(x / (z + y), 1 / (z - y))
    }
}
