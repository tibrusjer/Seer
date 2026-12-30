package com.limadd.seerr.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DarkSurfaceVariant
import com.limadd.seerr.ui.theme.DeclineButtonRed
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark

enum class SeerrTab(val key: NavKey, val label: String, val icon: ImageVector) {
    DISCOVER(DiscoverKey, "Discover", Icons.Rounded.Explore),
    MOVIES(MoviesKey, "Movies", Icons.Rounded.Movie),
    TV(TvKey, "TV", Icons.Rounded.Tv),
    REQUESTS(RequestsListKey, "Requests", Icons.Rounded.Inbox),
    SETTINGS(ServerConfigKey, "Settings", Icons.Rounded.Settings)
}

private val BarHeight = 68.dp
private val BarBottomMargin = 8.dp

/** Space the bar takes up above the system navigation bar. */
val FloatingNavBarHeight = BarHeight + BarBottomMargin

/** Pill-shaped tab bar that floats above the content. */
@Composable
fun FloatingNavBar(
    selectedTab: SeerrTab,
    onTabClick: (SeerrTab) -> Unit,
    modifier: Modifier = Modifier,
    pendingRequests: Int = 0
) {
    Surface(
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, bottom = BarBottomMargin)
            .fillMaxWidth()
            .height(BarHeight),
        shape = RoundedCornerShape(26.dp),
        color = DarkSurface,
        border = BorderStroke(1.dp, DarkSurfaceVariant),
        shadowElevation = 12.dp
    ) {
        Row(modifier = Modifier.selectableGroup()) {
            SeerrTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val color = if (isSelected) PrimaryTeal else TextPrimaryDark
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onTabClick(tab) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                ) {
                    BadgedBox(
                        badge = {
                            if (tab == SeerrTab.REQUESTS && pendingRequests > 0) {
                                Badge(containerColor = DeclineButtonRed, contentColor = Color.White) {
                                    Text(
                                        text = if (pendingRequests > 99) "99+" else "$pendingRequests",
                                        modifier = Modifier.semantics {
                                            contentDescription = "$pendingRequests waiting for approval"
                                        }
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = tab.label,
                        color = color,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun FloatingNavBarPreview() {
    SeerrTheme {
        FloatingNavBar(selectedTab = SeerrTab.DISCOVER, onTabClick = {}, pendingRequests = 3)
    }
}
