package com.mecres.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mecres.core.designsystem.MecresTheme

data class CountryItem(val code: String, val name: String, val note: String?)

/** "Pick up to 3 countries" list, shared by onboarding and Settings. */
@Composable
fun CountryChecklist(
    intro: String,
    warning: String?,
    items: List<CountryItem>,
    picked: List<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MecresTheme.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(intro, style = MaterialTheme.typography.bodyMedium, color = c.sub)
        if (warning != null) {
            Text(
                warning,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = c.onAmber,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        items.forEach { item ->
            val on = item.code in picked
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(value = on, role = Role.Checkbox) { onToggle(item.code) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(24.dp).background(if (on) c.pri else c.card2, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center,
                ) { if (on) Icon(Icons.Filled.Check, null, tint = c.onPri, modifier = Modifier.size(16.dp)) }
                Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                if (item.note != null) Text(item.note, style = MaterialTheme.typography.labelSmall, color = c.sub)
            }
        }
    }
}
