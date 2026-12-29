package lradio.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import lradio.app.Screen
import androidx.compose.ui.graphics.Color
import coil.compose.AsyncImage

@Composable
fun LRadioOverlayMenu(
    expanded: Boolean,
    x: Dp,
    y: Dp,
    current: Screen,
    username: String?,
    avatarUrl: String?,
    onNavigate: (Screen) -> Unit,
    onDismiss: () -> Unit,
    isAdmin: Boolean = false,
    isResidentDj: Boolean = false,
    residentNewComments: Int = 0,
) {
    if (!expanded) return

    // Transparent overlay: catches outside taps WITHOUT dimming
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss)
    )

    AnimatedVisibility(
        visible = true,
        enter = fadeIn(animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.96f, animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing)) +
                slideInVertically { -it / 6 },
        exit = fadeOut(animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)) +
                scaleOut(targetScale = 0.96f, animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)) +
                slideOutVertically { -it / 6 }
    ) {
        // User request: reduce the gap between the anchor button and the dropdown by ~6px.
        // In Compose we use dp; treating 6px as 6dp is close and consistent across densities.
        val adjustedY = y

        Box(
            modifier = Modifier
                .padding(start = x, top = adjustedY)
                .width(170.dp)
        ) {
            val containerAlpha = 0.90f
            val containerShape = RoundedCornerShape(3.dp)

            // Container with a 1dp "border band" (background protrudes by 1dp)
            // plus a subtle blur layer to give a frosted/soft look under the menu.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // Soft blur layer (blur is best-effort; may no-op on older Android versions)
                    .blur(14.dp)
                    .background(
                        color = OverlayMenuContainerBorder,
                        shape = containerShape
                    )
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = OverlayMenuContainerBorder,
                        shape = containerShape
                    )
                    .padding(1.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = OverlayMenuContainerBackground.copy(alpha = containerAlpha),
                    shape = containerShape,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Column(modifier = Modifier.padding(0.dp)) {
                // User request:
                // - All menu items orange (98% opacity)
                // - Selected item mustard (98% opacity)
                // - Each item rounded 2dp
                val itemAlpha = 0.98f
                val itemShape = RoundedCornerShape(2.dp)

                val mainItems = listOf(
                    Screen.Main, Screen.MixShows, Screen.Podcast, Screen.Top40,
                    Screen.Chat, Screen.About
                )

                @Composable
                fun MenuItem(title: String, selected: Boolean, onClick: () -> Unit) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp),
                        color = (if (selected) OverlayMenuSelected else OverlayMenuUnselected).copy(alpha = itemAlpha),
                        contentColor = Color.White,
                        shape = itemShape,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable {
                                    onClick()
                                    onDismiss()
                                }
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
                    // Reduce spacing between items by 1dp
                    if (idx != mainItems.lastIndex) Spacer(Modifier.height(1.dp))
                }

                if (isAdmin) {
                    Spacer(Modifier.height(1.dp))
                    MenuItem(
                        title = "Admin",
                        selected = current == Screen.Admin,
                        onClick = { onNavigate(Screen.Admin) }
                    )
                }

                // Site: the resident bar pill "Resident DJ" (with the new comments counter).
                if (isResidentDj) {
                    Spacer(Modifier.height(1.dp))
                    MenuItem(
                        title = if (residentNewComments > 0) "Resident DJ ($residentNewComments)" else "Resident DJ",
                        selected = current == Screen.ResidentDj,
                        onClick = { onNavigate(Screen.ResidentDj) }
                    )
                }

                Spacer(Modifier.height(6.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp),
                    color = (if (current == Screen.Registration) OverlayMenuSelected else OverlayMenuUnselected).copy(alpha = itemAlpha),
                    contentColor = Color.White,
                    shape = itemShape,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable {
                                onNavigate(Screen.Registration)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (avatarUrl != null && username != null) {
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = username,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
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
                    Spacer(Modifier.height(1.dp))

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
}
