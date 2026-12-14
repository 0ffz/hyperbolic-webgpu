package me.dvyy.slang.structs

object Mat4x4fStruct : Struct<Mat4x4fStruct> {
    override val byteSize = 16 * 4
    override val alignment = 16
}
