package com.zhijia.app.data.session

sealed interface AppPhase {
    data object Booting : AppPhase

    data object SignedOut : AppPhase

    data class NeedsHome(val accountLabel: String) : AppPhase

    data class InHome(
        val homeId: String,
        val homeName: String,
        val accountLabel: String,
    ) : AppPhase

    data class HomeUnavailable(val message: String) : AppPhase
}
