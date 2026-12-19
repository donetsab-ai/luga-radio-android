package lradio.app.ui

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lradio.app.R
import java.time.Year

/**
 * Gap item for a `LazyColumn` page: place it right BEFORE the footer, as the last two items:
 *
 * ```
 * item { LazyFooterGap(listState) }
 * item { AppFooterBar() }
 * ```
 *
 * When the list is shorter than the screen, the gap takes the remaining height so the footer
 * still sits at the bottom of the page instead of hanging in the middle of the screen. On long
 * lists (not everything fits) the gap is 0 dp.
 */
@SuppressLint("FrequentlyChangedStateReadInComposition")
@Composable
fun LazyFooterGap(state: LazyListState) {
    val info = state.layoutInfo
    val visible = info.visibleItemsInfo
    val total = info.totalItemsCount
    val gapIndex = total - 2
    val gap = visible.firstOrNull { it.index == gapIndex }
    val footer = visible.firstOrNull { it.index == total - 1 }
    val before = visible.firstOrNull { it.index == gapIndex - 1 }
    // gap.offset / footer.size do not depend on the gap height itself, so the value is stable.
    val gapPx = if (gap != null && footer != null && before != null && visible.size == total) {
        val spacing = gap.offset - (before.offset + before.size)
        (info.viewportEndOffset - footer.size - spacing - gap.offset).coerceAtLeast(0)
    } else {
        0
    }
    Spacer(Modifier.height(with(LocalDensity.current) { gapPx.toDp() }))
}

/**
 * Универсальный нижний бар (footer) с Copyright.
 * Ставится ПОСЛЕДНИМ элементом прокручиваемого контента страницы: виден только когда
 * страница прокручена до самого конца, и при этом прилегает к нижнему краю экрана —
 * полоса фона заходит под системную навигационную панель, поэтому под футером ничего нет.
 */
@Composable
fun AppFooterBar(
    modifier: Modifier = Modifier
) {
    val year = remember { Year.now().value }

    // Внешний Box: 20 dp полосы + область системной навигации (заполняется той же картинкой),
    // чтобы при прокрутке в самый низ футер был финальным блоком без зазора под ним.
    Box(modifier = modifier.fillMaxWidth()) {
        Image(
            painter = painterResource(id = R.drawable.fonniz),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopStart
        )

        // Небольшой затемняющий слой, чтобы текст был читаемым на любом участке картинки.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color(0x66000000))
        )

        // Текстовая строка — в пределах 20 dp над навигационной панелью.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(20.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                modifier = Modifier.padding(start = 10.dp),
                text = "Copyright © 2005-$year",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
    }
}
