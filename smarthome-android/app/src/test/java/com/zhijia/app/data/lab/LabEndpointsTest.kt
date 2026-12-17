package com.zhijia.app.data.lab

import org.junit.Assert.assertEquals
import org.junit.Test

class LabEndpointsTest {
    @Test
    fun httpBaseUrl_usesEmulatorHostAndPort() {
        assertEquals("http://10.0.2.2:8080/v1/", LabEndpoints.httpBaseUrl(8080))
        assertEquals("http://10.0.2.2:18080/v1/", LabEndpoints.httpBaseUrl(18080))
    }

    @Test
    fun httpBaseUrl_acceptsCustomHost() {
        assertEquals("http://127.0.0.1:8080/v1/", LabEndpoints.httpBaseUrl(8080, "127.0.0.1"))
    }

    @Test
    fun mqttBrokerUrl_usesTcpScheme() {
        assertEquals("tcp://10.0.2.2:1884", LabEndpoints.mqttBrokerUrl(1884))
    }

    @Test
    fun mqttBrokerUrl_acceptsCustomHost() {
        assertEquals("tcp://127.0.0.1:1884", LabEndpoints.mqttBrokerUrl(1884, "127.0.0.1"))
    }

    @Test
    fun topicHelpers_matchLabLayout() {
        assertEquals("home/home-abc/#", LabEndpoints.homeTopicFilter("home-abc"))
        assertEquals(
            "home/home-abc/device/lock-001/cmd",
            LabEndpoints.deviceCmdTopic("home-abc", "lock-001"),
        )
    }
}
