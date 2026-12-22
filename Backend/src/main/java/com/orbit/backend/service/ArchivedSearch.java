package com.orbit.backend.service;

import java.util.regex.Pattern;

record ArchivedSearch(boolean archived, String query) {
    private static final Pattern FILTER = Pattern.compile("(?i)(?<!\\S)#archived(?!\\S)\\s*");

    static ArchivedSearch parse(String value) {
        String query = value == null ? "" : value.trim();
        boolean archived = FILTER.matcher(query).find();
        return new ArchivedSearch(archived, archived ? FILTER.matcher(query).replaceAll("").trim() : query);
    }
}
