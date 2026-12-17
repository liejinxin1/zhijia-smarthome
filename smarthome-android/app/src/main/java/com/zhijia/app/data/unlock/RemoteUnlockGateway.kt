package com.zhijia.app.data.unlock

/**
 * 远程开锁确认凭据的钩子。W1 不实现开锁，也没有实现类。
 *
 * 后续开锁请求单独携带一次性 confirmToken，不要复用 OTP 返回的 step_up_token。
 * 解绑、转移设备的目标 device_id 放在业务接口 body，不放进 OTP。
 */
interface RemoteUnlockGateway {
    // suspend fun unlock(deviceId: String, confirmToken: String): ApiResult<Unit>
}
