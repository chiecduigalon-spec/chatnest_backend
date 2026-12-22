package com.chatnest.proxy;

public class Backend {
    public final String host; public final int port;
    public volatile boolean up = true;
    public Backend(String host, int port) { this.host = host; this.port = port; }
}