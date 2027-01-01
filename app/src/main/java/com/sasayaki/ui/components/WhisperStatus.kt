package com.sasayaki.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.sasayaki.R
import com.sasayaki.data.api.Health

@Composable
internal fun WhisperStatus(health: Health) {
    val label = when (health) {
        Health.CHECKING -> R.string.local_check
        Health.ONLINE -> R.string.local_ok
        Health.LOADING -> R.string.local_loading
        Health.OFFLINE -> R.string.local_down
    }
    Text(
        "●  " + stringResource(label),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.titleMedium,
        color = when (health) {
            Health.OFFLINE -> MaterialTheme.colorScheme.error
            Health.ONLINE -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.tertiary
        }
    )
}
