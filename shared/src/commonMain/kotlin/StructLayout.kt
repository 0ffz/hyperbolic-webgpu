interface StructLayout {
    val members: List<StructLayout>
    val byteSize: ULong
    val alignment: ULong get() = byteSize

    object FloatLayout : StructLayout {
        override val members: List<StructLayout> = listOf()
        override val byteSize: ULong = 4uL
        override val alignment: ULong = 4uL
    }
}