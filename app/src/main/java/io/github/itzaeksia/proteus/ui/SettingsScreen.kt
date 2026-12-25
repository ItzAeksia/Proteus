package io.github.itzaeksia.proteus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itzaeksia.proteus.BuildConfig
import io.github.itzaeksia.proteus.data.ReadingFont
import io.github.itzaeksia.proteus.data.Settings
import io.github.itzaeksia.proteus.theme.Fonts
import io.github.itzaeksia.proteus.theme.LocalShades
import io.github.itzaeksia.proteus.theme.Palette
import io.github.itzaeksia.proteus.theme.Shades
import kotlin.math.roundToInt

const val SOURCE_CODE = "https://github.com/ItzAeksia/Proteus"

@Composable
fun SettingsScreen(settings: Settings, onBack: () -> Unit, onLook: () -> Unit, onLink: (String) -> Unit) {
    val shades = LocalShades.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Settings", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val themes = if (settings.followPhone) "${settings.night.label} and ${settings.day.label}" else settings.single.label
            SettingRow("Look", "$themes, ${if (settings.font == ReadingFont.PHONE) "phone font" else settings.font.label}", onClick = onLook)

            SectionTitle("About", Modifier.padding(top = 14.dp))
            Card {
                Text("Proteus Lite ${BuildConfig.VERSION_NAME}", color = shades.text, style = MaterialTheme.typography.titleMedium)
                Text(
                    "Made by ItzAeksia. Free and open source under the GPL, version 3 or later. No ads, no accounts, and no permission to use the internet, so your videos stay on this phone.",
                    Modifier.padding(top = 6.dp), color = shades.muted, style = MaterialTheme.typography.bodyMedium,
                )
                Box(Modifier.padding(top = 4.dp).clip(TileShape).clickable { onLink(SOURCE_CODE) }.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                    Text("Source code", color = shades.link, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SettingRow(title: String, about: String, onClick: () -> Unit) {
    val shades = LocalShades.current
    Row(
        Modifier.fillMaxWidth().clip(CardShape).background(shades.surface).clickable(role = Role.Button, onClick = onClick).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = shades.text, style = MaterialTheme.typography.titleMedium)
            Text(about, color = shades.muted, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        GlyphIcon(Glyph.CHEVRON, shades.muted, size = 20.dp)
    }
}

/** Themes, fonts and text size, laid out as they are in Ogma. */
@Composable
fun LookScreen(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val shades = LocalShades.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Look", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SwitchRow("Match my phone", "One theme for dark mode, another for light mode", settings.followPhone) { on -> onChange { it.copy(followPhone = on) } }
            if (settings.followPhone) {
                Samples("When your phone is dark", Palette.darkOnes, settings.night) { picked -> onChange { it.copy(night = picked) } }
                Samples("When your phone is light", Palette.lightOnes, settings.day) { picked -> onChange { it.copy(day = picked) } }
            } else {
                Samples("Dark", Palette.darkOnes, settings.single) { picked -> onChange { it.copy(single = picked) } }
                Samples("Light", Palette.lightOnes, settings.single) { picked -> onChange { it.copy(single = picked) } }
            }

            SectionTitle("Font", Modifier.padding(top = 10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (font in ReadingFont.entries) {
                    val on = font == settings.font
                    Row(
                        Modifier.fillMaxWidth().clip(TileShape).background(shades.surface)
                            .border(if (on) 2.dp else 1.dp, if (on) shades.main else shades.line, TileShape)
                            .selectable(on, role = Role.RadioButton) { onChange { it.copy(font = font) } }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(font.label, Modifier.weight(1f), color = shades.text, style = MaterialTheme.typography.bodyLarge.copy(fontFamily = Fonts.of(font)))
                        if (on) GlyphIcon(Glyph.CHECK, shades.main, size = 20.dp)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Text size", Modifier.weight(1f), color = shades.text, style = MaterialTheme.typography.bodyLarge)
                Text("${(settings.textScale * 100).roundToInt()}%", color = shades.muted, style = MaterialTheme.typography.bodyLarge)
            }
            // Applied when the finger lifts, so the slider doesn't move about under it.
            var size by remember(settings.textScale) { mutableStateOf(settings.textScale) }
            Slider(
                value = size,
                onValueChange = { size = it },
                modifier = Modifier.semantics { contentDescription = "Text size" },
                valueRange = 0.8f..1.6f,
                steps = 7,
                onValueChangeFinished = { onChange { it.copy(textScale = (size * 10).roundToInt() / 10f) } },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Samples(title: String, palettes: List<Palette>, chosen: Palette, onPick: (Palette) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = LocalShades.current.text, style = MaterialTheme.typography.titleMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            maxItemsInEachRow = 4,
        ) {
            for (palette in palettes) Sample(palette, palette == chosen, Modifier.weight(1f)) { onPick(palette) }
        }
    }
}

/** A tiny home screen in the theme's own colours. */
@Composable
private fun Sample(palette: Palette, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val own = remember(palette) { Shades(palette) }
    val shades = LocalShades.current
    Column(
        modifier.clip(TileShape).background(own.bg)
            .border(if (on) 3.dp else 1.dp, if (on) shades.main else shades.line, TileShape)
            .selectable(on, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "${palette.label}. ${palette.feel}" }
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(24.dp).clip(CircleShape).background(own.shadedGradient))
        for (colour in listOf(own.main, own.link, own.pop)) {
            Row(Modifier.fillMaxWidth().clip(CircleShape).background(own.surface).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(colour))
                Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(own.raised))
            }
        }
        Text(palette.label, color = own.text, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = (-0.2).sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
