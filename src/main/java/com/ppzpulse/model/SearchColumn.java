package com.ppzpulse.model;

import java.util.function.Function;

/**
 * Defines one column for SearchDialog (header + extractor function).
 */
public class SearchColumn<T> {
    private final String header;
    private final Function<T, String> extractor;

    public SearchColumn(String header, Function<T, String> extractor) {
        this.header = header;
        this.extractor = extractor;
    }

    public String getHeader() { return header; }
    public Function<T, String> getExtractor() { return extractor; }
}
