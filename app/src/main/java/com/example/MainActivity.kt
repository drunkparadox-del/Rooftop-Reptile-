package com.example

import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.game.CroakRushHud
import com.example.game.CroakRushRenderer
import com.example.game.CyberLofiMusic
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.HudSnapshot
import com.example.game.MathUtil
import com.example.game.SoundEngine
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private lateinit var soundEngine: SoundEngine
    private lateinit var lofiMusic: CyberLofiMusic
    private lateinit var gameEngine: GameEngine
    private var glSurfaceView: GLSurfaceView? = null
    private var rightTriggerWasDown = false
    private var leftTriggerWasDown = false
    private var lastUpgradeNavDir = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        soundEngine = SoundEngine()
        lofiMusic = CyberLofiMusic()
        gameEngine = GameEngine(
            context = applicationContext,
            soundEngine = soundEngine,
            onHaptic = { strong -> triggerHaptic(strong) }
        )
        lofiMusic.muted = soundEngine.muted
        lofiMusic.start()

        setContent {
            MyApplicationTheme {
                var hudSnapshot by remember { mutableStateOf(gameEngine.snapshot) }

                // Smoothly mirror simulation snapshot to Compose UI (~30Hz) without GC overhead in GL thread
                LaunchedEffect(Unit) {
                    while (true) {
                        val latest = gameEngine.snapshot
                        if (latest != hudSnapshot) {
                            hudSnapshot = latest
                        }
                        lofiMusic.worldTheme = latest.worldTheme
                        lofiMusic.tempoScale = if (latest.phase == GamePhase.PLAYING) {
                            (1.0f + latest.fliesCaught * 0.032f).coerceAtMost(1.58f)
                        } else {
                            1.0f
                        }
                        delay(33L)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                preserveEGLContextOnPause = true
                                setRenderer(CroakRushRenderer(gameEngine))
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                glSurfaceView = this
                            }
                        }
                    )

                    CroakRushHud(
                        snapshot = hudSnapshot,
                        input = gameEngine.input,
                        onStart = { gameEngine.startNewRun() },
                        onPauseToggle = { gameEngine.togglePause() },
                        onMuteToggle = {
                            gameEngine.toggleMute()
                            lofiMusic.muted = gameEngine.soundEngine.muted
                        },
                        onPickUpgrade = { type -> gameEngine.applyUpgrade(type) },
                        onSelectWorld = { theme -> gameEngine.selectWorld(theme) },
                        onGearClick = { item -> gameEngine.buyOrEquipGear(item) },
                        onSelectReptile = { reptile -> gameEngine.selectReptile(reptile) },
                        onReturnToMenu = { gameEngine.returnToTitle() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        glSurfaceView?.onResume()
        lofiMusic.resume()
    }

    override fun onPause() {
        super.onPause()
        glSurfaceView?.onPause()
        lofiMusic.pause()
        gameEngine.input.clearAll()
        if (gameEngine.phase == GamePhase.PLAYING) {
            gameEngine.togglePause()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        lofiMusic.stopAndRelease()
        soundEngine.release()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun triggerHaptic(strong: Boolean) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ms = if (strong) 45L else 18L
                val amp = if (strong) 180 else 95
                vibrator.vibrate(VibrationEffect.createOneShot(ms, amp))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(if (strong) 40L else 16L)
            }
        } catch (_: Throwable) {
            // Safe no-op if haptic unavailable
        }
    }

    // ---- FULL HARDWARE GAMEPAD & KEYBOARD SUPPORT ----

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val src = event.source
        val isJoystick = (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD

        if (isJoystick && event.action == MotionEvent.ACTION_MOVE) {
            val lx = MathUtil.applyDeadzone(event.getAxisValue(MotionEvent.AXIS_X))
            val ly = MathUtil.applyDeadzone(event.getAxisValue(MotionEvent.AXIS_Y))
            val hatX = MathUtil.applyDeadzone(event.getAxisValue(MotionEvent.AXIS_HAT_X))
            val hatY = MathUtil.applyDeadzone(event.getAxisValue(MotionEvent.AXIS_HAT_Y))

            // Right analog stick (support both standard Z/RZ and RX/RY mappings across controllers)
            val rawRx = event.getAxisValue(MotionEvent.AXIS_Z)
            val rawRy = event.getAxisValue(MotionEvent.AXIS_RZ)
            val altRx = event.getAxisValue(MotionEvent.AXIS_RX)
            val altRy = event.getAxisValue(MotionEvent.AXIS_RY)
            val rx = MathUtil.applyDeadzone(if (kotlin.math.abs(rawRx) > 0.05f) rawRx else altRx)
            val ry = MathUtil.applyDeadzone(if (kotlin.math.abs(rawRy) > 0.05f) rawRy else altRy)

            // Triggers (RT/R2 or GAS for tongue grapple!)
            val rt = maxOf(
                event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
                event.getAxisValue(MotionEvent.AXIS_GAS)
            )
            val lt = maxOf(
                event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
                event.getAxisValue(MotionEvent.AXIS_BRAKE)
            )

            val moveX = if (kotlin.math.abs(hatX) > 0.1f) hatX else lx
            val moveY = if (kotlin.math.abs(hatY) > 0.1f) hatY else ly

            if (kotlin.math.abs(moveX) > 0.05f || kotlin.math.abs(moveY) > 0.05f ||
                kotlin.math.abs(rx) > 0.05f || kotlin.math.abs(ry) > 0.05f || rt > 0.4f || lt > 0.4f
            ) {
                gameEngine.input.usingController = true
            }

            if (gameEngine.phase == GamePhase.UPGRADE_CHOICE) {
                val navDir = when {
                    moveX < -0.55f -> -1
                    moveX > 0.55f -> 1
                    else -> 0
                }
                if (navDir != 0 && navDir != lastUpgradeNavDir) {
                    gameEngine.moveUpgradeSelection(navDir)
                }
                lastUpgradeNavDir = navDir
            } else {
                lastUpgradeNavDir = 0
            }

            gameEngine.input.padMoveX = moveX
            gameEngine.input.padMoveY = moveY
            gameEngine.input.padLookX = rx
            gameEngine.input.padLookY = ry

            val rtDown = rt > 0.45f
            if (rtDown && !rightTriggerWasDown) {
                gameEngine.input.padGrappleQueued = true
            }
            rightTriggerWasDown = rtDown

            val ltDown = lt > 0.45f
            if (ltDown && !leftTriggerWasDown) {
                gameEngine.input.padGrappleQueued = true
            }
            leftTriggerWasDown = ltDown
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val isUp = event.action == KeyEvent.ACTION_UP
        val isRepeat = event.repeatCount > 0

        if (isGamepadKey(code)) {
            gameEngine.input.usingController = true
        }

        // Global UI actions on fresh key press
        if (isDown && !isRepeat) {
            when (gameEngine.phase) {
                GamePhase.TITLE -> {
                    if (code == KeyEvent.KEYCODE_BUTTON_A || code == KeyEvent.KEYCODE_BUTTON_START ||
                        code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_SPACE
                    ) {
                        gameEngine.startNewRun()
                        return true
                    }
                }
                GamePhase.GAME_OVER -> {
                    if (code == KeyEvent.KEYCODE_BUTTON_A || code == KeyEvent.KEYCODE_BUTTON_START ||
                        code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_SPACE
                    ) {
                        gameEngine.startNewRun()
                        return true
                    }
                }
                GamePhase.UPGRADE_CHOICE -> {
                    when (code) {
                        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_A -> {
                            gameEngine.moveUpgradeSelection(-1)
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_D -> {
                            gameEngine.moveUpgradeSelection(1)
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> {
                            gameEngine.applyUpgradeByIndex(gameEngine.selectedUpgradeIndex)
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_1 -> {
                            gameEngine.applyUpgradeByIndex(0)
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_2 -> {
                            gameEngine.applyUpgradeByIndex(1)
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_3 -> {
                            gameEngine.applyUpgradeByIndex(2)
                            return true
                        }
                    }
                }
                GamePhase.PAUSED -> {
                    if (code == KeyEvent.KEYCODE_BUTTON_START || code == KeyEvent.KEYCODE_BUTTON_A ||
                        code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_ESCAPE || code == KeyEvent.KEYCODE_ENTER
                    ) {
                        gameEngine.togglePause()
                        return true
                    }
                }
                GamePhase.PLAYING -> {
                    if (code == KeyEvent.KEYCODE_BUTTON_START || code == KeyEvent.KEYCODE_ESCAPE || code == KeyEvent.KEYCODE_P) {
                        gameEngine.togglePause()
                        return true
                    }
                }
            }
        }

        // Gameplay controls (Controller + Keyboard)
        when (code) {
            // Jump (A / Button South / Space)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE -> {
                if (isDown && !isRepeat) {
                    gameEngine.input.padJumpQueued = true
                    gameEngine.input.padJumpHeld = true
                } else if (isUp) {
                    gameEngine.input.padJumpHeld = false
                }
                return true
            }
            // Grapple Tongue (X / Y / RB / LB / R2 / E / F / Shift)
            KeyEvent.KEYCODE_BUTTON_X,
            KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_R1,
            KeyEvent.KEYCODE_BUTTON_L1,
            KeyEvent.KEYCODE_BUTTON_R2,
            KeyEvent.KEYCODE_BUTTON_L2,
            KeyEvent.KEYCODE_E,
            KeyEvent.KEYCODE_F,
            KeyEvent.KEYCODE_SHIFT_LEFT -> {
                if (isDown && !isRepeat) {
                    gameEngine.input.padGrappleQueued = true
                }
                return true
            }
            // D-Pad & Keyboard movement
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> {
                gameEngine.input.keyW = isDown || (event.action == KeyEvent.ACTION_DOWN)
                if (isUp) gameEngine.input.keyW = false
                return true
            }
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> {
                gameEngine.input.keyS = isDown || (event.action == KeyEvent.ACTION_DOWN)
                if (isUp) gameEngine.input.keyS = false
                return true
            }
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> {
                gameEngine.input.keyA = isDown || (event.action == KeyEvent.ACTION_DOWN)
                if (isUp) gameEngine.input.keyA = false
                return true
            }
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                gameEngine.input.keyD = isDown || (event.action == KeyEvent.ACTION_DOWN)
                if (isUp) gameEngine.input.keyD = false
                return true
            }
            // Keyboard camera orbit (J / L or Q / R)
            KeyEvent.KEYCODE_J, KeyEvent.KEYCODE_Q -> {
                gameEngine.input.keyCamLeft = !isUp
                return true
            }
            KeyEvent.KEYCODE_L, KeyEvent.KEYCODE_R -> {
                gameEngine.input.keyCamRight = !isUp
                return true
            }
        }

        return super.dispatchKeyEvent(event)
    }

    private fun isGamepadKey(code: Int): Boolean = when (code) {
        KeyEvent.KEYCODE_BUTTON_A,
        KeyEvent.KEYCODE_BUTTON_B,
        KeyEvent.KEYCODE_BUTTON_X,
        KeyEvent.KEYCODE_BUTTON_Y,
        KeyEvent.KEYCODE_BUTTON_L1,
        KeyEvent.KEYCODE_BUTTON_R1,
        KeyEvent.KEYCODE_BUTTON_L2,
        KeyEvent.KEYCODE_BUTTON_R2,
        KeyEvent.KEYCODE_BUTTON_START,
        KeyEvent.KEYCODE_BUTTON_SELECT,
        KeyEvent.KEYCODE_BUTTON_THUMBL,
        KeyEvent.KEYCODE_BUTTON_THUMBR -> true
        else -> false
    }
}
