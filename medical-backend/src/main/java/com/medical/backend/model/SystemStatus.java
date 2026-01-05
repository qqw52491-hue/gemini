package com.medical.backend.model;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class SystemStatus {
    private long timestamp;
    private int messageBacklog;
    private int activeConnections;
    private double systemLoad;

    public SystemStatus(long timestamp, int messageBacklog, int activeConnections, double systemLoad) {
        this.timestamp = timestamp;
        this.messageBacklog = messageBacklog;
        this.activeConnections = activeConnections;
        this.systemLoad = systemLoad;
    }
}
