package com.example.courier

import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var glView: GLSurfaceView
    private lateinit var gs: GameState
    private lateinit var player: PlayerController
    private lateinit var orderSystem: OrderSystem
    private lateinit var saveManager: SaveManager
    private var toneGen: ToneGenerator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = lp
        }

        setImmersive()

        gs = GameState()
        player = PlayerController()
        saveManager = SaveManager(this)
        orderSystem = OrderSystem()

        gs.money = saveManager.loadMoney()
        gs.rating = saveManager.loadRating().let { if (it < 1f) 5f else it }
        gs.ordersDone = saveManager.loadOrdersDone()

        toneGen = try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 80)
        } catch (_: Throwable) {
            null
        }

        glView = GLSurfaceView(this)
        glView.setEGLContextClientVersion(3)
        glView.setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        glView.preserveEGLContextOnPause = true
        glView.setRenderer(GameRenderer(gs, player, orderSystem, saveManager))
        glView.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY

        val hudView = HudView(this, gs, player)
        val touchControls = TouchControls(this, player, gs)

        touchControls.onInteract = {
            gs.post { orderSystem.tryInteract(player, gs) }
        }
        touchControls.onAcceptOrder = { idx ->
            gs.post {
                orderSystem.acceptOrder(idx, gs)
                gs.showPhone = false
                playSound()
            }
        }
        touchControls.onToggleScooter = {
            gs.post {
                if (gs.isOnScooter) {
                    player.dismountScooter()
                    gs.isOnScooter = false
                } else {
                    player.mountScooter()
                    gs.isOnScooter = true
                }
            }
        }
        touchControls.onCloseResult = {
            gs.post {
                gs.showOrderComplete = false
                gs.lastResult = null
                saveManager.saveAll(gs.money, gs.rating, gs.ordersDone)
                playSound()
            }
        }

        val root = FrameLayout(this)
        val full = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        root.addView(glView, FrameLayout.LayoutParams(full))
        root.addView(hudView, FrameLayout.LayoutParams(full))
        root.addView(touchControls, FrameLayout.LayoutParams(full))
        setContentView(root)
    }

    private fun playSound() {
        try {
            toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP, 180)
        } catch (_: Throwable) {
        }
    }

    @Suppress("DEPRECATION")
    private fun setImmersive() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) setImmersive()
    }

    override fun onResume() {
        super.onResume()
        glView.onResume()
        setImmersive()
    }

    override fun onPause() {
        super.onPause()
        if (::saveManager.isInitialized && ::gs.isInitialized) {
            saveManager.saveAll(gs.money, gs.rating, gs.ordersDone)
        }
        if (::glView.isInitialized) {
            glView.onPause()
        }
    }

    override fun onDestroy() {
        try {
            toneGen?.release()
        } catch (_: Throwable) {
        }
        toneGen = null
        super.onDestroy()
    }
}
