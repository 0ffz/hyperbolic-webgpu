package me.dvyy.hyperbolic.model

import io.kotest.matchers.nulls.shouldBeNull
import me.dvyy.hyperbolic.model.geometry.Ray3
import me.dvyy.hyperbolic.model.geometry.World
import me.dvyy.hyperbolic.model.geometry.Projection
import kotlin.test.Test

class ProjectionTests {
    @Test
    fun `hyperboloid should interesect correctly`() {
        // On z=0 plane, looking at plane
        Projection.Hyperboloid.intersect(Ray3<World>(1f,0f,0f, 1f,0f,0f)).shouldBeNull()
        println(Projection.Hyperboloid.intersect(Ray3<World>(-2f,0f,1f, 1f,0f,0f)))
    }
}