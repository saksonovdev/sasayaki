package com.sasayaki.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.sasayaki.R
import com.sasayaki.domain.model.languageName

// Localize the original seed label without rewriting stored or exported profile names.
@Composable
fun profileLabel(name: String): String = if (name == "Default") stringResource(R.string.profile_default_label) else name

@Composable
fun languageLabel(code: String): String = languageName(code, LocalConfiguration.current.locales[0])
