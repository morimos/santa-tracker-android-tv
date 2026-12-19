/* Google Santa Tracker Gumball, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2019, 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import java.io.Reader
import org.jbox2d.callbacks.ContactImpulse
import org.jbox2d.callbacks.ContactListener
import org.jbox2d.collision.Manifold
import org.jbox2d.collision.shapes.CircleShape
import org.jbox2d.collision.shapes.PolygonShape
import org.jbox2d.common.Vec2
import org.jbox2d.dynamics.*
import org.jbox2d.dynamics.contacts.Contact
import kotlin.math.*

internal data class Cane(val x: Float, val y: Float, val width: Float, val angle: Float, val mirrored: Boolean)

internal data class GumLevel(val name: String, val spawn: List<Int>, val canes: List<Cane>) {
    companion object {
        fun read(input: Reader): List<GumLevel> {
            val lines = input.readLines()
            val split = lines.indexOf("")
            val boards = lines.drop(split + 1).groupBy({ it.substringBefore(' ') }) {
                val p = it.split(' ')
                Cane(p[1].toFloat(), p[2].toFloat(), p[3].toFloat(), p[4].toFloat(), p[5].toBooleanStrict())
            }
            return lines.take(split).map {
                val row = it.split(' ')
                GumLevel(row.first(), row.drop(1).map(String::toInt), boards.getValue(row.first()))
            }
        }
    }
}

internal const val GUM_HZ = 60
private const val DT = 1f / GUM_HZ
private const val RAD = (PI / 180).toFloat()
private const val SCALE = .01f
internal enum class Surface { CANE, FLOOR, OUT, GOAL }
internal class GumBall(val body: Body, val spawn: Int) {
    var floorTicks = -1
    var respawns = 0
    var collected = false
    var hit: Surface? = null
    val x get() = body.position.x / SCALE
    val y get() = body.position.y / SCALE
    val rotation get() = body.angle / RAD

    fun drop(jitter: Float) {
        floorTicks = -1
        body.setTransform(Vec2((spawn + jitter) * SCALE, -4.5f), 0f)
        body.linearVelocity = Vec2()
        body.angularVelocity = 0f
        body.isActive = true
    }
}

/**
 * The origin is the pivot of the board. The Web world uses (6, 4.5) metres
 * for that point and 100 artwork pixels per metre. The floor never tilts.
 */
internal class GumballWorld(level: GumLevel) : ContactListener {
    private val world = World(Vec2(0f,20f))
    private val floor = world.createBody(BodyDef())
    private val board = world.createBody(BodyDef().apply { type = BodyType.KINEMATIC })
    val balls = level.spawn.map { x ->
        val body = world.createBody(BodyDef().apply { type = BodyType.DYNAMIC; active = false })
        body.createFixture(FixtureDef().apply {
            shape = CircleShape().apply { radius = .19f }
            density = 1f
            restitution = .2f
        })
        GumBall(body,x).also { body.userData = it }
    }
    val angle get() = board.angle / RAD
    val velocity get() = board.angularVelocity / RAD
    var impact = 0f
        private set
    var rolling = 0f
        private set

    init {
        world.setAllowSleep(false)
        world.setContactListener(this)
        for (side in listOf(-1f, 1f)) {
            floor.box(4f,.08f,Vec2(side*5.21f,3.04f),0f,Surface.FLOOR)
            floor.box(.08f,4f,Vec2(side*6.6f,0f),0f,Surface.OUT)
            val ramp = PolygonShape()
            ramp.radius = .005f
            ramp.set(arrayOf(Vec2(side*1.21f,3.12f), Vec2(side*1.21f,2.61f), Vec2(side*.94f,3.12f)),3)
            floor.createFixture(ramp,0f)
        }
        floor.box(2.30f,.08f,Vec2(0f,3.38f),0f,Surface.GOAL)
        level.canes.forEach(::addCane)
    }

    private fun Body.box(w: Float,h: Float,center: Vec2,angle: Float,tag: Surface) {
        val shape = PolygonShape()
        // Box2DWeb uses linearSlop (0.5 px) for the polygon skin. The JBox2D
        // default doubles it, wedging a 38 px ball inside the 39 px cane opening.
        shape.radius = .005f
        shape.setAsBox(w,h,center,angle)
        createFixture(shape,0f).userData = tag
    }

    // Mirror after rotation, matching the transform order in platform.js and the artwork.
    private fun addCane(cane: Cane) {
        val rad = cane.angle * RAD
        val mirror = if (cane.mirrored) -1f else 1f
        fun point(x: Float,y: Float) = Vec2(
            (cane.x + mirror * (x*cos(rad) - y*sin(rad))) * SCALE,
            (cane.y + x*sin(rad) + y*cos(rad)) * SCALE
        )
        val half = cane.width / 2
        val round = cane.angle > 90 && cane.angle < 270
        val trim = if (round) 17.5f else 0f
        board.box((half-trim)*SCALE,.08f,point(trim,0f),rad*mirror,Surface.CANE)
        if (round) {
            val hook = CircleShape()
            hook.radius = .35f
            hook.m_p.set(point(35f-half,-27f))
            board.createFixture(hook,0f).userData = Surface.CANE
        } else {
            board.box(.08f,.27f,point(8f-half,-35f),rad*mirror,Surface.CANE)
            board.box(.175f,.08f,point(33.5f-half,-55f),rad*mirror,Surface.CANE)
        }
    }

    fun restoreTilt(degrees: Float, speed: Float) {
        board.setTransform(Vec2(),degrees*RAD)
        board.angularVelocity = speed*RAD
    }

    fun step(direction: Int) {
        val delta = direction * 9f - angle
        val speed = velocity
        val change = 360f * DT
        val next = when {
            abs(delta) < .01f -> 0f
            abs(delta) > speed*speed / 360f -> (speed + sign(delta)*change).coerceIn(-50f,50f)
            abs(speed) > change -> speed - sign(speed)*change
            else -> delta
        }
        board.angularVelocity = next * RAD
        impact = 0f
        rolling = 0f
        world.step(DT,10,10)
    }

    override fun beginContact(contact: Contact) {
        val a = contact.fixtureA
        val b = contact.fixtureB
        val ball = (a.body.userData ?: b.body.userData) as? GumBall ?: return
        val surface = (a.userData ?: b.userData) as? Surface ?: return
        // JBox2D locks the world in callbacks. Queue removal until the step has finished.
        when (surface) {
            Surface.FLOOR -> ball.floorTicks = 7 * GUM_HZ / 2
            Surface.GOAL, Surface.OUT -> ball.hit = surface
            else -> Unit
        }
    }
    override fun postSolve(contact: Contact,impulse: ContactImpulse) {
        val a = contact.fixtureA
        val b = contact.fixtureB
        val surface = a.userData ?: b.userData
        if (surface != Surface.CANE && surface != Surface.FLOOR) return
        val ball = (a.body.userData ?: b.body.userData) as? GumBall ?: return
        val force = impulse.normalImpulses[0]
        if (force >= .3f) impact = max(impact,force)
        rolling = max(rolling,min(1f,abs(ball.body.linearVelocity.x)/2))
    }
    override fun endContact(contact: Contact) = Unit
    override fun preSolve(contact: Contact,oldManifold: Manifold) = Unit
}
