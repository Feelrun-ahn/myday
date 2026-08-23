package kr.myday.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.myday.app.core.design.AppType
import kr.myday.app.core.design.Shapes
import kr.myday.app.core.design.Space
import kr.myday.app.core.design.appColors
import kr.myday.app.R
import kr.myday.app.domain.model.School
import kr.myday.app.domain.model.UserRole
import kr.myday.app.ui.common.PrimaryButton
import kotlinx.coroutines.launch
import kr.myday.app.ui.common.ProgressIndicator
import kr.myday.app.ui.common.ScreenTransition
import kr.myday.app.ui.common.StaggeredItem
import kr.myday.app.ui.common.StepIndicator

@Composable
fun OnboardingScreen(
    onDone: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = appColors()
    val scope = rememberCoroutineScope()
    val introPager = rememberPagerState { 3 }

    LaunchedEffect(state.done) { if (state.done) onDone() }

    BackHandler(enabled = state.stage != OnboardingStage.INTRO || introPager.currentPage > 0) {
        if (state.stage == OnboardingStage.INTRO) {
            scope.launch { introPager.animateScrollToPage(introPager.currentPage - 1) }
        } else {
            viewModel.back()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .padding(horizontal = Space.screen),
    ) {
        // 워드마크와 진행 표시는 모든 단계에서 같은 자리에 있다.
        // 단계마다 위쪽이 달라지면 넘어갈 때 화면이 통째로 튄다.
        Spacer(Modifier.height(Space.x18))
        Image(
            painter = painterResource(
                if (c.isDark) R.drawable.wordmark_dark else R.drawable.wordmark_light
            ),
            contentDescription = "마이데이",
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(38.dp),
        )
        Spacer(Modifier.height(Space.x16))

        if (state.stage == OnboardingStage.INTRO) {
            StepIndicator(
                active = introPager.currentPage,
                count = 3,
                style = ProgressIndicator.Style.EXPAND,
            )
        } else {
            StepIndicator(
                active = when (state.stage) {
                    OnboardingStage.ROLE -> 0
                    OnboardingStage.SCHOOL -> 1
                    else -> 2
                },
                count = 3,
            )
        }
        Spacer(Modifier.height(Space.x18))

        ScreenTransition(
            targetState = state.stage,
            modifier = Modifier.weight(1f),
        ) { stage ->
            when (stage) {
                OnboardingStage.INTRO -> IntroPages(introPager)
                OnboardingStage.ROLE -> RoleStep(viewModel)
                OnboardingStage.CLASS -> ClassStep(state, viewModel)
                else -> SchoolStep(state, viewModel)
            }
        }

        Spacer(Modifier.height(Space.x13))
        Footer(state, viewModel, introPager, scope)
        Spacer(Modifier.height(Space.x22))
    }
}

/**
 * 아래쪽 버튼 영역.
 * 역할 선택 단계에는 버튼이 없다 — 카드를 누르는 순간 넘어가므로.
 */
@Composable
private fun Footer(
    state: OnboardingState,
    viewModel: OnboardingViewModel,
    introPager: androidx.compose.foundation.pager.PagerState,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    val c = appColors()

    when (state.stage) {
        OnboardingStage.INTRO -> {
            PrimaryButton(
                text = if (introPager.currentPage == 2) "시작하기" else "다음",
                enabled = true,
                onClick = {
                    if (introPager.currentPage == 2) viewModel.finishIntro()
                    else scope.launch { introPager.animateScrollToPage(introPager.currentPage + 1) }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            )
            Spacer(Modifier.height(Space.x11))
            Text(
                "건너뛰기",
                style = AppType.secondary,
                color = c.inkTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(Shapes.pill)
                    .clickable { viewModel.finishIntro() }
                    .padding(vertical = Space.x7),
            )
        }

        OnboardingStage.ROLE -> Spacer(Modifier.height(48.dp))

        OnboardingStage.SCHOOL -> PrimaryButton(
            text = "다음",
            enabled = state.canContinue,
            onClick = viewModel::goToClassStep,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        )

        OnboardingStage.CLASS -> {
            PrimaryButton(
                text = if (state.saving) "불러오는 중…" else "시작하기",
                enabled = state.canFinish && !state.saving,
                onClick = viewModel::finish,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            )
            Spacer(Modifier.height(Space.x11))
            Text(
                "나중에 설정에서 바꿀 수 있어요",
                style = AppType.secondary,
                color = c.inkTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 학생인지 보호자인지. 이 선택 하나로 이후 화면이 완전히 갈린다. */
@Composable
private fun RoleStep(viewModel: OnboardingViewModel, modifier: Modifier = Modifier.fillMaxSize()) {
    val c = appColors()
    Column(modifier) {
        Text("누가 쓰나요?", style = AppType.onboardingTitle, color = c.ink)
        Spacer(Modifier.height(Space.x7))
        Text("나중에 설정에서 바꿀 수 있어요", style = AppType.body, color = c.inkTertiary)
        Spacer(Modifier.height(Space.x22))

        RoleCard(
            title = "학생이에요",
            description = "시간표·급식·할 일을 봅니다. 학교를 고르면 바로 시작돼요.",
            onClick = { viewModel.selectRole(UserRole.STUDENT) },
        )
        Spacer(Modifier.height(Space.x9))
        RoleCard(
            title = "보호자예요",
            description = "자녀가 만든 코드를 입력하면 오늘 루틴과 준비물을 함께 볼 수 있어요.",
            onClick = { viewModel.selectRole(UserRole.GUARDIAN) },
        )
    }
}

@Composable
private fun RoleCard(title: String, description: String, onClick: () -> Unit) {
    val c = appColors()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.card)
            .background(c.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.signInTitle, color = c.ink)
            Spacer(Modifier.height(Space.x5))
            Text(description, style = AppType.secondary, color = c.inkTertiary)
        }
        Spacer(Modifier.width(Space.x11))
        Text("›", style = AppType.screenTitle, color = c.inkQuaternary)
    }
}

@Composable
private fun SchoolStep(
    state: OnboardingState,
    viewModel: OnboardingViewModel,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    val c = appColors()
    Column(modifier) {
        Text("학교를 찾아주세요", style = AppType.onboardingTitle, color = c.ink)
        Spacer(Modifier.height(Space.x7))
        Text("전국 초·중·고 검색 가능", style = AppType.body, color = c.inkTertiary)
        Spacer(Modifier.height(Space.x18))

        SearchField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            placeholder = "학교 이름",
        )
        Spacer(Modifier.height(Space.x13))

        when {
            state.error != null -> Text(state.error, style = AppType.secondary, color = c.inkTertiary)
            state.emptyResult -> Text(
                "검색 결과가 없어요. 학교 이름을 다시 확인해 주세요.",
                style = AppType.secondary,
                color = c.inkTertiary,
            )
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(Space.x3)) {
                itemsIndexed(
                    items = state.results,
                    key = { _, school -> school.officeCode + school.schoolCode },
                ) { index, school ->
                    // 검색 결과가 한꺼번에 튀어나오지 않게 순서대로 들여보낸다
                    StaggeredItem(index) {
                        SchoolRow(
                            school = school,
                            selected = state.selected?.schoolCode == school.schoolCode,
                            onClick = { viewModel.selectSchool(school) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
) {
    val c = appColors()
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(Shapes.input)
            .background(c.surfaceAlt)
            .then(if (focused) Modifier.border(1.5.dp, c.accent, Shapes.input) else Modifier)
            .padding(horizontal = 15.dp, vertical = Space.x13),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(placeholder, style = AppType.cardTitle, color = c.inkTertiary)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            interactionSource = interaction,
            textStyle = AppType.cardTitle.copy(color = c.ink),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SchoolRow(school: School, selected: Boolean, onClick: () -> Unit) {
    val c = appColors()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) c.surfaceAlt else c.bg)
            .clickable(onClick = onClick)
            .padding(Space.x13),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(school.name, style = AppType.cardTitle, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(school.address, style = AppType.caption, color = c.inkTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(Space.x9))
        if (selected) {
            Text("선택됨", style = AppType.captionBold, color = c.ink)
        } else {
            Text("›", style = AppType.cardTitle, color = c.inkQuaternary)
        }
    }
}

@Composable
private fun ClassStep(
    state: OnboardingState,
    viewModel: OnboardingViewModel,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    val c = appColors()
    Column(modifier) {
        Text("몇 학년 몇 반인가요?", style = AppType.onboardingTitle, color = c.ink)
        Spacer(Modifier.height(Space.x7))
        Text(state.selected?.name.orEmpty(), style = AppType.body, color = c.inkTertiary)
        Spacer(Modifier.height(Space.x18))

        Row(horizontalArrangement = Arrangement.spacedBy(Space.x7), modifier = Modifier.fillMaxWidth()) {
            (1..state.gradeCount).forEach { g ->
                val active = state.grade == g
                Box(
                    Modifier
                        .weight(1f)
                        .clip(Shapes.gradeChip)
                        .background(if (active) c.accent else c.surfaceAlt)
                        .clickable { viewModel.selectGrade(g) }
                        .padding(vertical = Space.x13),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${g}학년",
                        style = if (active) AppType.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        else AppType.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                        color = if (active) c.onAccent else c.inkSecondary,
                    )
                }
            }
        }

        Spacer(Modifier.height(Space.x18))
        Text("반", style = AppType.sectionHeader, color = c.inkQuaternary)
        Spacer(Modifier.height(Space.x9))

        // API 가 반 목록을 주지 않으므로 20까지 + "+" 칩 (README §4.2)
        val classes = (1..20).map { it.toString() } + "+"
        ClassGrid(
            items = classes,
            selected = state.classNum,
            onSelect = viewModel::selectClass,
        )
    }
}

@Composable
private fun ClassGrid(
    items: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    val c = appColors()
    Column(verticalArrangement = Arrangement.spacedBy(Space.x7)) {
        items.chunked(5).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(Space.x7),
                modifier = Modifier.fillMaxWidth(),
            ) {
                row.forEach { label ->
                    val active = selected == label
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(Shapes.classChip)
                            .background(if (active) c.accent else c.surfaceAlt)
                            .clickable { onSelect(label) }
                            .padding(vertical = Space.x11),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = AppType.secondaryMedium,
                            color = if (active) c.onAccent else c.inkSecondary,
                        )
                    }
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
