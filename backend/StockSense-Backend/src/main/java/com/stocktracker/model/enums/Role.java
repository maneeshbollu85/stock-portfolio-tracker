package com.stocktracker.model.enums;

/**
 * Application roles for Spring Security.
 * <p>
 * We store them as strings in the database ({@code USER}, {@code ADMIN}) so they are
 * human-readable in pgAdmin and easy to filter in SQL.
 */
public enum Role {
    USER,
    ADMIN
}
