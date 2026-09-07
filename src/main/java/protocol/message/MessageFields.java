package protocol.message;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

final class MessageFields {
    private static final Pattern TOKEN = Pattern.compile("[A-Z][A-Z0-9_]{0,63}");
    private static final int MAX_ENTRIES = 256;
    private static final int MAX_KEY_LENGTH = 64;
    private static final int MAX_VALUE_LENGTH = 4_096;

    private MessageFields() {
    }

    static String requireToken(String value, String fieldName) {
        String token = Objects.requireNonNull(value, fieldName).trim();
        if (!TOKEN.matcher(token).matches()) {
            throw new IllegalArgumentException(fieldName + " must be an uppercase protocol token");
        }
        return token;
    }

    static String requireText(String value, String fieldName) {
        String text = Objects.requireNonNull(value, fieldName).trim();
        if (text.isEmpty() || text.length() > MAX_VALUE_LENGTH) {
            throw new IllegalArgumentException(fieldName + " must contain 1 to " + MAX_VALUE_LENGTH + " characters");
        }
        return text;
    }

    static Map<String, String> immutableMap(Map<String, String> values, String fieldName) {
        return immutableMap(values, fieldName, MAX_ENTRIES);
    }

    static Map<String, String> immutableMap(
            Map<String, String> values,
            String fieldName,
            int maximumEntries
    ) {
        Objects.requireNonNull(values, fieldName);
        if (maximumEntries < 1) throw new IllegalArgumentException("maximumEntries must be positive");
        if (values.size() > maximumEntries) {
            throw new IllegalArgumentException(fieldName + " cannot contain more than "
                    + maximumEntries + " entries");
        }
        Map<String, String> copy = new LinkedHashMap<>();
        values.forEach((key, value) -> {
            String safeKey = Objects.requireNonNull(key, fieldName + " key").trim();
            String safeValue = Objects.requireNonNull(value, fieldName + " value");
            if (safeKey.isEmpty() || safeKey.length() > MAX_KEY_LENGTH) {
                throw new IllegalArgumentException(fieldName + " keys must contain 1 to "
                        + MAX_KEY_LENGTH + " characters");
            }
            if (safeValue.length() > MAX_VALUE_LENGTH) {
                throw new IllegalArgumentException(fieldName + " values cannot exceed "
                        + MAX_VALUE_LENGTH + " characters");
            }
            if (copy.putIfAbsent(safeKey, safeValue) != null) {
                throw new IllegalArgumentException(fieldName + " contains duplicate normalized keys");
            }
        });
        return Collections.unmodifiableMap(copy);
    }
}
