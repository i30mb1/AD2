package n7.ad2.tournaments.internal

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal actual fun dayAndTime(seconds: Long): String = Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM, HH:mm"))
