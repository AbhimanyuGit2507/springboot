package edu.sst.homerepairservicehub.dto;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class ErrorResponse {

    private int status;
    private String message;
    private String path;
    private Map<String, String> errors;

    public ErrorResponse() {
        this.errors = new LinkedHashMap<>();
    }

    public ErrorResponse(int status, String message, String path, Map<String, String> errors) {
        this.status = status;
        this.message = message;
        this.path = path;
        this.errors = errors == null ? Collections.emptyMap() : new LinkedHashMap<>(errors);
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public Map<String, String> getErrors() {
        return errors;
    }

    public void setErrors(Map<String, String> errors) {
        this.errors = errors == null ? Collections.emptyMap() : new LinkedHashMap<>(errors);
    }
}
