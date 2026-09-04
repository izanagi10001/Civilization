package controller.turn;

import controller.turn.system.BuildingEconomySystem;
import controller.turn.system.DeadUnitCleanupSystem;
import controller.turn.system.ProductionProgressSystem;
import controller.turn.system.TurnAdvanceSystem;
import controller.turn.system.UnitRefreshSystem;
import controller.turn.system.UnitUpkeepSystem;
import controller.turn.system.TribeTurnSystem;
import controller.turn.system.HappinessSystem;
import controller.turn.system.SeasonAndDisasterSystem;
import controller.turn.system.ResourceFlowTrackingSystem;
import controller.turn.system.FishingBoatHarvestSystem;
import controller.turn.system.NavalProductionSystem;
import controller.turn.system.PirateTurnSystem;

public final class TurnEventBusFactory {
    private TurnEventBusFactory() {
    }

    public static TurnEventBus createDefault() {
        TurnEventBus eventBus = new TurnEventBus();
        DeadUnitCleanupSystem cleanupSystem = new DeadUnitCleanupSystem();
        ResourceFlowTrackingSystem resourceFlowTrackingSystem = new ResourceFlowTrackingSystem();
        eventBus.subscribe(TurnPhase.CLEANUP_BEFORE_TURN_END, cleanupSystem);
        eventBus.subscribe(TurnPhase.CLEANUP_BEFORE_TURN_END, 100,
                resourceFlowTrackingSystem::captureBaseline);
        eventBus.subscribe(TurnPhase.UPDATE_HAPPINESS, new HappinessSystem());
        eventBus.subscribe(TurnPhase.REFRESH_UNITS, new UnitRefreshSystem());
        eventBus.subscribe(TurnPhase.PROCESS_BUILDINGS, new BuildingEconomySystem());
        eventBus.subscribe(TurnPhase.PROCESS_BUILDINGS, 20, new FishingBoatHarvestSystem());
        eventBus.subscribe(TurnPhase.PROGRESS_PRODUCTION, new ProductionProgressSystem());
        eventBus.subscribe(TurnPhase.PROGRESS_PRODUCTION, 20, new NavalProductionSystem());
        eventBus.subscribe(TurnPhase.PAY_UNIT_UPKEEP, new UnitUpkeepSystem());
        eventBus.subscribe(TurnPhase.PAY_UNIT_UPKEEP, 100,
                resourceFlowTrackingSystem::publishReport);
        eventBus.subscribe(TurnPhase.PROCESS_TRIBES, new TribeTurnSystem());
        eventBus.subscribe(TurnPhase.PROCESS_TRIBES, 20, new PirateTurnSystem());
        eventBus.subscribe(TurnPhase.PROCESS_SEASONS_AND_DISASTERS, new SeasonAndDisasterSystem());
        eventBus.subscribe(TurnPhase.CLEANUP_AFTER_EFFECTS, cleanupSystem);
        eventBus.subscribe(TurnPhase.ADVANCE_TURN, new TurnAdvanceSystem());
        return eventBus;
    }
}
