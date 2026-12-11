package com.mynasmah.mykamus.ui.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.designsystem.Spacing
import com.mynasmah.mykamus.utils.LANGUAGE

@Composable
private fun Gallery() {
    var selected by remember { mutableStateOf(LANGUAGE.ARAB) }
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionHeader("Languages", actionLabel = "See all", onAction = {})
            LanguageChipRow(selected, { selected = it }, labelFor = { it.name.lowercase().replaceFirstChar(Char::titlecase) })
            KamusCard {
                Text("كتاب", style = MyKamusTheme.script.arabicHeadword, color = MaterialTheme.colorScheme.onSurface)
                Text("book · buku", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Composable
private fun GalleryLight() = MyKamusTheme(darkTheme = false) { Gallery() }

@Preview(name = "Dark", showBackground = true)
@Composable
private fun GalleryDark() = MyKamusTheme(darkTheme = true) { Gallery() }
