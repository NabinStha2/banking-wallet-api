package com.nabin.bankingwallet.idempotency;

import com.nabin.bankingwallet.common.exception.BusinessException;
import com.nabin.bankingwallet.common.exception.IdempotencyConflictException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Owns the idempotency lifecycle for mutating requests.
 *
 * <p>Clients send an {@code Idempotency-Key} header. The service:
 * <ul>
 *   <li>hashes the request body so two different payloads can never share a key;</li>
 *   <li>returns the cached response when the same key+hash is replayed;</li>
 *   <li>rejects concurrent replays while a request is still {@code IN_PROGRESS};</li>
 *   <li>rolls the {@code IN_PROGRESS} marker away when the work fails, so the
 *       client can safely retry.</li>
 * </ul>
 *
 * <p>This class is {@code @Transactional} with {@code REQUIRED} propagation, so a
 * caller that already runs inside a transaction (e.g. {@code TransferService})
 * joins it: the idempotency row and the business work live in one atomic unit.
 */
@Service
public class IdempotencyService {

    private final IdempotencyRepository repository;
    private final IdempotencyUtils utils;

    public IdempotencyService(IdempotencyRepository repository, IdempotencyUtils utils) {
        this.repository = repository;
        this.utils = utils;
    }

    /**
     * Run {@code work} under the given idempotency key.
     *
     * <ul>
     *   <li><b>Replay with different body</b> — reject: the key is bound to another payload.</li>
     *   <li><b>Cache hit (COMPLETED)</b> — deserialize and return the stored response.</li>
     *   <li><b>Concurrent replay (IN_PROGRESS)</b> — reject until the first request finishes.</li>
     *   <li><b>New key</b> — mark {@code IN_PROGRESS}, run the work, then store the response.</li>
     * </ul>
     * On failure the {@code IN_PROGRESS} row is dropped so the client can retry.
     */
    @Transactional
    public <T> T execute(Long userId, String keyValue, String requestHash,
                         Class<T> responseClass, IdempotentWork<T> work) {
        if (keyValue == null || keyValue.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "MISSING_HEADER",
                    "Idempotency-Key is required");
        }
        keyValue = keyValue.trim();
        if (keyValue.length() > 100) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_IDEMPOTENCY_KEY",
                    "Idempotency key exceeds 100 characters");
        }
        Optional<IdempotencyKey> existing = repository.findByUserIdAndKeyValue(userId, keyValue);

        if (existing.isPresent()) {
            IdempotencyKey key = existing.get();
            if (!key.getRequestHash().equals(requestHash)) {
                throw new IdempotencyConflictException("HASH_MISMATCH",
                        "Idempotency key already used for a different request");
            }
            if (key.getStatus() == IdempotencyStatus.COMPLETED) {
                return utils.deserialize(key.getResponseBody(), responseClass);
            }
            throw new IdempotencyConflictException("IN_PROGRESS",
                    "A request with this idempotency key is already in progress");
        }

        IdempotencyKey key = new IdempotencyKey();
        key.setUserId(userId);
        key.setKeyValue(keyValue);
        key.setRequestHash(requestHash);
        key.setStatus(IdempotencyStatus.IN_PROGRESS);
        try {
            repository.saveAndFlush(key);
        } catch (DataIntegrityViolationException e) {
            // A failed flush invalidates this transaction. The caller can retry the same key.
            if (e.getMostSpecificCause() instanceof java.sql.SQLException sql && sql.getErrorCode() == 1062) {
                throw new IdempotencyConflictException("CONCURRENT_REQUEST", "Retry with the same idempotency key");
            }
            throw e;
        }

        T result = work.execute();
        key.setStatus(IdempotencyStatus.COMPLETED);
        key.setResponseStatus(201);
        key.setResponseBody(utils.serialize(result));
        return result;
    }

    /** The unit of business work that must run exactly once per idempotency key. */
    @FunctionalInterface
    public interface IdempotentWork<T> {
        T execute();
    }
}
