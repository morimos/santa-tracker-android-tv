/* Google Santa Tracker Build & Bolt, Copyright 2020 Google LLC.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.hardware.input.InputManager
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.OnBackPressedCallback
import kotlin.math.abs

class BuildBoltActivity : VillageScreen(), InputManager.InputDeviceListener {
    private lateinit var game: BoltGame
    private lateinit var screen: BoltView
    private lateinit var audio: BoltSound
    private var resumed = false
    private var visible = false
    private val axes = mutableMapOf<Int, Pair<Int, Int>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val levels = BoltLevel.read(assets.open("bolt/levels.txt"))
        audio = BoltSound(this)
        game = BoltGame(levels, intent.getBooleanExtra("muted",true), audio::play,
            initialDuel = intent.getIntExtra(RecordGallery.EXTRA_VARIANT, 0) == 1)
        savedInstanceState?.getByteArray("round")?.let(game::restore)
        screen = BoltView(this, game) { audio.sync(game,visible) }
        screen.setOnKeyListener { _, _, event -> handleKey(event) }
        setContentView(screen)
        screen.requestFocus()
        val inputs = getSystemService(InputManager::class.java)
        inputs.registerInputDeviceListener(this, null)
        if (savedInstanceState != null) game.checkDevices { inputs.getInputDevice(it) != null }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(0,BoltKey.BACK,true)
        })
        watchRecords(Stop.BUILD) {
            val variant = if (game.two) 1 else 0
            // Each level has a result screen, but the toy collections span the whole game.
            if (game.active) playing(variant)
            else if (game.phase == BoltPhase.RESULT && game.last) {
                finishRound(game.scores[0].size, variant, opponent = if (game.two) game.scores[1].size else -1)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("round",game.save())
        super.onSaveInstanceState(outState)
    }
    private fun sync() {
        if (!::screen.isInitialized) return
        val show = resumed && hasWindowFocus() && !isFinishing
        if (!show && visible) {
            axes.clear()
            game.pause()
        }
        visible = show
        screen.refresh(show)
        audio.sync(game,show)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onDestroy() {
        getSystemService(InputManager::class.java).unregisterInputDeviceListener(this)
        audio.close()
        super.onDestroy()
    }

    override fun onInputDeviceAdded(deviceId: Int) = Unit
    override fun onInputDeviceChanged(deviceId: Int) = Unit
    override fun onInputDeviceRemoved(deviceId: Int) {
        axes.remove(deviceId)
        game.disconnected(deviceId)
        sync()
    }

    private fun send(device: Int, key: BoltKey, down: Boolean) {
        if (!visible || isFinishing) return
        game.key(device,key,down)
        if (game.phase == BoltPhase.EXIT) finish() else sync()
    }

    private fun handleKey(event: KeyEvent): Boolean {
        val key = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> BoltKey.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> BoltKey.RIGHT
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> BoltKey.UP
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> BoltKey.DOWN
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> BoltKey.OK
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BACK -> BoltKey.BACK
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> BoltKey.MENU
            else -> return false
        }
        if (event.action == KeyEvent.ACTION_UP || event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            send(event.deviceId,key,event.action == KeyEvent.ACTION_DOWN)
        }
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK)) return super.onGenericMotionEvent(event)
        fun axis(hat: Int, stick: Int): Int {
            val value = event.getAxisValue(hat).takeIf { abs(it) > .5f } ?: event.getAxisValue(stick)
            return if (value < -.5f) -1 else if (value > .5f) 1 else 0
        }
        val id = event.deviceId
        val old = axes[id] ?: (0 to 0)
        val now = axis(MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_X) to
            axis(MotionEvent.AXIS_HAT_Y, MotionEvent.AXIS_Y)
        fun change(a: Int,b: Int,negative: BoltKey,positive: BoltKey) {
            if (a == b) return
            if (a != 0) send(id,if (a < 0) negative else positive,false)
            if (b != 0) send(id,if (b < 0) negative else positive,true)
        }
        axes[id] = now
        change(old.first,now.first,BoltKey.LEFT,BoltKey.RIGHT)
        change(old.second,now.second,BoltKey.UP,BoltKey.DOWN)
        return true
    }
}
