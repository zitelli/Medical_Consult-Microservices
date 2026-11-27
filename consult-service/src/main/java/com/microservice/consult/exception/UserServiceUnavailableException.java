package com.microservice.consult.exception;

public class UserServiceUnavailableException extends RuntimeException {
    public UserServiceUnavailableException(String msg) { super("user-service unavailable: " + msg); }
}
