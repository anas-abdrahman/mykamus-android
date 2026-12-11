package com.mynasmah.mykamus.ui.view.activity

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.addCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.doOnPreDraw
import com.mynasmah.mykamus.data.OfflinePack
import com.mynasmah.mykamus.ui.Motion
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

    /**
     * The home screen is the View one, or the Compose one of the redesign when the preview switch in Settings is on. The graph
     * is set here (not in the layout) because its start destination depends on that switch.
     */
    private fun chooseHomeScreen() {
        val host = supportFragmentManager.findFragmentById(R.id.nav_host_kamus) as NavHostFragment
        val controller = host.navController
        val graph = controller.navInflater.inflate(R.navigation.nav_kamus)
        val preview = PreferenceManager.getDefaultSharedPreferences(this).getBoolean(Constants.NEW_UI_ENABLED, false)
        graph.setStartDestination(if (preview) R.id.fragmentHomeCompose else R.id.fragmentMain)
        controller.setGraph(graph, null)
    }

    private var splashTicker: Runnable? = null

    /**
     * The branded intro, for a start from the launcher: the official logo (only faded and scaled), the title, and a soft wave,
     * for about half a second over a home screen that is already ready (touches go through it). The loading indicator shows
     * only while the dictionary is really being prepared (the first run), and the intro stays until it is. It is not shown
     * when the screen is recreated or opened by another screen, nor when the user switched animations off.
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
        val wave = findViewById<View>(R.id.splash_wave).apply { alpha = 0f }
        val logo = findViewById<View>(R.id.splash_logo_tile).apply { alpha = 0f; scaleX = 0.92f; scaleY = 0.92f }
        val title = findViewById<View>(R.id.splash_title).apply { alpha = 0f; translationY = 8f * density }
        val tagline = findViewById<View>(R.id.splash_tagline).apply { alpha = 0f; translationY = 8f * density }
        val progress = findViewById<View>(R.id.splash_progress)

        overlay.visibility = View.VISIBLE
        overlay.alpha = 1f

        // Everything counts from the first frame the intro is DRAWN, not from onCreate: on a cold start that frame can come
        // seconds later (the system splash is on screen until then).
        overlay.doOnPreDraw {

            wave.animate().alpha(1f).setDuration(Motion.MEDIUM).start()
            logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(60).setDuration(Motion.MEDIUM + 20)
                    .setInterpolator(DecelerateInterpolator()).start()
            title.animate().alpha(1f).translationY(0f).setStartDelay(200).setDuration(Motion.MEDIUM - 20).start()
            tagline.animate().alpha(1f).translationY(0f).setStartDelay(260).setDuration(Motion.MEDIUM - 20).start()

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
                        overlay.animate().alpha(0f).setStartDelay(0).setDuration(Motion.MEDIUM)
                                .withEndAction { overlay.visibility = View.GONE }
                                .start()
                    }
                }
            }

            splashTicker = ticker
            overlay.postDelayed(ticker, INTRO_MILLIS)
        }
    }

    override fun onDestroy() {
        // Nothing of the intro outlives the screen.
        findViewById<View>(R.id.splash_overlay)?.let { overlay ->
            splashTicker?.let { overlay.removeCallbacks(it) }
            overlay.animate().cancel()
        }
        splashTicker = null
        super.onDestroy()
    }

    /** Another screen asks something of the home screen through the intent (see FragmentHome.handleRequests). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        val host = supportFragmentManager.findFragmentById(R.id.nav_host_kamus) as? NavHostFragment
        (host?.childFragmentManager?.primaryNavigationFragment as? HomeRequests)?.handleRequests(intent)
    }

    fun confirmExit() {
        AlertDialog.Builder(this)
                .setTitle(R.string.exit_title)
                .setMessage(R.string.exit_message)
                .setNegativeButton(R.string.no, null)
                .setPositiveButton(R.string.yes) { _, _ -> finish() }
                .create()
                .show()
    }

    private companion object {
        /** How long the logo and the title stay before the intro fades out (they are in 260 ms). */
        const val INTRO_MILLIS = 560L

        /** The longest the intro waits for the dictionary to be prepared; after that the home screen shows what it has. */
        const val MAX_PREPARING_MILLIS = 8_000L
    }

}
