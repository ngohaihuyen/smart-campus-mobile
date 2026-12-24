package com.example.smart_campus.ui.theme.screen_user

import com.example.smart_campus.ui.LocalFacilityPhotos
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.smart_campus.data.local.SessionState
import com.example.smart_campus.model.Role
import com.example.smart_campus.model.User
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.network.address
import com.example.smart_campus.notifications.BookingLink
import com.example.smart_campus.notifications.clearBookingNotifications
import com.example.smart_campus.notifications.rememberBookingNotifications
import com.example.smart_campus.ui.CampusDialog
import com.example.smart_campus.ui.RefreshWhileVisible
import com.example.smart_campus.ui.RetryPanel
import com.example.smart_campus.ui.admin.AdminNavigation
import com.example.smart_campus.ui.theme.ScreenBgGray
import com.example.smart_campus.viewmodel.AvailabilityUiState
import com.example.smart_campus.viewmodel.BookingResult
import com.example.smart_campus.viewmodel.CampusViewModels
import com.example.smart_campus.viewmodel.DashboardViewModel
import com.example.smart_campus.viewmodel.FacilitiesViewModel
import com.example.smart_campus.viewmodel.FacilityDetailsViewModel
import com.example.smart_campus.viewmodel.FreeRoomsViewModel
import com.example.smart_campus.viewmodel.LoginUiState
import com.example.smart_campus.viewmodel.LoginViewModel
import com.example.smart_campus.viewmodel.MyBookingsViewModel
import com.example.smart_campus.viewmodel.RoomSearch
import kotlinx.coroutines.launch

// Định nghĩa danh sách đường dẫn (Routes) của ứng dụng
sealed class AppRoute(val route: String) {
    data object UserMain : AppRoute("user_main")

    // 4 tab bên trong giao diện User
    data object Home : AppRoute("tab_home")
    data object Facilities : AppRoute("tab_facilities")
    data object Bookings : AppRoute("tab_bookings")
    data object BookingHistory : AppRoute("user_booking_history")
    data object Profile : AppRoute("tab_profile")
    // tab màn chi tiết phòng
    data object FacilityDetails : AppRoute("facility_details/{id}?day={day}&start={start}") {
        fun path(id: String, search: RoomSearch?) = buildString {
            append("facility_details/$id")
            if (search != null) {
                append("?day=${search.epochDay}")
                search.startMinute?.let { append("&start=$it") }
            }
        }
    }
}

@Composable
internal fun AppNavGraph(link: BookingLink?, onLinkConsumed: () -> Unit) {
    val vm: LoginViewModel = viewModel(factory = CampusViewModels.login)
    val session by vm.session.collectAsStateWithLifecycle()
    val loginState by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(lifecycle, session) {
        if (session != SessionState.LoggedOut) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.watchExpiry() }
        }
    }

    LaunchedEffect(loginState) {
        val result = loginState as? LoginUiState.Success ?: return@LaunchedEffect
        Toast.makeText(context, "Welcome, " + result.fullName, Toast.LENGTH_SHORT).show()
        vm.onStateHandled()
    }

    LaunchedEffect(session, link) {
        val active = session as? SessionState.LoggedIn
        if (session == SessionState.LoggedOut || active?.user?.canBook == false) {
            clearBookingNotifications(context)
            onLinkConsumed()
        } else if (active != null && link != null && active.user.id != link.owner) {
            onLinkConsumed()
        }
    }

    // Removing the signed-in graph also drops its navigation history on logout or 401.
    when (val state = session) {
        SessionState.LoggedOut -> {
            val server by vm.serverUrl.collectAsStateWithLifecycle()
            // Drop any typed credentials and stale domain hints when the destination changes.
            key(server) {
                val domains by produceState(emptyList<String>(), vm, lifecycle) {
                    lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { value = vm.emailDomains() }
                }
                LoginScreen(
                    onLoginClick = vm::login,
                    allowedEmailDomains = domains,
                    isLoading = loginState is LoginUiState.Loading,
                    errorMessage = (loginState as? LoginUiState.Error)?.message,
                    onClearError = vm::onStateHandled,
                    serverAddress = server.address,
                    onConnect = vm::changeServer
                )
            }
        }
        SessionState.Checking -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        SessionState.CheckFailed -> Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            RetryPanel("Could not verify your session. Check Wi-Fi or log out to change servers.", vm::restore)
            TextButton(onClick = vm::logout) { Text("Log out") }
        }
        is SessionState.LoggedIn -> key(state.user.id, state.user.role) {
            val photos = remember { CampusViewModels.photoLoader() }
            CompositionLocalProvider(LocalFacilityPhotos provides photos) {
                if (state.user.role == Role.ADMIN) {
                    AdminNavigation(user = state.user, onLogout = vm::logout, owner = vm.signedInOwner)
                } else {
                    UserNavigation(
                        user = state.user,
                        onLogout = vm::logout,
                        linkedBooking = link?.takeIf { it.owner == state.user.id }?.id,
                        onLinkConsumed = onLinkConsumed
                    )
                }
            }
        }
    }
}

@Composable
private fun UserNavigation(
    user: User,
    onLogout: () -> Unit,
    linkedBooking: String?,
    onLinkConsumed: () -> Unit
) {
    val notifications = rememberBookingNotifications(user.id)
    val rootNavController = rememberNavController()
    var targetTabRoute by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(linkedBooking) {
        if (linkedBooking != null && rootNavController.currentDestination?.route == AppRoute.FacilityDetails.route) {
            rootNavController.popBackStack()
        }
    }

    NavHost(
        navController = rootNavController,
        startDestination = AppRoute.UserMain.route
    ) {
        composable(AppRoute.UserMain.route) {
            UserMainScreen(
                user = user,
                targetTabRoute = targetTabRoute,
                linkedBooking = linkedBooking,
                onLinkConsumed = onLinkConsumed,
                onBookingChanged = notifications::onBookingChanged,
                onTargetTabConsumed = { targetTabRoute = null },
                onLogout = onLogout,
                onOpenFacilityDetails = { facility, search ->
                    rootNavController.navigate(AppRoute.FacilityDetails.path(facility.id, search))
                }
            )
        }

        // 3. Màn hình Chi tiết phòng & Đặt lịch: FacilityDetailsViewModel -> BookingRepository (B01, B02)
        composable(
            route = AppRoute.FacilityDetails.route,
            arguments = listOf(
                navArgument("id") { type = NavType.StringType },
                navArgument("day") { type = NavType.StringType; nullable = true },
                navArgument("start") { type = NavType.StringType; nullable = true }
            )
        ) { entry ->
            val args = requireNotNull(entry.arguments)
            val search = args.getString("day")?.toLongOrNull()?.let { day ->
                RoomSearch(day, args.getString("start")?.toIntOrNull())
            }
            FacilityDetailsRoute(
                onBookingChanged = notifications::onBookingChanged,
                userName = user.fullName,
                facilityId = requireNotNull(args.getString("id")),
                search = search,
                onBackClick = { rootNavController.popBackStack() },
                onProfileClick = {
                    targetTabRoute = AppRoute.Profile.route
                    rootNavController.popBackStack()
                },
                onBooked = {
                    targetTabRoute = AppRoute.Bookings.route
                    rootNavController.popBackStack()
                }
            )
        }
    }
}

/** Màn chi tiết phòng nối với FacilityDetailsViewModel (mỗi phòng một ViewModel). */
@Composable
private fun FacilityDetailsRoute(
    onBookingChanged: (Booking) -> Unit,
    userName: String,
    facilityId: String,
    search: RoomSearch?,
    onBackClick: () -> Unit,
    onProfileClick: () -> Unit,
    onBooked: () -> Unit
) {
    val context = LocalContext.current
    val detailsViewModel: FacilityDetailsViewModel = viewModel(
        key = "facility_details_$facilityId",
        factory = CampusViewModels.facilityDetails(facilityId, onBookingChanged, search)
    )
    RefreshWhileVisible(detailsViewModel::refresh)
    val selectedDay by detailsViewModel.selectedDay.collectAsStateWithLifecycle()
    val availability by detailsViewModel.availability.collectAsStateWithLifecycle()
    val selection by detailsViewModel.selection.collectAsStateWithLifecycle()
    val isSubmitting by detailsViewModel.isSubmitting.collectAsStateWithLifecycle()
    val bookingResult by detailsViewModel.result.collectAsStateWithLifecycle()

    LaunchedEffect(bookingResult) {
        val result = bookingResult as? BookingResult.Success ?: return@LaunchedEffect
        Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
        detailsViewModel.onResultShown()
        onBooked()
    }
    (bookingResult as? BookingResult.Failure)?.let { failure ->
        CampusDialog(
            "Booking not confirmed", "OK", detailsViewModel::onResultShown,
            detailsViewModel::onResultShown, dismissLabel = null
        ) { Text(failure.message) }
    }

    val facility = detailsViewModel.facility.collectAsStateWithLifecycle().value
    if (facility == null) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val error = availability as? AvailabilityUiState.Error
            if (error == null) CircularProgressIndicator() else {
                RetryPanel(error.message, detailsViewModel::refresh)
            }
            TextButton(onClick = onBackClick) { Text("Back") }
        }
        return
    }
    FacilityDetailsScreen(
        facility = facility,
        userName = userName,
        dayOptions = detailsViewModel.days,
        selectedDay = selectedDay,
        availability = availability,
        selection = selection,
        isSubmitting = isSubmitting,
        onBackClick = onBackClick,
        onProfileClick = onProfileClick,
        onSelectDay = detailsViewModel::selectDay,
        onSelectStart = detailsViewModel::selectStart,
        onSelectEnd = detailsViewModel::selectEnd,
        onRetry = detailsViewModel::refresh,
        onConfirmBookingClick = { reason -> detailsViewModel.book(reason) }
    )
}

@Composable
private fun UserMainScreen(
    linkedBooking: String?,
    onLinkConsumed: () -> Unit,
    onBookingChanged: (Booking) -> Unit,
    user: User,
    targetTabRoute: String? = null,
    onTargetTabConsumed: () -> Unit = {},
    onLogout: () -> Unit,
    onOpenFacilityDetails: (UserFacilityUiModel, RoomSearch?) -> Unit
) {
    val tabNavController = rememberNavController()
    val feedback = remember { SnackbarHostState() }
    val myBookingsViewModel: MyBookingsViewModel = viewModel(
        key = "bookings_${user.id}",
        factory = CampusViewModels.myBookings(user.id, onBookingChanged)
    )
    val message by myBookingsViewModel.message.collectAsStateWithLifecycle()
    LaunchedEffect(message) {
        message?.let {
            feedback.showSnackbar(it)
            myBookingsViewModel.onMessageShown()
        }
    }

    val navBackStackEntry by tabNavController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Danh sách 4 route tương ứng với thứ tự 0, 1, 2, 3 trên UserBottomNavBar
    val tabRoutes = listOf(
        AppRoute.Home.route,
        AppRoute.Facilities.route,
        AppRoute.Bookings.route,
        AppRoute.Profile.route
    )
    var requestedFilter by remember { mutableStateOf<ReservationFilter?>(null) }
    val selectedRoute = if (currentRoute == AppRoute.BookingHistory.route) AppRoute.Bookings.route else currentRoute
    val selectedIndex = tabRoutes.indexOf(selectedRoute).coerceAtLeast(0)

    fun openBookingHistory() {
        tabNavController.navigate(AppRoute.BookingHistory.route) { launchSingleTop = true }
    }

    fun switchToTab(route: String) {
        if (tabNavController.currentDestination?.route == AppRoute.BookingHistory.route) {
            tabNavController.popBackStack()
        }
        if (tabNavController.currentDestination?.route == route) return
        tabNavController.navigate(route) {
            popUpTo(tabNavController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Tự động chuyển tab ngay khi nhận được yêu cầu từ màn hình ngoài
    LaunchedEffect(targetTabRoute, linkedBooking) {
        if (linkedBooking != null) {
            requestedFilter = ReservationFilter.ALL
            switchToTab(AppRoute.Bookings.route)
            onTargetTabConsumed()
        } else if (targetTabRoute != null) {
            if (targetTabRoute == AppRoute.Bookings.route) {
                requestedFilter = ReservationFilter.ALL
            }
            switchToTab(targetTabRoute)
            onTargetTabConsumed()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(feedback) },
        containerColor = ScreenBgGray,
        bottomBar = {
            UserBottomNavBar(
                selectedIndex = selectedIndex,
                onTabSelected = { index ->
                    val route = tabRoutes[index]
                    if (route == AppRoute.Bookings.route) requestedFilter = ReservationFilter.ALL
                    switchToTab(route)
                }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = tabNavController,
            startDestination = AppRoute.Home.route
        ) {
            // TAB 0: Home (User Dashboard)
            composable(AppRoute.Home.route) {
                val scope = rememberCoroutineScope()
                val dashboard: DashboardViewModel = viewModel(
                    key = "dashboard_${user.id}",
                    factory = CampusViewModels.dashboard(user.id)
                )
                val state by dashboard.uiState.collectAsStateWithLifecycle()
                LifecycleResumeEffect(dashboard) {
                    dashboard.refresh()
                    onPauseOrDispose { dashboard.pause() }
                }
                UserDashboardScreen(
                    userName = user.fullName,
                    state = state,
                    onRetry = dashboard::refresh,
                    bottomPadding = innerPadding.calculateBottomPadding(),
                    onProfileClick = { switchToTab(AppRoute.Profile.route) },
                    onBookFacilityClick = { switchToTab(AppRoute.Facilities.route) },
                    onViewAllBookingsClick = {
                        requestedFilter = ReservationFilter.UPCOMING
                        switchToTab(AppRoute.Bookings.route)
                    },
                    onBookingItemClick = { booking ->
                        val room = booking.facility
                        if (room != null) {
                            onOpenFacilityDetails(room, null)
                        } else {
                            scope.launch { feedback.showSnackbar("Room details unavailable. Refreshing…") }
                            dashboard.refresh()
                        }
                    }
                )
            }

            composable(AppRoute.Facilities.route) {
                // Danh sách phòng thật: ViewModel -> Repository -> GET /api/facilities
                val facilitiesViewModel: FacilitiesViewModel = viewModel(factory = CampusViewModels.facilities)
                val facilitiesState by facilitiesViewModel.uiState.collectAsStateWithLifecycle()
                // Lọc phòng còn trống theo ngày + giờ: B01 availability cho từng phòng
                val freeRoomsViewModel: FreeRoomsViewModel = viewModel(factory = CampusViewModels.freeRooms)
                RefreshWhileVisible(facilitiesViewModel::load)
                UserFacilitiesScreen(
                    userName = user.fullName,
                    bottomPadding = innerPadding.calculateBottomPadding(),
                    uiState = facilitiesState,
                    onRetry = facilitiesViewModel::load,
                    onBackClick = { switchToTab(AppRoute.Home.route) },
                    onProfileClick = { switchToTab(AppRoute.Profile.route) },
                    onViewDetailsClick = onOpenFacilityDetails,
                    onCheckFreeRooms = freeRoomsViewModel::check
                )
            }

            // Both destinations observe the same account-scoped list, including cancellations.
            listOf(AppRoute.Bookings, AppRoute.BookingHistory).forEach { destination ->
                composable(destination.route) {
                    val history = destination == AppRoute.BookingHistory
                    val bookingsState by myBookingsViewModel.uiState.collectAsStateWithLifecycle()
                    val cancellingId by myBookingsViewModel.cancellingId.collectAsStateWithLifecycle()
                    RefreshWhileVisible(myBookingsViewModel::load)
                    MyBookingsScreen(
                        userName = user.fullName,
                        bottomPadding = innerPadding.calculateBottomPadding(),
                        history = history,
                        onBackClick = {
                            if (history) tabNavController.popBackStack() else switchToTab(AppRoute.Home.route)
                        },
                        onProfileClick = { switchToTab(AppRoute.Profile.route) },
                        onBrowseFacilitiesClick = { switchToTab(AppRoute.Facilities.route) },
                        onOpenFacility = { onOpenFacilityDetails(it, null) },
                        onHistory = ::openBookingHistory,
                        requestedFilter = if (history) null else requestedFilter,
                        linkedBooking = if (history) null else linkedBooking,
                        onFilterConsumed = {
                            requestedFilter = null
                            if (linkedBooking != null) {
                                myBookingsViewModel.load()
                                onLinkConsumed()
                            }
                        },
                        uiState = bookingsState,
                        cancellingId = cancellingId,
                        onRetry = myBookingsViewModel::load,
                        onCancelBooking = myBookingsViewModel::cancel
                    )
                }
            }

            // TAB 3: My Profile
            composable(AppRoute.Profile.route) {
                UserProfileScreen(
                    user = user,
                    bottomPadding = innerPadding.calculateBottomPadding(),
                    onBackClick = { switchToTab(AppRoute.Home.route) },
                    onLogoutClick = onLogout
                )
            }
        }
    }
}
