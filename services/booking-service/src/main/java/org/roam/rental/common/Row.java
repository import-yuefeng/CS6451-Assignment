package org.roam.rental.common;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * One row from {@link D1Client}, read by column name.
 * Converts the database conventions (see docs/schema.sql) into Java types:
 * cents to euros, 0/1 to boolean, lowercase text to enums, ISO text to dates.
 */
public record Row(Map<String, Object> values) {

    public String text(String column) {
        Object value = values.get(column);
        return value == null ? null : value.toString();
    }

    public int integer(String column) {
        return ((Number) values.get(column)).intValue();
    }

    public boolean bool(String column) {
        return integer(column) != 0;
    }

    /** Null stays null, so it also works for customer columns of a staff account. */
    public Boolean boolOrNull(String column) {
        return values.get(column) == null ? null : bool(column);
    }

    /** INTEGER cents to euros, e.g. 32558 -> 325.58. */
    public BigDecimal money(String column) {
        Object value = values.get(column);
        return value == null ? null : Money.cents(((Number) value).longValue());
    }

    public LocalDate date(String column) {
        String value = text(column);
        return value == null ? null : LocalDate.parse(value);
    }

    public LocalDateTime time(String column) {
        String value = text(column);
        return value == null ? null : LocalDateTime.parse(value);
    }

    /** 'on_rent' -> VehicleStatus.ON_RENT. */
    public <E extends Enum<E>> E enumOf(String column, Class<E> type) {
        String value = text(column);
        return value == null ? null : Enum.valueOf(type, value.toUpperCase());
    }

    /** A comma-separated column (from group_concat) as a list. */
    public List<String> list(String column) {
        String value = text(column);
        return value == null ? List.of() : List.of(value.split(","));
    }
}
