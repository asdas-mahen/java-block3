package org.sky.service.exception;

public final class InvalidSubscriptionException extends RuntimeException {
  public InvalidSubscriptionException(String message) {
    super(message);
  }
}
