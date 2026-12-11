package de.trainer.dto;

import java.util.List;

public class UnknownSportException extends IllegalArgumentException {

    public UnknownSportException(List<String> allowedValues) {
        super("Unbekannte Sportart. Erlaubt: " + allowedValues);
    }
}
