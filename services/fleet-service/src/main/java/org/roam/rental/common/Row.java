package org.roam.rental.common;

import java.util.Map;

/** 1 row just from {@link D1Client}, read by the name of the column*/
public record Row(Map<String, Object> values) {

    public String text(String column) {
        Object value = values.get(column);
        return value == null ? null : value.toString();
    }

    public int integer(String column) {
        return ((Number) values.get(column)).intValue();
    }
}
