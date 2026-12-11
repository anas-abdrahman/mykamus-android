package com.mynasmah.mykamus.ui.designsystem.components

import androidx.activity.ComponentDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme

/** The "leave the app?" question, as a rounded card with the logo; [onConfirm] runs when the user chooses to leave. */
fun AppCompatActivity.showExitDialog(onConfirm: () -> Unit) {
    val dialog = ComponentDialog(this)
    dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
    WindowCompat.setDecorFitsSystemWindows(dialog.window!!, true)
    val view = ComposeView(this).apply {
        setContent {
            MyKamusTheme {
                ExitCard(onCancel = { dialog.dismiss() }, onConfirm = { dialog.dismiss(); onConfirm() })
            }
        }
    }
    dialog.setContentView(view)
    dialog.show()
}

@androidx.compose.runtime.Composable
private fun ExitCard(onCancel: () -> Unit, onConfirm: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 8.dp,
        modifier = Modifier.padding(horizontal = 24.dp),
    ) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painterResource(R.drawable.brand_logo),
                contentDescription = null,
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.exit_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.exit_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onCancel, Modifier.weight(1f).height(48.dp)) { Text(stringResource(R.string.no)) }
                Button(onConfirm, Modifier.weight(1f).height(48.dp)) { Text(stringResource(R.string.yes)) }
            }
        }
    }
}
