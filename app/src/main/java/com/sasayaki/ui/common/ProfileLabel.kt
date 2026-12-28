package com.sasayaki.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.sasayaki.R

// Localize the original seed label without rewriting stored or exported profile names.
@Composable
fun profileLabel(name: String): String = if (name == "Default") stringResource(R.string.profile_default_label) else name
