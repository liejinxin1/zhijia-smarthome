package com.zhijia.app.data.api

object DestinationRules {
    private val email = Regex("^[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}$")
    private val e164 = Regex("^\\+[1-9]\\d{7,14}$")
    private val cnMobile = Regex("^1[3-9]\\d{9}$")

    fun normalize(channel: String, raw: String): String? {
        val value = raw.trim()
        return when (channel) {
            "sms" -> {
                val compact = value.replace(" ", "").replace("-", "")
                when {
                    cnMobile.matches(compact) -> "+86$compact"
                    compact.startsWith("+86") && cnMobile.matches(compact.removePrefix("+86")) -> compact
                    e164.matches(compact) -> compact
                    else -> null
                }
            }
            "email" -> {
                val lower = value.lowercase()
                if (email.matches(lower)) lower else null
            }
            else -> null
        }
    }

    fun mask(channel: String, destination: String): String {
        return when (channel) {
            "sms" -> maskPhone(destination)
            else -> maskEmail(destination)
        }
    }

    private fun maskPhone(destination: String): String {
        val national = destination.removePrefix("+86")
        if (destination.startsWith("+86") && national.length == 11) {
            return national.take(3) + "****" + national.takeLast(4)
        }
        if (destination.length <= 4) return "****"
        return destination.take(3) + "****" + destination.takeLast(4)
    }

    private fun maskEmail(destination: String): String {
        val at = destination.indexOf('@')
        if (at <= 0) return "***"
        val name = destination.substring(0, at)
        val domain = destination.substring(at)
        return name.take(1) + "***" + domain
    }
}
