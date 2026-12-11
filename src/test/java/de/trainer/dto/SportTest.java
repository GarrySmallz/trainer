package de.trainer.dto;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SportTest {

    @ParameterizedTest
    @CsvSource({
            "running, generic, RUNNING",
            "running, trail, RUNNING",
            "running, treadmill, RUNNING",
            "cycling, virtual_ride, CYCLING",
            "swimming, lap_swimming, SWIMMING",
            "fitness_equipment, strength_training, STRENGTH",
            "fitness_equipment, cardio_training, OTHER",
            "training, yoga, OTHER",
            "generic, navigate, OTHER"
    })
    void garminWerteWerdenDerRichtigenKategorieZugeordnet(String garminSport, String garminSubSport, Sport expected) {
        assertThat(Sport.fromGarmin(garminSport, garminSubSport)).isEqualTo(expected);
    }

    @Test
    void fehlendeGarminSportartWirdSonstiges() {
        assertThat(Sport.fromGarmin(null, null)).isEqualTo(Sport.OTHER);
    }

    @ParameterizedTest
    @ValueSource(strings = {"cycling", "Cycling", " CYCLING "})
    void parameterIgnoriertGrossKleinschreibungUndLeerzeichen(String value) {
        assertThat(Sport.fromParamOrNullForAll(value)).isEqualTo(Sport.CYCLING);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void leererParameterBedeutetAlleSportarten(String value) {
        assertThat(Sport.fromParamOrNullForAll(value)).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"bike", "other", "running'; DROP TABLE activities;--"})
    void unbekannterParameterWirdMitErlaubtenWertenAbgelehnt(String value) {
        assertThatThrownBy(() -> Sport.fromParamOrNullForAll(value))
                .isInstanceOf(UnknownSportException.class)
                .hasMessageContaining("running, cycling, swimming, strength")
                .hasMessageNotContaining(value);
    }
}
