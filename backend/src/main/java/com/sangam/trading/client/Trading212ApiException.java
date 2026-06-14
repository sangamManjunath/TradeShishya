package com.sangam.trading.client;

public class Trading212ApiException extends RuntimeException {

    private final int status;
    private final String path;

    public Trading212ApiException(int status, String body, String path) {
        super("Trading 212 API error " + status + " on " + path + ": " + body);
        this.status = status;
        this.path = path;
    }

    public int getStatus() {
        return status;
    }

    public String getPath() {
        return path;
    }
}
