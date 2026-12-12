package io.github.marg4ryn.strata.repositoryanalysis.logprocessing.model;

public record FileChange(
        String filePath,
        int linesAdded,
        int linesDeleted,
        String oldPath,
        String newPath,
        boolean binary
) {

    public FileChange(String filePath, int linesAdded, int linesDeleted) {
        this(filePath, linesAdded, linesDeleted, null, null, false);
    }

    public FileChange(String filePath, int linesAdded, int linesDeleted, String oldPath, String newPath) {
        this(filePath, linesAdded, linesDeleted, oldPath, newPath, false);
    }

    public FileChange withFilePathChange(String oldPath, String newPath) {
        return new FileChange(this.filePath, linesAdded, linesDeleted, oldPath, newPath, binary);
    }

    public boolean isRenamed() {
        return oldPath != null && newPath != null;
    }

    public String currentPath() {
        return isRenamed() ? newPath : filePath;
    }

}
