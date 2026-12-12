package com.izquierdojl.tolocharadio.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.izquierdojl.tolocharadio.R
import com.izquierdojl.tolocharadio.core.ui.components.MountainWall
import com.izquierdojl.tolocharadio.core.ui.theme.LocalTolochaColors
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaSpacing

/** Home pública (paridad con `/` web): marca, propuesta breve y acceso a explorar. */
@Composable
fun HomeScreen(onExplore: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(TolochaSpacing.xl)) {
        Image(
            painter = painterResource(R.drawable.sierra_emblem),
            contentDescription = null,
            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)),
        )
        Spacer(Modifier.height(TolochaSpacing.medium))
        Text("Radio libre, datos tuyos.", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(TolochaSpacing.small))
        Text(
            "Explora el catálogo, guarda favoritas y escucha sin interrupciones.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(TolochaSpacing.large))
        Button(onClick = onExplore) { Text("Explorar emisoras") }
        Spacer(Modifier.weight(1f))
        MountainWall(darkTheme = LocalTolochaColors.current.isDark)
    }
}
