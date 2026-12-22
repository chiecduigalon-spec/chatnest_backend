package com.chatnest.proxy;

public class PayloadTooLarge extends RuntimeException {
    public PayloadTooLarge() {
        super("Payload Too Large");
    }

    public PayloadTooLarge(String message) {
        super(message);
    }
}