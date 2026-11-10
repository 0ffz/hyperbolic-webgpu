package me.dvyy.hyperbolic.model.geometry

import me.dvyy.engine.math.*
data class Ray3<S : Space>(val pos: Vec3<S>, val dir: Vec3<S>) {
    constructor(x: Float, y: Float, z: Float, d1: Float, d2: Float, d3: Float) : this(Vec3(x, y, z), Vec3(d1, d2, d3))
}