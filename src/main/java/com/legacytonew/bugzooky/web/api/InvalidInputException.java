package com.legacytonew.bugzooky.web.api;

import java.util.List;

/** A request body that breaks the API's rules (W6.S4): a 400 problem naming each field and why. */
class InvalidInputException extends RuntimeException {

    /** One broken rule: the field as the request named it, and what is wrong. */
    record FieldError(String field, String message) {
    }

    private final transient List<FieldError> errors;

    InvalidInputException(List<FieldError> errors) {
        super(errors.size() + " field(s) can't be used");
        this.errors = List.copyOf(errors);
    }

    List<FieldError> errors() {
        return errors;
    }
}
