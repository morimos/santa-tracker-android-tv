/* Google Santa Tracker Present Bounce, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import java.io.Reader
import kotlin.math.*
import org.jbox2d.callbacks.ContactImpulse
import org.jbox2d.callbacks.ContactListener
import org.jbox2d.collision.Manifold
import org.jbox2d.collision.shapes.*
import org.jbox2d.common.Vec2
import org.jbox2d.dynamics.*
import org.jbox2d.dynamics.contacts.Contact

internal data class Beam(val art: String, val x: Float, val y: Float, val angle: Float)
internal data class BounceLevel(
    val square: Boolean, val x: Float, val y: Float, val pipeX: Float, val pipeY: Float,
    val goalX: Float, val goalY: Float, val belts: Int, val springs: Int, val beams: List<Beam>
) {
    companion object {
        fun read(input: Reader): List<BounceLevel> = input.readLines().map { line ->
            val t = line.split(' ')
            require(t.first() in listOf("presentSquare","presentBall") && (t.size - 9) % 4 == 0)
            BounceLevel(t[0] == "presentSquare", t[1].toFloat(), t[2].toFloat(), t[3].toFloat(),
                t[4].toFloat(), t[5].toFloat(), t[6].toFloat(), t[7].toInt(), t[8].toInt(),
                t.drop(9).chunked(4).map { Beam(it[0], it[1].toFloat(), it[2].toFloat(), it[3].toFloat()) })
        }
    }
}

internal enum class Tool(val title: String) { BELT("Förderband"), SPRING("Feder") }
internal data class Part(val tool: Tool, val x: Int, val y: Int, val degrees: Int = 0, val direction: Int = 1) {
    val angle get() = Math.toRadians(degrees.toDouble()).toFloat()
    // Extents of a capsule or a spring, including its rotating top plate.
    val rx get() = ceil(if (tool == Tool.BELT) 35 + 155 * abs(cos(angle))
        else 37.5f * abs(cos(angle)) + 41 * abs(sin(angle))).toInt()
    val ry get() = ceil(if (tool == Tool.BELT) 35 + 155 * abs(sin(angle))
        else 37.5f * abs(sin(angle)) + 41 * abs(cos(angle))).toInt()
    fun bounded() = copy(x = x.coerceIn(rx, 1600 - rx), y = y.coerceIn(ry, 900 - ry))
}

internal enum class Hit { WALL, BELT, SPRING, GOAL, MISS }

/** Web coordinates run from (0,0) to (1600,900), at 30 pixels per metre. */
internal class BounceWorld(val level: BounceLevel) : ContactListener {
    private val world = World(Vec2())
    private val force = Vec2(0f,150f)
    private var gift: Body? = null
    private var previousSpin = 0f
    private val pieces = mutableMapOf<Part,Body>()
    private val fixed = mutableListOf<Body>()
    var hit: Hit? = null
        private set
    var spring: Part? = null
        private set

    var age = 0
        private set
    val falling get() = gift != null
    val x get() = (gift?.position?.x ?: 0f) * 30
    val y get() = (gift?.position?.y ?: 0f) * 30
    val angle get() = (gift?.angle ?: 0f) * 180f / PI.toFloat()

    private fun vec(x: Float, y: Float) = Vec2(x / 30f, y / 30f)
    private fun body(x: Float, y: Float, radians: Float = 0f) =
        world.createBody(BodyDef().apply { position.set(vec(x, y)); angle = radians })
    private fun Body.add(s: Shape, grip: Float, bounce: Float, kind: Hit? = null) {
        createFixture(FixtureDef().apply {
            shape = s
            density = 1f
            friction = grip
            restitution = bounce
        }).userData = kind
    }
    private fun box(w: Float, h: Float, x: Float = 0f, y: Float = 0f) =
        PolygonShape().apply { setAsBox(w/60, h/60, vec(x,y), 0f) }
    private fun circle(r: Float, x: Float = 0f) =
        CircleShape().apply { radius = r/30f; m_p.set(x/30f,0f) }
    private fun edge(a: Vec2, b: Vec2) = EdgeShape().apply { set(a,b) }

    init {
        world.setAllowSleep(false)
        world.setContactListener(this)
        val pipe = body(level.pipeX, level.pipeY)
        pipe.add(box(129.96f,132f,115.52f,28.6f), .4f,.3f)
        for (x in listOf(-173.28f,0f)) pipe.add(edge(vec(x,-220f),vec(x,110f)),.4f,.3f)
        fixed.add(pipe)
        val bowl = body(level.goalX, level.goalY-30)
        listOf(vec(-128f/2.2f,-50f), vec(-51.2f,-40f), vec(-76.8f,15f),
            vec(-57.6f,60f), vec(57.6f,60f), vec(76.8f,15f), vec(51.2f,-40f),
            vec(128f/2.2f,-50f)).zipWithNext { a,b -> bowl.add(edge(a,b),1f,0f) }
        bowl.add(box(192f,20f,0f,78f),1f,0f)
        bowl.add(box(76.8f,600f,0f,390f),1f,0f)
        // A rim or pedestal collision is not a win. Only this inner edge scores.
        bowl.add(edge(vec(-38.4f,40f),vec(38.4f,40f)),1f,0f,Hit.GOAL)
        fixed.add(bowl)
        level.beams.forEach { fixed.add(cane(it)) }
    }

    private fun cane(beam: Beam): Body {
        val b = body(beam.x, beam.y, Math.toRadians(beam.angle.toDouble()).toFloat())
        val outline = mutableListOf<Vec2>()
        fun arc(x: Float, y: Float, radius: Float, start: Int, sweep: Int) {
            for (i in 0..9) {
                val theta = Math.toRadians(start + sweep*i/9.0)
                outline.add(vec(x + radius*cos(theta).toFloat(), y + radius*sin(theta).toFloat()))
            }
        }
        // The ten samples per arc include the rounded caps and the inner elbow.
        if (beam.art.startsWith("angled")) {
            arc(-164.5f,-84.5f,18f,-270,180)
            arc(92.5f,-12.5f,90f,-90,90)
            arc(164.5f,84.5f,18f,0,180)
            arc(92.5f,-12.5f,54f,0,-90)
        } else {
            arc(-127f,0f,18f,-270,180)
            arc(127f,0f,18f,-90,180)
        }
        outline.forEachIndexed { i,p -> b.add(edge(p,outline[(i+1)%outline.size]),.4f,.3f,Hit.WALL) }
        return b
    }

    private fun create(part: Part): Body {
        val b = body(part.x.toFloat(),part.y.toFloat(),part.angle)
        b.userData = part
        if (part.tool == Tool.SPRING) {
            b.add(box(75f,2f,0f,-40f),1f,1.1f,Hit.SPRING)
            b.add(box(60f,80f),1f,.3f)
        } else {
            b.add(circle(35f,-155f),.9f,.2f)
            b.add(circle(35f,155f),.9f,.2f)
            b.add(box(310f,70f),.9f,.2f,Hit.BELT)
        }
        return b
    }

    /** Test actual rotated fixtures, so an angled conveyor can fit between sloping beams. */
    fun fits(part: Part): Boolean {
        if (part != part.bounded()) return false
        // Do not let a TV placement jump behind the pipe or inside the bowl.
        if (part.y - part.ry < level.pipeY + 110 && part.x + part.rx > level.pipeX - 173 &&
            part.x - part.rx < level.pipeX) return false
        if (part.y < level.pipeY + 190 && part.x > level.pipeX - 173 && part.x < level.pipeX) return false
        if (abs(part.x - level.goalX) < 70 && abs(part.y - level.goalY + 30) < 60) return false
        val probe = create(part)
        val valid = (fixed + pieces.values).none { other ->
            var a: Fixture? = probe.fixtureList
            while (a != null) {
                var b: Fixture? = other.fixtureList
                while (b != null) {
                    if (world.pool.collision.testOverlap(a.shape,0,b.shape,0,probe.transform,other.transform)) {
                        return@none true
                    }
                    b = b.next
                }
                a = a.next
            }
            false
        }
        world.destroyBody(probe)
        return valid
    }
    fun put(part: Part) { pieces[part] = create(part) }
    fun remove(part: Part) { world.destroyBody(pieces.remove(part)!!) }
    fun clearGift() {
        gift?.let { world.destroyBody(it) }
        gift = null
        age = 0
        previousSpin = 0f
        hit = null
        spring = null
    }
    fun drop() {
        clearGift()
        gift = world.createBody(BodyDef().apply {
            type = BodyType.DYNAMIC
            position.set(vec(level.x,level.y))
            bullet = true
        }).also { it.add(if (level.square) box(50f,50f) else circle(25f),.2f,0f) }
    }
    fun step(): Hit? {
        val parcel = gift ?: return null
        hit = null
        spring = null
        // This is a fixed force, not gravitational acceleration. The square is heavier.
        parcel.applyForce(force,parcel.position)
        world.step(1f/60,8,8)
        age++
        if (hit == Hit.GOAL) {
            clearGift()
            return Hit.GOAL
        }
        if (y > 1170f || x < -50f || x > 1650f) {
            clearGift()
            return Hit.MISS
        }
        return hit
    }

    override fun beginContact(c: Contact) {
        val fixture = if (c.fixtureA.body === gift) c.fixtureB else c.fixtureA
        val impact = fixture.userData as? Hit ?: return
        if (hit != Hit.GOAL && (impact == Hit.GOAL || hit != Hit.SPRING)) hit = impact
        if (impact == Hit.SPRING) spring = fixture.body.userData as Part
        if (impact == Hit.BELT && !level.square) {
            val ball = gift ?: return
            if (previousSpin != 0f && round(previousSpin*10) == round(ball.angularVelocity*10)) {
                ball.angularVelocity = 0f
            }
            previousSpin = ball.angularVelocity
        }
    }
    override fun preSolve(c: Contact, old: Manifold) {
        val part = (c.fixtureA.body.userData ?: c.fixtureB.body.userData) as? Part ?: return
        // JBox2D exposes conveyor speed at contact rather than moving a static body.
        if (part.tool == Tool.BELT) c.tangentSpeed = -6f * part.direction
    }
    override fun endContact(c: Contact) = Unit
    override fun postSolve(c: Contact, impulse: ContactImpulse) = Unit
}
