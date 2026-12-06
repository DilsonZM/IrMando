package com.dilson.remoteir.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dilson.remoteir.data.preferences.AppSettings
import com.dilson.remoteir.ui.icons.SymbolCatalog
import com.dilson.remoteir.ui.icons.SymbolCategory
import com.dilson.remoteir.ui.icons.SymbolEntry
import com.dilson.remoteir.ui.icons.SymbolIcon
import com.dilson.remoteir.ui.theme.LocalDilColors

/**
 * Selector de iconos profesional con búsqueda en tiempo real, categorías,
 * favoritos y recientes. Funciona completamente offline.
 */
@Composable
fun IconPickerSheet(
    settings: AppSettings,
    currentIcon: String,
    onToggleFavorite: (String) -> Unit,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalDilColors.current
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(SymbolCategory.ALL) }

    val results = remember(query, category) {
        SymbolCatalog.search(context, query, category).take(600)
    }
    val favorites = remember(settings.favoriteIcons, query) {
        if (query.isBlank()) {
            settings.favoriteIcons.mapNotNull { name ->
                SymbolCatalog.codepointOf(context, name)?.let { SymbolEntry(name, it, SymbolCategory.ALL) }
            }
        } else {
            emptyList()
        }
    }
    val recents = remember(settings.recentIcons, query) {
        if (query.isBlank()) {
            settings.recentIcons.mapNotNull { name ->
                SymbolCatalog.codepointOf(context, name)?.let { SymbolEntry(name, it, SymbolCategory.ALL) }
            }
        } else {
            emptyList()
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .height(560.dp)
            .padding(horizontal = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Iconos",
                color = colors.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                "${SymbolCatalog.VERSION}",
                color = colors.textSecondary,
                fontSize = 9.sp,
                modifier = Modifier.weight(1.4f)
            )
            SheetButton("Cerrar", false, Modifier.width(90.dp), onDismiss)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Buscar (volumen, play, next…)", fontSize = 11.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SymbolCategory.entries) { item ->
                val active = item == category
                Box(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) colors.accent.copy(alpha = 0.18f) else colors.button)
                        .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(10.dp))
                        .clickable { category = item }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        item.label,
                        color = if (active) colors.accent else colors.textSecondary,
                        fontSize = 10.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        if (favorites.isNotEmpty()) {
            SectionLabel("Favoritos")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.height(46.dp)) {
                items(favorites) { entry -> IconTile(entry, currentIcon, colors.accent) { onPick(entry.name) } }
            }
            Spacer(Modifier.height(6.dp))
        }
        if (recents.isNotEmpty()) {
            SectionLabel("Recientes")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.height(46.dp)) {
                items(recents) { entry -> IconTile(entry, currentIcon, colors.accent) { onPick(entry.name) } }
            }
            Spacer(Modifier.height(6.dp))
        }

        SectionLabel("${results.size} iconos")
        LazyVerticalGrid(
            columns = GridCells.Adaptive(48.dp),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(results) { entry ->
                Box {
                    IconTile(entry, currentIcon, colors.accent) { onPick(entry.name) }
                    if (entry.name in settings.favoriteIcons) {
                        Text(
                            "★",
                            color = colors.accent,
                            fontSize = 8.sp,
                            modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Mantén pulsado un icono para marcarlo como favorito.",
            color = colors.textSecondary,
            fontSize = 9.sp
        )
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun SectionLabel(text: String) {
    val colors = LocalDilColors.current
    Text(
        text.uppercase(),
        color = colors.textSecondary,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

@Composable
private fun IconTile(
    entry: SymbolEntry,
    currentIcon: String,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalDilColors.current
    val selected = entry.name == currentIcon
    Box(
        Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.2f) else colors.button)
            .border(1.dp, if (selected) accent else colors.border.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        SymbolIcon(
            name = entry.name,
            color = if (selected) accent else colors.textPrimary,
            size = 20.sp,
            fallbackText = entry.name
        )
    }
}
