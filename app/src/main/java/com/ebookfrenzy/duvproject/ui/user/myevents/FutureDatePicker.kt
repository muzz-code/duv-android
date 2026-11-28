package com.ebookfrenzy.duvproject.ui.user.myevents

import android.app.DatePickerDialog
import android.widget.EditText
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import java.time.LocalDate

/** Date picker (dd/MM/yyyy) that starts today: events and auctions can't be in the past. */
fun EditText.pickFutureDate() = setOnClickListener {
    val today = LocalDate.now(EventFormat.zone())
    val current = SetupOptions.parseUiDate(text.toString())?.takeIf { !it.isBefore(today) } ?: today
    DatePickerDialog(context, { _, y, m, d ->
        setText(LocalDate.of(y, m + 1, d).format(SetupOptions.uiDate))
        error = null
    }, current.year, current.monthValue - 1, current.dayOfMonth).apply {
        datePicker.minDate = today.atStartOfDay(EventFormat.zone()).toInstant().toEpochMilli()
    }.show()
}
