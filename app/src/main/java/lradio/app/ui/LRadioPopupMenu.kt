package lradio.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import lradio.app.R
import lradio.app.Screen
import androidx.compose.ui.res.colorResource
import androidx.compose.foundation.shape.RoundedCornerShape

@Composable
fun LRadioPopupMenu(
    expanded: Boolean,
    offset: IntOffset,
    current: Screen,
    username: String?,
    onNavigate: (Screen) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!expanded) return

    Popup(
        offset = offset,
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            clippingEnabled = false
        ),
        onDismissRequest = onDismiss
    ) {
        AnimatedVisibility(
            visible = true,
            enter = fadeIn() + slideInVertically { -it / 6 },
            exit = fadeOut() + slideOutVertically { -it / 6 }
        ) {
            // Container:
            // - fixed width 170dp
            // - rounding 1dp
            // - fully transparent background (100% transparency)
            Surface(
                modifier = Modifier.width(170.dp),
                color = Color.Transparent,
                shape = RoundedCornerShape(1.dp),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val mainItems = listOf(
                    Screen.Main, Screen.MixShows, Screen.TrackSearch, Screen.Top40,
                    Screen.Battle, Screen.Chat, Screen.GuestDj, Screen.Orders, Screen.About
                )

                @Composable
                fun MenuItem(title: String, selected: Boolean, onClick: () -> Unit) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp),
                        color = if (selected) colorResource(R.color.drawer_item_selected_bg).copy(alpha = 1f)
                        else colorResource(R.color.drawer_item_unselected_bg).copy(alpha = 1f),
                        contentColor = if (selected) colorResource(R.color.drawer_item_selected_text)
                        else colorResource(R.color.drawer_item_unselected_text),
                        shape = RoundedCornerShape(1.dp),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { onClick() }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = title,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                mainItems.forEachIndexed { idx, s ->
                    MenuItem(
                        title = s.title,
                        selected = current == s,
                        onClick = { onNavigate(s) }
                    )
                    if (idx != mainItems.lastIndex) Spacer(Modifier.height(3.dp))
                }

                Spacer(Modifier.height(6.dp))

                // Account item (icon + username / Sign In)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp),
                    color = colorResource(R.color.drawer_item_selected_bg).copy(alpha = 1f),
                    contentColor = colorResource(R.color.drawer_item_selected_text),
                    shape = RoundedCornerShape(1.dp),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onNavigate(Screen.Registration) }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = username ?: "Sign In",
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (username != null) {
                    Spacer(Modifier.height(3.dp))
                    MenuItem(
                        title = "My Playlists",
                        selected = current == Screen.MyPlaylist,
                        onClick = { onNavigate(Screen.MyPlaylist) }
                    )
                }
            }
            }
        }
    }
}
