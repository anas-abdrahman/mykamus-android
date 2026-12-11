package com.mynasmah.mykamus.ui.designsystem

import android.content.Context
import android.util.AttributeSet
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.AbstractComposeView

/**
 * Lets an XML or Fragment screen host Compose content during the migration:
 * `binding.root.addView(ComposeHost(context) { SomeComposable() })`. The theme follows the app's dark mode setting.
 * Delete this once the last screen is Compose.
 */
class ComposeHost @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    private val body: @Composable () -> Unit = {},
) : AbstractComposeView(context, attrs) {

    @Composable
    override fun Content() {
        MyKamusTheme { body() }
    }
}
