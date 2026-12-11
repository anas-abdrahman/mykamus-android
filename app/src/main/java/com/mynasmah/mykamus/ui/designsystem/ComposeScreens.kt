package com.mynasmah.mykamus.ui.designsystem

import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.preference.PreferenceManager
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.loadAdaptiveBanner

/** Shows [content], in the app theme, as the whole screen of this activity. The header is light in the light theme, so the status bar icons follow the theme. */
fun AppCompatActivity.setComposeScreen(content: @Composable () -> Unit) {
    val compose = ComposeView(this).apply { setContent { MyKamusTheme { content() } } }
    setContentView(compose)
    limitContentWidth()
    WindowCompat.getInsetsController(window, compose).isAppearanceLightStatusBars =
        (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) != android.content.res.Configuration.UI_MODE_NIGHT_YES
}

/** The ad banner of a screen, in a Compose layout. */
@Composable
fun AdBanner(owner: AppCompatActivity, adUnitId: String, modifier: Modifier = Modifier.fillMaxWidth()) {
    AndroidView(
        factory = { ctx -> FrameLayout(ctx).also { it.loadAdaptiveBanner(owner, adUnitId) } },
        modifier = modifier,
    )
}
