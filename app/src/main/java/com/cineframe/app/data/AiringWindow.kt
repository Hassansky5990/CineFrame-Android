package com.cineframe.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal data class AiringWindow(val firstDay: String, val today: String) {
    fun unwatched(detail: MediaDetail, history: HistoryEntry): NextEpisode? =
        listOfNotNull(detail.lastAired, detail.nextEpisode).filter { air ->
            air.season > 0 && air.episode > 0 && air.airDate != null && air.airDate in firstDay..today &&
                (air.season > history.season || air.season == history.season && air.episode > history.episode)
        }.maxWithOrNull(compareBy({ it.season }, { it.episode }))

    companion object {
        fun thisWeek(): AiringWindow {
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val calendar = Calendar.getInstance()
            val today = date.format(calendar.time)
            calendar.add(Calendar.DAY_OF_MONTH, -6)
            return AiringWindow(date.format(calendar.time), today)
        }
    }
}
