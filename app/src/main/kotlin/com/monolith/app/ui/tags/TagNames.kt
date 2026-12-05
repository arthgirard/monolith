package com.monolith.app.ui.tags

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.monolith.app.R
import com.monolith.app.domain.model.NfcTagLink

/** The name the user gave [link], or its default: "Tag" for the first, then "Tag 2", "Tag 3". */
@Composable
fun tagDisplayName(link: NfcTagLink): String = link.name
    ?: if (link.number <= 1) stringResource(R.string.tag_default_name) else stringResource(R.string.tag_default_name_n, link.number)
