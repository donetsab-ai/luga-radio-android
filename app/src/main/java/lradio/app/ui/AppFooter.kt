package lradio.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lradio.app.R
import java.time.Year

/**
 * Универсальный нижний бар (footer) с Copyright.
 * Подключается одной строкой (например, как Scaffold.bottomBar) и используется на всех экранах одинаково.
 */
@Composable
fun AppFooterBar(
    modifier: Modifier = Modifier
) {
    val year = remember { Year.now().value }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(20.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Image(
            painter = painterResource(id = R.drawable.fonniz),
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopStart
        )

        // Небольшой затемняющий слой, чтобы текст был читаемым на любом участке картинки.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .background(Color(0x66000000))
        )

        Text(
            modifier = Modifier.padding(start = 10.dp),
            text = "Copyright © 2005-$year",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}
