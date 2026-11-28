package com.ebookfrenzy.duvproject.ui.user.requests

import android.content.Context
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.entertainer.setup.labelFor
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How a hire request is described (Figma "User > Request"). */
object RequestText {

    @StringRes
    fun statusLabel(status: String): Int = when (status) {
        "ACCEPTED" -> R.string.request_status_accepted
        "DECLINED" -> R.string.request_status_declined
        "CANCELLED" -> R.string.request_status_cancelled
        "COMPLETED" -> R.string.request_status_completed
        else -> R.string.request_status_pending
    }

    @ColorRes
    fun statusColor(status: String): Int = when (status) {
        "ACCEPTED", "COMPLETED" -> R.color.request_done
        "DECLINED" -> R.color.request_declined
        "CANCELLED" -> R.color.request_cancelled
        else -> R.color.request_pending
    }

    fun price(request: HireRequestDto): String = request.offeredPrice?.toLong()?.let(SetupOptions::naira).orEmpty()

    fun name(request: HireRequestDto): String = request.entertainer.stageName.orEmpty()

    fun type(request: HireRequestDto): String =
        SetupOptions.entertainmentTypes.labelFor(request.entertainer.type) ?: request.entertainer.type.orEmpty()

    fun start(request: HireRequestDto): ZonedDateTime? =
        request.event.startsAt?.let { Instant.parse(it).atZone(EventFormat.zone()) }

    /** "OCT. 28(THU)\n7.00PM(Night)". */
    fun cardWhen(context: Context, request: HireRequestDto): String {
        val start = start(request) ?: return ""
        return start.format(DateTimeFormatter.ofPattern("MMM. d(EEE)", Locale.ENGLISH)).uppercase(Locale.ENGLISH) +
            "\n" + start.format(DateTimeFormatter.ofPattern("h.mma", Locale.ENGLISH)) +
            "(" + context.getString(EventFormat.partOfDayRes(start.toLocalTime())) + ")"
    }

    /** "Aba North,\nAbia State". */
    fun cardWhere(request: HireRequestDto): String {
        val lga = request.event.cityLga ?: return request.event.state.orEmpty()
        val state = request.event.state ?: return lga
        return "$lga,\n" + if (state.endsWith("State", true) || state.startsWith("FCT")) state else "$state State"
    }

    /** The line under the entertainer's name on the detail screen. */
    fun message(context: Context, request: HireRequestDto): String {
        val name = name(request)
        val price = price(request)
        val reason = request.statusReason?.takeIf { it.isNotBlank() }
        return when (request.status) {
            "ACCEPTED" -> context.getString(R.string.request_message_accepted, price)
            "DECLINED" -> if (reason != null) context.getString(R.string.request_message_declined_reason, name, price, reason)
                else context.getString(R.string.request_message_declined, name, price)
            "CANCELLED" -> if (reason != null) context.getString(R.string.request_message_cancelled_reason, reason)
                else context.getString(R.string.request_message_cancelled)
            "COMPLETED" -> context.getString(R.string.request_message_completed, name)
            else -> context.getString(R.string.request_message_pending, name, price)
        }
    }

    /** The user can still cancel: pending or accepted, and the event hasn't started. */
    fun canCancel(request: HireRequestDto, now: Instant = Instant.now()): Boolean =
        request.status in setOf("PENDING", "ACCEPTED") && start(request)?.toInstant()?.isAfter(now) == true

    /** The user can confirm the performance: accepted, and the event has ended. */
    fun canComplete(request: HireRequestDto, now: Instant = Instant.now()): Boolean =
        request.status == "ACCEPTED" && request.event.endsAt?.let { !Instant.parse(it).isAfter(now) } == true
}
