package com.zhijia.app.data.session

import com.zhijia.app.data.api.ApiError

fun ApiError.isSessionUnauthorized(): Boolean =
    httpStatus == 401 && code == "unauthorized"

interface UnauthorizedNotifier {
    fun onUnauthorized()
}
