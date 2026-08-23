package kr.myday.app.ui.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.data.neis.ALLERGENS
import kr.myday.app.ui.common.AppCheckbox

/**
 * 알레르기 표시.
 *
 * 고른 항목이 급식에 들어 있으면 그 메뉴에 표시가 붙는다.
 * **먹지 말라고 막지는 않는다** — 앱이 판단할 일이 아니고, NEIS 표기가
 * 틀릴 수도 있다. 눈에 띄게만 해주고 결정은 본인이 한다.
 */
@Composable
fun AllergenScreen(
    onBack: () -> Unit,
    viewModel: AllergenViewModel = hiltViewModel(),
) {
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val c = appColors()

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .padding(horizontal = Space.screen),
    ) {
        Spacer(Modifier.height(Space.x18))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "‹",
                style = AppType.screenTitle,
                color = c.ink,
                modifier = Modifier
                    .clip(Shapes.pill)
                    .clickable(onClick = onBack)
                    .padding(horizontal = Space.x7),
            )
            Spacer(Modifier.width(Space.x5))
            Text("내 알레르기", style = AppType.screenTitle, color = c.ink)
        }

        Spacer(Modifier.height(Space.x7))
        Text(
            "고른 재료가 급식에 들어 있으면 표시해 드려요. " +
                "학교 표기가 실제와 다를 수 있으니 참고용으로 봐주세요.",
            style = AppType.body,
            color = c.inkTertiary,
        )

        Spacer(Modifier.height(Space.x16))
        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Space.x3),
        ) {
            items(ALLERGENS.entries.toList(), key = { it.key }) { (code, name) ->
                val on = code in selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(Shapes.row)
                        .background(if (on) c.surface else c.bg)
                        .clickable { viewModel.toggle(code) }
                        .padding(horizontal = 14.dp, vertical = Space.x11),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppCheckbox(checked = on, onToggle = { viewModel.toggle(code) })
                    Spacer(Modifier.width(Space.x11))
                    Text(name, style = AppType.listTitle, color = c.ink)
                    Spacer(Modifier.weight(1f))
                    Text("$code", style = AppType.labelSmall, color = c.inkQuaternary)
                }
            }
        }
        Spacer(Modifier.height(Space.x22))
    }
}
