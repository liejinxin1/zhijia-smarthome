package com.zhijia.app.data.time

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object ShanghaiTime {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val formatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(zone)

    fun format(isoUtc: String): String {
        return runCatching { formatter.format(Instant.parse(isoUtc)) }.getOrDefault(isoUtc)
    }
}
