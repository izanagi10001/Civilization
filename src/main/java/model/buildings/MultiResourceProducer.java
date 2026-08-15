package model.buildings;

import model.resources.ResourceType;

import java.util.Map;

public interface MultiResourceProducer {
    Map<ResourceType, Integer> getBaseProduction();
}
