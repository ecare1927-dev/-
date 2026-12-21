package com.example.ui.client

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterEntity
import com.example.data.PortfolioItemEntity
import com.example.ui.SalonUiState
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MasterAvatar

@Composable
fun ClientMastersScreen(
    state: SalonUiState,
    onSpecialtySelected: (String) -> Unit,
    onOpenMasterDetail: (String) -> Unit,
    onBookMaster: (String) -> Unit,
    onPreviewPortfolio: (PortfolioItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val filteredMasters = remember(state.masters, state.masterSpecialtyFilter) {
        if (state.masterSpecialtyFilter == "ALL") state.masters
        else state.masters.filter { it.specialty == state.masterSpecialtyFilter }
    }
    val filteredPortfolio = remember(state.portfolioItems, state.masterSpecialtyFilter) {
        if (state.masterSpecialtyFilter == "ALL") state.portfolioItems
        else state.portfolioItems.filter { it.category == state.masterSpecialtyFilter }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Мастера и работы",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Выберите специалиста и посмотрите примеры работ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            CategoryFilterRow(
                selectedCategory = state.masterSpecialtyFilter,
                onCategorySelected = onSpecialtySelected
            )
        }

        items(filteredMasters, key = { it.id }) { master ->
            val workCount = state.portfolioItems.count { it.masterId == master.id }
            MasterDirectoryCard(
                master = master,
                workCount = workCount,
                onOpenProfile = { onOpenMasterDetail(master.id) },
                onBookClick = { onBookMaster(master.id) }
            )
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Галерея работ",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (filteredPortfolio.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Работы пока не добавлены",
                    subtitle = "В этом направлении пока нет фотографий."
                )
            }
        } else {
            val rows = filteredPortfolio.chunked(2)
            items(rows) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowItems.forEach { item ->
                        val master = state.masters.find { it.id == item.masterId }
                        PortfolioShowcaseCard(
                            item = item,
                            masterName = master?.name?.substringBefore(' ') ?: "Мастер",
                            onClick = { onPreviewPortfolio(item) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MasterDirectoryCard(
    master: MasterEntity,
    workCount: Int,
    onOpenProfile: () -> Unit,
    onBookClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("master_card_${master.id}")
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onOpenProfile),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MasterAvatar(
                    initials = master.initials,
                    accentHex = master.accentColorHex,
                    size = 60.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = master.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${master.roleTitle} • стаж ${master.experienceYears} лет",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "В портфолио: $workCount работ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = master.bio,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenProfile,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("master_profile_btn_${master.id}")
                ) {
                    Text(text = "Примеры работ", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onBookClick,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("master_book_btn_${master.id}")
                ) {
                    Text(text = "Записаться")
                }
            }
        }
    }
}
