package com.example.smart_campus.ui.theme.screen_user

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.smart_campus.ui.theme.*
import com.example.smart_campus.data.repository.AuthRepository
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.ui.BookingHistoryScreen
import com.example.smart_campus.ui.hung.HungAdminNavigation
import com.example.smart_campus.viewmodel.AvailabilityUiState
import com.example.smart_campus.viewmodel.BookingResult
import com.example.smart_campus.viewmodel.FacilitiesViewModel
import com.example.smart_campus.viewmodel.FacilityDetailsViewModel
import com.example.smart_campus.viewmodel.FreeRoomsViewModel
import com.example.smart_campus.viewmodel.MyBookingsViewModel
import com.example.smart_campus.viewmodel.LoginUiState
import com.example.smart_campus.viewmodel.LoginViewModel

// Định nghĩa danh sách đường dẫn (Routes) của ứng dụng
sealed class AppRoute(val route: String) {
    data object Login : AppRoute("login")
    data object UserMain : AppRoute("user_main")
    data object AdminMain : AppRoute("admin_main")

    // 4 tab bên trong giao diện User
    data object Home : AppRoute("tab_home")
    data object Facilities : AppRoute("tab_facilities")
    data object Bookings : AppRoute("tab_bookings")
    data object MyBookings : AppRoute("my_bookings")
    data object BookingHistory : AppRoute("user_booking_history")
    data object Profile : AppRoute("tab_profile")
    // tab màn chi tiết phòng
    data object FacilityDetails : AppRoute("facility_details")
}

@Composable
fun AppNavGraph() {
    val rootNavController = rememberNavController()
    val context = LocalContext.current
    var selectedFacility by remember { mutableStateOf<UserFacilityUiModel?>(null) }
    var targetTabRoute by remember { mutableStateOf<String?>(null) }

    NavHost(
        navController = rootNavController,
        startDestination = AppRoute.Login.route
    ) {
        // 1. Màn hình Đăng nhập: LoginViewModel -> AuthRepository -> POST /api/auth/login
        composable(AppRoute.Login.route) {
            val loginViewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory)
            val loginState by loginViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(loginState) {
                when (val state = loginState) {
                    is LoginUiState.Success -> {
                        Toast.makeText(context, "Xin chào ${state.user.fullName}", Toast.LENGTH_SHORT).show()
                        // ADMIN -> giao diện Admin, STUDENT/TEACHER -> giao diện User; xóa Login khỏi lịch sử Back
                        val target = if (state.user.role == "ADMIN") AppRoute.AdminMain.route else AppRoute.UserMain.route
                        rootNavController.navigate(target) {
                            popUpTo(AppRoute.Login.route) { inclusive = true }
                        }
                        loginViewModel.onStateHandled()
                    }
                    is LoginUiState.Error -> {
                        Toast.makeText(context, state.message, Toast.LENGTH_SHORT).show()
                        loginViewModel.onStateHandled()
                    }
                    else -> Unit
                }
            }

            LoginScreen(
                onLoginClick = { email, password -> loginViewModel.login(email, password) },
                isLoading = loginState is LoginUiState.Loading
            )
        }

        // Giao diện Admin (sau khi đăng nhập bằng tài khoản ADMIN)
        composable(AppRoute.AdminMain.route) {
            HungAdminNavigation()
        }

        // 2. Cụm giao diện chính của User
        composable(AppRoute.UserMain.route) {
            UserMainScreen(
                targetTabRoute = targetTabRoute,
                onTargetTabConsumed = { targetTabRoute = null },
                onLogout = {
                    // Xóa JWT đã lưu rồi quay về Login
                    AuthRepository(RetrofitClient.apiService, RetrofitClient.getTokenStore()).logout()
                    rootNavController.navigate(AppRoute.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onOpenFacilityDetails = { facility ->
                    selectedFacility = facility
                    rootNavController.navigate(AppRoute.FacilityDetails.route)
                }
            )
        }

        // 3. Màn hình Chi tiết phòng & Đặt lịch: FacilityDetailsViewModel -> BookingRepository (B01, B02)
        composable(AppRoute.FacilityDetails.route) {
            val facility = selectedFacility
            if (facility == null) {
                // Mở từ chỗ chưa gắn phòng cụ thể (VD: Dashboard còn dữ liệu mẫu)
                FacilityDetailsScreen(
                    facility = null,
                    userName = "Bimbim",
                    availability = AvailabilityUiState.Error("Hãy chọn một phòng trong tab Facilities để đặt"),
                    onBackClick = { rootNavController.popBackStack() }
                )
            } else {
                FacilityDetailsRoute(
                    facility = facility,
                    onBackClick = { rootNavController.popBackStack() },
                    // Bấm pill user -> đóng màn Details và mở thẳng tab Profile
                    onProfileClick = {
                        targetTabRoute = AppRoute.Profile.route
                        rootNavController.popBackStack()
                    },
                    // Đặt xong -> mở tab My Bookings để thấy lịch vừa tạo (PENDING)
                    onBooked = {
                        targetTabRoute = AppRoute.MyBookings.route
                        rootNavController.popBackStack()
                    }
                )
            }
        }
    }
}

/** Màn chi tiết phòng nối với FacilityDetailsViewModel (mỗi phòng một ViewModel). */
@Composable
private fun FacilityDetailsRoute(
    facility: UserFacilityUiModel,
    onBackClick: () -> Unit,
    onProfileClick: () -> Unit,
    onBooked: () -> Unit
) {
    val context = LocalContext.current
    val detailsViewModel: FacilityDetailsViewModel = viewModel(
        key = "facility_details_${facility.id}",
        factory = FacilityDetailsViewModel.factory(facility.id)
    )
    val selectedDay by detailsViewModel.selectedDay.collectAsStateWithLifecycle()
    val availability by detailsViewModel.availability.collectAsStateWithLifecycle()
    val selection by detailsViewModel.selection.collectAsStateWithLifecycle()
    val isSubmitting by detailsViewModel.isSubmitting.collectAsStateWithLifecycle()
    val bookingResult by detailsViewModel.result.collectAsStateWithLifecycle()

    LaunchedEffect(bookingResult) {
        when (val result = bookingResult) {
            is BookingResult.Success -> {
                Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                detailsViewModel.onResultShown()
                onBooked()
            }
            is BookingResult.Failure -> {
                Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                detailsViewModel.onResultShown()
            }
            null -> Unit
        }
    }

    FacilityDetailsScreen(
        facility = facility,
        userName = "Bimbim",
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
        onRetry = detailsViewModel::loadAvailability,
        onConfirmBookingClick = { reason -> detailsViewModel.book(reason) }
    )
}

@Composable
fun UserMainScreen(
    targetTabRoute: String? = null,
    onTargetTabConsumed: () -> Unit = {},
    onLogout: () -> Unit,
    onOpenFacilityDetails: (UserFacilityUiModel?) -> Unit = {}
) {
    val tabNavController = rememberNavController()
    val navBackStackEntry by tabNavController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Danh sách 4 route tương ứng với thứ tự 0, 1, 2, 3 trên UserBottomNavBar
    val tabRoutes = listOf(
        AppRoute.Home.route,
        AppRoute.Facilities.route,
        AppRoute.Bookings.route,
        AppRoute.Profile.route
    )
    val bookingSubpages = listOf(AppRoute.BookingHistory.route, AppRoute.MyBookings.route)
    val selectedRoute = if (currentRoute in bookingSubpages) AppRoute.Bookings.route else currentRoute
    val selectedIndex = tabRoutes.indexOf(selectedRoute).coerceAtLeast(0)

    fun openBookingHistory() {
        tabNavController.navigate(AppRoute.BookingHistory.route) { launchSingleTop = true }
    }

    fun switchToTab(route: String) {
        if (tabNavController.currentDestination?.route in bookingSubpages) {
            tabNavController.popBackStack()
        }
        tabNavController.navigate(route) {
            popUpTo(tabNavController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Tự động chuyển tab ngay khi nhận được yêu cầu từ màn hình ngoài
    LaunchedEffect(targetTabRoute) {
        if (targetTabRoute != null) {
            if (targetTabRoute == AppRoute.MyBookings.route) {
                tabNavController.navigate(targetTabRoute) { launchSingleTop = true }
            } else {
                switchToTab(targetTabRoute)
            }
            onTargetTabConsumed()
        }
    }

    Scaffold(
        containerColor = ScreenBgGray,
        bottomBar = {
            UserBottomNavBar(
                selectedIndex = selectedIndex,
                onTabSelected = { index ->
                    switchToTab(tabRoutes[index])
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
                UserDashboardScreen(
                    userName = "BimBim",
                    bottomPadding = innerPadding.calculateBottomPadding(),
                    onProfileClick = { switchToTab(AppRoute.Profile.route) },
                    onBookFacilityClick = { switchToTab(AppRoute.Facilities.route) },
                    onViewAllBookingsClick = ::openBookingHistory,
                    onBookingItemClick = { onOpenFacilityDetails(null) }
                )
            }

            // Facilities và Bookings dùng chung bộ lọc và màn đặt phòng.
            for (route in listOf(AppRoute.Facilities, AppRoute.Bookings)) {
                composable(route.route) {
                    // Danh sách phòng thật: ViewModel -> Repository -> GET /api/facilities
                    val facilitiesViewModel: FacilitiesViewModel = viewModel(factory = FacilitiesViewModel.Factory)
                    val facilitiesState by facilitiesViewModel.uiState.collectAsStateWithLifecycle()
                    // Lọc phòng còn trống theo ngày + giờ: B01 availability cho từng phòng
                    val freeRoomsViewModel: FreeRoomsViewModel = viewModel(factory = FreeRoomsViewModel.Factory)
                    val freeRoomsState by freeRoomsViewModel.state.collectAsStateWithLifecycle()
                    UserFacilitiesScreen(
                        userName = "Bimbim",
                        bottomPadding = innerPadding.calculateBottomPadding(),
                        uiState = facilitiesState,
                        onRetry = facilitiesViewModel::load,
                        onBackClick = { switchToTab(AppRoute.Home.route) },
                        onProfileClick = { switchToTab(AppRoute.Profile.route) },
                        onViewDetailsClick = onOpenFacilityDetails,
                        onOpenBookingHistory = if (route == AppRoute.Bookings) ::openBookingHistory else null,
                        onOpenMyBookings = if (route == AppRoute.Bookings) {
                            { tabNavController.navigate(AppRoute.MyBookings.route) { launchSingleTop = true } }
                        } else null,
                        freeRoomsState = freeRoomsState,
                        onCheckFreeRooms = freeRoomsViewModel::check,
                        onClearFreeRooms = freeRoomsViewModel::clear
                    )
                }
            }

            composable(AppRoute.BookingHistory.route) {
                BookingHistoryScreen(
                    admin = false,
                    onBack = { tabNavController.popBackStack() },
                    modifier = Modifier.padding(innerPadding)
                )
            }

            // Lịch đặt và hủy lịch (B03, B04)
            composable(AppRoute.MyBookings.route) {
                val context = LocalContext.current
                val myBookingsViewModel: MyBookingsViewModel = viewModel(factory = MyBookingsViewModel.Factory)
                val bookingsState by myBookingsViewModel.uiState.collectAsStateWithLifecycle()
                val cancellingId by myBookingsViewModel.cancellingId.collectAsStateWithLifecycle()
                val message by myBookingsViewModel.message.collectAsStateWithLifecycle()

                // Mỗi lần mở tab: tải lại (có thể vừa đặt phòng / Admin vừa duyệt)
                LaunchedEffect(Unit) { myBookingsViewModel.load() }
                LaunchedEffect(message) {
                    message?.let {
                        Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                        myBookingsViewModel.onMessageShown()
                    }
                }

                MyBookingsScreen(
                    userName = "BimBim",
                    bottomPadding = innerPadding.calculateBottomPadding(),
                    onBackClick = { tabNavController.popBackStack() },
                    onProfileClick = { switchToTab(AppRoute.Profile.route) },
                    onBrowseFacilitiesClick = { switchToTab(AppRoute.Facilities.route) },
                    onViewBookingClick = { reservation ->
                        // Mở màn chi tiết của đúng phòng đã đặt
                        onOpenFacilityDetails(
                            myBookingsViewModel.facilityFor(reservation.facilityId) ?: UserFacilityUiModel(
                                id = reservation.facilityId,
                                name = reservation.facilityName,
                                category = reservation.category,
                                capacity = 0,
                                location = "",
                                description = "Reserved on ${reservation.date} (${reservation.timeSlot})"
                            )
                        )
                    },
                    uiState = bookingsState,
                    cancellingId = cancellingId,
                    onRetry = myBookingsViewModel::load,
                    onCancelBooking = myBookingsViewModel::cancel
                )
            }

            // TAB 3: My Profile
            composable(AppRoute.Profile.route) {
                UserProfileScreen(
                    userName = "Bimbim",
                    userEmail = "thangdzai@usth.edu.vn",
                    bottomPadding = innerPadding.calculateBottomPadding(),
                    onBackClick = { switchToTab(AppRoute.Home.route) },
                    onLogoutClick = onLogout
                )
            }
        }
    }
}

@Composable
private fun TabPlaceholderScreen(title: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = TextNavyDark
        )
    }
}
