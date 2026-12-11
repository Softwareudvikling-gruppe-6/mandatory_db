package dk.kea.mandatorydb.service;

import java.util.HashMap;
import java.util.Map;

/** Maps temporary model ids from one OpenRouter batch to stored database ids. */
public final class BatchImportIds {
    private final Map<Integer, Integer> movieIds = new HashMap<>();
    private final Map<Integer, Integer> personIds = new HashMap<>();
    private final Map<Integer, Integer> userIds = new HashMap<>();
    private final Map<Integer, Integer> awardIds = new HashMap<>();
    private final Map<Integer, Integer> watchlistIds = new HashMap<>();
    private final Map<Integer, Integer> characterIds = new HashMap<>();

    public Map<Integer, Integer> movieIds() {
        return movieIds;
    }

    public Map<Integer, Integer> personIds() {
        return personIds;
    }

    public Map<Integer, Integer> userIds() {
        return userIds;
    }

    public Map<Integer, Integer> awardIds() {
        return awardIds;
    }

    public Map<Integer, Integer> watchlistIds() {
        return watchlistIds;
    }

    public Map<Integer, Integer> characterIds() {
        return characterIds;
    }

    public Integer movie(Integer modelId) {
        return modelId == null ? null : movieIds.get(modelId);
    }

    public Integer person(Integer modelId) {
        return modelId == null ? null : personIds.get(modelId);
    }

    public Integer user(Integer modelId) {
        return modelId == null ? null : userIds.get(modelId);
    }

    public Integer award(Integer modelId) {
        return modelId == null ? null : awardIds.get(modelId);
    }

    public Integer watchlist(Integer modelId) {
        return modelId == null ? null : watchlistIds.get(modelId);
    }

    public Integer character(Integer modelId) {
        return modelId == null ? null : characterIds.get(modelId);
    }
}