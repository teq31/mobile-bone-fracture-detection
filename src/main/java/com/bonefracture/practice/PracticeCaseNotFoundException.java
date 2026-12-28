package com.bonefracture.practice;

public class PracticeCaseNotFoundException extends RuntimeException {

    public PracticeCaseNotFoundException(String caseId) {
        super("Practice case not found: " + caseId);
    }
}
