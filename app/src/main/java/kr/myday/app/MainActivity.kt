package kr.myday.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import kr.myday.app.core.design.MyDayTheme
import kr.myday.app.core.design.LocalReducedMotion
import kr.myday.app.core.design.Motion
import kr.myday.app.core.design.appColors
import kr.myday.app.core.design.motionDuration
import kr.myday.app.ui.AppViewModel
import kr.myday.app.ui.RootScreen
import kr.myday.app.ui.Tab
import kr.myday.app.ui.auth.AuthScreen
import kr.myday.app.ui.guardian.GuardianScreen
import kr.myday.app.ui.onboarding.OnboardingScreen
import kr.myday.app.core.util.InviteLink
import kr.myday.app.ui.scan.ScanScreen
import kr.myday.app.ui.settings.AllergenScreen
import kr.myday.app.ui.settings.DdayScreen
import kr.myday.app.ui.settings.LicenseScreen
import kr.myday.app.ui.settings.SchoolEditScreen
import kr.myday.app.ui.settings.PeriodTimesScreen
import kr.myday.app.ui.settings.SettingsScreen
import kr.myday.app.ui.settings.SubjectMetaScreen
import kr.myday.app.ui.splash.SplashScreen

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // 시스템 스플래시를 설치한 뒤 곧바로 놓아준다.
        // 런처 아이콘 확대가 끝나면 Compose 의 SplashScreen 이 이어받는다.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 위젯 딥링크 — myday://tab/today | timetable | meal
        val startTab = when (intent?.data?.lastPathSegment) {
            "timetable" -> Tab.TIMETABLE
            "meal" -> Tab.MEAL
            "todo" -> Tab.TODO
            "shared" -> Tab.SHARED
            // 안내는 할 일 탭 맨 위에 있다
            "routine", "notice" -> Tab.TODO
            else -> Tab.TODAY
        }

        // 초대 링크로 열렸다면 코드를 뽑아 넘긴다
        val invite = InviteLink.parse(intent?.data)

        setContent { App(startTab, invite) }
    }
}

@Composable
private fun App(startTab: Tab, invite: InviteLink.Parsed? = null) {
    val viewModel: AppViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showSettings by remember { mutableStateOf(false) }
    var showAuth by remember { mutableStateOf(false) }
    var showPeriodTimes by remember { mutableStateOf(false) }
    var showSubjectMeta by remember { mutableStateOf(false) }
    var showDday by remember { mutableStateOf(false) }
    var showScan by remember { mutableStateOf(false) }
    // 링크로 들어온 초대 코드. 로그인 후에 처리해야 해서 들고 있는다.
    var pendingInvite by remember { mutableStateOf(invite) }
    var showSchool by remember { mutableStateOf(false) }
    var showAllergens by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var splashDone by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // google-services.json 이 생성해 주는 문자열. 없으면 자리표시자로 떨어진다.
    val webClientId = remember(context) {
        val id = context.resources.getIdentifier(
            "default_web_client_id", "string", context.packageName,
        )
        if (id != 0) context.getString(id)
        else context.getString(R.string.default_web_client_id_placeholder)
    }

    // Android 16 은 예측형 뒤로가기가 기본. 화면별로 명시적으로 받아준다.
    BackHandler(
        enabled = showSettings || showAuth || showPeriodTimes || showSubjectMeta || showDday || showScan ||
            showSchool || showAllergens || showLicenses
    ) {
        when {
            showLicenses -> showLicenses = false
            showAllergens -> showAllergens = false
            showSchool -> showSchool = false
            showScan -> showScan = false
            showDday -> showDday = false
            showSubjectMeta -> showSubjectMeta = false
            showPeriodTimes -> showPeriodTimes = false
            showAuth -> showAuth = false
            else -> showSettings = false
        }
    }

    @Composable
    fun RouteContent(route: Route) {
        when (route) {
            Route.Splash -> SplashScreen(onFinished = { splashDone = true })
            Route.Loading -> Unit
            Route.Onboarding -> OnboardingScreen(onDone = { })
            Route.Scan -> ScanScreen(onBack = { showScan = false })
            Route.School -> SchoolEditScreen(onBack = { showSchool = false })
            Route.Allergens -> AllergenScreen(onBack = { showAllergens = false })
            Route.Licenses -> LicenseScreen(onBack = { showLicenses = false })
            Route.Dday -> DdayScreen(onBack = { showDday = false })
            Route.SubjectMeta -> SubjectMetaScreen(onBack = { showSubjectMeta = false })
            Route.PeriodTimes -> PeriodTimesScreen(onBack = { showPeriodTimes = false })
            Route.Auth -> AuthScreen(
                webClientId = webClientId,
                onBack = { showAuth = false },
                onDone = { showAuth = false },
            )
            Route.Settings -> SettingsScreen(
                onBack = { showSettings = false },
                onSignIn = { showSettings = false; showAuth = true },
                onOpenPeriodTimes = { showPeriodTimes = true },
                onOpenSubjectMeta = { showSubjectMeta = true },
                onOpenDday = { showDday = true },
                onOpenSchool = { showSchool = true },
                onOpenAllergens = { showAllergens = true },
                onOpenLicenses = { showLicenses = true },
            )
            Route.Guardian -> GuardianScreen(
                onSignIn = { showAuth = true },
                onOpenSettings = { showSettings = true },
            )
            Route.Home -> RootScreen(
                initialTab = when (pendingInvite) {
                    is InviteLink.Parsed.Room -> Tab.SHARED
                    else -> startTab
                },
                pendingRoomCode = (pendingInvite as? InviteLink.Parsed.Room)?.code,
                pendingGuardianCode = (pendingInvite as? InviteLink.Parsed.Guardian)?.code,
                onInviteConsumed = { pendingInvite = null },
                onOpenSettings = { showSettings = true },
                onOpenDday = { showDday = true },
                onOpenScan = { showScan = true },
                onSignIn = { showAuth = true },
            )
        }
    }

    MyDayTheme(mode = state.themeMode) {
        val c = appColors()
        Box(
            Modifier
                .fillMaxSize()
                .background(c.bg)
        ) {
            // 어느 화면을 보여줄지 하나의 값으로 모은다.
            // 이래야 화면끼리 전환 애니메이션을 걸 수 있다.
            val route = when {
                !splashDone -> Route.Splash
                state.loading -> Route.Loading
                !state.onboarded -> Route.Onboarding
                showLicenses -> Route.Licenses
                showAllergens -> Route.Allergens
                showSchool -> Route.School
                showScan -> Route.Scan
                showDday -> Route.Dday
                showSubjectMeta -> Route.SubjectMeta
                showPeriodTimes -> Route.PeriodTimes
                showAuth -> Route.Auth
                showSettings -> Route.Settings
                state.isGuardian -> Route.Guardian
                else -> Route.Home
            }

            val duration = motionDuration(Motion.SCREEN_MS)
            val reduced = LocalReducedMotion.current

            AnimatedContent(
                targetState = route,
                transitionSpec = {
                    when {
                        reduced -> fadeIn(tween(0)) togetherWith fadeOut(tween(0))

                        // 시작 화면에서 본체로는 밀지 않고 겹쳐 넘긴다.
                        // 로고가 옆으로 빠지면 앱이 튕긴 것처럼 보인다.
                        initialState == Route.Splash ->
                            fadeIn(tween(duration)) togetherWith fadeOut(tween(duration))

                        else -> {
                            // 깊이가 커지면 앞으로, 작아지면 뒤로.
                            // 폭의 1/4 만 움직인다 — 전체 폭을 밀면 260ms 안에서 너무 빨라 보인다.
                            val dir = if (targetState.depth >= initialState.depth) 1 else -1
                            slideInHorizontally(tween(duration)) { it / 4 * dir } +
                                fadeIn(tween(duration)) togetherWith
                                slideOutHorizontally(tween(duration)) { -it / 4 * dir } +
                                fadeOut(tween(duration))
                        }
                    }
                },
                label = "route",
            ) { current -> RouteContent(current) }
        }
    }
}

/**
 * 최상위 화면 목록. depth 는 전환 방향을 정하는 데만 쓴다 —
 * 큰 값으로 가면 앞으로 밀고, 작은 값으로 오면 뒤로 밀린다.
 */
private enum class Route(val depth: Int) {
    Splash(0),
    Loading(0),
    Onboarding(1),
    Home(1),
    Guardian(1),
    Settings(2),
    Auth(3),
    PeriodTimes(3),
    SubjectMeta(3),
    Dday(3),
    Scan(3),
    School(3),
    Allergens(3),
    Licenses(3),
}
