package model.trade.strategy;

import model.trade.TradeOffer;
import model.trade.TradeQuote;
import model.resources.ResourceType;

import java.io.Serializable;
import java.util.Set;

public interface TradeStrategy extends Serializable {
    TradeQuote quote(TradeOffer offer, int bonusRatePercent);
    int getBaseRatePercent();
    String getDisplayName();
    Set<ResourceType> getOfferedResources();
    Set<ResourceType> getRequestedResources();
}
