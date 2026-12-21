package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class RailGameTest {
    private val launch=FloatArray(32)
    private fun target(i:Int,x:Float,y:Float,d:Float)=Aim(i,x,y,40f,d,WorldPoint(d,0f,0f))
    private val targets=listOf(target(0,200f,450f,20f),target(1,600f,450f,5f),target(2,600f,800f,10f))

    @Test fun nearestIsReservedImmediatelyAndScoredOnArrival() {
        val game=RailGame(true)
        assertEquals(1,game.aim(targets)?.id)
        game.key(RailKey.OK,targets,launch)
        assertEquals(2,game.aim(targets)?.id)
        game.step(.1f,targets)
        assertEquals(0,game.score)
        assertEquals(0f,game.seconds)
        game.step(.16f,targets)
        assertEquals(100,game.score)
        game.step(.5f,targets)
        assertEquals(.5f,game.seconds)
        assertNull(game.aim(listOf(targets[1])))
    }

    @Test fun arrowsOverrideAutoAimAndHiddenTargetReleasesFocus() {
        val game=RailGame(false)
        for((k,id) in listOf(RailKey.DOWN to 2,RailKey.UP to 1,RailKey.LEFT to 0,RailKey.RIGHT to 1)) {
            game.key(k,targets,launch)
            assertEquals(id,game.aim(targets)?.id)
        }
        game.key(RailKey.LEFT,targets,launch)
        game.step(.02f,targets.drop(1))
        assertEquals(1,game.aim(targets)?.id)
        game.key(RailKey.OK, emptyList(),launch)
        assertTrue(game.parcels.isEmpty())
    }

    @Test fun fastThrowsNeverScoreTwiceAndPauseFreezesFlight() {
        val game=RailGame(false)
        repeat(5) {game.key(RailKey.OK,targets,launch)}
        assertEquals(3,game.parcels.size)
        game.key(RailKey.BACK,targets,launch)
        repeat(4) {game.step(.5f,targets)}
        assertEquals(0,game.score)
        game.key(RailKey.OK,targets,launch)
        repeat(4) {game.step(.5f,targets)}
        assertEquals(300,game.score)
        assertTrue(game.parcels.isEmpty())
        assertNull(game.aim(targets))
    }

    @Test fun originalThrowSpeedAndCappedArch() {
        val parcel=Parcel(targets.first(),FloatArray(16),1)
        assertEquals(1f,parcel.duration)
        assertFalse(parcel.advance(.5f))
        assertEquals(2f,parcel.transform[13])
        assertTrue(parcel.advance(.5f))
        assertEquals(20f,parcel.transform[12])
        assertEquals(0f,parcel.transform[13])
    }

    @Test fun endRestartAndExit() {
        val game=RailGame(true)
        game.key(RailKey.OK,targets,launch)
        repeat(121) {game.step(.5f,targets)}
        assertEquals(RailMode.OVER,game.mode)
        assertEquals(0,game.remaining)
        game.key(RailKey.OK,targets,launch)
        assertEquals(60,game.remaining)
        assertEquals(0,game.score)
        assertEquals(0,game.reserved)
        game.key(RailKey.MENU,targets,launch)
        game.key(RailKey.UP,targets,launch)
        game.key(RailKey.OK,targets,launch)
        assertTrue(game.exit)
    }

    @Test fun resumeKeepsTrainTimeScoreManualAimAndPauseSelection() {
        val game=RailGame(true)
        game.key(RailKey.OK,targets,launch)
        repeat(13) { game.step(.5f,targets) }
        game.key(RailKey.LEFT,targets,launch)
        game.key(RailKey.MENU,targets,launch)
        repeat(2) { game.key(RailKey.DOWN,targets,launch) }
        game.key(RailKey.OK,targets,launch)
        game.key(RailKey.PAUSE,targets,launch)
        val saved=game.save()
        val copy=checkNotNull(RailGame.restore(saved))
        assertEquals(RailMode.PAUSED,copy.mode)
        assertFalse(copy.muted)
        assertEquals(2,copy.option)
        assertEquals(100,copy.score)
        assertEquals(54,copy.remaining)
        assertEquals(game.seconds,copy.seconds)
        assertEquals(game.elapsed,copy.elapsed)
        assertEquals(0,copy.aim(targets)?.id)
        assertFalse(copy.available(1))
        assertEquals(game.wrap,copy.wrap)
        repeat(120) { copy.step(.5f,targets) }
        assertArrayEquals(saved,copy.save())
        copy.key(RailKey.RESUME,targets,launch)
        copy.step(.5f,targets)
        assertEquals(6.5f,copy.seconds)
    }

    @Test fun restoredThrowsKeepTheirOriginalTrajectoryAndScoreOnlyOnce() {
        val game=RailGame(false)
        val pose=launch.copyOf().apply {
            this[16]=1f; this[21]=1f; this[26]=1f; this[31]=1f
            this[28]=-2f; this[29]=1f; this[30]=3f
        }
        repeat(3) { game.key(RailKey.OK,targets,pose) }
        game.step(.45f,targets)
        assertEquals(100,game.score)
        assertEquals(2,game.parcels.size)
        val copy=checkNotNull(RailGame.restore(game.save()))
        assertEquals(RailMode.PAUSED,copy.mode)
        assertEquals(game.reserved,copy.reserved)
        assertEquals(game.awards,copy.awards)
        assertNull(copy.aim(targets))
        copy.key(RailKey.RESUME,targets,launch)
        repeat(10) {
            assertArrayEquals(game.save(),copy.save())
            for((a,b) in game.parcels.zip(copy.parcels)) {
                assertArrayEquals(a.transform,b.transform,0f)
            }
            game.step(.1f,targets)
            copy.step(.1f,targets)
        }
        assertEquals(300,copy.score)
        assertTrue(copy.parcels.isEmpty())
        copy.key(RailKey.OK,targets,launch)
        assertTrue(copy.parcels.isEmpty())
    }

    @Test fun aRestoredResultStaysFinishedUntilAnExplicitRestart() {
        val game=RailGame(false)
        game.key(RailKey.OK,targets,launch)
        repeat(121) { game.step(.5f,targets) }
        game.key(RailKey.DOWN,targets,launch)
        game.key(RailKey.PAUSE,targets,launch)
        val copy=checkNotNull(RailGame.restore(game.save()))
        copy.key(RailKey.RESUME,targets,launch)
        assertEquals(RailMode.OVER,copy.mode)
        assertEquals(1,copy.option)
        assertEquals(100,copy.score)
        assertEquals(0,copy.remaining)
        copy.key(RailKey.UP,targets,launch)
        copy.key(RailKey.OK,targets,launch)
        assertEquals(RailMode.PLAY,copy.mode)
        assertEquals(0,copy.score)
        assertEquals(0,copy.reserved)
        assertEquals(60,copy.remaining)
        assertEquals(1,checkNotNull(RailGame.restore(copy.save())).round)
    }

    @Test fun saveIsBoundedEvenWithEveryTargetInFlightAndRejectsBadData() {
        val game=RailGame(true)
        val all=List(20) { target(it,300f,300f,5f) }
        repeat(20) { game.key(RailKey.OK,all,launch) }
        val saved=game.save()
        assertTrue(saved.size<3072)
        assertEquals(20,checkNotNull(RailGame.restore(saved)).parcels.size)
        assertNull(RailGame.restore(saved.copyOf(saved.size-1)))
        assertNull(RailGame.restore(saved.copyOf().apply { this[3]=2 }))
    }

    @Test fun fullImportedRideIsPlayableWithOneButton() {
        val game=RailGame(true)
        val scene=File("src/main/assets/railroad/workshop.bin").inputStream().use { stream ->
            RailScene(stream) { vertices, indices ->
                assertTrue(vertices.remaining()>0)
                assertEquals(0,indices.remaining()%12)
            }
        }
        assertEquals(9,game.aim(scene.visible)?.id)
        repeat(1900) { i ->
            if(i%8==0 && game.mode==RailMode.PLAY) game.key(RailKey.OK,scene.visible,scene.pose)
            game.step(1f/30f,scene.visible)
            scene.sample(game.seconds)
            assertTrue(scene.pose.all(Float::isFinite))
            assertTrue(scene.draws[scene.firstDraw]>0)
        }
        assertEquals(RailMode.OVER,game.mode)
        assertEquals(2000,game.score)
    }
}
