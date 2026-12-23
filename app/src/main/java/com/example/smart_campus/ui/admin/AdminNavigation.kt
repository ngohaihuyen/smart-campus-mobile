package com.example.smart_campus.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.smart_campus.model.User
import com.example.smart_campus.model.dto.Facility
import com.example.smart_campus.ui.BookingHistoryScreen
import com.example.smart_campus.ui.RefreshWhileVisible
import com.example.smart_campus.ui.RetryPanel
import com.example.smart_campus.viewmodel.AdminCompletion
import com.example.smart_campus.viewmodel.AdminViewModel
import com.example.smart_campus.viewmodel.CampusViewModels
import com.example.smart_campus.viewmodel.adminRow
import kotlinx.coroutines.launch

enum class AdminTab { HOME, BOOKING, FACILITIES, PROFILE }
private enum class AdminPage { HOME, BOOKING, FACILITIES, PROFILE, BOOKING_DETAIL, BOOKING_HISTORY, ADD_FACILITY, ACCOUNTS }

@Composable
fun AdminNavigation(
    user: User,
    onLogout: () -> Unit,
    owner: ViewModelStoreOwner,
    modifier: Modifier = Modifier,
    startTab: AdminTab = AdminTab.HOME
) {
    // An unsaved facility draft is local to its editor. Never reopen an edit as a new room.
    val pageSaver = Saver<AdminPage, String>(
        save = { if (it == AdminPage.ADD_FACILITY) AdminPage.FACILITIES.name else it.name },
        restore = { AdminPage.valueOf(it) }
    )
    var page by rememberSaveable(user.id, startTab, stateSaver = pageSaver) {
        mutableStateOf(when (startTab) {
            AdminTab.HOME -> AdminPage.HOME
            AdminTab.BOOKING -> AdminPage.BOOKING
            AdminTab.FACILITIES -> AdminPage.FACILITIES
            AdminTab.PROFILE -> AdminPage.PROFILE
        })
    }
    var selectedBookingId by rememberSaveable(user.id) { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Facility?>(null) }
    val scope = rememberCoroutineScope()
    val vm: AdminViewModel = viewModel(viewModelStoreOwner = owner, key = user.id, factory = CampusViewModels.admin)
    val state by vm.uiState.collectAsStateWithLifecycle()
    val feedback = remember { SnackbarHostState() }
    fun confirm(message: String) {
        scope.launch {
            feedback.currentSnackbarData?.dismiss()
            feedback.showSnackbar(message)
        }
    }
    if (page != AdminPage.PROFILE && page != AdminPage.ADD_FACILITY && page != AdminPage.ACCOUNTS) {
        key(page) { RefreshWhileVisible(vm::refresh) }
    }

    LaunchedEffect(state.completion) {
        when (val completed = state.completion) {
            null -> return@LaunchedEffect
            is AdminCompletion.Reviewed -> {
                if (page == AdminPage.BOOKING_DETAIL) page = AdminPage.BOOKING
                confirm(if (completed.approved) "Booking #${completed.id} approved" else "Booking #${completed.id} declined")
            }
            AdminCompletion.Saved -> {
                confirm("Facility saved")
                editing = null
                page = AdminPage.FACILITIES
            }
            AdminCompletion.Closed -> confirm("Facility closed")
        }
        vm.consumeCompletion()
    }

    val mainTab = when (page) {
        AdminPage.HOME, AdminPage.ACCOUNTS -> AdminTab.HOME
        AdminPage.BOOKING, AdminPage.BOOKING_DETAIL, AdminPage.BOOKING_HISTORY -> AdminTab.BOOKING
        AdminPage.FACILITIES, AdminPage.ADD_FACILITY -> AdminTab.FACILITIES
        AdminPage.PROFILE -> AdminTab.PROFILE
    }
    val parent = when (page) {
        AdminPage.ADD_FACILITY -> AdminPage.FACILITIES
        AdminPage.BOOKING_DETAIL, AdminPage.BOOKING_HISTORY -> AdminPage.BOOKING
        AdminPage.ACCOUNTS -> AdminPage.HOME
        else -> null
    }
    BackHandler(enabled = parent != null) { parent?.let { page = it } }
    Scaffold(modifier = modifier.background(AdminColors.Teal).statusBarsPadding(), containerColor = AdminColors.Background,
        snackbarHost = { SnackbarHost(feedback) },
        bottomBar = { AdminBottomBar(mainTab) { tab ->
            if (tab == mainTab && parent == null) vm.refresh()
            page = when (tab) {
                AdminTab.HOME -> AdminPage.HOME
                AdminTab.BOOKING -> AdminPage.BOOKING
                AdminTab.FACILITIES -> AdminPage.FACILITIES
                AdminTab.PROFILE -> AdminPage.PROFILE
            }
        } }
    ) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            val current = state.snapshot
            if (page == AdminPage.PROFILE) {
                AdminProfileScreen(user, onLogout)
                return@Column
            }
            if (page == AdminPage.ACCOUNTS) {
                AdminAccountsScreen(vm, user.id, onBack = { page = AdminPage.HOME })
                return@Column
            }
            state.loadError?.let { error ->
                RetryPanel(
                    if (current == null) error else "$error Showing previously loaded data.",
                    vm::refresh, Modifier.padding(12.dp), AdminColors.Blue
                )
            }
            if (current == null) {
                if (state.loadError == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@Column
            }
            val bookings = current.bookings
            val facilities = current.facilities
            when (page) {
                AdminPage.HOME -> AdminHomeScreen(bookings, facilities.size,
                    onOpenBooking = { page = AdminPage.BOOKING },
                    onOpenFacilities = { page = AdminPage.FACILITIES },
                    onOpenAccounts = { page = AdminPage.ACCOUNTS })
                AdminPage.BOOKING -> AdminBookingScreen(
                    bookings = bookings,
                    onOpenDetail = { selectedBookingId = it; page = AdminPage.BOOKING_DETAIL },
                    onApprove = { vm.review(it, null) },
                    onReject = vm::review,
                    onOpenHistory = { page = AdminPage.BOOKING_HISTORY }
                )
                AdminPage.BOOKING_HISTORY -> BookingHistoryScreen(
                    admin = true,
                    bookings = current.data.bookings,
                    onBack = { page = AdminPage.BOOKING },
                    onRefresh = vm::refresh
                ) { entry, close ->
                    AdminBookingDetailScreen(
                        booking = bookings.firstOrNull { it.id == entry.bookingId },
                        onBack = close,
                        onApprove = { vm.review(it, null) },
                        onReject = vm::review
                    )
                }
                AdminPage.FACILITIES -> AdminFacilitiesScreen(
                    facilities = facilities,
                    onAddFacility = { editing = null; page = AdminPage.ADD_FACILITY },
                    onEditFacility = { row ->
                        editing = current.data.facilities.first { it.facilityId == row.id }
                        page = AdminPage.ADD_FACILITY
                    },
                    onDeactivate = vm::deactivate
                )
                AdminPage.PROFILE, AdminPage.ACCOUNTS -> Unit
                AdminPage.BOOKING_DETAIL -> AdminBookingDetailScreen(
                    booking = bookings.firstOrNull { it.id == selectedBookingId },
                    onBack = { page = AdminPage.BOOKING },
                    onApprove = { vm.review(it, null) },
                    onReject = vm::review
                )
                AdminPage.ADD_FACILITY -> AdminAddFacilityScreen(
                    onBack = { page = AdminPage.FACILITIES },
                    initialFacility = editing?.adminRow(),
                    onSave = { candidate -> vm.save(editing, candidate) }
                )
            }
        }
    }
    if (state.saving) {
        Dialog(onDismissRequest = {}) {
            Surface(shape = MaterialTheme.shapes.large) {
                Row(
                    Modifier.padding(22.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = AdminColors.Blue, strokeWidth = 2.dp)
                    Text("Saving changes…")
                }
            }
        }
    } else {
        state.notice?.let { (title, message) ->
            AdminInfoDialog(title, message) { vm.dismissNotice() }
        }
    }
}
