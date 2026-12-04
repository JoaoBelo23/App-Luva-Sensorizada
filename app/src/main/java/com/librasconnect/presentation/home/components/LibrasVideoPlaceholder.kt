package com.librasconnect.presentation.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SignLanguage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.librasconnect.presentation.home.LibrasTestTags
import com.librasconnect.presentation.theme.LibrasColors

@Composable
fun LibrasVideoPlaceholder(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(190.dp)
            .testTag(LibrasTestTags.LIBRAS_VIDEO_PLACEHOLDER),
        shape = RoundedCornerShape(24.dp),
        color = LibrasColors.SoftSurface
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.SignLanguage,
                contentDescription = null,
                tint = LibrasColors.MutedIcon,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Vídeos em Libras",
                style = MaterialTheme.typography.bodyMedium,
                color = LibrasColors.SecondaryInk
            )
        }
    }
}
