package com.zhijia.cloud.entity;

import jakarta.persistence.*;
import java.time.Instant;

/** 按目的地统计一小时内的 OTP 发送次数，用于限流。 */
@Entity
@Table(name = "otp_send_windows")
public class OtpSendWindowEntity {
    @Id @Column(length = 255)
    private String destination;
    @Column(name = "window_start", nullable = false)
    private Instant windowStart;
    @Column(name = "send_count")
    private int sendCount;

    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }
    public Instant getWindowStart() { return windowStart; }
    public void setWindowStart(Instant windowStart) { this.windowStart = windowStart; }
    public int getSendCount() { return sendCount; }
    public void setSendCount(int sendCount) { this.sendCount = sendCount; }
}