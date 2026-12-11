package com.mplay.music.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mplay.music.domain.model.SortOrder
import com.mplay.music.ui.theme.Accent

@Composable
fun SettingsScreen(
    lyricsSyncDefault: Boolean,
    fontSize: Float,
    lineSpacing: Float,
    autoScroll: Boolean,
    keepScreenOn: Boolean,
    sortOrder: SortOrder,
    onLyricsSyncDefault: (Boolean) -> Unit,
    onFontSize: (Float) -> Unit,
    onLineSpacing: (Float) -> Unit,
    onAutoScroll: (Boolean) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onSortOrder: (SortOrder) -> Unit,
    onRefreshLibrary: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Lyrics", color = Accent, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))

        SettingSwitch("Synchronized lyrics by default", lyricsSyncDefault, onLyricsSyncDefault)
        SettingSwitch("Auto-scroll lyrics", autoScroll, onAutoScroll)
        SettingSwitch("Keep screen on (fullscreen lyrics)", keepScreenOn, onKeepScreenOn)

        Text("Font size: ${fontSize.toInt()} sp", color = Color.White, modifier = Modifier.padding(top = 12.dp))
        Slider(
            value = fontSize,
            onValueChange = onFontSize,
            valueRange = 14f..36f,
            colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent)
        )

        Text("Line spacing: ${"%.1f".format(lineSpacing)}", color = Color.White)
        Slider(
            value = lineSpacing,
            onValueChange = onLineSpacing,
            valueRange = 1.0f..2.5f,
            colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent)
        )

        Spacer(Modifier.height(24.dp))
        Text("Library", color = Accent, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))

        Text("Sort order", color = Color.White)
        SortOrder.entries.forEach { order ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                RadioButton(
                    selected = sortOrder == order,
                    onClick = { onSortOrder(order) },
                    colors = RadioButtonDefaults.colors(selectedColor = Accent)
                )
                Text(order.name.lowercase().replaceFirstChar { it.uppercase() }, color = Color.White)
            }
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onRefreshLibrary,
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Refresh Library")
        }

        Spacer(Modifier.height(32.dp))
        Text("Mplay v1.0.0", color = Color.Gray, fontSize = 13.sp)
        Text("Offline music player", color = Color.Gray, fontSize = 12.sp)
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.White, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = Color.Black)
        )
    }
}
