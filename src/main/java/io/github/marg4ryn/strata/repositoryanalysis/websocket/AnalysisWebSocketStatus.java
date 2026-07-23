package io.github.marg4ryn.strata.repositoryanalysis.websocket;

public enum AnalysisWebSocketStatus {
    QUEUED,
    CLONING,
    UPDATING,
    PROCESSING_DATA,
    ANALYZING,
    FINALIZING,
}
