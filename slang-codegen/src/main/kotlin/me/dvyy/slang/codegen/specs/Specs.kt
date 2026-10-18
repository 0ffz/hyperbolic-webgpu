package me.dvyy.slang.codegen.specs

import me.dvyy.slang.codegen.LayoutRules

data class StructSpec(
    val name: String,
    val module: String,
    val layout: LayoutRules,
    val size: Int,
    val alignment: Int,
    val stride: Int,
    val fields: List<FieldSpec>,
)

data class FieldSpec(
    val name: String,
    val offset: Int,
    val type: SlangTypeSpec,
)

data class EnumSpec(
    val name: String,
    val module: String,
    val cases: List<EnumCaseSpec>,
)

data class EnumCaseSpec(val name: String, val value: Int)
