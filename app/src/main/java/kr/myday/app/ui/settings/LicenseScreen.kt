package kr.myday.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors

private data class Dependency(val name: String, val license: String, val note: String)

/**
 * 오픈소스 라이선스.
 *
 * Play 심사 필수는 아니지만, 남의 코드를 쓰면서 이름을 안 밝히는 건 예의가 아니다.
 * 아파치 2.0 은 저작권 고지를 요구하기도 한다.
 */
private val DEPENDENCIES = listOf(
    Dependency("Jetpack Compose", "Apache 2.0", "Google"),
    Dependency("Kotlin / Coroutines", "Apache 2.0", "JetBrains"),
    Dependency("Room", "Apache 2.0", "Google"),
    Dependency("Hilt / Dagger", "Apache 2.0", "Google"),
    Dependency("OkHttp", "Apache 2.0", "Square"),
    Dependency("Glance", "Apache 2.0", "Google"),
    Dependency("Firebase Android SDK", "Apache 2.0", "Google"),
    Dependency("ML Kit Text Recognition", "Apache 2.0", "Google"),
    Dependency("WorkManager", "Apache 2.0", "Google"),
    Dependency("Pretendard", "SIL Open Font License 1.1", "길형진"),
)

@Composable
fun LicenseScreen(onBack: () -> Unit) {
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
            Text("오픈소스 라이선스", style = AppType.screenTitle, color = c.ink)
        }

        Spacer(Modifier.height(Space.x7))
        Text(
            "이 앱은 아래 오픈소스의 도움을 받아 만들어졌습니다.",
            style = AppType.body,
            color = c.inkTertiary,
        )

        Spacer(Modifier.height(Space.x16))
        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Space.x5),
        ) {
            items(DEPENDENCIES, key = { it.name }) { dep ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(Shapes.row)
                        .background(c.surface)
                        .padding(horizontal = 14.dp, vertical = Space.x11),
                ) {
                    Text(dep.name, style = AppType.listTitle, color = c.ink)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${dep.license} · ${dep.note}",
                        style = AppType.caption,
                        color = c.inkTertiary,
                    )
                }
            }

            item {
                Spacer(Modifier.height(Space.x11))
                Text(
                    "학교 정보는 교육부 나이스 교육정보 개방 포털의 공공데이터를 이용합니다.",
                    style = AppType.caption,
                    color = c.inkTertiary,
                )
            }
        }
        Spacer(Modifier.height(Space.x22))
    }
}
