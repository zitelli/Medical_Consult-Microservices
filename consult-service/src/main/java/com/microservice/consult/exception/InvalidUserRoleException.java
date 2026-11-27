package com.microservice.consult.exception;

public class InvalidUserRoleException extends RuntimeException {
    public InvalidUserRoleException(String msg) { super(msg); }
}
