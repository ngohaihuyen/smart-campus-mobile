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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.smart_campus.data.repository.AdminRepository
import com.example.smart_campus.model.User
import com.example.smart_campus.model.dto.Facility
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.ui.BookingHistoryScreen
import com.example.smart_campus.ui.RetryPanel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AdminTab { HOME, BOOKING, FACILITIES, PROFILE }
private enum class AdminPage { HOME, BOOKING, FACILITIES, PROFILE, BOOKING_DETAIL, BOOKING_HISTORY, ADD_FACILITY, ACCOUNTS }

@Composable
fun AdminNavigation(
    user: User,
    onLogout: () -> Unit,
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
    val repository = remember(user.id) { AdminRepository(RetrofitClient.apiService) }
    val store = remember(repository) { AdminStore(repository, scope) }
    val feedback = remember { SnackbarHostState() }
    fun confirm(message: String) {
        scope.launch {
            feedback.currentSnackbarData?.dismiss()
            feedback.showSnackbar(message)
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(store, lifecycle, page) {
        if (page == AdminPage.PROFILE || page == AdminPage.ADD_FACILITY || page == AdminPage.ACCOUNTS) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                store.refresh()
                delay(60_000)
            }
        }
    }

    fun review(id: String, reason: String?) {
        store.review(id, reason) {
            if (page == AdminPage.BOOKING_DETAIL) page = AdminPage.BOOKING
            confirm(if (reason == null) "Booking #$id approved" else "Booking #$id declined")
        }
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
            if (tab == mainTab && parent == null) store.refresh()
            page = when (tab) {
                AdminTab.HOME -> AdminPage.HOME
                AdminTab.BOOKING -> AdminPage.BOOKING
                AdminTab.FACILITIES -> AdminPage.FACILITIES
                AdminTab.PROFILE -> AdminPage.PROFILE
            }
        } }
    ) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            val current = store.snapshot
            if (page == AdminPage.PROFILE) {
                AdminProfileScreen(user, onLogout)
                return@Column
            }
            if (page == AdminPage.ACCOUNTS) {
                AdminAccountsScreen(repository, user.id, onBack = { page = AdminPage.HOME })
                return@Column
            }
            store.loadError?.let { error ->
                RetryPanel(
                    if (current == null) error else "$error Showing previously loaded data.",
                    store::refresh, Modifier.padding(12.dp), AdminColors.Blue
                )
            }
            if (current == null) {
                if (store.loadError == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                    onApprove = { review(it, null) },
                    onReject = ::review,
                    onOpenHistory = { page = AdminPage.BOOKING_HISTORY }
                )
                AdminPage.BOOKING_HISTORY -> BookingHistoryScreen(
                    admin = true,
                    bookings = current.data.bookings,
                    onBack = { page = AdminPage.BOOKING },
                    onRefresh = store::refresh
                ) { entry, close ->
                    AdminBookingDetailScreen(
                        booking = bookings.firstOrNull { it.id == entry.bookingId },
                        onBack = close,
                        onApprove = { review(it, null) },
                        onReject = ::review
                    )
                }
                AdminPage.FACILITIES -> AdminFacilitiesScreen(
                    facilities = facilities,
                    onAddFacility = { editing = null; page = AdminPage.ADD_FACILITY },
                    onEditFacility = { row ->
                        editing = current.data.facilities.first { it.facilityId == row.id }
                        page = AdminPage.ADD_FACILITY
                    },
                    onDeactivate = { id -> store.deactivate(id) { confirm("Facility closed") } }
                )
                AdminPage.PROFILE, AdminPage.ACCOUNTS -> Unit
                AdminPage.BOOKING_DETAIL -> AdminBookingDetailScreen(
                    booking = bookings.firstOrNull { it.id == selectedBookingId },
                    onBack = { page = AdminPage.BOOKING },
                    onApprove = { review(it, null) },
                    onReject = ::review
                )
                AdminPage.ADD_FACILITY -> AdminAddFacilityScreen(
                    onBack = { page = AdminPage.FACILITIES },
                    initialFacility = editing?.adminRow(),
                    onSave = { candidate ->
                        store.save(editing, candidate) {
                            confirm("Facility saved")
                            editing = null
                            page = AdminPage.FACILITIES
                        }
                    }
                )
            }
        }
    }
    if (store.saving) {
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
        store.notice?.let { (title, message) ->
            AdminInfoDialog(title, message) { store.notice = null }
        }
    }
}
