package com.example.ui.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BookingEntity
import com.example.data.BookingStatus
import com.example.data.MasterEntity
import com.example.data.ServiceEntity
import com.example.ui.SalonUiState
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MasterAvatar
import com.example.util.SalonUtils

@Composable
fun ClientBookingsScreen(
    state: SalonUiState,
    onNewBooking: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Показываем клиенту строго только его собственные записи
    val ownBookings = state.clientOwnBookings
    val (upcoming, past) = remember(ownBookings) {
        val sorted = ownBookings.sortedWith(compareBy({ it.dateIso }, { it.startMinutes }))
        sorted.partition { it.status == BookingStatus.CONFIRMED.name }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Мои записи",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Здесь отображаются только ваши записи",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (ownBookings.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "У вас пока нет записей",
                    subtitle = "Выберите услугу и удобное свободное время у мастера.",
                    actionLabel = "Записаться",
                    onAction = onNewBooking
                )
            }
        } else {
            if (upcoming.isNotEmpty()) {
                item {
                    Text(
                        text = "Предстоящие (${upcoming.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(upcoming, key = { it.id }) { booking ->
                    ClientBookingCard(
                        booking = booking,
                        service = state.services.find { it.id == booking.serviceId },
                        master = state.masters.find { it.id == booking.masterId }
                    )
                }
            }

            if (past.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Прошлые визиты (${past.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(past, key = { it.id }) { booking ->
                    ClientBookingCard(
                        booking = booking,
                        service = state.services.find { it.id == booking.serviceId },
                        master = state.masters.find { it.id == booking.masterId }
                    )
                }
            }
        }
    }
}

@Composable
private fun ClientBookingCard(
    booking: BookingEntity,
    service: ServiceEntity?,
    master: MasterEntity?
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("booking_card_${booking.id}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${SalonUtils.formatDateHuman(booking.dateIso)} • ${SalonUtils.formatMinutes(booking.startInt)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                BookingStatusBadge(statusRaw = booking.status)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (master != null) {
                    MasterAvatar(
                        initials = master.initials,
                        accentHex = master.accentColorHex,
                        size = 44.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = service?.name ?: "Услуга салона",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = master?.let { "${it.name} • ${it.roleTitle}" } ?: "Мастер студии",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (service != null) {
                    Text(
                        text = SalonUtils.formatPrice(service.priceInt),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
