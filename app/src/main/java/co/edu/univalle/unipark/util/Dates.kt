package co.edu.univalle.unipark.util

import android.text.format.DateUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Dates {
    private val localeCo = Locale("es", "CO")

    fun short(date: Date?): String {
        if (date == null) return ""
        return SimpleDateFormat("dd/MM/yyyy HH:mm", localeCo).format(date)
    }

    fun long(date: Date?): String {
        if (date == null) return ""
        return SimpleDateFormat("EEEE, dd 'de' MMMM 'de' yyyy, HH:mm", localeCo).format(date)
    }

    fun relative(date: Date?): String {
        if (date == null) return ""
        val now = System.currentTimeMillis()
        val time = date.time
        return DateUtils.getRelativeTimeSpanString(
            time,
            now,
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE
        ).toString()
    }
}
