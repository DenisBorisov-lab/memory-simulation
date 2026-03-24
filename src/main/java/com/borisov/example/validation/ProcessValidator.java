package com.borisov.example.validation;

public class ProcessValidator {
    public static void validateNumberOfProcesses(int numberOfProcesses) {
        if (numberOfProcesses < 5 || numberOfProcesses > 10) {
           throw new RuntimeException("Warning: k should be 5..10 by assignment; got " + numberOfProcesses);
        }
    }
}
