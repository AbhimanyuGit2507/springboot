package edu.sst.homerepairservicehub.exception;

public class DuplicateCustomerProfileEmailException extends RuntimeException {

    public DuplicateCustomerProfileEmailException(String message) {
        super(message);
    }
}
