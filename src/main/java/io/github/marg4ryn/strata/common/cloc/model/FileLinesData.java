package io.github.marg4ryn.strata.common.cloc.model;

public record FileLinesData(
        String language,
        int code,
        int comment,
        int blank
) {
    public int total() {
        return code + comment + blank;
    }
}
