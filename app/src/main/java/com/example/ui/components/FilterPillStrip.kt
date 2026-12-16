package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CustomFeedEntity
import com.example.data.local.FolderGroupEntity
import com.example.data.model.FeedCategory
import com.example.ui.viewmodel.FeedFilterSelection

@Composable
fun FilterPillStrip(
    selectedFilter: FeedFilterSelection,
    folderGroups: List<FolderGroupEntity>,
    customFeeds: List<CustomFeedEntity> = emptyList(),
    hideExplore: Boolean,
    showShortsPill: Boolean = !hideExplore,
    onSelectFilter: (FeedFilterSelection) -> Unit,
    onOpenShorts: () -> Unit = {},
    onOpenCreateCustomFeed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val visibleCategories = if (hideExplore) {
        listOf(FeedCategory.SUBS)
    } else {
        listOf(
            FeedCategory.HOME,
            FeedCategory.GAMING,
            FeedCategory.MUSIC,
            FeedCategory.LIVE,
            FeedCategory.PODCASTS,
            FeedCategory.SUBS
        )
    }

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 4.dp, bottom = 10.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showShortsPill && !hideExplore) {
            item(key = "pill_shorts_entry") {
                FilterPillItem(
                    label = "Shorts",
                    selected = false,
                    leadingIcon = Icons.Rounded.Bolt,
                    accentTint = MaterialTheme.colorScheme.primary,
                    testTag = "filter_pill_shorts",
                    onClick = onOpenShorts
                )
            }
        }

        items(
            items = visibleCategories,
            key = { "cat_${it.name}" }
        ) { category ->
            val selection = FeedFilterSelection.Category(category)
            val isSelected = selectedFilter == selection
            val label = if (category == FeedCategory.HOME) "All" else category.label
            FilterPillItem(
                label = label,
                selected = isSelected,
                onClick = { onSelectFilter(selection) }
            )
        }

        items(
            items = customFeeds,
            key = { "cfeed_${it.feedId}" }
        ) { feed ->
            val selection = FeedFilterSelection.CustomFeed(
                feedId = feed.feedId,
                name = feed.name,
                keywords = feed.keywords,
                channelIdsCsv = feed.channelIdsCsv
            )
            val isSelected = selectedFilter is FeedFilterSelection.CustomFeed &&
                selectedFilter.feedId == feed.feedId
            FilterPillItem(
                label = feed.name,
                selected = isSelected,
                leadingIcon = Icons.Rounded.Tune,
                testTag = "filter_pill_custom_${feed.feedId}",
                onClick = { onSelectFilter(selection) }
            )
        }

        items(
            items = folderGroups,
            key = { "group_${it.groupId}" }
        ) { group ->
            val selection = FeedFilterSelection.FolderGroup(group.groupId, group.name)
            val isSelected = selectedFilter == selection
            FilterPillItem(
                label = group.name,
                selected = isSelected,
                onClick = { onSelectFilter(selection) }
            )
        }

        item(key = "pill_create_custom") {
            FilterPillItem(
                label = "Custom",
                selected = false,
                leadingIcon = Icons.Rounded.Add,
                testTag = "filter_pill_create_custom",
                onClick = onOpenCreateCustomFeed
            )
        }
    }
}

@Composable
private fun FilterPillItem(
    label: String,
    selected: Boolean,
    leadingIcon: ImageVector? = null,
    accentTint: Color? = null,
    testTag: String = "filter_pill_${label.lowercase()}",
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
        animationSpec = tween(180),
        label = "pill_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.outline else Color.Transparent,
        animationSpec = tween(180),
        label = "pill_border"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.03f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "pill_scale"
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bgColor,
        border = if (selected) BorderStroke(1.dp, borderColor) else null,
        modifier = Modifier
            .height(32.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (selected) 16.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = accentTint ?: if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
