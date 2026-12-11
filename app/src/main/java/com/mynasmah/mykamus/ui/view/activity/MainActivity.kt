package com.mynasmah.mykamus.ui.view.activity

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.doOnPreDraw
import com.mynasmah.mykamus.data.OfflinePack
import com.mynasmah.mykamus.ui.Motion
import com.mynasmah.mykamus.ui.designsystem.components.showExitDialog
import androidx.navigation.fragment.NavHostFragment
import com.mynasmah.mykamus.R
import androidx.preference.PreferenceManager
import com.mynasmah.mykamus.ui.view.home.HomeRequests
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.AdConsent
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.setupEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint


/**
 * Created by ANAS on 2017/02/05.
 */

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate(): swaps the launch theme for AppTheme once the first frame is ready.
        val systemSplash = installSplashScreen()
        // The system splash only hands over to the branded one below: it is gone at the first frame.
        systemSplash.setOnExitAnimationListener { it.remove() }

        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_main)
        limitContentWidth()
        chooseHomeScreen()

        showBrandSplash(savedInstanceState)

        AdConsent.gather(this, intent.getStringExtra(AdConsent.EXTRA_DEBUG))

        // Replaces onBackPressed(), which is not called when predictive back is on (target SDK 36).
        onBackPressedDispatcher.addCallback(this) { confirmExit() }
    }

    /** The home screen is the Compose one: the graph starts there. */
    private fun chooseHomeScreen() {
        val host = supportFragmentManager.findFragmentById(R.id.nav_host_kamus) as NavHostFragment
        host.navController.setGraph(R.navigation.nav_kamus, null)
    }

    private var splashTicker: Runnable? = null
    private val splashLoops = mutableListOf<android.animation.Animator>()

    /**
     * The branded intro, for a start from the launcher, over a home screen that is already ready (touches go through it):
     * the logo springs in on a soft glow with a few sparkles, the title rises, and the three languages appear one by one in
     * their own colours. When it ends, the logo flies up to where it lives in the new home screen (or simply shrinks away in
     * the old one) while the background melts into the home page. The loading indicator shows only while the dictionary is
     * really being prepared (the first run). Not shown when the screen is recreated or opened by another screen, nor when
     * the user switched animations off.
     */
    private fun showBrandSplash(savedInstanceState: Bundle?) {

        val overlay = findViewById<View>(R.id.splash_overlay)

        val startedFromLauncher = savedInstanceState == null &&
                intent?.action == Intent.ACTION_MAIN &&
                intent.hasCategory(Intent.CATEGORY_LAUNCHER)

        if (!startedFromLauncher || !Motion.enabled(this)) {
            overlay.visibility = View.GONE
            return
        }

        val density = resources.displayMetrics.density
        val bg = findViewById<View>(R.id.splash_bg)
        val wave = findViewById<View>(R.id.splash_wave).apply { alpha = 0f; translationY = 120f * density }
        val glow = findViewById<View>(R.id.splash_glow).apply { alpha = 0f; scaleX = 0.5f; scaleY = 0.5f }
        val logo = findViewById<View>(R.id.splash_logo_tile).apply { alpha = 0f; scaleX = 0.5f; scaleY = 0.5f; rotation = -8f }
        val title = findViewById<View>(R.id.splash_title).apply { alpha = 0f; translationY = 14f * density }
        val words = listOf(R.id.splash_word_ar, R.id.splash_word_ms, R.id.splash_word_en)
                .map { findViewById<View>(it).apply { alpha = 0f; translationY = 10f * density } }
        val sparks = listOf(R.id.splash_spark_1, R.id.splash_spark_2, R.id.splash_spark_3)
                .map { findViewById<View>(it).apply { alpha = 0f; scaleX = 0f; scaleY = 0f } }
        val progress = findViewById<View>(R.id.splash_progress)

        overlay.visibility = View.VISIBLE
        overlay.alpha = 1f
        com.mynasmah.mykamus.ui.home.SplashHandoff.hideLogo = true

        // Everything counts from the first frame the intro is DRAWN, not from onCreate: on a cold start that frame can come
        // seconds later (the system splash is on screen until then).
        overlay.doOnPreDraw {

            wave.animate().alpha(1f).translationY(0f).setDuration(700).setInterpolator(DecelerateInterpolator()).start()
            glow.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(100).setDuration(800)
                    .setInterpolator(DecelerateInterpolator()).start()
            logo.animate().alpha(1f).scaleX(1f).scaleY(1f).rotation(0f).setStartDelay(80).setDuration(700)
                    .setInterpolator(OvershootInterpolator(1.6f)).start()
            title.animate().alpha(1f).translationY(0f).setStartDelay(420).setDuration(420)
                    .setInterpolator(DecelerateInterpolator()).start()
            words.forEachIndexed { i, word ->
                word.animate().alpha(1f).translationY(0f).setStartDelay(640L + i * 130L).setDuration(380)
                        .setInterpolator(DecelerateInterpolator()).start()
            }
            sparks.forEachIndexed { i, spark ->
                spark.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(520L + i * 140L).setDuration(420)
                        .setInterpolator(OvershootInterpolator(2.2f)).start()
            }

            // Once in, the glow breathes and the sparkles twinkle until the intro ends.
            overlay.postDelayed({
                splashLoops += android.animation.ObjectAnimator.ofPropertyValuesHolder(
                        glow,
                        android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.1f),
                        android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.1f),
                ).apply {
                    duration = 1400; repeatCount = android.animation.ValueAnimator.INFINITE
                    repeatMode = android.animation.ValueAnimator.REVERSE; start()
                }
                sparks.forEachIndexed { i, spark ->
                    splashLoops += android.animation.ObjectAnimator.ofFloat(spark, View.ALPHA, 1f, 0.35f).apply {
                        duration = 700L + i * 160L; repeatCount = android.animation.ValueAnimator.INFINITE
                        repeatMode = android.animation.ValueAnimator.REVERSE; start()
                    }
                }
            }, 900)

            val started = SystemClock.uptimeMillis()

            val ticker = object : Runnable {
                override fun run() {

                    val waited = SystemClock.uptimeMillis() - started
                    val preparing = !OfflinePack.isInstalled(this@MainActivity) && waited < MAX_PREPARING_MILLIS

                    if (preparing) {
                        // Genuinely in progress: say so, and look again shortly.
                        if (progress.visibility != View.VISIBLE) {
                            progress.alpha = 0f
                            progress.visibility = View.VISIBLE
                            progress.animate().alpha(1f).setDuration(Motion.SHORT).start()
                        }
                        overlay.postDelayed(this, 200)
                    } else {
                        finishBrandSplash(overlay, bg, logo, listOf(wave, glow, title, progress) + words + sparks)
                    }
                }
            }

            splashTicker = ticker
            overlay.postDelayed(ticker, INTRO_MILLIS)
        }
    }

    /**
     * The way out: the big logo swoops along a curve to the exact place of the small logo in the home top bar (measured, not guessed),
     * tilting a little on the way, while everything else fades and the background melts away. It lands with a pop of the real logo.
     */
    private fun finishBrandSplash(overlay: View, bg: View, logo: View, others: List<View>) {

        splashLoops.forEach { it.cancel() }
        splashLoops.clear()

        val density = resources.displayMetrics.density
        val handoff = com.mynasmah.mykamus.ui.home.SplashHandoff
        val done = {
            handoff.hideLogo = false
            overlay.visibility = View.GONE
        }

        others.forEach { it.animate().cancel(); it.animate().alpha(0f).setStartDelay(0).setDuration(220).start() }

        val at = IntArray(2)
        logo.getLocationOnScreen(at)
        val origin = IntArray(2)
        overlay.getLocationOnScreen(origin)
        val statusBar = androidx.core.view.ViewCompat.getRootWindowInsets(overlay)
                ?.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars())?.top ?: 0

        // The real logo of the top bar, when the home screen has reported it; a close guess otherwise.
        val bounds = handoff.logoBounds
        val targetX = if (bounds != null) origin[0] + bounds.center.x else 68f * density
        val targetY = if (bounds != null) origin[1] + bounds.center.y else statusBar + 24f * density
        val targetSize = if (bounds != null) bounds.width else 24f * density

        val dx = targetX - (at[0] + logo.width / 2f)
        val dy = targetY - (at[1] + logo.height / 2f)
        val endScale = targetSize / logo.width

        bg.animate().alpha(0f).setStartDelay(160).setDuration(620).start()
        logo.animate().cancel()
        // Up first, then across: a quadratic curve whose control point is straight above the start.
        val startScale = logo.scaleX
        android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 760
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { a ->
                val t = a.animatedValue as Float
                val u = 1f - t
                logo.translationX = 2f * u * t * 0f + t * t * dx
                logo.translationY = 2f * u * t * dy + t * t * dy
                val s = startScale + (endScale - startScale) * t
                logo.scaleX = s
                logo.scaleY = s
                logo.rotation = -16f * kotlin.math.sin(Math.PI * t).toFloat()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    handoff.hideLogo = false
                    handoff.landings += 1
                    logo.animate().alpha(0f).setDuration(120).withEndAction(done).start()
                }
            })
            start()
        }
    }

    override fun onDestroy() {
        // Nothing of the intro outlives the screen.
        findViewById<View>(R.id.splash_overlay)?.let { overlay ->
            splashTicker?.let { overlay.removeCallbacks(it) }
            overlay.animate().cancel()
        }
        splashTicker = null
        splashLoops.forEach { it.cancel() }
        splashLoops.clear()
        super.onDestroy()
    }

    /** Another screen asks something of the home screen through the intent (see FragmentHome.handleRequests). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        val host = supportFragmentManager.findFragmentById(R.id.nav_host_kamus) as? NavHostFragment
        (host?.childFragmentManager?.primaryNavigationFragment as? HomeRequests)?.handleRequests(intent)
    }

    fun confirmExit() = showExitDialog { finish() }

    private companion object {
        /** How long the logo and the title stay before the intro fades out (they are in 260 ms). */
        const val INTRO_MILLIS = 1500L

        /** The longest the intro waits for the dictionary to be prepared; after that the home screen shows what it has. */
        const val MAX_PREPARING_MILLIS = 8_000L
    }

}
