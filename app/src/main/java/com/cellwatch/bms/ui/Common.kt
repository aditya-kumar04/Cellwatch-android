package com.cellwatch.bms.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cellwatch.bms.ui.theme.Amber
import com.cellwatch.bms.ui.theme.BgPanel
import com.cellwatch.bms.ui.theme.Border
import com.cellwatch.bms.ui.theme.Copper
import com.cellwatch.bms.ui.theme.Red
import com.cellwatch.bms.ui.theme.TextDim
import com.cellwatch.bms.ui.theme.TextFaint
import com.cellwatch.bms.ui.theme.TextPrimary

@Composable
fun PanelCard(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(BgPanel, RoundedCornerShape(12.dp))
            .border(1.dp, Border, RoundedCornerShape(12.dp))
            .padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title.uppercase(),
                color = Copper,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                letterSpacing = 1.2.sp
            )
            if (trailing != null) {
                Text(trailing, color = TextFaint, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
        }
        Column(Modifier.padding(top = 10.dp)) { content() }
    }
}

@Composable
fun MetricTile(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, color = TextDim, fontSize = 11.sp, letterSpacing = 0.6.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                color = TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                " $unit",
                color = TextDim,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}

@Composable
fun StatusChip(label: String, on: Boolean, warn: Boolean = false) {
    val color = when {
        warn -> Red
        on -> com.cellwatch.bms.ui.theme.Green
        else -> TextFaint
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label: ", color = TextDim, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text(if (on) "ON" else "OFF", color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CollapsibleSection(
    title: String,
    modifier: Modifier = Modifier,
    startExpanded: Boolean = false,
    content: @Composable () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(startExpanded) }
    Column(
        modifier
            .fillMaxWidth()
            .background(BgPanel, RoundedCornerShape(12.dp))
            .border(1.dp, Border, RoundedCornerShape(12.dp))
            .clickable { expanded = !expanded }
            .padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Icon(
                if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = TextDim,
                modifier = Modifier.size(20.dp)
            )
        }
        AnimatedVisibility(visible = expanded, enter = expandVertically(), exit = shrinkVertically()) {
            Column(Modifier.padding(top = 12.dp)) { content() }
        }
    }
}

@Composable
fun ToggleCard(
    title: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onToggle: (Boolean) -> Unit
) {
    Column(
        modifier
            .background(if (enabled) BgPanel else BgPanel.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .border(1.dp, Border, RoundedCornerShape(12.dp))
            .padding(16.dp)
    ) {
        Text(
            title,
            color = if (enabled) TextPrimary else TextFaint,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (checked) "ON" else "OFF",
                color = if (checked && enabled) Amber else TextFaint,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Switch(
                checked = checked,
                onCheckedChange = if (enabled) onToggle else null,
                enabled = enabled,
                colors = SwitchDefaults.colors(checkedTrackColor = Copper)
            )
        }
    }
}
