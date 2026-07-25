package io.github.marg4ryn.strata.analysisqueue;

import io.github.marg4ryn.strata.repositoryanalysis.websocket.AnalysisSessionRegistry;
import io.github.marg4ryn.strata.repositoryanalysis.websocket.AnalysisWebSocketPublisher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import io.github.marg4ryn.strata.repositoryanalysis.websocket.AnalysisWebSocketStatus;
import io.github.marg4ryn.strata.repositorymanagement.model.RepositoryInfo;
import io.github.marg4ryn.strata.repositorymanagement.operation.RepositoryStateManager;
import io.github.marg4ryn.strata.repositorymanagement.service.RepositoryManagementService;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import io.github.marg4ryn.strata.user.model.User;

@Slf4j
@Component
public class AnalysisQueue {

    private final ExecutorService executorService;
    private final AnalysisWebSocketPublisher wsPublisher;
    private final RepositoryManagementService repositoryManagementService;
    private final RepositoryStateManager repositoryStateManager;
    private final AnalysisQueueTaskFactory analysisQueueTaskFactory;
    private final AnalysisSessionRegistry sessionRegistry;

    private final ConcurrentHashMap<String, BlockingQueue<AnalysisQueueTask>> repositoryQueues;
    private final ConcurrentHashMap<String, AtomicBoolean> repositoryProcessingFlags;
    private final ConcurrentHashMap<String, LocalDate> currentProcessingDates;
    private final ConcurrentHashMap<String, AtomicInteger> runningTasksCount;
    private final ConcurrentHashMap<String, Phaser> dateCompletionPhasers;
    private final ConcurrentHashMap<String, RepositoryInfo> repositoryInfoCache;
    private final ConcurrentHashMap<String, AnalysisQueueTask> pendingTasksBySession;
    private final ConcurrentHashMap<String, Future<?>> runningFuturesBySession;

    public AnalysisQueue(
            @Qualifier("analysisQueueExecutor") Executor analysisQueueExecutor,
            AnalysisWebSocketPublisher wsPublisher,
            RepositoryManagementService repositoryManagementService,
            RepositoryStateManager repositoryStateManager,
            AnalysisQueueTaskFactory analysisQueueTaskFactory
    ) {
        this.executorService = ((ThreadPoolTaskExecutor) analysisQueueExecutor).getThreadPoolExecutor();
        this.wsPublisher = wsPublisher;
        this.repositoryManagementService = repositoryManagementService;
        this.repositoryStateManager = repositoryStateManager;
        this.analysisQueueTaskFactory = analysisQueueTaskFactory;
        this.sessionRegistry = new AnalysisSessionRegistry();

        this.repositoryQueues = new ConcurrentHashMap<>();
        this.repositoryProcessingFlags = new ConcurrentHashMap<>();
        this.currentProcessingDates = new ConcurrentHashMap<>();
        this.runningTasksCount = new ConcurrentHashMap<>();
        this.dateCompletionPhasers = new ConcurrentHashMap<>();
        this.repositoryInfoCache = new ConcurrentHashMap<>();
        this.pendingTasksBySession = new ConcurrentHashMap<>();
        this.runningFuturesBySession = new ConcurrentHashMap<>();

        this.analysisQueueTaskFactory.setRepositoryInfoCache(this.repositoryInfoCache);
    }

    public void submitRepositoryAnalysis(String repositoryUrl, LocalDate startDate, LocalDate endDate, String timezone, String sessionId, User user) {
        AnalysisQueueTask task = analysisQueueTaskFactory.createRepositoryAnalysisTask(repositoryUrl, startDate, endDate, timezone, sessionId, user);
        submitAnalysis(task);
    }

    public CompletableFuture<Void> submitFileAnalysis(String analysisId, String filePath) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        AnalysisQueueTask task = analysisQueueTaskFactory.createFileAnalysisTask(analysisId, filePath, future);
        submitAnalysis(task);
        return future;
    }

    private void submitAnalysis(AnalysisQueueTask task) {
        String repositoryUrl = task.getRepositoryUrl();

        log.info("Submitting analysis task {} for repository: {} with endDate: {}",
                task.getTaskId(), repositoryUrl, task.getEndDate());

        BlockingQueue<AnalysisQueueTask> queue = repositoryQueues.computeIfAbsent(
                repositoryUrl, _ -> new LinkedBlockingQueue<>()
        );

        boolean shouldRunImmediately = false;
        synchronized (repositoryUrl.intern()) {
            LocalDate processingDate = currentProcessingDates.get(repositoryUrl);
            Phaser phaser = dateCompletionPhasers.get(repositoryUrl);

            if (processingDate != null && processingDate.equals(task.getEndDate()) &&
                    queue.isEmpty() &&
                    phaser != null && !phaser.isTerminated()
            ) {
                phaser.register();
                shouldRunImmediately = true;

                AtomicInteger runningCount = runningTasksCount.get(repositoryUrl);
                if (runningCount != null) {
                    runningCount.incrementAndGet();
                }
            }
        }

        if (shouldRunImmediately) {
            log.info("Processing task {} immediately with current batch for repository: {} with endDate: {}",
                    task.getTaskId(), repositoryUrl, task.getEndDate());
            wsPublisher.sendProgress(task.getSessionId(), AnalysisWebSocketStatus.QUEUED);
            executeTask(repositoryUrl, task);

        } else {
            boolean _ = queue.offer(task);
            pendingTasksBySession.put(task.getSessionId(), task);
            log.debug("Task {} queued for repository: {}", task.getTaskId(), repositoryUrl);
            wsPublisher.sendProgress(task.getSessionId(), AnalysisWebSocketStatus.QUEUED);

            AtomicBoolean isProcessing = repositoryProcessingFlags.computeIfAbsent(
                    repositoryUrl, _ -> new AtomicBoolean(false)
            );

            if (isProcessing.compareAndSet(false, true)) {
                log.debug("Starting queue processing for repository: {}", repositoryUrl);
                executorService.submit(() -> processQueue(repositoryUrl));
            } else {
                log.debug("Queue processing already running for repository: {}", repositoryUrl);
            }
        }
    }

    private void processQueue(String repositoryUrl) {
        log.info("Queue processing started for repository: {}", repositoryUrl);

        BlockingQueue<AnalysisQueueTask> queue = repositoryQueues.get(repositoryUrl);
        if (queue == null) {
            log.warn("No queue found for repository: {}", repositoryUrl);
            repositoryProcessingFlags.get(repositoryUrl).set(false);
            return;
        }

        try {
            while (true) {
                AnalysisQueueTask firstTask = queue.peek();
                if (firstTask == null) {
                    log.debug("Queue empty for repository: {}", repositoryUrl);
                    break;
                }

                LocalDate batchDate = firstTask.getEndDate();
                List<AnalysisQueueTask> batch = new ArrayList<>();

                synchronized (repositoryUrl.intern()) {
                    currentProcessingDates.put(repositoryUrl, batchDate);

                    while (true) {
                        AnalysisQueueTask task = queue.peek();
                        if (task == null || !task.getEndDate().equals(batchDate)) {
                            break;
                        }
                        batch.add(queue.poll());
                    }

                    if (batch.isEmpty()) {
                        currentProcessingDates.remove(repositoryUrl);
                        continue;
                    }

                    log.info("Preparing repository for batch of {} tasks for repository: {} with endDate: {}",
                            batch.size(), repositoryUrl, batchDate);

                    RepositoryInfo repositoryInfo;
                    try {
                        String firstSession = batch.getFirst().getSessionId();
                        repositoryInfo = repositoryManagementService.cloneOrUpdateRepository(repositoryUrl, firstSession);
                        repositoryInfoCache.put(repositoryUrl, repositoryInfo);

                    } catch (Exception e) {
                        log.error("Failed to prepare repository: {}", repositoryUrl, e);
                        failEntireBatch(batch, "Failed to clone/update repository: " + e.getMessage());
                        currentProcessingDates.remove(repositoryUrl);
                        continue;
                    }

                    Path repositoryPath = Path.of(repositoryInfo.getLocalPath());
                    boolean needsRestoration = !batchDate.equals(LocalDate.now());
                    if (needsRestoration) {
                        try {
                            repositoryStateManager.restoreRepositoryToDate(repositoryPath, batchDate);
                        } catch (Exception e) {
                            log.error("Failed to restore repository {} to date {}: {}", repositoryUrl, batchDate, e.getMessage());
                            failEntireBatch(batch, "Failed to restore repository to date " + batchDate + ": " + e.getMessage());
                            currentProcessingDates.remove(repositoryUrl);
                            continue;
                        }
                    }

                    AtomicInteger runningCount = new AtomicInteger(batch.size());
                    runningTasksCount.put(repositoryUrl, runningCount);

                    Phaser phaser = new Phaser();
                    phaser.bulkRegister(batch.size());
                    dateCompletionPhasers.put(repositoryUrl, phaser);

                    log.info("Executing batch of {} tasks for repository: {} with endDate: {}",
                            batch.size(), repositoryUrl, batchDate);

                    for (AnalysisQueueTask task : batch) {
                        executeTask(repositoryUrl, task);
                    }
                }

                try {
                    Phaser phaser = dateCompletionPhasers.get(repositoryUrl);
                    if (phaser != null) {
                        log.debug("Waiting for batch completion for repository: {} with endDate: {}", repositoryUrl, batchDate);
                        phaser.awaitAdvance(0);
                        log.info("Batch completed for repository: {} with endDate: {}", repositoryUrl, batchDate);
                    }

                } catch (Exception e) {
                    log.error("Error while waiting for batch completion for repository: {}", repositoryUrl, e);
                    break;
                }

                boolean needsRestoration = !batchDate.equals(LocalDate.now());
                if (needsRestoration) {
                    RepositoryInfo repositoryInfo = repositoryInfoCache.get(repositoryUrl);
                    if (repositoryInfo != null) {
                        Path repositoryPath = Path.of(repositoryInfo.getLocalPath());
                        try {
                            repositoryStateManager.restoreRepositoryToLatest(repositoryPath);
                        } catch (Exception e) {
                            log.error("Failed to restore repository {} to latest state: {}", repositoryUrl, e.getMessage());
                        }
                    }
                }

                synchronized (repositoryUrl.intern()) {
                    currentProcessingDates.remove(repositoryUrl);
                    runningTasksCount.remove(repositoryUrl);
                    dateCompletionPhasers.remove(repositoryUrl);
                }
            }

        } finally {
            repositoryProcessingFlags.get(repositoryUrl).set(false);
            repositoryInfoCache.remove(repositoryUrl);

            if (queue.isEmpty()) {
                log.info("Cleaning up empty queue for repository: {}", repositoryUrl);
                repositoryQueues.remove(repositoryUrl);
                repositoryProcessingFlags.remove(repositoryUrl);
            }
        }
    }

    private void executeTask(String repositoryUrl, AnalysisQueueTask task) {
        pendingTasksBySession.remove(task.getSessionId());

        Future<?> future = executorService.submit(() -> {
            log.debug("Executing task {} for repository: {}", task.getTaskId(), repositoryUrl);
            try {
                task.getAnalysisTask().run();
                log.debug("Task {} completed successfully for repository: {}", task.getTaskId(), repositoryUrl);

            } catch (Exception e) {
                log.error("Task {} failed for repository: {}", task.getTaskId(), repositoryUrl, e);

            } finally {
                AtomicInteger runningCount = runningTasksCount.get(repositoryUrl);
                Phaser phaser = dateCompletionPhasers.get(repositoryUrl);

                if (runningCount != null) {
                    int remaining = runningCount.decrementAndGet();
                    log.debug("Task {} finished, {} tasks remaining for current batch for repository: {}",
                            task.getTaskId(), remaining, repositoryUrl);
                }

                if (phaser != null && !phaser.isTerminated()) {
                    try {
                        phaser.arrive();
                    } catch (IllegalStateException e) {
                        log.warn("Phaser already terminated when task {} completed", task.getTaskId());
                    }
                }
            }
        });

        runningFuturesBySession.put(task.getSessionId(), future);
    }

    public void abort(String sessionId) {
        if (!sessionRegistry.tryTransition(sessionId, AnalysisSessionRegistry.SessionState.RUNNING, AnalysisSessionRegistry.SessionState.ABORT_REQUESTED)) {
            log.info("Abort ignored for session {} - analysis already finished", sessionId);
            return;
        }

        AnalysisQueueTask pending = pendingTasksBySession.remove(sessionId);
        Future<?> future = runningFuturesBySession.remove(sessionId);

        if (pending != null) {
            // case 1: the task was still waiting in the queue, it did not have time to start
            String repositoryUrl = pending.getRepositoryUrl();
            BlockingQueue<AnalysisQueueTask> queue = repositoryQueues.get(repositoryUrl);
            boolean removedFromQueue = queue != null && queue.remove(pending);

            if (!removedFromQueue) {
                log.warn("Task for session {} was picked up from queue right before abort - relying on Future.cancel", sessionId);
            } else {
                log.info("Task for session {} removed from queue before execution started", sessionId);
            }
        }

        if (future != null) {
            // case 2: the task is already executing - we interrupt the thread
            boolean cancelled = future.cancel(true);
            log.info("Cancel signal sent for running task, session {}, success={}", sessionId, cancelled);
        }

        if (pending == null && future == null) {
            // case 3: nothing found in maps - task is probably just finishing
            log.debug("No pending/running task found for session {} - likely finishing concurrently", sessionId);
        }

        // regardless of the case - since we won the CAS, we are responsible for confirming the termination to the client
        wsPublisher.sendAborted(sessionId);
        sessionRegistry.clearState(sessionId);
    }

    private void failEntireBatch(List<AnalysisQueueTask> batch, String errorMessage) {
        log.error("Failing entire batch of {} tasks: {}", batch.size(), errorMessage);
        for (AnalysisQueueTask task : batch) {
            try {
                wsPublisher.sendError(task.getSessionId(), errorMessage);
            } catch (Exception e) {
                log.warn("Failed to send error to session for task {}: {}", task.getTaskId(), e.getMessage());
            }
        }
    }

    public boolean isRepositoryInUse(String repositoryUrl) {
        boolean hasQueue = repositoryQueues.containsKey(repositoryUrl);
        boolean isProcessing = repositoryProcessingFlags.containsKey(repositoryUrl) &&
                repositoryProcessingFlags.get(repositoryUrl).get();
        boolean hasRunningTasks = runningTasksCount.containsKey(repositoryUrl) &&
                runningTasksCount.get(repositoryUrl).get() > 0;

        return hasQueue || isProcessing || hasRunningTasks;
    }

}
