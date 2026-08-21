package model.trade;

import java.io.Serial;
import java.io.Serializable;
import java.util.Optional;

public record TradeResult(boolean successful, String message, TradeQuote quote) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public TradeResult {
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message");
        if (successful && quote == null) throw new IllegalArgumentException("A successful trade requires a quote");
    }

    public static TradeResult completed(String message, TradeQuote quote) {
        return new TradeResult(true, message, quote);
    }

    public static TradeResult rejected(String message) {
        return new TradeResult(false, message, null);
    }

    public Optional<TradeQuote> getQuote() {
        return Optional.ofNullable(quote);
    }
}
